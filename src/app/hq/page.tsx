"use client";

import Link from "next/link";
import { useState } from "react";
import { State, useLoad } from "@/components/client";
import { Audit, Devices, Overview, Platform, Users } from "@/components/hq/Operations";
import { Builds, Files, Git } from "@/components/hq/Developer";

const tabs = { Overview, Files, "Git": Git, Builds, Users, Devices, Platform, Audit };

export default function Headquarters() {
  const me = useLoad("auth/me");
  const [tab, setTab] = useState<keyof typeof tabs>("Overview");
  const [branch, setBranch] = useState("");
  const user = me.data?.user;
  const allowed = user?.role === "owner" && user.mfa && user.sessionMfa;
  const repo = useLoad(allowed ? "gh/status" : null);
  if (me.loading) return <State loading error="" />;
  if (!allowed) {
    return (
      <section className="ink mx-auto max-w-lg space-y-3 p-6">
        <h1 className="text-2xl font-black">Owner Headquarters</h1>
        <p className="text-sm text-white/75">
          {!user ? "Sign in with the owner account. First time? Use “Owner setup” on the account page."
            : user.role !== "owner" ? "This area belongs to the platform owner. Your account does not have access."
            : !user.mfa ? "Enable your authenticator on the account page to unlock Headquarters."
            : "Sign out, then sign in again with your authenticator code."}
        </p>
        <Link className="btn inline-block !text-black" href="/account">Go to account</Link>
      </section>
    );
  }
  const Current = tabs[tab];
  return (
    <div className="space-y-4">
      <div className="ink p-4">
        <h1 className="text-xl font-black tracking-wide">CADENCE OWNER HEADQUARTERS</h1>
        <p className="text-xs text-white/60">{user.email}{repo.data ? ` · ${repo.data.repo} (${repo.data.canWrite ? "read/write" : "read-only"})` : ""}</p>
      </div>
      <div role="tablist" className="glass flex gap-1 overflow-x-auto p-2">
        {(Object.keys(tabs) as (keyof typeof tabs)[]).map((t) => (
          <button role="tab" aria-selected={tab === t} key={t} onClick={() => setTab(t)} className={`btn shrink-0 ${tab === t ? "btn-ink" : ""}`}>{t}</button>
        ))}
      </div>
      <Current repo={repo.data} repoError={repo.error} branch={branch || repo.data?.defaultBranch || ""} setBranch={setBranch} />
    </div>
  );
}
