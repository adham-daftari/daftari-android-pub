#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""يولّد خريطة «كلمة QPC ← حكم التجويد» لصفحة الخط.

الصفحة اللي بتطلع ١٥ سطر هي `QpcPageView` (خط QPC، رموز PUA، رسم بالكانفس). مش
ممكن نحقن `Spannable` جوّاها لأن الرسم `canvas.drawText` على رموز مش نص. فاللون
بيتغيّر على مستوى **الكلمة**: كل كلمة بتاخد حكمها الغالب، والباقي حبر عادي.

المصادر (كلها في مستودع المحتوى):
  - `quran-library/qpc-hafs-word-by-word.json.gz` — معرّف كل كلمة (نفس ترقيم `f`/`l`
    في `qpc/p<N>.json`) ومعها (سورة، آية، رقم الكلمة).
  - `quran-tajweed/quran-uthmani-tajweed.json` — نص الآية بوسوم `<tajweed class=…>`.

المخرَج: `quran-tajweed/qpc-word-rule.json` — `{"1": "n", …}` (معرّف الكلمة ← حرف
الحكم زي `TajweedStore.CLASS_TO_RULE`). الكلمة اللي ملهاش حكم مش موجودة في الملف.

الاستخدام:
    python3 tools/gen_qpc_word_rules.py --dd /workspace/dd
