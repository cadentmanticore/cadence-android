import { createHash } from "node:crypto";
import { existsSync, readdirSync, readFileSync } from "node:fs";
import path from "node:path";

export const VERSION = "2.0.0";
export const APK_PATH = `/downloads/cadence-${VERSION}.apk`;
export const SOURCE_PATH = "/downloads/cadence-source.bundle";

const publicFile = (p: string) => path.join(process.cwd(), "public", p);

export function artifact(urlPath: string) {
  const file = publicFile(urlPath);
  if (!existsSync(file)) return null;
  const data = readFileSync(file);
  return {
    href: urlPath,
    bytes: data.length,
    sha256: createHash("sha256").update(data).digest("hex"),
  };
}

export function screenshots(): string[] {
  const folder = publicFile("screens");
  if (!existsSync(folder)) return [];
  return readdirSync(folder)
    .filter((name) => name.endsWith(".png"))
    .sort();
}
