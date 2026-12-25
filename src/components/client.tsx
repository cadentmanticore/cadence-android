"use client";

import { useCallback, useEffect, useState, type FormEvent, type ReactNode } from "react";

export class ApiError extends Error {
  constructor(public status: number, message: string) {
    super(message);
  }
}

// eslint-disable-next-line @typescript-eslint/no-explicit-any
export type Json = any;

async function raw(path: string, body?: unknown, method?: string): Promise<Json> {
  const response = await fetch(`/api/v1/${path}`, {
    method: method ?? (body === undefined ? "GET" : "POST"),
    headers: body === undefined ? undefined : { "Content-Type": "application/json", "x-cadence": "1" },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new ApiError(response.status, data.error ?? `Request failed (${response.status})`);
  return data;
}

/** Calls the API; when the server asks for confirmation (428) it prompts for a fresh code and retries. */
export async function api(path: string, body?: unknown, method?: string): Promise<Json> {
  try {
    return await raw(path, body, method);
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 428) throw error;
    const code = window.prompt("Sensitive action. Enter the current code from your authenticator:");
    if (!code) throw new ApiError(428, "Cancelled");
    await raw("auth/elevate", { code });
    return raw(path, body, method);
  }
}

export function useLoad(path: string | null) {
  const [data, setData] = useState<Json>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(Boolean(path));
  const [tick, setTick] = useState(0);
  useEffect(() => {
    if (!path) return;
    let live = true;
    setLoading(true);
    api(path)
      .then((d) => live && (setData(d), setError("")))
      .catch((e) => live && (setData(null), setError(e.message)))
      .finally(() => live && setLoading(false));
    return () => { live = false; };
  }, [path, tick]);
  return { data, error, loading, reload: useCallback(() => setTick((t) => t + 1), []) };
}

export function useAction() {
  const [message, setMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const run = useCallback(async (work: () => Promise<unknown>, done = "Done") => {
    setBusy(true);
    setMessage("");
    try {
      const result = await work();
      setMessage(typeof result === "string" ? result : done);
      return true;
    } catch (e) {
      setMessage((e as Error).message);
      return false;
    } finally {
      setBusy(false);
    }
  }, []);
  return { message, busy, run };
}

export const Note = ({ text }: { text: string }) => (text ? <p role="status" className="row text-sm font-medium">{text}</p> : null);

export function State({ loading, error, empty }: { loading: boolean; error: string; empty?: string }) {
  if (loading) return <p className="muted animate-pulse p-3 text-sm">Loading…</p>;
  if (error) return <p role="alert" className="row text-sm text-rose-800">{error}</p>;
  return empty ? <p className="muted p-3 text-sm">{empty}</p> : null;
}

export function Panel({ title, action, children }: { title: string; action?: ReactNode; children: ReactNode }) {
  return (
    <section className="glass space-y-3 p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-lg font-bold">{title}</h2>
        {action}
      </div>
      {children}
    </section>
  );
}

export type FieldDef = { name: string; label: string; type?: string; multiline?: boolean; optional?: boolean; value?: string; auto?: string };

export function Form({ fields, submit, onSubmit, busy }: { fields: FieldDef[]; submit: string; busy?: boolean; onSubmit: (v: Record<string, string>) => Promise<boolean> | void }) {
  async function send(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const values = Object.fromEntries(new FormData(form)) as Record<string, string>;
    if (await onSubmit(values)) form.reset();
  }
  return (
    <form onSubmit={send} className="space-y-2">
      {fields.map((f) => (
        <label key={f.name} className="block text-sm font-semibold">
          {f.label}
          {f.multiline ? (
            <textarea name={f.name} defaultValue={f.value} required={!f.optional} className="input mt-1" rows={3} />
          ) : (
            <input name={f.name} type={f.type ?? "text"} defaultValue={f.value} required={!f.optional} autoComplete={f.auto ?? "off"} className="input mt-1" />
          )}
        </label>
      ))}
      <button className="btn btn-ink" disabled={busy}>{submit}</button>
    </form>
  );
}
