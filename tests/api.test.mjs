// End-to-end API checks against a running server:  BASE=http://127.0.0.1:3100 node --test tests/api.test.mjs
// Needs CADENCE_OWNER_SETUP_TOKEN (same value as the server) and an EMPTY throwaway database.
import assert from "node:assert/strict";
import { createHmac } from "node:crypto";
import { test } from "node:test";

const BASE = process.env.BASE ?? "http://127.0.0.1:3100";
const SETUP = process.env.CADENCE_OWNER_SETUP_TOKEN;

async function call(path, { body, token, cookie, header = true, method } = {}) {
  const response = await fetch(`${BASE}/api/v1/${path}`, {
    method: method ?? (body ? "POST" : "GET"),
    headers: {
      ...(body && header ? { "x-cadence": "1" } : {}),
      ...(token ? { authorization: `Bearer ${token}` } : {}),
      ...(cookie ? { cookie } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  return { status: response.status, data: await response.json(), cookie: response.headers.get("set-cookie")?.split(";")[0] };
}

function totp(secret, offset = 0) {
  const bits = [...secret].map((c) => "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".indexOf(c).toString(2).padStart(5, "0")).join("");
  const counter = Buffer.alloc(8);
  counter.writeBigUInt64BE(BigInt(Math.floor(Date.now() / 30000) + offset));
  const mac = createHmac("sha1", Buffer.from(bits.match(/.{8}/g).map((b) => parseInt(b, 2)))).update(counter).digest();
  return String((mac.readUInt32BE(mac[19] & 15) & 0x7fffffff) % 1e6).padStart(6, "0");
}

const pass = "correct horse battery";
const user = { email: "listener@example.com", password: pass };

test("accounts, devices, sync, owner authorization and audit", async () => {
  assert.equal((await call("auth/register", { body: user, header: false })).status, 403, "CSRF header required");
  assert.equal((await call("auth/register", { body: { ...user, password: "short" } })).status, 400);
  assert.equal((await call("auth/register", { body: user })).status, 200);
  assert.equal((await call("auth/login", { body: { ...user, password: "wrong-password-xx" } })).status, 401);
  const web = await call("auth/login", { body: user });
  assert.equal(web.status, 200);
  assert.ok(web.cookie && !web.data.token, "web gets a cookie, not a readable token");
  const { data: { token } } = await call("auth/login", { body: { ...user, client: "android" } });
  assert.ok(token);

  assert.equal((await call("owner/overview")).status, 401);
  assert.equal((await call("owner/overview", { token })).status, 403);
  assert.equal((await call("gh/status", { token })).status, 403);
  assert.equal((await call("gh/commit", { token, body: { branch: "main" } })).status, 403);

  const device = { deviceId: "d1", model: "Test Phone", androidVersion: "14", apiLevel: 34, appVersion: "3.0.0", allowCommands: true };
  assert.equal((await call("devices/heartbeat", { token, body: device })).status, 200);
  assert.equal((await call("devices", { token })).data.devices.length, 1);
  assert.equal((await call("sync/settings", { token, body: { data: '{"a":1}' }, method: "PUT" })).status, 200);
  assert.equal((await call("sync/settings", { token })).data.data, '{"a":1}');

  // Ownership claim
  assert.equal((await call("owner/claim", { body: { token: "x".repeat(32), password: pass } })).status, 403);
  assert.equal((await call("owner/claim", { body: { token: SETUP, password: pass } })).status, 200);
  assert.equal((await call("owner/claim", { body: { token: SETUP, password: pass } })).status, 409);
  const boss = { email: "gloryofvance@gmail.com", password: pass };
  let owner = (await call("auth/login", { body: boss })).cookie;
  assert.equal((await call("owner/overview", { cookie: owner })).status, 403, "MFA is mandatory for the owner");
  const setup = await call("account/mfa/setup", { cookie: owner, body: { password: pass } });
  const enabled = await call("account/mfa/enable", { cookie: owner, body: { code: totp(setup.data.secret, -1) } });
  assert.equal(enabled.data.recoveryCodes.length, 8);
  assert.equal((await call("owner/overview", { cookie: owner })).status, 200);

  assert.equal((await call("auth/login", { body: boss })).status, 401, "code required");
  assert.equal((await call("auth/login", { body: { ...boss, code: enabled.data.recoveryCodes[0] } })).status, 200);
  assert.equal((await call("auth/login", { body: { ...boss, code: enabled.data.recoveryCodes[0] } })).status, 401, "recovery code is single use");

  const list = (await call("owner/users", { cookie: owner })).data.users;
  const target = list.find((u) => u.email === user.email);
  assert.equal((await call("owner/users", { cookie: owner, body: { id: target.id, action: "suspend" } })).status, 428, "needs fresh code");
  const code = totp(setup.data.secret);
  assert.equal((await call("auth/elevate", { cookie: owner, body: { code } })).status, 200);
  assert.equal((await call("auth/elevate", { cookie: owner, body: { code } })).status, 401, "no TOTP replay");

  // Owner cannot command another user's device
  const theirs = (await call("owner/devices", { cookie: owner })).data.devices[0];
  assert.equal(theirs.diagnostics, null);
  assert.equal((await call("owner/devices", { cookie: owner, body: { id: theirs.id, action: "show_message" } })).status, 403);

  assert.equal((await call("owner/platform", { cookie: owner, body: { action: "flag", key: "maintenance", enabled: true } })).status, 200);
  assert.equal((await call("devices/heartbeat", { token, body: device })).status, 503);
  await call("owner/platform", { cookie: owner, body: { action: "flag", key: "maintenance", enabled: false } });
  await call("owner/platform", { cookie: owner, body: { action: "announce", message: "Hello" } });
  assert.equal((await call("status")).data.announcements[0].message, "Hello");
  assert.equal((await call("owner/platform", { cookie: owner, body: { action: "release", version: "9", channel: "stable" } })).status, 200);
  const release = (await call("owner/platform", { cookie: owner })).data.releases[0];
  assert.equal((await call("owner/platform", { cookie: owner, body: { action: "publish", id: release.id } })).status, 409, "checksum required");

  assert.equal((await call("owner/users", { cookie: owner, body: { id: target.id, action: "suspend" } })).status, 200);
  assert.equal((await call("devices", { token })).status, 401, "suspension revokes sessions");
  assert.equal((await call("auth/login", { body: user })).status, 403);
  await call("owner/users", { cookie: owner, body: { id: target.id, action: "restore" } });
  const again = (await call("auth/login", { body: { ...user, client: "android" } })).data.token;
  assert.equal((await call("account/export", { token: again })).data.sync.length, 1);
  assert.equal((await call("account/delete", { token: again, body: { password: pass } })).status, 200);

  // Self-service sessions and reports
  const sessions = (await call("account/sessions", { cookie: owner })).data.sessions;
  const other = sessions.find((x) => !x.current);
  assert.equal((await call("account/sessions/revoke", { cookie: owner, body: { id: other.id } })).status, 200);
  assert.equal((await call("account/sessions", { cookie: owner })).data.sessions.length, sessions.length - 1);
  assert.equal((await call("account/report", { cookie: owner, body: { subject: "Bug", body: "Details" } })).status, 200);

  // Allowlisted request to the owner's own device, approved on the device
  await call("devices/heartbeat", { cookie: owner, body: { ...device, deviceId: "mine" } });
  const mine = (await call("owner/devices", { cookie: owner })).data.devices.find((d) => d.deviceId === "mine");
  assert.equal((await call("owner/devices", { cookie: owner, body: { id: mine.id, action: "rm -rf" } })).status, 400);
  assert.equal((await call("owner/devices", { cookie: owner, body: { id: mine.id, action: "sync_library" } })).status, 200);
  const [command] = (await call("devices/commands?deviceId=mine", { cookie: owner })).data.commands;
  assert.equal(command.type, "sync_library");
  assert.equal((await call("devices/commands/result", { cookie: owner, body: { id: command.id, deviceId: "mine", approved: true, result: "ok" } })).status, 200);
  assert.equal((await call("devices/commands?deviceId=mine", { cookie: owner })).data.commands.length, 0);

  assert.equal((await call("owner/platform", { cookie: owner, body: { action: "release", version: "10", channel: "test", url: "https://example.com/a.apk", sha256: "a".repeat(64) } })).status, 200);
  const draft = (await call("owner/platform", { cookie: owner })).data.releases[0];
  assert.equal((await call("owner/platform", { cookie: owner, body: { action: "publish", id: draft.id } })).status, 200);
  assert.equal((await call("status")).data.releases[0].version, "10");

  const audit = (await call("owner/audit", { cookie: owner })).data.entries.map((e) => e.action);
  for (const action of ["security.owner_claimed", "owner.user_suspend", "security.mfa_enabled", "account.deleted"]) assert.ok(audit.includes(action), action);
});
