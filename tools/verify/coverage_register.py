#!/usr/bin/env python3
"""سجل التغطية: كل مسار في `Routes.open` → لقطة؟ حكم؟ ملف؟

٢٣ ديسمبر ٢٠٢٦ — المطلوب مش تقرير تاني، ده **نفس مخرجات جولة الشاشات بجدول**:
`route · file · status · note` — و`status` واحدة من `ok · empty · error · needs-data`.
٢٣ ديسمبر ٢٠٢٦ — الشكل ده قرار الوالد: الـCSV هو قايمة «خلص / لسه» اللي بتتبعت للمستخدم،
فالمسار الفاضي بيتكتب `empty` (رقم حقيقي) ومش بيتحسب خلص.

قواعد الحكم:
- **عمودين مش حقل واحد (٢٦ ديسمبر ٢٠٢٦):** `shot` بيقول **اللقطة موجودة ولا لأ** بس
  (`ok`/`fail`)، و`status` بيقول **الشاشة سليمة ولا لأ** (`ok · empty · error · needs-data`).
  كانوا حقل واحد: `shot=ok` بس لو الحالة `ok`، فشاشة `needs-data` ليها لقطة ١٢٥ كيلو
  كانت بتتكتب `shot=fail` — اللي هيقرا السجل بعد أسبوعين يدوّر على لقطة موجودة.
  الحالة اللي مالهاش صورة أصلاً بتتكتب `shot=fail` و`status=error`.
- **`verdict`** بيتحدد من **الكود** مش من الصورة: الملف اللي بيرسم الشاشة لو بيستخدم `B4.` أو
  `DesignTokens` → `new`؛ لو بيستخدم `Tokens.`/`AppColors`/ألوان مكتوبة → `old`؛ غير كده `unknown`.
  ده تصنيف آلي ومكتوب في `notes` إنه من الكود.
"""
import csv
import os
import re
import sys

# ٢٤ ديسمبر ٢٠٢٦ — علامة الجولة على SHA أحمر (فاضية = البناء كان أخضر).
RED_GUARD = (os.environ.get('RED_GUARD') or '').strip()


def routes_map(path='app/src/main/java/com/daftari/app/ui/doors/Routes.kt'):
    src = open(path, encoding='utf-8').read()
    body = src.split('fun open', 1)[1] if 'fun open' in src else src
    out = {}
    for m in re.finditer(r'"([A-Za-z0-9_]+)"\s*->\s*([A-Za-z0-9_.]+)\s*\(', body):
        out[m.group(1)] = m.group(2)
    return out


def file_of(fqn):
    # com.daftari.app.library.BookReaderFragment → app/src/main/java/com/daftari/app/library/BookReaderFragment.kt
    p = 'app/src/main/java/' + fqn.replace('.', '/') + '.kt'
    return p if os.path.isfile(p) else ''


def verdict_of(path):
    if not path:
        return 'unknown', 'مفيش ملف'
    s = open(path, encoding='utf-8').read()
    new = s.count('B4.') + s.count('DesignTokens')
    old = s.count('Tokens.') + s.count('AppColors') + len(re.findall(r'0x[0-9A-Fa-f]{8}', s))
    if new and new >= old:
        return 'new', 'من الكود: B4/DesignTokens=%d · Tokens/AppColors/hex=%d' % (new, old)
    if old:
        return 'old', 'من الكود: Tokens/AppColors/hex=%d · B4/DesignTokens=%d' % (old, new)
    return 'unknown', 'من الكود: مفيش ألوان'


