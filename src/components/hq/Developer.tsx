"use client";

import { useEffect, useState } from "react";
import { api, Form, Json, Note, Panel, State, useAction, useLoad } from "@/components/client";
import Editor from "./Editor";

export type DevProps = { repo: Json; repoError: string; branch: string; setBranch: (b: string) => void };

function BranchPicker({ repo, branch, setBranch }: DevProps) {
  const { data } = useLoad("gh/branches");
  return (
    <label className="block text-sm font-semibold">
      Branch
      <select className="input mt-1" value={branch} onChange={(e) => setBranch(e.target.value)}>
        {(data?.branches ?? [{ name: repo.defaultBranch }]).map((b: Json) => <option key={b.name} value={b.name}>{b.name}{b.protected ? " (protected)" : ""}</option>)}
      </select>
    </label>
  );
}

const base64 = (buffer: ArrayBuffer) => {
  let s = "";
  new Uint8Array(buffer).forEach((b) => (s += String.fromCharCode(b)));
  return btoa(s);
};

export function Files(props: DevProps) {
  const { repo, repoError, branch } = props;
  if (!repo) return <State loading={!repoError} error={repoError} />;
  return <FileManager key={branch} {...props} />;
}

function FileManager(props: DevProps) {
  const { repo, branch } = props;
  const tree = useLoad(`gh/tree?ref=${encodeURIComponent(branch)}`);
  const [dir, setDir] = useState("");
  const [filter, setFilter] = useState("");
  const [path, setPath] = useState("");
  const [text, setText] = useState("");
  const [original, setOriginal] = useState("");
  const [meta, setMeta] = useState<Json>(null);
  const [history, setHistory] = useState<Json[] | null>(null);
  const { message, busy, run } = useAction();
  const dirty = text !== original;
  const files: { path: string; size: number }[] = tree.data?.files ?? [];

  useEffect(() => {
    if (!dirty) return;
    const warn = (e: BeforeUnloadEvent) => e.preventDefault();
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [dirty]);

  const prefix = dir ? `${dir}/` : "";
  const inside = files.filter((f) => f.path.startsWith(prefix));
  const folders = [...new Set(inside.map((f) => f.path.slice(prefix.length)).filter((p) => p.includes("/")).map((p) => p.split("/")[0]))].sort();
  const here = filter
    ? files.filter((f) => f.path.toLowerCase().includes(filter.toLowerCase())).slice(0, 100)
    : inside.filter((f) => !f.path.slice(prefix.length).includes("/"));

  const open = (next: string, ref = branch) => {
    if (dirty && !window.confirm("Discard unsaved changes?")) return;
    run(async () => {
      const file = await api(`gh/file?ref=${encodeURIComponent(ref)}&path=${encodeURIComponent(next)}`);
      setPath(next);
      setMeta(file);
      setText(file.content);
      setOriginal(file.content);
      setHistory(null);
    }, "");
  };

  async function commit(summary: string, changes: Json[]) {
    const message = window.prompt("Commit message:", summary);
    if (!message) return false;
    let confirm: string | undefined;
    if (branch === repo.defaultBranch) {
      confirm = window.prompt(`This commits directly to “${branch}”. Type the branch name to confirm, or cancel and create a branch in the Git tab.`) ?? "";
      if (!confirm) return false;
    }
    const ok = await run(() => api("gh/commit", { branch, message, changes, expectedHead: tree.data.head, confirm }), "Committed");
    if (ok) tree.reload();
    return ok;
  }

  const under = (target: string) => files.filter((f) => f.path === target || f.path.startsWith(`${target}/`)).map((f) => f.path);

  async function move(source: string, copy: boolean) {
    const to = window.prompt(`${copy ? "Copy" : "Rename or move"} “${source}” to:`, source);
    if (!to || to === source) return;
    const changes = under(source).flatMap((from) => {
      const target = to + from.slice(source.length);
      return copy ? [{ path: target, from }] : [{ path: target, from }, { path: from, delete: true }];
    });
    if (await commit(`${copy ? "Copy" : "Move"} ${source} to ${to}`, changes) && source === path) setPath("");
  }

  async function remove(target: string) {
    const all = under(target);
    if (!window.confirm(`Delete ${all.length} file(s) under “${target}”? History is kept and it can be restored.`)) return;
    if (await commit(`Delete ${target}`, all.map((p) => ({ path: p, delete: true }))) && target === path) setPath("");
  }

  return (
    <div className="space-y-4">
      <Panel title="Project files" action={<button className="btn" onClick={tree.reload}>Reload</button>}>
        <BranchPicker {...props} />
        <Note text={message} />
        <State loading={tree.loading} error={tree.error} />
        <input aria-label="Search files" className="input" placeholder="Search all file paths" value={filter} onChange={(e) => setFilter(e.target.value)} />
        <p className="text-sm font-semibold">
          <button className="underline" onClick={() => setDir("")}>root</button>
          {dir.split("/").filter(Boolean).map((part, i, all) => <span key={i}> / <button className="underline" onClick={() => setDir(all.slice(0, i + 1).join("/"))}>{part}</button></span>)}
        </p>
        {dir && <div className="flex gap-2"><button className="btn" onClick={() => move(dir, false)}>Rename folder</button><button className="btn btn-danger" onClick={() => remove(dir)}>Delete folder</button></div>}
        <ul className="max-h-72 space-y-1 overflow-auto">
          {!filter && folders.map((f) => <li key={f}><button className="row w-full text-left text-sm font-semibold" onClick={() => setDir(prefix + f)}>📁 {f}</button></li>)}
          {here.map((f) => (
            <li key={f.path}><button className="row flex w-full justify-between gap-2 text-left text-sm" onClick={() => open(f.path)}><span>{filter ? f.path : f.path.slice(prefix.length)}</span><span className="muted shrink-0">{f.size} B</span></button></li>
          ))}
        </ul>
        <div className="flex flex-wrap gap-2">
          <button className="btn" onClick={() => {
            const name = window.prompt("New file path (folders are created automatically):", prefix);
            if (!name) return;
            if (files.some((f) => f.path === name)) return window.alert("That file already exists.");
            commit(`Create ${name}`, [{ path: name, content: "" }]);
          }}>New file or folder</button>
          <label className="btn">Upload
            <input type="file" className="sr-only" onChange={async (e) => {
              const file = e.target.files?.[0];
              e.target.value = "";
              if (!file) return;
              if (file.size > 3_000_000) return window.alert("Uploads are limited to 3 MB.");
              const target = prefix + file.name;
              if (files.some((f) => f.path === target) && !window.confirm(`Replace ${target}?`)) return;
              commit(`Upload ${target}`, [{ path: target, content: base64(await file.arrayBuffer()), encoding: "base64" }]);
            }} />
          </label>
        </div>
      </Panel>

      {path && meta && (
        <Panel title={path.split("/").pop()!} action={<button className="btn" onClick={() => (!dirty || window.confirm("Discard unsaved changes?")) && (setPath(""), setText(""), setOriginal(""))}>Close</button>}>
          <p className="muted font-mono text-xs">{path}{dirty ? " · unsaved" : ""}</p>
          {meta.binary ? <p className="text-sm">Binary or very large file. <a className="underline" href={meta.downloadUrl}>Download</a></p> : <Editor value={text} onChange={setText} />}
          <div className="flex flex-wrap gap-2">
            {!meta.binary && <button className="btn btn-ink" disabled={!dirty || busy} onClick={async () => { if (await commit(`Edit ${path}`, [{ path, content: text }])) setOriginal(text); }}>Commit changes</button>}
            {!meta.binary && <button className="btn" onClick={() => {
              const a = document.createElement("a");
              a.href = URL.createObjectURL(new Blob([text]));
              a.download = path.split("/").pop()!;
              a.click();
              URL.revokeObjectURL(a.href);
            }}>Download</button>}
            <button className="btn" onClick={() => move(path, false)}>Rename / move</button>
            <button className="btn" onClick={() => move(path, true)}>Copy</button>
            <button className="btn" onClick={() => run(async () => setHistory((await api(`gh/commits?ref=${encodeURIComponent(branch)}&path=${encodeURIComponent(path)}`)).commits), "")}>History</button>
            <button className="btn btn-danger" onClick={() => remove(path)}>Delete</button>
          </div>
          {history?.map((c) => (
            <div key={c.sha} className="row flex items-center justify-between gap-2 text-xs">
              <span><b>{c.message.split("\n")[0]}</b><br />{c.author} · {new Date(c.date).toLocaleString()} · {c.sha.slice(0, 8)}</span>
              <button className="btn" onClick={() => run(async () => {
                // Loads the old version into the editor; committing it is a new, reversible commit.
                const old = await api(`gh/file?ref=${c.sha}&path=${encodeURIComponent(path)}`);
                setText(old.content);
              }, "Old version loaded. Review and commit to restore.")}>Restore</button>
            </div>
          ))}
        </Panel>
      )}
    </div>
  );
}

function Diff({ files }: { files: Json[] }) {
  return (
    <div className="space-y-2">
      {files.map((f) => (
        <details key={f.name} className="row text-xs">
          <summary className="cursor-pointer font-semibold">{f.status} · {f.name}</summary>
          <pre className="mt-2 max-h-80 overflow-auto font-mono">
            {f.patch.split("\n").map((l: string, i: number) => <div key={i} className={l.startsWith("+") ? "text-emerald-800" : l.startsWith("-") ? "text-rose-800" : ""}>{l || " "}</div>)}
          </pre>
        </details>
      ))}
      {!files.length && <p className="muted text-sm">No file changes.</p>}
    </div>
  );
}

export function Git(props: DevProps) {
  if (!props.repo) return <State loading={!props.repoError} error={props.repoError} />;
  return <GitTools {...props} />;
}

function GitTools(props: DevProps) {
  const { repo, branch, setBranch } = props;
  const commits = useLoad(`gh/commits?ref=${encodeURIComponent(branch)}`);
  const pulls = useLoad("gh/pulls");
  const tags = useLoad("gh/tags");
  const { message, busy, run } = useAction();
  const [diff, setDiff] = useState<{ title: string; files: Json[] } | null>(null);
  return (
    <div className="space-y-4">
      <Note text={message} />
      <Panel title="Branches">
        <BranchPicker {...props} />
        <Form busy={busy} submit={`Create branch from ${branch}`} fields={[{ name: "name", label: "New branch name" }]}
          onSubmit={async (v) => { const ok = await run(() => api("gh/branches", { name: v.name, from: branch }), "Branch created"); if (ok) setBranch(v.name); return ok; }} />
        {branch !== repo.defaultBranch && (
          <div className="flex flex-wrap gap-2">
            <button className="btn" onClick={() => run(async () => {
              const c = await api(`gh/compare?base=${encodeURIComponent(repo.defaultBranch)}&head=${encodeURIComponent(branch)}`);
              setDiff({ title: `${c.ahead} ahead, ${c.behind} behind (${c.status})`, files: c.files });
            }, "")}>Compare with {repo.defaultBranch} (check conflicts)</button>
            <button className="btn btn-ink" onClick={() => {
              const title = window.prompt("Pull request title:", branch);
              if (title) run(() => api("gh/pulls", { title, head: branch, base: repo.defaultBranch }), "Pull request opened").then(pulls.reload);
            }}>Open pull request</button>
          </div>
        )}
      </Panel>
      {diff && <Panel title={diff.title} action={<button className="btn" onClick={() => setDiff(null)}>Close</button>}><Diff files={diff.files} /></Panel>}
      <Panel title="Commit history">
        <State loading={commits.loading} error={commits.error} />
        {commits.data?.commits.map((c: Json) => (
          <button key={c.sha} className="row block w-full text-left text-xs" onClick={() => run(async () => setDiff({ title: c.message.split("\n")[0], files: (await api(`gh/diff?sha=${c.sha}`)).files }), "")}>
            <b>{c.message.split("\n")[0]}</b><br />{c.author} · {new Date(c.date).toLocaleString()} · {c.sha.slice(0, 8)}
          </button>
        ))}
      </Panel>
      <Panel title="Pull requests">
        <State loading={pulls.loading} error={pulls.error} empty={pulls.data?.pulls.length ? "" : "No open pull requests."} />
        {pulls.data?.pulls.map((p: Json) => (
          <div key={p.number} className="row flex flex-wrap items-center justify-between gap-2 text-sm">
            <a className="underline" href={p.url} target="_blank" rel="noreferrer">#{p.number} {p.title} ({p.head} → {p.base})</a>
            <button className="btn" onClick={() => window.confirm(`Merge #${p.number} into ${p.base}?`) && run(() => api("gh/merge", { number: p.number }), "Merged").then(pulls.reload)}>Merge</button>
          </div>
        ))}
      </Panel>
      <Panel title="Tags">
        <State loading={tags.loading} error={tags.error} empty={tags.data?.tags.length ? "" : "No tags."} />
        <p className="text-sm">{tags.data?.tags.map((t: Json) => <span key={t.name} className="tag mr-1">{t.name}</span>)}</p>
        <Form busy={busy} submit={`Tag head of ${branch}`} fields={[{ name: "name", label: "Tag name (e.g. v3.0.0-alpha1)" }]}
          onSubmit={(v) => run(() => api("gh/tags", { name: v.name, branch }), "Tagged").then((ok) => (tags.reload(), ok))} />
        <p className="muted text-xs">Backup: every branch and tag stays on GitHub. <a className="underline" href={`${repo.url}/archive/refs/heads/${branch}.zip`}>Download a ZIP of {branch}</a></p>
      </Panel>
    </div>
  );
}

export function Builds(props: DevProps) {
  if (!props.repo) return <State loading={!props.repoError} error={props.repoError} />;
  return <BuildCenter {...props} />;
}

function BuildCenter(props: DevProps) {
  const runs = useLoad("gh/runs");
  const [selected, setSelected] = useState<number | null>(null);
  const detail = useLoad(selected ? `gh/run/${selected}` : null);
  const [log, setLog] = useState("");
  const { message, busy, run } = useAction();
  return (
    <div className="space-y-4">
      <Panel title="Start a build">
        <p className="muted text-sm">GitHub Actions runs the unit tests and builds the debug-signed test APK. Production signing is not configured in CI.</p>
        <BranchPicker {...props} />
        <Note text={message} />
        <button className="btn btn-ink" disabled={busy} onClick={() => run(() => api("gh/dispatch", { ref: props.branch }), "Build queued. Refresh in a few seconds.").then(runs.reload)}>Run tests and build</button>
      </Panel>
      <Panel title="Build history" action={<button className="btn" onClick={runs.reload}>Refresh</button>}>
        <State loading={runs.loading} error={runs.error} empty={runs.data?.runs.length ? "" : "No builds yet."} />
        {runs.data?.runs.map((r: Json) => (
          <button key={r.id} aria-expanded={selected === r.id} className="row block w-full text-left text-sm" onClick={() => { setSelected(r.id); setLog(""); }}>
            <b>{r.conclusion === "success" ? "✓" : r.conclusion ? "✕" : "…"} {r.name}</b> <span className="tag">{r.conclusion ?? r.status}</span><br />
            <span className="muted text-xs">{r.branch} · {r.sha.slice(0, 8)} · {Math.floor(r.seconds / 60)}m {r.seconds % 60}s · {new Date(r.createdAt).toLocaleString()}</span>
          </button>
        ))}
      </Panel>
      {selected && (
        <Panel title={`Run ${selected}`}>
          <State loading={detail.loading} error={detail.error} />
          {detail.data?.jobs.map((j: Json) => (
            <div key={j.id} className="row text-sm">
              <p className="font-bold">{j.name}: {j.conclusion ?? j.status}</p>
              <ul className="text-xs">{j.steps?.map((s: Json) => <li key={s.name}>{s.conclusion === "failure" ? "✕" : "·"} {s.name}</li>)}</ul>
              <button className="btn mt-1" onClick={() => run(async () => setLog((await api(`gh/log/${j.id}`)).log), "")}>View log (last 500 lines)</button>
            </div>
          ))}
          {detail.data?.artifacts.map((a: Json) => (
            <button key={a.id} className="btn" disabled={a.expired} onClick={() => run(async () => { window.location.href = (await api(`gh/artifact/${a.id}`)).url; }, "Download started")}>
              Download {a.name} ({(a.size_in_bytes / 1_048_576).toFixed(1)} MB)
            </button>
          ))}
          {log && <pre className="ink max-h-96 overflow-auto p-3 font-mono text-xs">{log}</pre>}
        </Panel>
      )}
    </div>
  );
}
