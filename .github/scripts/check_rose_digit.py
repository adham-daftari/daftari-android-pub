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


def main(shot, log_path, want_digits=1, want_page=None):
    try:
        txt = open(log_path, encoding='utf-8', errors='replace').read()
    except OSError:
        print('ROSE_GUARD=NO_LOG (مش قادر أقرا %s)' % log_path)
        return 2
    # ٢٢ ديسمبر ٢٠٢٦ — الحارس بيقيس **لكل عدد خانات**: أول وردة برقم من خانة، وأول
    # واحدة من خانتين، وأول واحدة من تلات. قرار الوالد: «١٠» لازم تتقرا خانتين.
    # ٢٢ ديسمبر ٢٠٢٦ — اللوج فيه أسطر من شاشات كتير في نفس الجولة. فمش بناخد أول سطر
    # وخلاص: بنجرّب كل سطر بالعدد المطلوب، ونقبل أول واحد وردته موجودة فعلًا في اللقطة
    # دي (قوس بقطر قريب من slot حوالين المركز) — مطابقة بالبكسل مش بالترتيب.
    cands = []
    for l in txt.splitlines():
        if 'DAFTARI_ROSE' not in l:
            continue
        m = re.search(r'digit=([\u0660-\u0669]+)', l)
        if not (m and len(m.group(1)) == want_digits):
            continue
        if want_page is not None:
            pm = re.search(r'page=(-?\d+)', l)
            if not pm or int(pm.group(1)) != want_page:
                continue
        cands.append(l)
    if not cands:
        # ٢٢ ديسمبر ٢٠٢٦ — مفيش سطر كان بيرجع ٠ (نجاح). ده غلط: القياس ما حصلش.
        print('ROSE_GUARD=NO_LINE (مفيش وردة برقم من %d خانة في اللوج)' % want_digits)
        return 1
    line = cands[0]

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
    def ring_at(cxx, cyy, slot_guess):
        hf = int(slot_guess)
        a0, a1 = max(0, cxx - hf), min(w, cxx + hf)
        b0, b1 = max(0, cyy - hf), min(h, cyy + hf)
        if a1 - a0 < 8 or b1 - b0 < 8:
            return None
        vs = []
        for yy in range(b0, b1):
            vs.extend(gray(rows, bpp, yy, a0, a1))
        lo_, hi_ = min(vs), max(vs)
        th = int(lo_ + (hi_ - lo_) * 0.45)
        mk = [[v < th for v in gray(rows, bpp, yy, a0, a1)] for yy in range(b0, b1)]
        bst = None
        for pix, _t in components(mk):
            ys2 = [q[0] for q in pix]
            hh = max(ys2) - min(ys2) + 1
            if 0.6 * slot_guess <= hh <= 1.4 * slot_guess:
                if bst is None or len(pix) > len(bst[0]):
                    bst = (pix, hh)
        return bst[1] if bst is not None else None

    rose_px = None
    chosen = None
    src = 'pixels'
    for cand in cands:
        c2 = re.search(r'cx=(-?\d+) cy=(-?\d+)', cand)
        s2 = re.search(r'slot=(-?\d+)', cand)
        if not c2 or not s2:
            continue
        got = ring_at(int(c2.group(1)), int(c2.group(2)), int(s2.group(1)))
        # ٢٢ ديسمبر ٢٠٢٦ — القوس اللي بيتلقط لازم يبقى قريب من slot، وإلا يبقى مكوّن
        # تاني في الصورة (قوس آية مجاورة) والنسبة تطلع على قطر غلط.
        sl = int(s2.group(1))
        if got and 0.92 * sl <= got <= 1.08 * sl:
            rose_px = got
            chosen = cand
            break
    if chosen is None:
        # ٢٢ ديسمبر ٢٠٢٦ — مفيش قوس بالبكسل قريب من slot: بنقيس على slot نفسه من اللوج
        # ونقول rose_src=log. الحارس بيفضّل البكسل، بس مش بيفشل عشان مش لاقيه.
        for cand in cands:
            c2 = re.search(r'cx=(-?\d+) cy=(-?\d+)', cand)
            s2 = re.search(r'slot=(-?\d+)', cand)
            if c2 and s2:
                chosen = cand
                rose_px = int(s2.group(1))
                src = 'log'
                break
        if chosen is None:
            print('ROSE_GUARD=NO_ROSE (مفيش وردة مطابقة لأي سطر DAFTARI_ROSE في اللقطة دي)')
            return 1
    line = chosen

    def num2(k):
        m = re.search(k + r'=(-?\d+)', line)
        return int(m.group(1)) if m else None
    cx, cy = num2('cx'), num2('cy')
    rose_log = num2('slot') or num2('inner_d')
    ix0, iy0, ix1, iy1 = num2('ink_x0'), num2('ink_y0'), num2('ink_x1'), num2('ink_y1')
    if ix0 is None or iy0 is None or ix1 is None or iy1 is None:
        print('ROSE_GUARD=NO_INK_RECT (السطر المطابق مش فيه مستطيل الحبر)')
        return 2

    # ٢) حبر الرقم من اللقطة: جوّه الدايرة الداخلية بس.
    # ٢٢ ديسمبر ٢٠٢٦ — القياس على مستطيل موسّع كان بيشمّ زخرفة الوردة مع الرقم، فرجّع
    # ٨١٫٢٪ على وردة رقمها ٥٣٫٣٪ (وكان بيفشل غلط). الدايرة الداخلية قطرها inner_d
    # في اللوج، والزخرفة كلها برّاها. بنقيس جوّاها بس.
    inner_d = num2('inner_d') or 0
    if inner_d <= 4:
        print('ROSE_GUARD=NO_INNER_D (اللوج مش فيه inner_d)')
        return 2
    r = inner_d / 2.0
    r_in = r - 6.0   # خط الدايرة الداخلية نفسه سميك — بنبعده عشان ما يتحسبش حبر
    px0, px1 = max(0, int(cx - r)), min(w, int(cx + r) + 1)
    py0, py1 = max(0, int(cy - r)), min(h, int(cy + r) + 1)
    if px1 - px0 < 4 or py1 - py0 < 4:
        print('ROSE_GUARD=BAD_INK_RECT cx=%d cy=%d inner=%d size=%dx%d' % (cx, cy, inner_d, w, h))
        return 2
    band = []
    for y in range(py0, py1):
        band.extend(gray(rows, bpp, y, px0, px1))
    lo2, hi2 = min(band), max(band)
    thr2 = int(lo2 + (hi2 - lo2) * 0.45)
    ink_rows = []
    for y in range(py0, py1):
        hit = False
        for x in range(px0, px1):
            if (x - cx) ** 2 + (y - cy) ** 2 > r_in * r_in:
                continue
            if gray(rows, bpp, y, x, x + 1)[0] < thr2:
                hit = True
                break
        if hit:
            ink_rows.append(y)
    if not ink_rows:
        print('ROSE_GUARD=NO_DIGIT (مفيش حبر جوّه الدايرة الداخلية)')
        return 1
    ink_h = ink_rows[-1] - ink_rows[0] + 1
    app_ink_h = num2('ink_h') or 0
    merged = bool(app_ink_h) and ink_h > app_ink_h * 1.35
    cols = []
    for x in range(px0, px1):
        hit = False
        for y in ink_rows:
            if (x - cx) ** 2 + (y - cy) ** 2 > r_in * r_in:
                continue
            if gray(rows, bpp, y, x, x + 1)[0] < thr2:
                hit = True
                break
        cols.append(hit)
    groups = 0
    prev = False
    for v in cols:
        if v and not prev:
            groups += 1
        prev = v

    ratio = ink_h / float(rose_px)
    ok = ratio >= MIN_RATIO and ink_h >= 3 and not merged
    print('ROSE_DIGIT digits=%d groups=%d ratio=%.1f%% ink_h=%dpx rose_d=%dpx(rose_src=%s) rect=%dx%d min=%.0f%% shot=%s'
          % (want_digits, groups, 100 * ratio, ink_h, rose_px, src, px1 - px0, py1 - py0,
             100 * MIN_RATIO, shot))
    print('ROSE_GUARD=' + ('OK' if ok else 'BAD'))
    return 0 if ok else 1


if __name__ == '__main__':
    if len(sys.argv) < 3:
        print('USAGE: check_rose_digit.py <screenshot.png> <log.txt> [digits 1|2|3]')
        sys.exit(2)
    nd = int(sys.argv[3]) if len(sys.argv) > 3 else 1
    pg = int(sys.argv[4]) if len(sys.argv) > 4 else None
    sys.exit(main(sys.argv[1], sys.argv[2], nd, pg))
