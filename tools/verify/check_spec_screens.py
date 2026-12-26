#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: **شاشة المستخدم ما تعرضش مواصفة بناء**.

٢٦ ديسمبر ٢٠٢٦ — **العيب اللي اتقاس:** سبع شاشات كانت في شبكة الأبواب
(`design/placement.json`) ونصها المعروض معمار كود أو مواصفة بناء:
`Itm255` («MainActivity — نقطة واحدة للانتقال») · `Itm0251` («build/<باب>/ +
فحص في tools/verify») · `Itm111` («خطوات البناء من build.md») · `Sys142`
(«baseline.prof — غائب») · `Sys124` («ChangeBounds … 240 ms») · `Itm145`
(«القالب جاهز … الحقل/المعنى») · `Itm105` («مفيش كود يظهر للمستخدم»).

الشيلان من `placement.json` بيخفيهم عن المستخدم، **بس مش بيمنعهم يرجعوا**: الشاشة
بتفضل في `Routes.open`، وأي حد يضيف سطر في الشبكة بعد شهر بيرجّعها. الحارس هنا
بيربط الاتنين: **موجودة في الشبكة + نصها فيه أثر كود = فشل.**

الأثر بيتقاس على **النص المعروض** (شجرة الجولة)، مش على الكود.

الاستخدام:
    python3 tools/verify/check_spec_screens.py --xml route-shots --placement app/src/main/assets/design/placement.json
    python3 tools/verify/check_spec_screens.py --selftest
"""
import argparse
import glob
import json
import os
import re
import sys

# آثار الكود/المواصفة في نص معروض للمستخدم.
MARKERS = (
    'build/', 'tools/verify', '.kt', 'canPublish', 'ctx)', 'BuildConfig',
    'daftari-data', 'Publish.', 'Materials.', 'assets/', 'files/q', 'dexopt',
    'baseline.pro', 'Routes.', 'README.md', 'ChangeBounds', 'attachBaseContext',
)
# ٢٦ ديسمبر ٢٠٢٦ — **`.json` اتشال من العلامات بعد إيجابية كاذبة مقاسة:** `Sys301` بيعرض
# «المصدر: fawazahmed0/hadith-api (ara-muslim.json)» — ده **سند** المستخدم طلبه بنفسه،
# مش مسار داخلي. العلامة اللي بتصطاد السند بتعلّم الناس يتجاهلوا الحارس.


def reachable(placement_path):
    """معرّفات الشاشات اللي المستخدم بيوصلها من شبكة الأبواب/البحث."""
    try:
        d = json.load(open(placement_path, encoding='utf-8'))
    except Exception:
        return None
    # ٢٦ ديسمبر ٢٠٢٦ — `hidden: true` = موجودة في الملف ومش معروضة في الشبكة
    # (`Doors.kt` بيتخطاها). الحارس بيفحص اللي المستخدم بيشوفه فعلًا.
    return {s.get('id') for s in (d.get('screens') or [])
            if s.get('id') and not s.get('hidden')}


def check(xml_dir, placement_path):
    reach = reachable(placement_path)
    if reach is None:
        print('SPEC_SCREENS UNMEASURED — مش قادر أقرا placement: %s' % placement_path)
        return 2
    hits = []
    for x in sorted(glob.glob(os.path.join(xml_dir, '**', '*.xml'), recursive=True)):
        rid = os.path.basename(x)[:-4].split('-')[0]
        if rid not in reach:
            continue
        try:
            s = open(x, encoding='utf-8', errors='replace').read()
        except Exception:
            continue
        texts = re.findall(r'text="([^"]*)"', s)
        joined = ' | '.join(texts)
        got = [m for m in MARKERS if m in joined]
        if got:
            hits.append((rid, got, joined[:90]))
    if hits:
        print('SPEC_SCREENS hits=%d reachable=%d' % (len(hits), len(reach)))
        for rid, got, t in hits[:40]:
            print('  SPEC_SCREEN_HIT %-24s %-28s %s' % (rid, ','.join(got), t))
        print('SPEC_SCREENS_GATE=FAIL — شاشة في شبكة المستخدم ونصها مواصفة بناء')
        return 1
    print('SPEC_SCREENS hits=0 reachable=%d' % len(reach))
    print('SPEC_SCREENS_GATE=PASS')
    return 0


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    pl = os.path.join(d, 'placement.json')
    xd = os.path.join(d, 'xml')
    os.makedirs(xd)
    # السبعة اللي اتشالوا: لو رجعوا للشبكة، الحارس لازم يحمر.
    json.dump({'screens': [{'id': i} for i in
                           ('Itm255', 'Itm0251', 'Itm111', 'Sys142', 'Sys124', 'Itm145', 'Itm105')]},
              open(pl, 'w', encoding='utf-8'), ensure_ascii=False)
    for i in ('Itm255', 'Itm0251', 'Itm111', 'Sys142', 'Sys124', 'Itm145', 'Itm105'):
        open(os.path.join(xd, i + '.xml'), 'w', encoding='utf-8').write(
            '<hierarchy><node text="شاشات جديدة في build/<باب>/ + فحص في tools/verify"/></hierarchy>')
    rc_bad = check(xd, pl)
    print('SPEC_SCREENS_SELFTEST seven_back_on_grid=%s (لازم 1)' % rc_bad)
    # شاشة سليمة في الشبكة: تعدّي
    json.dump({'screens': [{'id': 'PrayCaution'}]}, open(pl, 'w', encoding='utf-8'), ensure_ascii=False)
    open(os.path.join(xd, 'PrayCaution.xml'), 'w', encoding='utf-8').write(
        '<hierarchy><node text="كل حكم بيتعرض ومعه شرطه ومصدره"/></hierarchy>')
    rc_ok = check(xd, pl)
    print('SPEC_SCREENS_SELFTEST clean_reachable=%s (لازم 0)' % rc_ok)
    # نفس النص على شاشة **مش** في الشبكة: تعدّي (الشاشة موجودة في الكود بس مش للمستخدم)
    json.dump({'screens': []}, open(pl, 'w', encoding='utf-8'), ensure_ascii=False)
    rc_off = check(xd, pl)
    print('SPEC_SCREENS_SELFTEST unreachable=%s (لازم 0)' % rc_off)
    ok = (rc_bad == 1 and rc_ok == 0 and rc_off == 0)
    print('SPEC_SCREENS_SELFTEST=%s' % ('OK' if ok else 'FAIL'))
    return 0 if ok else 1


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--xml')
    ap.add_argument('--placement', default='app/src/main/assets/design/placement.json')
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args(argv)
    if a.selftest:
        return selftest()
    if not a.xml:
        print('SPEC_SCREENS SKIP — مفيش --xml')
        return 0
    return check(a.xml, a.placement)


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
