import { and, desc, eq, gt, ne } from "drizzle-orm";
import { db } from "@/db";
import { announcements, devices, flags, releases, reports, sessions, syncBlobs, tokens, users, commands } from "@/db/schema";
import { audit, consumeTotp, cookie, createSession, Ctx, fail, rateLimit, requireUser, str, User } from "./core";
import { hashPassword, newToken, newTotpSecret, safeEqual, seal, sha256, verifyPassword } from "./security";

/** The owner's address comes only from server configuration; no personal address is built into the source. */
export const ownerEmail = () => (process.env.CADENCE_OWNER_EMAIL ?? "").trim().toLowerCase();
export const mailConfigured = () => Boolean(process.env.RESEND_API_KEY && process.env.EMAIL_FROM && process.env.CADENCE_PUBLIC_URL);
const publicUrl = (ctx: Ctx) => process.env.CADENCE_PUBLIC_URL || ctx.url.origin;

const email = (ctx: Ctx) => {
  const value = str(ctx, "email", 200).trim().toLowerCase();
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)) fail(400, "Enter a valid email address");
  return value;
};
export const password = (ctx: Ctx, name = "password") => {
  const value = str(ctx, name, 200);
  if (value.length < 12) fail(400, "Use a password of at least 12 characters");
  return value;
};

async function send(to: string, subject: string, text: string) {
  if (!mailConfigured()) return false;
  const response = await fetch("https://api.resend.com/emails", {
    method: "POST",
    headers: { Authorization: `Bearer ${process.env.RESEND_API_KEY}`, "Content-Type": "application/json" },
    body: JSON.stringify({ from: process.env.EMAIL_FROM, to, subject, text }),
  });
  return response.ok;
}

export async function issueLink(ctx: Ctx, user: User, kind: "verify" | "reset") {
  const token = newToken();
  await db.delete(tokens).where(and(eq(tokens.userId, user.id), eq(tokens.kind, kind)));
  await db.insert(tokens).values({ userId: user.id, kind, tokenHash: sha256(token), expiresAt: new Date(Date.now() + 3_600_000) });
  // The token travels in the URL fragment so it is never written to server access logs.
  return `${publicUrl(ctx)}/account#${kind}=${token}`;
}

export async function register(ctx: Ctx) {
  await rateLimit(`register:${ctx.ip}`, 20, 3600);
  const address = email(ctx);
  const hash = await hashPassword(password(ctx));
  const [created] = await db.insert(users).values({ email: address, passwordHash: hash }).onConflictDoNothing().returning();
  if (created) {
    await audit(ctx, "account.register", address, "", address);
    if (mailConfigured()) await send(address, "Verify your Cadence email", await issueLink(ctx, created, "verify"));
  }
  // Same answer whether or not the address already existed.
  return { message: "Done. You can now sign in." };
}

export async function login(ctx: Ctx) {
  const address = email(ctx);
  await rateLimit(`login:${ctx.ip}`, 40, 900);
  await rateLimit(`login:${address}`, 10, 900);
  const [user] = await db.select().from(users).where(eq(users.email, address));
  const ok = user
    ? await verifyPassword(str(ctx, "password", 200), user.passwordHash)
    : (await hashPassword(str(ctx, "password", 200)), false); // keep timing similar for unknown accounts
  if (!user || !ok) {
    await audit(ctx, "security.login_failed", address, "", address);
    return fail(401, "Email or password is incorrect");
  }
  if (user.status !== "active") fail(403, "This account is suspended");
  let mfa = false;
  if (user.totpEnabled) {
    const code = str(ctx, "code", 40, false).trim();
    if (!code) fail(401, "Enter your authenticator or recovery code");
    mfa = await consumeTotp(user, code);
    if (!mfa) {
      const hashed = sha256(code.toUpperCase());
      if (user.recoveryCodes.includes(hashed)) {
        await db.update(users).set({ recoveryCodes: user.recoveryCodes.filter((c) => c !== hashed) }).where(eq(users.id, user.id));
        await audit(ctx, "security.recovery_code_used", address, "", address);
        mfa = true;
      }
    }
    if (!mfa) {
      await audit(ctx, "security.mfa_failed", address, "", address);
      fail(401, "That code is not valid. Wait for the next one and retry.");
    }
  }
  const client = ctx.body.client === "android" ? "android" : "web";
  const token = await createSession(ctx, user, client, mfa);
  await audit(ctx, "account.login", address, client, address);
  return { user: profile(user), ...(client === "android" ? { token } : {}) };
}

