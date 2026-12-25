#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""فحص الرموز — «الاسم ده موجود جوّه الكائن ده؟» في ثواني، مش كومپايلر.

٢٤ ديسمبر ٢٠٢٦ — كتبت `B2.INK2` في `S55Sources` من الذاكرة، و`INK2` بتاع `Sys`
مش بتاع `B2`. `preflight` عدّى، و`CI` وقف بـ`Unresolved reference: INK2`.
**الفرق بين «preflight أخضر» و«CI أخضر» ضيّع كوميتين في يوم واحد.** ده بيسدّ الفراغ
ده للحالة اللي بتتكرر أكتر: `كائن.ثابت`.

الطريقة: بنفهرس كائناتنا (object/class) وأعضاؤها من الشجرة، وبنقارن كل `اسم.ثابت`
في **الملفات اللي اتغيّرت** بالعضوية الفعلية.

    python3 tools/verify/check_symbols.py --changed
    python3 tools/verify/check_symbols.py --files a.kt b.kt
    python3 tools/verify/check_symbols.py --selftest

الخروج: 0 سليم · 1 فيه رمز مش موجود · 2 خطأ استخدام.

**حدود الأداة (مكتوبة عشان ما تتوهمش):**
- بيفحص `كائن.ثابت` بس، مش الدوال ولا الأنواع. `optString` على `View` مش هيتمسك هنا
  — ده محتاج أنواع، ومكانه الكومپايلر.
- بيفهرس الأصناف المعرّفة في الشجرة، فلو الكائن جاي من مكتبة (زي `BuildConfig` أو
  `R`) مش هيتمسك. ودي حالة مقصودة: مش عايزين فحص بيصرخ على مكتبات.
