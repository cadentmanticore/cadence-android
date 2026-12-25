// Server-side owner recovery. Requires direct access to the database, so it cannot be used over the network.
//   node scripts/owner.mjs status
//   node scripts/owner.mjs reset-mfa        (lost authenticator; also signs out every owner session)
//   node scripts/owner.mjs revoke-sessions  (lost phone)
//   node scripts/owner.mjs release          (demote, so ownership can be claimed again)
import "dotenv/config";
import pg from "pg";

const command = process.argv[2] ?? "status";
const client = new pg.Client({ connectionString: process.env.DATABASE_URL });
await client.connect();
const { rows: [owner] } = await client.query("select id, email, totp_enabled from users where role = 'owner'");
const log = (action) => client.query("insert into audit_log(actor_email, action, target) values ('server-cli', $1, $2)", [action, owner.email]);

if (!owner) console.log("No owner has been claimed.");
else if (command === "status") console.log(`Owner: ${owner.email} (MFA ${owner.totp_enabled ? "on" : "off"})`);
else if (["reset-mfa", "revoke-sessions", "release"].includes(command)) {
  if (command === "reset-mfa") await client.query("update users set totp_enabled=false, totp_secret=null, recovery_codes='[]' where id=$1", [owner.id]);
  if (command === "release") await client.query("update users set role='user' where id=$1", [owner.id]);
  await client.query("delete from sessions where user_id=$1", [owner.id]);
  await log(`security.cli_${command.replace("-", "_")}`);
  console.log("Done.");
} else console.log("Commands: status | reset-mfa | revoke-sessions | release");
await client.end();
