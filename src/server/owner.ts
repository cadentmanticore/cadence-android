import { count, desc, eq, gt, ilike, sql } from "drizzle-orm";
import { db } from "@/db";
import { announcements, auditLog, commands, devices, flags, releases, reports, sessions, users } from "@/db/schema";
import { issueLink, mailConfigured } from "./account";
import { audit, Ctx, fail, requireElevated, requireOwner, str } from "./core";

/** The only things the server can ever ask a device to do. The app re-checks this list and asks the user. */
export const COMMAND_TYPES = ["show_message", "send_diagnostics", "sync_library", "refresh_widgets", "backup_settings"];

export async function overview(ctx: Ctx) {
  requireOwner(ctx);
  const started = Date.now();
  await db.execute(sql`select 1`);
  const latency = Date.now() - started;
  const day = new Date(Date.now() - 86_400_000);
  const one = async (query: Promise<{ n: number }[]>) => (await query)[0].n;
  return {
    database: { ok: true, latencyMs: latency },
    uptimeSeconds: Math.round(process.uptime()),
    users: await one(db.select({ n: count() }).from(users)),
    activeSessions24h: await one(db.select({ n: count() }).from(sessions).where(gt(sessions.lastSeenAt, day))),
    devices: await one(db.select({ n: count() }).from(devices)),
    openReports: await one(db.select({ n: count() }).from(reports).where(eq(reports.status, "open"))),
    appVersions: await db.select({ version: devices.appVersion, n: count() }).from(devices).groupBy(devices.appVersion),
    security: await db.select().from(auditLog).where(ilike(auditLog.action, "security.%")).orderBy(desc(auditLog.id)).limit(12),
    activity: await db.select().from(auditLog).orderBy(desc(auditLog.id)).limit(12),
    integrations: {
      githubWrite: Boolean(process.env.GITHUB_TOKEN),
      email: mailConfigured(),
      dedicatedSecretKey: Boolean(process.env.CADENCE_SECRET_KEY),
    },
    maintenance: Boolean((await db.select().from(flags).where(eq(flags.key, "maintenance")))[0]?.enabled),
  };
}

export async function listUsers(ctx: Ctx) {
  requireOwner(ctx);
  const q = `%${(ctx.url.searchParams.get("q") ?? "").replace(/[%_\\]/g, "\\$&")}%`;
  const rows = await db
    .select({ id: users.id, email: users.email, role: users.role, status: users.status, mfa: users.totpEnabled, createdAt: users.createdAt })
    .from(users)
    .where(ilike(users.email, q))
    .orderBy(desc(users.createdAt))
    .limit(100);
  return { users: rows };
}

export async function userAction(ctx: Ctx) {
  requireElevated(ctx);
  const [target] = await db.select().from(users).where(eq(users.id, str(ctx, "id", 60)));
  if (!target) fail(404, "No such account");
  if (target.role === "owner") fail(403, "The owner account cannot be changed here");
  const action = str(ctx, "action", 20);
  let link: string | undefined;
  if (action === "suspend" || action === "restore") {
    await db.update(users).set({ status: action === "suspend" ? "suspended" : "active" }).where(eq(users.id, target.id));
    if (action === "suspend") await db.delete(sessions).where(eq(sessions.userId, target.id));
  } else if (action === "revoke") {
    await db.delete(sessions).where(eq(sessions.userId, target.id));
  } else if (action === "reset_link") {
    link = await issueLink(ctx, target, "reset");
  } else fail(400, "Unknown action");
  await audit(ctx, `owner.user_${action}`, target.email);
  return { ok: true, link };
}

export async function allDevices(ctx: Ctx) {
  requireOwner(ctx);
  const rows = await db.select().from(devices).innerJoin(users, eq(users.id, devices.userId)).orderBy(desc(devices.lastSeenAt)).limit(100);
  const recent = await db.select().from(commands).orderBy(desc(commands.createdAt)).limit(100);
  return {
    types: COMMAND_TYPES,
    // Diagnostics are shown only for the owner's own devices; other users' reports stay private.
    devices: rows.map((r) => ({
      ...r.devices,
      email: r.users.email,
      diagnostics: r.users.id === ctx.user!.id ? r.devices.diagnostics : null,
      commands: recent.filter((c) => c.deviceRef === r.devices.id).slice(0, 5),
    })),
  };
}

