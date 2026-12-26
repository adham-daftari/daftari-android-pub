#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: **كل حارس في الجولة بيقرا ملف لازم الملف يكون في إيد الشاردات**.

٢٦ ديسمبر ٢٠٢٦ — **نفس الغلطة مرتين في ليلة واحدة:**
- `hindi_digits` بيقرا الكوربس من `app/src/main/assets` → الشاردات طلعت
  `HINDI_DIGITS_CORPUS_KEYS=0` وحكمت على نص منقول كأنه مخالفة (جولة r618j).
- `check_spec_screens` بيقرا `design/placement.json` → الشاردات طلعت
  `SPEC_SCREENS UNMEASURED` وفشلت الأربع شوارد (جولة r618q).

السبب واحد: **الـassets بتتجاب في جوب البناء، والشاردات بتستلم الـAPK بس.** أول إصلاح
كان «انقل الملف ده» — وده بيضمن إن الغلطة ترجع تالتة مع أي حارس جديد.

القاعدة هنا: كل أداة بينده عليها `route_shots.sh` وبتقرا من `assets/` لازم تكون
مسجّلة في `SHARD_FILES` بملفها وطريقة وصوله. أداة جديدة بتقرا assets ومش مسجّلة =
`preflight` أحمر، قبل أي جولة.

الاستخدام:
    python3 tools/verify/check_shard_inputs.py
    python3 tools/verify/check_shard_inputs.py --selftest
"""
import argparse
import glob
import os
import re
import sys

HARNESS = '.github/scripts/route_shots.sh'
TOOLS_DIR = 'tools/verify'

# أداة → الملف اللي بتقراه وطريقة وصوله للشاردات (والاتنين مربوطين في workflow).
SHARD_FILES = {
    'hindi_digits.py': 'corpus/keys.txt — جوب البناء بيعمله بـ--emit-corpus، والشاردات بتمرّره بـCORPUS_FILE',
    'check_spec_screens.py': 'corpus/placement.json — جوب البناء بينسخه من design/placement.json، والشاردات بتمرّره بـPLACEMENT_FILE',
    # ٢٦ ديسمبر ٢٠٢٦ — ده مش محتاج artifact: الهارنس بيفك `quran.db` من الـAPK نفسه
    # جوّه الشارد ويمرّره في `QURAN_DB` (سطر 672–677 في route_shots.sh). مسجّل هنا
    # عشان القاعدة تبقى واحدة: كل أداة بتقرا ملف — طريق وصوله مكتوب.
    'tashkeel_guard.py': 'quran.db — بيتفك من apk/app-debug.apk جوّه الشارد ويمرّره QURAN_DB',
}
# أدوات بتشتغل في جوب البناء بس (مش في الشاردات) — مسموحلها تقرا assets مباشرة.
BUILD_JOB_ONLY = {
    'check_riwayah_fonts.py', 'check_catalog_files.py', 'audit_library.py',
    'check_tashkeel.py', 'asset_guard.py', 'braille_table.py', 'library_catalog_guard.py',
    'check_assets_present.py', 'check_b1_names.py', 'asset_open_sites.py',
}
ASSET_READ = re.compile(r'assets[/\'\"]|app/src/main/assets')


def invoked_tools(harness_path):
    try:
        s = open(harness_path, encoding='utf-8').read()
    except Exception:
        return None
    return sorted(set(re.findall(r'tools/verify/([A-Za-z0-9_]+\.py)', s)))


def check(harness_path=None, tools_dir=None):
    harness_path = harness_path or HARNESS
    tools_dir = tools_dir or TOOLS_DIR
    tools = invoked_tools(harness_path)
    if tools is None:
        print('SHARD_INPUTS UNMEASURED — مش قادر أقرا %s' % harness_path)
        return 2
    missing, blind = [], []
    for t in tools:
        p = os.path.join(tools_dir, t)
        if not os.path.isfile(p):
            continue
        if t in BUILD_JOB_ONLY:
            continue
        try:
            src = open(p, encoding='utf-8').read()
        except Exception:
            blind.append(t)
            continue
        if ASSET_READ.search(src) and t not in SHARD_FILES:
            missing.append(t)
    print('SHARD_INPUTS tools_in_harness=%d declared=%d' % (len(tools), len(SHARD_FILES)))
    for t in sorted(SHARD_FILES):
        print('  SHARD_INPUT %-28s %s' % (t, SHARD_FILES[t]))
    if blind:
        print('SHARD_INPUTS_BLIND %d أداة مش مقروءة: %s' % (len(blind), ', '.join(blind)))
        return 1
    if missing:
        print('SHARD_INPUTS_FAIL — أدوات بتقرا assets ومش معلنة: %s' % ', '.join(missing))
        print('  لازم: تنقل ملفها للـartifact وتضيفها في SHARD_FILES (زي الكوربس وplacement).')
        return 1
    print('SHARD_INPUTS_GATE=PASS')
    return 0


def selftest():
    import tempfile
    d = tempfile.mkdtemp()
    td = os.path.join(d, TOOLS_DIR)
    os.makedirs(td)
    h = os.path.join(d, HARNESS)
    os.makedirs(os.path.dirname(h))
    # أداة جديدة بتقرا assets ومش معلنة → لازم يحمر
    open(os.path.join(td, 'brand_new_guard.py'), 'w', encoding='utf-8').write(
        'ASSETS = "app/src/main/assets/design/x.json"\n')
    open(h, 'w', encoding='utf-8').write(
        'python3 tools/verify/brand_new_guard.py --xml "$OUT"\n')
    rc_bad = check(h, td)
    print('SHARD_INPUTS_SELFTEST undeclared_asset_reader=%s (لازم 1)' % rc_bad)
    # أداة معلنة → تعدّي
    SHARD_FILES['brand_new_guard.py'] = 'corpus/x.json — بيتنقل في جوب البناء'
    rc_ok = check(h, td)
    print('SHARD_INPUTS_SELFTEST declared=%s (لازم 0)' % rc_ok)
    SHARD_FILES.pop('brand_new_guard.py', None)
    ok = (rc_bad == 1 and rc_ok == 0)
    print('SHARD_INPUTS_SELFTEST=%s' % ('OK' if ok else 'FAIL'))
    return 0 if ok else 1


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--selftest', action='store_true')
    a = ap.parse_args(argv)
    return selftest() if a.selftest else check()


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
