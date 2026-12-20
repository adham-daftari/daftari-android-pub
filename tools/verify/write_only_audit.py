#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""مفتاح بيتكتب ومحدش بيقراه — العيب اللي المستخدم بيحسه ومش بيشوفه.

    python3 tools/verify/write_only_audit.py [--root .] [--selftest]

ليه الأداة دي: «بيتحفظ» لوحدها مش دليل. لو الشاشة كتبت المفتاح ومفيش سطر في
الشجرة بيقراه، فالمستخدم دوس ومفيش نتيجة ظهرت — لا على الشاشة دي ولا على غيرها.

الطريقة:
  ١. جدول رموز: كل `val NAME = "نص"` و`const val NAME = "نص"` في الشجرة.
  ٢. كل نداء كتابة (`SA.set*` · `put*` · `S.store`) بيتحوّل لمفتاح: حرفي، أو
     اسم ثابت بيتحل من الجدول (`SA.setList(c, SysAHome.KEY_ORDER, l)` → `"..."`).
  ٣. المفتاح يتحسب مقروء لو: نفس الحرف مقروء، أو أي مفتاح مقروء **يبدأ** بيه
     (كتابة بادئة + مُعرِّف)، أو هو بيبدأ ببادئة مقروءة (`"ph_on_$id"`).
  ٤. الثوابت اللي مش لاقيينها في الجدول بتتسجّل في تقرير منفصل — مش عيب، بس
     معناها إن الأداة مش شايفة المفتاح.

خروج 0 = كل مفتاح مكتوب بيتقري · 1 = فيه مفتاح بيتكتب ومحدش بيقراه · 2 = مفيش شجرة.
"""
import argparse
import glob
import io
import os
import re
import sys

SRC = 'app/src/main/java'
CONST = re.compile(r'(?:const\s+)?val\s+([A-Za-z_]\w*)\s*(?::\s*String\s*)?=\s*"([^"]*)"')

# (نمط، مجموعة المفتاح، هل المفتاح ممكن يكون اسم ثابت)
WRITE = [
    (r'SA\.set[A-Za-z]*\([^,\n]{1,40},\s*"([^"]+)"', 1, False),
    (r'SA\.set[A-Za-z]*\([^,\n]{1,40},\s*([A-Za-z_][\w.]*)\s*[,)]', 1, True),
    (r'[Pp]refs\((?:[^()]|\([^()]*\))*\)\s*\.\s*put[A-Za-z]*\(\s*"([^"]+)"', 1, False),
    (r'\b(?:p|pr|sp|prefs)\s*\.\s*put[A-Za-z]*\(\s*"([^"]+)"', 1, False),
    (r'S\.store\([^,]{1,40},\s*"([^"]+)"', 1, False),
    (r'S\.store\([^,]{1,40},\s*([A-Za-z_][\w.]*)\s*[,)]', 1, True),
]
READ = [
    (r'SA\.(?:s|i|b|list|d)\([^,\n]{1,40},\s*"([^"]+)"', 1, False),
    (r'SA\.(?:s|i|b|list|d)\([^,\n]{1,40},\s*([A-Za-z_][\w.]*)\s*[,)]', 1, True),
    (r'[Pp]refs\((?:[^()]|\([^()]*\))*\)\s*\.\s*get[A-Za-z]*\(\s*"([^"]+)"', 1, False),
    (r'\b(?:p|pr|sp|prefs)\s*\.\s*get[A-Za-z]*\(\s*"([^"]+)"', 1, False),
    (r'S\.store\([^,]{1,40},\s*"([^"]+)"', 1, False),
    (r'S\.store\([^,]{1,40},\s*([A-Za-z_][\w.]*)\s*[,)]', 1, True),
]


def read(p):
    with io.open(p, encoding='utf-8', errors='replace') as f:
        return f.read()


def symbols(files):
    table = {}
    for f in files:
        for m in CONST.finditer(read(f)):
            table.setdefault(m.group(1), set()).add(m.group(2))
    return table


def keys_in(src, pats, table, unknown):
    out = set()
    for pat, g, maybe_const in pats:
        for m in re.finditer(pat, src):
            raw = m.group(g)
            if not maybe_const or raw.startswith('"'):
                out.add(raw)
                continue
            name = raw.split('.')[-1]
            vals = table.get(name)
            if vals:
                out |= vals
            else:
                unknown.add(name)
    return out


def scan(root):
    base = os.path.join(root, SRC)
    files = glob.glob(os.path.join(base, '**', '*.kt'), recursive=True)
    if not files:
        return None
    table = symbols(files)
    writes, reads, unknown_w = {}, set(), set()
    for f in files:
        src = read(f)
        for k in keys_in(src, WRITE, table, unknown_w):
            writes.setdefault(k, set()).add(os.path.relpath(f, base))
        reads |= keys_in(src, READ, table, set())
    orphans = []
    for k, where in sorted(writes.items()):
        if not k:
            continue
        if k in reads or any(r.startswith(k) for r in reads):
            continue
        if any(k.startswith(r) for r in reads if len(r) >= 3):
            continue
        for f in sorted(where):
            orphans.append((f, k))
    return orphans, len(writes), len(reads), sorted(unknown_w)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--root', default=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args()
    if a.selftest:
        import shutil, tempfile
        tmp = tempfile.mkdtemp(prefix='wo-')
        try:
            d = os.path.join(tmp, SRC, 'x')
            os.makedirs(d)
            io.open(os.path.join(d, 'A.kt'), 'w', encoding='utf-8').write(
                'object A {\n'
                '    const val KEY = "orphan_key"\n'
                '    fun f(c: android.content.Context) { SA.setI(c, "orphan_lit", 1) }\n'
                '    fun g(c: android.content.Context) { SA.setList(c, KEY, listOf("x")) }\n'
                '}\n')
            r = scan(tmp)
            if not r or not r[0]:
                print('SELFTEST FAIL: مفاتيح بلا قارئ عدّت')
                return 1
            got = {k for _, k in r[0]}
            if got != {'orphan_lit', 'orphan_key'}:
                print('SELFTEST FAIL: اللي اتلقط %s' % sorted(got))
                return 1
            io.open(os.path.join(d, 'B.kt'), 'w', encoding='utf-8').write(
                'object B {\n'
                '    fun h(c: android.content.Context) = SA.i(c, "orphan_lit", 0)\n'
                '    fun i(c: android.content.Context) = SA.list(c, A.KEY)\n'
                '}\n')
            r2 = scan(tmp)
            if r2 and r2[0]:
                print('SELFTEST FAIL: مفاتيح مقروءة اتعلّم عليها %s' % r2[0])
                return 1
            print('SELFTEST OK: الحرفي والثابت الاتنين اتلقطوا، ولما اتقروا عدّوا')
            return 0
        finally:
            shutil.rmtree(tmp, ignore_errors=True)
    r = scan(a.root)
    if not r:
        print('UNKNOWN: مفيش شجرة تحت %s' % a.root)
        return 2
    orphans, nw, nr, unknown = r
    print('root: %s · مفاتيح مكتوبة: %d · مقروءة: %d · بلا قارئ: %d · ثوابت مش محلولة: %d'
          % (a.root, nw, nr, len(orphans), len(unknown)))
    for f, k in orphans:
        print('  ORPHAN  %s  %s' % (f, k))
    if unknown:
        print('  unresolved: ' + ', '.join(unknown[:20]))
    return 0 if not orphans else 1


if __name__ == '__main__':
    sys.exit(main())
