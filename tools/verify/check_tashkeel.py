#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""تشكيل البسملة في نصوص الكتب — كلام الله مش بيتعرض بلا حركات.

٢٥ ديسمبر ٢٠٢٥ — جولة sharh5 مسكت TASHKEEL_MISSING على LibBook:usd:
«بسم الله الرحمن الرحيم» بلا حركات، في كتاب بيتعرض للمستخدم.

المقيس على daftari-data/library/books/*.jsonl: ٨٩٩ موضع في ٣٤ ملف كانوا بلا تشكيل.
الحركات مش حروف — إضافتها ما بتغيّرش كلمة ولا معنى، والتصحيح اتسجل في
modified_version_ar لكل كتاب في credits.json.

الحارس ده بيمنع رجوعها: بيدوّر على البسملة بلا حركات في أي سطر، وبيفشل بالملف والسطر.
ومش بيدوّر على «الله» مجردة — ده هيطلع آلاف إيجابيات كاذبة في نص عادي مش قرآني.

الاستخدام: check_tashkeel.py [--books DIR] [--selftest]
"""
import argparse
import glob
import io
import os
import re
import sys
import tempfile

DEFAULT = 'app/src/main/assets/library/books'

BARE = 'بسم الله الرحمن الرحيم'
HARAKA = re.compile('[\u064B-\u0652\u0670]')


def check_books(directory, limit=20):
    files = sorted(glob.glob(os.path.join(directory, '*.jsonl')))
    if not files:
        print('TASHKEEL_GUARD SKIP — مفيش كتب في %s (بتتشحن من ريبو المحتوى)' % directory)
        return 0
    hits = 0
    shown = 0
    for f in files:
        for i, line in enumerate(io.open(f, encoding='utf-8', errors='replace'), 1):
            if BARE in line:
                hits += 1
                if shown < limit:
                    print('  TASHKEEL_BARE %s:%d' % (os.path.basename(f), i))
                    shown += 1
    print('TASHKEEL_GUARD books=%d bare_basmala=%d' % (len(files), hits))
    if hits:
        print('TASHKEEL_GUARD FAIL — بسملة بلا تشكيل في %d سطر (الظاهر %d)' % (hits, shown))
        return 1
    print('TASHKEEL_GUARD OK — مفيش بسملة بلا تشكيل')
    return 0


def selftest():
    d = tempfile.mkdtemp(prefix='tashkeel-')
    bad = os.path.join(d, 'bad.jsonl')
    io.open(bad, 'w', encoding='utf-8').write('{"text":"بسم الله الرحمن الرحيم"}\n')
    ok = os.path.join(d, 'ok.jsonl')
    io.open(ok, 'w', encoding='utf-8').write('{"text":"بِسْمِ اللَّهِ الرَّحْمَنِ الرَّحِيمِ"}\n')
    cases = []
    for label, path, want in (('أحمر: بسملة بلا حركات', bad, 1),
                              ('أخضر: بسملة مشكَّلة', ok, 0)):
        got = 1 if check_books(os.path.dirname(path)) else 0
        cases.append(got == want)
        print('SELFTEST %s — %s' % ('OK' if got == want else 'WRONG', label))
        os.remove(path)
    if not all(cases):
        print('TASHKEEL_SELFTEST=FAIL')
        return 1
    print('TASHKEEL_SELFTEST=OK')
    print('SELFTEST_EXPECTED_RED=1')
    return 0


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--books', default=DEFAULT)
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args(argv)
    return selftest() if a.selftest else check_books(a.books)


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
