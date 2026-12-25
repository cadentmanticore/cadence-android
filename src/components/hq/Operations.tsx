"use client";

import { useState } from "react";
import { api, Form, Json, Note, Panel, State, useAction, useLoad } from "@/components/client";

const when = (v: string) => new Date(v).toLocaleString();

export function Overview() {
  const { data, error, loading, reload } = useLoad("owner/overview");
  if (!data) return <State loading={loading} error={error} />;
  const stats = [["Accounts", data.users], ["Active sessions 24h", data.activeSessions24h], ["Devices", data.devices], ["Open reports", data.openReports]];
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        {stats.map(([k, v]) => <div key={k} className="ink p-4"><p className="text-3xl font-black">{v}</p><p className="text-xs text-white/60">{k}</p></div>)}
      </div>
      <Panel title="Health" action={<button className="btn" onClick={reload}>Refresh</button>}>
        <p className="text-sm">Database up ({data.database.latencyMs} ms) · server up {Math.round(data.uptimeSeconds / 60)} min · {data.maintenance ? "maintenance mode ON" : "open"}</p>
        <p className="text-sm">GitHub writes: <b>{data.integrations.githubWrite ? "configured" : "read-only (set GITHUB_TOKEN)"}</b></p>
        <p className="text-sm">Email: <b>{data.integrations.email ? "configured" : "not configured (RESEND_API_KEY, EMAIL_FROM, CADENCE_PUBLIC_URL)"}</b></p>
        <p className="text-sm">Dedicated encryption key: <b>{data.integrations.dedicatedSecretKey ? "yes" : "no (set CADENCE_SECRET_KEY)"}</b></p>
        <p className="text-sm">App versions: {data.appVersions.map((v: Json) => `${v.version} (${v.n})`).join(", ") || "no devices yet"}</p>
      </Panel>
      <div className="grid gap-4 md:grid-cols-2">
        <Panel title="Security events"><Events rows={data.security} /></Panel>
        <Panel title="Recent activity"><Events rows={data.activity} /></Panel>
      </div>
    </div>
  );
}

function Events({ rows }: { rows: Json[] }) {
  if (!rows.length) return <p className="muted text-sm">Nothing yet.</p>;
  return (
    <ul className="space-y-1">
      {rows.map((r) => (
        <li key={r.id} className="row text-xs">
          <b>{r.action}</b> {r.target}<br />
          <span className="muted">{r.actorEmail} · {r.ip} · {when(r.createdAt)}{r.detail ? ` · ${r.detail}` : ""}</span>
        </li>
      ))}
    </ul>
  );
}

export function Audit() {
  const { data, error, loading } = useLoad("owner/audit");
  return <Panel title="Audit log (latest 200)">{data ? <Events rows={data.entries} /> : <State loading={loading} error={error} />}</Panel>;
}

export function Users() {
  const [query, setQuery] = useState("");
  const { data, error, loading, reload } = useLoad(`owner/users?q=${encodeURIComponent(query)}`);
  const { message, run } = useAction();
  const [link, setLink] = useState("");
  const act = (id: string, action: string, email: string) => {
    if (!window.confirm(`${action.replace("_", " ")} — ${email}?`)) return;
    run(async () => { setLink((await api("owner/users", { id, action })).link ?? ""); }).then(reload);
  };
  return (
    <Panel title="Accounts">
      <input aria-label="Search accounts" className="input" placeholder="Search by email" value={query} onChange={(e) => setQuery(e.target.value)} />
      <Note text={message} />
      {link && <p className="row font-mono text-xs break-all">Reset link (valid 1 hour, share privately): {link}</p>}
      <State loading={loading && !data} error={error} />
      {data?.users.map((u: Json) => (
        <div key={u.id} className="row space-y-2 text-sm">
          <p><b>{u.email}</b> <span className="tag">{u.role}</span> <span className="tag">{u.status}</span> {u.mfa && <span className="tag">MFA</span>}</p>
          {u.role !== "owner" && (
            <div className="flex flex-wrap gap-2">
              <button className="btn btn-danger" onClick={() => act(u.id, u.status === "active" ? "suspend" : "restore", u.email)}>{u.status === "active" ? "Suspend" : "Restore"}</button>
              <button className="btn" onClick={() => act(u.id, "revoke", u.email)}>Revoke sessions</button>
              <button className="btn" onClick={() => act(u.id, "reset_link", u.email)}>Reset link</button>
            </div>
          )}
        </div>
      ))}
    </Panel>
  );
}