def selftest():
    """الحارس والكاتب لازم يقروا نفس الحقيقة.

    ٢٣ ديسمبر ٢٠٢٦ — الحالة الحمرا الحقيقية: `routes.txt` بصيغة `idx|route`، فالكاشف
    كتب CSV بهيدر بس (`routes=0`) والبوابة قالت `missing=124` — الاتنين بيقروا الملف
    نفسه بفهمين مختلفين. السيلف-تست ده بيثبت إنهم بقوا متفقين: عدد صفوف الـCSV =
    عدد مسارات `routes.txt`، وعدّاد `COVERAGE` = عدّاد سطور `VERDICT`.
    """
    import tempfile
    ok = True
    with tempfile.TemporaryDirectory() as d:
        # (١) الحالة الحمرا: صيغة `idx|route` مع ٣ مسارات، واحد منهم بلا حكم.
        open(os.path.join(d, 'routes.txt'), 'w', encoding='utf-8').write(
            '000|AdhkarSections\n004|Quran078\n008|PrayerPlusFragment\n')
        open(os.path.join(d, 'VERDICT.txt'), 'w', encoding='utf-8').write(
            'VERDICT AdhkarSections ok TEXTS=[الأذكار]\n'
            'VERDICT Quran078 empty TEXTS=[]\n')
        for n in ('AdhkarSections', 'Quran078', 'PrayerPlusFragment'):
            open(os.path.join(d, n + '.png'), 'wb').close()
        main([d])
        rows = list(csv.DictReader(open(os.path.join(d, 'coverage-register.csv'), encoding='utf-8')))
        if len(rows) != 3:
            print('COVERAGE_SELFTEST_FAIL: routes.txt فيه ٣ مسارات والـCSV كتب %d صف' % len(rows))
            ok = False
        got = {r['route']: r['status'] for r in rows}
        if got.get('AdhkarSections') != 'ok' or got.get('Quran078') != 'empty':
            print('COVERAGE_SELFTEST_FAIL: الحالة اتنقلت غلط: %s' % got)
            ok = False
        if got.get('PrayerPlusFragment') != 'error':
            print('COVERAGE_SELFTEST_FAIL: مسار بلا VERDICT مش error: %s' % got.get('PrayerPlusFragment'))
            ok = False
        # (٢) البوابة على نفس المجلد لازم تقول ناقص واحد — نفس الحقيقة.
        sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
        import shard_gate
        if shard_gate.gate(d) != 1:
            print('COVERAGE_SELFTEST_FAIL: البوابة عدّت مسار بلا حكم')
            ok = False
    if ok:
        print('COVERAGE_SELFTEST=OK')
    return 0 if ok else 1


def merge(dirs):
    """بيلمّ سجلات الشظايا ويقارن بقايمة المسارات الكاملة — عشان رقم التسليم يبقى واحد.

    ٢٤ ديسمبر ٢٠٢٦ — «مسار مش في أي شظية» ≠ «مسار فشل». الأول `missing` والتاني `fail`.
    """
    seen = {}
    for d in dirs:
        f = os.path.join(d, 'coverage-register.csv')
        if not os.path.isfile(f):
            continue
        for r in csv.DictReader(open(f, encoding='utf-8')):
            seen.setdefault(r['route'], r)
    allr = routes_map()
    # سجلات قديمة مالهاش عمود shot: بنستنتج من status عشان الرقم التاريخي يفضل مقروء.
    def shot_of(r):
        v = (r.get('shot') or '').strip()
        if v:
            return v
        return 'ok' if (r.get('status') or '').strip() == 'ok' else 'fail'
    ok = sum(1 for r in seen.values() if shot_of(r) == 'ok')
    fail = sum(1 for r in seen.values() if shot_of(r) != 'ok')
    missing = [k for k in allr if k not in seen]
    guards = sorted({(r.get('built_on_red_guard') or '').strip() for r in seen.values()} - {''})
    print('COVERAGE_SHOTS routes=%d ok=%d fail=%d missing=%d' % (len(allr), ok, fail, len(missing)))
    if guards:
        print('COVERAGE_SHOTS_RED_GUARD %s — اللقطات دي «شافها بعينه» على بناء أحمر، مش «متحقق».' % ','.join(guards))
    if missing:
        print('COVERAGE_MISSING ' + ' '.join(missing[:20]) + (' ...' if len(missing) > 20 else ''))
    return 0


