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
MERGE = 80             # ٢٤ ديسمبر ٢٠٢٦ — أي لون قريب من الخلفية بالمسافة دي بيتدمج فيها.
                       # من غير الدمج، زوايا الشارة المستديرة بتورّي لون الكارت اللي تحتها
                       # كأنه «حبر»، فحارس التباين يقول ١٫٣٥ على شارة تباينها الحقيقي ٤٫٥.
BG_MIN_SHARE = 0.20    # الخلفية لازم تغطي ٢٠٪ على الأقل، وإلا المساحة مش نص على خلفية


# ٢٤ ديسمبر ٢٠٢٦ — «التصحيح للون المُعلَن».
# النص الصغير جدًا (١٠–١٣sp) ما بيوصلش لون الحبر الكامل في أي بكسل: أغمق بكسل بيكون
# خليط ٤٥٪ بين الحبر والخلفية. القياس على البكسل الأغمق بيقول ٢٫٧٥ لنص لونه المُعلَن
# INK وتباينه الحقيقي ١٢٫٦ — يعني الحارس كان بيبلّغ عن عيب مش موجود.
# الحل: لو البكسل الأغمق واقع على خط الخلط بين لون من بالِت التطبيق والخلفية، نرجّعه
# للون المُعلَن ونقيس بيه. لو مفيش لون مُعلَن يفسّره، يفضل بكسل زي ما هو (عيب حقيقي).
_PALETTE = None
_PALETTE_SRC = [
    ('app/src/main/java/com/daftari/app/blk2/B2.kt', r'(?:var|val)\s+([A-Z][A-Z0-9_]+)\s*=\s*0x([0-9A-Fa-f]{8})'),
    ('app/src/main/java/com/daftari/app/ui/blk3/DeepChrome.kt', r'(?:var|val)\s+([A-Z][A-Z0-9_]+)\s*=\s*0x([0-9A-Fa-f]{8})'),
]


def palette():
    global _PALETTE
    if _PALETTE is not None:
        return _PALETTE
    _PALETTE = []
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    for rel, pat in _PALETTE_SRC:
        try:
            src = open(os.path.join(root, rel), encoding='utf-8').read()
        except Exception:
            continue
        for name, hexv in re.findall(pat, src):
            v = int(hexv, 16)
            _PALETTE.append((name, ((v >> 16) & 0xFF, (v >> 8) & 0xFF, v & 0xFF)))
    return _PALETTE


