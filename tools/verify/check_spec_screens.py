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

٢٦ ديسمبر ٢٠٢٦ — **الحارس كان أعمى عن صنف كامل.** النسخة الأولى كانت قايمة سلاسل
حرفية (`.kt` · `build/` · `tools/verify` …)، ففاتها ست شاشات بيوصلها المستخدم ونصها
مواصفة: `Quran074` (اسم ملف `masarat.csv`) · `Quran03` («بيحتاج سطرين في
MushafFragment») · `ChangelogScreen` (`parity.json`) · `Lib-tafsir_sura`
(`tafsir/ik_000.json`) · `Sys139` (`MainActivity.show()`) · `Sys317`
(`Content.visible`). **الدرس: قايمة أسماء بتفوّت الأسماء اللي لسه ما اتكتبتش.**
بقى فيه نمطين بيغطوا الصنف كله:
  * **`اسم.امتداد`** — أي مسار ملف بأي امتداد.
  * **`CamelCase` جوه جملة عربية** — أي اسم كلاس/دالة (حرف كبير جوّه الكلمة).

**والاستثناء على السطر مش على العلامة** (٢٦ ديسمبر ٢٠٢٦): `Sys301` بيعرض
«المصدر: fawazahmed0/hadith-api (ara-muslim.json)» — ده **إسناد** المستخدم طلبه،
والملف جزء من اسم المصدر. الاستثناء بيشتغل على السطر اللي فيه `المصدر:` أو
`الإسناد:` **بنقطتين** — يعني سطر إسناد صريح، مش أي سطر فيه كلمة «مصدر».
(`Sys317` فيها «سؤال بلا مصدر ما بيظهرش» — من غير نقطتين، فبتفضل متفحوصة.)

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

# آثار الكود/المواصفة في نص معروض للمستخدم (أسماء حرفية).
MARKERS = (
    'build/', 'tools/verify', '.kt', 'canPublish', 'ctx)', 'BuildConfig',
    'daftari-data', 'Publish.', 'Materials.', 'assets/', 'files/q', 'dexopt',
    'baseline.pro', 'Routes.', 'README.md', 'ChangeBounds', 'attachBaseContext',
    '.json', '.csv', '.gradle', '.xml', '.db', 'MainActivity', 'Content.visible',
    'MushafFragment',
    # ٢٦ ديسمبر ٢٠٢٦ — **الدفعة التانية من الصنف نفسه.** الأربعتاشر اللي فضو بعد توسيع
    # العلامات كان فيهم نصوص مواصفة بصيغة تانية (كلام عن الكود مش اسم منه):
    # `manifest:` · `androidx.` · `res/` · «المانيفست» · «ملف مش ملفي» · «مش في الدفعة دي» · `insets`.
    # القاعدة اللي اتقررت: **نوسّع الحارس قبل ما نصلّح، عشان الشكل اللي في الشاشة بعد
    # التصليح ما يرجعش من باب تاني.** (مش بنحط «الدفعة» لوحدها: في شاشات الفلوس معناها
    # القسط، مش دفعة بناء. ومش بنحط «كود» لوحدها: بتظهر في محتوى مش مواصفة.)
    'manifest:', 'androidx.', 'res/', 'insets',
    'المانيفست', 'ملف مش ملفي', 'مش في الدفعة دي',
)

# نمط ١: أي `اسم.امتداد` — مسار ملف أو اسم ملف بأي امتداد (مش بس اللي فاتت).
RE_FILE = re.compile(r'[A-Za-z_][\w./-]*\.(?:json|csv|kt|kts|gradle|pro|xml|db|md|txt|yml|yaml|html|js|py|sh|apk|so|sql)\b')
# نمط ٢: CamelCase / snake_case جوه جملة عربية = اسم كلاس أو دالة.
RE_CAMEL = re.compile(r'\b[A-Za-z_]*[A-Z][a-z0-9]+[A-Z][A-Za-z0-9]*\b')
RE_ARABIC = re.compile(r'[\u0600-\u06FF]')

