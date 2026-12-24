#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس توازن الأقواس في كود Kotlin — اللي بيقوله الكومبايلر، بس من غير gradle.

٢٤ ديسمبر ٢٠٢٦ — **كسرت البناء مرتين في ساعة.** أول مرة تعديل جراحي على
`TabInset.kt` ساب قوسين زيادة في آخر الملف، والتانية مرجع `com.daftari.app.Util.U`
والـobject اسمه `com.daftari.app.U`. و`preflight.sh` قال **أخضر** في الحالتين،
لأنه بيشتغل من غير gradle. يعني الحارس اللي المفروض يمنع دورة CI ضايعة **فوّت
الاتنين**، والكشف جه من الـCI بعد ~١٠ دقايق.

الأقواس مش كل حاجة، بس هي أرخص حارس بيمسك أشهر غلطة في التعديل الجراحي:
قوس زيادة أو ناقص بعد `str.replace`. العدّ بيتشال منه التعليقات والنصوص، عشان
`{` جوه نص عربي أو تعليق ما يتحسبش.

    python3 tools/verify/kotlin_balance.py app/src/main/java
    python3 tools/verify/kotlin_balance.py --selftest
"""
import glob
import os
import sys
import tempfile


def strip_code(src):
    """الكود من غير تعليقات ولا نصوص — الأقواس جوه النصوص مش كود."""
    out, i, n = [], 0, len(src)
    while i < n:
        c = src[i]
        if c == '/' and i + 1 < n and src[i + 1] == '/':
            while i < n and src[i] != '\n':
                i += 1
        elif c == '/' and i + 1 < n and src[i + 1] == '*':
            i += 2
            while i + 1 < n and not (src[i] == '*' and src[i + 1] == '/'):
                i += 1
            i += 2
        elif src.startswith('"""', i):
            # نص خام: ممكن يكون فيه أقواس وكود كامل — بيتشال كله.
            i += 3
            while i < n and not src.startswith('"""', i):
                i += 1
            i += 3
        elif c == '"':
            i += 1
            while i < n:
                if src[i] == '\\':
                    i += 2
                    continue
                if src[i] == '"':
                    i += 1
                    break
                i += 1
        elif c == "'":
            # حرف واحد: `'{'` مش قوس كود.
            i += 1
            while i < n:
                if src[i] == '\\':
                    i += 2
                    continue
                if src[i] == "'":
                    i += 1
                    break
                i += 1
        else:
            out.append(c)
            i += 1
    return ''.join(out)


def check_file(path):
    """(فرق الأقواس المعقوفة، فرق الأقواس) — الصفر يعني متوازن."""
    try:
        src = open(path, encoding='utf-8').read()
    except Exception:
        return None
    t = strip_code(src)
    return (t.count('{') - t.count('}'), t.count('(') - t.count(')'))


def scan(root):
    bad = []
    for f in glob.glob(os.path.join(root, '**', '*.kt'), recursive=True):
        r = check_file(f)
        if r is None:
            continue
        if r != (0, 0):
            bad.append((f, r))
    return bad


def selftest():
    d = tempfile.mkdtemp()
    good = os.path.join(d, 'Good.kt')
    open(good, 'w', encoding='utf-8').write(
        'package x\nobject A {\n  fun f(v: Int) {\n    // { في تعليق\n    val s = "} نص" \n  }\n}\n')
    broken = os.path.join(d, 'Broken.kt')
    open(broken, 'w', encoding='utf-8').write(
        'package x\nobject A {\n  fun f() { }\n}\n    }\n}\n')
    ok = check_file(good) == (0, 0) and check_file(broken) != (0, 0)
    print('KOTLIN_BALANCE_SELFTEST=%s (سليم=%s · مكسور=%s)'
          % ('OK' if ok else 'FAIL', check_file(good), check_file(broken)))
    return 0 if ok else 1


def main(argv):
    if '--selftest' in argv:
        return selftest()
    root = argv[0] if argv and not argv[0].startswith('--') else 'app/src/main/java'
    bad = scan(root)
    print('KOTLIN_BALANCE files=%d unbalanced=%d'
          % (len(glob.glob(os.path.join(root, '**', '*.kt'), recursive=True)), len(bad)))
    for f, r in bad[:20]:
        print('  KOTLIN_BALANCE_BAD %-60s braces=%+d parens=%+d' % (f, r[0], r[1]))
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
