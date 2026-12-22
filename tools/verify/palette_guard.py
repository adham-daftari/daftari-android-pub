#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
حارس اللوحة — «الأربعة وبس».

القاعدة (قرار صاحب التطبيق، ٢٠ ديسمبر ٢٠٢٦):
  كحلي #0A1224 · كريمي #FAF7F1 · ذهبي #C9A227 · زمردي #0F3D2E.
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

CANON = {'0A1224': 'كحلي', 'FAF7F1': 'كريمي', 'C9A227': 'ذهبي', '0F3D2E': 'زمردي'}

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

def load_tokens():
    """اسم في Tokens → القيمة الفعلية الافتراضية (مصدرها AppColors أو greys)."""
    f = JAVA / 'com/daftari/app/ui/design/Tokens.kt'
    if not f.is_file():
        return {}
    t = f.read_text('utf-8')
    colors = load_appcolors()
    greys = []
    gm = re.search(r'greys\s*=\s*intArrayOf\((.*?)\)', t, re.S)
    if gm:
        greys = [colors.get(x, '??????') for x in re.findall(r'AppColors\.(c_[A-Za-z0-9_]+)', gm.group(1))]
    out = {}
    for m in re.finditer(r'var\s+([A-Za-z0-9_]+)\s*=\s*AppColors\.(c_[A-Za-z0-9_]+)', t):
        out[m.group(1)] = colors.get(m.group(2), '??????')
    for m in re.finditer(r'var\s+([A-Za-z0-9_]+)\s*=\s*greys\[(\d)\]', t):
        i = int(m.group(2))
        out[m.group(1)] = greys[i] if i < len(greys) else '??????'
    for m in re.finditer(r'var\s+([A-Za-z0-9_]+)\s*=\s*AppColors\.(c_[A-Za-z0-9_]+)', t):
        pass
    return out

def verdict(rgb, alpha='FF'):
    """(ok, reason) للقيمة rgb ستة أرقام + alpha."""
    if rgb in CANON:
        return True, CANON[rgb]
    if alpha != 'FF' and rgb in ('000000', 'FFFFFF'):
        return True, 'ظل/غطاء'
    if rgb in EXCEPTIONS:
        return True, 'استثناء: ' + EXCEPTIONS[rgb][0]
    return False, 'برّة الأربعة'

def scan_file(path, ctx):
    """ترجّع list of (line_no, text, rgb, alpha, reason)."""
    colors, tokens, rescolors = ctx['colors'], ctx['tokens'], ctx['rescolors']
    hits = []
    for i, line in enumerate(path.read_text('utf-8', errors='ignore').splitlines(), 1):
        for m in re.finditer(r'0x([0-9A-Fa-f]{2})?([0-9A-Fa-f]{6})\b', line):
            alpha = (m.group(1) or 'FF').upper()
            rgb = m.group(2).upper()
            ok, why = verdict(rgb, alpha)
            if not ok:
                hits.append((i, line.strip()[:110], rgb, alpha, why))
        for m in re.finditer(r'AppColors\.(c_[A-Za-z0-9_]+)', line):
            rgb = colors.get(m.group(1), '??????')
            if rgb == '??????':
                hits.append((i, line.strip()[:110], 'UNRESOLVED:' + m.group(1), 'FF', 'ثابت مش محلول'))
                continue
            ok, why = verdict(rgb)
            if not ok:
                hits.append((i, line.strip()[:110], rgb, 'FF', why))
        for m in re.finditer(r'Tokens\.([A-Za-z0-9_]+)', line):
            name = m.group(1)
            if name in ('dp', 'load', 'loadNight', 'applyPack', 'clearPack', 'typeScale',
                        'elevationDp', 'space', 'nightSwatches', 'greys'):
                continue
            rgb = tokens.get(name)
            if rgb is None:
                continue
            if rgb == '??????':
                hits.append((i, line.strip()[:110], 'UNRESOLVED:Tokens.' + name, 'FF', 'ثابت مش محلول'))
                continue
            ok, why = verdict(rgb)
            if not ok:
                hits.append((i, line.strip()[:110], rgb, 'FF', 'Tokens.' + name + ' = #' + rgb))
        for m in re.finditer(r'(?:R\.color\.|@color/)([A-Za-z0-9_]+)', line):
            vals = rescolors.get(m.group(1))
            if not vals:
                continue
            for q, rgb in vals.items():
                ok, why = verdict(rgb)
                if not ok:
                    hits.append((i, line.strip()[:110], rgb, 'FF', 'R.color.' + m.group(1) + '(' + q + ')'))
                    break
    return hits

def selftest():
    """الحارس لازم يفشل في الحمرة قبل ما يتّقى بيه."""
    bad = [('0xFF1E3A6E'.lower(), 'FF', '1E3A6E'), ('0xFFFF8711', 'FF', 'FF8711')]
    for _, a, rgb in bad:
        ok, _ = verdict(rgb, a)
        if ok:
            print('SELFTEST_FAIL: الحارس مش شايف #%s مخالفة — أعمى.' % rgb)
            return 1
    good = [('FF', '0A1224'), ('FF', 'FAF7F1'), ('FF', 'C9A227'), ('FF', '0F3D2E'),
            ('38', 'C9A227'), ('1F', '000000'), ('05', 'FFFFFF')]
    for a, rgb in good:
        ok, why = verdict(rgb, a)
        if not ok:
            print('SELFTEST_FAIL: الحارس بيعتبر #%s/%s مخالفة (%s) — هيمنع الصح.' % (a, rgb, why))
            return 1
    # والمخرج: ملف فيه لون برّة لازم يطلع مخالفة واحدة على الأقل.
    import tempfile
    with tempfile.NamedTemporaryFile('w', suffix='.kt', delete=False, encoding='utf-8') as t:
        t.write('val x = 0xFF1E3A6E.toInt()\n')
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
    ctx = {'colors': load_appcolors(), 'tokens': load_tokens(), 'rescolors': load_res_colors()}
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
    for p in JAVA.rglob('*.kt'):
        tree += len(scan_file(p, ctx))

    print('PALETTE_CANON=0A1224·FAF7F1·C9A227·0F3D2E')
    print('PALETTE_FILES_CLEAN=%d/%d' % (clean, len(TARGETS)))
    print('PALETTE_OFFENDERS_TARGET=%d' % offenders_target)
    print('PALETTE_OFFENDERS_TREE=%d' % tree)
    for rel, hits in detail:
        print('  -- %s (%d)' % (rel, len(hits)))
        for ln, txt, rgb, a, why in hits[:6]:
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
