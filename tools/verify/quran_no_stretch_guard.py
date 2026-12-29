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
    hits = []
    if not os.path.isdir(ASSETS):
        return hits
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
            for w in words_with_tatweel(txt)[:50]:
                hits.append((rel, w))
                break
    return hits


def scan_code():
    hits = []
    if not os.path.isdir(SRC):
        return hits
    for dirpath, _, files in os.walk(SRC):
        for f in files:
            if not QURAN_CODE.search(f):
                continue
            p = os.path.join(dirpath, f)
            rel = os.path.relpath(p, ROOT)
            lines = open(p, encoding='utf-8').read().split('\n')
            for i, line in enumerate(lines, 1):
                if nonzero_letter_spacing(line):
                    window = '\n'.join(lines[max(0, i - 2):i])
                    if ALLOW.search(window):
                        continue
                    hits.append(('%s:%d' % (rel, i), line.strip()[:80]))
    return hits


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
    return ok


def main():
    if not selftest():
        print('QURAN_NO_STRETCH_SELFTEST=FAIL')
        return 2
    print('QURAN_NO_STRETCH_SELFTEST=OK')
    hits = scan_assets() + scan_code()
    for where, what in hits:
        print('FAIL QURAN_STRETCH %s — %s' % (where, what))
    print('QURAN_NO_STRETCH hits=%d' % len(hits))
    print('QURAN_NO_STRETCH_RESULT=%s' % ('FAIL' if hits else 'OK'))
    return 1 if hits else 0


if __name__ == '__main__':
    sys.exit(main())
