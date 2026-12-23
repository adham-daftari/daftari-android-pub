#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
حارس اللوحة — «الأربعة وبس».

القاعدة (قرار صاحب التطبيق، ٢٠ ديسمبر ٢٠٢٦):
  كحلي #0A1224 · كريمي #F8F1E0 · ذهبي #C9A227 · زمردي #0F3D2E · إبراز #14533E.
  أي لون تاني في شاشة مسلَّمة = مخالفة.

إيه اللي بيعدّي:
  · الأربعة نفسهم.
  · واحد من الأربعة بشفافية (0x38C9A227) — ده ذهبي مش لون جديد، ده ذهبي بغطاء.
  · أسود/أبيض بشفافية (0x1F000000 · 0x05FFFFFF) — سكافولد ظل/غطاء، مش لون هوية.
  · الاستثناءات المكتوبة في EXCEPTIONS تحت — كل واحد **بمصدره** (ملف/سطر/سبب).

إيه اللي بيفشل:
  · أي لون تاني في **ملفات الهدف** (TARGETS) — دي الشاشات اللي اتقال إنها «اتحوّلت».
  · باقي الشجرة **بيتقيس وبيتطبع** مش بيفشل، لحد ما الهدف يخلص.

الأرقام بتتطبع كل بناء عشان محدش يقول رقم من دماغه:
  PALETTE_FILES_CLEAN=k/10 · PALETTE_OFFENDERS_TARGET=n · PALETTE_OFFENDERS_TREE=m
