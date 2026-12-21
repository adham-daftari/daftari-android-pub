#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""فحص شاشة «القرآن تدبر وعمل» من شجرة uiautomator، مش من اللقطة.

السبب: اللقطة صورة؛ الشجرة نص. والترتيب هو اللي اتطلب، فبنقيس الترتيب.
كود الخروج: 0 = تمام · 1 = ناقص أو الترتيب غلط.
"""
import sys
import xml.etree.ElementTree as ET

SECTIONS = ["الوقفات التدبرية", "معاني الكلمات", "العمل بالآيات", "التوجيهات"]


def texts(path):
    root = ET.parse(path).getroot()
    out = []
    for n in root.iter("node"):
        t = n.get("text") or ""
        if t.strip():
            out.append(t)
    return out


def main(paths):
    # ٢١ ديسمبر ٢٠٢٦ — الصفحة أطول من الكادر، فالسكربت بيبعت شجرة كل موضع تمرير
    # بالترتيب. الحارس بيقراها كلها كأنها شجرة واحدة: الترتيب محفوظ، والقسم اللي
    # تحت الطيّة بيبان زي اللي فوقها. شجرة واحدة كانت هتخلّي الحارس يقول «ناقص»
    # وهو مش ناقص — رقم غلط على شاشة سليمة.
    ts = []
    try:
        for p in paths:
            ts.extend(texts(p))
    except Exception as e:
        print("TADABBUR_CHECK=UNKNOWN — مش قادر أقرا الشجرة: %s" % e)
        return 1
    blob = "\n".join(ts)
    # الأقسام الأربعة: موجودة وبالترتيب
    pos = {}
    for s in SECTIONS:
        pos[s] = blob.find(s)
    missing = [s for s in SECTIONS if pos[s] < 0]
    order_ok = all(pos[SECTIONS[i]] < pos[SECTIONS[i + 1]] for i in range(len(SECTIONS) - 1)) if not missing else False
    # شريط الترويسة: النص من الكتاب لصفحة ١
    head = "سورة (الفاتحة) الجزء (1) صفحة (1)" in blob
    # آية من quran.db بين ﴿﴾ وجوّاها رقمها
    ayah = "﴿" in blob and "﴾" in blob
    # جدول معاني الكلمات: ترويسته
    table = "الكلمة" in blob and "المعنى" in blob
    # مصدر مفسر بالشكل المطلوب + سؤال
    src = "الألوسي: 1/86" in blob
    q = "السؤال:" in blob
    ok = (not missing) and order_ok and head and ayah and table and src and q
    print("TADABBUR sections_missing=%d order_ok=%d header=%d ayah=%d words_table=%d source=%d question=%d"
          % (len(missing), int(order_ok), int(head), int(ayah), int(table), int(src), int(q)))
    if missing:
        print("TADABBUR_MISSING=" + ", ".join(missing))
    print("TADABBUR_CHECK=" + ("OK" if ok else "FAILED"))
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
