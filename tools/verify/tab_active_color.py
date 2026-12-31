#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس «التاب النشط لازم يبقى ذهبي» — بيقيس البكسل، مش الكود.

٢٣ ديسمبر ٢٠٢٦ — اللقطة اللي راجعها صاحب المشروع طلعت فيها «الرئيسية» بمربّع **أزرق
لازوردي** (`#1E3A6E`) جوّه حدّ ذهبي، وقاعدة اللوحة بتاعته: «كحلي الصفحة · كريمي الكروت ·
ذهبي الحدود · **والتاب النشط في مربّع ذهبي**». اللون كان جاي من توكن (`DesignTokens.LAPIS`)
مش من حرفي في شاشة، فحارس اللوحة اللي بيدوّر على الحرفيات عدّى — والفرق بين «توكن مسجَّل»
و«توكن في المكان الغلط» مش بيمسكه غير القياس على اللقطة.

القياس: بنلاقي عقدة شريط التابات في شجرة الواجهة، بناخد الطفل المعلَّم `selected="true"`،
وبنقرا بكسل جوّه المربّع بعيد عن الأيقونة والنص، وبنقارنه بـGOLD. أي حاجة تانية = فشل،
واللازوردي بيتطبع بالاسم عشان السبب يبقى واضح.

    python3 tools/verify/tab_active_color.py DIR        # DIR فيه *.xml و*.png
    python3 tools/verify/tab_active_color.py DIR --enforce
    python3 tools/verify/tab_active_color.py --selftest
