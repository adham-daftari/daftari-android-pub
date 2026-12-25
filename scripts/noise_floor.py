#!/usr/bin/env python3
"""Noise floor of the aligner: run the same ayat twice with different beam settings
and measure how far the phone boundaries move between the two runs.

The spread IS the floor. If two runs of the same model on the same audio disagree by
+-40 ms on average, then no later measurement can honestly claim 20 ms precision.
Neither run is "the correct one" and this script never picks a winner.

Usage: python noise_floor.py work/ayah_phones_a.json work/ayah_phones_b.json
"""
import json
import re
import statistics as st
import sys


def rule_of(seq):
    """Which rule family a stretch of phones belongs to, read off the phone symbols."""
    tags = []
    if "ڇ" in seq:
        tags.append("qalqala")
    if re.search(r"[اوي]\+", seq):
        tags.append("madd")
    if ("ں" in seq) or re.search(r"[نم][ّ~]", seq):
        tags.append("ghunna")
    return tags


def main():
    a_path = sys.argv[1] if len(sys.argv) > 1 else "work/ayah_phones_a.json"
    b_path = sys.argv[2] if len(sys.argv) > 2 else "work/ayah_phones_b.json"
    A = {x["key"]: x for x in json.load(open(a_path, encoding="utf-8"))}
    B = {x["key"]: x for x in json.load(open(b_path, encoding="utf-8"))}

    rows, count_mismatch = [], 0
    for key in sorted(set(A) & set(B)):
        pa, pb = A[key].get("phones") or [], B[key].get("phones") or []
        if not pa or not pb:
            continue
        if len(pa) != len(pb):
            count_mismatch += 1
        n = min(len(pa), len(pb))
        for i in range(n):
            x, y = pa[i], pb[i]
            rows.append({
                "key": key,
                "d_start": y["start"] - x["start"],
                "d_end": y["end"] - x["end"],
                "rules": rule_of(x["phone"] + y["phone"]),
            })

    if not rows:
        sys.exit("NO OVERLAP: the two runs share no phones — nothing can be said about the floor")

    def rep(label, sub):
        if not sub:
            print(f"{label:10s} n=   0  (no phones of this kind — reported, not hidden)")
            return
        d = [abs(r["d_start"]) for r in sub] + [abs(r["d_end"]) for r in sub]
        d_sorted = sorted(d)
        print(f"{label:10s} n={len(sub):5d}  median |d| = {st.median(d)*1000:4.0f} ms  "
              f"mean = {st.mean(d)*1000:4.0f} ms  p90 = {d_sorted[int(0.9*len(d_sorted))]*1000:4.0f} ms  "
              f"max = {d_sorted[-1]*1000:4.0f} ms")

    print(f"compared phones: {len(rows)} across {len(set(A) & set(B))} ayat")
    if count_mismatch:
        print(f"WARNING: {count_mismatch} ayat had a different phone count between runs — "
              f"those were compared only up to the shorter run")
    print("--- noise floor (difference between two runs, not error against truth) ---")
    rep("all", rows)
    for rule in ("qalqala", "madd", "ghunna"):
        rep(rule, [r for r in rows if rule in r["rules"]])

    all_d = [abs(r["d_start"]) for r in rows] + [abs(r["d_end"]) for r in rows]
    floor = st.median(all_d) * 1000
    print(f"\nFLOOR = {floor:.0f} ms (median). Any later claim finer than "
          f"{2*floor:.0f} ms (2x floor) is not supported by this aligner.")
    json.dump({"floor_ms": floor, "n": len(rows),
               "count_mismatch_ayat": count_mismatch,
               "rows": rows}, open("work/noise_floor.json", "w"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
