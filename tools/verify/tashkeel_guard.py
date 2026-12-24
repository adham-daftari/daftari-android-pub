#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس التشكيل: آية قرآنية معروضة بلا حركات = فشل.

٢٣ ديسمبر ٢٠٢٦ — شاشة التسميع كانت بتعرض «بسم الله الرحمن الرحيم قل هو الله احد» والنص
في `quran.db` فيه تشكيل. السبب: طبقة العرض كانت بتستخدم **نسخة المعالجة** (`ReciteAlign.words`
المنطبَّعة للمحاذاة) بدل النص الخام. العيب ده مش بيخلص لوحده — أي دالة تحضير تانية
(`normalize` · `stripTashkeel` · `foldArabic`) بتعمل نفس الحكاية.

الفحص: من شجرة أي مسار، كل نص عربي طويل بما يكفي:
  ١) لو فيه حركة (U+064B..U+0652 أو U+0670) → عدّى.
  ٢) لو مفيش، بنطبّعه ونسأل: هو جزء من آية في `quran.db`؟ (بحث نصي في كل الآيات)
     آه → **آية بلا تشكيل = فشل**، بالاسم.
     لأ → نص عادي، مش شغلنا.

    python3 tools/verify/tashkeel_guard.py DIR [--enforce]
    python3 tools/verify/tashkeel_guard.py --selftest
"""
import glob
import os
import re
import sqlite3
import sys
import tempfile
import xml.etree.ElementTree as ET

MIN_CHARS = 20          # أقل طول منطبَّع نعتبره «آية» (أقل من كده بيطابق حتت عادية)
DB = 'app/src/main/assets/quran.db'
DB_GLOBS = ('app/src/main/assets/**/quran.db', 'assets/**/quran.db', '/tmp/qdb/**/quran.db')
DIACRITIC = [(0x064B, 0x0652), (0x0670, 0x0670)]


def has_tashkeel(s):
    for ch in s:
        for lo, hi in DIACRITIC:
            if lo <= ord(ch) <= hi:
                return True
    return False


def norm(s):
    out = []
    for ch in s:
        o = ord(ch)
        if 0x064B <= o <= 0x065F or 0x06D6 <= o <= 0x06ED or 0x0610 <= o <= 0x061A or o in (0x0670, 0x0640):
            continue
        if ch in 'أإآٱٲٳٵ':
            ch = 'ا'
        elif ch in 'ىیئيې':
            ch = 'ي'
        elif ch in 'ةہھ':
            ch = 'ه'
        elif ch in 'ؤ':
            ch = 'و'
        elif ch in 'ک':
            ch = 'ك'
        elif ch in 'ءٴ':
            continue
        if ch.isalnum():
            out.append(ch)
        else:
            out.append(' ')
    return re.sub(r'\s+', ' ', ''.join(out)).strip()


class Quran(object):
    def __init__(self, path):
        self.all = ''
        self.ok = False
        if not os.path.isfile(path):
            return
        try:
            c = sqlite3.connect(path)
            rows = c.execute('select text from ayahs').fetchall()
            c.close()
        except Exception:
            return
        if not rows:
            return
        # كل الآيات في سلسلة واحدة بفاصل، والبحث `in` عليها سريع في C
        self.all = ' | '.join(norm(r[0]) for r in rows)
        self.ok = len(self.all) > 20   # قاعدة الاختبار فيها آية واحدة

    def is_ayah_fragment(self, text):
        n = norm(text)
        if len(n) < MIN_CHARS:
            return False
        return n in self.all


def scan(xml_path, quran):
    out = []
    try:
        root = ET.parse(xml_path).getroot()
    except Exception:
        return out
    for node in root.iter():
        if (node.get('package') or '') not in ('', 'com.daftari.app'):
            continue
        t = (node.get('text') or '').strip()
        if len(t) < MIN_CHARS or has_tashkeel(t):
            continue
        if not any('\u0600' <= ch <= '\u06FF' for ch in t):
            continue
        if quran.is_ayah_fragment(t):
            out.append(t[:50])
    return out


def selftest():
    ok = True
    with tempfile.TemporaryDirectory() as d:
        db = os.path.join(d, 'q.db')
        c = sqlite3.connect(db)
        c.execute('create table ayahs (sura int, ayah int, text text)')
        c.execute("insert into ayahs values (112,1,'بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ قُلْ هُوَ ٱللَّهُ أَحَدٌ')")
        c.commit(); c.close()
        q = Quran(db)
        if not q.ok:
            print('TASHKEEL_SELFTEST_FAIL: قاعدة الاختبار ما اتقريتش.')
            return 1
        bad = os.path.join(d, 'bad.xml')
        open(bad, 'w', encoding='utf-8').write(
            '<hierarchy><node package="com.daftari.app" text="بسم الله الرحمن الرحيم قل هو الله احد" bounds="[0,0][10,10]"/></hierarchy>')
        if not scan(bad, q):
            print('TASHKEEL_SELFTEST_FAIL: آية بلا تشكيل وعدّت نضيفة.')
            ok = False
        good = os.path.join(d, 'good.xml')
        open(good, 'w', encoding='utf-8').write(
            '<hierarchy><node package="com.daftari.app" text="بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ قُلْ هُوَ ٱللَّهُ أَحَدٌ" bounds="[0,0][10,10]"/></hierarchy>')
        if scan(good, q):
            print('TASHKEEL_SELFTEST_FAIL: آية بتشكيل واتعدّت مخالفة.')
            ok = False
        plain = os.path.join(d, 'plain.xml')
        open(plain, 'w', encoding='utf-8').write(
            '<hierarchy><node package="com.daftari.app" text="اضغط ابدأ التسميع واقرا بعدها" bounds="[0,0][10,10]"/></hierarchy>')
        if scan(plain, q):
            print('TASHKEEL_SELFTEST_FAIL: نص عادي واتعدّ آية.')
            ok = False
    if ok:
        print('TASHKEEL_SELFTEST=OK')
    return 0 if ok else 1


def main(argv):
    if '--selftest' in argv:
        return selftest()
    args = [a for a in argv if not a.startswith('--')]
    if not args:
        print('usage: tashkeel_guard.py DIR [--enforce]')
        return 2
    db = os.environ.get('QURAN_DB', '')
    if not db or not os.path.isfile(db):
        # ٢٤ ديسمبر ٢٠٢٦ — المسار مش ثابت: جوب اللقطات مش بيسحب المحتوى في `assets`،
        # فالقاعدة بتتطلّع من الـAPK نفسه. الحارس بيدوّر بدل ما يبقى أعمى.
        for pat in DB_GLOBS:
            hits = sorted(glob.glob(pat, recursive=True))
            if hits:
                db = hits[0]
                break
        else:
            db = DB
    quran = Quran(db)
    if not quran.ok:
        print('TASHKEEL_BLIND: قاعدة المصحف مش موجودة (%s) — الحارس مش قادر يحكم.' % db)
        return 1 if '--enforce' in argv else 0
    xmls = sorted(glob.glob(os.path.join(args[0], '**', '*.xml'), recursive=True))
    checked = 0
    rows = []
    for x in xmls:
        checked += 1
        for t in scan(x, quran):
            rows.append((os.path.basename(x)[:-4], t))
    print('TASHKEEL screens=%d violations=%d' % (checked, len(rows)))
    for name, t in rows[:40]:
        print('  TASHKEEL_MISSING %-26s %s' % (name, t))
    if '--enforce' in argv and rows:
        print('TASHKEEL_FAIL: %d آية معروضة بلا حركات.' % len(rows))
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
