#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""بوابة: ممنوع TODO( في أي نص ظاهر للمستخدم.

  python3 tools/verify/todo-visible-check.py [--root .]

القاعدة: أي `TODO(` جوه سترنج حرفي ("…" أو \"\"\"…\"\"\") في app/src/main = فشل.
تعليقات المطوّرين (// · /* */ · KDoc) مسموحة — مش بتوصل للمستخدم.
الفحص الغائب = فشل: لو مجلد المصادر مش موجود، السكربت بيرجّع 2 مش 0.
"""
import argparse, re, sys
from pathlib import Path

BLOCK = re.compile(r'/\*.*?\*/', re.S)
LINE_COMMENT = re.compile(r'//[^\n]*')
LIT = re.compile(r'"""(?:.|\n)*?"""|"(?:[^"\\\n]|\\.)*"')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--root', default='.')
    a = ap.parse_args()
    root = Path(a.root)
    src = root / 'app' / 'src' / 'main'
    if not src.is_dir():
        print('بوابة TODO: مش لاقي app/src/main تحت %s — الفحص الغائب فشل مش نجاح.' % root)
        return 2
    files = sorted(src.rglob('*.kt'))
    if not files:
        print('بوابة TODO: مفيش ملفات .kt تحت %s — الفحص الغائب فشل.' % src)
        return 2
    bad = []
    for p in files:
        text = BLOCK.sub(lambda m: '\n' * m.group(0).count('\n'), p.read_text(encoding='utf-8', errors='replace'))
        text = LINE_COMMENT.sub('', text)
        for i, line in enumerate(text.split('\n'), 1):
            for m in LIT.finditer(line):
                if 'TODO(' in m.group(0):
                    bad.append('%s:%d  %s' % (p.relative_to(root).as_posix(), i, m.group(0)[:80]))
    if bad:
        print('بوابة TODO: %d نص ظاهر فيه TODO( — التطبيق بيعرض علامة مطوّر للمستخدم:' % len(bad))
        for b in bad:
            print('  ' + b)
        return 1
    print('بوابة TODO: سليم — صفر TODO( في نص ظاهر (%d ملف مفحوص).' % len(files))
    return 0


if __name__ == '__main__':
    sys.exit(main())
