import { and, eq, gt, sql } from "drizzle-orm";
import { db } from "@/db";
import { auditLog, rateLimits, sessions, users } from "@/db/schema";
import { matchTotp, newToken, sha256, unseal } from "./security";

export class HttpError extends Error {
  constructor(public status: number, message: string) {
    super(message);
  }
}
export const fail = (status: number, message: string): never => {
  throw new HttpError(status, message);
};

export type User = typeof users.$inferSelect;
export type Session = typeof sessions.$inferSelect;

export type Ctx = {
  req: Request;
  url: URL;
  body: Record<string, unknown>;
  params: string[];
  ip: string;
  user: User | null;
  session: Session | null;
  cookies: string[];
};

export const str = (ctx: Ctx, name: string, max = 500, required = true): string => {
  const value = ctx.body[name];
  if (typeof value !== "string" || (required && !value.trim())) {
    if (!required && value === undefined) return "";
    return fail(400, `Missing or invalid field: ${name}`);
  }
  if (value.length > max) fail(400, `${name} is too long`);
  return value;
};

export async function audit(ctx: Ctx, action: string, target = "", detail = "", email = ctx.user?.email ?? "anonymous") {
  await db.insert(auditLog).values({ action, target: target.slice(0, 300), detail: detail.slice(0, 1000), ip: ctx.ip, actorEmail: email });
}

export async function rateLimit(key: string, max: number, seconds: number) {
  const reset = new Date(Date.now() + seconds * 1000);
  const [row] = await db
    .insert(rateLimits)
    .values({ key, count: 1, resetAt: reset })
    .onConflictDoUpdate({
      target: rateLimits.key,
      set: {
        count: sql`case when ${rateLimits.resetAt} < now() then 1 else ${rateLimits.count} + 1 end`,
        resetAt: sql`case when ${rateLimits.resetAt} < now() then ${reset.toISOString()}::timestamptz else ${rateLimits.resetAt} end`,
      },
    })
    .returning();
  if (row.count > max) fail(429, "Too many attempts. Wait a while and try again.");
}

const COOKIE = "cadence_session";

export function cookie(ctx: Ctx, value: string, maxAge: number) {
  const secure = ctx.url.protocol === "https:" || ctx.req.headers.get("x-forwarded-proto") === "https";
  // SameSite=None allows the embedded preview; CSRF is blocked by the required x-cadence header.
  ctx.cookies.push(`${COOKIE}=${value}; Path=/; HttpOnly; Max-Age=${maxAge}; ${secure ? "SameSite=None; Secure; Partitioned" : "SameSite=Lax"}`);
}

export async function createSession(ctx: Ctx, user: User, client: string, mfa: boolean) {
  const token = newToken();
  const days = user.role === "owner" ? 1 : 30;
  await db.insert(sessions).values({
    userId: user.id,
    tokenHash: sha256(token),
    client,
    mfa,
    ip: ctx.ip,
    userAgent: (ctx.req.headers.get("user-agent") ?? "").slice(0, 200),
    expiresAt: new Date(Date.now() + days * 86_400_000),
  });
  if (client === "web") cookie(ctx, token, days * 86_400);
  return token;
}

export async function authenticate(ctx: Ctx) {
  const header = ctx.req.headers.get("authorization");
  const token = header?.startsWith("Bearer ")
    ? header.slice(7)
    : ctx.req.headers.get("cookie")?.match(new RegExp(`(?:^|; )${COOKIE}=([^;]+)`))?.[1];
  if (!token) return;
  const [row] = await db
    .select()
    .from(sessions)
    .innerJoin(users, eq(users.id, sessions.userId))
    .where(and(eq(sessions.tokenHash, sha256(token)), gt(sessions.expiresAt, new Date())));
  if (!row || row.users.status !== "active") return;
  ctx.user = row.users;
  ctx.session = row.sessions;
  if (Date.now() - row.sessions.lastSeenAt.getTime() > 60_000) {
    await db.update(sessions).set({ lastSeenAt: new Date() }).where(eq(sessions.id, row.sessions.id));
  }
}

export const requireUser = (ctx: Ctx): User => ctx.user ?? fail(401, "Sign in required");

/** Owner authority is decided here, from the database row and the session, never by the client. */
export function requireOwner(ctx: Ctx): User {
  const user = requireUser(ctx);
  if (user.role !== "owner") fail(403, "Owner access only");
  if (!user.totpEnabled) fail(403, "Enable your authenticator before using Owner Headquarters");
  if (!ctx.session?.mfa) fail(403, "Sign in again with your authenticator code");
  return user;
}

/** Sensitive actions need a fresh authenticator code (valid for five minutes). */
export function requireElevated(ctx: Ctx) {
  requireOwner(ctx);
  if (!ctx.session?.elevatedUntil || ctx.session.elevatedUntil < new Date()) fail(428, "Confirm with your authenticator code");
}

export async function consumeTotp(user: User, code: string) {
  if (!user.totpSecret) return false;
  const step = matchTotp(unseal(user.totpSecret), code, user.totpLastStep);
  if (step === null) return false;
  // Conditional update so two concurrent requests cannot both use one code.
  const done = await db.update(users).set({ totpLastStep: step }).where(and(eq(users.id, user.id), sql`${users.totpLastStep} < ${step}`)).returning({ id: users.id });
  return done.length === 1;
}
