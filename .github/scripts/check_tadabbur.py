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

# ٢١ ديسمبر ٢٠٢٦ — **الترتيب اللي المستخدم طلبه بلفظه:**
# «معاني الكلمات ← الوقفات التدبرية ← العمل بالآيات ← التوجيهات».
# الحارس القديم كان بيلزم إن عنوان الوقفات وعنوان معاني الكلمات يبقوا جانب بعض في
# أعلى الصفحة — وده وصف **التقسيمة القديمة** (عمودين مستقلين) اللي المستخدم رفضها
# لأنها بتسيب فراغ ميت. الترتيب بقى هو المرجع، والحارس بيقيسه من الشجرة:
# العمود اليمين من فوق لتحت، وبعده العمود الشمال من فوق لتحت = الترتيب المطلوب.
# ٢٢ ديسمبر ٢٠٢٦ — **الترتيب من البيانات مش من الذاكرة.** `tadabbur/p011.json`
# فيه `sections[].order`: ١ الوقفات التدبرية · ٢ معاني الكلمات · ٣ العمل بالآيات ·
# ٤ التوجيهات. الترتيب اللي كان مكتوب هنا (معاني قبل الوقفات) كان **مخترع**،
# والحارس كان بيحاسب التطبيق على ترتيب مش موجود في المصدر.
SECTIONS = ["الوقفات التدبرية", "معاني الكلمات", "العمل بالآيات", "التوجيهات"]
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
    # ٢٢ ديسمبر ٢٠٢٦ — **قسم مستبعد في البيانات مش قسم ناقص في الشاشة.**
    # `tadabbur/p011.json` بيقول لمعاني الكلمات: `included: false` و
    # `exclusion_reason: "OCR re-cut pilot … character accuracy unreliable (e.g. قائمين -> قا ثمين).
    # Not shippable; needs a clean text source."` — يعني الصفوف نفسها مشوهة (`الَدَنُول`).
    # الحارس كان بيطلب الجدول على الشاشة ويعتبر غيابه فشل، فكان بيدفع ناحية شحن نص OCR غلط.
    # القاعدة: **البيانات تقول إيه المتوقع**، والحارس يحاسب على المتوقع مش على أقصى حاجة.
    words_excluded = '--words-excluded' in paths
    paths = [x for x in paths if x != '--words-excluded']
    try:
        trees = [nodes(p) for p in paths]
    except Exception as e:
        print("TADABBUR_CHECK=UNKNOWN — مش قادر أقرا الشجرة: %s" % e)
        return 1

    blob = "\n".join(t for tr in trees for (t, _, _, _, _) in tr)
    missing = [s for s in SECTIONS if s not in blob]

    # ١) العمودين: الصفحة فيها محتوى في النص اليمين والنص الشمال. (مش شرط إن العناوين
    #    تبقى جانب بعض — ده كان شرط التقسيمة القديمة اللي اتشالت.)
    side_by_side = 0
    for tr in trees:
        w = max((x2 for (_, _, _, x2, _) in tr), default=0)
        if w <= 0:
            continue
        r = [1 for (_, x1, _, x2, _) in tr if (x1 + x2) / 2.0 > w / 2.0]
        l = [1 for (_, x1, _, x2, _) in tr if (x1 + x2) / 2.0 <= w / 2.0]
        if r and l:
            side_by_side = 1
            break

    # ٢) ترتيب القراءة: اليمين من فوق لتحت، وبعده الشمال من فوق لتحت.
    #    الترتيب ده هو اللي بيشوفه القارئ فعلًا في تقسيمة عمودين عربية.
    loc = {}
    for i, tr in enumerate(trees):
        w = max((x2 for (_, _, _, x2, _) in tr), default=0)
        if w <= 0:
            continue
        for t, x1, y1, x2, _y2 in tr:
            if t in SECTIONS and t not in loc:
                col = 0 if (x1 + x2) / 2.0 > w / 2.0 else 1   # 0 = اليمين · 1 = الشمال
                loc[t] = (col, i, y1)
    right = sorted([t for t in SECTIONS if t in loc and loc[t][0] == 0],
                   key=lambda t: (loc[t][1], loc[t][2]))
    left = sorted([t for t in SECTIONS if t in loc and loc[t][0] == 1],
                  key=lambda t: (loc[t][1], loc[t][2]))
    # ٢٢ ديسمبر ٢٠٢٦ — معيار الترتيب اتغيّر مع التخطيط، والسبب مكتوب:
    # المستخدم طلب تدفّق (masonry): «بعد ما خلصت التوجيهات… تاخد الوقفات التدبرية
    # السطرين اللي هو تحت التوجيهات على طول». في التخطيط ده الأقسام بتتشابك بين
    # العمودين بحكم التصميم، فشرط «كل اليمين وبعده كل الشمال بالترتيب» بقى مستحيل.
    # المعيار الجديد: ترتيب كل عمود لوحده تصاعدي (مش scrambled)، والتشابك مسموح.
    def monotonic(seq):
        idx = [SECTIONS.index(s) for s in seq]
        return all(idx[i] < idx[i + 1] for i in range(len(idx) - 1))
    order_ok = 1 if (monotonic(right) and monotonic(left)) else 0
    if not order_ok:
        print("TADABBUR_ORDER_GOT=right[" + " <- ".join(right) + "] left[" + " <- ".join(left) + "]")

    head = "سورة (الفاتحة) الجزء (1) صفحة (1)" in blob
    ayah = "\uFD3F" in blob and "\uFD3E" in blob
    table = ("الكلمة" in blob and "المعنى" in blob) or words_excluded
    src = "الألوسي: 1/86" in blob
    q = "السؤال:" in blob
    ok = (not missing) and side_by_side and order_ok and head and ayah and table and src and q

    # ٢٢ ديسمبر ٢٠٢٦ — الفراغ الميت جنب الأقصر، مقيس من الشجرة مش من كلام التطبيق.
    empty_beside = -1
    for tr in trees:
        w = max((x2 for (_, _, _, x2, _) in tr), default=0)
        if w <= 0:
            continue
        bot_r = max((y2 for (_, x1, _, x2, y2) in tr if (x1 + x2) / 2.0 > w / 2.0), default=0)
        bot_l = max((y2 for (_, x1, _, x2, y2) in tr if (x1 + x2) / 2.0 <= w / 2.0), default=0)
        if bot_r and bot_l:
            empty_beside = abs(bot_r - bot_l)
            break
    print("TADABBUR_EMPTY_BESIDE=%d" % empty_beside)

    print("TADABBUR sections_missing=%d two_columns=%d read_order_ok=%d "
          "header=%d ayah=%d words_table=%d source=%d question=%d"
          % (len(missing), side_by_side, order_ok, int(head), int(ayah), int(table), int(src), int(q)))
    if missing:
        print("TADABBUR_MISSING=" + ", ".join(missing))
    if words_excluded:
        print("TADABBUR_WORDS=EXCLUDED — بيانات الصفحة مستبعدة معاني الكلمات (OCR غير موثوق)، "
              "فغياب الجدول صح مش نقص")
    print("TADABBUR_CHECK=" + ("OK" if ok else "FAILED"))
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
