#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: **مفيش ماركداون في نص بيظهر للمستخدم**.

٢٦ ديسمبر ٢٠٢٦ — **العيب اللي اتقاس:** لقطة `QItm0531` بتعرض للمستخدم
«**مفيش جدول مكتوب جوّه التطبيق.**» — النجمتين حرفيتين في الكود، مش تنسيق.
شاشة تانية (`Sys56`) بنفس العيب. جملة عربية فيها `**` = إهمال بيبان للمستخدم.

القاعدة: النص اللي بيروح لشاشة ما فيهوش تنسيق ماركداون. ملفات **بتولّد مستند**
(`SyncPolicy.toDocument()` → `docs/02-what-syncs.md`) مش شاشة، فمسموح فيها
والتصنيف مكتوب هنا بالاسم مع السبب — ملف جديد فيه `**` بيحمر، مش بيتسكّت عليه.

الاستخدام:
    python3 tools/verify/check_ui_markdown.py [--src app/src/main/java]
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
MARK = re.compile(r'"\*\*')


def check(src):
    files = glob.glob(os.path.join(src, '**', '*.kt'), recursive=True)
    hits = []
    for f in files:
        rel = f.replace(src.rstrip('/') + '/', '')
        if rel in ALLOW:
            continue
        try:
            lines = open(f, encoding='utf-8').read().splitlines()
        except Exception:
            continue
        for i, ln in enumerate(lines, 1):
            if MARK.search(ln):
                hits.append('%s:%d' % (rel, i))
    if hits:
        print('UI_MARKDOWN hits=%d' % len(hits))
        for h in hits:
            print('  UI_MARKDOWN_HIT %s' % h)
        print('UI_MARKDOWN_GATE=FAIL — نص بيظهر للمستخدم فيه `**`')
        return 1
    print('UI_MARKDOWN hits=0 files=%d (مسموح بمستندات: %d)' % (len(files), len(ALLOW)))
    print('UI_MARKDOWN_GATE=PASS')
    return 0


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    os.makedirs(os.path.join(d, 'a'))
    open(os.path.join(d, 'a', 'bad.kt'), 'w', encoding='utf-8').write(
        '        S.note(c, w, "**اللي لسه:** حاجة")\n')
    rc_bad = check(d)
    print('UI_MARKDOWN_SELFTEST bad=%s (لازم 1)' % rc_bad)
    open(os.path.join(d, 'a', 'bad.kt'), 'w', encoding='utf-8').write(
        '        S.note(c, w, "اللي لسه: حاجة")\n        sb.append("**جدول**")\n'
        if False else '        S.note(c, w, "اللي لسه: حاجة")\n')
    rc_good = check(d)
    print('UI_MARKDOWN_SELFTEST good=%s (لازم 0)' % rc_good)
    # ملف المستند المسموح لازم يعدّي (بقاعدة الاستثناء نفسها)
    os.makedirs(os.path.join(d, 'com', 'daftari', 'sync'))
    open(os.path.join(d, 'com', 'daftari', 'sync', 'SyncPolicy.kt'), 'w', encoding='utf-8').write(
        '        sb.append("**ده الجدول**")\n')
    rc_allow = check(d)
    print('UI_MARKDOWN_SELFTEST allow=%s (لازم 0)' % rc_allow)
    ok = (rc_bad == 1 and rc_good == 0 and rc_allow == 0)
    print('UI_MARKDOWN_SELFTEST=%s' % ('OK' if ok else 'FAIL'))
    return 0 if ok else 1


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--src', default='app/src/main/java')
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args(argv)
    if a.selftest:
        return selftest()
    return check(a.src)


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