export async function deviceAction(ctx: Ctx) {
  requireElevated(ctx);
  const [device] = await db.select().from(devices).where(eq(devices.id, str(ctx, "id", 60)));
  if (!device) fail(404, "No such device");
  const action = str(ctx, "action", 30);
  if (action === "remove") await db.delete(devices).where(eq(devices.id, device.id));
  else if (action === "environment") {
    await db.update(devices).set({ environment: device.environment === "test" ? "production" : "test" }).where(eq(devices.id, device.id));
  } else {
    // Management is limited to the owner's own devices.
    if (device.userId !== ctx.user!.id) fail(403, "Requests can only be sent to devices signed in to your account");
    if (!COMMAND_TYPES.includes(action)) fail(400, "That command is not on the allowlist");
    if (!device.allowCommands) fail(409, "Turn on “Allow device management” on that device first");
    await db.insert(commands).values({ deviceRef: device.id, type: action, payload: str(ctx, "payload", 200, false) });
  }
  await audit(ctx, `owner.device_${action}`, device.model);
  return { ok: true };
}

export async function platform(ctx: Ctx) {
  requireOwner(ctx);
  return {
    flags: await db.select().from(flags).orderBy(flags.key),
    announcements: await db.select().from(announcements).orderBy(desc(announcements.id)).limit(20),
    releases: await db.select().from(releases).orderBy(desc(releases.id)).limit(50),
    reports: await db.select().from(reports).orderBy(desc(reports.id)).limit(50),
  };
}

export async function platformAction(ctx: Ctx) {
  requireElevated(ctx);
  const action = str(ctx, "action", 30);
  const id = Number(ctx.body.id);
  let target = String(ctx.body.id ?? "");
  if (action === "flag") {
    const key = str(ctx, "key", 60);
    if (!/^[a-z0-9_.-]+$/.test(key)) fail(400, "Use lowercase letters, numbers, dot, dash or underscore");
    const values = { key, enabled: ctx.body.enabled === true, description: str(ctx, "description", 200, false), updatedAt: new Date() };
    await db.insert(flags).values(values).onConflictDoUpdate({ target: flags.key, set: { enabled: values.enabled, updatedAt: values.updatedAt, ...(values.description ? { description: values.description } : {}) } });
    target = `${key}=${values.enabled}`;
  } else if (action === "announce") {
    await db.insert(announcements).values({ message: str(ctx, "message", 400), level: ctx.body.level === "warning" ? "warning" : "info" });
  } else if (action === "retract") {
    await db.update(announcements).set({ active: false }).where(eq(announcements.id, id));
  } else if (action === "release") {
    const channel = str(ctx, "channel", 10);
    if (!["test", "beta", "stable"].includes(channel)) fail(400, "Channel must be test, beta or stable");
    const sha = str(ctx, "sha256", 64, false).toLowerCase();
    if (sha && !/^[0-9a-f]{64}$/.test(sha)) fail(400, "SHA-256 must be 64 hex characters");
    const url = str(ctx, "url", 500, false);
    if (url && !/^(https:\/\/|\/downloads\/)/.test(url)) fail(400, "Artifact URL must be https");
    const version = str(ctx, "version", 40);
    await db.insert(releases).values({ version, channel, sha256: sha, url, notes: str(ctx, "notes", 4000, false), critical: ctx.body.critical === true });
    target = version;
  } else if (action === "publish" || action === "withdraw") {
    const [release] = await db.select().from(releases).where(eq(releases.id, id));
    if (!release) fail(404, "No such release");
    if (action === "publish" && (!release.sha256 || !release.url)) fail(409, "A release needs an artifact URL and SHA-256 before publishing");
    await db.update(releases).set({ status: action === "publish" ? "published" : "withdrawn" }).where(eq(releases.id, id));
    target = release.version;
  } else if (action === "resolve_report") {
    await db.update(reports).set({ status: "resolved" }).where(eq(reports.id, id));
  } else fail(400, "Unknown action");
  await audit(ctx, `owner.${action}`, target);
  return { ok: true };
}

export async function auditTrail(ctx: Ctx) {
  requireOwner(ctx);
  return { entries: await db.select().from(auditLog).orderBy(desc(auditLog.id)).limit(200) };
}
