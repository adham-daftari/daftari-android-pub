#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""فحص شاشة «القرآن تدبر وعمل» من شجرة uiautomator، مش من اللقطة.

السبب: اللقطة صورة؛ الشجرة نص **وبounds**. والتقسيمة اللي اتطلبت (٢١ ديسمبر ٢٠٢٦)
تقسيمة الطبعة: عمودين جانب بعض، مش أقسام مكدّسة. فالحارس بيقيس **هندسة الشجرة**:
مواضع الأقسام في الشاشة، مش ترتيبها في النص بس.
كود الخروج: 0 = تمام · 1 = ناقص أو التقسيمة غلط.
"""
import re
import sys
import xml.etree.ElementTree as ET

SECTIONS = ["الوقفات التدبرية", "معاني الكلمات", "العمل بالآيات", "التوجيهات"]
CONTENT = ["معاني الكلمات", "العمل بالآيات", "التوجيهات"]
STOPS = "الوقفات التدبرية"


def nodes(path):
    """(نص, x1, y1, x2, y2) لكل عقدة عندها نص وbounds مقروء."""
    root = ET.parse(path).getroot()
    out = []
    for n in root.iter("node"):
        t = (n.get("text") or "").strip()
        b = n.get("bounds") or ""
        m = re.match(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", b)
        if not t or not m:
            continue
        x1, y1, x2, y2 = (int(v) for v in m.groups())
        out.append((t, x1, y1, x2, y2))
    return out


def first(ns, label):
    for t, x1, y1, x2, y2 in ns:
        if t == label:
            return (x1, y1, x2, y2)
    return None


def main(paths):
    try:
        trees = [nodes(p) for p in paths]
    except Exception as e:
        print("TADABBUR_CHECK=UNKNOWN — مش قادر أقرا الشجرة: %s" % e)
        return 1

    blob = "\n".join(t for tr in trees for (t, _, _, _, _) in tr)
    missing = [s for s in SECTIONS if s not in blob]

    # ١) التقسيمة: عمودين جانب بعض. الحارس بيدوّر على شجرة فيها عنوان الوقفات
    #    وعنوان معاني الكلمات في نفس اللقطة (الاتنين أعلى الصفحة)، ويقيس إن
    #    عمود الوقفات كله على شمال عمود المحتوى — مسافة أفقية، مش ترتيب نص.
    side_by_side = 0
    gap = None
    for tr in trees:
        s = first(tr, STOPS)
        c = first(tr, "معاني الكلمات")
        if s and c:
            gap = c[0] - s[2]
            side_by_side = 1 if gap > 0 else 0
            break

    # ٢) ترتيب عمود المحتوى من فوق لتحت: معاني ← العمل ← التوجيهات.
    order_ok = 1
    for a, b in zip(CONTENT, CONTENT[1:]):
        ya = yb = None
        for tr in trees:
            na, nb = first(tr, a), first(tr, b)
            if na and nb:
                ya, yb = na[1], nb[1]
                break
        if ya is not None and yb is not None:
            if not (ya < yb):
                order_ok = 0
        else:
            if not (blob.find(a) >= 0 and blob.find(a) < blob.find(b)):
                order_ok = 0

    head = "سورة (الفاتحة) الجزء (1) صفحة (1)" in blob
    ayah = "\uFD3F" in blob and "\uFD3E" in blob
    table = "الكلمة" in blob and "المعنى" in blob
    src = "الألوسي: 1/86" in blob
    q = "السؤال:" in blob
    ok = (not missing) and side_by_side and order_ok and head and ayah and table and src and q

    print("TADABBUR sections_missing=%d columns_side_by_side=%d gap_px=%s content_order_ok=%d "
          "header=%d ayah=%d words_table=%d source=%d question=%d"
          % (len(missing), side_by_side, gap, order_ok, int(head), int(ayah), int(table), int(src), int(q)))
    if missing:
        print("TADABBUR_MISSING=" + ", ".join(missing))
    print("TADABBUR_CHECK=" + ("OK" if ok else "FAILED"))
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
