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
INK_EDGE = 6   # بكسل: الحبر لازم يكون بعيد عن الحدّ المرسوم أكتر من كده
INK_DIFF = 60  # فرق اللون (مجموع ٣ قنوات) اللي بنعدّه «حبر» مش خلفية
LINE_COVERAGE = 0.7  # صف/عمود مغطّى أكتر من كده = خط الحدّ نفسه، مش حبر
# ٢٣ ديسمبر ٢٠٢٦ — البيسلاين **دَين بيتقلّ كل جولة لحد صفر**، مش سماحية دائمة.
# الرقم اللي بيتحط هنا هو المقيس في آخر جولة، وأي زيادة عليه تفشل.
# الجولة اللي قاست الحبر (مش مربّع النص) طلعت صفر على ٤٩١ شاشة، فالبيسلاين صفر:
# أي `CLIP_RISK` جديد يفشل الرن من أول مرة.
CLIP_BASELINE = 0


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


def _bg(img, parent):
    """لون الخلفية جوّه الأب: أكتر لون متكرر على شبكة نقاط (بعد تكميم ٨ مستويات)."""
    x1, y1, x2, y2 = parent
    xs = [x1 + 4 + i * max(1, (x2 - x1 - 8) // 12) for i in range(13)]
    ys = [y1 + 4 + i * max(1, (y2 - y1 - 8) // 12) for i in range(13)]
    counts = {}
    for y in ys:
        for x in xs:
            c = img.get(x, y)
            if c is None:
                continue
            k = (c[0] // 16, c[1] // 16, c[2] // 16)
            if k not in counts:
                counts[k] = [0, [0, 0, 0]]
            counts[k][0] += 1
            counts[k][1][0] += c[0]; counts[k][1][1] += c[1]; counts[k][1][2] += c[2]
    if not counts:
        return None
    best = max(counts.values(), key=lambda v: v[0])
    n = best[0]
    return (best[1][0] // n, best[1][1] // n, best[1][2] // n)


def _is_ink(c, bg):
    return c is not None and bg is not None and sum(abs(c[i] - bg[i]) for i in range(3)) > INK_DIFF


def _sides(nb, pb):
    """أنهي حدود الأب النص بيلزق فيها (كل الحدود الأربعة).

    ٢٣ ديسمبر ٢٠٢٦ — **بنستثني الحد اللي فيه مربّع النص = مربّع الأب بالظبط.**
    الزر «ابدأ الجلسة» في `CardsScreen` مربّع نصه = مربّع الزر، فالحبر اللي على
    بعد ١ بكسل من حدّه الشمال هو إطار الزر نفسه مش نص مقصوص. الشاشة اللي فحصتها
    بالعين: الكلمة في نص الزر وبعيد عن الحدّين. القياس على «نص جوّه حاوية» بس.
    """
    same_x = nb[0] == pb[0] and nb[2] == pb[2]
    same_y = nb[1] == pb[1] and nb[3] == pb[3]
    out = []
    if not same_y:
        if pb[3] - nb[3] <= EDGE and nb[3] <= pb[3] + TOL:
            out.append('bottom')
        if nb[1] - pb[1] <= EDGE and nb[1] >= pb[1] - TOL:
            out.append('top')
    if not same_x:
        if nb[0] - pb[0] <= EDGE and nb[0] >= pb[0] - TOL:
            out.append('left')
        if pb[2] - nb[2] <= EDGE and nb[2] <= pb[2] + TOL:
            out.append('right')
    return out


def _ink_distance(img, parent, side, nb):
    """بُعد أقرب حبر للنص عن الحدّ المرسوم اللي هو لازق فيه، بالبكسل.
    `None` = مش قادر يقيس. الحبر = البكسل اللي لونه مختلف عن خلفية الأب، والخط
    نفسه (صف/عمود مغطّى بالكامل) بيتخطّى."""
    if img is None or img.px is None:
        return None
    bg = _bg(img, parent)
    if bg is None:
        return None
    if side in ('bottom', 'top'):
        xs = list(range(max(nb[0], parent[0]) + 1, min(nb[2], parent[2]), 6)) or [nb[0] + 1]
        rng = range(1, 41)
        base = parent[3] if side == 'bottom' else parent[1]
        step = -1 if side == 'bottom' else 1
        for d in rng:
            y = base + step * d
            cols = [img.get(x, y) for x in xs]
            cols = [c for c in cols if c is not None]
            if not cols:
                return None
            ink = sum(1 for c in cols if _is_ink(c, bg))
            if ink / float(len(cols)) >= LINE_COVERAGE:
                continue          # خط الحدّ نفسه
            if ink >= 2:
                return d
        return 41
    ys = list(range(max(nb[1], parent[1]) + 1, min(nb[3], parent[3]), 6)) or [nb[1] + 1]
    base = parent[0] if side == 'left' else parent[2]
    step = 1 if side == 'left' else -1
    for d in range(1, 41):
        x = base + step * d
        rows = [img.get(x, y) for y in ys]
        rows = [c for c in rows if c is not None]
        if not rows:
            return None
        ink = sum(1 for c in rows if _is_ink(c, bg))
        if ink / float(len(rows)) >= LINE_COVERAGE:
            continue
        if ink >= 2:
            return d
    return 41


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
        for side in _sides(nb, pb):
            drawn = _drawn_at_edge(img, pb, side, nb)
            ink = _ink_distance(img, pb, side, nb) if drawn else None
            hits.append(('EDGE:' + side, text[:60], nb, pb, (drawn, ink)))
    return hits


def _make_png(path, frame, ink_y=None):
    """لقطة اصطناعية للاختبار الذاتي: صفحة رمادية، وجوّاها كارت أبيض بإطار ذهبي
    (أو من غير كارت)، وحبر أسود عند `ink_y` لو اتبعت."""
    try:
        from PIL import Image as PILImage, ImageDraw
        im = PILImage.new('RGB', (140, 300), (40, 40, 40))
        d = ImageDraw.Draw(im)
        if frame:
            d.rectangle([10, 10, 110, 260], fill=(240, 240, 240), outline=(200, 160, 60))
        if ink_y is not None:
            d.rectangle([20, ink_y, 70, ink_y + 4], fill=(20, 20, 20))
        im.save(path)
        return True
    except Exception:
        pass
    exe = shutil.which('magick') or shutil.which('convert')
    if not exe:
        return False
    if frame:
        cmd = ('%s -size 140x300 xc:"rgb(40,40,40)" -fill "rgb(240,240,240)" '
               '-stroke "rgb(200,160,60)" -draw "rectangle 10,10 110,260" ' % exe)
        if ink_y is not None:
            cmd += '-stroke none -fill "rgb(20,20,20)" -draw "rectangle 20,%d 70,%d" ' % (ink_y, ink_y + 4)
        cmd += path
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
        # ٢٣ ديسمبر ٢٠٢٦ — CLIP_RISK على **الحبر** مش مربّع النص: أحمر لما الحبر لازق
        # في الحدّ المرسوم، وساكت لما الكارت عنده حشو (زي `CardsScreen`)، وساكت لما مفيش إطار.
        edge_xml = os.path.join(d, 'edge.xml')
        open(edge_xml, 'w', encoding='utf-8').write(
            '<hierarchy><node package="com.daftari.app" bounds="[0,0][140,300]">'
            '<node package="com.daftari.app" class="android.widget.FrameLayout" bounds="[10,10][110,260]">'
            '<node package="com.daftari.app" text="سطر لازق في الحدّ" bounds="[10,236][110,260]"/>'
            '</node></node></hierarchy>')

        def _clip(hits):
            return [h for h in hits
                    if h[0].startswith('EDGE') and h[4][0] is True
                    and h[4][1] is not None and h[4][1] <= INK_EDGE]

        framed = os.path.join(d, 'framed.png')       # حبر لازق في الحدّ السفلي
        padded = os.path.join(d, 'padded.png')       # نفس المربّع، بس الحبر بعيد بحشو
        flat = os.path.join(d, 'flat.png')           # أب مالهوش إطار
        if _make_png(framed, True, 254) and _make_png(padded, True, 190) and _make_png(flat, False):
            if not _clip(scan_file(edge_xml, Image(framed))):
                print('LAYOUT_SELFTEST_FAIL: حبر لازق في حدّ مرسوم وطلع نضيف.')
                ok = False
            if _clip(scan_file(edge_xml, Image(padded))):
                print('LAYOUT_SELFTEST_FAIL: كارت فيه حشو واتعدّ خطر قصّ (ده غلط `CardsScreen`).')
                ok = False
            if _clip(scan_file(edge_xml, Image(flat))):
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
    over = edge = clip = boxhug = noframe = unmeasured = 0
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
        for kind, text, nb, pb, m in hits:
            if kind == 'OVER':
                over += 1
                continue
            edge += 1
            drawn, ink = m
            if drawn is None or (drawn and ink is None):
                unmeasured += 1
            elif not drawn:
                noframe += 1
            elif ink <= INK_EDGE:
                clip += 1
                clip_rows.append((os.path.basename(f)[:-4], '%s %s' % (kind[5:], text), nb, pb, ink))
            else:
                boxhug += 1
    print('LAYOUT_SCREENS=%d LAYOUT_OVERFLOWS=%d LAYOUT_EDGE=%d LAYOUT_CLIP_RISK=%d '
          'LAYOUT_CLIP_BOXHUG=%d LAYOUT_CLIP_NOFRAME=%d LAYOUT_CLIP_UNMEASURED=%d '
          'LAYOUT_PIXELS=%d LAYOUT_FILES=%d'
          % (len(files), over, edge, clip, boxhug, noframe, unmeasured,
             measured_screens, len(bad_files)))
    if files and measured_screens == 0:
        # ٢٣ ديسمبر ٢٠٢٦ — **الحارس الأعمى مش حارس.** جولة `tasmeevoice` على الـCI طلعت
        # `LAYOUT_PIXELS=0`: الـrunner ماعندوش PIL ولا ImageMagick، فـCLIP_RISK ما اتقاسش
        # خالص. سطر تحذير بيعدّي = بوابة بتقول «نضيف» وهي ما بصّتش.
        print('LAYOUT_CLIP_BLIND: في XML ومفيش لقطات مقروءة — CLIP_RISK ما اتقاسش '
              '(محتاج PIL أو ImageMagick على الـrunner).')
        # ٢٤ ديسمبر ٢٠٢٦ — **حارس مش قادر يقيس = حارس فاشل، مش حارس بيحذّر.** كان بيطبع
        # السطر ده ويكمّل بصفر مخالفات، فالـCI كان بيقول «مفيش قصّ» وهو أعمى تمامًا.
        if enforce:
            print('LAYOUT_CLIP_FAIL: الحارس أعمى في وضع --enforce — مش هنقول إن الشاشة سليمة.')
            return 2
    for name, text, nb, pb, ink in clip_rows:
        print('  CLIP_RISK %-28s %-34s ink=%dpx node=%s parent=%s' % (name, text, ink, nb, pb))
    for f, hits in bad_files[:40]:
        name = os.path.basename(f)
        for kind, text, nb, pb, _m in hits[:2]:
            if kind == 'OVER':
                print('  %-6s %-30s %s  node=%s parent=%s' % (kind, name, text, nb, pb))
    if '--enforce' in argv:
        fail = False
        if over:
            print('LAYOUT_FAIL: %d نص بيعدّي حدود أبوه.' % over)
            fail = True
        if files and measured_screens == 0:
            print('LAYOUT_FAIL: الحارس أعمى — مفيش صورة اتقرت، فمفيش قياس.')
            fail = True
        if clip > CLIP_BASELINE:
            print('LAYOUT_FAIL: CLIP_RISK زاد %d > %d.' % (clip, CLIP_BASELINE))
            fail = True
        if fail:
            return 1
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
