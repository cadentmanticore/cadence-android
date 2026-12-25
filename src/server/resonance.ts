import { randomBytes } from "node:crypto";
import { and, asc, desc, eq, gt, lt, sql } from "drizzle-orm";
import { db } from "@/db";
import { flags, roomEvents, roomMembers, roomQueue, rooms, type Playback } from "@/db/schema";
import { Ctx, fail, rateLimit, requireUser, str } from "./core";

const IDLE_MS = 12 * 3_600_000;
const ONLINE_MS = 15_000;
const MAX_MEMBERS = 25;
const REACTIONS = ["❤️", "🔥", "👏", "🎶", "😮", "😢"];
const ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no look-alike characters

const newCode = () => Array.from(randomBytes(8), (b) => ALPHABET[b % 32]).join("");

async function enabled() {
  const [flag] = await db.select().from(flags).where(eq(flags.key, "resonance"));
  if (flag && !flag.enabled) fail(503, "Resonance is switched off on this server");
}

const displayName = (ctx: Ctx) => str(ctx, "displayName", 30).trim();

function number(value: unknown, max: number) {
  const n = Number(value);
  return Number.isFinite(n) ? Math.min(Math.max(Math.round(n), 0), max) : 0;
}

/** Resolves the room and the caller's live membership. Every room action goes through here. */
async function membership(ctx: Ctx, code: string) {
  const user = requireUser(ctx);
  await enabled();
  const [row] = await db
    .select()
    .from(rooms)
    .innerJoin(roomMembers, and(eq(roomMembers.roomId, rooms.id), eq(roomMembers.userId, user.id)))
    .where(and(eq(rooms.code, code.trim().toUpperCase()), gt(rooms.lastActiveAt, new Date(Date.now() - IDLE_MS))));
  if (!row || row.room_members.removed) fail(404, "This room has ended or you are not in it");
  const room = row.rooms;
  const member = row.room_members;
  const isHost = room.hostId === user.id;
  return { user, room, member, isHost, canControl: isHost || member.canControl };
}

const event = (roomId: string, name: string, kind: string, body: string) => db.insert(roomEvents).values({ roomId, name, kind, body });

export async function createRoom(ctx: Ctx) {
  const user = requireUser(ctx);
  await enabled();
  await rateLimit(`room-create:${user.id}`, 10, 3600);
  const name = str(ctx, "name", 60).trim();
  const host = displayName(ctx);
  // One hosted room per account; also clears out abandoned rooms.
  await db.delete(rooms).where(eq(rooms.hostId, user.id));
  await db.delete(rooms).where(lt(rooms.lastActiveAt, new Date(Date.now() - IDLE_MS)));
  const [room] = await db.insert(rooms).values({ code: newCode(), hostId: user.id, name }).returning();
  await db.insert(roomMembers).values({ roomId: room.id, userId: user.id, name: host, canControl: true });
  return { code: room.code };
}

export async function joinRoom(ctx: Ctx) {
  const user = requireUser(ctx);
  await enabled();
  await rateLimit(`room-join:${user.id}`, 20, 900);
  await rateLimit(`room-join-ip:${ctx.ip}`, 60, 900);
  const code = str(ctx, "code", 12).trim().toUpperCase();
  const name = displayName(ctx);
  const [room] = await db.select().from(rooms).where(and(eq(rooms.code, code), gt(rooms.lastActiveAt, new Date(Date.now() - IDLE_MS))));
  if (!room) fail(404, "No active room has that code");
  const members = await db.select().from(roomMembers).where(eq(roomMembers.roomId, room.id));
  const mine = members.find((m) => m.userId === user.id);
  if (mine?.removed) fail(403, "The host removed you from this room");
  if (!mine) {
    if (members.filter((m) => !m.removed).length >= MAX_MEMBERS) fail(409, "This room is full");
    await db.insert(roomMembers).values({ roomId: room.id, userId: user.id, name }).onConflictDoNothing();
    await event(room.id, name, "system", "joined");
  }
  return { code: room.code };
}

