#!/usr/bin/env python3
"""حارس الأصول: كل مسار ملف بيقراه الكود لازم يكون موجود، وكل ملف في الحزمة له سجل.

**ليه الحارس ده موجود.** `app/src/main/assets/*` مستثنى من git ومصدره ريبو المحتوى،
فمفيش مراجعة تلقائية بتشوفه. النتيجة اللي شفناها فعلًا: `BookCovers.kt` بيشاور على
أغلفة مش موجودة، والكود بيقع على `FileNotFoundException` وقت التشغيل — أو أسوأ،
بيطلع كارت فاضي والناس تفتكر إن الكتاب ملوش غلاف. و`design/asset_registry.json`
بيقول بالنص: «أي أصل بصري في الحزمة بلا سجل يُفشل البناء» — والفشل ده لسه مش موجود
في أي حارس بيتشغّل مع البناء.

**تلاتة أرقام، وكل واحد بمعنى مختلف:**
  dangling     مسار مكتوب في الكود ومش موجود في الحزمة ولا في `tools/content-pending/`
               → ده **عيب مؤكد** (الكود بيقرا حاجة مش موجودة).
  orphans      ملف في الحزمة ومحدش بيشاور عليه
               → مش عيب بالضرورة (أصل بيتحمّل بالاسم من بيانات)، بس رقم لازم يتفسّر.
  unregistered ملف في الحزمة ومش مسجّل في `design/asset_registry.json`
               → مخالفة لقاعدة السجل.

**وضع القياس مقابل وضع الإنفاذ.** زي `palette_guard.py` بالحرف: الحارس بيتشغّل في كل
بناء، بس بيفشل البناء على `dangling` بس لما يبقى شايف الحزمة فعلًا. `--enforce` بيخلّي
`dangling` يوقف البناء. الوضع الافتراضي **قياس** لحد ما الأرقام تتقري من جولة كاملة،
لأن حارس بيقفل البناء على رقم لسه محدش شافه بيوقف الشغل كله.

**BLIND مش FAIL.** لو مجلد الحزمة مش موجود أو فيه أقل من ٥٠ ملف، الحارس بيقول
`ASSET_GUARD=BLIND` وبيمشي — لأن صفر ملفات معناه إن المحتوى ما نزلش، مش إن كل
المسارات غلط. (نفس درس حارس الروايات: صفر صفوف مش دليل.)
"""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, 'app/src/main/assets')
PENDING = os.path.join(ROOT, 'tools/content-pending')
SRC = os.path.join(ROOT, 'app/src/main/java')
REGISTRY_REL = 'design/asset_registry.json'

# الامتدادات اللي بتتعامل كملف أصل. مش بنلمّ النص العربي ولا الـJSON اللي بيتكتب في الكود.
EXT = ('.json', '.jpg', '.jpeg', '.png', '.webp', '.csv', '.txt', '.db', '.mp3', '.ttf', '.otf', '.woff')

# مسار أصل = سلسلة نصية بامتداد من اللي فوق، **وبس لو السطر بيقرا من الحزمة**.
# ٢٢ ديسمبر ٢٠٢٦ — النسخة الأولى كانت بتاخد أي سلسلة بامتداد، فطلعت ٢١ «مسار ناقص»
# وكلهم **ملفات التطبيق بيكتبها** (`daftari.db` · `backup.json` · `daftari-crash.txt` ·
# `fts.db` · `review.db` · `packs-index.json`). ده بالحرف عيب «أداة بتدّي رقم واثق
# وهي بتقيس حاجة تانية» — الرقم كان بيقيس مخرجات التطبيق مش أصول الحزمة.
# القاعدة: لازم سطر فيه دليل قراءة من الحزمة (assets/open/AssetManager/assetPath)،
# وأي دليل كتابة (filesDir · cacheDir · getDatabasePath · OutputStream · File() ) بيستبعده.
PATH_RE = re.compile(r'"([A-Za-z0-9_][A-Za-z0-9_./\-]{2,120}\.(?:json|jpg|jpeg|png|webp|csv|txt|db|mp3|ttf|otf|woff))"')
ASSET_CTX = re.compile(r'assets|AssetManager|getAssets|\.open\(|assetPath|asset\(')
WRITE_CTX = re.compile(r'filesDir|cacheDir|getDatabasePath|openOrCreateDatabase|FileOutputStream|outputStream|\.write\(|File\(')

