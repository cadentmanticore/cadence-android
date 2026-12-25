import Link from "next/link";
import { publicStatus } from "@/server/account";
import catalog from "@/data/catalog.json";

export const dynamic = "force-dynamic";

export default async function Home() {
  const status = await publicStatus();
  const done = catalog.filter((e) => e.status.startsWith("Implemented")).length;
  return (
    <div className="space-y-4">
      {status.announcements.map((a) => (
        <p key={a.id} role="status" className={`row text-sm font-semibold ${a.level === "warning" ? "text-rose-800" : ""}`}>{a.message}</p>
      ))}
      <section className="ink p-6 sm:p-10">
        <p className="text-xs font-semibold tracking-[0.35em] text-white/60">CADENCE 3.0 · ALPHA</p>
        <h1 className="mt-3 max-w-xl text-3xl font-black sm:text-5xl">Your music, your platform.</h1>
        <p className="mt-3 max-w-xl text-sm text-white/75">A native Android player that works fully offline, with an optional account on your own server for settings backup and device management.</p>
        <div className="mt-6 flex flex-wrap gap-2">
          <Link href="/account" className="btn !bg-white !text-black">Sign in or register</Link>
          <Link href="/hq" className="btn !border-white/30 !bg-white/10">Owner Headquarters</Link>
        </div>
      </section>
      <div className="grid gap-4 md:grid-cols-2">
        <section className="glass space-y-3 p-4">
          <h2 className="text-lg font-bold">Android downloads</h2>
          {status.releases.map((r) => (
            <div key={r.id} className="row text-sm">
              <p className="font-bold">{r.version} <span className="tag">{r.channel}</span> {r.critical && <span className="tag text-rose-800">critical</span>}</p>
              <p className="muted whitespace-pre-line">{r.notes}</p>
              <p className="muted font-mono text-xs">SHA-256 {r.sha256}</p>
              <a className="btn mt-2 inline-block" href={r.url} download>Download APK</a>
            </div>
          ))}
          <div className="row text-sm">
            <p className="font-bold">3.0.0-alpha1 <span className="tag">test build</span></p>
            <p className="muted">Minified, signed with a debug key, not tested on a physical device. Not a production release. Android 8.0+.</p>
            <a className="btn mt-2 inline-block" href="/downloads/cadence-3.0.0-alpha1-test.apk" download>Download test APK</a>
            <a className="ml-3 underline" href="/downloads/SHA256SUMS.txt">Checksum</a>
          </div>
        </section>
        <section className="glass space-y-3 p-4">
          <h2 className="text-lg font-bold">What is actually built</h2>
          <p className="text-sm">The catalogue lists <b>{catalog.length}</b> entries, <b>{done}</b> of them implemented. The long-term target is 5,000 and it is not met yet.</p>
          <p className="muted text-sm">Most Android entries compile and pass logic tests but have not been exercised on a device.</p>
          <Link href="/features" className="btn btn-ink inline-block">Open Feature Explorer</Link>
        </section>
      </div>
    </div>
  );
}
