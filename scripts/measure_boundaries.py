#!/usr/bin/env python3
"""Read the MFA artifact and report the number the parent asked for:
the share of boundaries that land within +-50 ms of an independent reference.

Reference = the QDC per-word timings that come with the recitation audio
(`verse_timings[].segments`). QDC is unlicensed for distribution, so this file
is verification evidence only: nothing measured here becomes a constant in the app.

Usage: python measure_boundaries.py [work/ayah_phones.json]
"""
import json
import os
import re
import sys

TOL = 0.050  # 50 ms


def tiers(path):
    """Return {tier_name: [(xmin, xmax, text), ...]} for a long TextGrid."""
    txt = open(path, encoding="utf-8").read()
    out = {}
    for m in re.finditer(r'name = "(.*?)"(.*?)(?=\n    item \[|\Z)', txt, re.S):
        name, body = m.group(1), m.group(2)
        out[name] = [(float(a), float(b), t) for a, b, t in
                     re.findall(r"xmin = ([\d.]+)\s+xmax = ([\d.]+)\s+text = \"(.*?)\"", body)]
    return out


def main():
    path = sys.argv[1] if len(sys.argv) > 1 else "work/ayah_phones.json"
    ayahs = json.load(open(path, encoding="utf-8"))
    rows = []
    for a in ayahs:
        phones = a.get("phones") or []
        ref = a.get("word_ref_ms") or []
        if not phones or not ref:
            continue
        tg = a.get("textgrid")
        t = tiers(tg) if tg and os.path.exists(tg) else {}
        words = t.get("words") or [(p["start"], p["end"], "?") for p in phones]
        words = [w for w in words if w[2].strip() not in ("", "sp", "sil", "<eps>")]
        off = (a.get("audio_from_ms") or 0) / 1000.0
        ref_s = [((s / 1000.0) - off, (e / 1000.0) - off) for _, s, e in ref]
        n = min(len(words), len(ref_s))
        for i in range(n):
            ws, we, wtxt = words[i]
            rs, re_ = ref_s[i]
            # does this word carry a rule we care about? decided from MFA's own phones
            inside = [p for p in phones if p["start"] >= ws - 1e-6 and p["end"] <= we + 1e-6]
            seq = "".join(p["phone"] for p in inside)
            rows.append({
                "key": a.get("key"), "word": wtxt,
                "d_start": ws - rs, "d_end": we - re_,
                "qalqala": "ڇ" in seq,
                "madd": bool(re.search(r"(ا\+|و\+|ي\+)", seq)),
                # ghunna is only the doubled/held noon-meem, not any noon or meem
                "ghunna": ("ں" in seq) or bool(re.search(r"[نم][ّ~]", seq)),
            })
    if not rows:
        sys.exit("no comparable rows — run the workflow first")
    import statistics as st
    def rep(label, sub):
        if not sub:
            print(f"{label:14s} n=   0  (no rows for this rule — reported, not hidden)")
            return
        ds = [abs(r["d_start"]) for r in sub] + [abs(r["d_end"]) for r in sub]
        within = sum(1 for d in ds if d <= TOL) / len(ds)
        print(f"{label:14s} n={len(sub):4d}  boundaries within +-50ms: {within*100:5.1f}%  "
              f"median |d| = {st.median(ds)*1000:5.0f} ms  p90 = "
              f"{sorted(ds)[int(0.9*len(ds))]*1000:5.0f} ms")
    print(f"compared words: {len(rows)}")
    rep("all", rows)
    rep("qalqala", [r for r in rows if r["qalqala"]])
    rep("madd", [r for r in rows if r["madd"]])
    rep("ghunna", [r for r in rows if r["ghunna"]])
    json.dump(rows, open("work/boundary_report.json", "w"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
