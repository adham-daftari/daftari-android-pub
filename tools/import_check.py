#!/usr/bin/env python3
"""فحص رخيص قبل الكوميت: كل رمز مستخدم لازم يكون معرّف أو مستورد.

بيتجاهل: التعليقات، النصوص، وأسماء مولّدة بواسطة AGP (R · BuildConfig · *Binding · *Directions).
الاستخدام: python3 tools/import_check.py [ملفات...]   (بدون وسائط: الملفات المتغيّرة عن HEAD~1)

ده مش مترجم — بيقفل الغلطة اللي كلّفتنا دورة: نوع مستخدم من باكدج تانية من غير import.
"""
import re, subprocess, sys, glob, collections

GENERATED = re.compile(r'^(R|BuildConfig|.*Binding|.*Directions|.*Args)$')

def strip(src: str) -> str:
    out, i, n = [], 0, len(src)
    while i < n:
        c = src[i]
        if c == '/' and i + 1 < n and src[i+1] == '/':
            while i < n and src[i] != '\n': i += 1
        elif c == '/' and i + 1 < n and src[i+1] == '*':
            i += 2
            while i + 1 < n and not (src[i] == '*' and src[i+1] == '/'): i += 1
            i += 2
        elif c == "'" and i + 2 < n and (src[i+2] == "'" or (src[i+1] == '\\' and i + 3 < n)):
            # حرف واحد بين علامتين: `'{'` بتلخبط عدّ الأقواس لو ما اتشالتش.
            j = i + 1
            if src[j] == '\\': j += 1
            j += 1
            i = j + 1 if j < n and src[j] == "'" else i + 1
            out.append(' 0 ')
        elif c == '"':
            i += 1
            while i < n and src[i] != '"':
                i += 2 if src[i] == '\\' else 1
            i += 1
            out.append(' "" ')
        else:
            out.append(c); i += 1
    return ''.join(out)

