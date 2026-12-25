#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: كل شاشة في `Routes.open` ليها مسار في قايمة اللقطات.

٢٥ ديسمبر ٢٠٢٦ — **الهارنس كان بيصوّر قايمة مكتوبة بالإيد، والقايمة فارقت الشجرة.**
`Routes.open` فيه ٥٠٤ شاشة و`routes-all.txt` فيه ٥١٩ سطر، منهم **١١ شاشة موجودة في
الشجرة ومش في القايمة** — يعني بتترسم في التطبيق ومحدش بيبص عليها أبدًا، مهما كبّرت
الجولة. القايمة اللي بتفارق الكود لازم حارس، وإلا العيب بيستخبى في اللي مش مصوّر.

الاستخدام: python3 tools/verify/check_routes_cover.py [--selftest]
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ROUTES_KT = os.path.join(ROOT, 'app/src/main/java/com/daftari/app/ui/doors/Routes.kt')
LIST_TXT = os.path.join(ROOT, 'tools/verify/routes-all.txt')

ID_RE = re.compile(r'"([A-Za-z0-9_]+)"\s*->')


def door_ids(src):
    body = src.split('fun open', 1)[1] if 'fun open' in src else src
    out = []
    for m in ID_RE.finditer(body):
        if m.group(1) not in out:
            out.append(m.group(1))
    return out


def check(routes_src, list_lines):
    ids = door_ids(routes_src)
    have = set()
    for line in list_lines:
        line = line.strip()
        if not line or line.startswith('#'):
            continue
        # `Lib:hd_secs?q=x` ⇒ المعرّف قبل `?`
        have.add(line.split('?')[0])
    missing = [i for i in ids if i not in have]
    return ids, missing


def selftest():
    src = ('object Routes {\n  fun open(id: String) = when (id) {\n'
           '    "A" -> 1\n    "B" -> 2\n    else -> 0\n  }\n}\n')
    ids, miss = check(src, ['A'])
    ok = ids == ['A', 'B'] and miss == ['B']
    print('ROUTES_COVER_SELFTEST=%s (ids=%s · ناقص=%s)' % ('OK' if ok else 'FAIL', ids, miss))
    return 0 if ok else 1


def main():
    if '--selftest' in sys.argv:
        return selftest()
    if not os.path.exists(ROUTES_KT):
        print('FAIL ROUTES_KT_MISSING path=%s' % ROUTES_KT)
        return 2
    src = open(ROUTES_KT, encoding='utf-8').read()
    lines = open(LIST_TXT, encoding='utf-8').read().splitlines() if os.path.exists(LIST_TXT) else []
    ids, missing = check(src, lines)
    print('ROUTES_COVER doors=%d listed=%d missing=%d'
          % (len(ids), len([l for l in lines if l.strip() and not l.startswith('#')]), len(missing)))
    for i in missing:
        print('FAIL ROUTE_NOT_SHOT id=%s — في Routes.open ومش في routes-all.txt' % i)
    print('ROUTES_COVER_RESULT=%s' % ('OK' if not missing else 'FAIL'))
    return 0 if not missing else 2


if __name__ == '__main__':
    sys.exit(main())