export const profile = (u: User) => ({ email: u.email, role: u.role, emailVerified: Boolean(u.emailVerifiedAt), mfa: u.totpEnabled });

export async function me(ctx: Ctx) {
  return {
    user: ctx.user ? { ...profile(ctx.user), sessionMfa: ctx.session?.mfa ?? false } : null,
    mail: mailConfigured(),
  };
}

export async function logout(ctx: Ctx) {
  requireUser(ctx);
  await db.delete(sessions).where(eq(sessions.id, ctx.session!.id));
  cookie(ctx, "", 0);
  return { ok: true };
}

export async function forgot(ctx: Ctx) {
  const address = email(ctx);
  await rateLimit(`forgot:${ctx.ip}`, 5, 3600);
  if (!mailConfigured()) return { message: "Email delivery is not configured on this server. Ask the owner for a reset link." };
  const [user] = await db.select().from(users).where(eq(users.email, address));
  if (user) await send(address, "Reset your Cadence password", await issueLink(ctx, user, "reset"));
  return { message: "If that account exists, a reset link has been sent." };
}

async function redeem(ctx: Ctx, kind: string) {
  await rateLimit(`token:${ctx.ip}`, 20, 3600);
  const [row] = await db
    .delete(tokens)
    .where(and(eq(tokens.tokenHash, sha256(str(ctx, "token", 100))), eq(tokens.kind, kind), gt(tokens.expiresAt, new Date())))
    .returning();
  return row ?? fail(400, "This link is invalid or has expired");
}

export async function reset(ctx: Ctx) {
  const next = await hashPassword(password(ctx));
  const row = await redeem(ctx, "reset");
  await db.update(users).set({ passwordHash: next }).where(eq(users.id, row.userId));
  await db.delete(sessions).where(eq(sessions.userId, row.userId));
  await audit(ctx, "security.password_reset", row.userId);
  return { message: "Password changed. All sessions were signed out." };
}

export async function verifyEmail(ctx: Ctx) {
  const row = await redeem(ctx, "verify");
  await db.update(users).set({ emailVerifiedAt: new Date() }).where(eq(users.id, row.userId));
  return { message: "Email verified." };
}

export async function changePassword(ctx: Ctx) {
  const user = requireUser(ctx);
  await rateLimit(`password:${user.id}`, 10, 900);
  if (!(await verifyPassword(str(ctx, "password", 200), user.passwordHash))) fail(401, "Current password is incorrect");
  await db.update(users).set({ passwordHash: await hashPassword(password(ctx, "newPassword")) }).where(eq(users.id, user.id));
  await db.delete(sessions).where(and(eq(sessions.userId, user.id), ne(sessions.id, ctx.session!.id)));
  await audit(ctx, "security.password_changed", user.email);
  return { message: "Password changed. Other sessions were signed out." };
}

export async function mfaSetup(ctx: Ctx) {
  const user = requireUser(ctx);
  if (user.totpEnabled) fail(409, "Authenticator is already enabled");
  if (!(await verifyPassword(str(ctx, "password", 200), user.passwordHash))) fail(401, "Password is incorrect");
  const secret = newTotpSecret();
  await db.update(users).set({ totpSecret: seal(secret) }).where(eq(users.id, user.id));
  return { secret, uri: `otpauth://totp/Cadence:${encodeURIComponent(user.email)}?secret=${secret}&issuer=Cadence` };
}

export async function mfaEnable(ctx: Ctx) {
  const user = requireUser(ctx);
  await rateLimit(`mfa:${user.id}`, 10, 900);
  if (user.totpEnabled || !(await consumeTotp(user, str(ctx, "code", 10).trim()))) fail(400, "That code is not valid");
  const codes = Array.from({ length: 8 }, () => newToken().replace(/[-_]/g, "").slice(0, 10).toUpperCase());
  await db.update(users).set({ totpEnabled: true, recoveryCodes: codes.map(sha256) }).where(eq(users.id, user.id));
  await db.update(sessions).set({ mfa: true }).where(eq(sessions.id, ctx.session!.id));
  await db.delete(sessions).where(and(eq(sessions.userId, user.id), ne(sessions.id, ctx.session!.id)));
  await audit(ctx, "security.mfa_enabled", user.email);
  return { recoveryCodes: codes };
}

