#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: إحالة الحديث في `adhkar.json` تطابق `adhkar_sources.json`.

١ يناير ٢٠٢٧ — كان في `adhkar.json` ٣٨ رقم بخاري بترقيم wikisource (مش سنّة.كوم)،
وكل واحد كان بيفتح حديث تاني. السبب إن المرجع مكتوب في **مكانين**: `adhkar.json`
جوه `source`، و`adhkar_sources.json` جوه `refs[]` — ومحدش بيقارنهم.

**قرار صاحب المشروع (١ يناير ٢٠٢٧): `adhkar.json` هو مصدر النص، و`adhkar_sources.json`
هو مصدر الإسناد. ممنوع توليد `adhkar.json` من `adhkar_sources`** — النص مش موجود في
`sources` خالص. فالحل الوحيد إن الاتنين يتقارنوا في البناء، وده اللي بيعمله الحارس ده.

بيتخطّى عن قصد (بسبب مكتوب، مش تسامح):
  - `source.book == "حصن المسلم"` — ده ترقيم الكتاب نفسه (islamhouse ٢٥٢٢) مش إحالة حديث.
  - `refs[0].kind != "hadith"` — آية أو أثر، مش حديث.
  - `refs` فاضي — مفيش إسناد يتقارن بيه.

الاستخدام:
    python3 tools/verify/check_adhkar_refs.py
    python3 tools/verify/check_adhkar_refs.py --selftest
"""
import json
import os
import sys

ASSETS = 'app/src/main/assets/library2'


def load(root):
    a = json.load(open(os.path.join(root, 'adhkar.json'), encoding='utf-8'))
    s = json.load(open(os.path.join(root, 'adhkar_sources.json'), encoding='utf-8'))
    entries = {e['id']: e for g in a.get('groups', []) for e in g.get('entries', [])}
    return entries, s.get('items', {})


def compare(entries, sources):
    ok, bad, skipped = 0, [], {'hisn_book': 0, 'not_hadith': 0, 'no_ref': 0}
    for i in sorted(set(entries) & set(sources)):
        src = entries[i].get('source') or {}
        refs = sources[i].get('refs') or []
        r0 = refs[0] if refs else None
        if not r0:
            skipped['no_ref'] += 1
            continue
        if r0.get('kind') != 'hadith':
            skipped['not_hadith'] += 1
            continue
        if str(src.get('book', '')).strip() == 'حصن المسلم':
            skipped['hisn_book'] += 1
            continue
        n1, n2 = str(src.get('number', '')).strip(), str(r0.get('number', '')).strip()
        # ١ يناير ٢٠٢٧ — **المتغيّر مش اختلاف.** `adhkar_sources` بيكتب `2723.01` و`adhkar`
        # بيكتب `2723`: نفس الحديث، والتفرّعة في `sources` بس. المقارنة بالجزء الصحيح،
        # والمتغيّر يفضل في `sources` زي ما هو. ده تصحيح مقارنة، مش تسامح.
        def core(x):
            return x.split('.')[0].strip()
        if core(n1) == core(n2):
            ok += 1
        else:
            bad.append((i, src.get('book'), n1, r0.get('book'), n2))
    return ok, bad, skipped


def selftest():
    e = {'x': {'source': {'book': 'البخاري', 'number': 6323}},
         'y': {'source': {'book': 'البخاري', 'number': 5964}},
         'z': {'source': {'book': 'حصن المسلم', 'number': 45}},
         'w': {'source': {'book': 'البخاري', 'number': 1}}}
    s = {'x': {'refs': [{'kind': 'hadith', 'book': 'صحيح البخاري', 'number': '6323'}]},
         'y': {'refs': [{'kind': 'hadith', 'book': 'صحيح البخاري', 'number': '6323'}]},
         'z': {'refs': [{'kind': 'hadith', 'book': 'سنن أبي داود', 'number': '873'}]},
         'w': {'refs': [{'kind': 'quran', 'book': 'القرآن', 'number': '1'}]}}
    ok, bad, sk = compare(e, s)
    assert ok == 1, ok
    assert [b[0] for b in bad] == ['y'], bad
    assert sk['hisn_book'] == 1 and sk['not_hadith'] == 1, sk
    print('ADHKAR_REFS_SELFTEST OK — المطابق بيعدّي، المختلف بيحمر، والتخطّي بسبب مكتوب.')
    return 0


def main():
    if '--selftest' in sys.argv:
        return selftest()
    root = ASSETS
    if not os.path.isdir(root):
        # الأصول بتتجمّع وقت البناء من daftari-data. غيابها = الحارس مش قادر يقرا،
        # والحارس اللي بيسكت = حارس بيكذب. فبيحمر.
        print('ADHKAR_REFS FAIL — مجلد الأصول مش موجود (%s). الحارس لازم يقرا المحتوى.' % root)
        return 1
    entries, sources = load(root)
    ok, bad, skipped = compare(entries, sources)
    print('ADHKAR_REFS matched=%d mismatched=%d skipped_hisn=%d skipped_not_hadith=%d skipped_no_ref=%d'
          % (ok, len(bad), skipped['hisn_book'], skipped['not_hadith'], skipped['no_ref']))
    for b in bad:
        print('ADHKAR_REFS_MISMATCH %s adhkar=%s %s · sources=%s %s' % b)
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(main())
