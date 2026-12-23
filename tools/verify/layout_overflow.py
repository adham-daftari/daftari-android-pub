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

وبنقيس حاجة تانية: `CLIP_RISK` — النص بيلزق في حدّ أبوه **والأب عليه إطار/خلفية مرسومة**.
٢٣ ديسمبر ٢٠٢٦ — قرار المراجع: «النص لازق في حدّ أبوه» مش عيب لما الأب مالهوش إطار،
لأن مفيش حاجة مرسومة تقصّه. فبنشوف البكسلات: نقطة جوّه الحدّ ونقطة برّه على نفس العمود،
لو لونهم مختلف يبقى فيه خط/تعبئة مرسومة على الحدّ اللي النص لازق فيه = خطر قصّ.
**والقياس على بكسلات اللقطة نفسها، مش على تخمين من الكود.**

    python3 tools/verify/layout_overflow.py DIR        # DIR فيه ملفات *.xml (و*.png لو متاح)
    python3 tools/verify/layout_overflow.py DIR --enforce   # فشل لو فيه تجاوز أو زاد CLIP_RISK
    python3 tools/verify/layout_overflow.py --selftest      # لازم يفشل أحمر على حالة مزروعة
"""
import os
import re
import sys
import glob
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET

TOL = 2  # بكسل: تقريب رسم، مش تجاوز
EDGE = 6  # بكسل: النص بيلزق في حدّ أبوه — ده العيب اللي المراجع شافه في `MushafatCards`
          # (سطر «مدمج · 3.0 م.ب» على الحدّ الذهبي بالظبط: `bottom` النص = `bottom` الكارت).
          # مقارنة «برّه الأب» لوحدها ما بتمسكوش لأن الرقمين متساويين، والقصّ بيحصل
          # لأن الحدّ نفسه مرسوم جوّه.
APP_PKG = 'com.daftari.app'   # ٢٣ ديسمبر ٢٠٢٦ — نقيس تطبيقنا بس. أول قياس كان بيعدّ
                              # حوار إذن النظام (DENY / WHILE USING THE APP) وطلع ٢٤٤
                              # «خطر» معظمها مش شاشتنا أصلًا.
CLIP_BASELINE = 10            # ٢٣ ديسمبر ٢٠٢٦ — الرقم المقيس على ٤٩١ شاشة (٤٩٤ مسار).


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


class Image(object):
    """بكسلات اللقطة — PIL لو موجود، وإلا ImageMagick، وإلا مفيش قياس (None)."""

    def __init__(self, path):
        self.px = None
        self.w = self.h = 0
        try:
            from PIL import Image as PILImage
            im = PILImage.open(path).convert('RGB')
            self.w, self.h = im.size
            self.px = im.load()
            return
        except Exception:
            pass
        exe = shutil.which('magick') or shutil.which('convert')
        if not exe:
            return
        try:
            dims = subprocess.run([exe, path, '-format', '%w %h', 'info:'],
                                  capture_output=True, text=True, timeout=30).stdout.split()
            self.w, self.h = int(dims[0]), int(dims[1])
            raw = subprocess.run([exe, path, '-depth', '8', 'RGB:-'],
                                 capture_output=True, timeout=60).stdout
            if len(raw) < self.w * self.h * 3:
                self.w = self.h = 0
                return
            self.px = raw
        except Exception:
            self.w = self.h = 0
            self.px = b''

    def get(self, x, y):
        if self.px is None or not (0 <= x < self.w and 0 <= y < self.h):
            return None
        if isinstance(self.px, bytes):
            i = (y * self.w + x) * 3
            return (self.px[i], self.px[i + 1], self.px[i + 2])
        return self.px[x, y]


def _drawn_at_edge(img, parent, side, text_bounds):
    """فيه خط/تعبئة مرسومة على الحدّ اللي النص لازق فيه؟
    بنقارن بكسل جوّه الحدّ ببكسل برّه على نفس العمود، بعيد عن النص نفسه."""
    if img is None or img.px is None:
        return None
    x = parent[0] + 2
    if text_bounds[0] <= x <= text_bounds[2]:          # النقطة واقعة على النص؟ ابعد
        x = min(parent[2] - 3, text_bounds[2] + 4)
    if not (parent[0] <= x <= parent[2]):
        return None
    if side == 'bottom':
        yi, yo = parent[3] - 2, parent[3] + 3
    else:
        yi, yo = parent[1] + 2, parent[1] - 3
    a, b = img.get(x, yi), img.get(x, yo)
    if a is None or b is None:
        return None
    return sum(abs(a[i] - b[i]) for i in range(3)) > 12


def scan_file(path, img=None):
    """ترجّع list of (kind, text, node_bounds, parent_bounds, drawn)."""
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
        if node.get('package') and node.get('package') != APP_PKG:
            continue
        text = (node.get('text') or '').strip()
        if not text or not ancestors:
            continue
        parent = ancestors[-1]
        if parent.get('package') and parent.get('package') != APP_PKG:
            continue
        nb, pb = _bounds(node), _bounds(parent)
        if not nb or not pb:
            continue
        if _scrollable_above(ancestors):
            continue
        # برّه الأب؟
        if nb[3] > pb[3] + TOL or nb[1] < pb[1] - TOL or nb[2] > pb[2] + TOL or nb[0] < pb[0] - TOL:
            hits.append(('OVER', text[:60], nb, pb, None))
            continue
        if (pb[3] - pb[1]) <= 200:
            continue
        side = None
        if pb[3] - nb[3] <= EDGE:
            side = 'bottom'
        elif nb[1] - pb[1] <= EDGE:
            side = 'top'
        if side:
            hits.append(('EDGE', text[:60], nb, pb, _drawn_at_edge(img, pb, side, nb)))
    return hits


def _make_png(path, frame):
    """لقطة اصطناعية للاختبار الذاتي: صفحة رمادية، وجوّاها كارت أبيض (أو من غير كارت)."""
    try:
        from PIL import Image as PILImage, ImageDraw
        im = PILImage.new('RGB', (140, 300), (40, 40, 40))
        d = ImageDraw.Draw(im)
        if frame:
            d.rectangle([10, 10, 110, 260], fill=(240, 240, 240), outline=(200, 160, 60))
        im.save(path)
        return True
    except Exception:
        pass
    exe = shutil.which('magick') or shutil.which('convert')
    if not exe:
        return False
    if frame:
        cmd = ('%s -size 140x300 xc:"rgb(40,40,40)" -fill "rgb(240,240,240)" '
               '-stroke "rgb(200,160,60)" -draw "rectangle 10,10 110,260" %s' % (exe, path))
    else:
        cmd = '%s -size 140x300 xc:"rgb(40,40,40)" %s' % (exe, path)
    return subprocess.call(cmd, shell=True, stdout=subprocess.DEVNULL,
                           stderr=subprocess.DEVNULL) == 0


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
        # ٢٣ ديسمبر ٢٠٢٦ — CLIP_RISK: لازم يطلع أحمر لما الأب عليه إطار، وساكت لما مفيش.
        edge_xml = os.path.join(d, 'edge.xml')
        open(edge_xml, 'w', encoding='utf-8').write(
            '<hierarchy><node package="com.daftari.app" bounds="[0,0][120,120]">'
            '<node package="com.daftari.app" class="android.widget.FrameLayout" bounds="[10,10][110,260]">'
            '<node package="com.daftari.app" text="سطر لازق في الحدّ" bounds="[10,236][110,260]"/>'
            '</node></node></hierarchy>')
        framed = os.path.join(d, 'framed.png')
        flat = os.path.join(d, 'flat.png')
        if _make_png(framed, True) and _make_png(flat, False):
            hits = scan_file(edge_xml, Image(framed))
            risk = [h for h in hits if h[0] == 'EDGE' and h[4] is True]
            if not risk:
                print('LAYOUT_SELFTEST_FAIL: نص لازق في حدّ أبوه وعليه إطار وطلع نضيف.')
                ok = False
            hits = scan_file(edge_xml, Image(flat))
            risk = [h for h in hits if h[0] == 'EDGE' and h[4] is True]
            if risk:
                print('LAYOUT_SELFTEST_FAIL: أب مالهوش إطار واتعدّ خطر قصّ.')
                ok = False
        else:
            print('LAYOUT_SELFTEST_FAIL: مفيش PIL ولا ImageMagick — مش قادر أزرع حالة بكسل.')
            ok = False
        # النظام مش شاشتنا: نصوص حوار الإذن ما تتحسبش
        sysxml = os.path.join(d, 'sys.xml')
        open(sysxml, 'w', encoding='utf-8').write(
            '<hierarchy><node package="com.android.permissioncontroller" bounds="[0,0][120,120]">'
            '<node package="com.android.permissioncontroller" class="android.widget.Button" bounds="[10,10][110,110]">'
            '<node package="com.android.permissioncontroller" text="WHILE USING THE APP" bounds="[10,86][110,110]"/>'
            '</node></node></hierarchy>')
        if scan_file(sysxml, Image(framed)):
            print('LAYOUT_SELFTEST_FAIL: حوار إذن النظام اتحسب على إنه شاشتنا.')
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
    over = edge = clip = noframe = unmeasured = 0
    bad_files = []
    clip_rows = []
    measured_screens = 0
    for f in files:
        png = f[:-4] + '.png'
        img = Image(png) if os.path.exists(png) else None
        if img is not None and img.px is not None:
            measured_screens += 1
        hits = scan_file(f, img)
        if hits:
            bad_files.append((f, hits))
            total += len(hits)
        for kind, text, nb, pb, drawn in hits:
            if kind == 'OVER':
                over += 1
            else:
                edge += 1
                if drawn is True:
                    clip += 1
                    clip_rows.append((os.path.basename(f)[:-4], text, nb, pb))
                elif drawn is None:
                    unmeasured += 1
                else:
                    noframe += 1
    print('LAYOUT_SCREENS=%d LAYOUT_OVERFLOWS=%d LAYOUT_EDGE=%d LAYOUT_CLIP_RISK=%d '
          'LAYOUT_CLIP_NOFRAME=%d LAYOUT_CLIP_UNMEASURED=%d LAYOUT_PIXELS=%d LAYOUT_FILES=%d'
          % (len(files), over, edge, clip, noframe, unmeasured, measured_screens, len(bad_files)))
    if files and measured_screens == 0:
        print('LAYOUT_CLIP_BLIND: في XML ومفيش لقطات — CLIP_RISK ما اتقاسش.')
    for name, text, nb, pb in clip_rows:
        print('  CLIP_RISK %-28s %-34s node=%s parent=%s' % (name, text, nb, pb))
    for f, hits in bad_files[:40]:
        name = os.path.basename(f)
        for kind, text, nb, pb, drawn in hits[:2]:
            if kind == 'OVER':
                print('  %-6s %-30s %s  node=%s parent=%s' % (kind, name, text, nb, pb))
    if '--enforce' in argv:
        fail = False
        if over:
            print('LAYOUT_FAIL: %d نص بيعدّي حدود أبوه.' % over)
            fail = True
        if clip > CLIP_BASELINE:
            print('LAYOUT_FAIL: CLIP_RISK زاد %d > %d.' % (clip, CLIP_BASELINE))
            fail = True
        if fail:
            return 1
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
