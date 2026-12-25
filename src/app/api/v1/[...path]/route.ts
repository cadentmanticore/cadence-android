import { eq } from "drizzle-orm";
import { db } from "@/db";
import { flags } from "@/db/schema";
import * as account from "@/server/account";
import { authenticate, Ctx, HttpError } from "@/server/core";
import * as github from "@/server/github";
import * as owner from "@/server/owner";
import * as resonance from "@/server/resonance";

export const dynamic = "force-dynamic";

type Handler = (ctx: Ctx) => Promise<unknown>;

const routes: Record<string, Handler> = {
  "GET status": account.publicStatus,
  "GET auth/me": account.me,
  "POST auth/register": account.register,
  "POST auth/login": account.login,
  "POST auth/logout": account.logout,
  "POST auth/forgot": account.forgot,
  "POST auth/reset": account.reset,
  "POST auth/verify": account.verifyEmail,
  "POST auth/elevate": account.elevate,
  "POST account/password": account.changePassword,
  "POST account/mfa/setup": account.mfaSetup,
  "POST account/mfa/enable": account.mfaEnable,
  "GET account/sessions": account.listSessions,
  "POST account/sessions/revoke": account.revokeSession,
  "GET account/export": account.exportData,
  "POST account/delete": account.deleteAccount,
  "POST account/report": account.report,
  "POST owner/claim": account.claimOwner,
  "POST devices/heartbeat": account.heartbeat,
  "GET devices": account.myDevices,
  "POST devices/remove": account.removeDevice,
  "GET devices/commands": account.deviceCommands,
  "POST devices/commands/result": account.commandResult,
  "GET sync/settings": account.getSync,
  "PUT sync/settings": account.putSync,
  "POST rooms": resonance.createRoom,
  "POST rooms/join": resonance.joinRoom,
  "GET rooms/state": resonance.roomState,
  "POST rooms/playback": resonance.setPlayback,
  "POST rooms/say": resonance.say,
  "POST rooms/queue": resonance.editQueue,
  "POST rooms/member": resonance.manageMember,
  "POST rooms/leave": resonance.leaveRoom,
  "GET owner/overview": owner.overview,
  "GET owner/users": owner.listUsers,
  "POST owner/users": owner.userAction,
  "GET owner/devices": owner.allDevices,
  "POST owner/devices": owner.deviceAction,
  "GET owner/platform": owner.platform,
  "POST owner/platform": owner.platformAction,
  "GET owner/audit": owner.auditTrail,
  "GET gh/status": github.status,
  "GET gh/tree": github.tree,
  "GET gh/file": github.file,
  "POST gh/commit": github.commit,
  "GET gh/branches": github.branches,
  "POST gh/branches": github.createBranch,
  "GET gh/commits": github.commits,
  "GET gh/compare": github.compare,
  "GET gh/diff": github.diff,
  "GET gh/pulls": github.pulls,
  "POST gh/pulls": github.createPull,
  "POST gh/merge": github.mergePull,
  "GET gh/tags": github.tags,
  "POST gh/tags": github.createTag,
  "GET gh/runs": github.runs,
  "POST gh/dispatch": github.dispatch,
  "GET gh/run/:id": github.runDetail,
  "GET gh/log/:id": github.jobLog,
  "GET gh/artifact/:id": github.artifact,
};

const MAX_BODY = 6_000_000;

async function handle(req: Request) {
  const url = new URL(req.url);
  const path = url.pathname.replace(/^\/api\/v1\//, "").replace(/\/$/, "");
  const params: string[] = [];
  let handler = routes[`${req.method} ${path}`];
  const numeric = path.match(/^(.*)\/(\d+)$/);
  if (!handler && numeric) {
    handler = routes[`${req.method} ${numeric[1]}/:id`];
    params.push(numeric[2]);
  }
  const headers = new Headers({ "Cache-Control": "no-store", "X-Content-Type-Options": "nosniff" });
  const reply = (status: number, data: unknown) => Response.json(data, { status, headers });
  if (!handler) return reply(404, { error: "Not found" });
  try {
    const ctx: Ctx = {
      req, url, params, body: {}, user: null, session: null, cookies: [],
      ip: (req.headers.get("x-forwarded-for")?.split(",")[0] ?? "local").trim().slice(0, 60),
    };
    if (req.method !== "GET") {
      // A custom header cannot be sent cross-site without a CORS preflight, which this API never approves.
      if (req.headers.get("x-cadence") !== "1") throw new HttpError(403, "Missing request header");
      const raw = await req.text();
      if (raw.length > MAX_BODY) throw new HttpError(413, "Request is too large");
      try {
        const parsed = JSON.parse(raw || "{}");
        if (parsed && typeof parsed === "object") ctx.body = parsed;
      } catch {
        throw new HttpError(400, "Invalid JSON");
      }
    }
    await authenticate(ctx);
    if (req.method !== "GET" && ctx.user?.role !== "owner" && !/^(auth\/(login|logout)|owner\/claim)$/.test(path)) {
      const [maintenance] = await db.select().from(flags).where(eq(flags.key, "maintenance"));
      if (maintenance?.enabled) throw new HttpError(503, "Cadence is in maintenance. Please try again soon.");
    }
    const data = await handler(ctx);
    ctx.cookies.forEach((c) => headers.append("Set-Cookie", c));
    return reply(200, data);
  } catch (error) {
    if (error instanceof HttpError) return reply(error.status, { error: error.message });
    // Database errors for malformed ids are client errors; never echo internals.
    if ((error as { cause?: { code?: string } }).cause?.code === "22P02") return reply(400, { error: "Invalid identifier" });
    console.error(error);
    return reply(500, { error: "Something went wrong" });
  }
}

export { handle as GET, handle as POST, handle as PUT };
