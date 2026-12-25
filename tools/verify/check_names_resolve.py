#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: كل استدعاء `B4.x(` له دالة، وكل `R.color.y` له لون معرّف.

٢٥ ديسمبر ٢٠٢٦ — **السبب.** إعادة تسمية توكن غيّرت ٢٨٤ استدعاء لـ`B4.accentInk(` من غير ما
الدالة نفسها تتولد، و`preflight` طلع أخضر لأن كل حراسه بتقيس **أنماط نص**، مش **أسماء موجودة**.
الحارس ده بيقفل الفجوة: الاسم اللي بيتنادى ومش موجود = أحمر، واللون اللي بيتقرأ ومش معرّف = أحمر.

الاستخدام: python3 tools/verify/check_names_resolve.py [--root DIR] [--selftest]
"""
import os
import re
import sys

SRC = 'app/src/main/java'
RES = 'app/src/main/res'

CALL_RE = re.compile(r'\bB4\.([a-zA-Z_][A-Za-z0-9_]*)\s*\(')
FUN_RE = re.compile(r'\bfun\s+([a-zA-Z_][A-Za-z0-9_]*)\s*\(')
COLOR_REF_RE = re.compile(r'\bR\.color\.([a-zA-Z_][A-Za-z0-9_]*)')
COLOR_DEF_RE = re.compile(r'<color\s+name="([a-zA-Z_][A-Za-z0-9_]*)"')
XML_REF_RE = re.compile(r'@color/([a-zA-Z_][A-Za-z0-9_]*)')


def kt_files(root):
    for dp, _d, fs in os.walk(os.path.join(root, SRC)):
        for f in fs:
            if f.endswith('.kt'):
                yield os.path.join(dp, f)


# ٢٥ ديسمبر ٢٠٢٦ — **أسماء تقاعدت.** `B4.accentInk` اتعملت من `gold`، والاستدعاءات اللي
# جوّه `B4Kit` نفسه بتنادي `gold(c)` عارية (مش `B4.gold(`)، فحارس `B4.x(` مش شايفها.
# الـcompiler شافها: `Unresolved reference: gold` — والبناء وقع بعد ما كل الحوارس قالت أخضر.
# القاعدة: الاسم المتقاعد ممنوع يظهر كاستدعاء في أي مكان، عارياً أو مؤهّلاً.
RETIRED = ['gold_text', 'emerald_ink', 'emeraldInk']
RETIRED_CALL = re.compile(r'(?<![A-Za-z0-9_.])(?:gold|B4\.gold)\s*\(')


def check_retired(root):
    bad = 0
    for p in kt_files(root):
        src = open(p, encoding='utf-8', errors='replace').read()
        clean = re.sub(r'//[^\n]*', '', src)
        clean = re.sub(r'/\*.*?\*/', '', clean, flags=re.S)
        for name in RETIRED:
            if name in clean:
                line = clean.count('\n', 0, clean.index(name)) + 1
                print('FAIL RETIRED_NAME %s name=%s' % (os.path.relpath(p, root), name))
                bad += 1
        for m in RETIRED_CALL.finditer(clean):
            line = clean.count('\n', 0, m.start()) + 1
            print('FAIL RETIRED_CALL %s:%d %s' % (os.path.relpath(p, root), line, m.group(0).strip()))
            bad += 1
    print('RETIRED_NAMES hits=%d' % bad)
    return bad


def main(root):
    # ١) دوال B4
    b4kit = os.path.join(root, SRC, 'com/daftari/app/build/blk4/B4Kit.kt')
    if not os.path.exists(b4kit):
        print('FAIL B4KIT_MISSING path=%s' % b4kit)
        return 1
    declared = set()
    for line in open(b4kit, encoding='utf-8'):
        m = FUN_RE.search(line)
        if m:
            declared.add(m.group(1))

    calls = {}
    for p in kt_files(root):
        src = open(p, encoding='utf-8', errors='replace').read()
        for m in CALL_RE.finditer(src):
            calls.setdefault(m.group(1), []).append(p)

    missing = {k: v for k, v in calls.items() if k not in declared}
    print('B4_CALLS names=%d sites=%d declared=%d missing=%d'
          % (len(calls), sum(len(v) for v in calls.values()), len(declared), len(missing)))
    bad = 0
    for name in sorted(missing):
        print('FAIL B4_CALL_UNDECLARED name=%s sites=%d first=%s'
              % (name, len(missing[name]), os.path.relpath(missing[name][0], root)))
        bad += 1

    # ٢) ألوان
    colors = set()
    res_dir = os.path.join(root, RES)
    for dp, _d, fs in os.walk(res_dir):
        for f in fs:
            if not f.endswith('.xml'):
                continue
            src = open(os.path.join(dp, f), encoding='utf-8', errors='replace').read()
            colors.update(COLOR_DEF_RE.findall(src))

    refs = {}
    for p in kt_files(root):
        src = open(p, encoding='utf-8', errors='replace').read()
        for m in COLOR_REF_RE.finditer(src):
            refs.setdefault(m.group(1), []).append(p)
    for dp, _d, fs in os.walk(res_dir):
        for f in fs:
            if not f.endswith('.xml'):
                continue
            if dp.rstrip(os.sep).endswith(os.sep + 'raw'):
                continue
            p = os.path.join(dp, f)
            src = open(p, encoding='utf-8', errors='replace').read()
            for m in XML_REF_RE.finditer(src):
                # نمط `@color/asr_*` للاحتفاظ في keep.xml مش مرجع لون
                if src[m.end():m.end() + 1] == '*':
                    continue
                refs.setdefault(m.group(1), []).append(p)

    missing_colors = {k: v for k, v in refs.items() if k not in colors}
    print('COLOR_REFS names=%d sites=%d defined=%d missing=%d'
          % (len(refs), sum(len(v) for v in refs.values()), len(colors), len(missing_colors)))
    for name in sorted(missing_colors):
        print('FAIL COLOR_UNDEFINED name=%s sites=%d first=%s'
              % (name, len(missing_colors[name]), os.path.relpath(missing_colors[name][0], root)))
        bad += 1

    bad += check_retired(root)
    print('NAMES_RESOLVE=%s' % ('OK' if bad == 0 else 'FAIL'))
    return 0 if bad == 0 else 2


if __name__ == '__main__':
    r = '.'
    if '--root' in sys.argv:
        r = sys.argv[sys.argv.index('--root') + 1]
    sys.exit(main(r))
