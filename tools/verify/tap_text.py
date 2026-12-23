#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""يطبع مركز أول عنصر نصّه مطابق (أو بيبدأ بـ) في ملف شجرة واجهة، عشان `adb shell input tap`.

ليه: التحقق على جهاز لـ`DhikrNightMushaf` محتاج **يدوس** على شريحة الجزء وبعدين
زر «افتح المصحف»، مش بس يفتح الشاشة. الشاشة نفسها بتتقاس من الشجرة، والدوس محتاج
إحداثيات من نفس الشجرة — مش من تقدير.

    python3 tools/verify/tap_text.py dump.xml "2"        # يطبع "x y"
    python3 tools/verify/tap_text.py dump.xml "افتح المصحف" --prefix
خروج 1 = مش موجود (مش مركز 0 0).
"""
import re
import sys
import xml.etree.ElementTree as ET


def find(path, needle, prefix=False):
    tree = ET.parse(path)
    for node in tree.iter('node'):
        text = node.get('text') or ''
        desc = node.get('content-desc') or ''
        hit = (text.startswith(needle) if prefix else text == needle) or (desc.startswith(needle) if prefix else desc == needle)
        if not hit:
            continue
        b = node.get('bounds') or ''
        m = re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
        if not m:
            continue
        x1, y1, x2, y2 = map(int, m.groups())
        if x2 <= x1 or y2 <= y1:
            continue
        return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def main(argv):
    if not argv:
        print('usage: tap_text.py dump.xml text [--prefix]')
        return 2
    hit = find(argv[0], argv[1], prefix='--prefix' in argv[2:])
    if not hit:
        return 1
    print('%d %d' % hit)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