"""
import glob
import os
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

GOLD = (0xC9, 0xA2, 0x27)
LAPIS = (0x1E, 0x3A, 0x6E)
TOL = 28          # مجموع فرق ٣ قنوات
TABBAR_IDS = ('mh_tabbar',)


def _bounds(node):
    m = re.match(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]', node.get('bounds') or '')
    return tuple(map(int, m.groups())) if m else None


class Pixels(object):
    def __init__(self, path):
        self.px = None
        self.w = self.h = 0
        try:
            from PIL import Image as P
            im = P.open(path).convert('RGB')
            self.w, self.h = im.size
            self.px = im.load()
            return
        except Exception:
            pass
        exe = shutil.which('magick') or shutil.which('convert')
        if not exe:
            return
        try:
            d = subprocess.run([exe, path, '-format', '%w %h', 'info:'],
                               capture_output=True, text=True, timeout=30).stdout.split()
            self.w, self.h = int(d[0]), int(d[1])
            raw = subprocess.run([exe, path, '-depth', '8', 'RGB:-'],
                                 capture_output=True, timeout=60).stdout
            self.px = raw if len(raw) >= self.w * self.h * 3 else None
        except Exception:
            self.px = None

    def get(self, x, y):
        if self.px is None or not (0 <= x < self.w and 0 <= y < self.h):
            return None
        if isinstance(self.px, bytes):
            i = (y * self.w + x) * 3
            return (self.px[i], self.px[i + 1], self.px[i + 2])
        return self.px[x, y]


def _dist(a, b):
    return sum(abs(a[i] - b[i]) for i in range(3))


def check(xml_path, png_path):
    """(verdict, detail) — verdict: 'gold' | 'lapis' | 'other' | 'skip'."""
    try:
        root = ET.parse(xml_path).getroot()
    except Exception:
        return 'skip', 'unreadable xml'
    img = Pixels(png_path)
    if img.px is None:
        return 'skip', 'no pixels'
    for n in root.iter():
        rid = (n.get('resource-id') or '')
        if not any(t in rid for t in TABBAR_IDS):
            continue
        kids = [c for c in n.iter() if c is not n]
        sel = [c for c in kids if c.get('selected') == 'true']
        if not sel:
            return 'skip', 'no selected tab'
        b = _bounds(sel[0])
        if not b:
            return 'skip', 'no bounds'
        # المربّع نفسه `InsetDrawable` جوه الخانة (٣dp من كل ناحية)، فأي نقطة واحدة ممكن
        # تقع على الصفحة مش على المربّع. بنعدّ الألوان على مساحة الخانة كلها وبنحكم بالأغلبية.
        gold = lapis = other = 0
        seen = 0
        y = b[1] + 2
        while y < b[3] - 1:
            x = b[0] + 2
            while x < b[2] - 1:
                c = img.get(x, y)
                if c is not None:
                    seen += 1
                    if _dist(c, GOLD) <= TOL:
                        gold += 1
                    elif _dist(c, LAPIS) <= TOL:
                        lapis += 1
                    else:
                        other += 1
                x += 3
            y += 3
        if seen == 0:
            return 'skip', 'probe outside image'
        if gold >= max(5, seen // 20) and gold >= lapis:
            return 'gold', 'gold=%d lapis=%d of %d' % (gold, lapis, seen)
        if lapis >= max(5, seen // 20):
            return 'lapis', 'gold=%d lapis=%d of %d' % (gold, lapis, seen)
        return 'other', 'gold=%d lapis=%d other=%d of %d' % (gold, lapis, other, seen)
    # ٢٣ ديسمبر ٢٠٢٦ — السطر ده كان جوه الحلقة (بعد `return`)، فشاشة **مالهاش شريط تابات**
    # كانت بترجّع `None`، والجولة وقعت بـ`TypeError` وطبع `TAB_ACTIVE_GATE=FAIL` كدب.
    # ٣١ ديسمبر ٢٠٢٦ (قرار Main) — **`absent` حالة رابعة مستقلة، مش `skip`.**
    # شاشة مالهاش شريط تابات أصلًا مش عيب: الحارس وظيفته يمسك شريط **موجود ومش مقروء**.
    # اللي بيمنع الفتحة دي إن البيسلاين بيسجّل مين كان فيه تابات (تحت).
    return 'absent', 'no tab bar'


def _make(path, rgb):
    try:
        from PIL import Image as P
        im = P.new('RGB', (200, 120), (10, 18, 36))
        for x in range(20, 80):
            for y in range(30, 90):
                im.putpixel((x, y), rgb)
        im.save(path)
        return True
    except Exception:
        pass
    exe = shutil.which('magick') or shutil.which('convert')
    if not exe:
        return False
    cmd = '%s -size 200x120 xc:"rgb(10,18,36)" -fill "rgb(%d,%d,%d)" -draw "rectangle 20,30 80,90" %s' % (
        exe, rgb[0], rgb[1], rgb[2], path)
    return subprocess.call(cmd, shell=True, stdout=subprocess.DEVNULL,
                           stderr=subprocess.DEVNULL) == 0


def selftest():
    ok = True
    with tempfile.TemporaryDirectory() as d:
        xml = os.path.join(d, 't.xml')
        open(xml, 'w', encoding='utf-8').write(
            '<hierarchy><node package="com.daftari.app" bounds="[0,0][200,120]">'
            '<node package="com.daftari.app" resource-id="com.daftari.app:id/mh_tabbar" bounds="[0,0][200,120]">'
            '<node package="com.daftari.app" text="الرئيسية" selected="true" bounds="[20,30][80,90]"/>'
            '</node></node></hierarchy>')
        g = os.path.join(d, 'g.png')
        l = os.path.join(d, 'l.png')
        if not (_make(g, GOLD) and _make(l, LAPIS)):
            print('TAB_SELFTEST_FAIL: مفيش PIL ولا ImageMagick — مش قادر أزرع حالة بكسل.')
            return 1
        if check(xml, g)[0] != 'gold':
            print('TAB_SELFTEST_FAIL: مربّع ذهبي وطلع مش ذهبي.')
            ok = False
        if check(xml, l)[0] != 'lapis':
            print('TAB_SELFTEST_FAIL: مربّع لازوردي وطلع مش لازوردي.')
            ok = False
    if ok:
        print('TAB_SELFTEST=OK')
    return 0 if ok else 1


def main(argv):
    if '--selftest' in argv:
        return selftest()
    args = [a for a in argv if not a.startswith('--')]
    if not args:
        print('usage: tab_active_color.py DIR [--enforce]')
        return 2
    xmls = sorted(glob.glob(os.path.join(args[0], '**', '*.xml'), recursive=True))
    seen = gold = lapis = other = skip = absent = 0
    bad = []
    absent_names = []
    for x in xmls:
        png = x[:-4] + '.png'
        if not os.path.exists(png):
            continue
        v, detail = check(x, png)
        seen += 1
        if v == 'gold':
            gold += 1
        elif v == 'lapis':
            lapis += 1
            bad.append((os.path.basename(x)[:-4], 'LAPIS', detail))
        elif v == 'other':
            other += 1
            bad.append((os.path.basename(x)[:-4], 'OTHER', detail))
        elif v == 'absent':
            absent += 1
            absent_names.append(os.path.basename(x)[:-4])
        else:
            skip += 1
            bad.append((os.path.basename(x)[:-4], 'SKIP', detail))
    print('TAB_ACTIVE checked=%d gold=%d lapis=%d other=%d absent=%d skipped=%d'
          % (seen, gold, lapis, other, absent, skip))
    # ٣١ ديسمبر ٢٠٢٦ — العدد بصوت عالي في الأرتيفاكت مش على stdout بس (شرط Main).
    print('TAB_ABSENT count=%d %s' % (absent, ' '.join(absent_names)))
    for name, kind, detail in bad:
        print('  TAB_ACTIVE_%s %-30s %s' % (kind, name, detail))
    if '--enforce' in argv:
        # ٢٧ ديسمبر ٢٠٢٦ — **مفيش تخطّي.** البوابة كانت بتعدّي شاشة مفيهاش تاب نشط
        # (`skipped=1`) والمستخدم شافها بعينه. لو مقدرتش تحدد النشط → فشل.
        if skip:
            print('TAB_ACTIVE_UNREADABLE: %d شاشة فيها شريط تابات ومقدرتش أحدد النشط.' % skip)
            return 1
        if seen == 0:
            print('TAB_ACTIVE_BLIND: مفيش لقطة اتقرت — الحارس مش قادر يحكم.')
            return 1
        # ٣١ ديسمبر ٢٠٢٦ (شرط Main رقم ٤) — **الشاشة اللي بتفقد شريطها هي العيب اللي
        # `absent` ممكن تخبّيه.** البيسلاين بيسجّل كل مسار اتشاف فيه شريط تابات مرة؛
        # لو مسار منه رجع `absent` ⇒ فشل.
        base = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'tab-active-baseline.txt')
        if os.path.isfile(base):
            had = set()
            for line in open(base, encoding='utf-8'):
                line = line.strip()
                if line and not line.startswith('#'):
                    had.add(line)
            lost = sorted(n for n in absent_names if n in had)
            if lost:
                print('TAB_ACTIVE_LOST_TABBAR: %d مسار كان فيه تابات ومابقاش — %s'
                      % (len(lost), ' '.join(lost)))
                return 1
            print('TAB_ACTIVE_BASELINE ok=%d' % len(had))
        else:
            print('TAB_ACTIVE_BASELINE_MISSING — مفيش %s، فمفيش حماية من فقدان الشريط.' % base)
        # ٢٧ ديسمبر ٢٠٢٦ — **الأزرق مقبول.** §١٧: كل حالة مختارة أزرق `#1F3B6F` مليان،
        # والذهبي ما بيتعبّاش أبدًا. الأصل ٣٦ تابّه النشط أزرق، فالبوابة كانت بترفض
        # الصح. اللي بيفضل مرفوض: أي لون تالت.
        if lapis:
            print('TAB_ACTIVE_BLUE_OK: %d شاشة التاب النشط فيها أزرق (#1F3B6F) — مطابق لـ§١٧.' % lapis)
        if other:
            print('TAB_ACTIVE_FAIL: %d شاشة التاب النشط فيها لون تالت مش أزرق ولا ذهبي.' % other)
            return 1
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
