#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""يولّد جدول برايل العربي للتطبيق من ملف liblouis، ويثبت إنه **مشتق مش مخترع**.

٢٥ ديسمبر ٢٠٢٦ — شاشة `Quran53Braille` (ITM-0531) كانت بتقول «مفيش جدول مرخّص في
الشجرة»، والمستخدم بيفتحها فيلاقي «محتاج بيانات» وهو مش محتاج يلصق حاجة. الجدول
المرخّص موجود: `liblouis/tables/ar-ar-g1-core.uti` (LGPL 2.1+ · حقوق Mada، مركز قطر
للتكنولوجيا المساعدة). اللي ناقص هو إنه يتشحن ويتحمّل افتراضيًا.

**مبدأ الحماية:** التطبيق **مش بيخترع خلايا برايل**. الملف المشحون (`assets/braille/
ar-ar-g1.json`) بيتولّد من الملف الأصلي اللي في `tools/verify/braille/` بالأمر ده،
والحارس `--check` بيرفض أي JSON ما يطابقش الاشتقاق — يعني أي خلية في التطبيق ليها
سطر في المصدر.

**اللي بيتحوّل:** قواعد `letter <حرف> <نقاط>` بس (حرف واحد ← خلية واحدة أو خليتين).
القواعد السياقية (لام-ألف في خلية واحدة · شدة مكرّرة · التطويل) **مش بتتحوّل** لأن
الشاشة بتحوّل حرف ورا حرف؛ وبتتكتب في `unsupported` عشان تبان مش تتخبّى.

الاستخدام:
  python3 tools/verify/braille_table.py --check   # الحارس: المشحون = المشتق؟
  python3 tools/verify/braille_table.py --write   # يعيد التوليد (بعد تحديث المصدر)
"""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC = os.path.join(ROOT, 'tools/verify/braille/ar-ar-g1-core.uti')
# الأصول بتتنسخ من ريبو المحتوى الخاص في CI (`cp -a /tmp/daftari-data/. app/src/main/assets/`)،
# فالمشحون مكانه الحقيقي `daftari-data/braille/`. المسار المحلي = نسخة متزامنة.
OUT = os.path.join(ROOT, 'app/src/main/assets/braille/ar-ar-g1.json')

DOT = {1: 0x01, 2: 0x02, 3: 0x04, 4: 0x08, 5: 0x10, 6: 0x20}
ESC = re.compile(r'\\x([0-9a-fA-F]{4})')
LINE = re.compile(r'^(letter|always|noback|midendword|before|after|begword|endword|begmidword)\s+(.+?)\s+([0-9][0-9-]*)\s*(?:#.*)?$')


def cell(dots):
    v = 0
    for d in dots:
        if d not in '123456':
            raise ValueError('نقطة غير معروفة: %r' % dots)
        v |= DOT[int(d)]
    return chr(0x2800 + v)


def cells(spec):
    return ''.join(cell(part) for part in spec.split('-'))


def unescape(tok):
    def rep(m):
        return chr(int(m.group(1), 16))
    return ESC.sub(rep, tok)


def derive(path=SRC):
    table, unsupported = {}, []
    for raw in open(path, encoding='utf-8'):
        line = raw.rstrip('\n')
        if not line.strip() or line.lstrip().startswith('#'):
            continue
        m = LINE.match(line.strip())
        if not m:
            if line.strip().startswith('include'):
                continue
            unsupported.append(line.strip())
            continue
        kind, tok, spec = m.group(1), unescape(m.group(2)), m.group(3)
        # حرف واحد بس، وبلا مسافات (مسافة = قاعدة على أكتر من حرف)
        if kind == 'letter' and len(tok) == 1:
            table[tok] = cells(spec)
        else:
            unsupported.append(line.strip())
    return table, unsupported


def payload(table):
    return {'source': 'liblouis ar-ar-g1-core.uti (LGPL-2.1-or-later, © 2020 Mada, Qatar Assistive Technology Center)',
            'generator': 'tools/verify/braille_table.py',
            'note': 'حرف ← خلية/خليتين بترميز برايل الموحّد (U+2800+). مشتق من المصدر، مش مكتوب بالإيد.',
            'cells': dict(sorted(table.items(), key=lambda kv: ord(kv[0])))}


def main(argv):
    if not os.path.isfile(SRC):
        print('FAIL BRAILLE_SOURCE_MISSING path=%s' % SRC)
        return 2
    table, unsupported = derive()
    want = payload(table)
    if '--write' in argv:
        out = OUT
        if '--out' in argv:
            out = argv[argv.index('--out') + 1]
        os.makedirs(os.path.dirname(out), exist_ok=True)
        with open(out, 'w', encoding='utf-8') as fh:
            json.dump(want, fh, ensure_ascii=False, indent=1)
            fh.write('\n')
        print('BRAILLE_WRITE cells=%d unsupported=%d path=%s' % (len(table), len(unsupported), out))
        return 0
    path = OUT
    if '--assets' in argv:
        path = os.path.join(argv[argv.index('--assets') + 1], 'braille/ar-ar-g1.json')
    if not os.path.isfile(path):
        print('FAIL BRAILLE_TABLE_MISSING path=%s — الأصول بتتنسخ من ريبو المحتوى في CI؛ '
              'شغّل --write --out <daftari-data>/braille/ar-ar-g1.json' % path)
        return 2
    have = json.load(open(path, encoding='utf-8'))
    a = have.get('cells', {})
    b = want['cells']
    diff = [k for k in b if a.get(k) != b[k]] + [k for k in a if k not in b]
    print('BRAILLE_TABLE cells_source=%d cells_shipped=%d diff=%d unsupported_rules=%d'
          % (len(b), len(a), len(diff), len(unsupported)))
    for k in diff[:10]:
        print('FAIL BRAILLE_CELL_MISMATCH %r — المصدر %r · المشحون %r' % (k, b.get(k), a.get(k)))
    if diff:
        print('BRAILLE_TABLE_RESULT=FAIL — المشحون مش اشتقاق المصدر')
        return 2
    print('BRAILLE_TABLE_RESULT=OK — كل خلية مشحونة ليها سطر في المصدر')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