"""
import glob
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC = os.path.join(ROOT, 'app', 'src', 'main', 'java')

# `object X {` / `class X {` / `companion object {` — بناخد الاسم بس
OBJ = re.compile(r'\b(?:object|class)\s+([A-Z][A-Za-z0-9_]*)')
# عضو جوه كائن: const val / val / var / fun
MEMBER = re.compile(r'\b(?:const\s+)?(?:val|var|fun)\s+([A-Za-z_][A-Za-z0-9_]*)')
# `Name.CONST` — الكائن بحرف كبير، والثابت بحروف كبيرة
REF = re.compile(r'\b([A-Z][A-Za-z0-9_]*)\.([A-Z][A-Z0-9_]{1,})\b')
# مدخلات الـenum: `enum class Kind { MATN, AYAH, HADITH }`
ENUM = re.compile(r'\benum\s+class\b')
ENUM_ENTRY = re.compile(r'\b([A-Z][A-Z0-9_]{1,})\b')

# أسماء مش كائناتنا: مفاتيح JSON، ألوان، أنواع نظام
SKIP_PREFIX = {
    'BuildConfig', 'R', 'Context', 'Intent', 'Settings', 'Log', 'System', 'Color',
    'Pattern', 'Locale', 'TimeUnit', 'ChronoUnit', 'DayOfWeek', 'Month', 'Math',
    'HttpURLConnection', 'URL', 'JSONObject', 'JSONArray', 'Calendar', 'ZoneId',
    'StandardCharsets', 'Charsets', 'Typeface', 'Gravity', 'View', 'TextView',
}


def strip_noise(src):
    """بيشيل الكومنتات والنصوص — عشان `"B2.INK2"` جوه نص مش استدعاء."""
    src = re.sub(r'/\*.*?\*/', '', src, flags=re.S)
    src = re.sub(r'//[^\n]*', '', src)
    src = re.sub(r'"(?:[^"\\\n]|\\.)*"', '""', src)
    return src


def members_of(src, start):
    """أعضاء الكائن اللي بيبدأ عند `start` — بموازنة الأقواس."""
    i = src.find('{', start)
    if i < 0:
        return set()
    depth = 0
    end = len(src)
    for j in range(i, len(src)):
        c = src[j]
        if c == '{':
            depth += 1
        elif c == '}':
            depth -= 1
            if depth == 0:
                end = j
                break
    body = src[i:end]
    out = set(MEMBER.findall(body))
    # ٢٤ ديسمبر ٢٠٢٦ — **مدخلات الـenum مش `val` ولا `fun`، والحارس كان بيصرخ عليها.**
    # أول تشغيل على `BookReaderFragment` طلع ٣ مخالفات كاذبة (`Kind.MATN` · `AYAH` ·
    # `HADITH`) — وهي مدخلات enum سليمة. `enum class Kind { MATN, AYAH }` مدخلاتها
    # أسماء بحروف كبيرة ومفصولة بفواصل. بنلمّهم لنفس الجسم.
    if ENUM.search(src[max(0, i - 120):i]):
        out.update(ENUM_ENTRY.findall(body))
    return out


def index_tree(src_root=SRC):
    """كائن → مجموعة أعضائه. لو نفس الاسم متكرر، بنلمّ الاتحاد (أمانًا)."""
    idx = {}
    for path in glob.glob(os.path.join(src_root, '**', '*.kt'), recursive=True):
        try:
            raw = open(path, encoding='utf-8').read()
        except Exception:
            continue
        src = strip_noise(raw)
        for m in OBJ.finditer(src):
            name = m.group(1)
            idx.setdefault(name, set()).update(members_of(src, m.end()))
    return idx


IMPORT = re.compile(r'^\s*import\s+([a-zA-Z_][\w.]*)\.([A-Z][A-Za-z0-9_]*)\s*$', re.M)


def foreign_names(raw):
    """أسماء مستوردة من برّه المشروع — `Layout` بعد `import android.text.Layout`.

    ٢٥ ديسمبر ٢٠٢٦ — **`Layout.JUSTIFICATION_MODE_INTER_WORD` اتقرأ «Layout» بتاعنا.**
    المشروع فيه كائن اسمه `Layout`، والملف مستورد `android.text.Layout`، فالحارس قابل
    ثوابت `StaticLayout` بعضوية كائننا وقال «مش معرّف». أربع إصابات كاذبة في
    `MushafFragment` ظهرت أول ما الملف اتغيّر (إعادة تسمية توكن) — يعني كانت هتوقف
    الشغل في الملف ده للأبد. القاعدة: اسم مستورد من برّه المشروع ⇒ المؤهّل مش كائننا.
    """
    out = set()
    for m in IMPORT.finditer(raw):
        pkg, name = m.group(1), m.group(2)
        if not pkg.startswith('com.daftari'):
            out.add(name)
    return out


def check_file(path, idx, src_root=SRC):
    """(سطر، كائن، ثابت) لكل `كائن.ثابت` مش موجود في عضوية الكائن."""
    try:
        raw = open(path, encoding='utf-8').read()
    except Exception:
        return []
    foreign = foreign_names(raw)
    src = strip_noise(raw)
    bad = []
    for m in REF.finditer(src):
        obj, const = m.group(1), m.group(2)
        if obj in SKIP_PREFIX:
            continue
        # ٢٥ ديسمبر ٢٠٢٦ — **`Paint.Style.FILL` كان بيتقرا «Style.FILL»**، و`Style`
        # ده نوع جوّه `Paint` (مكتبة) مش كائن المشروع. الحارس كان بيلاقي `Style` في
        # الفهرس (كائن المشروع اسمه نفس الاسم) فيقارن `FILL` بعضويته ويقول «مش معرّف».
        # خمس إصابات كاذبة على `B2.kt`، وظهرت أول ما الملف اتغيّر — يعني كانت هتوقف
        # أي شغل في الملف ده للأبد. القاعدة: المؤهّل اللي قبله نوع مكتبة ⇒ مش شغلنا.
        if re.search(r'\b(Paint|Color|Gravity|Typeface|Path|Matrix|PorterDuff)\.$',
                     src[max(0, m.start() - 12):m.start()]):
            continue
        if obj in foreign:
            continue  # اسم مستورد من برّه المشروع (android.text.Layout وأمثاله)
        if obj not in idx:
            continue  # كائن من مكتبة — مش شغلنا
        if const not in idx[obj]:
            line = src.count('\n', 0, m.start()) + 1
            bad.append((line, obj, const))
    return bad


def changed_files():
    try:
        out = subprocess.check_output(
            ['git', 'diff', '--name-only', 'origin/main...HEAD'], cwd=ROOT, text=True)
        files = [f for f in out.split() if f.endswith('.kt')]
        if not files:
            out = subprocess.check_output(['git', 'diff', '--name-only', 'HEAD~1'], cwd=ROOT, text=True)
            files = [f for f in out.split() if f.endswith('.kt')]
        return [os.path.join(ROOT, f) for f in files]
    except Exception:
        return []


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    os.makedirs(os.path.join(d, 'app'), exist_ok=True)
    kt = os.path.join(d, 'X.kt')
    open(kt, 'w', encoding='utf-8').write(
        'object B2 {\n'
        '    @JvmField var INK = 1\n'
        '    @JvmField var MUTED = 2\n'
        '}\n')
    good = os.path.join(d, 'Good.kt')
    open(good, 'w', encoding='utf-8').write('fun f() = B2.INK + B2.MUTED\n')
    bad = os.path.join(d, 'Bad.kt')
    open(bad, 'w', encoding='utf-8').write('fun f() = B2.INK2\n')
    # ٢٥ ديسمبر ٢٠٢٦ — **حالة `Layout` الحقيقية:** كائن مشروع اسمه `Layout` + استيراد
    # `android.text.Layout` ⇒ `Layout.JUSTIFICATION_MODE_INTER_WORD` سليم مش مخالف.
    open(os.path.join(d, 'Layout.kt'), 'w', encoding='utf-8').write(
        'object Layout {\n    @JvmField var WEIGHT = 1\n}\n')
    foreign = os.path.join(d, 'Foreign.kt')
    open(foreign, 'w', encoding='utf-8').write(
        'import android.text.Layout\n'
        'fun f() = Layout.JUSTIFICATION_MODE_INTER_WORD\n')
    # ومن غير الاستيراد، نفس السطر **مخالف** — يعني الحارس لسه بيمسك.
    bare = os.path.join(d, 'Bare.kt')
    open(bare, 'w', encoding='utf-8').write('fun f() = Layout.JUSTIFICATION_MODE_INTER_WORD\n')
    idx = index_tree(d)
    g = check_file(good, idx, d)
    b = check_file(bad, idx, d)
    fo = check_file(foreign, idx, d)
    ba = check_file(bare, idx, d)
    ok = (not g) and len(b) == 1 and b[0][1:] == ('B2', 'INK2') and (not fo) and len(ba) == 1
    print('CHECK_SYMBOLS_SELFTEST=%s (سليم=%d · مخالف=%s · مستورد=%d · بلا استيراد=%d)'
          % ('OK' if ok else 'FAIL', len(g), b, len(fo), len(ba)))
    return 0 if ok else 1


def main(argv):
    if '--selftest' in argv:
        return selftest()
    if '--changed' in argv:
        files = changed_files()
    elif '--files' in argv:
        i = argv.index('--files')
        files = [f if os.path.isabs(f) else os.path.join(ROOT, f) for f in argv[i + 1:]]
    else:
        print('استخدم --changed أو --files أو --selftest')
        return 2
    if not files:
        print('CHECK_SYMBOLS files=0 (مفيش ملفات Kotlin اتغيّرت)')
        return 0
    idx = index_tree()
    hits = []
    for f in files:
        for line, obj, const in check_file(f, idx):
            hits.append((os.path.relpath(f, ROOT), line, obj, const))
    print('CHECK_SYMBOLS files=%d objects=%d hits=%d' % (len(files), len(idx), len(hits)))
    for rel, line, obj, const in hits:
        print('  CHECK_SYMBOLS %-46s :%-5d %s.%s — العضو ده مش معرّف جوّه %s' % (rel, line, obj, const, obj))
    return 1 if hits else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
