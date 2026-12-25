"use client";

import { useMemo, useRef, useState, type ReactNode } from "react";

const TOKEN = /(\/\/[^\n]*|\/\*[\s\S]*?\*\/|<!--[\s\S]*?-->)|("""[\s\S]*?"""|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*')|(@[A-Za-z_][\w.]*)|\b(package|import|class|interface|object|fun|val|var|if|else|when|for|while|return|private|public|internal|protected|override|suspend|data|enum|sealed|companion|null|true|false|this|is|in|as|by|try|catch|throw|const|lateinit|abstract|open|plugins|android|dependencies|implementation)\b|\b(\d+(?:\.\d+)?[fFL]?)\b/g;
const COLORS = ["#8b90a8", "#8ee6a8", "#ffd27a", "#9fb4ff", "#ff9db0"];

function highlight(text: string): ReactNode[] {
  const out: ReactNode[] = [];
  let last = 0;
  for (const m of text.matchAll(TOKEN)) {
    if (m.index > last) out.push(text.slice(last, m.index));
    const group = m.slice(1).findIndex(Boolean);
    out.push(<span key={m.index} style={{ color: COLORS[group] }}>{m[0]}</span>);
    last = m.index + m[0].length;
  }
  out.push(text.slice(last), "\n");
  return out;
}

export default function Editor({ value, onChange }: { value: string; onChange: (v: string) => void }) {
  const [find, setFind] = useState("");
  const [replace, setReplace] = useState("");
  const area = useRef<HTMLTextAreaElement>(null);
  const lines = value.split("\n").length;
  const rich = value.length < 120_000;
  const colored = useMemo(() => (rich ? highlight(value) : null), [value, rich]);
  const matches = find ? value.split(find).length - 1 : 0;

  function next() {
    const el = area.current;
    if (!el || !find) return;
    let at = value.indexOf(find, el.selectionEnd);
    if (at < 0) at = value.indexOf(find);
    if (at < 0) return;
    el.focus();
    el.setSelectionRange(at, at + find.length);
    const scroller = el.closest("[data-scroll]");
    if (scroller) scroller.scrollTop = Math.max(0, value.slice(0, at).split("\n").length * 20 - 120);
  }

  const type = "m-0 p-3 font-mono text-[13px] leading-5 whitespace-pre [tab-size:4] break-normal";
  return (
    <div className="space-y-2">
      <div className="flex flex-wrap gap-2">
        <input aria-label="Find" className="input !w-36" placeholder="Find" value={find} onChange={(e) => setFind(e.target.value)} />
        <input aria-label="Replace with" className="input !w-36" placeholder="Replace" value={replace} onChange={(e) => setReplace(e.target.value)} />
        <button className="btn" onClick={next} disabled={!matches}>Next ({matches})</button>
        <button className="btn" onClick={() => onChange(value.split(find).join(replace))} disabled={!matches}>Replace all</button>
      </div>
      <div data-scroll className="ink max-h-[60vh] overflow-auto">
        <div className="flex min-w-max">
          <pre aria-hidden className={`${type} text-right text-white/30 select-none`}>{Array.from({ length: lines }, (_, i) => i + 1).join("\n")}</pre>
          <div className="relative min-w-[70vw] flex-1 md:min-w-[40rem]">
            <pre aria-hidden className={`${type} [overflow-wrap:normal] ${rich ? "" : "invisible"}`}>{colored ?? value + "\n"}</pre>
            <textarea
              ref={area} aria-label="File contents" spellCheck={false} autoCapitalize="off" autoCorrect="off" wrap="off" value={value}
              onChange={(e) => onChange(e.target.value)}
              onKeyDown={(e) => {
                if (e.key !== "Tab" || e.shiftKey) return;
                e.preventDefault();
                const el = e.currentTarget;
                el.setRangeText("    ", el.selectionStart, el.selectionEnd, "end");
                onChange(el.value);
              }}
              className={`${type} absolute inset-0 resize-none overflow-hidden bg-transparent caret-white outline-none [overflow-wrap:normal] ${rich ? "text-transparent" : "text-white"}`}
            />
          </div>
        </div>
      </div>
    </div>
  );
}
