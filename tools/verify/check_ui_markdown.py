#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: **مفيش ماركداون ولا أسماء كود في نص بيظهر للمستخدم**.

٢٦ ديسمبر ٢٠٢٦ — **الحارس الأول كان بيفحص الطبقة الغلط.** كان بيدوّر على `"**`
(نجمتين ملزوقين في أول نص) في كود Kotlin وقال `hits=0 files=764` — **وفيه ٥ شاشات
بتعرض ماركداون خام للمستخدم**: `PrayCaution` (`**شرطه**`) · `PrayVerifyGate`
(`` `verified = false` ``) · `Itm0251` (`build/<باب>/`) · `Quran482` و`QItm0482`
(`` `files/q482/` ``). النجمتين كانوا في **وسط** النص، والباكتيك خالص مكانش بيتفحص.

القاعدة: النص اللي بيروح لشاشة ما فيهوش `**` ولا باكتيك. والفحص على **اتنين**:
- **الكود** (كل نص بين علامتي تنصيص، ولو النجمتين في وسطه) — بيمسك العيب قبل البناء.
- **النص المعروض فعلًا** (`--xml <مجلد شجرات الجولة>`) — بيمسك أي مصدر تاني
  (محتوى · أصول · JSON) عدّى من الكود.

ملفات **بتولّد مستند** مش شاشة (`SyncPolicy.toDocument()` → `docs/02-what-syncs.md`)
مستثناة بالاسم مع السبب — ملف جديد فيه `**` بيحمر، مش بيتسكّت عليه.

الاستخدام:
    python3 tools/verify/check_ui_markdown.py [--src app/src/main/java]
    python3 tools/verify/check_ui_markdown.py --xml route-shots
    python3 tools/verify/check_ui_markdown.py --selftest
"""
import argparse
import glob
import os
import re
import sys

# ملفات بتكتب ماركداون لمستند مش لشاشة. الاسم بالكامل + السبب.
ALLOW = {
    'com/daftari/sync/SyncPolicy.kt': 'toDocument() بيولّد docs/02-what-syncs.md (مستند، مش شاشة)',
    'com/daftari/sync/TableGen.kt': 'طابع المستند نفسه',
}
STR = re.compile(r'"((?:[^"\\]|\\.)*)"')


def _bad(text):
    return '**' in text or '`' in text


def check_src(src):
    files = glob.glob(os.path.join(src, '**', '*.kt'), recursive=True)
    hits = []
    for f in files:
        rel = f.replace(src.rstrip('/') + '/', '')
        if rel in ALLOW:
            continue
        try:
            lines = open(f, encoding='utf-8', errors='replace').read().splitlines()
        except Exception:
            continue
        for i, line in enumerate(lines, 1):
            st = line.lstrip()
            # تعليق مش نص معروض: KDoc و`//` وبداية بلوك.
            if st.startswith('*') or st.startswith('//') or st.startswith('/*'):
                continue
            for m in STR.finditer(line):
                if _bad(m.group(1)):
                    hits.append('%s:%d' % (rel, i))
                    break
    if hits:
        print('UI_MARKDOWN_SRC hits=%d' % len(hits))
        for h in hits:
            print('  UI_MARKDOWN_HIT %s' % h)
        return 1
    print('UI_MARKDOWN_SRC hits=0 files=%d (مسموح بمستندات: %d)' % (len(files), len(ALLOW)))
    return 0


def check_xml(d):
    hits = []
    for x in sorted(glob.glob(os.path.join(d, '**', '*.xml'), recursive=True)):
        try:
            s = open(x, encoding='utf-8', errors='replace').read()
        except Exception:
            continue
        for t in re.findall(r'text="([^"]*)"', s):
            if _bad(t):
                hits.append((os.path.basename(x)[:-4], t[:60]))
                break
    if hits:
        print('UI_MARKDOWN_SHOWN hits=%d' % len(hits))
        for name, t in hits[:40]:
            print('  UI_MARKDOWN_SHOWN_HIT %-32s %s' % (name, t))
        return 1
    print('UI_MARKDOWN_SHOWN hits=0')
    return 0


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    src = os.path.join(d, 'src')
    os.makedirs(os.path.join(src, 'a'))
    os.makedirs(os.path.join(src, 'com', 'daftari', 'sync'))
    # الحالات الحقيقية الخمسة (من الجولة): نجمتين في **وسط** النص وباكتيك.
    open(os.path.join(src, 'a', 'PrayRuling.kt'), 'w', encoding='utf-8').write(
        '        S.note(c, t, "1 · كل حكم بيتعرض ومعه **شرطه** — متى ينطبق.")\n')
    open(os.path.join(src, 'a', 'Itm0251.kt'), 'w', encoding='utf-8').write(
        '        S.note(c, t, "شاشات جديدة في `build/<باب>/` + فحص في `tools/verify`.")\n')
    rc1 = check_src(src)
    print('UI_MARKDOWN_SELFTEST markdown_and_backtick=%s (لازم 1)' % rc1)
    open(os.path.join(src, 'a', 'PrayRuling.kt'), 'w', encoding='utf-8').write(
        '        S.note(c, t, "1 · كل حكم بيتعرض ومعه شرطه — متى ينطبق.")\n')
    open(os.path.join(src, 'a', 'Itm0251.kt'), 'w', encoding='utf-8').write(
        '        S.note(c, t, "شاشات جديدة في build/<باب>/ + فحص في tools/verify.")\n')
    rc2 = check_src(src)
    print('UI_MARKDOWN_SELFTEST clean=%s (لازم 0)' % rc2)
    # المستند المسموح لازم يعدّي
    open(os.path.join(src, 'com', 'daftari', 'sync', 'SyncPolicy.kt'), 'w', encoding='utf-8').write(
        '        sb.append("**ده الجدول** و`key`")\n')
    rc3 = check_src(src)
    print('UI_MARKDOWN_SELFTEST allow_doc=%s (لازم 0)' % rc3)
    # نص معروض في شجرة الجولة
    xd = os.path.join(d, 'xml')
    os.makedirs(xd)
    open(os.path.join(xd, 'PrayVerifyGate.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="المادة اللي `verified = false` ما بتظهرش"/></hierarchy>')
    rc4 = check_xml(xd)
    print('UI_MARKDOWN_SELFTEST shown_backtick=%s (لازم 1)' % rc4)
    open(os.path.join(xd, 'PrayVerifyGate.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="المادة اللي مصدرها مش متحقق ما بتظهرش"/></hierarchy>')
    rc5 = check_xml(xd)
    print('UI_MARKDOWN_SELFTEST shown_clean=%s (لازم 0)' % rc5)
    ok = (rc1 == 1 and rc2 == 0 and rc3 == 0 and rc4 == 1 and rc5 == 0)
    print('UI_MARKDOWN_SELFTEST=%s' % ('OK' if ok else 'FAIL'))
    return 0 if ok else 1


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--src', default='app/src/main/java')
    ap.add_argument('--xml')
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args(argv)
    if a.selftest:
        return selftest()
    rc = 0
    if a.xml:
        rc |= check_xml(a.xml)
    else:
        rc |= check_src(a.src)
    print('UI_MARKDOWN_GATE=%s' % ('FAIL' if rc else 'PASS'))
    return rc


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
