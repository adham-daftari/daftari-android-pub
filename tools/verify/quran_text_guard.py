#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: مفيش نص قرآني مكتوب بالإيد في layouts أو strings.

٢٧ ديسمبر ٢٠٢٦ — القاعدة من صاحب التطبيق: أي نص قرآني = توكن `{{QURAN:s:a}}`
(أو `{{QURAN_FRAG:s:a:from:to}}` لو مقتطف). النص المكتوب بالإيد في layout أو
`strings.xml` بيبقى آية ناقصة أو محرّفة ومحدش بيمسكها.

الطريقة: ناخد نص تنزيل (`tools/quran/tanzil-uthmani-v1.1.txt`)، نجرّده من التشكيل،
ونبني مجموعة كل المقاطع اللي طولها ٤ كلمات أو أكتر من كل آية. وبعدين نجرّد كل نص
عربي في `res/` وندوّر على أي مقطع موجود. أي مقطع = مخالفة، ومعاها الآية اللي جاي منها.

الخروج: 0 = نضيف · 1 = فيه مخالفات · 2 = تعذّر الفحص (المرجع مش موجود).
"""
import os
import re
import sys
import unicodedata
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
REF = os.path.join(ROOT, 'tools/quran/tanzil-uthmani-v1.1.txt')
RES = os.path.join(ROOT, 'app/src/main/res')

AR = re.compile(r'[\u0600-\u06FF]')
TASHKEEL = re.compile(r'[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]')
MIN_WORDS = 4


def norm(s):
    s = unicodedata.normalize('NFC', s)
    s = TASHKEEL.sub('', s)
    s = s.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
    s = s.replace('ى', 'ي').replace('ة', 'ه')
    s = re.sub(r'[^\u0600-\u06FF\s]', ' ', s)
    s = re.sub(r'\s+', ' ', s).strip()
    return s


def load_ref():
    if not os.path.exists(REF):
        return None
    out = {}
    for line in open(REF, encoding='utf-8'):
        line = line.rstrip('\n')
        if not line or line.startswith('#'):
            continue
        p = line.split('|', 2)
        if len(p) != 3:
            continue
        try:
            s, a = int(p[0]), int(p[1])
        except ValueError:
            continue
        out[(s, a)] = norm(p[2])
    return out


def grams(ayahs):
    g = {}
    for (s, a), t in ayahs.items():
        w = t.split()
        for i in range(0, max(0, len(w) - MIN_WORDS + 1)):
            g[' '.join(w[i:i + MIN_WORDS])] = (s, a)
    return g


def candidates():
    """كل نص عربي في res/ — من strings.xml و layouts."""
    out = []
    for dirpath, _, files in os.walk(RES):
        for f in files:
            if not f.endswith('.xml'):
                continue
            p = os.path.join(dirpath, f)
            try:
                tree = ET.parse(p)
            except Exception:
                continue
            for el in tree.iter():
                if el.text and AR.search(el.text or ''):
                    out.append((p, el.text))
                for k, v in el.attrib.items():
                    if isinstance(v, str) and AR.search(v):
                        out.append((p, v))
    return out


def main():
    ayahs = load_ref()
    if ayahs is None:
        print('QURAN_TEXT_GUARD_UNMEASURED — ملف تنزيل مش موجود: %s' % REF)
        return 2
    g = grams(ayahs)
    print('QURAN_TEXT_REF ayahs=%d grams=%d' % (len(ayahs), len(g)))
    bad = []
    for path, text in candidates():
        n = norm(text)
        if len(n.split()) < MIN_WORDS:
            continue
        w = n.split()
        for i in range(0, len(w) - MIN_WORDS + 1):
            key = ' '.join(w[i:i + MIN_WORDS])
            if key in g:
                s, a = g[key]
                bad.append((os.path.relpath(path, ROOT), '%d:%d' % (s, a), key))
                break
    for rel, ref, key in bad:
        print('QURAN_TEXT_FAIL %s  آية %s  «%s»' % (rel, ref, key))
    print('QURAN_TEXT violations=%d' % len(bad))
    print('QURAN_TEXT_RESULT=%s' % ('FAIL' if bad else 'OK'))
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(main())