export async function elevate(ctx: Ctx) {
  const user = requireUser(ctx);
  await rateLimit(`elevate:${user.id}`, 10, 900);
  if (!(await consumeTotp(user, str(ctx, "code", 10).trim()))) fail(401, "That code is not valid. Wait for the next one.");
  await db.update(sessions).set({ elevatedUntil: new Date(Date.now() + 300_000), mfa: true }).where(eq(sessions.id, ctx.session!.id));
  return { ok: true };
}

export async function listSessions(ctx: Ctx) {
  const user = requireUser(ctx);
  const rows = await db.select().from(sessions).where(eq(sessions.userId, user.id)).orderBy(desc(sessions.lastSeenAt)).limit(50);
  return {
    sessions: rows.map((s) => ({ id: s.id, client: s.client, userAgent: s.userAgent, lastSeenAt: s.lastSeenAt, current: s.id === ctx.session!.id })),
  };
}

export async function revokeSession(ctx: Ctx) {
  const user = requireUser(ctx);
  await db.delete(sessions).where(and(eq(sessions.id, str(ctx, "id", 60)), eq(sessions.userId, user.id)));
  await audit(ctx, "security.session_revoked", user.email);
  return { ok: true };
}

export async function exportData(ctx: Ctx) {
  const user = requireUser(ctx);
  return {
    account: { ...profile(user), createdAt: user.createdAt },
    devices: await db.select().from(devices).where(eq(devices.userId, user.id)),
    sync: await db.select({ key: syncBlobs.key, data: syncBlobs.data, updatedAt: syncBlobs.updatedAt }).from(syncBlobs).where(eq(syncBlobs.userId, user.id)),
    reports: await db.select().from(reports).where(eq(reports.userId, user.id)),
  };
}

export async function deleteAccount(ctx: Ctx) {
  const user = requireUser(ctx);
  await rateLimit(`delete:${user.id}`, 5, 900);
  if (user.role === "owner") fail(403, "The owner account can only be removed on the server");
  if (!(await verifyPassword(str(ctx, "password", 200), user.passwordHash))) fail(401, "Password is incorrect");
  await db.delete(users).where(eq(users.id, user.id));
  await audit(ctx, "account.deleted", user.email);
  cookie(ctx, "", 0);
  return { ok: true };
}

/** One-time ownership claim. Possession of the server-side setup token is the proof of authority. */
export async function claimOwner(ctx: Ctx) {
  await rateLimit(`claim:${ctx.ip}`, 5, 3600);
  const secret = process.env.CADENCE_OWNER_SETUP_TOKEN ?? "";
  if (secret.length < 24) fail(503, "Set CADENCE_OWNER_SETUP_TOKEN (24+ characters) on the server first");
  if (!safeEqual(str(ctx, "token", 200), secret)) {
    await audit(ctx, "security.owner_claim_failed");
    fail(403, "Setup token is not correct");
  }
  const [existing] = await db.select().from(users).where(eq(users.role, "owner"));
  if (existing) fail(409, "Ownership has already been claimed");
  const address = ownerEmail();
  if (!address) fail(503, "Set CADENCE_OWNER_EMAIL on the server first");
  const hash = await hashPassword(password(ctx));
  const [owner] = await db
    .insert(users)
    .values({ email: address, passwordHash: hash, role: "owner" })
    // Anyone who registered this address earlier loses their password, MFA and sessions.
    .onConflictDoUpdate({ target: users.email, set: { passwordHash: hash, role: "owner", status: "active", totpEnabled: false, totpSecret: null, recoveryCodes: [] } })
    .returning();
  await db.delete(sessions).where(eq(sessions.userId, owner.id));
  await audit(ctx, "security.owner_claimed", address, "", address);
  return { message: `Owner account ready for ${address}. Sign in and enable your authenticator.` };
}