def main(argv):
    files = argv[1:]
    if not files:
        files = subprocess.run(['git','diff','--name-only','HEAD'],capture_output=True,text=True).stdout.split()
    files = [f for f in files if f.endswith('.kt')]
    decl = collections.defaultdict(set)
    for p in glob.glob('app/src/main/java/**/*.kt', recursive=True) + glob.glob('app/src/test/java/**/*.kt', recursive=True):
        s = strip(open(p, encoding='utf-8').read())
        m = re.search(r'^package\s+([\w.]+)', s, re.M)
        pkg = m.group(1) if m else ''
        for n in re.findall(r'^(?:@\w+\s+)*(?:public |internal |private |abstract |open |sealed |data |enum |annotation |value )*(?:class|interface|object|typealias)\s+(\w+)', s, re.M):
            decl[n].add(pkg)
    bad = []
    for p in files:
        try: raw = open(p, encoding='utf-8').read()
        except FileNotFoundError: continue
        s = strip(raw)
        m = re.search(r'^package\s+([\w.]+)', s, re.M)
        pkg = m.group(1) if m else ''
        imports = re.findall(r'^import\s+([^\s;]+)', s, re.M)
        imported = {i.split('.')[-1] for i in imports if not i.endswith('*')}
        # import a.b.* بيغطي كل رموز a.b، واستخدام الاسم مؤهّل بالكامل (a.b.C) مش محتاج import.
        wildcards = {i[:-2] for i in imports if i.endswith('.*')}
        own = set(re.findall(r'(?:class|interface|object|typealias)\s+(\w+)', s))
        for name, pkgs in decl.items():
            if len(name) < 4 or name in imported or name in own or pkg in pkgs or GENERATED.match(name):
                continue
            if pkgs & wildcards:
                continue
            if not re.search(r'(?<![\w.])' + re.escape(name) + r'\b', s):
                continue
            if True:
                bad.append(f'{p}: {name} معرّف في {sorted(pkgs)} ومستخدم من غير import')
    # قاعدة تانية: `return` جوه جسم تعبير (`= try { ... }`) مش مسموح في كوتلن.
    # ١٤ ديسمبر ٢٠٢٦: `fun isBuilt(): Boolean = try { … return false … }` كسّرت الترجمة
    # بـ«returns are not allowed for functions with expression body»، والفحص ده بيمسكها.
    # **تحذير مش حكم:** القاعدة دي تقريبية — بتفلج ملفين في الشجرة بيتكومبايلوا نضيف
    # (`CoverageScreen.kt:139` و`LegacyV1.kt:32`)، فمش بتأثر على كود الخروج.
    # اللي بيحكم هو قاعدة الاستيراد فوق. القاعدة دي اتضافت بعد ما `isBuilt()` و`metered()`
    # كسّروا الترجمة بنفس الشكل، فبتلفت النظر وبتتأكد بعينك.
    warns = []
    for p in files:
        try: s2 = strip(open(p, encoding='utf-8').read())
        except FileNotFoundError: continue
        for m in re.finditer(r'=\s*try\s*\{', s2):
            depth, i = 0, m.end() - 1
            while i < len(s2):
                c = s2[i]
                if c == '{': depth += 1
                elif c == '}':
                    depth -= 1
                    if depth == 0: break
                # depth == 1 بس: جوه لامبدا inline الـreturn القانوني مسموح، فالعمق الأكبر مش خطأ.
                elif depth == 1 and s2.startswith('return', i) and not s2.startswith('return@', i):
                    before = s2[i-1] if i else ' '
                    after = s2[i+6] if i + 6 < len(s2) else ' '
                    if not (before.isalnum() or before == '_') and not (after.isalnum() or after == '_'):
                        line = s2[:i].count('\n') + 1
                        warns.append(f'{p}:{line}: return جوه جسم تعبير (= try {{ … }}) — كوتلن ما بتسمحش بيه')
                        break
                i += 1
    # قاعدة تالتة (تحذير): اسم نوع مستخدم كمؤهِّل ومش معرّف في الشجرة أصلًا.
    # ١٤ ديسمبر ٢٠٢٦: `AdhanHaptics.vibrate(ctx, prayer)` في `AdhanReceiver.kt:115` كان بينادي
    # نوع ملفه ما اتطبقش خالص. القاعدة الأولى عدّته لأنها بتفحص الاستيراد، مش الوجود.
    # تقريبية: بتشتغل على الصيغة `Name.member` بأسماء تبدأ بحرف كبير، وبتتجاهل أسماء الـSDK الشائعة.
    BUILTIN = set("""Context String Int Long Boolean Float Double Math System List Map Set Pair Triple Array
Thread Exception Throwable Log Uri Color Paint Canvas View Intent Bundle JSONObject JSONArray Charset
LocalDate LocalTime LocalDateTime Instant ZoneId ZoneOffset Duration DayOfWeek Objects Collections Integer
Character StringBuilder Regex Handler Looper MeasureSpec LayoutParams ViewGroup ContextCompat Bitmap Typeface Room Migration SupportSQLiteDatabase Toast""".split())
    unknown, seen = [], set()
    for p in files:
        try: s3 = strip(open(p, encoding='utf-8').read())
        except FileNotFoundError: continue
        m = re.search(r'^package\s+([\w.]+)', s3, re.M)
        pkg = m.group(1) if m else ''
        imports3 = re.findall(r'^import\s+([^\s;]+)', s3, re.M)
        imported3 = {i.split('.')[-1] for i in imports3 if not i.endswith('*')}
        wildcards3 = {i[:-2] for i in imports3 if i.endswith('.*')}
        own3 = set(re.findall(r'(?:class|interface|object|typealias)\s+(\w+)', s3))
        # import a.* من الـSDK بيغطي أسماء كتير مش في الشجرة (Toast من android.widget.* مثلاً).
        # فلو الملف فيه wildcard من غير مشروعنا، القاعدة دي بتسكت عنه.
        if any(i.startswith(('android.', 'androidx.', 'java.', 'kotlin.')) for i in wildcards3): continue
        for m2 in re.finditer(r'(?<![\w.])([A-Z][A-Za-z0-9]{3,})\s*\.\s*[a-z_]', s3):
            n = m2.group(1)
            if n in BUILTIN or n in imported3 or n in own3 or GENERATED.match(n): continue
            if re.fullmatch(r'[A-Z0-9_]+', n): continue   # ثابت ALL_CAPS مش نوع
            if pkg in decl.get(n, set()) or (decl.get(n, set()) & wildcards3): continue
            key = (p, n)
            if key in seen: continue
            seen.add(key)
            line = s3[:m2.start()].count('\n') + 1
            unknown.append(f'{p}:{line}: {n} مستخدم ومش معرّف في الشجرة ولا مستورد')
    warns.extend(unknown)
    if warns:
        print('تحذير (تقريبي، مش حكم):')
        print('\n'.join(warns))
    print('\n'.join(bad) if bad else f'OK — {len(files)} ملف، مفيش رمز مستخدم من غير import')
    return 1 if bad else 0

if __name__ == '__main__':
    sys.exit(main(sys.argv))
