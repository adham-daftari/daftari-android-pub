#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس «النسبة المقلوبة» — **تحذير، مش فشل**.

٢٤ ديسمبر ٢٠٢٦ — المراجع البصري شاف على الرئيسية «صلوات اليوم 5 / 0»: بسط أكبر من
المقام، وأول حاجة كل مستخدم بيشوفها. **الكود مكانش غلط** — بيبني «٠ / ٥» صح — بس
الفقرة عربية، وbidi بيعيد ترتيب **مجموعتَي الأرقام**، فالترتيب بيقلب.

الحل: عزل النسبة بـ`U+2066` (LRI) … `U+2069` (PDI) عشان تفضل بترتيبها.

**ليه تحذير مش فشل:** ١٤ موضع في الشجرة بيبنوا «N / M» — بعضهم تاريخ «يوم / شهر / سنة»،
وبعضهم مرجع كتاب «مجلد / صفحة». مش كلهم بيقلبوا، وبعضهم مش رقمين أصلًا. حارس بيفشل على
الكل هيخلّي الناس تشيله أو تستثنيه بالجملة، وده أسوأ من مفيش حارس. **التحذير بيحط القايمة
قُدّام اللي بعده ويخلّيه يقرر — والساكت بيسيب العيب.**

    python3 tools/verify/bidi_ratio.py app/src/main/java
    python3 tools/verify/bidi_ratio.py --selftest
    python3 tools/verify/bidi_ratio.py app/src/main/java --strict   # يبقى فشل

الخروج: 0 دايمًا إلا مع `--strict` وفيه صفوف.
"""
import glob
import os
import re
import sys

# السطر فيه « / » حرفيًا، ومفيهوش عزل، وفيه رقمين على الأقل حوله.
SLASH = re.compile(r'"\s*/\s*"')
# ٢٤ ديسمبر ٢٠٢٦ — `.toString()` و`offset`/`total` ونظايرهم: قارئ الكتاب كان بيبني
# «offset.toString() + " / " + total.toString()» وطلع «117 / 40» في اللقطة، والحارس
# عدّاه لأن مفيش رقم حرفي في السطر. العلامة دي بتوسّعه للحالة اللي فاتته فعلًا.
DIGITISH = re.compile(r'(\d|\$\{|U\.digits|\.n\(|PK\.n|DK\.n|Ar\.n|\.toString\(\)|\boffset\b|\btotal\b|\bpos\b|\bcount\b)')
ISOLATED = ('\u2066', '\u2069', '\\u2066', '\\u2069')

# سطور مش نِسَب: تواريخ وتحقّقات داخلية
SKIP_HINTS = ('// digits-ok', 'Regex(', 'split(', 'yyyy', 'MM', 'SimpleDateFormat',
              'http', 'citeD', '.joinToString(" / ")', 'log', 'Log.', 'assert')


def scan(root):
    rows = []
    for path in sorted(glob.glob(os.path.join(root, '**', '*.kt'), recursive=True)):
        try:
            lines = open(path, encoding='utf-8').read().splitlines()
        except Exception:
            continue
        for i, line in enumerate(lines, 1):
            if '/' not in line:
                continue
            if any(h in line for h in SKIP_HINTS):
                continue
            if any(k in line for k in ISOLATED):
                continue
            for m in SLASH.finditer(line):
                before, after = line[:m.start()], line[m.end():]
                # نسبة حقيقية: دلالة رقم على **جنبي** الفاصل. القسمة الحسابية
                # (`(x / 60)`) بتفشل هنا لأن جنبها أقواس مش نص.
                if not DIGITISH.search(before[-70:]) or not DIGITISH.search(after[:70]):
                    continue
                rows.append((os.path.relpath(path, root), i, line.strip()[:90]))
                break
    return rows


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    open(os.path.join(d, 'Bad.kt'), 'w', encoding='utf-8').write(
        'fun f() = "صلوات اليوم " + U.digits("0") + " / " + U.digits("5")\n')
    open(os.path.join(d, 'Good.kt'), 'w', encoding='utf-8').write(
        'fun f() = "\u2066" + U.digits("0") + " / " + U.digits("5") + "\u2069"\n')
    open(os.path.join(d, 'Date.kt'), 'w', encoding='utf-8').write(
        'fun f() = n(d.dayOfMonth) + " / " + n(d.monthValue) + " / " + n(d.year)\n')
    got = [r[0] for r in scan(d)]
    ok = 'Bad.kt' in got and 'Good.kt' not in got
    print('BIDI_RATIO_SELFTEST=%s (اتلقّى %s)' % ('OK' if ok else 'FAIL', ' · '.join(got) or 'مفيش'))
    return 0 if ok else 1


def main(argv):
    if '--selftest' in argv:
        return selftest()
    strict = '--strict' in argv
    args = [a for a in argv[1:] if not a.startswith('--')]
    root = args[0] if args else 'app/src/main/java'
    rows = scan(root)
    print('BIDI_RATIO warnings=%d' % len(rows))
    for rel, line, lit in rows:
        print('  BIDI_RATIO %-46s :%-5d %s' % (rel, line, lit))
    if rows:
        print('  → العزل: "\\u2066" + النسبة + "\\u2069". ده تحذير: قيس اللقطة قبل ما تعدّل.')
    return 1 if (strict and rows) else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
