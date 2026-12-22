#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""سيلف تست **في الحمرة** لحارس رقم الآية.

٢٢ ديسمبر ٢٠٢٦ — الوالد: «كل حارس لازم يبقى معاه تست بيثبت إنه بيفشل لما لازم يفشل.
حارس متجرّبش في الحمرة = حارس مش موجود.»

بيولّد لقطتين صناعيتين: واحدة الرقم فيها ١٥٪ من الوردة (لازم **تفشل**)، وواحدة ٥٥٪
(لازم **تعدّي**)، وبيشغّل `check_rose_digit.py` على الاتنين وبيتأكد من كود الخروج.
لو الحارس عدّى الحالة الصغيرة، السيلف تست نفسه يفشل.

كود الخروج: 0 = الحارس بيفشل ويعدّي صح · 1 = الحارس أعمى أو بيعدّي الغلط.
"""
import os
import struct
import subprocess
import sys
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
GUARD = os.path.join(HERE, 'check_rose_digit.py')

W = H = 200
CX, CY = 100, 100
SLOT = 96          # قطر الوردة
INNER = 66         # الدايرة الداخلية (0.6875 × slot، زي التطبيق)
PAPER = 235
INK = 40


def write_png(path, pix):
    """pix: قائمة صفوف من قيم رمادية 0..255."""
    raw = b''
    for row in pix:
        raw += b'\x00' + bytes(row)
    def chunk(t, d):
        c = t + d
        return struct.pack('>I', len(d)) + c + struct.pack('>I', zlib.crc32(c) & 0xFFFFFFFF)
    ihdr = struct.pack('>IIBBBBB', W, H, 8, 0, 0, 0, 0)
    open(path, 'wb').write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', ihdr) +
                           chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


def make(digit_h, path):
    """وردة بحلقة داخلية، ورقم ارتفاعه digit_h في النص."""
    pix = [[PAPER] * W for _ in range(H)]
    for y in range(H):
        for x in range(W):
            d2 = (x - CX) ** 2 + (y - CY) ** 2
            if (SLOT / 2.0 - 2) ** 2 <= d2 <= (SLOT / 2.0) ** 2:
                pix[y][x] = INK              # حلقة الوردة الخارجية
            elif (INNER / 2.0 - 2) ** 2 <= d2 <= (INNER / 2.0) ** 2:
                pix[y][x] = INK              # الدايرة الداخلية
    # الرقم: مستطيل في النص بارتفاع digit_h وعرض 0.35 منه
    w = max(2, int(digit_h * 0.35))
    y0 = CY - digit_h // 2
    for y in range(y0, y0 + digit_h):
        for x in range(CX - w // 2, CX + w // 2):
            if (x - CX) ** 2 + (y - CY) ** 2 <= (INNER / 2.0 - 6) ** 2:
                pix[y][x] = INK
    write_png(path, pix)


def log_line(digit_h):
    # نفس شكل سطر التطبيق: cx · cy · inner_d · slot · ink_h · مستطيل الحبر
    w = max(2, int(digit_h * 0.35))
    return ("DAFTARI_ROSE page=1 digit=\u0661 cx=%d cy=%d inner_d=%d inner_ratio=0.6875 "
            "slot=%d ink_h=%d ink_w=%d ratio_rose_pct=%.1f capped=0 ink_x0=%d ink_y0=%d "
            "ink_x1=%d ink_y1=%d" % (CX, CY, INNER, SLOT, digit_h, w,
                                     100.0 * digit_h / SLOT, CX - w // 2, CY - digit_h // 2,
                                     CX + w // 2, CY + digit_h // 2))


def run(shot, digit_h):
    log = shot.replace('.png', '.txt')
    open(log, 'w', encoding='utf-8').write(log_line(digit_h) + '\n')
    p = subprocess.run([sys.executable, GUARD, shot, log, '1', '1'],
                       capture_output=True, text=True)
    return p.returncode, (p.stdout or '') + (p.stderr or '')


def main():
    tmp = os.environ.get('TMPDIR', '/tmp')
    small = os.path.join(tmp, 'rose-selftest-small.png')
    good = os.path.join(tmp, 'rose-selftest-good.png')
    make(int(SLOT * 0.15), small)     # ١٥٪ — الحالة اللي المستخدم شافها
    make(int(SLOT * 0.55), good)      # ٥٥٪ — الهدف
    rc_small, out_small = run(small, int(SLOT * 0.15))
    rc_good, out_good = run(good, int(SLOT * 0.55))
    print('SELFTEST_SMALL rc=%d (المتوقع 1)' % rc_small)
    print(out_small.strip())
    print('SELFTEST_GOOD rc=%d (المتوقع 0)' % rc_good)
    print(out_good.strip())
    ok = (rc_small == 1) and (rc_good == 0)
    print('ROSE_GUARD_SELFTEST=' + ('OK — بيفشل في الحمرة وبيعدّي في الأخضر' if ok else 'FAIL'))
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main())