export function Devices() {
  const { data, error, loading, reload } = useLoad("owner/devices");
  const { message, run } = useAction();
  const send = (id: string, action: string) => {
    const payload = action === "show_message" ? window.prompt("Message to show on the device:") : "";
    if (payload === null || (action === "remove" && !window.confirm("Remove this device record?"))) return;
    run(() => api("owner/devices", { id, action, payload }), action === "remove" ? "Removed" : "Saved").then(reload);
  };
  return (
    <Panel title="Devices" action={<button className="btn" onClick={reload}>Refresh</button>}>
      <p className="muted text-sm">Requests run only after approval on the device. There is no remote shell. For USB or wireless ADB, use tools/cadence-adb.sh.</p>
      <Note text={message} />
      <State loading={loading && !data} error={error} empty={data && !data.devices.length ? "No devices yet. In the app open Settings › Account & Sync and sign in." : ""} />
      {data?.devices.map((d: Json) => (
        <div key={d.id} className="row space-y-2 text-sm">
          <p><b>{d.model}</b> <span className="tag">{d.environment}</span> <span className="tag">{d.allowCommands ? "management allowed" : "management off"}</span></p>
          <p className="muted">{d.email} · Android {d.androidVersion} (API {d.apiLevel}) · Cadence {d.appVersion} · seen {when(d.lastSeenAt)}</p>
          <div className="flex flex-wrap gap-2">
            {data.types.map((t: string) => <button key={t} className="btn" disabled={!d.allowCommands} onClick={() => send(d.id, t)}>{t.replaceAll("_", " ")}</button>)}
            <button className="btn" onClick={() => send(d.id, "environment")}>Toggle test/production</button>
            <button className="btn btn-danger" onClick={() => send(d.id, "remove")}>Remove</button>
          </div>
          {d.commands.map((c: Json) => <p key={c.id} className="text-xs">• {c.type}: <b>{c.status}</b> {c.result}</p>)}
          {d.diagnostics && <details><summary className="cursor-pointer font-semibold">Diagnostics</summary><pre className="max-h-60 overflow-auto text-xs whitespace-pre-wrap">{d.diagnostics}</pre></details>}
        </div>
      ))}
    </Panel>
  );
}

export function Platform() {
  const { data, error, loading, reload } = useLoad("owner/platform");
  const { message, busy, run } = useAction();
  const act = async (body: Record<string, unknown>) => {
    const ok = await run(() => api("owner/platform", body), "Saved");
    reload();
    return ok;
  };
  if (!data) return <State loading={loading} error={error} />;
  const maintenance = data.flags.find((f: Json) => f.key === "maintenance")?.enabled;
  return (
    <div className="space-y-4">
      <Note text={message} />
      <Panel title="Maintenance">
        <p className="muted text-sm">While on, only the owner can make changes.</p>
        <button className={`btn ${maintenance ? "" : "btn-danger"}`} onClick={() => window.confirm(maintenance ? "Reopen the platform?" : "Put the whole platform into maintenance?") && act({ action: "flag", key: "maintenance", enabled: !maintenance, description: "Blocks non-owner writes" })}>
          {maintenance ? "Turn maintenance off" : "Turn maintenance on"}
        </button>
      </Panel>
      <Panel title="Feature flags">
        {data.flags.map((f: Json) => (
          <div key={f.key} className="row flex items-center justify-between gap-2 text-sm">
            <span><b>{f.key}</b><br /><span className="muted">{f.description}</span></span>
            <button className="btn" aria-pressed={f.enabled} onClick={() => act({ action: "flag", key: f.key, enabled: !f.enabled })}>{f.enabled ? "On" : "Off"}</button>
          </div>
        ))}
        <Form busy={busy} submit="Add flag" onSubmit={(v) => act({ action: "flag", ...v, enabled: false })} fields={[{ name: "key", label: "Key" }, { name: "description", label: "Description", optional: true }]} />
      </Panel>
      <Panel title="Announcements">
        {data.announcements.map((a: Json) => (
          <div key={a.id} className="row flex items-center justify-between gap-2 text-sm">
            <span>{a.message} <span className="tag">{a.active ? "live" : "retracted"}</span></span>
            {a.active && <button className="btn" onClick={() => act({ action: "retract", id: a.id })}>Retract</button>}
          </div>
        ))}
        <Form busy={busy} submit="Publish announcement" onSubmit={(v) => window.confirm("Show this to everyone?") ? act({ action: "announce", ...v }) : undefined} fields={[{ name: "message", label: "Message" }]} />
      </Panel>
      <Panel title="Releases">
        <p className="muted text-sm">A release records an artifact and its checksum. It does not change apps already installed. Stable releases must be signed with your own keystore.</p>
        {data.releases.map((r: Json) => (
          <div key={r.id} className="row space-y-1 text-sm">
            <p><b>{r.version}</b> <span className="tag">{r.channel}</span> <span className="tag">{r.status}</span></p>
            <p className="muted font-mono text-xs">{r.sha256 || "no checksum"} {r.url}</p>
            <div className="flex gap-2">
              {r.status !== "published" && <button className="btn btn-ink" onClick={() => window.confirm(`Publish ${r.version} to ${r.channel}?`) && act({ action: "publish", id: r.id })}>Publish</button>}
              {r.status === "published" && <button className="btn btn-danger" onClick={() => window.confirm("Withdraw this release?") && act({ action: "withdraw", id: r.id })}>Withdraw (roll back)</button>}
            </div>
          </div>
        ))}
        <Form busy={busy} submit="Save draft release" onSubmit={(v) => act({ action: "release", ...v })} fields={[
          { name: "version", label: "Version" }, { name: "channel", label: "Channel (test, beta, stable)", value: "test" },
          { name: "url", label: "Artifact URL (https)", optional: true }, { name: "sha256", label: "SHA-256", optional: true },
          { name: "notes", label: "Release notes", multiline: true, optional: true },
        ]} />
      </Panel>
      <Panel title="User reports">
        {!data.reports.length && <p className="muted text-sm">No reports.</p>}
        {data.reports.map((r: Json) => (
          <div key={r.id} className="row text-sm">
            <p><b>{r.subject}</b> <span className="tag">{r.status}</span></p>
            <p className="whitespace-pre-wrap">{r.body}</p>
            {r.status === "open" && <button className="btn mt-1" onClick={() => act({ action: "resolve_report", id: r.id })}>Resolve</button>}
          </div>
        ))}
      </Panel>
    </div>
  );
}