def _snap(core, bgc):
    """(لون مُعلَن، تغطية) لو البكسل الأغمق واقع على خط الخلط بين لون من بالِت التطبيق
    والخلفية، وإلا None. إسقاط على القطعة المستقيمة مش مطابقة نقطة بنقطة: النص الرفيع
    بيطلع على تغطية مختلفة لكل قناة، فالمطابقة النقطية كانت بتفوّت الحالات الحقيقية."""
    best = None
    for name, c in palette():
        d = [c[i] - bgc[i] for i in range(3)]
        dd = sum(x * x for x in d)
        if dd < 400:
            continue
        v = [core[i] - bgc[i] for i in range(3)]
        a = sum(v[i] * d[i] for i in range(3)) / float(dd)
        if a < 0.30 or a > 1.02:
            continue
        perp = max(abs(v[i] - a * d[i]) for i in range(3))
        if perp <= 8 and (best is None or perp < best[0]):
            best = (perp, min(a, 1.0), name, c)
    return best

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
    # ٢٤ ديسمبر ٢٠٢٦ — بنقيس **جوه** العقدة، مش على حدودها. حدود العقدة فيها زوايا
    # مستديرة بتورّي اللي تحتها، وحدود/ظل بلون قريب من الخلفية. القياس على الحدود
    # خلّى حارس التباين يقول ١٫٣٥ على شارة تباينها الحقيقي ٤٫٥ (النص جوه، الكريم في الزاوية).
    iw = max(3, min(w // 4, max(0, w // 2 - 20)))
    ih = max(3, min(h // 4, max(0, h // 2 - 14)))
    if w - 2 * iw >= 8 and h - 2 * ih >= 8:
        b = (b[0] + iw, b[1] + ih, b[2] - iw, b[3] - ih)
    # ٢٤ ديسمبر ٢٠٢٦ — **الخلفية مش واحدة لكل عقدة.** عقدة واحدة ممكن تكون نص على كارت
    # كريمي وتحته شريط كحلي: القياس بخلفية واحدة (الأغلب) بيقول ٦٫٠٧ والصح ٤٫٣٥
    # (MUTED على كريمي باهت `(212,206,191)`). فبنقيس كمان **بالأشرطة الأفقية** وناخد
    # الأسوأ — الشريط اللي فيه الحرف بياخد خلفيته الحقيقية.
    band = _measure_bands(img, b)
    if band is not None:
        worst = band
    else:
        worst = None
    counts = {}
    total = 0
    if getattr(img, 'im', None) is not None:
        # مسار سريع: `crop().getcolors()` في C بدل حلقة بايثون على كل بكسل
        for cnt, c in (img.im.crop((b[0], b[1], b[2], b[3])).getcolors(maxcolors=1 << 20) or []):
            k = (c[0] // 8, c[1] // 8, c[2] // 8)
            if k not in counts:
                counts[k] = [0, [0, 0, 0], [255, 255, 255], [0, 0, 0]]
            counts[k][0] += cnt
            counts[k][1][0] += c[0] * cnt
            counts[k][1][1] += c[1] * cnt
            counts[k][1][2] += c[2] * cnt
            for ci in range(3):
                if c[ci] < counts[k][2][ci]:
                    counts[k][2][ci] = c[ci]
                if c[ci] > counts[k][3][ci]:
                    counts[k][3][ci] = c[ci]
            total += cnt
        res = _decide(counts, total, img, b)
        # ٢٤ ديسمبر ٢٠٢٦ — **قياس بالتوكنات.** عقدة واحدة ممكن تكون أوسع من نصها: في
        # `PrayRhythm` العقدة `[55,441][1025,503]` فيها كحلي كتير، والنص `MUTED` على
        # كريمي باهت = ٤٫٣٥ (تحت ٤٫٥) — والقياس بخلفية واحدة قال «نضيف». الحل: لو جوه
        # العقدة لون من بالِت التطبيق، اعتبره حبر واختبره على أرضية العقدة الحقيقية.
        tok = _measure_local(img, b)
        for cand in (tok, worst):
            if cand and res and cand[0] < res[0]:
                res = cand
        return res
    y = b[1]
    while y < b[3]:
        x = b[0]
        while x < b[2]:
            c = img.get(x, y)
            if c is not None:
                # تكميم خفيف: التدرّج والحواف المضادة ما تعملش ملايين ألوان
                k = (c[0] // 8, c[1] // 8, c[2] // 8)
                if k not in counts:
                    counts[k] = [0, [0, 0, 0], [255, 255, 255], [0, 0, 0]]
                counts[k][0] += 1
                counts[k][1][0] += c[0]
                counts[k][1][1] += c[1]
                counts[k][1][2] += c[2]
                for ci in range(3):
                    if c[ci] < counts[k][2][ci]:
                        counts[k][2][ci] = c[ci]
                    if c[ci] > counts[k][3][ci]:
                        counts[k][3][ci] = c[ci]
                total += 1
            x += 1
        y += 1
    res = _decide(counts, total, img, b)
    if res and worst and worst[0] < res[0]:
        return worst
    return res


def _measure_local(img, b):
    """أسوأ تباين بين **لون توكن** في العقدة واللون الملاصق له بالبكسل.

    ٢٤ ديسمبر ٢٠٢٦ — الخلفية مش حاجة واحدة لكل عقدة، ومش بالضرورة الأغلب في العقدة:
    عقدة `PrayRhythm` فيها كحلي (١٨٠٠ بكسل) وكريمي (١٠٠٠)، والنص `MUTED` قاعد على
    الكريمي. «خلفية العقدة = الأغلب» كانت بتدي ٢٫٨٢ (غلط) أو تتخلى عن القياس (أسوأ).
    الصح إننا ناخد خلفية كل بكسل حبر من **جيرانه** — ده اللي العين بتشوفه.
    """
    if getattr(img, 'im', None) is None:
        return None
    crop = img.im.crop((b[0], b[1], b[2], b[3]))
    w, h = crop.size
    if w < 6 or h < 6:
        return None
    px = crop.load()
    from collections import Counter
    hist = Counter()
    for j in range(h):
        for i in range(w):
            hist[px[i, j]] += 1
    total = w * h
    pals = palette()
    inks = []
    for c, cnt in hist.items():
        if cnt / float(total) < 0.012:
            continue
        for name, pc in pals:
            if max(abs(pc[k] - c[k]) for k in range(3)) <= 8:
                inks.append((c, pc))
                break
    if not inks:
        return None
    worst = None
    for ic, pc in inks:
        rows = set()
        for j in range(h):
            for i in range(w):
                if max(abs(px[i, j][k] - ic[k]) for k in range(3)) <= 10:
                    rows.add(j)
                    break
        ink_h = (max(rows) - min(rows) + 1) if rows else 0
        nb = Counter()
        for j in range(1, h - 1):
            for i in range(1, w - 1):
                if max(abs(px[i, j][k] - ic[k]) for k in range(3)) > 10:
                    continue
                for di, dj in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    q = px[i + di, j + dj]
                    if max(abs(q[k] - ic[k]) for k in range(3)) > 20:
                        nb[q] += 1
        if not nb:
            continue
        bg = nb.most_common(1)[0][0]
        r = ratio(pc, bg)
        if worst is None or r < worst[0]:
            worst = (r, bg, pc, total, ink_h)
    return worst


def _measure_bands(img, b):
    """أدق تباين في أي شريط أفقي ٤px جوه العقدة — كل شريط بخلفيته هو."""
    if getattr(img, 'im', None) is None:
        return None
    worst = None
    y = b[1]
    while y < b[3]:
        band = img.im.crop((b[0], y, b[2], min(y + 4, b[3])))
        cols = band.getcolors(maxcolors=1 << 20) or []
        if cols:
            counts, total = {}, 0
            for cnt, c in cols:
                k = (c[0] // 8, c[1] // 8, c[2] // 8)
                if k not in counts:
                    counts[k] = [0, [0, 0, 0], [255, 255, 255], [0, 0, 0]]
                counts[k][0] += cnt
                counts[k][1][0] += c[0] * cnt
                counts[k][1][1] += c[1] * cnt
                counts[k][1][2] += c[2] * cnt
                for ci in range(3):
                    if c[ci] < counts[k][2][ci]:
                        counts[k][2][ci] = c[ci]
                    if c[ci] > counts[k][3][ci]:
                        counts[k][3][ci] = c[ci]
                total += cnt
            r = _decide(counts, total, img, b)
            if r and (worst is None or r[0] < worst[0]):
                worst = r
        y += 4
    return worst


def _decide(counts, total, img=None, b=None):
    if total < 64:
        return None
    items = sorted(counts.values(), key=lambda v: -v[0])
    bgc = tuple(v // items[0][0] for v in items[0][1])
    if items[0][0] / float(total) < BG_MIN_SHARE:
        # ٢٤ ديسمبر ٢٠٢٦ — **مفيش خلفية غالبة ≠ مفيش نص.** قبل كده كان بيرجع None
        # (العقدة بتتخطى بصمت، والعداد بيقول «نضيف»). بنقيس محليًا بدل ما نتخلى.
        return _measure_local(img, b) if img is not None and b is not None else None
    # الحبر = اللون اللي بيغطي أكتر مساحة غير الخلفية (النص نفسه)، **مش الأبعد لونًا**.
    # اختيار «الأبعد» كان بيختار الحدّ أو الظلّ الغامق بدل الكريمي، فالعيب يعدّي.
    best = None
    for cnt, s, lo, hi in items[1:]:
        share = cnt / float(total)
        if share < INK_MIN_SHARE:
            continue
        c = tuple(v // cnt for v in s)
        # لون قريب من الخلفية = نفس الخلفية مقسومة على خانتين بالتكميم، أو حافة مستديرة
        # بتورّي اللي تحت الخلفية، مش حبر.
        if sum(abs(c[i] - bgc[i]) for i in range(3)) < MERGE:
            continue
        # **الأغلب مساحة بين الألوان البعيدة عن الخلفية** = حبر النص. جرّبت «الأبعد لونًا»
        # (بياخد الحدّ/الظلّ) و«أسوأ تباين» (بياخد هالة التحوّل المضاد) — الاتنين فوّتوا
        # الزر الكريمي-على-ذهبي. الإعداد ده هو اللي مسك العيب فعلًا على لقطة حقيقية.
        # ٢٤ ديسمبر ٢٠٢٦ — النص الرفيع: متوسط الخانة بيدي لون «مخلوط» مع الخلفية، فالتباين
        # يطلع أقل من الحقيقي (مثال: MUTED على كريم = ٥٫١، والمتوسط قال ٢٫٧٥). بناخد نواة
        # الحبر: البكسل الأبعد عن الخلفية جوه الخانة المختارة — ده اللون اللي التطبيق حاطّه.
        core = tuple(lo)
        far = tuple(hi)
        if sum(abs(far[i] - bgc[i]) for i in range(3)) > sum(abs(core[i] - bgc[i]) for i in range(3)):
            core = far
        if best is None or share > best[1]:
            best = (core, share, None)
    if best is None:
        return None
    inkc, _share, _ = best
    snap = _snap(inkc, bgc)
    if snap:
        inkc = snap[3]
    return ratio(inkc, bgc), bgc, inkc, total, (b[3] - b[1] if b else 0)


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
        r, bgc, inkc, total, ink_h = m
        # ٢٤ ديسمبر ٢٠٢٦ — «نص كبير» بيتقاس بارتفاع **الحبر** مش بارتفاع العقدة:
        # عقدة ٦٢px فيها نص ١٢sp كانت بتعدّي بحد ٣٫٠ وهي محتاجة ٤٫٥.
        big = (ink_h or (b[3] - b[1])) >= LARGE_PX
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
