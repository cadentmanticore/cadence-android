import type { Metadata } from "next";
import type { ReactNode } from "react";
import "./globals.css";

export const metadata: Metadata = {
  title: "Cadence for Android — Feel the Music Flow",
  description: "Download the native Android APK of Cadence and see what is verified, partial and not possible.",
};

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="en">
      <body className="min-h-screen bg-[#10121c] text-slate-100 antialiased">{children}</body>
    </html>
  );
}