def main(argv):
    if '--selftest' in argv:
        return selftest()
    if '--merge' in argv:
        return merge([a for a in argv if not a.startswith('--')])
    out_dir = argv[0] if argv else 'route-shots'
    csv_path = os.path.join(out_dir, 'coverage-register.csv')
    verdicts = {}
    vpath = os.path.join(out_dir, 'VERDICT.txt')
    if os.path.isfile(vpath):
        for line in open(vpath, encoding='utf-8'):
            m = re.match(r'VERDICT (\S+) (\S+) (.*)', line.strip())
            if not m:
                continue
            # ٢٣ ديسمبر ٢٠٢٦ — الهارنس بقى يكتب الحالة بنفسه (`ok/empty/error/needs-data`)
            # من `route_verdict.py`: غياب الـxml أو لوج ٠ سطر = error، مش empty.
            route, st, note = m.group(1), m.group(2), m.group(3)
            if st not in ('ok', 'empty', 'error', 'needs-data'):
                st, note = ('empty' if st.startswith('EMPTY') else 'ok'), (st + ' ' + note)
            verdicts[route] = (st, note[:200])
    failed = {}
    fpath = os.path.join(out_dir, 'failed.txt')
    if os.path.isfile(fpath):
        for line in open(fpath, encoding='utf-8'):
            line = line.strip()
            if not line:
                continue
            name, _, why = line.partition('  ')
            failed[name] = why

    rm = routes_map()
    # ٢٣ ديسمبر ٢٠٢٦ — **سطور الشظية دي بس.** كان كل شظية بتكتب ٤٩٤ سطر، ٤٦٠ منهم
    # `error` لأن مساراتها في شظية تانية — رقم كاذب في القايمة اللي بتتبعت للمستخدم.
    # ٢٣ ديسمبر ٢٠٢٦ — **`routes.txt` بقى فيه `000|AdhkarSections`، والتصفية كانت
    # بتقارن الاسم بالرقم والشرطة فيطلع صفر صفوف.** ده اللي كتب CSV بهيدر بس في الرن
    # ٥١٣٧٦٩٠٥٨٥٣ وخلّى `COVERAGE routes=0` والبوابة تقول ناقص ١٢٤. الرقم بيتشال هنا،
    # والترتيب بيتحفظ من الملف نفسه عشان الـCSV يمشي بترتيب الإرسال.
    only = None
    order = []
    rpath = os.path.join(out_dir, 'routes.txt')
    if os.path.isfile(rpath):
        for line in open(rpath, encoding='utf-8'):
            name = line.strip()
            if not name:
                continue
            if '|' in name:
                name = name.split('|', 1)[1].strip()
            if name and name not in order:
                order.append(name)
        only = set(order)
        rm = {k: v for k, v in rm.items() if k in only}
    shots = {f for f in os.listdir(out_dir) if f.endswith('.png')} if os.path.isdir(out_dir) else set()
    n_ok = n_empty = n_error = n_need = 0
    rows = []
    ordered = [(rid, rm[rid]) for rid in order if rid in rm] if order else sorted(rm.items())
    for rid, fqn in ordered:
        f = file_of(fqn)
        safe = rid.replace(':', '-')
        has_shot = (safe + '.png') in shots
        note = ''
        if rid in verdicts:
            v, why = verdicts[rid]
            note = why
            if v in ('ok', 'empty', 'error', 'needs-data'):
                status = v
            else:
                status = 'empty' if v == 'fail' else 'ok'
            if status == 'ok' and any(k in why for k in ('لسه ما بدأش', 'بيتبني', 'محتاج بيانات', 'نسخة مختصرة')):
                status = 'needs-data'
        elif has_shot:
            # ٢٣ ديسمبر ٢٠٢٦ — **صورة بلا حكم مش «متحقق».** كان الفرع ده بيكتب `ok`
            # لأي مسار عنده PNG، فاللقطة اللي اتصوّرت في نص مسار (السكربت قطع) كانت
            # بتتحسب ناجحة. الصورة دليل وجود الشاشة، والحكم بيقول إن الشاشة اتقاست.
            status, note = 'error', 'صورة موجودة بلا VERDICT — الشاشة مااتقاستش'
        elif safe in failed:
            status, note = 'error', failed.get(safe, '')
        else:
            status, note = 'error', 'مفيش لقطة ولا VERDICT'
        if status == 'ok' and not has_shot:
            status = 'error'
            note = (note + ' · ' if note else '') + 'VERDICT=ok بس مفيش صورة'
        # ٢٣ ديسمبر ٢٠٢٦ — أرقام البنود من **الكود نفسه** (`QURAN-xx`/`ITM-xxxx` في
        # تعليقات الملف)، مش من جدول مكتوب بالإيد. البند اللي مالهوش رقم في الكود
        # بيفضل من غير رقم في الـnote.
        ids = sorted(set(re.findall(r'(?:QURAN|ITM)-\d+', open(f, encoding='utf-8').read()))) if f else []
        if ids:
            note = (note + ' · ' if note else '') + 'بنود: ' + ' '.join(ids)
        # ٢٦ ديسمبر ٢٠٢٦ — **عمود واحد بمعنيين = بلاغ كاذب.** `shot` بقى وجود اللقطة بس،
        # و`status` هو اللي بيقول الشاشة سليمة ولا لأ. شاشة `needs-data` ليها لقطة بتتكتب
        # `shot=ok status=needs-data`، مش `shot=fail`.
        shot = 'ok' if has_shot else 'fail'
        rows.append([rid, f, status, shot, note, RED_GUARD])
        if status == 'ok': n_ok += 1
        elif status == 'empty': n_empty += 1
        elif status == 'needs-data': n_need += 1
        else: n_error += 1

    with open(csv_path, 'w', encoding='utf-8', newline='') as fh:
        w = csv.writer(fh)
        # ٢٤ ديسمبر ٢٠٢٦ — عمود العلامة: الجولة اللي بتشتغل على SHA فيه حارس أحمر
        # لازم اللقطات تفضل معلّمة معاها، مش في رسالة شات حد يفتكرها.
        # «شافها بعينه» ≠ «متحقق»: العلامة دي بتقول إن البناء اللي اتجرّب عليه كان أحمر.
        w.writerow(['route', 'file', 'status', 'shot', 'note', 'built_on_red_guard'])
        w.writerows(rows)
    print('COVERAGE routes=%d ok=%d empty=%d error=%d needs-data=%d'
          % (len(rows), n_ok, n_empty, n_error, n_need))
    print('COVERAGE_CSV=%s' % csv_path)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
