#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: **البسملة تترسم مرة واحدة** في صفحة المصحف.

٢٦ ديسمبر ٢٠٢٦ — **العيب اللي اتقاس:** لقطة `MushafFragment-riwayah=warsh` فيها
بسملتين: واحدة بخط ورش فوق شريط «الفاتحة»، وواحدة تحته.

السبب مقيس من ملفات المحتوى: في ورش/قالون/السوسي/الدوري `ayah_starts[0] = 4`،
يعني البسملة **مش محسوبة آية**؛ هي كلمات ٠..٣ وبتتسحب كسطر نص عادي
(`line_starts = [0, 4, …]`). و`firstAyahIsBasmalah(1)` بيرجّع false عندهم لأن
آية ١ هي «الحمد لله»، فالكود كان بيضيف سطر بسملة تاني بعد شريط العنوان.
وفي حفص/شعبة/قنبل/البزي `ayah_starts[0] = 0` والبسملة هي آية ١، فالشرط بيمنع
الإضافة وبيطلع سطر واحد.

القاعدة: صفحة واحدة ما تترسمش فيها البسملة مرتين — لا سطر نص + سطر مضاف، ولا
سطرين مضافين. الشرط في الكود لازم يشوف السطر اللي فات، والبيانات لازم تشهد إن
سطر البسملة موجود أصلًا.

الاستخدام:
    python3 tools/verify/check_basmalah_once.py [--assets app/src/main/assets]
    python3 tools/verify/check_basmalah_once.py --selftest
