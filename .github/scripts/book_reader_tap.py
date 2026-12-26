#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""يلاقي مركز عنصر في شجرة `uiautomator` بالاسم، ويطبع إحداثياته للضغط.

    book_reader_tap.py <ملف الشجرة> <نص>

المطابقة: النص أو `content-desc` **فيه** النص المطلوب. بيرجّع أول عنصر قابل للضغط
(أو أول عنصر مطابق لو مفيش قابل للضغط)، ومركزه = منتصف حدوده.

مخرجاته: `x y` · وكود الخروج 1 لو مش لاقي.
"""
import re
import sys
import xml.etree.ElementTree as ET

BOUNDS = re.compile(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]')


def main():
    if len(sys.argv) < 3:
        return 2
    path, needle = sys.argv[1], sys.argv[2]
    try:
        root = ET.parse(path).getroot()
    except Exception:
        return 1
    first = None
    for x in root.iter('node'):
        hay = (x.get('text') or '') + ' ' + (x.get('content-desc') or '')
        if needle not in hay:
            continue
        m = BOUNDS.match(x.get('bounds') or '')
        if not m:
            continue
        x1, y1, x2, y2 = (int(v) for v in m.groups())
        if x2 <= x1 or y2 <= y1:
            continue
        cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
        if x.get('clickable') == 'true':
            print('%d %d' % (cx, cy))
            return 0
        if first is None:
            first = (cx, cy)
    if first:
        print('%d %d' % first)
        return 0
    return 1


if __name__ == '__main__':
    sys.exit(main())
