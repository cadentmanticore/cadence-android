import { audit, Ctx, fail, HttpError, requireElevated, requireOwner, str } from "./core";

const repo = () => process.env.CADENCE_GITHUB_REPO || "cadentmanticore/cadence-android";
const WORKFLOW = "build.yml";

async function gh<T = Record<string, unknown>>(path: string, init: RequestInit = {}): Promise<T> {
  const token = process.env.GITHUB_TOKEN;
  if (!token && init.method && init.method !== "GET") fail(503, "Set GITHUB_TOKEN on the server to make changes");
  const response = await fetch(`https://api.github.com/repos/${repo()}${path}`, {
    ...init,
    cache: "no-store",
    headers: { Accept: "application/vnd.github+json", "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "cadence-hq", ...(token ? { Authorization: `Bearer ${token}` } : {}) },
  });
  if (!response.ok) {
    const message = ((await response.json().catch(() => ({}))) as { message?: string }).message ?? response.statusText;
    throw new HttpError(response.status === 404 ? 404 : response.status === 409 || response.status === 422 ? 409 : 502, `GitHub: ${message}`);
  }
  return (response.status === 204 ? {} : await response.json()) as T;
}

const q = (ctx: Ctx, name: string) => ctx.url.searchParams.get(name) ?? "";
const enc = (path: string) => path.split("/").map(encodeURIComponent).join("/");

function checkPath(path: string) {
  if (!path || path.startsWith("/") || path.length > 300 || path.split("/").some((p) => p === ".." || p === "." || p === "" || p === ".git")) fail(400, `Invalid path: ${path}`);
  return path;
}
function checkRef(ref: string) {
  if (!/^[A-Za-z0-9._\/-]{1,120}$/.test(ref) || ref.includes("..")) fail(400, "Invalid branch or ref");
  return ref;
}

type Repo = { default_branch: string; full_name: string; private: boolean; html_url: string };
type Ref = { object: { sha: string } };

export async function status(ctx: Ctx) {
  requireOwner(ctx);
  const info = await gh<Repo>("");
  return { repo: info.full_name, defaultBranch: info.default_branch, private: info.private, url: info.html_url, canWrite: Boolean(process.env.GITHUB_TOKEN) };
}

export async function tree(ctx: Ctx) {
  requireOwner(ctx);
  const ref = checkRef(q(ctx, "ref"));
  const head = await gh<Ref>(`/git/ref/heads/${enc(ref)}`);
  const data = await gh<{ tree: { path: string; type: string; size?: number }[]; truncated: boolean }>(`/git/trees/${head.object.sha}?recursive=1`);
  return { head: head.object.sha, truncated: data.truncated, files: data.tree.filter((t) => t.type === "blob").map((t) => ({ path: t.path, size: t.size ?? 0 })) };
}

export async function file(ctx: Ctx) {
  requireOwner(ctx);
  const path = checkPath(q(ctx, "path"));
  const data = await gh<{ content?: string; size: number; download_url: string }>(`/contents/${enc(path)}?ref=${encodeURIComponent(checkRef(q(ctx, "ref")))}`);
  const bytes = Buffer.from(data.content ?? "", "base64");
  const binary = bytes.includes(0) || data.size > 900_000;
  return { path, size: data.size, binary, content: binary ? "" : bytes.toString("utf8"), downloadUrl: data.download_url };
}

type Change = { path: string; content?: string; encoding?: "utf-8" | "base64"; delete?: boolean; from?: string };

/** One atomic commit covering create, edit, delete, rename, move, copy and upload. Never force-pushes. */
export async function commit(ctx: Ctx) {
  requireOwner(ctx);
  const branch = checkRef(str(ctx, "branch", 120));
  const message = str(ctx, "message", 500);
  const changes = ctx.body.changes as Change[];
  if (!Array.isArray(changes) || !changes.length || changes.length > 100) fail(400, "Provide between 1 and 100 changes");
  const info = await gh<Repo>("");
  if (branch === info.default_branch || changes.some((c) => c.delete)) {
    requireElevated(ctx);
    if (branch === info.default_branch && ctx.body.confirm !== branch) fail(409, `Type “${branch}” to confirm a commit to the default branch`);
  }
  const head = await gh<Ref>(`/git/ref/heads/${enc(branch)}`);
  const expected = str(ctx, "expectedHead", 64, false);
  if (expected && expected !== head.object.sha) fail(409, "The branch changed since you opened it. Reload before committing.");
  const base = await gh<{ tree: { sha: string } }>(`/git/commits/${head.object.sha}`);
  const all = await gh<{ tree: { path: string; sha: string; mode: string; type: string }[] }>(`/git/trees/${base.tree.sha}?recursive=1`);
  const entries: Record<string, unknown>[] = [];
  for (const change of changes) {
    const path = checkPath(change.path);
    const current = all.tree.find((t) => t.path === path);
    if (change.delete) {
      if (!current) fail(404, `No such file: ${path}`);
      entries.push({ path, mode: current!.mode, type: "blob", sha: null });
    } else if (change.from) {
      const source = all.tree.find((t) => t.path === checkPath(change.from!) && t.type === "blob");
      if (!source) fail(404, `No such file: ${change.from}`);
      if (current) fail(409, `${path} already exists`);
      entries.push({ path, mode: source!.mode, type: "blob", sha: source!.sha });
    } else {
      if (typeof change.content !== "string" || change.content.length > 4_000_000) fail(400, `Missing or oversized content for ${path}`);
      const blob = await gh<{ sha: string }>("/git/blobs", { method: "POST", body: JSON.stringify({ content: change.content, encoding: change.encoding === "base64" ? "base64" : "utf-8" }) });
      entries.push({ path, mode: current?.mode ?? "100644", type: "blob", sha: blob.sha });
    }
  }
  const nextTree = await gh<{ sha: string }>("/git/trees", { method: "POST", body: JSON.stringify({ base_tree: base.tree.sha, tree: entries }) });
  const next = await gh<{ sha: string }>("/git/commits", { method: "POST", body: JSON.stringify({ message, tree: nextTree.sha, parents: [head.object.sha] }) });
  await gh(`/git/refs/heads/${enc(branch)}`, { method: "PATCH", body: JSON.stringify({ sha: next.sha, force: false }) });
  await audit(ctx, "dev.commit", `${branch}@${next.sha.slice(0, 8)}`, `${message} (${changes.map((c) => c.path).join(", ")})`);
  return { sha: next.sha };
}

export async function branches(ctx: Ctx) {
  requireOwner(ctx);
  const rows = await gh<{ name: string; protected: boolean }[]>("/branches?per_page=100");
  return { branches: rows.map((b) => ({ name: b.name, protected: b.protected })) };
}

export async function createBranch(ctx: Ctx) {
  requireOwner(ctx);
  const name = checkRef(str(ctx, "name", 120));
  const from = await gh<Ref>(`/git/ref/heads/${enc(checkRef(str(ctx, "from", 120)))}`);
  await gh("/git/refs", { method: "POST", body: JSON.stringify({ ref: `refs/heads/${name}`, sha: from.object.sha }) });
  await audit(ctx, "dev.branch_create", name);
  return { ok: true };
}

export async function commits(ctx: Ctx) {
  requireOwner(ctx);
  const path = q(ctx, "path");
  const rows = await gh<{ sha: string; commit: { message: string; author: { name: string; date: string } } }[]>(
    `/commits?sha=${encodeURIComponent(checkRef(q(ctx, "ref")))}&per_page=40${path ? `&path=${encodeURIComponent(checkPath(path))}` : ""}`,
  );
  return { commits: rows.map((c) => ({ sha: c.sha, message: c.commit.message, author: c.commit.author.name, date: c.commit.author.date })) };
}

export async function compare(ctx: Ctx) {
  requireOwner(ctx);
  const data = await gh<{ ahead_by: number; behind_by: number; status: string; files?: { filename: string; status: string; patch?: string }[] }>(
    `/compare/${enc(checkRef(q(ctx, "base")))}...${enc(checkRef(q(ctx, "head")))}`,
  );
  return { ahead: data.ahead_by, behind: data.behind_by, status: data.status, files: (data.files ?? []).map((f) => ({ name: f.filename, status: f.status, patch: (f.patch ?? "").slice(0, 20_000) })) };
}

export async function diff(ctx: Ctx) {
  requireOwner(ctx);
  const sha = q(ctx, "sha");
  if (!/^[0-9a-f]{7,40}$/.test(sha)) fail(400, "Invalid commit");
  const data = await gh<{ files?: { filename: string; status: string; patch?: string }[] }>(`/commits/${sha}`);
  return { files: (data.files ?? []).map((f) => ({ name: f.filename, status: f.status, patch: (f.patch ?? "").slice(0, 20_000) })) };
}

export async function pulls(ctx: Ctx) {
  requireOwner(ctx);
  const rows = await gh<{ number: number; title: string; html_url: string; head: { ref: string }; base: { ref: string } }[]>("/pulls?state=open&per_page=30");
  return { pulls: rows.map((p) => ({ number: p.number, title: p.title, url: p.html_url, head: p.head.ref, base: p.base.ref })) };
}

export async function createPull(ctx: Ctx) {
  requireOwner(ctx);
  const data = await gh<{ number: number; html_url: string }>("/pulls", {
    method: "POST",
    body: JSON.stringify({ title: str(ctx, "title", 200), head: checkRef(str(ctx, "head", 120)), base: checkRef(str(ctx, "base", 120)), body: str(ctx, "description", 4000, false) }),
  });
  await audit(ctx, "dev.pull_create", `#${data.number}`);
  return { number: data.number, url: data.html_url };
}

export async function mergePull(ctx: Ctx) {
  requireElevated(ctx);
  const number = Math.trunc(Number(ctx.body.number));
  if (!number) fail(400, "Missing pull request number");
  await gh(`/pulls/${number}/merge`, { method: "PUT", body: "{}" });
  await audit(ctx, "dev.pull_merge", `#${number}`);
  return { ok: true };
}

export async function tags(ctx: Ctx) {
  requireOwner(ctx);
  const rows = await gh<{ name: string; commit: { sha: string } }[]>("/tags?per_page=30");
  return { tags: rows.map((t) => ({ name: t.name, sha: t.commit.sha })) };
}

export async function createTag(ctx: Ctx) {
  requireElevated(ctx);
  const name = checkRef(str(ctx, "name", 80));
  const head = await gh<Ref>(`/git/ref/heads/${enc(checkRef(str(ctx, "branch", 120)))}`);
  await gh("/git/refs", { method: "POST", body: JSON.stringify({ ref: `refs/tags/${name}`, sha: head.object.sha }) });
  await audit(ctx, "dev.tag_create", name);
  return { ok: true };
}

export async function runs(ctx: Ctx) {
  requireOwner(ctx);
  const data = await gh<{ workflow_runs: { id: number; name: string; head_branch: string; head_sha: string; status: string; conclusion: string | null; created_at: string; updated_at: string; html_url: string }[] }>(
    "/actions/runs?per_page=20",
  );
  return {
    runs: data.workflow_runs.map((r) => ({
      id: r.id, name: r.name, branch: r.head_branch, sha: r.head_sha, status: r.status, conclusion: r.conclusion, url: r.html_url,
      createdAt: r.created_at, seconds: Math.round((Date.parse(r.updated_at) - Date.parse(r.created_at)) / 1000),
    })),
  };
}

export async function dispatch(ctx: Ctx) {
  requireOwner(ctx);
  const ref = checkRef(str(ctx, "ref", 120));
  await gh(`/actions/workflows/${WORKFLOW}/dispatches`, { method: "POST", body: JSON.stringify({ ref }) });
  await audit(ctx, "dev.build_start", ref);
  return { ok: true };
}

export async function runDetail(ctx: Ctx) {
  requireOwner(ctx);
  const id = Math.trunc(Number(ctx.params[0]));
  const jobs = await gh<{ jobs: { id: number; name: string; conclusion: string | null; status: string; steps?: { name: string; conclusion: string | null }[] }[] }>(`/actions/runs/${id}/jobs`);
  const artifacts = await gh<{ artifacts: { id: number; name: string; size_in_bytes: number; expired: boolean }[] }>(`/actions/runs/${id}/artifacts`);
  return { jobs: jobs.jobs, artifacts: artifacts.artifacts };
}

/** Returns GitHub's short-lived signed URL without handing the token to the browser. */
async function signedUrl(path: string) {
  if (!process.env.GITHUB_TOKEN) fail(503, "Set GITHUB_TOKEN on the server to read logs and artifacts");
  const response = await fetch(`https://api.github.com/repos/${repo()}${path}`, {
    redirect: "manual",
    headers: { Authorization: `Bearer ${process.env.GITHUB_TOKEN}`, "User-Agent": "cadence-hq" },
  });
  return response.headers.get("location") ?? fail(404, "Not available (it may have expired)");
}

export async function jobLog(ctx: Ctx) {
  requireOwner(ctx);
  const url = await signedUrl(`/actions/jobs/${Math.trunc(Number(ctx.params[0]))}/logs`);
  const text = await (await fetch(url)).text();
  return { log: text.split("\n").slice(-500).join("\n") };
}

export async function artifact(ctx: Ctx) {
  requireOwner(ctx);
  return { url: await signedUrl(`/actions/artifacts/${Math.trunc(Number(ctx.params[0]))}/zip`) };
}
