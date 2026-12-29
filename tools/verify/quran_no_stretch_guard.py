#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
حارس: **مفيش تمديد جوه الكلمة في النص القرآني.**

٢٩ ديسمبر ٢٠٢٦ — العيب اللي اتعمل عشانه: صفحة ٢ حفص وصفحة ٦٠٤ شعبة كان فيهم كلمات
بتتقري حروف منفصلة («ٱلنَّاس» → «ا ل ن ا س»). السبب: `MushafLineView.stretchWithKashida`
بتحشر تطويل U+0640 جوه الكلمة عشان توصّل السطر لعرض الصفحة، و`allowKashida` في
`MushafFragment` كان بيتحط `false` ومحدش بيقراه.

الحارس بيفشل البناء لو:
  ١) أي نص قرآني في الحزمة فيه U+0640 (تطويل) **جوه كلمة** — مش في ملف موارِد ولا نص عادي.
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
# ملفات النص القرآني (لا الموارِد ولا التجويد).
QURAN_ASSET = re.compile(r'(quran/.*\.json|quran-glyph/.*\.json|riwayat/mushaf/.*\.json|pages/.*\.json)$')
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


def words_with_tatweel(text):
    """كلمات فيها تطويل جوه حدود الكلمة (مش حرف لوحده)."""
    out = []
    for w in re.split(r'[\s\u00A0]+', text):
        if '\u0640' not in w:
            continue
        # تطويل في أول/آخر الكلمة مش «جوه» — بنعدّه برضه لأنه بيوسّع الكلمة.
        core = w.strip('"\',;:[]{}().؟،')
        if len(core) > 1 and '\u0640' in core:
            out.append(core)
    return out


def scan_assets():
    """يرجّع (hits, عدد الملفات اللي اتقرت فعلًا)."""
    hits = []
    read = 0
    if not os.path.isdir(ASSETS):
        return hits, read
    for dirpath, _, files in os.walk(ASSETS):
        for f in files:
            p = os.path.join(dirpath, f)
            rel = os.path.relpath(p, ASSETS).replace(os.sep, '/')
            if not QURAN_ASSET.search(rel):
                continue
            try:
                txt = open(p, encoding='utf-8').read()
            except Exception:
                continue
            read += 1
            for w in words_with_tatweel(txt)[:50]:
                hits.append((rel, w))
                break
    return hits, read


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
                if nonzero_letter_spacing(line):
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
    if not words_with_tatweel('بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ'):
        print('SELFTEST_FAIL — التطويل جوه الكلمة مااتمسكش')
        ok = False
    else:
        print('SELFTEST OK bad_tatweel')
    if words_with_tatweel('بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ'):
        print('SELFTEST_FAIL — نص سليم اتمسك غلط')
        ok = False
    else:
        print('SELFTEST OK good_text')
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
    ah, aread = scan_assets()
    ch, cread = scan_code()
    hits = ah + ch
    read = aread + cread
    print('QURAN_NO_STRETCH_SCANNED code=%d assets=%d' % (cread, aread))
    for where, what in hits:
        print('FAIL QURAN_STRETCH %s — %s' % (where, what))
    print('QURAN_NO_STRETCH hits=%d' % len(hits))
    if blind(cread):
        print('QURAN_NO_STRETCH_BLIND — مفيش ولا ملف كود اتقرا؛ الحارس مش شايف حاجة.')
        print('QURAN_NO_STRETCH_GATE=FAIL')
        return 2
    if aread == 0:
        print('QURAN_NO_STRETCH_NOTE — مفيش أصول قرآن في الشجرة (المحتوى بيتسحب وقت البناء)؛ '
              'فحص الكود اتعمل، وفحص النص بيتنفّذ في البناء اللي معاه المحتوى.')
    gate = 'FAIL' if hits else 'OK'
    print('QURAN_NO_STRETCH_GATE=%s' % gate)
    try:
        with open('quran-no-stretch-guard.txt', 'w', encoding='utf-8') as f:
            f.write('scanned_code=%d\nscanned_assets=%d\nhits=%d\nGATE=%s\n'
                    % (cread, aread, len(hits), gate))
    except Exception:
        pass
    return 1 if hits else 0


if __name__ == '__main__':
    sys.exit(main())
