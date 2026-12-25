"use client";

import { useEffect, useState } from "react";
import { api, Form, Note, Panel, State, useAction, useLoad } from "@/components/client";

export default function AccountPage() {
  const me = useLoad("auth/me");
  const status = useLoad("status");
  const user = me.data?.user;
  const sessions = useLoad(user ? "account/sessions" : null);
  const devices = useLoad(user ? "devices" : null);
  const { message, busy, run } = useAction();
  const [mode, setMode] = useState<"login" | "register" | "forgot" | "claim">("login");
  const [link, setLink] = useState<{ kind: string; token: string } | null>(null);
  const [mfa, setMfa] = useState<{ secret: string; uri: string } | null>(null);
  const [codes, setCodes] = useState<string[]>([]);

  useEffect(() => {
    const match = window.location.hash.match(/^#(reset|verify)=([\w-]+)$/);
    if (!match) return;
    setLink({ kind: match[1], token: match[2] });
    window.history.replaceState(null, "", window.location.pathname);
  }, []);

  const act = async (work: () => Promise<unknown>, done?: string) => {
    const ok = await run(work, done);
    me.reload();
    return ok;
  };

  if (me.loading && !me.data) return <State loading error="" />;

  return (
    <div className="mx-auto max-w-xl space-y-4">
      <Note text={message} />
      {me.error && <State loading={false} error={me.error} />}
      {link && (
        <Panel title={link.kind === "reset" ? "Choose a new password" : "Verify your email"}>
          <Form
            busy={busy}
            submit={link.kind === "reset" ? "Set password" : "Verify"}
            fields={link.kind === "reset" ? [{ name: "password", label: "New password (12+ characters)", type: "password", auto: "new-password" }] : []}
            onSubmit={async (v) => {
              if (await act(async () => (await api(`auth/${link.kind}`, { ...v, token: link.token })).message)) setLink(null);
              return true;
            }}
          />
        </Panel>
      )}

      {!user ? (
        <Panel title={{ login: "Sign in", register: "Create account", forgot: "Reset password", claim: "Claim ownership" }[mode]}>
          <div className="flex flex-wrap gap-2">
            {(["login", "register", "forgot", ...(status.data && !status.data.ownerClaimed ? ["claim" as const] : [])] as const).map((m) => (
              <button key={m} className={`btn ${mode === m ? "btn-ink" : ""}`} onClick={() => setMode(m)}>
                {{ login: "Sign in", register: "Register", forgot: "Forgot", claim: "Owner setup" }[m]}
              </button>
            ))}
          </div>
          {mode === "login" && (
            <Form key="login" busy={busy} submit="Sign in" onSubmit={(v) => act(() => api("auth/login", v), "Signed in")} fields={[
              { name: "email", label: "Email", type: "email", auto: "username" },
              { name: "password", label: "Password", type: "password", auto: "current-password" },
              { name: "code", label: "Authenticator or recovery code (if enabled)", optional: true, auto: "one-time-code" },
            ]} />
          )}
          {mode === "register" && (
            <Form key="register" busy={busy} submit="Create account" onSubmit={(v) => act(async () => (await api("auth/register", v)).message)} fields={[
              { name: "email", label: "Email", type: "email", auto: "email" },
              { name: "password", label: "Password (12+ characters)", type: "password", auto: "new-password" },
            ]} />
          )}
          {mode === "forgot" && (
            <Form key="forgot" busy={busy} submit="Send reset link" onSubmit={(v) => act(async () => (await api("auth/forgot", v)).message)} fields={[{ name: "email", label: "Email", type: "email" }]} />
          )}
          {mode === "claim" && (
            <>
              <p className="muted text-sm">
                {status.data?.claimConfigured
                  ? "Enter the setup token stored on the server. This creates the single owner account and can only be done once."
                  : "First add a secret named CADENCE_OWNER_SETUP_TOKEN (24+ random characters) to the server environment, then restart."}
              </p>
              <Form key="claim" busy={busy} submit="Claim ownership" onSubmit={(v) => act(async () => (await api("owner/claim", v)).message)} fields={[
                { name: "token", label: "Setup token", type: "password" },
                { name: "password", label: "New owner password (12+ characters)", type: "password", auto: "new-password" },
              ]} />
            </>
          )}
        </Panel>
      ) : (
        <>
          <Panel title="Profile" action={<button className="btn" onClick={() => act(() => api("auth/logout", {}), "Signed out")}>Sign out</button>}>
            <p className="text-sm font-semibold">{user.email} <span className="tag">{user.role}</span> {user.mfa && <span className="tag">MFA on</span>}</p>
            {!user.emailVerified && <p className="muted text-sm">Email not verified{me.data.mail ? "." : " (this server has no email delivery configured)."}</p>}
          </Panel>

          <Panel title="Authenticator">
            {codes.length > 0 ? (
              <div className="ink p-4 text-sm">
                <p className="font-bold">Save these recovery codes now. They are shown once.</p>
                <pre className="mt-2 font-mono">{codes.join("\n")}</pre>
              </div>
            ) : user.mfa ? (
              <p className="muted text-sm">Multi-factor authentication is enabled.</p>
            ) : mfa ? (
              <>
                <p className="text-sm">Add this key to your authenticator app, then enter the code it shows.</p>
                <p className="row font-mono text-sm break-all">{mfa.secret}</p>
                <a className="btn inline-block" href={mfa.uri}>Open in authenticator</a>
                <Form busy={busy} submit="Enable" fields={[{ name: "code", label: "6-digit code", auto: "one-time-code" }]}
                  onSubmit={(v) => act(async () => { setCodes((await api("account/mfa/enable", v)).recoveryCodes); setMfa(null); }, "Authenticator enabled")} />
              </>
            ) : (
              <Form busy={busy} submit="Set up" fields={[{ name: "password", label: "Confirm your password", type: "password", auto: "current-password" }]}
                onSubmit={(v) => act(async () => { setMfa(await api("account/mfa/setup", v)); }, "Scan or copy the key")} />
            )}
          </Panel>

          <Panel title="Sessions">
            <State loading={sessions.loading} error={sessions.error} />
            {sessions.data?.sessions.map((s: { id: string; client: string; userAgent: string; current: boolean; lastSeenAt: string }) => (
              <div key={s.id} className="row flex items-center justify-between gap-2 text-sm">
                <span><b>{s.client}</b> {s.current && <span className="tag">this one</span>}<br /><span className="muted text-xs">{new Date(s.lastSeenAt).toLocaleString()} · {s.userAgent.slice(0, 60)}</span></span>
                {!s.current && <button className="btn btn-danger" onClick={() => run(() => api("account/sessions/revoke", { id: s.id }), "Session revoked").then(sessions.reload)}>Revoke</button>}
              </div>
            ))}
          </Panel>

          <Panel title="Devices">
            <State loading={devices.loading} error={devices.error} empty={devices.data?.devices.length ? "" : "Sign in from the Android app to register a device."} />
            {devices.data?.devices.map((d: { id: string; model: string; androidVersion: string; apiLevel: number; appVersion: string }) => (
              <div key={d.id} className="row flex items-center justify-between gap-2 text-sm">
                <span><b>{d.model}</b><br /><span className="muted">Android {d.androidVersion} (API {d.apiLevel}) · Cadence {d.appVersion}</span></span>
                <button className="btn btn-danger" onClick={() => window.confirm("Remove this device?") && run(() => api("devices/remove", { id: d.id })).then(devices.reload)}>Remove</button>
              </div>
            ))}
          </Panel>

          <Panel title="Password">
            <Form busy={busy} submit="Change password" onSubmit={(v) => act(async () => (await api("account/password", v)).message)} fields={[
              { name: "password", label: "Current password", type: "password", auto: "current-password" },
              { name: "newPassword", label: "New password", type: "password", auto: "new-password" },
            ]} />
          </Panel>

          <Panel title="Help and feedback">
            <Form busy={busy} submit="Send" onSubmit={(v) => run(async () => (await api("account/report", v)).message)} fields={[
              { name: "subject", label: "Subject" }, { name: "body", label: "What happened?", multiline: true },
            ]} />
          </Panel>

          <Panel title="Your data">
            <button className="btn" onClick={() => run(async () => {
              const blob = new Blob([JSON.stringify(await api("account/export"), null, 2)], { type: "application/json" });
              const a = document.createElement("a");
              a.href = URL.createObjectURL(blob);
              a.download = "cadence-account.json";
              a.click();
              URL.revokeObjectURL(a.href);
            }, "Export downloaded")}>Export my data</button>
            {user.role !== "owner" && (
              <Form busy={busy} submit="Delete account permanently" fields={[{ name: "password", label: "Password", type: "password" }]}
                onSubmit={(v) => window.confirm("Delete your account and synced data?") ? act(() => api("account/delete", v), "Account deleted") : undefined} />
            )}
          </Panel>
        </>
      )}
    </div>
  );
}