"""
import argparse
import glob
import json
import os
import re
import sys

SRC = 'app/src/main/java/com/daftari/app/quran/Riwayah.kt'
SKIP_NO_ASSETS = 'BASMALAH_ONCE SKIP — مفيش assets محليًا (بتتنسخ في CI)'


def _basmalah_once(d, rid):
    """(drawn, first_is_b, line0_is_b, injected) لصفحة ١ في ملف رواية."""
    words = d.get('words') or []
    if len(words) < 5:
        return None
    b = words[0:4]
    ay = d.get('ayah_starts') or []
    ls = d.get('line_starts') or []
    ps = d.get('page_starts') or []
    surahs = d.get('surahs') or []
    sfa = d.get('surah_first_ayah') or [x.get('first_ayah') for x in surahs]
    hb = d.get('surah_has_basmalah') or [x.get('has_basmalah') for x in surahs]
    if not ay or not sfa or (not ls and not ps):
        return None
    w = ay[sfa[0]] if sfa and sfa[0] < len(ay) else -1
    end = ay[1] if len(ay) > 1 else len(words)
    first_is_b = (w >= 0 and end - w == 4 and words[w:w + 4] == b)
    if ls:
        line0 = words[ls[0]:ls[1]] if len(ls) > 1 else words[ls[0]:]
        line0_is_b = line0 == b
    else:
        # ملف من غير تقطيع أسطر مطبوع: الصفحة كلها سطر واحد (نفس سلوك linesOf في Kotlin).
        start = ps[0]
        line0_is_b = words[start:start + 4] == b
    injected = bool(hb and hb[0]) and not first_is_b and not line0_is_b
    drawn = (1 if line0_is_b else 0) + (1 if injected else 0)
    return drawn, first_is_b, line0_is_b, injected


def check(assets, src=SRC):
    rc = 0
    files = sorted(glob.glob(os.path.join(assets, 'riwayat', 'mushaf', '*.json')))
    if not files:
        print(SKIP_NO_ASSETS)
    for f in files:
        rid = os.path.basename(f)[:-5]
        try:
            d = json.load(open(f, encoding='utf-8'))
        except Exception as e:
            print('BASMALAH_ONCE ERROR id=%s قراءة الملف: %s' % (rid, e))
            rc = 1
            continue
        r = _basmalah_once(d, rid)
        if r is None:
            print('BASMALAH_ONCE ERROR id=%s الملف ناقص حقول (words/ayah_starts/line_starts/surah_first_ayah)' % rid)
            rc = 1
            continue
        drawn, first_is_b, line0_is_b, injected = r
        print('BASMALAH_ONCE id=%s ay1_is_basmalah=%d line0_is_basmalah=%d injected=%d drawn=%d'
              % (rid, 1 if first_is_b else 0, 1 if line0_is_b else 0, 1 if injected else 0, drawn))
        if drawn != 1:
            print('BASMALAH_ONCE FAIL id=%s الصفحة ١ فيها البسملة %d مرة' % (rid, drawn))
            rc = 1
    # شرط الكود: الإضافة لازم تشوف السطر اللي فات، والمقارنة لازم تكون على الكلمات الخام.
    try:
        s = open(src, encoding='utf-8').read()
    except Exception as e:
        print('BASMALAH_ONCE ERROR مش لاقي %s: %s' % (src, e))
        return 1
    body = s.split('fun pageLinesWithSurahHeads', 1)
    if len(body) < 2:
        print('BASMALAH_ONCE FAIL مش لاقي pageLinesWithSurahHeads في %s' % src)
        return 1
    body = body[1].split('\n    fun ', 1)[0]
    if '!prevWasBasmalah' not in body:
        print('BASMALAH_ONCE FAIL سطر البسملة المضاف مش بيتشاور مع السطر اللي فاته (!prevWasBasmalah ناقص)')
        rc = 1
    if not re.search(r'prevWasBasmalah\s*=\s*bwords\.isNotEmpty\(\)\s*&&\s*raw\s*==\s*bwords', body):
        print('BASMALAH_ONCE FAIL prevWasBasmalah مش بيتحسب من كلمات السطر الخام')
        rc = 1
    if rc == 0:
        print('BASMALAH_ONCE OK files=%d' % len(files))
    return rc


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    mus = os.path.join(d, 'riwayat', 'mushaf')
    os.makedirs(mus)
    b = ['بسم', 'الله', 'الرحمن', 'الرحيم']
    words = b + ['الحمد', 'لله', 'رب', 'العالمين']
    # سليم: البسملة سطر لوحدها وآية ١ مش البسملة → المفروض ما يتضافش سطر تاني
    good = {
        'words': words,
        'ayah_starts': [4, 8],
        'line_starts': [0, 4, 8],
        'surah_first_ayah': [0, 1],
        'surah_has_basmalah': [True, True],
    }
    json.dump(good, open(os.path.join(mus, 'good.json'), 'w', encoding='utf-8'), ensure_ascii=False)
    src = os.path.join(d, 'Riwayah.kt')
    open(src, 'w', encoding='utf-8').write(
        'fun pageLinesWithSurahHeads(p: Int) {\n'
        '        if (hb && !prevWasBasmalah) {}\n'
        '        prevWasBasmalah = bwords.isNotEmpty() && raw == bwords\n'
        '    }\n')
    rc_good = check(d, src)
    print('BASMALAH_ONCE_SELFTEST good=%s (لازم 0)' % rc_good)
    # مكسور في الكود: الشرط اتشال → لازم يحمر
    open(src, 'w', encoding='utf-8').write(
        'fun pageLinesWithSurahHeads(p: Int) {\n'
        '        if (hb) {}\n'
        '        prevWasBasmalah = bwords.isNotEmpty() && raw == bwords\n'
        '    }\n')
    rc_src = check(d, src)
    print('BASMALAH_ONCE_SELFTEST broken_src=%s (لازم 1)' % rc_src)
    # مكسور في البيانات: سطر البسملة مش سطر لوحده → الرسم بيطلّع 0
    bad = dict(good)
    bad['ayah_starts'] = [0, 4]
    bad['line_starts'] = [0, 3, 8]
    json.dump(bad, open(os.path.join(mus, 'bad.json'), 'w', encoding='utf-8'), ensure_ascii=False)
    open(src, 'w', encoding='utf-8').write(
        'fun pageLinesWithSurahHeads(p: Int) {\n'
        '        if (hb && !prevWasBasmalah) {}\n'
        '        prevWasBasmalah = bwords.isNotEmpty() && raw == bwords\n'
        '    }\n')
    rc_data = check(d, src)
    print('BASMALAH_ONCE_SELFTEST broken_data=%s (لازم 1)' % rc_data)
    ok = (rc_good == 0 and rc_src == 1 and rc_data == 1)
    print('BASMALAH_ONCE_SELFTEST=%s' % ('OK' if ok else 'FAIL'))
    return 0 if ok else 1


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--assets', default='app/src/main/assets')
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args(argv)
    if a.selftest:
        return selftest()
    return check(a.assets)


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