export async function publicStatus() {
  const [owner] = await db.select({ id: users.id }).from(users).where(eq(users.role, "owner"));
  return {
    ownerClaimed: Boolean(owner),
    claimConfigured: (process.env.CADENCE_OWNER_SETUP_TOKEN ?? "").length >= 24,
    announcements: await db.select().from(announcements).where(eq(announcements.active, true)).orderBy(desc(announcements.id)).limit(5),
    releases: await db.select().from(releases).where(eq(releases.status, "published")).orderBy(desc(releases.id)).limit(10),
    flags: Object.fromEntries((await db.select().from(flags)).map((f) => [f.key, f.enabled])),
  };
}

export async function report(ctx: Ctx) {
  const user = requireUser(ctx);
  await rateLimit(`report:${user.id}`, 10, 3600);
  await db.insert(reports).values({ userId: user.id, subject: str(ctx, "subject", 140), body: str(ctx, "body", 4000) });
  return { message: "Thanks. Your report was recorded." };
}

export async function heartbeat(ctx: Ctx) {
  const user = requireUser(ctx);
  await rateLimit(`heartbeat:${user.id}`, 120, 3600);
  const deviceId = str(ctx, "deviceId", 80);
  const values = {
    userId: user.id,
    deviceId,
    model: str(ctx, "model", 80),
    androidVersion: str(ctx, "androidVersion", 20),
    apiLevel: Math.trunc(Number(ctx.body.apiLevel)) || 0,
    appVersion: str(ctx, "appVersion", 40),
    allowCommands: ctx.body.allowCommands === true,
    lastSeenAt: new Date(),
    ...(ctx.body.diagnostics ? { diagnostics: str(ctx, "diagnostics", 8000) } : {}),
  };
  const existing = await db.select({ id: devices.id }).from(devices).where(eq(devices.userId, user.id));
  if (existing.length >= 20) {
    const [same] = await db.select().from(devices).where(and(eq(devices.userId, user.id), eq(devices.deviceId, deviceId)));
    if (!same) fail(409, "Device limit reached. Remove an old device first.");
  }
  await db.insert(devices).values(values).onConflictDoUpdate({ target: [devices.userId, devices.deviceId], set: values });
  return { ok: true };
}

export async function myDevices(ctx: Ctx) {
  const user = requireUser(ctx);
  return { devices: await db.select().from(devices).where(eq(devices.userId, user.id)).orderBy(desc(devices.lastSeenAt)) };
}

export async function removeDevice(ctx: Ctx) {
  const user = requireUser(ctx);
  await db.delete(devices).where(and(eq(devices.id, str(ctx, "id", 60)), eq(devices.userId, user.id)));
  return { ok: true };
}

async function ownDevice(userId: string, deviceId: string) {
  const [device] = await db.select().from(devices).where(and(eq(devices.userId, userId), eq(devices.deviceId, deviceId)));
  return device ?? fail(404, "Unknown device");
}

export async function deviceCommands(ctx: Ctx) {
  const user = requireUser(ctx);
  const device = await ownDevice(user.id, ctx.url.searchParams.get("deviceId") ?? "");
  if (!device.allowCommands) return { commands: [] };
  return { commands: await db.select().from(commands).where(and(eq(commands.deviceRef, device.id), eq(commands.status, "pending"))) };
}

export async function commandResult(ctx: Ctx) {
  const user = requireUser(ctx);
  const device = await ownDevice(user.id, str(ctx, "deviceId", 80));
  const status = ctx.body.approved === true ? "done" : "declined";
  await db
    .update(commands)
    .set({ status, result: str(ctx, "result", 500), completedAt: new Date() })
    .where(and(eq(commands.id, str(ctx, "id", 60)), eq(commands.deviceRef, device.id), eq(commands.status, "pending")));
  await audit(ctx, `device.command_${status}`, device.model);
  return { ok: true };
}

export async function getSync(ctx: Ctx) {
  const user = requireUser(ctx);
  const [row] = await db.select().from(syncBlobs).where(and(eq(syncBlobs.userId, user.id), eq(syncBlobs.key, "settings")));
  return { data: row?.data ?? null, updatedAt: row?.updatedAt ?? null };
}

export async function putSync(ctx: Ctx) {
  const user = requireUser(ctx);
  const data = str(ctx, "data", 500_000);
  await db
    .insert(syncBlobs)
    .values({ userId: user.id, key: "settings", data })
    .onConflictDoUpdate({ target: [syncBlobs.userId, syncBlobs.key], set: { data, updatedAt: new Date() } });
  return { ok: true };
}
