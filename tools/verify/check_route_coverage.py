#!/usr/bin/env python3
"""حارس: كل مسار في `Routes.open` لازم يكون في قايمة الدخان.

٢٠٢٦/١٢/٢٠ — `TilawaFragment` و`TadabburFragment` و٢٣ بند قرآن كانوا مسجّلين في
`open` ومش في `tools/verify/routes-all-*.txt`، فجولة المسارات كانت بتقول «كله تمام»
وهي مكانتش بتفتح الشاشات دي أصلًا. الفحص اللي بيسكت عن مسار = فحص بيكذب.
"""
import glob
import json
import os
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

# ٢٤ ديسمبر ٢٠٢٦ — الاتجاه التاني كان أعمى: قايمة الدخان فيها ٣٨ مدخل `Lib:` مش في
# `Routes.open` أصلًا، والتمانعة الفاضية اللي المستخدم شافها كلهم من العيلة دي.
# القاعدة: أي مدخل مش في `Routes.open` لازم يكون عيلة معلنة بسبب مكتوب.
FAMILIES = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'routes-smoke-families.json')
extra = sorted(i for i in listed if i not in ids)
families = {}
if os.path.isfile(FAMILIES):
    try:
        families = json.load(open(FAMILIES, encoding='utf-8')).get('families', {})
    except Exception as e:
        print('ROUTE_COVERAGE FAIL — ملف العائلات مش JSON صالح: %s' % e)
        sys.exit(1)
undeclared = []
for e in extra:
    hit = None
    for pref in families:
        if e.startswith(pref):
            hit = pref
            break
    if hit is None or not str(families[hit].get('reason', '')).strip():
        undeclared.append(e)
print('ROUTE_COVERAGE_EXTRA smoke_entries_not_in_Routes=%d families=%d undeclared=%d'
      % (len(extra), len(families), len(undeclared)))
for pref, v in families.items():
    n = sum(1 for e in extra if e.startswith(pref))
    print('  FAMILY %-10s %3d — %s' % (pref, n, str(v.get('reason', ''))[:70]))
if undeclared:
    print('ROUTE_COVERAGE_UNDECLARED ' + ' '.join(undeclared[:20]))
if missing or undeclared:
    sys.exit(1)
print('ROUTE_COVERAGE=OK')
