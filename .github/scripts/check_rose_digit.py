#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس رقم الآية جوّا وردة المصحف — من بكسل اللقطة، مش من الكود.

٢١ ديسمبر ٢٠٢٦ — المستخدم: «الأرقام جوّه الدواير مش ظاهرة أصلًا». القياس على اللقطة
قال إن حبر الرقم ١٤٪ من قطر الوردة، والهدف ٥٥٪. الحارس بيقيس اللي اترسم:

١) الوردة: أكبر مكوّن حبر حوالين المركز (القوس والزخرفة)، وارتفاعه بالبكسل = القطر.
٢) الرقم: مستطيل الحبر اللي التطبيق بيطبعه (ink_x0/y0/x1/y1)، وبيعدّ صفوف الحبر
   جوّاه من اللقطة. حبر مش مرسوم = صفر صفوف = فشل.
٣) النسبة = صفوف الحبر ÷ قطر الوردة. يفشل تحت ٤٥٪، ويفشل كمان لو مفيش قياس.

مفيش أي اعتماد خارجي: فكّ PNG بـzlib + struct من المكتبة القياسية بس (الجولة وقعت
مرة بـModuleNotFoundError: No module named 'numpy' — مفيش numpy على الرانر).

كود الخروج: 0 = مقروء · 1 = صغير/مش باين · 2 = مفيش قياس.
"""
import re
import struct
import sys
import zlib

MIN_RATIO = 0.45


def load_png(path):
    """(w, h, bpp, صفوف) — فكّ PNG بـzlib."""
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


def gray(rows, bpp, y, x0, x1):
    line = rows[y]
    out = []
    for x in range(x0, x1):
        i = x * bpp
        if bpp >= 3:
            out.append((line[i] * 299 + line[i + 1] * 587 + line[i + 2] * 114) // 1000)
        else:
            out.append(line[i])
    return out


def components(mask):
    """مكوّنات الحبر المتصلة — ٨ اتجاهات."""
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
                cy, cx = stack.pop()
                pix.append((cy, cx))
                if cy in (0, h - 1) or cx in (0, w - 1):
                    touches = True
                for dy in (-1, 0, 1):
                    for dx in (-1, 0, 1):
                        ny, nx = cy + dy, cx + dx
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
    line = None
    for l in txt.splitlines():
        if 'DAFTARI_ROSE' in l:
            line = l
            break
    if not line:
        print('ROSE_GUARD=NO_LOG (مفيش DAFTARI_ROSE — الوردة ما اترسمتش في اللقطة)')
        return 2

    def num(k):
        m = re.search(k + r'=(-?\d+)', line)
        return int(m.group(1)) if m else None

    cx, cy = num('cx'), num('cy')
    rose_log = num('slot') or num('inner_d')
    ix0, iy0, ix1, iy1 = num('ink_x0'), num('ink_y0'), num('ink_x1'), num('ink_y1')
    if cx is None or cy is None or rose_log is None or rose_log <= 0:
        print('ROSE_GUARD=BAD_PARSE ' + line.strip())
        return 2
    if ix0 is None or iy0 is None or ix1 is None or iy1 is None:
        print('ROSE_GUARD=NO_INK_RECT (اللوج مش فيه ink_x0/ink_y0/ink_x1/ink_y1)')
        return 2

    try:
        w, h, bpp, rows = load_png(shot)
    except Exception as e:
        print('ROSE_GUARD=NO_SHOT (%s)' % e)
        return 2

    # ١) قطر الوردة من البكسل: أكبر مكوّن حبر في مربع ١٫٤× حوالين المركز.
    half = int(rose_log)  # مربع ٢× عشان أي إزاحة صغيرة في المركز ما تقصّش الوردة
    bx0, bx1 = max(0, cx - half), min(w, cx + half)
    by0, by1 = max(0, cy - half), min(h, cy + half)
    if bx1 - bx0 < 8 or by1 - by0 < 8:
        print('ROSE_GUARD=BAD_CROP cx=%d cy=%d size=%dx%d' % (cx, cy, w, h))
        return 2
    vals = []
    for y in range(by0, by1):
        vals.extend(gray(rows, bpp, y, bx0, bx1))
    lo, hi = min(vals), max(vals)
    thr = int(lo + (hi - lo) * 0.45)
    mask = [[v < thr for v in gray(rows, bpp, y, bx0, bx1)] for y in range(by0, by1)]
    comps = components(mask)
    if not comps:
        print('ROSE_GUARD=NO_ROSE (مفيش حبر حوالين مركز الوردة)')
        return 1
    # الوردة = أكبر مكوّن بقطر قريب من قطرها المتوقع (٠٫٦-١٫٤×). لو مفيش، بنرجع
    # لقطرها من اللوج (التطبيق بيقيسه بالبكسل وقت الرسم).
    best = None
    for pix, _t in comps:
        ys = [q[0] for q in pix]
        hh = max(ys) - min(ys) + 1
        if 0.6 * rose_log <= hh <= 1.4 * rose_log:
            if best is None or len(pix) > len(best[0]):
                best = (pix, hh)
    if best is not None:
        rose_px = best[1]
        src = 'pixels'
    else:
        rose_px = rose_log
        src = 'log'

    # ٢) حبر الرقم من اللقطة. الإحداثيات الأفقية من مستطيل التطبيق مضبوطة، لكن الرأسي
    # بيتزح ١٥px أحيانًا (الـScrollView بيكمّل استقراره بعد أول رسم)، فبنوسّع نافذة
    # البحث رأسيًا وناخد شريط الحبر المتصل اللي فيه مركز المستطيل.
    px0, px1 = max(0, ix0), min(w, ix1 + 1)
    pad = max(4, int(rose_log * 0.25))
    py0, py1 = max(0, iy0 - pad), min(h, iy1 + pad)
    if px1 - px0 < 2 or py1 - py0 < 2:
        print('ROSE_GUARD=BAD_INK_RECT ink=%d,%d,%d,%d size=%dx%d' % (ix0, iy0, ix1, iy1, w, h))
        return 2
    band = []
    for y in range(py0, py1):
        band.extend(gray(rows, bpp, y, px0, px1))
    lo2, hi2 = min(band), max(band)
    thr2 = int(lo2 + (hi2 - lo2) * 0.45)
    has = []
    for y in range(py0, py1):
        has.append(any(v < thr2 for v in gray(rows, bpp, y, px0, px1)))
    runs = []
    st = None
    for i2, v in enumerate(has):
        if v and st is None:
            st = i2
        elif not v and st is not None:
            runs.append((st, i2 - 1))
            st = None
    if st is not None:
        runs.append((st, len(has) - 1))
    if not runs:
        print('ROSE_GUARD=NO_DIGIT (مفيش حبر في نافذة مستطيل الرقم)')
        return 1
    mid = ((iy0 + iy1) // 2) - py0
    pick = None
    for a, b in runs:
        if a <= mid <= b:
            pick = (a, b)
            break
    if pick is None:
        pick = max(runs, key=lambda r: r[1] - r[0])
    ink_h = pick[1] - pick[0] + 1

    ratio = ink_h / float(rose_px)
    ok = ratio >= MIN_RATIO and ink_h >= 3
    print('ROSE_DIGIT ratio=%.1f%% ink_h=%dpx rose_d=%dpx(rose_src=%s) rect=%dx%d min=%.0f%% shot=%s'
          % (100 * ratio, ink_h, rose_px, src, px1 - px0, py1 - py0, 100 * MIN_RATIO, shot))
    print('ROSE_GUARD=' + ('OK' if ok else 'BAD'))
    return 0 if ok else 1


if __name__ == '__main__':
    if len(sys.argv) < 3:
        print('USAGE: check_rose_digit.py <screenshot.png> <log.txt>')
        sys.exit(2)
    sys.exit(main(sys.argv[1], sys.argv[2]))
