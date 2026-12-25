#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""بوابة الشظية: كل مسار في `routes.txt` لازم يكون له سطر `VERDICT` في `VERDICT.txt`.

٢٣ ديسمبر ٢٠٢٦ — **العيب اللي الرن ٥١٣٧٦٩٠٥٨٥٣ كشفه:** `route_shots.sh` بقى بيكتب
`routes.txt` بصيغة `000|AdhkarSections` (رقم ثابت + اسم) بعد ما الشظية اتقسمت،
والبوابة كانت بتدوّر على `^VERDICT 000|AdhkarSections ` — وده مابيطابقش ولا سطر.
النتيجة: **الشظية بتقول `SHARD_INCOMPLETE missing=124` وهي مصوّرة كل مساراتها**،
والجوب بيبقى أحمر رغم إن الشغل كامل. الحارس اللي بيقول فشل وهو ناجح أسوأ من مفيش حارس:
بيخلّي الناس تعلّم النجاح `error` عشان الرن يعدّي.

القاعدة اللي بيحميها: **«مسار في القايمة ومفيش له حكم = الشظية ما وصلتلوش»** — مش
«اتجرّب وفشل». الفرق بينهم إن الأول بيتعاد، والتاني بيتكتب في الـCSV بسبب.

الاستخدام:
  python3 tools/verify/shard_gate.py OUT_DIR      # يطبع SHARD_COMPLETE / SHARD_INCOMPLETE
  python3 tools/verify/shard_gate.py --selftest   # لازم يفشل أحمر على نقص حقيقي
"""
import os
import re
import sys
import tempfile


def bare(route_line):
    """`000|AdhkarSections` → `AdhkarSections`. الاسم بس هو اللي بيتقارن.

    ٢٦ ديسمبر ٢٠٢٦ — **البوابة كانت بتشيل كل حاجة قبل أول `|`.** مسارات الزيادة
    (`EXTRA_SENT`) اسمها `MushafFragment|riwayah=qalun` **من غير رقم**، فكانت بتتحوّل
    لـ`riwayah=qalun` وما بتطابقش مفتاح الـVERDICT (`MushafFragment|riwayah=qalun`).
    النتيجة: جولة `r618j` شارد ١ قالت `SHARD_INCOMPLETE missing=2` والمسارين مصوّرين
    وسليمين في نفس اللوج. **الرقم الصريح بس هو اللي بيتشال.**
    """
    line = route_line.strip()
    if not line:
        return ''
    head, sep, tail = line.partition('|')
    if sep and head.strip().isdigit():
        return tail.strip()
    return line


def read_routes(path):
    out = []
    with open(path, encoding='utf-8') as fh:
        for line in fh:
            r = bare(line)
            if r:
                out.append(r)
    return out


def read_verdicts(path):
    seen = set()
    if not os.path.isfile(path):
        return seen
    with open(path, encoding='utf-8') as fh:
        for line in fh:
            m = re.match(r'VERDICT (\S+) (\S+)', line.strip())
            if m:
                seen.add(m.group(1))
    return seen


def gate(out_dir):
    routes = read_routes(os.path.join(out_dir, 'routes.txt'))
    verdicts = read_verdicts(os.path.join(out_dir, 'VERDICT.txt'))
    missing = [r for r in routes if r not in verdicts]
    if missing:
        print('SHARD_INCOMPLETE missing=%d routes=%s' % (len(missing), ' '.join(missing)))
        return 1
    print('SHARD_COMPLETE routes=%d' % len(routes))
    return 0


def selftest():
    """الحارس لازم يفشل في الحمرة قبل ما يتّقى بيه.

    الحالة الحمرا الحقيقية اللي حصلت: `routes.txt` بصيغة `idx|route` والشظية مصوّرة
    كل حاجة. الحارس القديم قال `missing=124`. الجديد لازم يقول `SHARD_COMPLETE`.
    """
    ok = True
    with tempfile.TemporaryDirectory() as d:
        routes = ['000|AdhkarSections', '004|Quran078', '008|PrayerPlusFragment']
        with open(os.path.join(d, 'routes.txt'), 'w', encoding='utf-8') as fh:
            fh.write('\n'.join(routes) + '\n')
        with open(os.path.join(d, 'VERDICT.txt'), 'w', encoding='utf-8') as fh:
            fh.write('VERDICT AdhkarSections ok TEXTS=[الأذكار]\n')
            fh.write('VERDICT Quran078 ok TEXTS=[اضغط احسب]\n')
        # (١) ناقص مسار واحد → لازم يفشل
        rc = gate(d)
        if rc != 1:
            print('GATE_SELFTEST_FAIL: ناقص مسار والبوابة عدّت (rc=%d)' % rc)
            ok = False
        # (٢) كمل المسار → لازم يعدّي، ومهما كانت صيغة routes.txt
        with open(os.path.join(d, 'VERDICT.txt'), 'a', encoding='utf-8') as fh:
            fh.write('VERDICT PrayerPlusFragment ok TEXTS=[تذكيرات]\n')
        rc = gate(d)
        if rc != 0:
            print('GATE_SELFTEST_FAIL: كل المسارات مصوّرة والبوابة فشلت (rc=%d)' % rc)
            ok = False
        # (٣) الصيغة القديمة (اسم بلا رقم) لازم تشتغل برضه
        with open(os.path.join(d, 'routes.txt'), 'w', encoding='utf-8') as fh:
            fh.write('AdhkarSections\nQuran078\nPrayerPlusFragment\n')
        rc = gate(d)
        if rc != 0:
            print('GATE_SELFTEST_FAIL: routes.txt بلا أرقام والبوابة فشلت (rc=%d)' % rc)
            ok = False
        # (٤) ٢٦ ديسمبر ٢٠٢٦ — اسم المسار نفسه فيه `|` (مسارات الزيادة): لازم يتطابق كامل.
        # الحالة الحمرا الحقيقية: `MushafFragment|riwayah=qalun` اتصوّر وحكمه `ok`،
        # والبوابة قالت ناقص لأنه اتقصّ لـ`riwayah=qalun`.
        with open(os.path.join(d, 'routes.txt'), 'w', encoding='utf-8') as fh:
            fh.write('MushafFragment|riwayah=qalun\n')
        with open(os.path.join(d, 'VERDICT.txt'), 'w', encoding='utf-8') as fh:
            fh.write('VERDICT MushafFragment|riwayah=qalun ok TEXTS=[آل عمران]\n')
        rc = gate(d)
        if rc != 0:
            print('GATE_SELFTEST_FAIL: اسم مسار فيه | اتصوّر والبوابة قالت ناقص (rc=%d)' % rc)
            ok = False
    if ok:
        print('GATE_SELFTEST=OK')
    return 0 if ok else 1


def main(argv):
    if '--selftest' in argv:
        return selftest()
    out_dir = argv[0] if argv else 'route-shots'
    return gate(out_dir)


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
