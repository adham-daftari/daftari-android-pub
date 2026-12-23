#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس «نص بيعدّي حدّ الكارت» — بيقيس على شجرة الواجهة نفسها، مش بالعين.

ليه: المراجع البصري لقى نفس العيب في مكانين مختلفين (`MushafatCards` سطر «الحالة» فوق
الحدّ الذهبي · `DhikrNightMushaf` «مفيش خطة للليلة» واقع على الحدّ السفلي) وفي التالت
(`TasmeeScreen` سطر مقطوع). **التلاتة نوع واحد: عنصر نصي حدوده برّه حدود أبوه.**
الحل مش padding هنا وهنا — الحل حارس يقيس النوع ده من أول مرة.

القياس: لكل `node` فيه `text` غير فاضي، بنقارن `bounds` بتاعه بـ`bounds` أبوه المباشر.
برّه = `bottom > parent.bottom + tol` أو `top < parent.top - tol` (أو يمين/شمال).
**مش بنقيس النص اللي جوه عنصر `scrollable`** — الجدول اللي بيتسحب مش عيب.

    python3 tools/verify/layout_overflow.py DIR        # DIR فيه ملفات *.xml
    python3 tools/verify/layout_overflow.py DIR --enforce   # فشل لو فيه تجاوز
    python3 tools/verify/layout_overflow.py --selftest      # لازم يفشل أحمر على حالة مزروعة
"""
import os
import re
import sys
import glob
import tempfile
import xml.etree.ElementTree as ET

TOL = 2  # بكسل: تقريب رسم، مش تجاوز
EDGE = 6  # بكسل: النص بيلزق في حدّ أبوه — ده العيب اللي المراجع شافه في `MushafatCards`
          # (سطر «مدمج · 3.0 م.ب» على الحدّ الذهبي بالظبط: `bottom` النص = `bottom` الكارت).
          # مقارنة «برّه الأب» لوحدها ما بتمسكوش لأن الرقمين متساويين، والقصّ بيحصل
          # لأن الحدّ نفسه مرسوم جوّه.


def _bounds(node):
    b = node.get('bounds') or ''
    m = re.match(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]', b)
    if not m:
        return None
    x1, y1, x2, y2 = map(int, m.groups())
    return x1, y1, x2, y2


def _scrollable_above(path):
    """لو أي أب في السلسلة scrollable، العنصر مش «برّه» — المحتوى بيتسحب."""
    for n in path:
        if n.get('scrollable') == 'true':
            return True
    return False


def scan_file(path):
    """ترجّع list of (text, node_bounds, parent_bounds)."""
    try:
        root = ET.parse(path).getroot()
    except Exception:
        return []
    hits = []
    stack = [(root, [])]
    while stack:
        node, ancestors = stack.pop()
        kids = list(node)
        for child in kids:
            stack.append((child, ancestors + [node]))
        text = (node.get('text') or '').strip()
        if not text or not ancestors:
            continue
        parent = ancestors[-1]
        nb, pb = _bounds(node), _bounds(parent)
        if not nb or not pb:
            continue
        if _scrollable_above(ancestors):
            continue
        # برّه الأب؟
        if nb[3] > pb[3] + TOL or nb[1] < pb[1] - TOL or nb[2] > pb[2] + TOL or nb[0] < pb[0] - TOL:
            hits.append(('OVER', text[:60], nb, pb))
        elif (pb[3] - pb[1]) > 200 and (pb[3] - nb[3] <= EDGE or nb[1] - pb[1] <= EDGE):
            # ٢٣ ديسمبر ٢٠٢٦ — **القيد `> 200px` مقصود:** شريط التابات تحت حِوَله ١٢٠ بكسل،
            # وعنوانه بيملا الخانة بحق (مش عيب). من غير القيد ده الحارس طلّع ٢٩٥٤ «مخالفة»
            # كلها شريط التابات — رقم بيخلّي الناس تشيل الحارس بدل ما تصلّح.
            hits.append(('EDGE', text[:60], nb, pb))
    return hits


def selftest():
    """الحارس لازم يفشل أحمر على تجاوز حقيقي، ويعدّي على اللي جوه حدوده."""
    ok = True
    with tempfile.TemporaryDirectory() as d:
        bad = os.path.join(d, 'bad.xml')
        open(bad, 'w', encoding='utf-8').write(
            '<hierarchy><node bounds="[0,0][100,100]">'
            '<node text="سطر برّه الكارت" bounds="[0,90][100,130]"/>'
            '</node></hierarchy>')
        if not scan_file(bad):
            print('LAYOUT_SELFTEST_FAIL: نص بيعدّي حدّ أبوه وطلع نضيف.')
            ok = False
        good = os.path.join(d, 'good.xml')
        open(good, 'w', encoding='utf-8').write(
            '<hierarchy><node bounds="[0,0][100,100]">'
            '<node text="سطر جوّه" bounds="[0,10][100,40]"/>'
            '</node></hierarchy>')
        if scan_file(good):
            print('LAYOUT_SELFTEST_FAIL: نص جوّه حدوده وطلع مخالفة.')
            ok = False
        scroll = os.path.join(d, 'scroll.xml')
        open(scroll, 'w', encoding='utf-8').write(
            '<hierarchy><node scrollable="true" bounds="[0,0][100,100]">'
            '<node text="سطر في جدول بيتسحب" bounds="[0,90][100,180]"/>'
            '</node></hierarchy>')
        if scan_file(scroll):
            print('LAYOUT_SELFTEST_FAIL: محتوى جدول بيتسحب وطلع مخالفة.')
            ok = False
    if ok:
        print('LAYOUT_SELFTEST=OK')
    return 0 if ok else 1


def main(argv):
    if '--selftest' in argv:
        return selftest()
    args = [a for a in argv if not a.startswith('--')]
    if not args:
        print('usage: layout_overflow.py DIR [--enforce]')
        return 2
    files = sorted(glob.glob(os.path.join(args[0], '**', '*.xml'), recursive=True))
    if not files:
        print('LAYOUT_BLIND: مفيش ملفات XML في %s — الحارس مش قادر يحكم.' % args[0])
        return 0
    total = 0
    bad_files = []
    for f in files:
        hits = scan_file(f)
        if hits:
            bad_files.append((f, hits))
            total += len(hits)
    over = sum(1 for _, hs in bad_files for h in hs if h[0] == 'OVER')
    edge = sum(1 for _, hs in bad_files for h in hs if h[0] == 'EDGE')
    print('LAYOUT_SCREENS=%d LAYOUT_OVERFLOWS=%d LAYOUT_EDGE=%d LAYOUT_FILES=%d'
          % (len(files), over, edge, len(bad_files)))
    for f, hits in bad_files[:40]:
        name = os.path.basename(f)
        for kind, text, nb, pb in hits[:2]:
            print('  %-6s %-30s %s  node=%s parent=%s' % (kind, name, text, nb, pb))
    if '--enforce' in argv and total:
        print('LAYOUT_FAIL: %d نص بيعدّي حدود أبوه.' % total)
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
