#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس تباين النص — بيقيس **البكسل اللي المستخدم بيشوفه**، مش قايمة أزواج مكتوبة بالإيد.

٢٣ ديسمبر ٢٠٢٦ — المراجع البصري لقى زر «نزّل المحرك» كريمي على ذهبي = ٢٫١٥:١. الزوج ده
ما كانش في قايمة `tools/verify/Contrast.kt`، فعدّى بصمت. القايمة المكتوبة بالإيد مش هتغطي
كل زوج (نص، خلفية) في التطبيق؛ كل شاشة جديدة بتجيب زوج جديد.

القياس هنا: لكل عقدة فيها نص، بناخد مساحتها من اللقطة، وبنحسب:
  • الخلفية = اللون الأغلب في المساحة.
  • النص = اللون الأبعد عن الخلفية اللي بيغطي ≥ ٠٫٥٪ من المساحة (الحبر).
  • النسبة = تباين WCAG بين الاتنين.
وتحت ٤٫٥ (٣٫٠ للنص الكبير: ارتفاع العقدة ≥ ٤٠ بكسل) = مخالفة.

    python3 tools/verify/text_contrast.py DIR [--enforce]
    python3 tools/verify/text_contrast.py --selftest
"""
import glob
import os
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

MIN_RATIO = 4.5
MIN_RATIO_LARGE = 3.0
LARGE_PX = 40          # ارتفاع العقدة اللي بنعدّه «نص كبير»
INK_MIN_SHARE = 0.005  # أقل نسبة تغطية نعدّها حبر
BG_MIN_SHARE = 0.20    # الخلفية لازم تغطي ٢٠٪ على الأقل، وإلا المساحة مش نص على خلفية


def _bounds(node):
    m = re.match(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]', node.get('bounds') or '')
    return tuple(map(int, m.groups())) if m else None


class Pixels(object):
    def __init__(self, path):
        self.im = None
        self.px = None
        self.w = self.h = 0
        try:
            from PIL import Image as P
            im = P.open(path).convert('RGB')
            self.w, self.h = im.size
            self.px = im.load()
            self.im = im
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


def _lum(c):
    def ch(v):
        v = v / 255.0
        return v / 12.92 if v <= 0.03928 else ((v + 0.055) / 1.055) ** 2.4
    return 0.2126 * ch(c[0]) + 0.7152 * ch(c[1]) + 0.0722 * ch(c[2])


def ratio(a, b):
    la, lb = _lum(a), _lum(b)
    hi, lo = max(la, lb), min(la, lb)
    return (hi + 0.05) / (lo + 0.05)


def measure(img, b):
    """(نسبة، لون الخلفية، لون النص، عدد البكسلات) أو None لو المساحة مش قابلة للقياس."""
    w = b[2] - b[0]
    h = b[3] - b[1]
    if w < 8 or h < 8:
        return None
    counts = {}
    total = 0
    if getattr(img, 'im', None) is not None:
        # مسار سريع: `crop().getcolors()` في C بدل حلقة بايثون على كل بكسل
        for cnt, c in (img.im.crop((b[0], b[1], b[2], b[3])).getcolors(maxcolors=1 << 20) or []):
            k = (c[0] // 8, c[1] // 8, c[2] // 8)
            if k not in counts:
                counts[k] = [0, [0, 0, 0]]
            counts[k][0] += cnt
            counts[k][1][0] += c[0] * cnt
            counts[k][1][1] += c[1] * cnt
            counts[k][1][2] += c[2] * cnt
            total += cnt
        return _decide(counts, total)
    y = b[1]
    while y < b[3]:
        x = b[0]
        while x < b[2]:
            c = img.get(x, y)
            if c is not None:
                # تكميم خفيف: التدرّج والحواف المضادة ما تعملش ملايين ألوان
                k = (c[0] // 8, c[1] // 8, c[2] // 8)
                if k not in counts:
                    counts[k] = [0, [0, 0, 0]]
                counts[k][0] += 1
                counts[k][1][0] += c[0]
                counts[k][1][1] += c[1]
                counts[k][1][2] += c[2]
                total += 1
            x += 1
        y += 1
    return _decide(counts, total)


def _decide(counts, total):
    if total < 64:
        return None
    items = sorted(counts.values(), key=lambda v: -v[0])
    bgc = tuple(v // items[0][0] for v in items[0][1])
    if items[0][0] / float(total) < BG_MIN_SHARE:
        return None
    # الحبر = اللون اللي بيغطي أكتر مساحة غير الخلفية (النص نفسه)، **مش الأبعد لونًا**.
    # اختيار «الأبعد» كان بيختار الحدّ أو الظلّ الغامق بدل الكريمي، فالعيب يعدّي.
    best = None
    for cnt, s in items[1:]:
        share = cnt / float(total)
        if share < INK_MIN_SHARE:
            continue
        c = tuple(v // cnt for v in s)
        # لون قريب من الخلفية = نفس الخلفية مقسومة على خانتين بالتكميم، مش حبر.
        if sum(abs(c[i] - bgc[i]) for i in range(3)) < 90:
            continue
        # **الأغلب مساحة بين الألوان البعيدة عن الخلفية** = حبر النص. جرّبت «الأبعد لونًا»
        # (بياخد الحدّ/الظلّ) و«أسوأ تباين» (بياخد هالة التحوّل المضاد) — الاتنين فوّتوا
        # الزر الكريمي-على-ذهبي. الإعداد ده هو اللي مسك العيب فعلًا على لقطة حقيقية.
        if best is None or share > best[1]:
            best = (c, share)
    if best is None:
        return None
    return ratio(best[0], bgc), bgc, best[0], total


def scan(xml_path, png_path):
    out = []
    try:
        root = ET.parse(xml_path).getroot()
    except Exception:
        return out
    img = Pixels(png_path)
    if img.px is None:
        return out
    for n in root.iter():
        if (n.get('package') or '') not in ('', 'com.daftari.app'):
            continue
        t = (n.get('text') or '').strip()
        if not t:
            continue
        b = _bounds(n)
        if not b:
            continue
        m = measure(img, b)
        if not m:
            continue
        r, bgc, inkc, total = m
        big = (b[3] - b[1]) >= LARGE_PX
        need = MIN_RATIO_LARGE if big else MIN_RATIO
        if r < need:
            out.append((t[:40], round(r, 2), need, bgc, inkc, b))
    return out


def _mkpng(path, bg, fg):
    try:
        from PIL import Image as P, ImageDraw
        im = P.new('RGB', (240, 60), bg)
        d = ImageDraw.Draw(im)
        for i in range(6):
            d.rectangle([12 + i * 36, 20, 12 + i * 36 + 18, 44], fill=fg)
        im.save(path)
        return True
    except Exception:
        pass
    exe = shutil.which('magick') or shutil.which('convert')
    if not exe:
        return False
    cmd = ('%s -size 240x60 xc:"rgb(%d,%d,%d)" -fill "rgb(%d,%d,%d)" '
           '-draw "rectangle 12,20 30,44" -draw "rectangle 48,20 66,44" '
           '-draw "rectangle 84,20 102,44" %s') % (exe, bg[0], bg[1], bg[2], fg[0], fg[1], fg[2], path)
    return subprocess.call(cmd, shell=True, stdout=subprocess.DEVNULL,
                           stderr=subprocess.DEVNULL) == 0


def selftest():
    ok = True
    with tempfile.TemporaryDirectory() as d:
        xml = os.path.join(d, 'n.xml')
        open(xml, 'w', encoding='utf-8').write(
            '<hierarchy><node package="com.daftari.app" text="نزّل المحرك" bounds="[10,10][230,50]"/></hierarchy>')
        bad = os.path.join(d, 'bad.png')
        good = os.path.join(d, 'good.png')
        if not (_mkpng(bad, (0xC9, 0xA2, 0x27), (0xF8, 0xF1, 0xE0)) and
                _mkpng(good, (0xC9, 0xA2, 0x27), (0x0A, 0x12, 0x24))):
            print('TEXT_CONTRAST_SELFTEST_FAIL: مفيش PIL ولا ImageMagick.')
            return 1
        if not scan(xml, bad):
            print('TEXT_CONTRAST_SELFTEST_FAIL: كريمي على ذهبي (٢٫١٥) وطلع نضيف.')
            ok = False
        if scan(xml, good):
            print('TEXT_CONTRAST_SELFTEST_FAIL: حبر على ذهبي (٧٫٧) وطلع مخالفة.')
            ok = False
    if ok:
        print('TEXT_CONTRAST_SELFTEST=OK')
    return 0 if ok else 1


def main(argv):
    if '--selftest' in argv:
        return selftest()
    args = [a for a in argv if not a.startswith('--')]
    if not args:
        print('usage: text_contrast.py DIR [--enforce]')
        return 2
    xmls = sorted(glob.glob(os.path.join(args[0], '**', '*.xml'), recursive=True))
    checked = fails = measured = 0
    rows = []
    for x in xmls:
        png = x[:-4] + '.png'
        if not os.path.exists(png):
            continue
        checked += 1
        hits = scan(x, png)
        if hits:
            fails += len(hits)
            for h in hits:
                rows.append((os.path.basename(x)[:-4],) + h)
        measured += 1
    print('TEXT_CONTRAST screens=%d measured=%d violations=%d' % (checked, measured, fails))
    # ٢٤ ديسمبر ٢٠٢٦ — **كل الصفوف، مش ٤٠.** التحليل بيمشي على الأزواج المتكرّرة
    # (توكن واحد بيعمل عشرات العيوب)، و٤٠ صف مش كفاية تبان كل الأزواج.
    rows.sort(key=lambda r: r[2])
    for name, text, r, need, bgc, inkc, b in rows[:400]:
        print('  TEXT_CONTRAST_LOW %-26s %-30s ratio=%.2f < %.1f bg=%s ink=%s' % (name, text, r, need, bgc, inkc))
    if '--enforce' in argv:
        if measured == 0:
            print('TEXT_CONTRAST_BLIND: مفيش لقطة اتقرت — الحارس مش قادر يحكم.')
            return 1
        if fails:
            print('TEXT_CONTRAST_FAIL: %d نص تحت الحد.' % fails)
            return 1
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
