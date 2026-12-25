#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""أسماء الألوان: أي مورد اسمه `gold*` لازم قيمته تكون ذهبية فعلًا.

٢٥ ديسمبر ٢٠٢٦ — `gold_text` كانت قيمته **`#0F3D2E` (زمردي)**. على الورق كان بيعدّي
(٨٫٦:١) فمحدش شاف، وعلى الكحلي **١٫٥٤:١** (`Sys102`: «مسجد» و«سورة النساء · الآية ١٠٣»).
**الاسم اللي بيكدب أغلى من اللون الغلط: اللون بيتقاس، والاسم بيتبص.**

القاعدة: `r > g > b` و`r - b ≥ ٤٠` ⇒ الذهبي. غير كده الاسم غلط والقيمة لازم تتصلح
(أو الاسم يتغيّر للي هو عليه).

الاستخدام: check_color_names.py [--colors FILE ...] [--selftest]
"""
import argparse
import glob
import io
import os
import re
import sys
import tempfile

DEFAULT = 'app/src/main/res/values*/colors.xml'
PAT = re.compile(r'<color name="([^"]+)">#([0-9A-Fa-f]{6,8})</color>')


def is_gold(r, g, b):
    return r > g > b and (r - b) >= 40


def check(paths, limit=20):
    files = []
    for p in paths:
        files.extend(sorted(glob.glob(p)))
    if not files:
        print('COLOR_NAMES SKIP — مفيش ملفات ألوان على المسار')
        return 0
    bad = 0
    shown = 0
    total = 0
    for f in files:
        for line in io.open(f, encoding='utf-8', errors='replace'):
            m = PAT.search(line)
            if not m:
                continue
            name, val = m.group(1), m.group(2)
            if not name.lower().startswith('gold'):
                continue
            total += 1
            v = val[-6:]
            r, g, b = int(v[0:2], 16), int(v[2:4], 16), int(v[4:6], 16)
            if is_gold(r, g, b):
                continue
            bad += 1
            if shown < limit:
                print('  COLOR_NAME_LIES %s  %s=#%s rgb=(%d,%d,%d) — الاسم ذهبي والقيمة مش ذهبية'
                      % (os.path.basename(os.path.dirname(f)) + '/' + os.path.basename(f), name, v, r, g, b))
                shown += 1
    print('COLOR_NAMES gold_resources=%d lies=%d' % (total, bad))
    if bad:
        print('COLOR_NAMES_GATE=FAILED — مورد اسمه ذهبي وقيمته مش ذهبية (%d)' % bad)
        return 1
    print('COLOR_NAMES_GATE=OK — كل مورد ذهبي قيمته ذهبية')
    return 0


def selftest():
    d = tempfile.mkdtemp(prefix='colornames-')
    bad = os.path.join(d, 'colors.xml')
    io.open(bad, 'w', encoding='utf-8').write(
        '<resources><color name="gold_text">#0F3D2E</color>'
        '<color name="gold">#C9A227</color></resources>')
    rc_bad = check([bad])
    io.open(bad, 'w', encoding='utf-8').write(
        '<resources><color name="gold_text">#8A6200</color>'
        '<color name="gold">#C9A227</color></resources>')
    rc_ok = check([bad])
    ok = (rc_bad == 1 and rc_ok == 0)
    print('COLOR_NAMES_SELFTEST=%s (أحمر=زمردي باسم ذهبي · أخضر=ذهبي حقيقي)'
          % ('OK' if ok else 'FAIL'))
    print('SELFTEST_EXPECTED_RED=1')
    return 0 if ok else 1


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--colors', nargs='*', default=[DEFAULT])
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args(argv)
    if a.selftest:
        return selftest()
    return check(a.colors)


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