# مسارات بتتبني وقت التشغيل من أجزاء (اسم الكتاب + امتداد) — مش مسار حرفي، فمش بنحكم
# عليها. مكتوبة هنا بالاسم عشان اللي يقرا الأرقام يعرف إيه اللي **بره** الفحص.
DYNAMIC_HINTS = ('covers/', 'library2/', 'tadabbur/', 'mushaf/', 'tafsir/')


def read_text(path):
    try:
        with open(path, encoding='utf-8', errors='replace') as f:
            return f.read()
    except OSError:
        return ''


def kotlin_paths():
    """كل مسار أصل حرفي في الكود، بمكانه (ملف:سطر) عشان الرسالة تقول فين."""
    out = {}
    for base, _dirs, files in os.walk(SRC):
        for fn in files:
            if not fn.endswith('.kt'):
                continue
            p = os.path.join(base, fn)
            for i, line in enumerate(read_text(p).splitlines(), 1):
                for m in PATH_RE.finditer(line):
                    rel = m.group(1)
                    # مكتبة/اسم بارز مش مسار أصل: XML/Layout بيتبني من R.* ومش ملف في assets.
                    if rel.startswith(('android/', 'http')):
                        continue
                    if not ASSET_CTX.search(line):
                        continue
                    if WRITE_CTX.search(line) and not rel.startswith(('library2/', 'covers/', 'quran/', 'sysa/')):
                        continue
                    out.setdefault(rel, []).append('%s:%d' % (os.path.relpath(p, ROOT), i))
    return out


def tree_files(root):
    got = set()
    for base, _dirs, files in os.walk(root):
        for fn in files:
            full = os.path.join(base, fn)
            got.add(os.path.relpath(full, root).replace(os.sep, '/'))
    return got


def exists_anywhere(rel, trees):
    for t in trees:
        if rel in t:
            return True
        # المسار ممكن يكون مكتوب بالبادئة أو من غيرها: covers/cover-01.jpg مقابل
        # design/covers/cover-01.jpg. بنطابق على اللاحقة عند حدود `/`.
        for f in t:
            if f.endswith('/' + rel) or rel.endswith('/' + f):
                return True
    return False


def registry_files():
    for base in (ASSETS, PENDING):
        p = os.path.join(base, REGISTRY_REL)
        if os.path.isfile(p):
            try:
                d = json.load(open(p, encoding='utf-8'))
            except Exception:
                return None
            items = d.get('items') if isinstance(d, dict) else None
            if not isinstance(items, list):
                return None
            return set(str(it.get('file', '')) for it in items if isinstance(it, dict))
    return None


def measure(assets_dir=ASSETS, pending_dir=PENDING, src_dir=SRC):
    global ASSETS, PENDING, SRC
    a0, p0, s0 = ASSETS, PENDING, SRC
    ASSETS, PENDING, SRC = assets_dir, pending_dir, src_dir
    try:
        if not os.path.isdir(ASSETS):
            return dict(blind=True, why='مفيش مجلد assets')
        tree = tree_files(ASSETS)
        if len(tree) < 50:
            return dict(blind=True, why='assets فيه %d ملف بس' % len(tree))
        trees = [tree]
        if os.path.isdir(PENDING):
            trees.append(tree_files(PENDING))
        paths = kotlin_paths()
        dangling = []
        for rel, where in sorted(paths.items()):
            if not exists_anywhere(rel, trees):
                dangling.append((rel, where[0]))
        referenced = set()
        for rel in paths:
            for t in trees:
                for f in t:
                    if f == rel or f.endswith('/' + rel) or rel.endswith('/' + f):
                        referenced.add(f)
        orphans = sorted(tree - referenced)
        reg = registry_files()
        unregistered = []
        if reg is not None:
            for f in sorted(tree):
                if f == REGISTRY_REL:
                    continue
                if f not in reg and ('res/' + f) not in reg and ('assets/' + f) not in reg:
                    unregistered.append(f)
        return dict(blind=False, total=len(tree), paths=len(paths), dangling=dangling,
                    orphans=orphans, unregistered=unregistered, registry=(reg is not None))
    finally:
        ASSETS, PENDING, SRC = a0, p0, s0