# سطر إسناد صريح: «المصدر: …» / «الإسناد: …» — الاستثناء هنا، مش على العلامة.
# ٢٦ ديسمبر ٢٠٢٦ — **التوسيع الأول كان بيصطاد سطور الإسناد.** قِيس على `placement.json`:
# ١٠ من ٢٦ كانوا إسناد مش مواصفة — `OpenDua` (رخصة) · `QuranEnc.com` · `IslamHouse` ·
# `hadith-api` · `moi.gov.eg/...` · `OpenStreetMap` (٣ شاشات). **حذف اسم المصدر من سطر
# إسناد بيضرّ أكتر من عرض اسم ملف** — المستخدم اشترط السند والرخصة على كل بند ديني.
# فالاستثناء على **السطر** وبكلمات الإسناد نفسها (مش على العلامة، ومش محتاج نقطتين):
RE_ATTRIB = re.compile(
    r'(?:^|[\s(])(?:المصدر|المصادر|الإسناد|رخصة|الرخصة|ترخيص|الترخيص|عبر|منشور على)')

# أسماء إنجليزية مشتركة على شاشة مستخدم ومش كود (بتتفحص برضه لو جوه سطر عربي،
# فبنستثنيها بالاسم عشان الحارس ما يبقاش ضوضاء).
ALLOW = {
    'WhatsApp', 'YouTube', 'iPhone', 'iPad', 'iOS', 'Android', 'PayPal',
    'OpenAI', 'WiFi', 'AlQuran', 'AlBukhari', 'CC BY', 'BY-SA',
    # اسماء مصادر ورخص معروضة للمستخدم كاسناد مش كود
    'OpenStreetMap', 'ODbL', 'DbCL', 'IslamHouse', 'HadeethEnc', 'mp3quran',
    'OpenDua', 'QuranEnc',
}


def _hit_in_line(line):
    """علامة واحدة على الأقل في السطر ده، أو None."""
    if RE_ATTRIB.search(line):
        return None
    for m in MARKERS:
        if m in line:
            return m
    m = RE_FILE.search(line)
    if m:
        return m.group(0)
    if RE_ARABIC.search(line):
        for tok in RE_CAMEL.findall(line):
            if tok not in ALLOW:
                return tok
    return None


def reachable(placement_path):
    """معرّفات الشاشات اللي المستخدم بيوصلها من شبكة الأبواب/البحث."""
    try:
        d = json.load(open(placement_path, encoding='utf-8'))
    except Exception:
        return None
    # ٢٦ ديسمبر ٢٠٢٦ — `hidden: true` = موجودة في الملف ومش معروضة في الشبكة
    # (`Doors.kt` بيتخطاها). الحارس بيفحص اللي المستخدم بيشوفه فعلًا.
    ids = {s.get('id') for s in (d.get('screens') or [])
           if s.get('id') and not s.get('hidden')}
    # ٢٦ ديسمبر ٢٠٢٦ — **المعرّفات اللي فيها نقطتين كانت خارج الفحص.** الهارنس بيسمّي
    # اللقطة `Lib-tafsir_sura.xml` والشبكة بتسمّيها `Lib:tafsir_sura`، فالمقارنة كانت
    # بتفشل في صمت (نفس صنف الثقب اللي فوق). بنضيف الشكل بنقطتين والشكل بشرطة.
    return ids | {i.replace(':', '-') for i in ids}


