"use client";

import { useMemo, useState } from "react";

export default function Gestures({ surfaces, kinds, actions }: { surfaces: string[]; kinds: string[]; actions: string[] }) {
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);
  const all = useMemo(() => surfaces.flatMap((s) => kinds.flatMap((k) => actions.map((a) => `${s} · ${k} → ${a}`))), [surfaces, kinds, actions]);
  const words = query.toLowerCase().split(/\s+/).filter(Boolean);
  const shown = words.length ? all.filter((row) => words.every((w) => row.toLowerCase().includes(w))) : all;
  const pages = Math.max(1, Math.ceil(shown.length / 100));
  const current = Math.min(page, pages - 1);
  return (
    <div className="space-y-4">
      <section className="ink p-5">
        <h1 className="text-2xl font-black">Gesture catalogue</h1>
        <p className="mt-1 text-sm text-white/70">{all.length.toLocaleString("en-US")} assignable combinations: {surfaces.length} surfaces × {kinds.length} gestures × {actions.length} actions. These are options you can assign, not {all.length.toLocaleString("en-US")} separate features.</p>
      </section>
      <input aria-label="Search gestures" className="input" placeholder="e.g. pill two-finger volume" value={query} onChange={(e) => { setQuery(e.target.value); setPage(0); }} />
      <p className="muted text-sm">{shown.length.toLocaleString("en-US")} matching</p>
      <ul className="grid gap-1 md:grid-cols-2">{shown.slice(current * 100, current * 100 + 100).map((row) => <li key={row} className="row text-sm">{row}</li>)}</ul>
      <div className="flex items-center justify-center gap-3">
        <button className="btn" disabled={current === 0} onClick={() => setPage(current - 1)}>Previous</button>
        <span className="text-sm font-semibold">{current + 1} / {pages}</span>
        <button className="btn" disabled={current >= pages - 1} onClick={() => setPage(current + 1)}>Next</button>
      </div>
    </div>
  );
}
