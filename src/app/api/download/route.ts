import { db } from "@/db";
import { releaseDownloads } from "@/db/schema";
import { APK_PATH, VERSION } from "@/lib/release";
import { sql } from "drizzle-orm";

export const dynamic = "force-dynamic";

export async function GET() {
  try {
    await db
      .insert(releaseDownloads)
      .values({ version: VERSION, count: 1 })
      .onConflictDoUpdate({
        target: releaseDownloads.version,
        set: { count: sql`${releaseDownloads.count} + 1` },
      });
  } catch (error) {
    // Counting must never block the download itself.
    console.error("download counter failed", error);
  }
  // Relative redirect so it stays correct behind a proxy.
  return new Response(null, { status: 302, headers: { Location: APK_PATH } });
}