def check_hidden_contract(placement_path, doors_src, search_src):
    """`hidden` بلا سبب = فشل، والمخفي لازم يتخطاه الجريد والبحث (مقيس من الكود).

    ٢٦ ديسمبر ٢٠٢٦ — قرار الوالد: العلم من غير سبب بيتشال بسهولة وهو مش باين. السبب
    الإجباري بيخلّي شيل العلم يتطلب شيل السبب كمان، وده بيلفت النظر. والفحص التاني
    بيربط العلم بالكود: لو `Doors.kt` بطّل يتخطى `hidden` أو البحث بقى بياخد من
    مصدر تاني، الحارس يحمر.
    """
    rc = 0
    try:
        d = json.load(open(placement_path, encoding='utf-8'))
    except Exception as e:
        print('SPEC_HIDDEN UNMEASURED — مش قادر أقرا placement: %s' % e)
        return 2
    hidden = [s for s in (d.get('screens') or []) if s.get('hidden')]
    bad = [s.get('id') for s in hidden if not (s.get('hidden_why') or '').strip()]
    print('SPEC_HIDDEN hidden=%d بلا سبب=%d' % (len(hidden), len(bad)))
    if bad:
        print('SPEC_HIDDEN_FAIL عناصر hidden بلا hidden_why: %s' % ', '.join(bad[:10]))
        rc = 1
    # الكود لازم يتخطى hidden، والبحث لازم ياخد من نفس المصدر.
    try:
        doors = open(doors_src, encoding='utf-8').read()
    except Exception:
        doors = ''
    if 'optBoolean("hidden"' not in doors:
        print('SPEC_HIDDEN_FAIL Doors.kt مش بيتخطى hidden (مفيش optBoolean("hidden"))')
        rc = 1
    try:
        search = open(search_src, encoding='utf-8').read()
    except Exception:
        search = ''
    if 'Placement.items(ctx)' not in search:
        print('SPEC_HIDDEN_FAIL SearchFragment مش بياخد عناصره من Placement.items(ctx)')
        rc = 1
    if rc == 0:
        print('SPEC_HIDDEN_GATE=PASS')
    return rc


def check(xml_dir, placement_path):
    reach = reachable(placement_path)
    if reach is None:
        print('SPEC_SCREENS UNMEASURED — مش قادر أقرا placement: %s' % placement_path)
        return 2
    hits = []
    for x in sorted(glob.glob(os.path.join(xml_dir, '**', '*.xml'), recursive=True)):
        rid = os.path.basename(x)[:-4]
        rid = re.sub(r'-(?:tap\d*|poll\d+|after2?)$', '', rid)
        if rid not in reach:
            continue
        try:
            s = open(x, encoding='utf-8', errors='replace').read()
        except Exception:
            continue
        got = []
        for raw in re.findall(r'text="([^"]*)"', s):
            # السطر سطر: الاستثناء على سطر الإسناد، والباقي بيتفحص كله.
            for line in raw.replace('&#10;', '\n').split('\n'):
                m = _hit_in_line(line)
                if m and m not in got:
                    got.append(m)
        if got:
            hits.append((rid, got, ' | '.join(re.findall(r'text="([^"]*)"', s))[:110]))
    if hits:
        print('SPEC_SCREENS hits=%d reachable=%d' % (len(hits), len(reach)))
        for rid, got, t in hits[:60]:
            print('  SPEC_SCREEN_HIT %-24s %-30s %s' % (rid, ','.join(got)[:30], t))
        print('SPEC_SCREENS_GATE=FAIL — شاشة في شبكة المستخدم ونصها مواصفة بناء')
        return 1
    print('SPEC_SCREENS hits=0 reachable=%d' % len(reach))
    print('SPEC_SCREENS_GATE=PASS')
    return 0


def _run_case(name, screens, texts, want):
    """حالة سيلف-تست: شاشات + نصوص معروضة + الحكم المتوقع. بيرجّع True لو طابق."""
    import tempfile
    d = tempfile.mkdtemp()
    pl = os.path.join(d, 'placement.json')
    xd = os.path.join(d, 'xml')
    os.makedirs(xd)
    json.dump({'screens': [{'id': i} for i in screens]}, open(pl, 'w', encoding='utf-8'),
              ensure_ascii=False)
    for i, t in texts.items():
        open(os.path.join(xd, i + '.xml'), 'w', encoding='utf-8').write(
            '<hierarchy><node text="%s"/></hierarchy>' % t)
    rc = check(xd, pl)
    ok = (rc == want)
    print('SPEC_SCREENS_SELFTEST %-22s rc=%d want=%d %s' % (name, rc, want, 'OK' if ok else 'FAIL'))
    return ok


