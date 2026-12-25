#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: شجرة الـXML كاملة؟

٢٥ ديسمبر ٢٠٢٦ — **السبب.** `CoverageScreen.xml` في جولة وصل **١٥ سطر** بس: `uiautomator dump`
اتقصّ، فالشجرة ناقصة. الماسح البصري عدّى الشاشة، بس أي حكم هندسي (تاب بار · قطع · لزوق ·
مسافات) بيتبني على الشجرة كان هيبقى **على دليل ناقص** — وده أخطر من العيب نفسه: بيدّي
«أخضر» معناه «مشفتش»، مش «سليم».

القاعدة: ملف XML في جولة لازم:
  ١) يكون فيه `<hierarchy` و`</hierarchy>`،
  ٢) عدد عناصره ≥ MIN_NODES،
  ٣) ما يكونش أقصر من MIN_LINES سطر،
  ٤) يكون فيه عنصر جذر واحد على الأقل بـ`package="com.daftari.app"`.

غير كده ⇒ **أحمر بالاسم**. الشجرة الناقصة مش «شاشة فاضية» — دي دليل ضايع.

الاستخدام: python3 tools/verify/check_xml_complete.py DIR [DIR2 ...] [--selftest]
"""
import glob
import os
import re
import sys
import xml.etree.ElementTree as ET

# ٢٥ ديسمبر ٢٠٢٦ — **السطور مش مقياس.** `uiautomator dump` بيكتب الشجرة كلها في **سطر
# واحد**، فكل ملفات الجولة طلعت «سطر=١» — الحارس كان هيبقى أحمر على الـ٢٥ كلهم. المقياس
# الصح هو عدد العناصر + وجود الإغلاق + الشجرة بتتفكّ.
MIN_NODES = 8

NODE_RE = re.compile(r'<node\b')


def check_file(path):
    """(سليم؟، سبب)."""
    try:
        text = open(path, encoding='utf-8', errors='replace').read()
    except Exception as e:
        return False, 'مقروءش (%s)' % type(e).__name__
    lines = [l for l in text.splitlines() if l.strip()]
    nodes = len(NODE_RE.findall(text))
    if '<hierarchy' not in text:
        return False, 'مفيش <hierarchy>'
    if '</hierarchy>' not in text:
        return False, 'مفيش </hierarchy> — الملف متقطع'
    if nodes < MIN_NODES:
        return False, 'عناصر=%d (<%d)' % (nodes, MIN_NODES)
    try:
        root = ET.fromstring(text)
    except Exception as e:
        return False, 'XML مش سليم (%s)' % type(e).__name__
    ours = sum(1 for n in root.iter() if (n.get('package') or '') == 'com.daftari.app')
    if ours == 0:
        return False, 'مفيش عنصر واحد package=com.daftari.app'
    # ٢٥ ديسمبر ٢٠٢٦ — **الشجرة اللي بتقف في نص الشاشة ناقصة، حتى لو فيها ١٦ عنصر.**
    # المقيس: `PrayerFragment` طلعت ١٦ عنصر وآخر حد فيها y=1264 من 2340 — الـdump وقف
    # قبل شريط التابات خالص. الحارس القديم كان بيقبل ≥٨ عناصر فقال «صفر ناقص»، والمدقق
    # البصري لقى ٤ مكسورة. **حارس بيقول صفر ودليل بيقول أربعة = الحارس غلط.**
    bottoms = [int(m.group(2)) for m in re.finditer(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]', text)]
    maxy = max(bottoms) if bottoms else 0
    if maxy and maxy < 2000:
        return False, 'آخر حد y=%d (<2000) — الشجرة وقفت قبل آخر الشاشة' % maxy
    return True, 'عناصر=%d' % nodes


def scan(dirs):
    bad = 0
    total = 0
    for d in dirs:
        for p in sorted(glob.glob(os.path.join(d, '*.xml'))):
            total += 1
            ok, why = check_file(p)
            if not ok:
                bad += 1
                print('FAIL XML_INCOMPLETE %s — %s' % (os.path.basename(p)[:-4], why))
    print('XML_COMPLETE files=%d incomplete=%d' % (total, bad))
    print('XML_COMPLETE_RESULT=%s' % ('OK' if bad == 0 else 'FAIL'))
    return 0 if bad == 0 else 2


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    good = os.path.join(d, 'good.xml')
    open(good, 'w', encoding='utf-8').write(
        '<?xml version="1.0"?><hierarchy rotation="0">'
        + ''.join('<node index="%d" package="com.daftari.app" class="android.widget.TextView" text="x" bounds="[0,%d][10,%d]" />' % (i, i, i + 5) for i in range(10))
        + '</hierarchy>')
    cut = os.path.join(d, 'cut.xml')
    open(cut, 'w', encoding='utf-8').write('<?xml version="1.0"?><hierarchy rotation="0">\n<node package="com.daftari.app" bounds="[0,0][1,1]" />\n')
    ok_g, why_g = check_file(good)
    ok_c, why_c = check_file(cut)
    ok = ok_g and not ok_c
    print('XML_COMPLETE_SELFTEST=%s (سليم=%s · مقطوع=%s)' % ('OK' if ok else 'FAIL', why_g, why_c))
    return 0 if ok else 1


if __name__ == '__main__':
    if '--selftest' in sys.argv:
        sys.exit(selftest())
    dirs = [a for a in sys.argv[1:] if not a.startswith('--')]
    if not dirs:
        print('usage: check_xml_complete.py DIR [DIR...]')
        sys.exit(1)
    sys.exit(scan(dirs))
