#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس رقم الآية جوّا وردة المصحف — **من بكسل اللقطة، مش من الكود**.

٢١ ديسمبر ٢٠٢٦ — المستخدم: «الأرقام جوّه الدواير مش ظاهرة أصلًا». القياس على اللقطة
قال إن حبر الرقم ١٠٫٧٪ من قطر الدايرة الداخلية، والهدف ٥٥–٦٠٪. الحارس ده بيقيس
**القراية مش النسبة بس**: بياخد اللقطة اللي اتصوّرت فعلًا، وبيقيس ارتفاع حبر الرقم
بالدايرة الداخلية اللي التطبيق طبعه في اللوج (`DAFTARI_ROSE cx cy inner_d`).

الطريقة: نقص مربع بحجم الدايرة الداخلية حوالي مركزها، نعزل الحبر، ناخد المكوّن
المتصل **اللي ما بيمسّش حدود المربع** (القوس والزخرفة بيمسّوا الحدود)، ونقيس ارتفاعه.

كود الخروج: 0 = مقروء · 1 = صغير · 2 = مفيش قياس (لوج ناقص أو صورة ناقصة).
"""
import re
import sys

MIN_RATIO = 0.45


def load_gray(path):
    from PIL import Image
    import numpy as np
    im = Image.open(path).convert('L')
    return np.array(im)


def components(mask):
    """(label map) لمكوّنات الحبر المتصلة — ٨ اتجاهات."""
    import numpy as np
    h, w = mask.shape
    seen = np.zeros((h, w), dtype=bool)
    out = []
    for y in range(h):
        for x in range(w):
            if not mask[y, x] or seen[y, x]:
                continue
            stack = [(y, x)]
            seen[y, x] = True
            pix = []
            touches = False
            while stack:
                cy, cx = stack.pop()
                pix.append((cy, cx))
                if cy in (0, h - 1) or cx in (0, w - 1):
                    touches = True
                for dy in (-1, 0, 1):
                    for dx in (-1, 0, 1):
                        ny, nx = cy + dy, cx + dx
                        if 0 <= ny < h and 0 <= nx < w and mask[ny, nx] and not seen[ny, nx]:
                            seen[ny, nx] = True
                            stack.append((ny, nx))
            out.append((pix, touches))
    return out


def main(shot, log_path):
    import numpy as np
    try:
        txt = open(log_path, encoding='utf-8', errors='replace').read()
    except OSError:
        print('ROSE_GUARD=NO_LOG (مش قادر أقرا %s)' % log_path)
        return 2
    m = None
    for line in txt.splitlines():
        if 'DAFTARI_ROSE' in line:
            m = line
            break
    if not m:
        print('ROSE_GUARD=NO_LOG (مفيش DAFTARI_ROSE — الوردة ما اترسمتش في اللقطة)')
        return 2
    def num(k):
        mm = re.search(k + r'=(-?\d+)', m)
        return int(mm.group(1)) if mm else None
    cx, cy = num('cx'), num('cy')
    rose = num('slot') or num('inner_d')
    if cx is None or cy is None or rose is None or rose <= 0:
        print('ROSE_GUARD=BAD_PARSE ' + m.strip())
        return 2

    try:
        g = load_gray(shot)
    except Exception as e:
        print('ROSE_GUARD=NO_SHOT (%s)' % e)
        return 2

    half = rose // 2
    y0, y1 = max(0, cy - half), min(g.shape[0], cy + half)
    x0, x1 = max(0, cx - half), min(g.shape[1], cx + half)
    crop = g[y0:y1, x0:x1]
    if crop.size == 0:
        print('ROSE_GUARD=BAD_CROP cx=%d cy=%d rose=%d' % (cx, cy, rose))
        return 2

    # الحبر أغمق من خلفية الورق بفارق واضح؛ العتبة نسبية لأغمق بكسل في المربع.
    thr = int(crop.min() + (crop.max() - crop.min()) * 0.45)
    mask = crop < thr
    comps = [c for c in components(mask) if not c[1]]
    if not comps:
        print('ROSE_GUARD=NO_DIGIT (مفيش حبر منفصل عن حدود المربع — الرقم مش باين خالص)')
        return 1
    pix = max(comps, key=lambda c: len(c[0]))[0]
    ys = [p[0] for p in pix]
    xs = [p[1] for p in pix]
    ink_h = max(ys) - min(ys) + 1
    ink_w = max(xs) - min(xs) + 1
    ratio = ink_h / float(rose)
    ok = ratio >= MIN_RATIO
    print('ROSE_DIGIT ratio=%.1f%% ink_h=%dpx ink_w=%dpx rose_d=%dpx min=%.0f%% shot=%s'
          % (100 * ratio, ink_h, ink_w, rose, 100 * MIN_RATIO, shot))
    print('ROSE_GUARD=' + ('OK' if ok else 'BAD'))
    return 0 if ok else 1


if __name__ == '__main__':
    if len(sys.argv) < 3:
        print('USAGE: check_rose_digit.py <screenshot.png> <log.txt>')
        sys.exit(2)
    sys.exit(main(sys.argv[1], sys.argv[2]))
