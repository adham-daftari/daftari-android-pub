#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""يبني `app/src/main/assets/library2/paths.json` من ملف المسارات المعتمد.

السبب: الملف المشحون كان **ناتج خطوة يدوية** مش سكربت، فمفيش طريقة نتأكد إن اللي
اتحقق منه هو اللي بيشحن. السكربت ده بيحوّل ملف المصدر (اللي فيه `items`) لصيغة
التطبيق (اللي فيها `entries`) **بلا أي تغيير في النص أو الحكم**، وبيتحقق بعدها
إن عدد المداخل والأحكام مطابقين للمصدر.

الاستخدام:
    python3 tools/build-paths.py /downloads/paths-ship-final-719fccfe.json
    python3 tools/build-paths.py <src> --check      # مقارنة بس، بلا كتابة

كود الخروج: 0 = مطابق/اتكتب صح، 1 = فيه اختلاف.
"""
import json
import sys
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app/src/main/assets/library2/paths.json")
KEYS = ("doaa", "ruqya")


def build(src_path):
    src = json.load(open(src_path, encoding="utf-8"))
    out = {
        "note": "المسارات: النصوص من المصادر المرخّصة. غير المشحون مش موجود هنا.",
        "generated_from": os.path.basename(src_path),
        "paths": {},
    }
    stats = {}
    for k in KEYS:
        sec = src.get(k)
        if not sec:
            continue
        # المشحون بس: كل بند في المصدر عليه `ship` صريح، وغير المشحون ليه `reason`.
        items = [it for it in (sec.get("items") or []) if it.get("ship")]
        entries = []
        for it in items:
            e = {"id": it.get("id"), "text": it.get("text"), "source": it.get("source")}
            # الحكم ينتقل بالحرف زي ما هو — السكربت ما بيضيفش ولا بيشيل حكمًا.
            if it.get("grading"):
                e["grading"] = it["grading"]
            for extra in ("grading_note", "duplicate_pairs"):
                if it.get(extra):
                    e[extra] = it[extra]
            entries.append(e)
        out["paths"][k] = {
            "total": sec.get("total", len(entries)),
            "ship_count": sec.get("ship_count", len(entries)),
            "reasons": sec.get("reasons") or {},
            "entries": entries,
        }
        stats[k] = len(entries)
    return out, stats


def compare(a, b):
    """مقارنة مدخل بمدخل: النص والمصدر والحكم لازم يكونوا متطابقين بالحرف."""
    diffs = []
    for k in KEYS:
        ea = {e["id"]: e for e in a.get("paths", {}).get(k, {}).get("entries", [])}
        eb = {e["id"]: e for e in b.get("paths", {}).get(k, {}).get("entries", [])}
        if set(ea) != set(eb):
            diffs.append("%s: ids مختلفة (ناقص %d، زايد %d)" % (k, len(set(eb) - set(ea)), len(set(ea) - set(eb))))
        for i in sorted(set(ea) & set(eb)):
            for f in ("text", "source", "grading"):
                if (ea[i].get(f) or "") != (eb[i].get(f) or ""):
                    diffs.append("%s/%s: %s مختلف" % (k, i, f))
    return diffs


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    src_path = sys.argv[1]
    built, stats = build(src_path)
    print("المصدر:", os.path.basename(src_path))
    print("المداخل:", " · ".join("%s %d" % (k, v) for k, v in stats.items()))
    graded = sum(1 for k in KEYS for e in built["paths"].get(k, {}).get("entries", []) if e.get("grading"))
    print("فيها حكم:", graded)
    names = set()
    for k in KEYS:
        for e in built["paths"].get(k, {}).get("entries", []):
            g = e.get("grading") or ""
            if " — " in g:
                body = g.split(" — ", 1)[1]
                body = body.split("(", 1)[0]
                for part in body.split("،"):
                    if ":" in part:
                        names.add(part.split(":", 1)[0].strip())
    print("أسماء العلما في الأحكام (%d):" % len(names), " · ".join(sorted(names)))

    if "--check" in sys.argv:
        cur = json.load(open(OUT, encoding="utf-8"))
        diffs = compare(built, cur)
        if diffs:
            print("مختلف عن المشحون:", len(diffs), "فرق")
            for d in diffs[:10]:
                print("  -", d)
            return 1
        print("مطابق للمشحون مدخل بمدخل ✓")
        return 0

    json.dump(built, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print("اتكتب:", OUT, os.path.getsize(OUT), "بايت")
    return 0


if __name__ == "__main__":
    sys.exit(main())
