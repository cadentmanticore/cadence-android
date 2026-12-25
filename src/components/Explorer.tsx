"use client";

import { useMemo, useState } from "react";
import { useLoad } from "./client";

export type Entry = {
  id: string; name: string; description: string; category: string; subcategory?: string; platforms?: string; minApi?: number;
  permissions?: string[]; dependencies?: string[]; options?: string; default?: string; availability?: string; status: string; test: string;
  limitations?: string; route?: string;
};

const PAGE = 60;

function download(name: string, text: string, type: string) {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(new Blob([text], { type }));
  a.download = name;
  a.click();
  URL.revokeObjectURL(a.href);
}

const csvCell = (v: unknown) => `"${String(v ?? "").replace(/^([=+\-@])/, "'$1").replace(/"/g, '""')}"`;

export default function Explorer({ entries }: { entries: Entry[] }) {
  const [query, setQuery] = useState("");
  const [category, setCategory] = useState("");
  const [status, setStatus] = useState("");
  const [page, setPage] = useState(0);
  const [open, setOpen] = useState("");
  const [diff, setDiff] = useState("");
  const flags = useLoad("status");

  const shown = useMemo(() => {
    const q = query.trim().toLowerCase();
    return entries.filter((e) => (!category || e.category === category) && (!status || e.status === status) && (!q || `${e.name} ${e.description} ${e.id}`.toLowerCase().includes(q)));
  }, [entries, query, category, status]);
  const counts = useMemo(() => entries.reduce<Record<string, number>>((m, e) => ((m[e.status] = (m[e.status] ?? 0) + 1), m), {}), [entries]);
  const categories = useMemo(() => [...new Set(entries.map((e) => e.category))].sort(), [entries]);
  const pages = Math.max(1, Math.ceil(shown.length / PAGE));
  const current = Math.min(page, pages - 1);

  async function compare(file?: File) {
    if (!file) return;
    try {
      const old = JSON.parse(await file.text()) as Entry[];
      const before = new Map(old.map((e) => [e.id, e]));
      const now = new Set(entries.map((e) => e.id));
      const added = entries.filter((e) => !before.has(e.id)).map((e) => `+ ${e.name}`);
      const removed = old.filter((e) => !now.has(e.id)).map((e) => `- ${e.name}`);
      const changed = entries.filter((e) => before.has(e.id) && before.get(e.id)!.status !== e.status).map((e) => `~ ${e.name}: ${before.get(e.id)!.status} → ${e.status}`);
      setDiff([`${added.length} added, ${removed.length} removed, ${changed.length} changed status`, ...added, ...removed, ...changed].join("\n"));
    } catch {
      setDiff("That file is not a catalogue export.");
    }
  }

  return (
    <div className="space-y-4">
      <section className="ink p-5">
        <h1 className="text-2xl font-black">Feature Explorer</h1>
        <p className="mt-1 text-sm text-white/70">{entries.length} real entries. Target: 5,000. Nothing here is padded to reach it.</p>
        <div className="mt-3 flex flex-wrap gap-2">
          {Object.entries(counts).map(([s, n]) => (
            <button key={s} onClick={() => { setStatus(status === s ? "" : s); setPage(0); }} className={`rounded-full px-3 py-1.5 text-xs font-semibold ${status === s ? "bg-white text-black" : "bg-white/10"}`}>{s}: {n}</button>
          ))}
        </div>
      </section>
      <div className="glass grid gap-2 p-3 sm:grid-cols-[1fr_auto_auto]">
        <input aria-label="Search features" className="input" placeholder="Search name, description or ID" value={query} onChange={(e) => { setQuery(e.target.value); setPage(0); }} />
        <select aria-label="Category" className="input" value={category} onChange={(e) => { setCategory(e.target.value); setPage(0); }}>
          <option value="">All categories</option>
          {categories.map((c) => <option key={c}>{c}</option>)}
        </select>
        <div className="flex flex-wrap gap-2">
          <button className="btn" onClick={() => download("cadence-catalog.json", JSON.stringify(shown, null, 1), "application/json")}>JSON</button>
          <button className="btn" onClick={() => download("cadence-catalog.csv", [["id", "name", "category", "status", "test", "description"].join(","), ...shown.map((e) => [e.id, e.name, e.category, e.status, e.test, e.description].map(csvCell).join(","))].join("\n"), "text/csv")}>CSV</button>
          <label className="btn">Compare<input type="file" accept="application/json" className="sr-only" onChange={(e) => compare(e.target.files?.[0])} /></label>
        </div>
      </div>
      {diff && <pre className="row max-h-60 overflow-auto text-xs whitespace-pre-wrap">{diff}</pre>}
      <p className="muted text-sm">{shown.length} matching</p>
      <ul className="grid gap-2 md:grid-cols-2">
        {shown.slice(current * PAGE, (current + 1) * PAGE).map((e) => (
          <li key={e.id} className="row">
            <button className="w-full cursor-pointer text-left" aria-expanded={open === e.id} onClick={() => setOpen(open === e.id ? "" : e.id)}>
              <span className="font-bold">{e.name}</span>
              <span className="mt-1 flex flex-wrap gap-1"><span className="tag">{e.category}</span><span className="tag">{e.status}</span></span>
            </button>
            {open === e.id && (
              <dl className="mt-3 space-y-1 text-sm">
                {[
                  ["Description", e.description], ["ID", e.id], ["Subcategory", e.subcategory], ["Testing", e.test],
                  ["Platforms", `${e.platforms} (Android API ${e.minApi ?? 26}+)`], ["Availability", e.availability],
                  ["Permissions", e.permissions?.join(", ") || "none"], ["Depends on", e.dependencies?.join(", ") || "nothing"],
                  ["Options", e.options || "none"], ["Default", e.default || "-"], ["Limitations", e.limitations || "none recorded"],
                  ["Enabled", flags.data?.flags?.[e.id] === false ? "Disabled by server flag" : e.status.startsWith("Implemented") ? "Available" : "Not operational"],
                  ["Open in", e.route ? (e.route.startsWith("/") ? e.route : `Android app › ${e.route}`) : "-"],
                ].map(([k, v]) => <div key={k}><dt className="inline font-semibold">{k}: </dt><dd className="inline">{v}</dd></div>)}
                {e.route?.startsWith("/") && <a className="btn mt-2 inline-block" href={e.route}>Open</a>}
              </dl>
            )}
          </li>
        ))}
      </ul>
      <div className="flex items-center justify-center gap-3">
        <button className="btn" disabled={current === 0} onClick={() => setPage(current - 1)}>Previous</button>
        <span className="text-sm font-semibold">{current + 1} / {pages}</span>
        <button className="btn" disabled={current >= pages - 1} onClick={() => setPage(current + 1)}>Next</button>
      </div>
    </div>
  );
}
