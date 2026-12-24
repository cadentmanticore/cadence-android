/* eslint-disable @next/next/no-img-element */
import { db } from "@/db";
import { releaseDownloads } from "@/db/schema";
import { APK_PATH, artifact, screenshots, SOURCE_PATH, VERSION } from "@/lib/release";
import { eq } from "drizzle-orm";

export const dynamic = "force-dynamic";

const verified = [
  "Native Kotlin and Jetpack Compose app, minimum Android 8.1 (API 27)",
  "Release APK builds with R8; 14 JVM unit tests pass",
  "Liquid-glass design system with 25 built-in themes, theme editor, import and export",
  "Dynamic artwork backdrop, five player layouts, gestures, motion and typography controls",
  "Nine-band and parametric equalizer on an in-app DSP, ReplayGain, crossfade, sleep timer",
  "Media session, notification controls, Android Auto browse tree, 25 widgets",
];

const unverified = [
  "Audible output, Bluetooth and headset behaviour on physical hardware",
  "Android Auto in a car or the desktop head unit",
  "Modern Android versions on a device (targets API 35)",
  "Online providers and personal servers with real accounts",
  "Frame rate, memory and battery measurements",
];

const impossible = [
  "Streaming YouTube Music inside the app: search hands off to the YouTube Music app",
  "Replacing the phone's Always-On Display: a screen saver and ambient mode are provided",
  "Overriding how Android lays out media notifications",
  "Google Cast is not included",
];

function size(bytes: number) {
  return `${(bytes / 1_048_576).toFixed(1)} MB`;
}

function List({ title, items, mark }: { title: string; items: string[]; mark: string }) {
  return (
    <section className="rounded-3xl border border-white/15 bg-white/5 p-6">
      <h2 className="mb-3 text-lg font-semibold">{title}</h2>
      <ul className="space-y-2 text-sm text-slate-300">
        {items.map((item) => (
          <li key={item} className="flex gap-2">
            <span aria-hidden>{mark}</span>
            <span>{item}</span>
          </li>
        ))}
      </ul>
    </section>
  );
}

export default async function Home() {
  const apk = artifact(APK_PATH);
  const source = artifact(SOURCE_PATH);
  const shots = screenshots();
  let downloads = 0;
  try {
    const rows = await db.select().from(releaseDownloads).where(eq(releaseDownloads.version, VERSION));
    downloads = rows[0]?.count ?? 0;
  } catch {
    // The page stays useful without the counter.
  }

  return (
    <main className="mx-auto max-w-5xl px-5 py-12">
      <header className="flex flex-col items-center text-center">
        <div className="grid h-28 w-28 place-items-center rounded-[2rem] border border-white/30 bg-black shadow-2xl">
          <svg viewBox="26 25 60 60" className="h-20 w-20" role="img" aria-label="Cadence mark">
            <path fill="white" d="M58,27 L69,38 L52,55 L59,62 L59,52 L81,52 L81,64 L62,83 L58,83 L30,55 Z" />
          </svg>
        </div>
        <h1 className="mt-6 text-4xl font-bold tracking-[0.2em]">CADENCE</h1>
        <p className="mt-2 text-slate-300">Feel the Music Flow…</p>
        {apk ? (
          <>
            <a href="/api/download" className="mt-7 rounded-full bg-white px-8 py-3 font-semibold text-black hover:bg-slate-200">
              Download APK {VERSION} · {size(apk.bytes)}
            </a>
            <p className="mt-3 max-w-full break-all font-mono text-xs text-slate-400">SHA-256 {apk.sha256}</p>
            <p className="mt-1 text-xs text-slate-400">
              Android 8.1 or newer · signed with a debug key, so it is for testing and not for store release · {downloads} downloads
            </p>
          </>
        ) : (
          <p className="mt-7 text-amber-300">The APK has not been built into this deployment.</p>
        )}
        {source && (
          <a href={source.href} download className="mt-3 text-sm underline underline-offset-4">
            Source with git history (git bundle, {size(source.bytes)})
          </a>
        )}
      </header>

      {shots.length > 0 && (
        <section className="mt-14">
          <h2 className="mb-4 text-lg font-semibold">Captured from the APK on an emulated Android 8.1 device</h2>
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-4">
            {shots.map((name) => {
              const label = name.replace(/^\d+-|\.png$/g, "").replace(/-/g, " ");
              return (
                <figure key={name}>
                  <img src={`/screens/${name}`} alt={`Cadence ${label} screen`} className="w-full rounded-2xl border border-white/15" />
                  <figcaption className="mt-1 text-center text-xs capitalize text-slate-400">{label}</figcaption>
                </figure>
              );
            })}
          </div>
        </section>
      )}

      <div className="mt-14 grid gap-4 md:grid-cols-3">
        <List title="Built and checked" items={verified} mark="✓" />
        <List title="Not yet verified" items={unverified} mark="○" />
        <List title="Limits" items={impossible} mark="—" />
      </div>
    </main>
  );
}
