import { sql } from "drizzle-orm";
import { boolean, index, integer, jsonb, pgTable, primaryKey, serial, text, timestamp, uniqueIndex, uuid } from "drizzle-orm/pg-core";

const at = (name: string) => timestamp(name, { withTimezone: true });

export const users = pgTable("users", {
  id: uuid("id").primaryKey().defaultRandom(),
  email: text("email").notNull().unique(),
  passwordHash: text("password_hash").notNull(),
  role: text("role").notNull().default("user"), // user | owner
  status: text("status").notNull().default("active"), // active | suspended
  emailVerifiedAt: at("email_verified_at"),
  totpSecret: text("totp_secret"), // AES-GCM encrypted
  totpEnabled: boolean("totp_enabled").notNull().default(false),
  totpLastStep: integer("totp_last_step").notNull().default(0),
  recoveryCodes: jsonb("recovery_codes").$type<string[]>().notNull().default([]),
  createdAt: at("created_at").notNull().defaultNow(),
}, (t) => [
  // The database itself refuses a second owner.
  uniqueIndex("one_owner").on(t.role).where(sql`role = 'owner'`),
]);

const userRef = () => uuid("user_id").notNull().references(() => users.id, { onDelete: "cascade" });

export const sessions = pgTable("sessions", {
  id: uuid("id").primaryKey().defaultRandom(),
  userId: userRef(),
  tokenHash: text("token_hash").notNull().unique(),
  client: text("client").notNull().default("web"),
  userAgent: text("user_agent").notNull().default(""),
  ip: text("ip").notNull().default(""),
  mfa: boolean("mfa").notNull().default(false),
  elevatedUntil: at("elevated_until"),
  expiresAt: at("expires_at").notNull(),
  createdAt: at("created_at").notNull().defaultNow(),
  lastSeenAt: at("last_seen_at").notNull().defaultNow(),
}, (t) => [index("sessions_user").on(t.userId)]);

export const tokens = pgTable("tokens", {
  tokenHash: text("token_hash").primaryKey(),
  userId: userRef(),
  kind: text("kind").notNull(), // verify | reset
  expiresAt: at("expires_at").notNull(),
});

export const devices = pgTable("devices", {
  id: uuid("id").primaryKey().defaultRandom(),
  userId: userRef(),
  deviceId: text("device_id").notNull(),
  model: text("model").notNull().default(""),
  androidVersion: text("android_version").notNull().default(""),
  apiLevel: integer("api_level").notNull().default(0),
  appVersion: text("app_version").notNull().default(""),
  environment: text("environment").notNull().default("production"), // production | test
  allowCommands: boolean("allow_commands").notNull().default(false),
  diagnostics: text("diagnostics"),
  lastSeenAt: at("last_seen_at").notNull().defaultNow(),
}, (t) => [uniqueIndex("devices_user_device").on(t.userId, t.deviceId)]);

export const commands = pgTable("device_commands", {
  id: uuid("id").primaryKey().defaultRandom(),
  deviceRef: uuid("device_ref").notNull().references(() => devices.id, { onDelete: "cascade" }),
  type: text("type").notNull(),
  payload: text("payload").notNull().default(""),
  status: text("status").notNull().default("pending"), // pending | done | declined
  result: text("result").notNull().default(""),
  createdAt: at("created_at").notNull().defaultNow(),
  completedAt: at("completed_at"),
});

export const syncBlobs = pgTable("sync_blobs", {
  userId: userRef(),
  key: text("key").notNull(),
  data: text("data").notNull(),
  updatedAt: at("updated_at").notNull().defaultNow(),
}, (t) => [primaryKey({ columns: [t.userId, t.key] })]);

export const auditLog = pgTable("audit_log", {
  id: serial("id").primaryKey(),
  actorEmail: text("actor_email").notNull().default("anonymous"),
  action: text("action").notNull(),
  target: text("target").notNull().default(""),
  detail: text("detail").notNull().default(""),
  ip: text("ip").notNull().default(""),
  createdAt: at("created_at").notNull().defaultNow(),
});

export const flags = pgTable("feature_flags", {
  key: text("key").primaryKey(),
  enabled: boolean("enabled").notNull().default(false),
  description: text("description").notNull().default(""),
  updatedAt: at("updated_at").notNull().defaultNow(),
});

export const announcements = pgTable("announcements", {
  id: serial("id").primaryKey(),
  message: text("message").notNull(),
  level: text("level").notNull().default("info"),
  active: boolean("active").notNull().default(true),
  createdAt: at("created_at").notNull().defaultNow(),
});

export const releases = pgTable("releases", {
  id: serial("id").primaryKey(),
  version: text("version").notNull(),
  channel: text("channel").notNull().default("test"), // test | beta | stable
  notes: text("notes").notNull().default(""),
  url: text("url").notNull().default(""),
  sha256: text("sha256").notNull().default(""),
  critical: boolean("critical").notNull().default(false),
  status: text("status").notNull().default("draft"), // draft | published | withdrawn
  createdAt: at("created_at").notNull().defaultNow(),
});

export const reports = pgTable("reports", {
  id: serial("id").primaryKey(),
  userId: userRef(),
  subject: text("subject").notNull(),
  body: text("body").notNull(),
  status: text("status").notNull().default("open"),
  createdAt: at("created_at").notNull().defaultNow(),
});

export const rateLimits = pgTable("rate_limits", {
  key: text("key").primaryKey(),
  count: integer("count").notNull().default(0),
  resetAt: at("reset_at").notNull(),
});

// Resonance: shared listening rooms. Only track metadata and timing are stored, never audio.
export type Playback = { title: string; artist: string; album: string; durationMs: number; positionMs: number; playing: boolean };

export const rooms = pgTable("rooms", {
  id: uuid("id").primaryKey().defaultRandom(),
  code: text("code").notNull().unique(),
  hostId: uuid("host_id").notNull().references(() => users.id, { onDelete: "cascade" }),
  name: text("name").notNull(),
  playback: jsonb("playback").$type<Playback>(),
  playbackAt: at("playback_at"),
  createdAt: at("created_at").notNull().defaultNow(),
  lastActiveAt: at("last_active_at").notNull().defaultNow(),
});

const roomRef = () => uuid("room_id").notNull().references(() => rooms.id, { onDelete: "cascade" });

export const roomMembers = pgTable("room_members", {
  id: serial("id").primaryKey(),
  roomId: roomRef(),
  userId: userRef(),
  name: text("name").notNull(),
  canControl: boolean("can_control").notNull().default(false),
  removed: boolean("removed").notNull().default(false),
  lastSeenAt: at("last_seen_at").notNull().defaultNow(),
}, (t) => [uniqueIndex("room_member_user").on(t.roomId, t.userId)]);

export const roomEvents = pgTable("room_events", {
  id: serial("id").primaryKey(),
  roomId: roomRef(),
  name: text("name").notNull(),
  kind: text("kind").notNull(), // message | reaction | system
  body: text("body").notNull(),
  createdAt: at("created_at").notNull().defaultNow(),
}, (t) => [index("room_events_room").on(t.roomId, t.id)]);

export const roomQueue = pgTable("room_queue", {
  id: serial("id").primaryKey(),
  roomId: roomRef(),
  title: text("title").notNull(),
  artist: text("artist").notNull(),
  addedBy: text("added_by").notNull(),
}, (t) => [index("room_queue_room").on(t.roomId)]);
