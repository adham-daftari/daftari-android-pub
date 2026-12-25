#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: كل رواية في الحزمة ليها ملف خطها، والملف موجود فعلًا.

٢٥ ديسمبر ٢٠٢٦ — **العيب اللي اتقاس:** `MushafFragment.madinaFace` كانت بترجّع خط
«المدينة» (حفص) **دايمًا**، لأن الملف موجود في `res/font` فمش بيرمي، والفرع
الاحتياطي ما كانش بيوصل له أبدًا. فالثمانية روايات كلهم اترسموا بخط حفص، ونص ورش
طلع فيه «؟» بعد الكلمات والتشكيل اتزح (لقطة `MushafFragment-riwayah=warsh`).
وملف المحتوى نفسه بيقول: «The text uses codepoints only this font is guaranteed to
draw … a general Arabic font will show gaps.»

القاعدة: `riwayat/mushaf/<id>.json` بيقول `font.file` — والملف ده لازم يكون في
`riwayat/fonts/` جوّه الحزمة. **الغياب فشل، مش سقوط صامت على حفص.**

الاستخدام:
    python3 tools/verify/check_riwayah_fonts.py [--assets app/src/main/assets]
"""
import argparse
import glob
import json
import os
import sys

SKIP_NO_ASSETS = 'RIWAYAH_FONTS SKIP — مفيش assets محليًا (بتتنسخ في CI)'


def check(assets):
    mushaf_dir = os.path.join(assets, 'riwayat', 'mushaf')
    fonts_dir = os.path.join(assets, 'riwayat', 'fonts')
    files = sorted(glob.glob(os.path.join(mushaf_dir, '*.json')))
    if not files:
        print(SKIP_NO_ASSETS)
        return 0
    ok = 0
    bad = []
    for f in files:
        rid = os.path.basename(f)[:-5]
        try:
            d = json.load(open(f, encoding='utf-8'))
        except Exception as e:
            bad.append((rid, 'JSON_UNREADABLE', str(e)[:60]))
            continue
        font = (d.get('font') or {}).get('file') or ''
        if not font:
            bad.append((rid, 'FONT_UNSPECIFIED', ''))
            continue
        path = os.path.join(fonts_dir, font)
        if not os.path.exists(path):
            bad.append((rid, 'FONT_MISSING', font))
            continue
        size = os.path.getsize(path)
        if size < 20000:
            bad.append((rid, 'FONT_TOO_SMALL', '%s %d bytes' % (font, size)))
            continue
        ok += 1
        print('RIWAYAH_FONT_OK %-8s %s (%d bytes)' % (rid, font, size))
    print('RIWAYAH_FONTS total=%d ok=%d bad=%d' % (len(files), ok, len(bad)))
    for rid, why, extra in bad:
        print('  RIWAYAH_FONT_BAD %-8s %-16s %s' % (rid, why, extra))
    if bad:
        print('RIWAYAH_FONTS_GATE=FAILED — رواية بلا خطها في الحزمة (الخط الغلط = نص غلط)')
        return 1
    print('RIWAYAH_FONTS_GATE=OK — كل رواية بخطها وموجود في الحزمة')
    return 0


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    os.makedirs(os.path.join(d, 'riwayat', 'mushaf'))
    os.makedirs(os.path.join(d, 'riwayat', 'fonts'))
    json.dump({'font': {'file': 'A.ttf'}},
              open(os.path.join(d, 'riwayat', 'mushaf', 'good.json'), 'w'))
    json.dump({'font': {'file': 'MISSING.ttf'}},
              open(os.path.join(d, 'riwayat', 'mushaf', 'bad.json'), 'w'))
    open(os.path.join(d, 'riwayat', 'fonts', 'A.ttf'), 'wb').write(b'\0' * 30000)
    rc = check(d)
    print('RIWAYAH_FONTS_SELFTEST=%s (ملف ناقص لازم يحمر)' % ('OK' if rc == 1 else 'FAIL'))
    return 0 if rc == 1 else 1


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--assets', default='app/src/main/assets')
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args(argv)
    if a.selftest:
        return selftest()
    return check(a.assets)


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
