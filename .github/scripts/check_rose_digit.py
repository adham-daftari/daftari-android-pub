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
import struct
import sys
import zlib

MIN_RATIO = 0.45


def load_png(path):
    """فكّ PNG بـzlib بس — مفيش numpy ولا PIL في الـCI (اتأكدنا: الجولة وقعت
    بـModuleNotFoundError: No module named 'numpy'). بيرجّع (w, h, bpp, صفوف)."""
    data = open(path, 'rb').read()
    if data[:8] != b'\x89PNG\r\n\x1a\n':
        raise ValueError('مش PNG')
    pos = 8
    idat = b''
    w = h = bd = ct = None
    while pos + 8 <= len(data):
        ln = struct.unpack('>I', data[pos:pos + 4])[0]
        typ = data[pos + 4:pos + 8]
        chunk = data[pos + 8:pos + 8 + ln]
        if typ == b'IHDR':
            w, h, bd, ct = struct.unpack('>IIBB', chunk[:10])
        elif typ == b'IDAT':
            idat += chunk
        elif typ == b'IEND':
            break
        pos += 12 + ln
    if w is None or bd != 8:
        raise ValueError('PNG غير مدعوم (bit depth %s)' % bd)
    bpp = {0: 1, 2: 3, 4: 2, 6: 4}.get(ct)
    if bpp is None:
        raise ValueError('PNG colortype غير مدعوم: %s' % ct)
    raw = zlib.decompress(idat)
    stride = w * bpp
    rows = []
    prev = bytearray(stride)
    p = 0
    for _y in range(h):
        ft = raw[p]; p += 1
        line = bytearray(raw[p:p + stride]); p += stride
        if ft == 1:
            for i in range(bpp, stride):
                line[i] = (line[i] + line[i - bpp]) & 0xFF
        elif ft == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif ft == 3:
            for i in range(stride):
                a = line[i - bpp] if i >= bpp else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 0xFF
        elif ft == 4:
            for i in range(stride):
                a = line[i - bpp] if i >= bpp else 0
                b = prev[i]
                c = prev[i - bpp] if i >= bpp else 0
                q = a + b - c
                pa, pb, pc = abs(q - a), abs(q - b), abs(q - c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        rows.append(bytes(line))
        prev = line
    return w, h, bpp, rows


def gray_band(w, bpp, rows, y0, y1):
    """رمادي (0-255) للشريط المطلوب بس — مش للصورة كلها."""
    out = []
    for y in range(y0, y1):
        line = rows[y]
        g = []
        for x in range(w):
            i = x * bpp
            if bpp >= 3:
                g.append((line[i] * 299 + line[i + 1] * 587 + line[i + 2] * 114) // 1000)
            else:
                g.append(line[i])
        out.append(g)
    return out


def components(mask):
    """مكوّنات الحبر المتصلة — ٨ اتجاهات، على قايمة صفوف بايثون خالصة."""
    h = len(mask)
    w = len(mask[0]) if h else 0
    seen = [[False] * w for _ in range(h)]
    out = []
    for y in range(h):
        for x in range(w):
            if not mask[y][x] or seen[y][x]:
                continue
            stack = [(y, x)]
            seen[y][x] = True
            pix = []
            touches = False
            while stack:
                cyy, cxx = stack.pop()
                pix.append((cyy, cxx))
                if cyy in (0, h - 1) or cxx in (0, w - 1):
                    touches = True
                for dy in (-1, 0, 1):
                    for dx in (-1, 0, 1):
                        ny, nx = cyy + dy, cxx + dx
                        if 0 <= ny < h and 0 <= nx < w and mask[ny][nx] and not seen[ny][nx]:
                            seen[ny][nx] = True
                            stack.append((ny, nx))
            out.append((pix, touches))
    return out


def main(shot, log_path):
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
        w, h, bpp, rows = load_png(shot)
    except Exception as e:
        print('ROSE_GUARD=NO_SHOT (%s)' % e)
        return 2

    half = rose // 2
    y0, y1 = max(0, cy - half), min(h, cy + half)
    x0, x1 = max(0, cx - half), min(w, cx + half)
    if y1 <= y0 or x1 <= x0:
        print('ROSE_GUARD=BAD_CROP cx=%d cy=%d rose=%d size=%dx%d' % (cx, cy, rose, w, h))
        return 2
    band = gray_band(w, bpp, rows, y0, y1)
    crop = [row[x0:x1] for row in band]
    flat = [v for row in crop for v in row]
    lo, hi = min(flat), max(flat)
    # الحبر أغمق من خلفية الورق بفارق واضح؛ العتبة نسبية لأغمق بكسل في المربع.
    thr = int(lo + (hi - lo) * 0.45)
    mask = [[v < thr for v in row] for row in crop]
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
