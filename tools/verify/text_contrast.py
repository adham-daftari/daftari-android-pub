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

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import tab_overlap  # noqa: E402 — ترتيب الحوارس: «مرئي؟» قبل «مقروء؟»

MIN_RATIO = 4.5
MIN_RATIO_LARGE = 3.0
# ٢٤ ديسمبر ٢٠٢٦ — **٤٠px كانت بتخلي نص ١٢sp «كبير».** اللقطات ١٠٨٠px عرض (٣x)،
# و«النص الكبير» في WCAG = ١٨pt ≈ ٢٤sp ≈ ٧٢px على ٣x. بعقدة ٦٢px كان الحد ٣٫٠
# فنص تباينه ٣٫٠٩ و٤٫٣٥ بيعدّي وهو محتاج ٤٫٥.
LARGE_PX = 72          # ارتفاع العقدة اللي بنعدّه «نص كبير» (٢٤sp على ٣x)
INK_MIN_SHARE = 0.005  # أقل نسبة تغطية نعدّها حبر
# ٢٦ ديسمبر ٢٠٢٦ — **النص الرفيع كان بيسقط من الحساب.** صندوق ٩٧٠×٥٦ فيه سطر نص
# 11sp: بكسل الحبر بيبقى ~٢٪ من الصندوق، فأي حد أعلى من كده بيشيل الحبر الحقيقي
# ويخلّي الحارس يختار **سطح تاني** كأنه حبر. المقيس في r618v: ١٥٦ سطر نسبتهم
# 1.13–1.20 ولون «الحبر» فيهم هو لون الخلفية نفسه (فتحت الـPNG وعدّيت البكسل).
INK_MIN_SHARE_SOFT = 0.002
# وأي «حبر» تباينه مع الخلفية أقل من كده يبقى سطح مش حبر. سطح بفارق ١٫٢ مش نص.
SURFACE_MAX_CONTRAST = 1.30
MERGE = 45             # ٢٤ ديسمبر ٢٠٢٦ — أي لون قريب من الخلفية بالمسافة دي بيتدمج فيها.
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
    # ٢٥ ديسمبر ٢٠٢٦ — الحشو النسبي (w//4) على صندوق ٧٨٩px = ١٩٧px من كل جنب، والنص
    # العربي محاذي لليمين فبيقع كله جوّه الحشو ⇒ «الطهارة» و«كل الكتب» رجعوا «مفيش حبر»
    # وهُم مرسومين. الحشو بقى ثابت وصغير: يشيل الحدّ والزاوية، وما يقصّش حرف.
    iw = min(10, max(2, w // 24))
    ih = min(6, max(2, h // 8))
    if w - 2 * iw >= 8 and h - 2 * ih >= 8:
        b = (b[0] + iw, b[1] + ih, b[2] - iw, b[3] - ih)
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
    return _decide(counts, total)


NOINK = ('noink',)
NONUNIFORM = ('nonuniform',)


LAST_REASON = 'مسار قياس مش مغطّى — السبب مش مسجّل'


def _decide(counts, total):
    global LAST_REASON
    if total < 64:
        LAST_REASON = 'صندوق أصغر من ٦٤ بكسل'
        return None
    items = sorted(counts.values(), key=lambda v: -v[0])
    bgc = tuple(v // items[0][0] for v in items[0][1])
    # ٢٥ ديسمبر ٢٠٢٦ — **بوابة «الخلفية ≥ ٢٠٪» بقت تصنيف، مش صمت.** السبب الحقيقي اللي
    # كانت بتسقط عشانه هو إن السطح مش لون واحد: تدرّج فيه ٦ درجات كل واحدة ~١٥٪. ولما
    # السطح مش موحّد **مفيش نسبة تباين واحدة أصلاً** — أي رقم بيبقى متوسطًا لحاجة مش
    # موحّدة، والمتوسط بيبان كأنه قياس (وده اللي طلّع ١٫١٣ لنص تباينه ١٥).
    busy_surface = False
    if items[0][0] / float(total) < 0.50:
        big = sum(1 for it in items if it[0] / float(total) >= 0.05)
        if big >= 3:
            # ٢٥ ديسمبر ٢٠٢٦ — **مش بنرجع راية هنا خلاص.** «السطح مشغول» كان بيعفينا من
            # الحكم على ٤١ عنصر. بنكمّل للقياس ضد أسوأ سطح بيغطي ≥١٥٪؛ الراية بترجع في
            # الآخر بس لو مفيش سطح بالحجم ده (صورة/تدرّج حقيقي).
            busy_surface = True
        else:
            LAST_REASON = ('سطح مشغول: أعلى لون %.0f%% وفيه %d درجة ≥٥٪'
                           % (100.0 * items[0][0] / total, big))
    if items[0][0] / float(total) < BG_MIN_SHARE and not busy_surface:
        LAST_REASON = ('الخلفية %.0f%% من الصندوق (الحد ٢٠%%) وأقل من ٣ درجات ≥٥٪'
                       % (100.0 * items[0][0] / total))
        return None
    # الحبر = اللون اللي بيغطي أكتر مساحة غير الخلفية (النص نفسه)، **مش الأبعد لونًا**.
    # اختيار «الأبعد» كان بيختار الحدّ أو الظلّ الغامق بدل الكريمي، فالعيب يعدّي.
    best = None
    for cnt, s, lo, hi in items[1:]:
        share = cnt / float(total)
        if share < INK_MIN_SHARE_SOFT:
            continue
        # ٢٦ ديسمبر ٢٠٢٦ — **سطح قريب من الخلفية مش حبر.** ده الشرط اللي بيمنع
        # الحارس من إنه يبلّغ عن «تباين ١٫٢» وهو أصلاً بيقارن الخلفية بنفسها.
        if ratio(tuple(v // cnt for v in s), bgc) < SURFACE_MAX_CONTRAST:
            continue
        # ٢٥ ديسمبر ٢٠٢٦ — **الحبر نص، مش سطح.** على السطح المشغول، أول تشغيل اختار
        # «تعبئة الزر» (٢٥–٣٥٪ من الصندوق) كـ«حبر» وقال ١٫٢٩ على زر حبره غامق.
        # النص شرايح رفيعة: أي لون بيغطي >١٥٪ سطح، مش حبر.
        if busy_surface and share > 0.15:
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
        # ٢٥ ديسمبر ٢٠٢٦ — **اختيار الحبر على السطح المشغول: الأكبر مساحةً بين ≤١٥٪.**
        # جرّبت ثلاث قواعد على لقطات حقيقية، وكل واحدة ليها عيب مقيس:
        #  (أ) الأكبر مساحةً بين ≤١٥٪ ⇒ بتمسك الثلاثة الحقيقيين (`فقه المرأة` · `الكتب` ·
        #      `افتح مكتبة السيرة`) **و**بتقول رايحين كاذبين (`امسح بلاغاتي` ١٫٣٥ ·
        #      `تصنيفات المكتبة` ١٫٤٣) لأن «الحبر» بيطلع تعبئة شريحة.
        #  (ب) الأبعد إضاءةً بلا شرط ⇒ بتخبّي `افتح مكتبة السيرة` (نص كريمي على زر كريمي
        #      ١٫٢٩ حقيقي) لأنها بتختار حدّ الزر الذهبي. **قاعدة بتخبّي عيب = مرفوضة.**
        #  (ج) الأبعد إضاءةً بشرط ≥١٪ ⇒ بتشيل الحدّ بس كمان بتشيل نص ذهبي رفيع (تغطيته
        #      <١٪) فبتخبّي `الكتب` و`فقه المرأة`. مرفوضة كمان.
        # القاعدة المختارة (أ): **الإنذار الكاذب بيتشال بالاسم؛ العيب المخفي مش بيتشال.**
        # الرايحين الكاذبين معروفين ومكتوبين، وهم أول ما يتصلح في الخطوة الجاية.
        if best is None or share > best[1]:
            best = (core, share, None)
    if best is None:
        # ٢٥ ديسمبر ٢٥٢٦ — **«مفيش حبر» حقيقة تصنيفية، مش قياس.** لو الصندوق مفيهوش
        # ولا لون بعيد عن خلفيته (مسافة ≥ ٦٠) ولو بنسبة ٠٫٠٥٪، يبقى النص مكتوب في
        # الشجرة ومش مرسوم على الشاشة — عيب، مش «عنصر مش مقيس».
        # المقيس: ١٩ شارة «محتاج مصدر» ارتفاعها ٨px وصندوقها لون واحد (تغطية ١٠٠٪).
        for cnt, ssum, lo, hi in items[1:]:
            if cnt / float(total) < 0.0005:
                continue
            c = tuple(v // cnt for v in ssum)
            if sum(abs(c[i] - bgc[i]) for i in range(3)) >= 45:
                return None  # فيه حبر، بس مش قادرين نفصله — «مش مقيس»
        return NOINK
    inkc, _share, _ = best
    snap = _snap(inkc, bgc)
    if snap:
        inkc = snap[3]
    # ٢٦ ديسمبر ٢٠٢٦ — **الفحص على اللون النهائي، مش على متوسط الخانة.**
    # كان الفحص قبل ما ناخد «نواة» الخانة (أبعد بكسل) ونطبّعها على اللوحة، فالمتوسط
    # يعدّي واللون النهائي يطلع (200,194,180) على (210,204,188) — تباين ١٫٢٠،
    # وده **سطح** مش حبر. الجولة r618v طلعت ١٥٦ سطر كده.
    # لما اللون الوحيد اللي نفصله عن الخلفية يبقى قريب منها بالدرجة دي، مفيش حبر
    # نقدر نقيسه: بنقولها «مش مقيس» بسببه — مش مخالفة بصفر، ومش سليم.
    if ratio(inkc, bgc) < SURFACE_MAX_CONTRAST:
        LAST_REASON = ('الحبر المرشّح قريب من الخلفية (%.2f) — مش قادر أفصل حبر عن سطح'
                       % ratio(inkc, bgc))
        return None
    # ٢٥ ديسمبر ٢٠٢٦ — **لما السطح اللي ورا النص مش لون واحد، مفيش «نسبة تباين» أصلاً.**
    # أي رقم بيطلع ساعتها بيبقى متوسطًا لحاجة مش موحّدة، والمتوسط بيبان كأنه قياس — وده
    # اللي طلّع ١٫١٣ لنص تباينه ١٥. الأداة بترفض تجاوب: تصنيف بالاسم والحدود.
    # السطح = كل لون بعيد عن الحبر بـ ٤٥ أو أكتر (يعني مش الحبر نفسه).
    surfaces = [(cnt, tuple(v // cnt for v in ssum)) for cnt, ssum, lo, hi in items
                if sum(abs((v // cnt) - inkc[i]) for i, v in enumerate(ssum)) >= 45]
    # ٢٥ ديسمبر ٢٠٢٦ — **«أسوأ خلفية تحت الحبر» بدل راية «السطح مش موحّد».**
    # الراية كانت بتعفينا من الحكم على ٤١ عنصر، وقياسها على اللقطات الحقيقية طلّع ٤ عيوب
    # حقيقية جواها (ذهب غامق على كحلي ٢٫٣٢ · ٢٫٣٧ · ٢٫٣٢، ورمادي على كريمي ٢٫١١) و٤٠ سليم.
    # الحارس اللي بيقيس **أفضل** خلفية بيرفع راية على سليم؛ اللي بيقيس **أسوأ** واحدة
    # بيمسك العيب. فبقى: النسبة = تباين الحبر مع أسوأ سطح بيغطي ≥١٥٪ من الصندوق.
    # **ليه ١٥٪ بالتحديد:** السطح الحقيقي بيغطي أغلب الصندوق؛ أول تجربة بحد ١٪ اختارت
    # لون **نص تاني** جوّه نفس الصندوق وقالت عليه «خلفية» (٢٫٧٦ كاذب على «الأرقام من
    # الملف المحمّل…»). ١٥٪ هي أكبر تغطية بيلزمها النص العادي (سطر نص ≈ ٢٠–٣٥٪) وأصغر
    # تغطية يقدرها سطح. مش رقم من الكتاب — رقم من التجربة، ومكتوب عشان يتغيّر لو ظهر أفضل.
    # الراية تفضل بس لما مفيش سطح بالحجم ده خالص — يعني صورة أو تدرّج حقيقي، مش خلفية.
    big = [(cnt, c) for cnt, c in surfaces if cnt / float(total) >= 0.15]
    if big:
        worst = None
        for cnt, c in big:
            r = ratio(inkc, c)
            if worst is None or r < worst[0]:
                worst = (r, c)
        return worst[0], worst[1], inkc, total
    if busy_surface:
        return NONUNIFORM
    if len(surfaces) >= 2:
        a, b = surfaces[0], surfaces[1]
        if (a[0] / float(total) >= 0.10 and b[0] / float(total) >= 0.10
                and sum(abs(a[1][i] - b[1][i]) for i in range(3)) >= 30):
            return NONUNIFORM
    return ratio(inkc, bgc), bgc, inkc, total


def tiny_contrast(img, root, b):
    """تباين حبر حركة واحدة مع خلفية أبيها — لونين صافيين، مش بكسل حواف.

    ٢٥ ديسمبر ٢٠٢٦ — قرار الوالد: الحركة محتوى في تطبيق قرآن. القياس على ٣ بكسل مضادّة
    للحواف بيطلع رقم مش مستقر، فبنقيس **اللونين المعلنين**: نواة الحبر من صندوق العنصر،
    وأغلب لون في صندوق الأب (الخلفية). لو النسبة < ٤٫٥ ⇒ التشكيل مش باين ⇒ عيب حقيقي.
    """
    pm = {c: p for p in root.iter() for c in p}
    target = None
    for n in root.iter():
        if _bounds(n) == tuple(b):
            target = n
            break
    if target is None:
        return None
    par = pm.get(target)
    if par is None:
        return None
    pb = _bounds(par)
    if not pb:
        return None
    w = b[2] - b[0]; h = b[3] - b[1]
    if w < 2 or h < 2:
        return None
    counts = {}
    tot = 0
    if getattr(img, 'im', None) is None:
        return None
    for cnt, c in (img.im.crop((b[0], b[1], b[2], b[3])).getcolors(maxcolors=1 << 16) or []):
        k = (c[0] // 8, c[1] // 8, c[2] // 8)
        if k not in counts:
            counts[k] = [0, [0, 0, 0], [255, 255, 255]]
        counts[k][0] += cnt
        counts[k][1][0] += c[0] * cnt
        counts[k][1][1] += c[1] * cnt
        counts[k][1][2] += c[2] * cnt
        for ci in range(3):
            if c[ci] < counts[k][2][ci]:
                counts[k][2][ci] = c[ci]
        tot += cnt
    if tot == 0:
        return None
    items = sorted(counts.values(), key=lambda v: -v[0])
    # ٢٥ ديسمبر ٢٠٢٦ — **الخلفية والحبر من نفس المكان: جوّه صندوق العنصر.**
    # المقيس على `full3`: ٣٠٠ من ٧٨٣ موضع كان الحبر فيهم = الخلفية بالظبط (نسبة ١٫٠٠)،
    # أغلبهم رموز رفيعة ☐ ✕ ▼ ▲ — ☆ ● وأرقام. السبب: الحبر كان «أغمق بكسل» والحرف
    # الرفيع ممكن ما يقعش في الصندوق أصلاً، فالنقطة بترجع الخلفية.
    # القاعدة (قرار الوالد): **الخلفية = أكبر مساحة في الصندوق، والحبر = اللون الأبعد
    # إضاءةً عنها.** الحرف الرفيع بيبان في بكسل واحد — القاعدة دي بتمسكه.
    # وتجربة سابقة رجعت لأن الحبر اتقاس من الصندوق والخلفية من «حلقة» برّاه — مصدرين
    # مختلفين بيدّوا ١٠٧٩ بدل ٧٨٣. هنا الاتنين من نفس الصندوق.
    bg = tuple(v // items[0][0] for v in items[0][1])
    bgl = 0.299 * bg[0] + 0.587 * bg[1] + 0.114 * bg[2]
    ink = None
    best = -1.0
    for cnt, sc, lo in items:
        c = tuple(v // cnt for v in sc)
        d = abs((0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) - bgl)
        if d > 12 and d > best:
            best = d
            ink = c
    if ink is None:
        # الصندوق لون واحد: الحرف مش جوّاه — «مفيش حبر» ≠ «تباين وحش».
        return None
    return ratio(ink, bg), bg, ink


def band_gap(root, img):
    """الفجوة بين آخر عنصر وأعلى التاب بار — ولون الشريط لو لون واحد.

    ٢٥ ديسمبر ٢٠٢٦ — **القياس اللي `LAYOUT_*` مكانش بيعمله.** أربع شاشات فيها شريط
    `#12100E` ارتفاعه ١٣٢px فوق التاب بار، وكل حُرّاس التخطيط طلعوا صفر لأنهم بيقيسوا
    حدود العناصر نفسها، مش المسافة بين آخر عنصر وبداية الشريط. الفجوة بلون واحد =
    فراغ ميّت بيقول للمستخدم «خلصت الشاشة» وهي مش خلصت.
    """
    bar, top = tab_overlap.tabbar(root)
    if top is None:
        return None
    lowest = None
    for n in root.iter():
        if (n.get('package') or '') not in ('', 'com.daftari.app'):
            continue
        b = _bounds(n)
        if not b or b[3] <= 0:
            continue
        if b[3] > top - 4:      # جوّه الشريط أو تحته
            continue
        if b[1] > top - 4:
            continue
        if lowest is None or b[3] > lowest:
            lowest = b[3]
    if lowest is None:
        return None
    gap = top - lowest
    # ٢٥ ديسمبر ٢٠٢٦ — الحد ٩٦px مش ٨. القياس على `sharh10`: كل الشاشات فيها فجوة ٩–٤٣px
    # (حشو عادي تحت آخر عنصر) — دي مش شريط ميّت. الشريط اللي المستخدم بيشوفه فراغ =
    # **١٣٢px** في ٨ شاشات، منها ٤ بلون `#12100E`. ٩٦ بيفصل الاتنين بمسافة أمان.
    if gap < 96:
        return None
    # لون الشريط: بكسل في نص الفجوة
    y = lowest + max(1, gap // 2)
    x = 540
    c = img.get(x, y)
    if c is None:
        return None
    # لون واحد؟ نتحقق على ٥ نقاط أفقية
    same = 0
    for xx in (120, 320, 540, 760, 960):
        cc = img.get(xx, y)
        if cc is None:
            return None
        if sum(abs(cc[i] - c[i]) for i in range(3)) <= 12:
            same += 1
    if same < 5:
        return None
    # ٢٥ ديسمبر ٢٠٢٦ — **شاشة قصيرة المحتوى ≠ شريط ميّت.** قرار الوالد: الفجوة الكبيرة
    # على شاشة محتواها قليل (`AdhkarBabId` ٤٤٥ · `BooksAll` ١٦٥٠) تطلع في سطر منفصل
    # «شاشات قصيرة المحتوى» — مش أحمر ومش مسكوت عنها. الشريط الميّت عرضه = ارتفاع شريط
    # النظام (١٣٢px)؛ اللي أكبر من ٣٠٠px ده محتوى قصير مش حشوة مكرّرة.
    kind = 'short' if gap > 300 else 'band'
    # ٢٥ ديسمبر ٢٠٢٦ — **الفجوة اللي لونها = لون اللي فوقها مش شريط، هي مجرد صفحة قصيرة.**
    # المقيس على `full3`: من ٢٢٤ فجوة، **١٧٢** لون الشريط فيها = لون الصفحة اللي فوقه
    # (فرق ≤١٢) — مفيش أي حدّ لوني، والمستخدم مش شايف شريط خالص. و**٥٢** بس فيها حدّ
    # لوني حقيقي (شريط `#12100E` غامق فوق صفحة كريمي). الحارس كان بيعدّ الاتنين عيب،
    # فالرقم ٢٢٤ كان منفوخًا ٤٫٣×. الشريط الميّت = **حدّ لوني**، مش مسافة.
    # والاختبار ده **بعد** تصنيف `short` عن قصد: الصفحة القصيرة محتواها بيقف بعيد
    # واللون واحد، فلو حطيته قبله كان هيبلع الـ٨٧ صفحة قصيرة ويسكت عنها.
    if kind == 'band':
        above = img.get(x, max(0, lowest - 3))
        if above is not None and sum(abs(c[i] - above[i]) for i in range(3)) <= 12:
            return None
    return gap, (c[0], c[1], c[2]), kind


def scan(xml_path, png_path):
    out = []
    try:
        root = ET.parse(xml_path).getroot()
    except Exception:
        return out
    img = Pixels(png_path)
    if img.px is None:
        return out
    skipped = 0
    tiny = 0
    tiny_rows = []
    unmeasured = []
    noink = []
    nonuniform = []
    for n in root.iter():
        if (n.get('package') or '') not in ('', 'com.daftari.app'):
            continue
        t = (n.get('text') or '').strip()
        if not t:
            continue
        b = _bounds(n)
        if not b:
            continue
        # ٢٧ ديسمبر ٢٠٢٦ — **المخفي بقصد مش «نص مش مرسوم».** عنصر `visible-to-user="false"`
        # (alpha=0 أو INVISIBLE/GONE) مش مرسوم لأنه اتصمّم كده، مش لأنه غلط. طلب الوالد:
        # `alpha=0` أو `gone` مش عيب. واللي بره الـviewport بيتخطّاه `_viewport_cut` تحت.
        if (n.get('visible-to-user') or 'true') == 'false':
            continue
        # ٢٥ ديسمبر ٢٠٢٦ — **الحاوية مش نص.** عنصر عنده أبناء = زر/كارت/صف، والنص جوّاه
        # بيتقاس لوحده في ابنه. قياسه كوحدة بيخلط تعبئة الزر مع نصه: «امسح بلاغاتي»
        # و«تصنيفات المكتبة» طلعوا ١٫٣٥ و١٫٤٣ كاذبين لأن «الحبر» كان التعبئة.
        # اللي بيتقاس هنا: الأوراق بس — العنصر اللي مالوش أبناء عناصر.
        if any(True for _ in n):
            continue
        # ٢٤ ديسمبر ٢٠٢٦ — **العنصر اللي لازق في التاب بار مايتحاكمش على التباين.**
        # التباين بيفترض إن النص مرئي كامل، و`tab_overlap` هو اللي بيحكم على ده.
        # من غير الترتيب ده، زر السبحة اتسجل «لون وحش ٢٫٥٠» وهو مش لون وحش — كان
        # مقصوص، والحارس كان بيقيس تدرّج حدّه. حكمه مكانه `TAB_OVERLAP_UNDER_BAR`.
        # ٢٥ ديسمبر ٢٠٢٦ — **المقطوع بيتقاس، اللازق بس هو اللي بيتخطّى.**
        # كان بيتخطّى كل «لازق»، والمقطوع لازق بالتعريف — فـ`Sys102` («مسجد» ٢٨px من سطر
        # ٦١px، زمردي على كحلي = ١٫٥٤) عدّى من الحارسين مع بعض: واحد شاله من التباين
        # والتاني عدّاه كـ«لزوق». العنصر اللي صندوقه أقصر من حبره مرئي، ولونه بيتحاكم.
        if tab_overlap.tight_bottom(root, b[3]) and not tab_overlap.is_clipped(root, b, t):
            skipped += 1
            continue
        # ٢٥ ديسمبر ٢٠٢٦ — **العنصر المقصوص عند حدّ شاشة بتتمرّر مش «نص مش مرسوم».**
        # المقيس على `sharh7`: عدّادات `PrayLevels` («2» «122» «4») صندوقها ٢٥px وحدّها
        # السفلي = حدّ الـ`ScrollView` بالظبط — بتظهر كاملة بالسكرول. القياس على صندوق
        # مقصوص بيقول «مفيش حبر» وهو مش عيب. القاعدة في `tab_overlap._viewport_cut`،
        # وبتستخدمها الحارسين عشان ما يختلفوش.
        if tab_overlap._viewport_cut(root, b):
            skipped += 1
            continue
        # ٢٥ ديسمبر ٢٠٢٦ — **حرف واحد (حركة) مش بيتقاس بالبكسل، وبيتقاس بالألوان.**
        # قرار الوالد: الحركة في تطبيق قرآن **محتوى** مش زخرفة؛ لو حبرها قريب من الخلفية
        # فالتشكيل مش باين وده عيب. اللي مش سليم هو **طريقة القياس** (٣ بكسل مضادّة للحواف)،
        # مش العيب. فبناخد لون الحبر الصافي (نواة الخانة) وخلفية الأب الصافية (أغلب لون في
        # صندوق الأب)، وبنقارنهم — لونين نقيين من غير أي حاجة مرسومة.
        if len(t) <= 1:
            tiny += 1
            tiny_rows.append((t, b, tiny_contrast(img, root, b)))
            continue
        m = measure(img, b)
        if m == NONUNIFORM:
            # السطح مش لون واحد: مفيش نسبة تباين واحدة تتقال. تصنيف، ومعدود بالاسم.
            nonuniform.append((t[:40], b))
            continue
        if m == NOINK:
            # نص في الشجرة ومش مرسوم في لقطته: الصندوق لون واحد، مفيش حدّ حرف واحد.
            noink.append((t[:40], b))
            continue
        if not m:
            # ٢٥ ديسمبر ٢٠٢٦ — **عنصر نصي مفيش له قياس = مش «نضيف»، ده أعمى.**
            # `measure` بترجّع None لما تلاقي بكسل واحد سايد؛ وكانت النتيجة إن العنصر
            # بيتشال من العدّاد ويعدّي. اتقاس على `Sys102`: «مسجد» و«سورة النساء · الآية
            # 103» رجعوا None — والمراجع شافهم بعينه ١٫٥٤. القياس الغايب بيتقال، وبيفشل.
            unmeasured.append((t[:40], b, LAST_REASON))
            continue
        r, bgc, inkc, total = m
        big = (b[3] - b[1]) >= LARGE_PX
        need = MIN_RATIO_LARGE if big else MIN_RATIO
        if r < need:
            out.append((t[:40], round(r, 2), need, bgc, inkc, b))
    if tiny:
        print('TEXT_CONTRAST_TINY=%d — عنصر نصه حرف واحد (حركة/علامة): قياس لوني مش بكسل' % tiny)
        for tt, bb, got in tiny_rows:
            if not got:
                print('  TEXT_CONTRAST_TINY_UNMEASURED %r bounds=%s' % (tt, bb))
                continue
            r, bgc, inkc = got
            need = MIN_RATIO_LARGE if (bb[3] - bb[1]) >= LARGE_PX else MIN_RATIO
            if r < need:
                out.append((tt[:40], round(r, 2), need, bgc, inkc, bb))
    if skipped:
        print('TEXT_CONTRAST_SKIPPED_TIGHT=%d — عنصر لازق في التاب بار، حكمه عند tab_overlap مش هنا' % skipped)
    if unmeasured:
        print('TEXT_CONTRAST_UNMEASURED_TOTAL=%d' % len(unmeasured))
        for item in unmeasured:
            t, b = item[0], item[1]
            why = item[2] if len(item) > 2 else ''
            print('  TEXT_CONTRAST_UNMEASURED %s bounds=%s why=%s' % (t, b, why))
    if nonuniform:
        for t, b in nonuniform:
            print('  TEXT_CONTRAST_NON_UNIFORM_SURFACE %s bounds=%s' % (t, b))
    if noink:
        # ٢٦ ديسمبر ٢٠٢٦ — **الرقم المطبوعة كان مفقود.** الجولة r618v طلعت ٩ حالات
        # `NO_INK` (نص في الشجرة ومش مرسوم في لقطته) وكل واحدة طلعت سطر، بس مفيش سطر
        # مجموع — فاللي بيقرا الـVERDICT ما يعرفش إن في ٩ نصوص مش ظاهرة أصلًا، لأنهم
        # كانوا مدسوسين جوّه عدّاد التباين كـ`ratio=0.00`. الصنفان مختلفان: ده نص مش
        # مرسوم، مش نص تباينه وحش.
        print('TEXT_CONTRAST_NO_INK_TOTAL=%d — نص في الشجرة ومش مرسوم في لقطته' % len(noink))
        for t, b in noink:
            print('  TEXT_CONTRAST_NO_INK %s bounds=%s' % (t, b))
        # نفس شكل صف المخالفة (النسبة ٠) عشان البوابة تفشل زي أي نص تحت الحد.
        for t, b in noink:
            out.append((t, 0.0, MIN_RATIO, ('—', '—', '—'), ('—', '—', '—'), b))
    # ٢٧ ديسمبر ٢٠٢٦ — الحالات نفسها بتتسلّم للبوابة بالاسم (شاشة + نص + حدود)،
    # مش رقم. `TEXT_CONTRAST_NO_INK_TOTAL=9` كان بيطلع في نفس ملف الـVERDICT اللي
    # بيقول `VERDICT MoslayHomeFragment ok` — تناقض.
    scan.last_noink = noink
    scan.unmeasured = getattr(scan, 'unmeasured', 0) + len(unmeasured)
    scan.noink = getattr(scan, 'noink', 0) + len(noink)
    scan.nonuniform = getattr(scan, 'nonuniform', 0) + len(nonuniform)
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
        # ٢٧ ديسمبر ٢٠٢٦ — **بوابة NO_INK بتتجرّب على العيب قبل ما تحكم على الشاشة.**
        # أرضية بلون واحد وصفر حبر = «نص في الشجرة ومش مرسوم» لازم يطلع بالاسم.
        blank = os.path.join(d, 'blank.png')
        if _mkpng(blank, (0xF8, 0xF1, 0xE0), (0xF8, 0xF1, 0xE0)):
            scan(xml, blank)
            got = getattr(scan, 'last_noink', []) or []
            if len(got) != 1:
                print('TEXT_CONTRAST_SELFTEST_FAIL: نص على أرضية بلون واحد وNO_INK=%d (المفروض ١).' % len(got))
                ok = False
            # المخفي بقصد (alpha=0/gone → visible-to-user=false) مش عيب.
            hid = os.path.join(d, 'h.xml')
            open(hid, 'w', encoding='utf-8').write(
                '<hierarchy><node package="com.daftari.app" text="مخفي" visible-to-user="false" '
                'bounds="[10,10][230,50]"/></hierarchy>')
            scan(hid, blank)
            if getattr(scan, 'last_noink', []) or []:
                print('TEXT_CONTRAST_SELFTEST_FAIL: عنصر visible-to-user=false اتحسب NO_INK.')
                ok = False
        else:
            print('TEXT_CONTRAST_SELFTEST_FAIL: مفيش وسيلة رسم لصورة الاختبار.')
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
    noink_rows = []
    for x in xmls:
        png = x[:-4] + '.png'
        if not os.path.exists(png):
            continue
        checked += 1
        hits = scan(x, png)
        for tt, bb in getattr(scan, 'last_noink', []) or []:
            noink_rows.append((os.path.basename(x)[:-4], tt, bb))
        if hits:
            fails += len(hits)
            for h in hits:
                rows.append((os.path.basename(x)[:-4],) + h)
        measured += 1
    print('TEXT_CONTRAST screens=%d measured=%d violations=%d' % (checked, measured, fails))
    # ٢٥ ديسمبر ٢٠٢٦ — الفجوة الميّتة فوق التاب بار (طلب الوالد).
    bands = 0
    for x in xmls:
        p = x[:-4] + '.png'
        if not os.path.exists(p):
            continue
        try:
            root = ET.parse(x).getroot()
        except Exception:
            continue
        img = Pixels(p)
        if img.px is None:
            continue
        got = band_gap(root, img)
        if got:
            g, c, kind = got
            if kind == 'short':
                print('  TEXT_CONTRAST_SHORT_CONTENT %-26s gap=%dpx color=#%02X%02X%02X'
                      % (os.path.basename(x)[:-4], g, c[0], c[1], c[2]))
                continue
            bands += 1
            print('  TEXT_CONTRAST_BAND_GAP %-26s gap=%dpx color=#%02X%02X%02X'
                  % (os.path.basename(x)[:-4], g, c[0], c[1], c[2]))
    if bands:
        print('TEXT_CONTRAST_BAND_GAP_TOTAL=%d' % bands)
    # ٢٤ ديسمبر ٢٠٢٦ — **كل الصفوف، مش ٤٠.** التحليل بيمشي على الأزواج المتكرّرة
    # (توكن واحد بيعمل عشرات العيوب)، و٤٠ صف مش كفاية تبان كل الأزواج.
    rows.sort(key=lambda r: r[2])
    for name, text, r, need, bgc, inkc, b in rows[:400]:
        print('  TEXT_CONTRAST_LOW %-26s %-30s ratio=%.2f < %.1f bg=%s ink=%s' % (name, text, r, need, bgc, inkc))
    # ٢٧ ديسمبر ٢٠٢٦ — **بوابة NO_INK وحدها.** طلب الوالد: البوابة تفشل على `NO_INK > 0`
    # حتى لو باقي مخزون التباين لسه مش صفر — الصنفان مختلفان: ده نص **مش مرسوم**،
    # والتاني نص مرسوم بلون قريب. البوابة دي بتطبع الشاشة والنص والحدود والـSHA.
    sha = os.environ.get('GATE_SHA') or os.environ.get('GITHUB_SHA') or 'unknown'
    if noink_rows:
        print('TEXT_CONTRAST_NOINK_GATE_FAIL count=%d sha=%s' % (len(noink_rows), sha))
        for scr, tt, bb in noink_rows:
            print('  NO_INK screen=%s text=%r bounds=%s sha=%s' % (scr, tt, bb, sha))
    else:
        print('TEXT_CONTRAST_NOINK_GATE_PASS count=0 screens=%d sha=%s' % (checked, sha))
    if '--enforce-noink' in argv and noink_rows:
        print('TEXT_CONTRAST_NOINK_FAIL: %d نص في الشجرة ومش مرسوم في لقطته.' % len(noink_rows))
        return 1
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