export async function roomState(ctx: Ctx) {
  const { room, member, isHost, canControl } = await membership(ctx, ctx.url.searchParams.get("code") ?? "");
  const now = new Date();
  await db.update(roomMembers).set({ lastSeenAt: now }).where(eq(roomMembers.id, member.id));
  if (isHost) await db.update(rooms).set({ lastActiveAt: now }).where(eq(rooms.id, room.id));
  const after = number(ctx.url.searchParams.get("after"), 2_000_000_000);
  const members = await db.select().from(roomMembers).where(and(eq(roomMembers.roomId, room.id), eq(roomMembers.removed, false))).orderBy(asc(roomMembers.id));
  const events = await db.select().from(roomEvents).where(and(eq(roomEvents.roomId, room.id), gt(roomEvents.id, after))).orderBy(desc(roomEvents.id)).limit(50);
  const queue = await db.select().from(roomQueue).where(eq(roomQueue.roomId, room.id)).orderBy(asc(roomQueue.id));
  return {
    serverNow: Date.now(),
    name: room.name,
    code: room.code,
    isHost,
    canControl,
    playback: room.playback,
    playbackAt: room.playbackAt?.getTime() ?? 0,
    // Member rows are identified by their own number; account ids and emails are never exposed.
    members: members.map((m) => ({ id: m.id, name: m.name, canControl: m.canControl, you: m.id === member.id, online: now.getTime() - m.lastSeenAt.getTime() < ONLINE_MS || m.id === member.id })),
    queue: queue.map((q) => ({ id: q.id, title: q.title, artist: q.artist, addedBy: q.addedBy })),
    events: events.reverse().map((e) => ({ id: e.id, name: e.name, kind: e.kind, body: e.body })),
  };
}

export async function setPlayback(ctx: Ctx) {
  const { room, canControl } = await membership(ctx, str(ctx, "code", 12));
  if (!canControl) fail(403, "Only the host or a co-host can control playback");
  const playback: Playback = {
    title: str(ctx, "title", 200),
    artist: str(ctx, "artist", 200, false),
    album: str(ctx, "album", 200, false),
    durationMs: number(ctx.body.durationMs, 86_400_000),
    positionMs: number(ctx.body.positionMs, 86_400_000),
    playing: ctx.body.playing === true,
  };
  await db.update(rooms).set({ playback, playbackAt: new Date(), lastActiveAt: new Date() }).where(eq(rooms.id, room.id));
  return { ok: true };
}

export async function say(ctx: Ctx) {
  const { room, member } = await membership(ctx, str(ctx, "code", 12));
  await rateLimit(`room-say:${member.id}`, 30, 60);
  const kind = str(ctx, "kind", 10);
  const body = str(ctx, "body", 500).trim();
  if (kind !== "message" && kind !== "reaction") fail(400, "Unknown message type");
  if (kind === "reaction" && !REACTIONS.includes(body)) fail(400, "Unknown reaction");
  await event(room.id, member.name, kind, body);
  return { ok: true };
}

export async function editQueue(ctx: Ctx) {
  const { room, member, canControl } = await membership(ctx, str(ctx, "code", 12));
  await rateLimit(`room-queue:${member.id}`, 40, 60);
  if (str(ctx, "action", 10) === "remove") {
    if (!canControl) fail(403, "Only the host or a co-host can remove songs");
    await db.delete(roomQueue).where(and(eq(roomQueue.id, number(ctx.body.id, 2_000_000_000)), eq(roomQueue.roomId, room.id)));
    return { ok: true };
  }
  const [{ count }] = await db.select({ count: sql<number>`count(*)::int` }).from(roomQueue).where(eq(roomQueue.roomId, room.id));
  if (count >= 100) fail(409, "The shared queue is full");
  await db.insert(roomQueue).values({ roomId: room.id, title: str(ctx, "title", 200), artist: str(ctx, "artist", 200, false), addedBy: member.name });
  return { ok: true };
}

export async function manageMember(ctx: Ctx) {
  const { room, user, isHost } = await membership(ctx, str(ctx, "code", 12));
  if (!isHost) fail(403, "Only the host can manage people");
  const id = number(ctx.body.memberId, 2_000_000_000);
  const [target] = await db.select().from(roomMembers).where(and(eq(roomMembers.id, id), eq(roomMembers.roomId, room.id)));
  if (!target || target.userId === user.id) fail(400, "Choose another person in this room");
  const action = str(ctx, "action", 10);
  const change = action === "grant" ? { canControl: true } : action === "revoke" ? { canControl: false } : action === "remove" ? { removed: true, canControl: false } : null;
  if (!change) fail(400, "Unknown action");
  await db.update(roomMembers).set(change!).where(eq(roomMembers.id, id));
  return { ok: true };
}

export async function leaveRoom(ctx: Ctx) {
  const { room, member, isHost } = await membership(ctx, str(ctx, "code", 12));
  if (isHost) {
    await db.delete(rooms).where(eq(rooms.id, room.id));
  } else {
    await db.delete(roomMembers).where(eq(roomMembers.id, member.id));
    await event(room.id, member.name, "system", "left");
  }
  return { ok: true };
}