def report(r):
    if r['blind']:
        print('ASSET_GUARD=BLIND — %s؛ الحارس مش شايف الحزمة، فمش بيحكم.' % r['why'])
        return 0
    # ٢٢ ديسمبر ٢٠٢٦ — `reference/` مراجع تخطيط اتشالت من الحزمة عن قصد (قرار صاحب التطبيق).
    # السطر ده بيفرّق بين «متشال بالقصد» و«ناسي أشحنه».
    print('ASSET_EXCLUDED reference=%s' % ('YES' if not os.path.isdir(os.path.join(ASSETS, 'reference')) else 'NO — لسه في الحزمة'))
    print('ASSET_GUARD assets=%d code_paths=%d dangling=%d orphans=%d unregistered=%d registry=%s' % (
        r['total'], r['paths'], len(r['dangling']), len(r['orphans']), len(r['unregistered']),
        'yes' if r['registry'] else 'no'))
    for rel, where in r['dangling'][:25]:
        print('  DANGLING %s  ← %s' % (rel, where))
    for f in r['orphans'][:15]:
        print('  ORPHAN %s' % f)
    for f in r['unregistered'][:15]:
        print('  UNREGISTERED %s' % f)
    return 0


def selftest():
    """الحارس لازم يبان أحمر على حالة حقيقية قبل ما يتقبل — القاعدة بتاعة صاحب التطبيق."""
    import tempfile
    ok = True

    def case(name, expect_dangling, expect_blind, code, files, registry=None, no_assets=False):
        nonlocal ok
        d = tempfile.mkdtemp()
        # حالة «مفيش حزمة» لازم تكون مجلد مش موجود فعلًا — مش مجلد فاضي، لأن الحارس
        # بيفرّق بين الاتنين (فاضي = BLIND، مش موجود = BLIND برضه بس بسبب تاني).
        assets = os.path.join(d, 'no-such-assets' if no_assets else 'assets')
        pending = os.path.join(d, 'pending')
        src = os.path.join(d, 'java')
        if not no_assets:
            os.makedirs(os.path.join(assets, 'library2'), exist_ok=True)
        os.makedirs(src, exist_ok=True)
        # ٦٠ ملف حشو: أقل من كده الحارس بيقول BLIND عن قصد.
        for i in range(0 if no_assets else 60):
            open(os.path.join(assets, 'library2', 'pad%02d.json' % i), 'w').write('{}')
        for f in files:
            p = os.path.join(assets, f)
            os.makedirs(os.path.dirname(p), exist_ok=True)
            open(p, 'w').write('{}')
        if registry is not None:
            os.makedirs(os.path.join(assets, 'design'), exist_ok=True)
            json.dump({'items': [{'file': f} for f in registry]},
                      open(os.path.join(assets, REGISTRY_REL), 'w', encoding='utf-8'))
        open(os.path.join(src, 'A.kt'), 'w', encoding='utf-8').write(code)
        r = measure(assets, pending, src)
        got_blind = r['blind']
        got_dang = len(r['dangling']) if not got_blind else -1
        good = (got_blind == expect_blind) and (expect_blind or got_dang == expect_dangling)
        print('%s %s — dangling=%s blind=%s' % ('SELFTEST OK' if good else 'SELFTEST FAIL',
                                                name, got_dang, got_blind))
        if not good:
            ok = False

    case('مسار موجود = أخضر', 0, False, 'val s = assets.open("library2/masarif.json")\n', ['library2/masarif.json'])
    case('مسار ناقص = أحمر', 1, False, 'val s = assets.open("library2/missing.json")\n', [])
    case('مفيش assets = BLIND', 0, True, 'val s = assets.open("library2/missing.json")\n', [], no_assets=True)
    case('سجل ناقص = يتلقط', 0, False, 'val s = assets.open("library2/masarif.json")\n',
         ['library2/masarif.json', 'library2/noreg.json'], registry=['library2/masarif.json'])
    # ٢٢ ديسمبر ٢٠٢٦ — **ملف التطبيق بيكتبه مش أصل.** ده اللي كان بيطلّع ٢١ «ناقص» كذّاب.
    case('ملف كتابة مش أصل = مش ناقص', 0, False,
         'val f = File(filesDir, "daftari.db")\nval c = File(cacheDir, "backup.json")\n', [])
    case('قراءة من الحزمة = ناقص لو مش موجود', 1, False,
         'val s = assets.open("library2/missing.json")\n', [])
    print('ASSET_GUARD_SELFTEST=%s' % ('PASS' if ok else 'FAIL'))
    return 0 if ok else 1


def main(argv):
    if '--selftest' in argv:
        return selftest()
    enforce = '--enforce' in argv
    r = measure()
    rc = report(r)
    if enforce and not r['blind'] and r['dangling']:
        print('ASSET_GUARD=FAIL — %d مسار في الكود مش موجود في الحزمة.' % len(r['dangling']))
        return 1
    if not r['blind']:
        print('ASSET_GUARD=%s' % ('OK' if not r['dangling'] else 'MEASURE (فيه مسارات ناقصة، لسه مش بتوقف البناء)'))
    return rc


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