def selftest():
    ok = True
    seven = ('Itm255', 'Itm0251', 'Itm111', 'Sys142', 'Sys124', 'Itm145', 'Itm105')
    # ١) السبعة اللي اتشالوا: لو رجعوا للشبكة، الحارس لازم يحمر.
    ok &= _run_case('seven_back_on_grid', seven,
                    {i: 'شاشات جديدة في build/ + فحص في tools/verify' for i in seven}, 1)
    # ٢) شاشة سليمة في الشبكة: تعدّي.
    ok &= _run_case('clean_reachable', ('PrayCaution',),
                    {'PrayCaution': 'كل حكم بيتعرض ومعه شرطه ومصدره'}, 0)
    # ٣) نفس النص على شاشة مش في الشبكة: تعدّي.
    ok &= _run_case('unreachable', (), {'Itm255': 'build/ + tools/verify'}, 0)
    # ٤) **إسناد صريح** فيه اسم ملف: تعدّي (ده سبب وجود الاستثناء).
    ok &= _run_case('attribution_line', ('Sys301',),
                    {'Sys301': 'المصدر: fawazahmed0/hadith-api (ara-muslim.json)'}, 0)
    # ٥) **الستة اللي اتقاسوا** في r618s: كل واحد لازم يحمر لو رجع.
    six = {
        'Quran074': 'محتاج مصدر: مفتاح «مبتدئ:العقيدة» في masarat.csv — الدرس ونصه ومصدره.',
        'Quran03': 'بيحتاج سطرين في MushafFragment (ملف مش ملفي).',
        'ChangelogScreen': 'عقد التكافؤ (parity.json): 78 شاشة ومسارًا',
        'Lib-tafsir_sura': 'الملف tafsir/ik_000.json مش موجود في حزمة التطبيق',
        'Sys139': 'بتطلب الرمز في MainActivity.show()',
        'Sys317': 'سؤال بلا مصدر ما بيظهرش — الحارس في Content.visible.',
    }
    ok &= _run_case('six_back', tuple(six), six, 1)
    # ٦) اسم ملف بامتداد مش في القايمة الحرفية (`notes.yml`): لازم يتصاد.
    ok &= _run_case('file_ext_pattern', ('X1',),
                    {'X1': 'الشاشة دي بتقرا من notes.yml على الجهاز'}, 1)
    # ٧) CamelCase جوّه جملة عربية من غير أي علامة حرفية: لازم يتصاد.
    ok &= _run_case('camel_pattern', ('X2',),
                    {'X2': 'الربط ناقص في QuoteStore.save لحد ما نخلص'}, 1)
    # ٨) كلمة إنجليزية مش كود على شاشة مستخدم: تعدّي.
    ok &= _run_case('brand_ok', ('X3',),
                    {'X3': 'تقدر تشارك الذكر على WhatsApp'}, 0)
    print('SPEC_SCREENS_SELFTEST=%s' % ('OK' if ok else 'FAIL'))
    return 0 if ok else 1


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--xml')
    ap.add_argument('--placement', default='app/src/main/assets/design/placement.json')
    ap.add_argument('--hidden-contract', action='store_true',
                    help='كل hidden له hidden_why، والجريد والبحث بيتخطوه (من الكود)')
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args(argv)
    if a.selftest:
        return selftest()
    if a.hidden_contract:
        return check_hidden_contract(
            a.placement,
            'app/src/main/java/com/daftari/app/ui/doors/Doors.kt',
            'app/src/main/java/com/daftari/app/ui/doors/SearchFragment.kt')
    if not a.xml:
        print('SPEC_SCREENS SKIP — مفيش --xml')
        return 0
    return check(a.xml, a.placement)


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
