#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
حارس: **مفيش تمديد جوه الكلمة في النص القرآني — والمنع على الكود مش على المصدر.**

٢٩ ديسمبر ٢٠٢٦ — العيب اللي اتعمل عشانه: صفحة ٢ حفص وصفحة ٦٠٤ شعبة كان فيهم كلمات
بتتقري حروف منفصلة («ٱلنَّاس» → «ا ل ن ا س»). السبب: `MushafLineView.stretchWithKashida`
بتحشر تطويل U+0640 جوه الكلمة عشان توصّل السطر لعرض الصفحة، و`allowKashida` في
`MushafFragment` كان بيتحط `false` ومحدش بيقراه.

١ يناير ٢٠٢٧ — **الحارس كان بيحرس الورقة الغلط.** كان بيفشل لو نص المصدر نفسه فيه U+0640،
فاتشال ٥٢٤٣ تطويل من ٨ روايات و`madinah-604` عشان الحارس يعدّي — والكود اللي بيحشر
التطويل فضل زي ما هو، والبصمة المسجّلة (`riwayat/catalog.json`) بقت مش مطابقة.
التطويل في المصدر مش عيب: هو جزء من النص المنزّل، والبصمة سجل بيه. **النص اترجع،
والحارس بقى يفحص الكود بس.**

الحارس بيفشل البناء لو:
  ١) أي كود بيرسم نص قرآني بيحشر U+0640 بنفسه (`\u0640` أو الحرف في الكود).
  ٢) أي كود بيرسم نص قرآني بيحط `letterSpacing` بقيمة ≠ ٠.

الاستثناء معدود ومكتوب على السطر: `// stretch-ok: <السبب>`.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
SRC = os.path.join(ROOT, 'app/src/main/java')
ASSETS = os.path.join(ROOT, 'app/src/main/assets')

ALLOW = re.compile(r'stretch-ok\s*:\s*\S')
# حشر التطويل في الكود: إما الهروب النصي أو الحرف نفسه.
# كود بيرسم نص قرآني.
QURAN_CODE = re.compile(r'(MushafLineView|MushafFragment|QpcPageScreen|SuraReaderFragment)\.kt$')
LS_VALUE = re.compile(r'letterSpacing\s*=\s*([0-9]*\.?[0-9]+)f?')


def nonzero_letter_spacing(line):
    """True لو فيه letterSpacing بقيمة ≠ ٠. المقارنة برقم مش بـregex على الشكل."""
    for m in LS_VALUE.finditer(line):
        try:
            if float(m.group(1)) != 0.0:
                return True
        except ValueError:
            return True
    return False


def injects_tatweel(line):
    """سطر كود فيه **نص حرفي** بيحشر تطويل — مش تعليق.

    التعليقات العربية فيها «لـ» (لام + تطويل) كاختصار، فلو فحصنا السطر كله
    الحارس هيصرخ على ١٠٨ تعليق سليم. الفحص على النص الحرفي بين علامات التنصيص بس.
    """
    for q in ('"', "'"):
        i = 0
        while True:
            a = line.find(q, i)
            if a < 0:
                break
            b = line.find(q, a + 1)
            if b < 0:
                break
            lit = line[a + 1:b]
            if '\u0640' in lit or '\\u0640' in lit:
                return True
            i = b + 1
    return False


def scan_code():
    hits = []
    read = 0
    if not os.path.isdir(SRC):
        return hits, read
    for dirpath, _, files in os.walk(SRC):
        for f in files:
            if not QURAN_CODE.search(f):
                continue
            p = os.path.join(dirpath, f)
            rel = os.path.relpath(p, ROOT)
            lines = open(p, encoding='utf-8').read().split('\n')
            read += 1
            for i, line in enumerate(lines, 1):
                if injects_tatweel(line) or nonzero_letter_spacing(line):
                    window = '\n'.join(lines[max(0, i - 2):i])
                    if ALLOW.search(window):
                        continue
                    hits.append(('%s:%d' % (rel, i), line.strip()[:80]))
    return hits, read


def blind(code_read):
    """صفر ملفات كود مقروءة = الحارس أعمى ⇒ فشل، مش نجاح."""
    return code_read == 0


def selftest():
    """إثبات إن الحارس بيمسك الحالتين — قبل ما نثق فيه."""
    ok = True
    if not injects_tatweel("val k = '\\u0640'"):
        print('SELFTEST_FAIL — حشر التطويل بالهروب مااتمسكش')
        ok = False
    else:
        print('SELFTEST OK bad_tatweel_escape')
    if not injects_tatweel("val s = \"بِسْمِ \u0640 ٱللَّهِ\""):
        print('SELFTEST_FAIL — حشر التطويل بالحرف مااتمسكش')
        ok = False
    else:
        print('SELFTEST OK bad_tatweel_char')
    if injects_tatweel('val s = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ"'):
        print('SELFTEST_FAIL — كود سليم اتمسك غلط')
        ok = False
    else:
        print('SELFTEST OK good_code')
    if not nonzero_letter_spacing('paint.letterSpacing = 0.10f'):
        print('SELFTEST_FAIL — letterSpacing ≠ ٠ مااتمسكش')
        ok = False
    else:
        print('SELFTEST OK bad_letterSpacing')
    if nonzero_letter_spacing('paint.letterSpacing = 0f'):
        print('SELFTEST_FAIL — letterSpacing = ٠ اتمسك غلط')
        ok = False
    else:
        print('SELFTEST OK good_letterSpacing')
    if not blind(0):
        print('SELFTEST_FAIL — صفر ملفات مااتمسكش كعمى')
        ok = False
    else:
        print('SELFTEST OK blind_zero_files')
    if blind(5):
        print('SELFTEST_FAIL — ٥ ملفات اتحسبت عمى')
        ok = False
    else:
        print('SELFTEST OK not_blind_with_files')
    return ok


def main():
    # ٢٩ ديسمبر ٢٠٢٦ — **صفر ملفات مقروءة = فشل، مش نجاح.**
    # بوابة بتخضر وهي مش قادرة تقرا أسوأ من مفيش بوابة، لأنها بتشهد على حاجة مش
    # شايفاها (نفس عيب حارس الأرقام الهندية ٢٥ ديسمبر: مجلد فاضي ⇒ hits=0 ⇒ نجاح).
    if not selftest():
        print('QURAN_NO_STRETCH_SELFTEST=FAIL')
        print('QURAN_NO_STRETCH_GATE=FAIL')
        return 2
    print('QURAN_NO_STRETCH_SELFTEST=OK')
    ch, cread = scan_code()
    hits = ch
    print('QURAN_NO_STRETCH_SCANNED code=%d (نص المصدر ما بيتفحصش — التطويل فيه من المصدر مش عيب)' % cread)
    for where, what in hits:
        print('FAIL QURAN_STRETCH %s — %s' % (where, what))
    print('QURAN_NO_STRETCH hits=%d' % len(hits))
    if blind(cread):
        print('QURAN_NO_STRETCH_BLIND — مفيش ولا ملف كود اتقرا؛ الحارس مش شايف حاجة.')
        print('QURAN_NO_STRETCH_GATE=FAIL')
        return 2
    gate = 'FAIL' if hits else 'OK'
    print('QURAN_NO_STRETCH_GATE=%s' % gate)
    try:
        with open('quran-no-stretch-guard.txt', 'w', encoding='utf-8') as f:
            f.write('scanned_code=%d\nhits=%d\nGATE=%s\n'
                    % (cread, len(hits), gate))
    except Exception:
        pass
    return 1 if hits else 0


if __name__ == '__main__':
    sys.exit(main())
