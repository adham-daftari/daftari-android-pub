#!/usr/bin/env python3
"""
عرض صفوف الأزرار مقابل الشاشة: لكل شريط أفقي فيه ٣ نصوص أو أكتر،
بيجمع عروض العناصر ويقارنها بعرض الشاشة.

    python3 tools/verify/row-width.py <ui-dump.xml> [--min 3]

الفرق (`surplus`) هو اللي يهم: موجب = فيه فايض، سالب = الصف مش داخل.
الصفوف اللي مش داخلة بتتطبع الأول.
"""
import re
import sys
import xml.etree.ElementTree as ET

BOUNDS_RE = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


def main():
    if len(sys.argv) < 2:
        print("usage: row-width.py <ui.xml> [--min N]")
        return 2
    dump = sys.argv[1]
    min_items = 3
    if "--min" in sys.argv:
        min_items = int(sys.argv[sys.argv.index("--min") + 1])

    root = ET.parse(dump).getroot()
    first = root[0]
    m = BOUNDS_RE.search(first.get("bounds") or "")
    screen_w = int(m.group(3)) - int(m.group(1)) if m else 0

    bands = {}
    for node in root.iter("node"):
        text = (node.get("text") or "").strip()
        if not text:
            continue
        mm = BOUNDS_RE.search(node.get("bounds") or "")
        if not mm:
            continue
        x0, y0, x1, y1 = (int(g) for g in mm.groups())
        if x1 - x0 <= 0:
            continue
        bands.setdefault((y0, y1), []).append((x0, x1, text))

    rows = []
    for (y0, y1), items in bands.items():
        if len(items) < min_items:
            continue
        items.sort()
        total = sum(x1 - x0 for x0, x1, _ in items)
        left = min(x0 for x0, _, _ in items)
        right = max(x1 for _, x1, _ in items)
        rows.append({"y": y0, "n": len(items), "total": total,
                     "surplus": screen_w - total,
                     "span": right - left,
                     "labels": [t for _, _, t in items]})

    rows.sort(key=lambda r: r["surplus"])
    print("SCREEN_W=%d ROWS=%d" % (screen_w, len(rows)))
    for r in rows:
        print("ROW y=%-4d n=%-2d sum=%-4d surplus=%-5d span=%-4d %s" % (
            r["y"], r["n"], r["total"], r["surplus"], r["span"],
            " | ".join(l[:16] for l in r["labels"][:6])))
    neg = [r for r in rows if r["surplus"] < 0]
    print("ROWS_OVERFLOWING=%d" % len(neg))
    return 0


if __name__ == "__main__":
    sys.exit(main())
