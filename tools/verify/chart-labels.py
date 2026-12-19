#!/usr/bin/env python3
"""
قياس لابلات الشارت من اللقطة: هل هي متلاصقة ولا مفصولة؟

    python3 tools/verify/chart-labels.py <screenshot.png> <ui-dump.xml> [--band 26]

uiautomator مش بيشوف النص المرسوم على Canvas (مش View)، فمفيش bounds لكل
لابل. البديل إننا نقيس البكسلات: في شريط اللابلات آخر الأيقونة، بنشوف كل
عمود بكسل فيه حبر ولا لأ، والنتيجة سلاسل متصلة = لابل واحد.

بيطبع لكل شارت:
  clusters   عدد اللابلات المنفصلة اللي اتقرأت
  min_gap    أقل فراغ بين لابلين (بالبكسل) — صفر = متلاصقين
  max_run    أعرض لابل
  verdict    SEPARATED لو كل الفراغات ≥ ٢ بكسل، OVERLAPPING غير كده

وبيدوّر على الشارت في الـdump: أي View عرضه > ٢٠٠ وارتفاعه > ٨٠.
"""
import re
import sys
import xml.etree.ElementTree as ET

try:
    from PIL import Image
except ImportError:
    print("PIL_MISSING")
    sys.exit(2)

BOUNDS_RE = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")
MIN_GAP = 2


def lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def main():
    if len(sys.argv) < 3:
        print("usage: chart-labels.py <shot.png> <ui.xml> [--band N]")
        return 2
    shot = sys.argv[1]
    dump = sys.argv[2]
    band = 18
    if "--band" in sys.argv:
        band = int(sys.argv[sys.argv.index("--band") + 1])

    img = Image.open(shot).convert("RGB")
    root = ET.parse(dump).getroot()

    charts = []
    for node in root.iter("node"):
        m = BOUNDS_RE.search(node.get("bounds") or "")
        if not m:
            continue
        x0, y0, x1, y1 = (int(g) for g in m.groups())
        # الشارت بيسجّل عند uiautomator كـandroid.view.View بالظبط.
        if (x1 - x0) > 200 and (y1 - y0) > 80 and (node.get("class") or "") == "android.view.View":
            charts.append((x0, y0, x1, y1))

    if not charts:
        print("NO_CHART_FOUND")
        return 1

    rc = 0
    for idx, (x0, y0, x1, y1) in enumerate(charts, 1):
        bx0, bx1 = max(0, x0), min(img.width, x1)
        by0, by1 = max(0, y0), min(img.height, y1)
        if bx1 <= bx0 or by1 <= by0:
            continue

        from collections import Counter
        band_top = by0 + int(0.55 * (by1 - by0))     # الشريط السفلي بس
        px = [img.getpixel((x, y)) for x in range(bx0, bx1)
              for y in range(band_top, by1)]
        bg = Counter(px).most_common(1)[0][0]
        lbg = lum(bg)

        def lit(x, y):
            return abs(lum(img.getpixel((x, y))) - lbg) > 28

        # صف النص بيتلقى لوحده بدل شريط بارتفاع ثابت. المعيار مش عدد
        # البكسلات المضاءة (سطر حدود الكارت بيغطي العرض كله فيكسب)، المعيار
        # هو عدد السلاسل المنفصلة: سطر اللابلات هو اللي فيه اكتر سلاسل.
        def row_runs(y):
            cols_y = [lit(x, y) for x in range(bx0, bx1)]
            n, i = 0, 0
            while i < len(cols_y):
                if cols_y[i]:
                    n += 1
                    while i < len(cols_y) and cols_y[i]:
                        i += 1
                else:
                    i += 1
            return n

        counts = [(y, row_runs(y)) for y in range(band_top, by1)]
        peak = max((c for _, c in counts), default=0)
        if peak < 2:
            print("CHART %d bounds=[%d,%d][%d,%d] w=%d" % (idx, x0, y0, x1, y1, x1 - x0))
            print("  clusters=0 min_gap=None max_run=None verdict=NO_LABELS")
            continue
        ty = next(y for y, c in counts if c == peak)
        ty0 = ty
        while ty0 - 1 >= band_top and row_runs(ty0 - 1) >= 2:
            ty0 -= 1
        ty1 = ty
        while ty1 + 1 < by1 and row_runs(ty1 + 1) >= 2:
            ty1 += 1

        cols = [any(lit(x, y) for y in range(ty0, ty1 + 1)) for x in range(bx0, bx1)]
        runs = []
        i = 0
        while i < len(cols):
            if cols[i]:
                j = i
                while j < len(cols) and cols[j]:
                    j += 1
                runs.append((i, j - 1))
                i = j
            else:
                i += 1

        # الفراغات جوّه اللابل الواحد (بين حروف عربية) ١-٣ بكسل، واللي بين
        # لابلين أكبر بكتير، فبندمج <= 3 في لابل واحد.
        merged = []
        for r in runs:
            if merged and r[0] - merged[-1][1] - 1 <= 3:
                merged[-1] = (merged[-1][0], r[1])
            else:
                merged.append(r)
        runs = merged
        widths = [b - a + 1 for a, b in runs]
        gaps = [b[0] - a[1] - 1 for a, b in zip(runs, runs[1:])]

        w = bx1 - bx0
        widest = max(widths) if widths else 0
        if not runs:
            verdict = "NO_LABELS"
        elif widest > 0.25 * w:
            # كتلة واحدة عريضة = كذا لابل دايب في بعضه
            verdict = "OVERLAPPING"
        elif gaps and min(gaps) < MIN_GAP:
            verdict = "OVERLAPPING"
        else:
            verdict = "SEPARATED"
        if verdict == "OVERLAPPING":
            rc = 1

        print("CHART %d bounds=[%d,%d][%d,%d] w=%d label_rows=%d..%d" % (
            idx, x0, y0, x1, y1, w, ty0, ty1))
        print("  clusters=%d min_gap=%s max_run=%d (%.0f%% of width) verdict=%s" % (
            len(runs), min(gaps) if gaps else None, widest,
            100.0 * widest / w if w else 0, verdict))
        if gaps:
            print("  gaps=%s" % gaps)

    print("CHART_LABELS_EXIT=%d" % rc)
    return rc


if __name__ == "__main__":
    sys.exit(main())
