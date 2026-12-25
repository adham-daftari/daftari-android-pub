#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""بيتحقق إن الشجرة فيها اللون المعلن (`textColor`) ولا لأ.

٢٥ ديسمبر ٢٠٢٦ — طلب الوالد: الحكم على الحركات (التشكيل) لازم يكون على **اللون المعلن**
من الـView، مش على بكسل مضادّ للحواف. الهارنس بقى يشغّل `debug_view_attributes=1` قبل
الـdump. الحارس ده بيقول بصراحة: ظهرت الخاصية ولا لأ، وفي كام شاشة.

لو ما ظهرتش، الحكم على الحركات بيرجع للبكسل — **وده بيبان في التقرير مش بيتخبّى**.

الاستخدام: python3 tools/verify/check_dump_colors.py DIR [DIR...]
"""
import glob
import os
import re
import sys

ATTR = re.compile(r'textColor="([^"]+)"')


def scan(dirs):
    total = 0
    with_color = 0
    per_dir = {}
    for d in dirs:
        n = 0
        c = 0
        for p in glob.glob(os.path.join(d, '*.xml')):
            n += 1
            try:
                s = open(p, encoding='utf-8', errors='replace').read()
            except Exception:
                continue
            if ATTR.search(s):
                c += 1
        per_dir[d] = (n, c)
        total += n
        with_color += c
    for d, (n, c) in sorted(per_dir.items()):
        print('DUMP_COLORS %-40s files=%d with_textColor=%d' % (os.path.basename(d.rstrip('/')), n, c))
    print('DUMP_COLORS_TOTAL files=%d with_textColor=%d' % (total, with_color))
    if total and with_color == 0:
        print('DUMP_COLORS=ABSENT — الشجرة مفيهاش textColor؛ الحكم على الحركات بالبكسل (مش معلن)')
        return 1
    print('DUMP_COLORS=PRESENT')
    return 0


if __name__ == '__main__':
    dirs = [a for a in sys.argv[1:] if not a.startswith('--')]
    if not dirs:
        print('usage: check_dump_colors.py DIR [DIR...]')
        sys.exit(1)
    sys.exit(scan(dirs))
