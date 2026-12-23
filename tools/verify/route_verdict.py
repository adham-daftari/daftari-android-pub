#!/usr/bin/env python3
"""حكم مسار واحد من دليلين: شجرة الواجهة (xml) ولوج الشاشة.

٢٣ ديسمبر ٢٠٢٦ — **السبب: الهارنس حكم `EMPTY` على `MoslayHomeFragment` وهي مليانة
٨ نصوص ظاهرة، لأن ملف الـ`.xml` مش موجود أصلًا والـ`dump` فشل.** يعني غياب الدليل
اتقري كدليل على الفراغ — وأي مسار الـdump بتاعه يفشل كان هيتكتب `empty` في الـCSV
اللي بيروح للمستخدم على إنه «الشاشة دي فاضية».

القاعدة (قرار الوالد):
- **مفيش دليل → `error` + السبب.** غياب الـ`xml` = `error`، مش `empty`.
- **`empty` بس** لما الـ`xml` موجود وفيه **صفر عُقد نص**.
- **لوج ٠ سطر مش دليل** على إن الشاشة فاضية → `error`.

الاستخدام: `route_verdict.py <xml> <log>` → سطر واحد: `STATUS<TAB>NOTE`
"""
import os, re, sys


def texts(xml_path):
    s = open(xml_path, encoding='utf-8', errors='replace').read()
    return [t.strip() for t in re.findall(r'text="([^"]*)"', s) if t.strip()]


def verdict(xml_path, log_path):
    if not os.path.isfile(xml_path) or os.path.getsize(xml_path) == 0:
        return 'error', 'DUMP_FAIL — ملف شجرة الواجهة مش موجود (مفيش دليل)'
    log_lines = 0
    if os.path.isfile(log_path):
        log_lines = sum(1 for _ in open(log_path, encoding='utf-8', errors='replace'))
    ts = texts(xml_path)
    if ts:
        return 'ok', 'TEXTS=[' + ' | '.join(ts[:10]) + ']'
    if log_lines == 0:
        return 'error', 'EMPTY_NOEVIDENCE — الشجرة بصفر نصوص واللوج ٠ سطر (مفيش دليل كافي)'
    return 'empty', 'EMPTY — الشجرة موجودة وصفر عُقد نص · log_lines=%d' % log_lines


if __name__ == '__main__':
    if len(sys.argv) < 2:
        print('error\tNO_ARGS — لازم مسار الـxml')
        sys.exit(2)
    st, note = verdict(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else '')
    print(st + '\t' + note)
