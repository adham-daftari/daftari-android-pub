#!/usr/bin/env python3
"""حارس: كل مسار في `Routes.open` لازم يكون في قايمة الدخان.

٢٠٢٦/١٢/٢٠ — `TilawaFragment` و`TadabburFragment` و٢٣ بند قرآن كانوا مسجّلين في
`open` ومش في `tools/verify/routes-all-*.txt`، فجولة المسارات كانت بتقول «كله تمام»
وهي مكانتش بتفتح الشاشات دي أصلًا. الفحص اللي بيسكت عن مسار = فحص بيكذب.
"""
import glob
import re
import sys

ROUTES = 'app/src/main/java/com/daftari/app/ui/doors/Routes.kt'
ids = set(re.findall(r'"([A-Za-z0-9_]+)"\s*->', open(ROUTES, encoding='utf-8').read()))
listed = set()
for f in glob.glob('tools/verify/routes-all-*.txt'):
    for line in open(f, encoding='utf-8'):
        line = line.strip()
        if line and not line.startswith('#'):
            listed.add(line)
missing = sorted(i for i in ids if i not in listed)
print('ROUTE_COVERAGE ids_in_open=%d smoke_listed=%d missing=%d' % (len(ids), len(listed), len(missing)))
if missing:
    print('ROUTE_COVERAGE_MISSING ' + ' '.join(missing))
    sys.exit(1)
print('ROUTE_COVERAGE=OK')