"""
import argparse
import collections
import difflib
import gzip
import json
import os
import re
import sys

TAG_OPEN = re.compile(r'<tajweed class=([^>]*)>')
MARK = '\u06de'          # ۞ علامة حزب، في QPC ملزوقة بأول كلمة
AR_DIGITS = set('٠١٢٣٤٥٦٧٨٩')

CLASS_TO_RULE = {
    "ham_wasl": 'h', "slnt": 's', "laam_shamsiyah": 'l',
    "madda_normal": 'n', "madda_permissible": 'p', "madda_necessary": 'm',
    "qalaqah": 'q', "madda_obligatory": 'o', "ikhafa_shafawi": 'c',
    "ikhafa": 'f', "idgham_shafawi": 'w', "iqlab": 'i',
    "idgham_ghunnah": 'a', "idgham_wo_ghunnah": 'u',
    "idgham_mutajanisayn": 'd', "idgham_mutaqaribayn": 'b', "ghunnah": 'g',
}

# ترتيب الأقوى عند التعادل — الحكم اللي بيغيّر النطق أكتر بياخد الكلمة.
PRIORITY = ['m', 'o', 'p', 'q', 'i', 'w', 'a', 'u', 'd', 'b', 'c', 'f', 'g', 'n', 'h', 'l', 's']


def parse_tagged(tagged):
    """نص نضيف + spans (حكم، بداية، نهاية) — نفس منطق `TajweedStore.parseTagged`."""
    out = []
    spans = []
    i = 0
    open_rule = None
    open_at = 0
    while i < len(tagged):
        if tagged.startswith('<tajweed class=', i):
            end = tagged.find('>', i)
            if end < 0:
                break
            cls = tagged[i + 15:end].strip().strip('"\'')
            open_rule = CLASS_TO_RULE.get(cls)
            open_at = len(out)
            i = end + 1
        elif tagged.startswith('</tajweed>', i):
            if open_rule is not None and len(out) > open_at:
                spans.append((open_rule, open_at, len(out)))
            open_rule = None
            i += 10
        else:
            ch = tagged[i]
            if ch not in '\u200c\u200d':
                out.append(ch)
            i += 1
    return ''.join(out), spans


def words_with_offsets(text):
    """كلمات النص مع مداها في النص."""
    res = []
    start = None
    for i, ch in enumerate(text):
        if ch == ' ':
            if start is not None:
                res.append((start, i))
                start = None
        elif start is None:
            start = i
    if start is not None:
        res.append((start, len(text)))
    return res


def letters(s):
    """الحروف بس — للمقارنة بين نسختين إملائيتين."""
    return ''.join(ch for ch in s if '\u0621' <= ch <= '\u064a' or ch == '\u0671')


def norm_word(w):
    return w.replace(MARK, '').strip()


def dominant(spans, lo, hi):
    """الحكم اللي بيغطي أكبر عدد حروف في المدى [lo, hi)."""
    best = None
    best_key = None
    for rule, a, b in spans:
        overlap = min(hi, b) - max(lo, a)
        if overlap <= 0:
            continue
        key = (overlap, -PRIORITY.index(rule) if rule in PRIORITY else -99)
        if best_key is None or key > best_key:
            best, best_key = rule, key
    return best


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--dd', default='/workspace/dd')
    ap.add_argument('--out', default=None)
    args = ap.parse_args()
    dd = args.dd
    out_path = args.out or os.path.join(dd, 'quran-tajweed', 'qpc-word-rule.json')

    wb = json.load(gzip.open(os.path.join(dd, 'quran-library', 'qpc-hafs-word-by-word.json.gz'),
                             'rt', encoding='utf-8'))
    tj = json.load(open(os.path.join(dd, 'quran-tajweed', 'quran-uthmani-tajweed.json'),
                        encoding='utf-8'))['ayahs']

    by_ayah = collections.defaultdict(list)
    for key, v in wb.items():
        by_ayah[(v['surah'], v['ayah'])].append(v)

    out = {}
    exact = shifted = empty = 0
    for key in sorted(by_ayah, key=lambda k: (int(k[0]), int(k[1]))):
        ws = sorted(by_ayah[key], key=lambda v: int(v['word']))
        # كلمة رقم الآية (٤٦ مثلاً) مش كلمة نص — آخر عنصر.
        texts = [w['text'] for w in ws]
        if texts and all(c in AR_DIGITS for c in texts[-1]):
            ws = ws[:-1]
            texts = texts[:-1]
        texts = [norm_word(t) for t in texts]
        tagged = tj.get('%s:%s' % key, '')
        if not tagged:
            empty += len(ws)
            continue
        ttext, spans = parse_tagged(tagged)
        tw = words_with_offsets(ttext)
        tw_text = [norm_word(ttext[a:b]) for a, b in tw]
        tw_text = [t for t in tw_text if t]
        if not spans:
            empty += len(ws)
            continue
        if len(tw) == len(texts):
            mapping = list(range(len(tw)))
            exact += 1
        else:
            # إملاء مختلف: نطابق الحروف بالترتيب ونحافظ على الترتيب.
            a = [letters(t) for t in texts]
            b = [letters(t) for t in tw_text]
            sm = difflib.SequenceMatcher(a=a, b=b, autojunk=False)
            mapping = [None] * len(texts)
            for tag, i1, i2, j1, j2 in sm.get_opcodes():
                if tag == 'equal':
                    for d in range(i2 - i1):
                        mapping[i1 + d] = j1 + d
                else:
                    for i in range(i1, i2):
                        j = j1 + (i - i1)
                        if j < len(tw):
                            mapping[i] = j
            shifted += 1
        for idx, w in enumerate(ws):
            j = mapping[idx] if idx < len(mapping) else None
            if j is None or j >= len(tw):
                continue
            lo, hi = tw[j]
            rule = dominant(spans, lo, hi)
            if rule:
                out[str(w['id'])] = rule

    doc = {
        'v': 1,
        'note': 'كلمة QPC ← حكم التجويد الغالب. مولَّد بـtools/gen_qpc_word_rules.py',
        'source': 'qpc-hafs-word-by-word.json.gz + quran-uthmani-tajweed.json',
        'count': len(out),
        'rules': out,
    }
    with open(out_path, 'w', encoding='utf-8') as f:
        json.dump(doc, f, ensure_ascii=False, separators=(',', ':'), sort_keys=False)
    print('ayahs_exact=%d ayahs_remapped=%d words_skipped=%d words_colored=%d size=%dKB'
          % (exact, shifted, empty, len(out), os.path.getsize(out_path) // 1024))


if __name__ == '__main__':
    sys.exit(main())
