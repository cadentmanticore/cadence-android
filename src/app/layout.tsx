import type { Metadata, Viewport } from "next";
import Link from "next/link";
import type { ReactNode } from "react";
import "./globals.css";

export const metadata: Metadata = {
  title: "Cadence",
  description: "Cadence music platform: account, feature catalogue and Owner Headquarters.",
};
export const viewport: Viewport = { width: "device-width", initialScale: 1, themeColor: "#cdd0e0" };

const links = [["/", "Home"], ["/features", "Features"], ["/gestures", "Gestures"], ["/account", "Account"], ["/hq", "Headquarters"]];

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="en">
      <body className="antialiased">
        <header className="sticky top-0 z-20 px-3 pt-3">
          <nav aria-label="Main" className="glass mx-auto flex max-w-6xl flex-wrap items-center gap-x-1 px-3 py-2">
            <Link href="/" className="mr-2 w-full shrink-0 py-1 text-sm font-black tracking-[0.3em] sm:w-auto">CADENCE</Link>
            {links.slice(1).map(([href, label]) => (
              <Link key={href} href={href} className="shrink-0 rounded-full px-2 py-1.5 text-[13px] sm:px-3 sm:text-sm font-semibold hover:bg-white/70">{label}</Link>
            ))}
          </nav>
        </header>
        <main className="mx-auto max-w-6xl px-3 pt-4 pb-16">{children}</main>
      </body>
    </html>
  );
}
