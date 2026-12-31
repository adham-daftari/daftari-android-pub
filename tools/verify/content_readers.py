#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس «محتوى بلا قارئ» على شجرة الحزمة كلها.

    python3 tools/verify/content_readers.py [--assets DIR] [--selftest]

ليه: `content_guard.py` بيسأل السؤال ده جوه `library2` بس. باقي اللي بيدخل الحزمة
(أصوات · صفحات · ريويات · كتب) محدش بيسأله، فملف بيوصل الحزمة ومفيش سطر في الكود
بيفتحه بيعدّي — وده اللي حصل مع `sounds/adhkar/` (١٢٦ ملف صوت ومفيش قارئ).

القاعدة: كل مدخل في أول مستوى تحت `assets/` لازم يظهر في **نص string** في كود Kotlin
كمسار (`"sounds/…"` · `"quran.db"` · `"library2"`). مدخل مالوش أثر في الكود =
«محتوى بلا قارئ» وفشل.

الاستثناء: `tools/verify/content_readers_known.json` — كل مدخل فيه **بسبب مكتوب**،
والعدّ بيتطبع في كل بناء: «مؤجّل بمصدر: N». **العدد ما يزيدش** — مدخل جديد بلا قارئ
وبلا سطر في الملف = فشل البناء.

خروج 0 = كله مقروء أو مؤجّل بمصدر · 1 = فيه محتوى بلا قارئ · 2 = الشجرة مش موجودة.
"""
import argparse
import glob
import io
import json
import os
import re
import sys

ASSETS = 'app/src/main/assets'
SRC = 'app/src/main/java/com/daftari/app'
KNOWN = 'tools/verify/content_readers_known.json'

# ٢٠ ديسمبر ٢٠٢٦ — الإشارة لازم تكون **مسار** مش كلمة: `"adhan"` لوحدها بتطلع في
# مفاتيح الأصوات (`categoryOf("adhan")`) ومش قارئة لمجلد `adhan/`. فالمطلوب
# اسم المدخل جوّه string وبعده `/` أو نهايته، والمجلد لازم يكون مقروء كمسار.
_EXT = ('.csv', '.json', '.db', '.sqlite3', '.txt')


def _candidates(name):
    """الأسماء اللي بتدور عليها في الكود.

    ٢٠ ديسمبر ٢٠٢٦ — القارئ العام بيكتب `assets.open(name + ".csv")`، فالاسم في الكود
    بيبان **من غير الامتداد** (`"quran_ulum2"`). المطابقة على الاسم الكامل لوحده
    كانت بتطلع ١٦ ملف «بلا قارئ» وهم مقروءين.
    """
    out = [name]
    for e in _EXT:
        if name.endswith(e) and len(name) > len(e):
            out.append(name[:-len(e)])
            break
    return out


def _lit_re(name):
    """اسم المدخل **كمسار**: `"sounds/…"` (مجلد) أو `"quran.db"` (اسم ملف بنقطة).

    ٢٠ ديسمبر ٢٠٢٦ — النسخة الأولى كانت بتقبل الكلمة لوحدها، فـ`"adhan"` (مفتاح
    نوع صوت) كانت بتعدّي كأنها قارئة لمجلد `adhan/`. الـselftest مسكها.
    """
    e = re.escape(name)
    if '.' in name:
        return re.compile(r'"' + e + r'"')
    return re.compile(r'"' + e + r'/')


def _sources(root):
    out = []
    for f in glob.glob(os.path.join(root, SRC, '**', '*.kt'), recursive=True):
        try:
            with io.open(f, encoding='utf-8') as fh:
                out.append((os.path.relpath(f, root), fh.read()))
        except OSError:
            pass
    return out


def _open_calls(text):
    """مواضع فتح أصول: assets.open · createFromAsset · setDataSource · AssetManager."""
    return ('assets.open' in text or 'AssetManager' in text
            or 'createFromAsset' in text or 'assets/' in text)


def scan(root, assets_rel=ASSETS):
    assets = os.path.join(root, assets_rel)
    if not os.path.isdir(assets):
        return None
    top = sorted(os.listdir(assets))
    # ٢٠ ديسمبر ٢٠٢٦ — `docs/` توثيق مش محتوى بيتعرض، وملفات `.md` كمان. الفحص كان
    # بيفشل على `docs` (المواصفات والحالات) وهي مش داخلة الحزمة أصلًا.
    DOC_DIRS = {'docs'}
    skipped = [e for e in top if e.startswith('.') or e.endswith('.md') or e in DOC_DIRS]
    # ٢٠ ديسمبر ٢٠٢٦ — الفحص على مستويين: `sounds/` مقروء (sounds.json) و`sounds/adhkar/`
    # جواه ١٢٦ ملف صوت مفيش قارئ. الفحص على أول مستوى لوحده كان بيغطّي العيب ده.
    entries = [e for e in top if e not in skipped]
    for e in list(entries):
        d = os.path.join(assets, e)
        if os.path.isdir(d):
            for sub in sorted(os.listdir(d)):
                if os.path.isdir(os.path.join(d, sub)) and not sub.startswith('.'):
                    entries.append(e + '/' + sub)
    src = _sources(root)
    texts = [t for _, t in src]
    # ٢٠ ديسمبر ٢٠٢٦ — القارئ العام (`assets.open(name + ".csv")`) بياخد الاسم من
    # ثابت في ملف تاني، فالمطابقة جوه ملف واحد كانت بتطلع «بلا قارئ» لملفات مقروءة.
    generic = {}
    for ext in _EXT:
        generic[ext] = any('assets.open(' in t and ('"' + ext + '"') in t for t in texts)
    known, build_inputs = {}, {}
    kp = os.path.join(root, KNOWN)
    if os.path.isfile(kp):
        with io.open(kp, encoding='utf-8') as fh:
            doc = json.load(fh)
        known = doc.get('entries', {})
        build_inputs = doc.get('build_inputs', {})

    read, deferred, missing, build = [], [], [], []
    for e in entries:
        hit = None
        for rel, text in src:
            if not _open_calls(text):
                continue
            cands = _candidates(e)
            if any(_lit_re(c).search(text) for c in cands):
                hit = rel
                break
        if not hit:
            # الاسم الثابت في ملف، والفتح العام في ملف تاني.
            for ext in _EXT:
                if e.endswith(ext) and generic.get(ext):
                    stem = e[:-len(ext)]
                    plain = re.compile(r'"' + re.escape(stem) + r'"')
                    if any(plain.search(t) for t in texts):
                        hit = 'قارئ عام assets.open(name + "' + ext + '")'
                        break
        if hit:
            read.append((e, hit))
        elif e in build_inputs and str(build_inputs[e].get('reason', '')).strip():
            # ٢٠ ديسمبر ٢٠٢٦ — مدخل **بناء** مش محتوى تطبيق: بيقراه سكربت في
            # `.github/scripts/` أو `build.gradle` (تصحيحات بتتطبق على المحتوى قبل
            # الشحن، أو ملف قواعد الحارس). مش دَين ومش محتوى بلا قارئ، وعدده منفصل.
            build.append((e, build_inputs[e]))
        elif e in known and str(known[e].get('reason', '')).strip():
            deferred.append((e, known[e]))
        else:
            missing.append(e)
    stale = sorted(k for k in known if k not in entries)
    return {
        'entries': entries, 'read': read, 'deferred': deferred,
        'missing': missing, 'stale_known': stale, 'skipped': skipped, 'build': build,
    }


def report(res, quiet=False):
    if res is None:
        print('ASSETS_ABSENT: شجرة الأصول مش موجودة — الحارس مش قادر يحكم.')
        return 2
    if not quiet:
        for e, rel in res['read']:
            print('  مقروء   %-24s ← %s' % (e, rel))
        for e, k in res['build']:
            print('  مدخل بناء %-24s ← %s' % (e, k.get('reason', '')[:90]))
        for e, k in res['deferred']:
            print('  مؤجّل   %-24s ← %s' % (e, k.get('reason', '')[:90]))
    for e in res['missing']:
        print('  بلا قارئ %-24s — مفيش سطر في الكود بيفتح المسار ده' % e)
    for e in res['stale_known']:
        print('  سطر زايد في %s لمدخل مش موجود: %s' % (KNOWN, e))
    if res.get('skipped'):
        print('  مستثنى (توثيق/نقطة): ' + ' · '.join(res['skipped']))
    # ٣١ ديسمبر ٢٠٢٦ — **القاعدة اللي الكل لازم يعرفها** (قرار الوالد): كل ملف في
    # `daftari-data` بيتشحن جوه الـAPK، واللي بيتشحن لازم يكون ليه قارئ — والتوثيق
    # مكانه `docs/` (مستثنى). السطر ده بيطبع في كل تشغيل عشان اللي بعده ما يغلطش.
    print('قاعدة: كل ملف في daftari-data بيتشحن جوه الـAPK — التوثيق مكانه docs/ (مستثنى).')
    print('مداخل: %d · مقروء: %d · مدخل بناء: %d · مؤجّل بمصدر: %d · بلا قارئ: %d'
          % (len(res['entries']), len(res['read']), len(res['build']),
             len(res['deferred']), len(res['missing'])))
    if res['missing']:
        return 1
    return 0


def selftest():
    import tempfile
    ok = True
    with tempfile.TemporaryDirectory() as d:
        a = os.path.join(d, ASSETS)
        os.makedirs(os.path.join(a, 'readable'))
        os.makedirs(os.path.join(a, 'orphan'))
        with io.open(os.path.join(a, 'orphan', 'x.mp3'), 'w') as fh:
            fh.write('x')
        s = os.path.join(d, SRC, 'x')
        os.makedirs(s)
        with io.open(os.path.join(s, 'Reader.kt'), 'w', encoding='utf-8') as fh:
            fh.write('val f = assets.open("readable/x.json")\n')
        r = scan(d)
        if not r['missing'] == ['orphan']:
            print('SELFTEST FAIL: المدخل اليتيم مااتمسكش', r['missing']); ok = False
        if 'readable' not in [e for e, _ in r['read']]:
            print('SELFTEST FAIL: المدخل المقروء مااتقريش'); ok = False
        # كلمة في string من غير مسار = مش قارئ
        with io.open(os.path.join(s, 'Reader.kt'), 'w', encoding='utf-8') as fh:
            fh.write('val k = "orphan"\nval f = assets.open("readable/x.json")\n')
        r2 = scan(d)
        if r2['missing'] != ['orphan']:
            print('SELFTEST FAIL: كلمة من غير مسار عدّت كقارئ'); ok = False
        # استثناء بسبب = مؤجّل مش فشل
        os.makedirs(os.path.join(d, os.path.dirname(KNOWN)), exist_ok=True)
        with io.open(os.path.join(d, KNOWN), 'w', encoding='utf-8') as fh:
            fh.write('{"entries":{"orphan":{"reason":"مؤجّل للاختبار"}}}')
        r3 = scan(d)
        if r3['missing'] or [e for e, _ in r3['deferred']] != ['orphan']:
            print('SELFTEST FAIL: الاستثناء ماشتغلش'); ok = False
        # استثناء بلا سبب = فشل (سطر فاضي مش عذر)
        with io.open(os.path.join(d, KNOWN), 'w', encoding='utf-8') as fh:
            fh.write('{"entries":{"orphan":{"reason":"  "}}}')
        r4 = scan(d)
        if r4['missing'] != ['orphan']:
            print('SELFTEST FAIL: استثناء بلا سبب عدّى'); ok = False
    print('SELFTEST ' + ('OK' if ok else 'FAIL'))
    return 0 if ok else 1


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--root', default='.')
    ap.add_argument('--assets', default=ASSETS)
    ap.add_argument('--selftest', action='store_true')
    ap.add_argument('--json', action='store_true')
    a = ap.parse_args()
    if a.selftest:
        return selftest()
    res = scan(a.root, a.assets)
    if a.json:
        print(json.dumps(res, ensure_ascii=False))
        return 0 if res and not res['missing'] else 1
    return report(res)


if __name__ == '__main__':
    sys.exit(main())