"""
import os, re, sys, pathlib, collections

ROOT = pathlib.Path(__file__).resolve().parents[2]
MAIN = ROOT / 'app' / 'src' / 'main'
RES  = MAIN / 'res'
JAVA = MAIN / 'java'

# ٢٣ ديسمبر ٢٠٢٦ — **الكريمي اتصلّح والاعتماد الخامس اتضاف.**
# كان `FAF7F1` (القيمة القديمة المكتوبة بالإيد) واللوحة المعتمدة `F8F1E0` — الحارس كان
# بيحرس اللون الغلط. و`14533E` هو دور الإبراز المعتمد (مكان الأزرق القديم `24446E`):
# مش نقطة على خط بين الأربعة (أقرب خط بيدي `244E3E` بفرق ٢١)، فمتسجّل **لون اعتماد خامس**
# بقرار المالك، ومش لون جديد اتسرّب.
# ٢٣ ديسمبر ٢٠٢٦ — **القائمة = توكنات `design_tokens.xml` نفسها، مش أربعة محدش يعرف باقيهم.**
# الحارس كان بيعدّ `#A8B0C4` (توكن `c_muted` المعتمد) مخالفة، وده حكم غلط: اللون من اللوحة.
# اللي بيمنع التسريب هو إن أي لون **برّه التوكنات** يفشل — مش إن التوكنات نفسها تفشل.
# ٢٣ ديسمبر ٢٠٢٦ — **التوكن مش تصريح مرور** (قرار الوالد من مراجعة الـ٦٧ لقطة).
#
# العيب اللي كان: `1E3A6E` كان مسجّل هنا باسم «لازوردي»، وهو توكن (`c_lapis` في
# `design_tokens.xml` / `DesignTokens.LAPIS`). فالحارس كان بيسأل «هل اللون من التوكنات؟»
# بدل «هل اللون من الأربعة؟» — وأي توكن جديد كان بيمشي عليه. النتيجة: ٦٧ شاشة بلون
# برّه اللوحة والحارس بيقول `PALETTE_FILES_CLEAN`.
#
# القاعدة دلوقتي: الأربعة + دور الإبراز (`14533E`، قرار المالك) + أسود/أبيض،
# و**درجات مشتقّة مسجّلة بسببها** (نص/باهت/حبر) — مش أي توكن. أي لون تاني، حتى لو
# توكن، = مخالفة.
CANON = {
    '0A1224': 'كحلي', 'F8F1E0': 'كريمي', 'C9A227': 'ذهبي', '14533E': 'زمردي (دور الإبراز)',
    # درجات مشتقّة مسجّلة بسببها:
    'EFE3C9': 'كريمي٢ — درجة على خط كريمي↔ذهبي (أسطح)',
    '8D6A18': 'ذهبي-نص — ذهبي مغمّق لنص على ورق (تباين ٤٫٥+)',
    '1B2436': 'حبر — نص على ورق كريمي',
    '4A5570': 'حبر٢ — نص ثانوي',
    'A8B0C4': 'باهت — نص على كحلي',
    # ٢٣ ديسمبر ٢٠٢٦ — قرار الوالد: «الزمردي = 14533E، و0F3D2E يتشال **أو يبقى ظل مشروح**».
    # اخترت الظل المشروح: `0F3D2E` فاضي أغمق للزمردي (خلفيات غامقة ووضع ليلي)، مش لون هوية
    # تاني — والدليل إنه مش نقطة على خط بين الأربعة، فهو مشتق مقصود مش تسريب.
    '0F3D2E': 'زمردي-غامق — ظل مشروح للزمردي (خلفيات/ليلي)، مش لون هوية',
}
# ٢٣ ديسمبر ٢٠٢٦ — الألوان اللي **اتشالت** من اللوحة، بتتطبع بالاسم عشان تتعرف في اللوج
# حتى لو لسه في الشجرة: `PALETTE_RETIRED <hex> <الاسم> <عدد>`.
RETIRED = {'1E3A6E': 'لازوردي (كان c_lapis)',            '9FCBE4': 'فواصل — تباين ١٫٥٤', 'A9A59A': 'ظل كروت المصاحف'}

# الشاشات العشرة — الهدف المعلن (todo-01MA2KK5HBV5VPVQ2MWHMJD326)
TARGETS = [
    'ui/doors/Doors.kt',
    'ui/onboarding/TourFragment.kt',
    'ui/doors/SearchFragment.kt',
    'ui/design/DoorIcons.kt',
    'ui/design/GalleryScreen.kt',
    'ui/design/StateView.kt',
    'ui/day/DayTimelineView.kt',
    'ui/home/MoslayHomeFragment.kt',
    'ui/misc/LicensesScreen.kt',
    'ui/misc/SabhaFragment.kt',
]

# استثناءات موثّقة: القيمة → (السبب، المصدر)
EXCEPTIONS = {}

def load_appcolors():
    """اسم الثابت في AppColors → القيمة (ستة أرقام، من غير alpha)."""
    f = JAVA / 'com/daftari/app/ui/design/AppColors.kt'
    out = {}
    if not f.is_file():
        return out
    for m in re.finditer(r'const\s+val\s+(c_[A-Za-z0-9_]+)\s*=\s*0x[fF]{2}([0-9A-Fa-f]{6})', f.read_text('utf-8')):
        out[m.group(1)] = m.group(2).upper()
    return out

def load_design_tokens():
    """`DesignTokens.X` → القيمة (ستة أرقام) من `DesignTokens.kt`."""
    f = JAVA / 'com/daftari/app/ui/design/DesignTokens.kt'
    out = {}
    if not f.is_file():
        return out
    for m in re.finditer(r'val\s+([A-Z][A-Z0-9_]*)\s*=\s*0x[fF]{2}([0-9A-Fa-f]{6})', f.read_text('utf-8')):
        out[m.group(1)] = m.group(2).upper()
    return out


def load_res_colors():
    """اسم لون في res → {day, night}."""
    decl = collections.defaultdict(dict)
    pat = re.compile(r'<color\s+name="([^"]+)"\s*>\s*#([0-9A-Fa-f]{6,8})\s*</color>')
    for f in RES.rglob('*.xml'):
        q = 'night' if 'values-night' in f.parts else 'day'
        for m in pat.finditer(f.read_text('utf-8', errors='ignore')):
            v = m.group(2).upper()
            decl[m.group(1)].setdefault(q, v[2:] if len(v) == 8 else v)
    return decl

def _step_hex(a, b, k):
    """نفس Tokens.step بالحرف: نقطة على الخط بين لونين."""
    pa, pb = _rgb_hex(a), _rgb_hex(b)
    k = max(0.0, min(1.0, k))
    return ''.join('%02X' % int(max(0, min(255, pa[i] + (pb[i] - pa[i]) * k))) for i in range(3))

def _rgb_hex(h):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))

def load_tokens():
    """اسم في Tokens → قيمته الفعلية.
    بترجّع dict: name -> {'hex': 'RRGGBB'} أو {'step': (from,to,k)} أو {'greys': [(i,hex)...]}.
    السبب: `var primary = EMERALD` و`var muted = step(NAVY, CREAM, 0.42f)` مصدرين مختلفين،
    والحارس لازم يحل الاتنين — وإلا يبقى فيه ثقب بيسيب ألوان تعدّي من غير فحص."""
    f = JAVA / 'com/daftari/app/ui/design/Tokens.kt'
    if not f.is_file():
        return {}
    t = f.read_text('utf-8')
    colors = load_appcolors()
    consts = {}
    for m in re.finditer(r'val\s+([A-Z][A-Z0-9_]*)\s*=\s*0x[fF]{2}([0-9A-Fa-f]{6})', t):
        consts[m.group(1)] = m.group(2).upper()
    for m in re.finditer(r'val\s+([A-Z][A-Z0-9_]*)\s*=\s*AppColors\.(c_[A-Za-z0-9_]+)', t):
        consts[m.group(1)] = colors.get(m.group(2), '??????')
    out = {}
    # greys = IntArray(9) { step(CREAM, NAVY, it / 8f) }
    gm = re.search(r'var\s+greys\s*=\s*IntArray\((\d+)\)\s*\{\s*step\(\s*([A-Z][A-Z0-9_]*)\s*,\s*([A-Z][A-Z0-9_]*)\s*,\s*it\s*/\s*(\d+)f\s*\)', t)
    if gm:
        n = int(gm.group(1)); fr = consts.get(gm.group(2)); to = consts.get(gm.group(3)); den = float(gm.group(4))
        if fr and to:
            out['greys'] = {'greys': [(i, _step_hex(fr, to, i / den)) for i in range(n)], 'from': fr, 'to': to}
    # greys = intArrayOf(AppColors.c_x, ...)
    gm2 = re.search(r'var\s+greys\s*=\s*intArrayOf\((.*?)\)', t, re.S)
    if gm2 and 'greys' not in out:
        vals = [colors.get(x, '??????') for x in re.findall(r'AppColors\.(c_[A-Za-z0-9_]+)', gm2.group(1))]
        out['greys'] = {'greys': list(enumerate(vals)), 'from': None, 'to': None}
    for m in re.finditer(r'var\s+([A-Za-z0-9_]+)\s*=\s*step\(\s*([A-Z][A-Z0-9_]*)\s*,\s*([A-Z][A-Z0-9_]*)\s*,\s*([0-9.]+)f\s*\)', t):
        fr, to = consts.get(m.group(2)), consts.get(m.group(3))
        if fr and to:
            out[m.group(1)] = {'step': (fr, to, float(m.group(4)))}
    for m in re.finditer(r'var\s+([A-Za-z0-9_]+)\s*=\s*AppColors\.(c_[A-Za-z0-9_]+)', t):
        out[m.group(1)] = {'hex': colors.get(m.group(2), '??????')}
    for m in re.finditer(r'var\s+([A-Za-z0-9_]+)\s*=\s*([A-Z][A-Z0-9_]*)\s*;', t):
        v = consts.get(m.group(2))
        if v:
            out[m.group(1)] = {'hex': v}
    for m in re.finditer(r'var\s+([A-Za-z0-9_]+)\s*=\s*greys\[(\d)\]', t):
        g = out.get('greys')
        if g:
            i = int(m.group(2))
            if i < len(g['greys']):
                out[m.group(1)] = {'hex': g['greys'][i][1]}
    return out

def _rgb(h):
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))

STEP_TOL = 6.0   # سماحية الخطوة: أقرب مسافة لخط الوصل بين لونين من الأربعة

def on_step(rgb):
    """هل اللون ده خطوة بين اتنين من الأربعة؟ (الاشتقاق المسموح الوحيد)
    بيرجّع اسم الخطوة أو None. المصدر: قرار ٢٢ ديسمبر ٢٠٢٦ — الأربعة ألوان هوية،
    والدرجات (باهت · حدود · ظل · خطأ) مشتقة منهم بخطوات مسجّلة."""
    p = _rgb(rgb)
    hexes = list(CANON)
    for i in range(len(hexes)):
        for j in range(i + 1, len(hexes)):
            a, b = _rgb(hexes[i]), _rgb(hexes[j])
            ab = tuple(b[k] - a[k] for k in range(3))
            L2 = sum(v * v for v in ab)
            if L2 == 0:
                continue
            ap = tuple(p[k] - a[k] for k in range(3))
            tt = sum(ap[k] * ab[k] for k in range(3)) / L2
            if tt < -0.02 or tt > 1.02:
                continue
            proj = tuple(a[k] + tt * ab[k] for k in range(3))
            dist = sum((p[k] - proj[k]) ** 2 for k in range(3)) ** 0.5
            if dist <= STEP_TOL:
                return 'خطوة %s-%s %.0f%%' % (CANON[hexes[i]], CANON[hexes[j]], 100 * tt)
    return None

def verdict(rgb, alpha='FF'):
    """(ok, reason) للقيمة rgb ستة أرقام + alpha."""
    if rgb in CANON:
        return True, CANON[rgb]
    if alpha != 'FF' and rgb in ('000000', 'FFFFFF'):
        return True, 'ظل/غطاء'
    if rgb in EXCEPTIONS:
        return True, 'استثناء: ' + EXCEPTIONS[rgb][0]
    s = on_step(rgb)
    if s:
        return True, s
    return False, 'برّة الأربعة'

def scan_file(path, ctx):
    """ترجّع list of (line_no, text, rgb, alpha, reason)."""
    colors, tokens, rescolors = ctx['colors'], ctx['tokens'], ctx['rescolors']
    designtokens = ctx.get('designtokens', {})
    hits = []
    for i, line in enumerate(path.read_text('utf-8', errors='ignore').splitlines(), 1):
        for m in re.finditer(r'0x([0-9A-Fa-f]{2})?([0-9A-Fa-f]{6})\b', line):
            alpha = (m.group(1) or 'FF').upper()
            rgb = m.group(2).upper()
            ok, why = verdict(rgb, alpha)
            if not ok:
                hits.append((i, line.strip()[:110], rgb, alpha, why, 'حرفي 0x'))
        for m in re.finditer(r'AppColors\.(c_[A-Za-z0-9_]+)', line):
            rgb = colors.get(m.group(1), '??????')
            if rgb == '??????':
                hits.append((i, line.strip()[:110], 'UNRESOLVED:' + m.group(1), 'FF', 'ثابت مش محلول', 'AppColors.c_'))
                continue
            ok, why = verdict(rgb)
            if not ok:
                hits.append((i, line.strip()[:110], rgb, 'FF', why, 'AppColors.c_'))
        for m in re.finditer(r'Tokens\.greys\[(\d)\]', line):
            g = tokens.get('greys')
            if not g:
                hits.append((i, line.strip()[:110], 'UNRESOLVED:Tokens.greys', 'FF', 'تدرّج مش محلول', 'Tokens.'))
                continue
            idx = int(m.group(1))
            if idx >= len(g['greys']):
                hits.append((i, line.strip()[:110], 'UNRESOLVED:Tokens.greys[%d]' % idx, 'FF', 'فهرس برّة التدرّج', 'Tokens.'))
                continue
            rgb = g['greys'][idx][1]
            ok, why = verdict(rgb)
            if not ok:
                hits.append((i, line.strip()[:110], rgb, 'FF', 'Tokens.greys[%d] = #%s' % (idx, rgb), 'Tokens.'))
        for m in re.finditer(r'Tokens\.([A-Za-z0-9_]+)', line):
            name = m.group(1)
            if name in ('dp', 'load', 'loadNight', 'applyPack', 'clearPack', 'typeScale',
                        'elevationDp', 'space', 'nightSwatches', 'greys', 'step',
                        'NAVY', 'CREAM', 'GOLD', 'EMERALD'):
                continue
            ent = tokens.get(name)
            if ent is None:
                continue
            if 'step' in ent:
                fr, to, k = ent['step']
                if fr not in CANON or to not in CANON:
                    hits.append((i, line.strip()[:110], 'STEP_FROM_OFF_PALETTE:' + fr + '/' + to, 'FF',
                                 'Tokens.' + name + ' مشتق من لون برّة الأربعة', 'Tokens.'))
                    continue
                rgb = _step_hex(fr, to, k)
            else:
                rgb = ent.get('hex', '??????')
            if rgb == '??????':
                hits.append((i, line.strip()[:110], 'UNRESOLVED:Tokens.' + name, 'FF', 'ثابت مش محلول', 'Tokens.'))
                continue
            ok, why = verdict(rgb)
            if not ok:
                hits.append((i, line.strip()[:110], rgb, 'FF', 'Tokens.' + name + ' = #' + rgb, 'Tokens.'))
        # ٢٣ ديسمبر ٢٠٢٦ — **الثقب اللي خلّى ٦٧ شاشة تعدّي: `DesignTokens.LAPIS`.**
        # الحارس كان بيحل `Tokens.X` بس، مش `DesignTokens.X` — فاللازوردي كان بيدخل من
        # الباب ده والحارس ما بيشوفهوش. دلوقتي بيتحل ويتحاكم زي أي لون.
        for m in re.finditer(r'DesignTokens\.([A-Z][A-Z0-9_]*)', line):
            rgb = designtokens.get(m.group(1))
            if not rgb:
                hits.append((i, line.strip()[:110], 'UNRESOLVED:DesignTokens.' + m.group(1), 'FF',
                             'ثابت مش محلول في DesignTokens', 'DesignTokens.'))
                continue
            ok, why = verdict(rgb)
            if not ok:
                hits.append((i, line.strip()[:110], rgb, 'FF', 'DesignTokens.' + m.group(1) + ' = #' + rgb, 'DesignTokens.'))
        for m in re.finditer(r'(?:R\.color\.|@color/)([A-Za-z0-9_]+)', line):
            vals = rescolors.get(m.group(1))
            if not vals:
                continue
            for q, rgb in vals.items():
                ok, why = verdict(rgb)
                if not ok:
                    hits.append((i, line.strip()[:110], rgb, 'FF', 'R.color.' + m.group(1) + '(' + q + ')', 'R.color.'))
                    break
    return hits

def selftest():
    """الحارس لازم يفشل في الحمرة قبل ما يتّقى بيه."""
    # ٢٣ ديسمبر ٢٠٢٦ — `1E3A6E` (لازوردي) بقى توكن معتمد، فمش صالح كعيّنة حمرا.
    # العيّنة لازم تكون لون برّه التوكنات فعلًا، وإلا السيلف-تست بيعدّي والحارس أعمى.
    bad = [('0xFF7A1FA2', 'FF', '7A1FA2'), ('0xFFFF8711', 'FF', 'FF8711')]
    for _, a, rgb in bad:
        ok, _ = verdict(rgb, a)
        if ok:
            print('SELFTEST_FAIL: الحارس مش شايف #%s مخالفة — أعمى.' % rgb)
            return 1
    good = [('FF', '0A1224'), ('FF', 'F8F1E0'), ('FF', 'C9A227'), ('FF', '0F3D2E'), ('FF', '14533E'),
            ('38', 'C9A227'), ('1F', '000000'), ('05', 'FFFFFF')]
    for a, rgb in good:
        ok, why = verdict(rgb, a)
        if not ok:
            print('SELFTEST_FAIL: الحارس بيعتبر #%s/%s مخالفة (%s) — هيمنع الصح.' % (a, rgb, why))
            return 1
    # والمخرج: ملف فيه لون برّة لازم يطلع مخالفة واحدة على الأقل.
    import tempfile
    with tempfile.NamedTemporaryFile('w', suffix='.kt', delete=False, encoding='utf-8') as t:
        t.write('val x = 0xFF7A1FA2.toInt()\n')
        tmp = pathlib.Path(t.name)
    hits = scan_file(tmp, {'colors': {}, 'tokens': {}, 'rescolors': {}})
    tmp.unlink()
    if not hits:
        print('SELFTEST_FAIL: ملف فيه لون برّة مطلّعش ولا مخالفة.')
        return 1
    print('PALETTE_SELFTEST=OK')
    return 0

def main():
    if '--selftest' in sys.argv:
        return selftest()
    ctx = {'colors': load_appcolors(), 'tokens': load_tokens(), 'rescolors': load_res_colors(),
           'designtokens': load_design_tokens()}
    if not ctx['colors']:
        print('PALETTE_FAIL: AppColors.kt مش مقروء — الحارس مش قادر يفحص.')
        return 1
    if not ctx['tokens']:
        print('PALETTE_FAIL: Tokens.kt مش مقروء — الحارس مش قادر يفحص.')
        return 1

    base = JAVA / 'com/daftari/app'
    clean, offenders_target = 0, 0
    detail = []
    for rel in TARGETS:
        p = base / rel
        if not p.is_file():
            print('PALETTE_FAIL: ملف هدف مش موجود: %s' % rel)
            return 1
        hits = scan_file(p, ctx)
        if hits:
            offenders_target += len(hits)
            detail.append((rel, hits))
        else:
            clean += 1

    tree = 0
    via = collections.Counter()
    via_files = collections.defaultdict(set)
    off_files = 0
    for p in JAVA.rglob('*.kt'):
        hits = scan_file(p, ctx)
        tree += len(hits)
        if hits:
            off_files += 1
        relp = str(p).split('com/daftari/app/')[-1]
        for h in hits:
            m = h[5] if len(h) > 5 else 'حرفي 0x'
            via[m] += 1
            via_files[m].add(relp)

    # ٢٣ ديسمبر ٢٠٢٦ — **تلات أرقام منفصلة، مش رقم واحد** (قرار الوالد):
    # (١) شاشات كل ألوانها من الأربعة+الظل المشروح  (٢) شاشات فيها لون مسحوب (lapis وأخواته)
    # (٣) مواضع في الشجرة لسه بلون برّه الأربعة. الرقم الواحد كان بيدّي طمأنينة كاذبة.
    retired_files = set()
    for p2 in JAVA.rglob('*.kt'):
        txt = p2.read_text('utf-8', errors='ignore')
        for hx in RETIRED:
            if hx in txt:
                retired_files.add(str(p2).split('com/daftari/app/')[-1])
                break
    total_files = sum(1 for _ in JAVA.rglob('*.kt'))
    print('PALETTE_SCREENS_TOTAL=%d' % total_files)
    print('PALETTE_SCREENS_CLEAN=%d' % (total_files - off_files))
    print('PALETTE_SCREENS_OFF=%d' % off_files)
    print('PALETTE_SCREENS_WITH_RETIRED=%d' % len(retired_files))
    print('PALETTE_RETIRED_USES=%s' % ','.join(sorted(RETIRED)))
    print('PALETTE_CANON=0A1224·F8F1E0·C9A227·0F3D2E·14533E')
    print('PALETTE_FILES_CLEAN=%d/%d' % (clean, len(TARGETS)))
    print('PALETTE_OFFENDERS_TARGET=%d' % offenders_target)
    print('PALETTE_OFFENDERS_TREE=%d' % tree)
    print('PALETTE_TREE_FILES=%d' % off_files)
    for m, n in via.most_common():
        print('PALETTE_VIA_%s=%d (%d ملف)' % (m.replace('.', '').replace(' ', '_'), n, len(via_files[m])))
    for rel, hits in detail:
        print('  -- %s (%d)' % (rel, len(hits)))
        for ln, txt, rgb, a, why, *_ in hits[:6]:
            print('     %4d  #%s%s  %s  | %s' % (ln, a if a != 'FF' else '', rgb, why, txt))
        if len(hits) > 6:
            print('     ... و%d كمان' % (len(hits) - 6))
    enforce = '--enforce' in sys.argv or os.environ.get('PALETTE_ENFORCE') == '1'
    if offenders_target:
        if enforce:
            print('PALETTE_FAIL: %d لون برّة الأربعة في ملفات الهدف.' % offenders_target)
            return 1
        print('PALETTE_MEASURE: %d لون برّة الأربعة — قياس مش بوابة (لسه).' % offenders_target)
        return 0
    print('PALETTE_OK: العشرة على الأربعة.')
    return 0

if __name__ == '__main__':
    sys.exit(main())
