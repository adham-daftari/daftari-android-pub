#!/usr/bin/env python3
"""
وزن أيقونات الشريط السفلي: بكسلات مش خلفية ÷ مساحة صندوق الأيقونة.

    python3 tools/verify/tabbar-weight.py <home.png> <ui-home.xml>

بيقرا شجرة uiautomator، بيلاقي خانات الشريط الخمسة بـ content-desc،
وبياخد صندوق أيقونتها (أول ImageView جوه الخانة)، وبيقيس نسبة البكسلات
اللي لونها مختلف عن خلفية الصندوق نفسه.

الخلفية بتتحسب لكل صندوق لوحده (أكتر لون متكرر جواه)، عشان التاب المختار
خلفيته فاتحة عن الباقي فالقياس يفضل عادل.

الرقم هو الحكم: أيقونة وزنها أقل من نص وزن جيرانها بتخلّي الشريط يبان مخلوط.
"""
import re
import sys
import xml.etree.ElementTree as ET
from collections import Counter

try:
    from PIL import Image
except ImportError:
    print("PIL_MISSING")
    sys.exit(2)

TABS = ["اليوم", "العبادة", "القرآن", "العلم", "المزيد"]
THRESHOLD = 28


def lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


BOUNDS_RE = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


def bounds(node):
    m = BOUNDS_RE.search(node.get("bounds") or "")
    if not m:
        return None
    return tuple(int(g) for g in m.groups())


def main():
    if len(sys.argv) < 3:
        print("usage: tabbar-weight.py <home.png> <ui-home.xml>")
        return 2
    img = Image.open(sys.argv[1]).convert("RGB")
    root = ET.parse(sys.argv[2]).getroot()

    found = {}
    for node in root.iter("node"):
        desc = (node.get("content-desc") or "").strip()
        if desc in TABS and desc not in found:
            icon = None
            for child in node.iter("node"):
                if child is not node and (child.get("class") or "").endswith("ImageView"):
                    icon = child
                    break
            box = bounds(icon if icon is not None else node)
            if box:
                found[desc] = box

    if not found:
        print("TABS_NOT_FOUND")
        return 1

    print("TAB_WEIGHT_BEGIN")
    vals = {}
    for name in TABS:
        if name not in found:
            print("TAB %-8s MISSING" % name)
            continue
        x0, y0, x1, y1 = found[name]
        x0, y0 = max(0, x0), max(0, y0)
        x1, y1 = min(img.width, x1), min(img.height, y1)
        px = [img.getpixel((x, y)) for x in range(x0, x1) for y in range(y0, y1)]
        if not px:
            print("TAB %-8s EMPTY_BOX" % name)
            continue
        bg = Counter(px).most_common(1)[0][0]
        lbg = lum(bg)
        lit = sum(1 for p in px if abs(lum(p) - lbg) > THRESHOLD)
        pct = 100.0 * lit / len(px)
        vals[name] = pct
        print("TAB %-8s box=%dx%d bg=%s lit=%d pct=%.1f%%" %
              (name, x1 - x0, y1 - y0, bg, lit, pct))
    if vals:
        lo = min(vals.values())
        hi = max(vals.values())
        print("TAB_WEIGHT_MIN=%.1f%% TAB_WEIGHT_MAX=%.1f%%" % (lo, hi))
    print("TAB_WEIGHT_END")
    return 0


if __name__ == "__main__":
    sys.exit(main())
