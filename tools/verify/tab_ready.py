#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""هل التاب النشط مرسوم فعلًا في اللقطة؟

٢٧ ديسمبر ٢٠٢٦ — السبب: لقطة `Lib:hub` طلعت بخمس خلايا متطابقة ومفيها ولا تاب نشط،
والبوابة عدّت بـ`skipped=1`. الالتقاط كان بيستنى «ثانية» مش حالة. الأداة دي بتقرا
آخر ٢٢٠ بكسل من الصورة وبتدوّر على تعبئة التاب النشط `#1F3B6F` (بسماحية ١٢ لكل قناة).

الخروج: 0 = التاب النشط مرسوم · 1 = مش مرسوم (لسه) · 2 = الصورة مش مقروءة.
"""
import sys

TARGET = (0x1F, 0x3B, 0x6F)
TOL = 12
BAND = 220


def main(path):
    try:
        from PIL import Image
    except Exception:
        print('TAB_READY_NO_PIL')
        return 2
    try:
        im = Image.open(path).convert('RGB')
    except Exception as e:
        print('TAB_READY_UNREADABLE %s' % e)
        return 2
    w, h = im.size
    y0 = max(0, h - BAND)
    hits = 0
    for y in range(y0, h, 2):
        for x in range(0, w, 2):
            p = im.getpixel((x, y))
            if all(abs(p[i] - TARGET[i]) <= TOL for i in range(3)):
                hits += 1
    print('TAB_READY_BLUE_PX=%d' % hits)
    return 0 if hits >= 20 else 1


if __name__ == '__main__':
    if len(sys.argv) < 2:
        print('usage: tab_ready.py <png>')
        sys.exit(2)
    sys.exit(main(sys.argv[1]))
