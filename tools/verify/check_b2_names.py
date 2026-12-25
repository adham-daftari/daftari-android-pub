#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""`B2.<اسم>` لازم يكون معرّف في `B2` — حارس ضد كسر بناء كلّف جلستين.

٢٥ ديسمبر ٢٠٢٦ — مرتين في ليلة واحدة، تحويل جماعي استخدم اسم على `B2` مش موجود:
`onDark` (١٥ موضع، لأن `B2.section` مكانش بيقبله) و`INK2` (`B2` فيه aliases
خاصة بيه: `BG · CARD · GOLD · SUB`، ومفيهوش `INK2`). الاتنين مسكتهم البوابة في
CI بعد دفع، وكل واحدة كلّفت بناء كامل. الفحص ده بيقرا نفس الحاجة من الشجرة
في أقل من ثانية.

القاعدة: أي `B2.<اسم>` في الكود لازم يطابق `@JvmField var <اسم>` أو `fun <اسم>`
جوّه `object B2`. `preflight` بيشغّله، فهو بيوقف قبل الدفع مش بعده.
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC = os.path.join(ROOT, 'app', 'src', 'main', 'java')
B2 = os.path.join(SRC, 'com', 'daftari', 'app', 'blk2', 'B2.kt')


def declared():
    s = open(B2, encoding='utf-8').read()
    names = set(re.findall(r'@JvmField\s+var\s+(\w+)', s))
    names |= set(re.findall(r'\bfun\s+(\w+)\s*\(', s))
    names |= set(re.findall(r'@JvmField\s+val\s+(\w+)', s))
    # `B2.Ornament(ctx, 44)` = كلاس جوّه B2 — عضو صحيح زي أي var
    names |= set(re.findall(r'\bclass\s+(\w+)', s))
    names |= set(re.findall(r'\bobject\s+(\w+)', s))
    return names


def main():
    if not os.path.exists(B2):
        print('B2_NAMES=SKIP — مفيش B2.kt')
        return 0
    have = declared()
    missing = {}
    for p in glob.glob(os.path.join(SRC, '**', '*.kt'), recursive=True):
        for i, line in enumerate(open(p, encoding='utf-8'), 1):
            for m in re.finditer(r'\bB2\.(\w+)', line):
                n = m.group(1)
                if n not in have:
                    missing.setdefault(n, []).append('%s:%d' % (os.path.relpath(p, ROOT), i))
    # ٢٥ ديسمبر ٢٠٢٦ — جوّه B2.kt المرجع بيكون عريان (INK2 مش B2.INK2)، وكسر البناء
    # بيحصل هناك. فبنفحص كل ثابت بأحرف كبيرة مستخدم جوّه الملف، مش متعرّف فيه، ومش
    # جاي بعد نقطة (يعني مش Color.WHITE).
    body = open(B2, encoding='utf-8').read()
    body = re.sub(r'/\*.*?\*/', '', body, flags=re.S)
    body = re.sub(r'//[^\n]*', '', body)
    ALLOW = {'JvmField', 'ColorInt', 'R', 'TODO', 'PI', 'MAX_VALUE'}
    for m in re.finditer(r'(?<![.\w])([A-Z][A-Z0-9_]{1,})(?![\w(])', body):
        n = m.group(1)
        if n in have or n in ALLOW:
            continue
        line = body.count('\n', 0, m.start()) + 1
        missing.setdefault(n, []).append('blk2/B2.kt:%d' % line)
    if missing:
        for n, where in sorted(missing.items()):
            print('B2_NAME_MISSING %-22s %d موضع — أولها %s' % (n, len(where), where[0]))
        print('B2_NAMES_RESULT=FAIL — %d اسم على B2 مش معرّف' % len(missing))
        return 1
    print('B2_NAMES_RESULT=OK — كل B2.<اسم> معرّف في B2 (%d اسم)' % len(have))
    return 0


if __name__ == '__main__':
    sys.exit(main())
