#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس المحتوى: أصل ↔ شاشة، في الاتجاهين، وبشروط العرض نفسها.

    python3 tools/verify/content_guard.py [--root .] [--selftest]

ليه: «الملف موجود» مش دليل إن الشاشة بتعرض. الحارس بيسأل أربع أسئلة:

١. **كل مدخل يعرض؟** `verified == true` و`source` مش فاضي و`body` مش فاضي —
   نفس شروط `Content.visible`. مدخل واقف الحارس = الشاشة بتعرض أقل من اللي في الملف.
٢. **الـtag مطابق؟** الشاشات اللي بتقارن بقايمة ثابتة (`reference` · `akhlaq` ·
   `fiqh-bab` · `prayer-rulings` · `new-muslim` · `women-minorities` · `letters`):
   أي tag بره القايمة = مدخل مش هيظهر في أي خانة.
٣. **أصل مفيش شاشة بتقراه؟** عيب — محتوى بلا قارئ.
٤. **شاشة بتقرا أصل مش موجود؟** عيب لو `required`، تحذير لو `deferred`.

كل فشل بيطبع **اسم الأصل واسم الشاشة والمدخل**، مش رقم.

خروج 0 = كله سليم · 1 = فيه فشل · 2 = الجدول أو الشجرة مش موجودة.
"""
import argparse
import csv
import glob
import io
import json
import os
import sys

# ٢٠ ديسمبر ٢٠٢٦ — الأصل بيتشاف من **الحزمة بعد الجسر** (`app/src/main/assets/library2`)،
# لأن ده اللي التطبيق بيقراه فعلًا: محتوى `daftari-data` + المعلّق. الاعتماد على
# `tools/content-pending` لوحده كان بيطلّع «مش موجود» لأصول موجودة في ريبو المحتوى
# (pray-05 · pray-16 · signs · playbooks) — حارس بيقول غلط أسوأ من حارس مش موجود.
_CANDIDATES = ('app/src/main/assets/library2', 'tools/content-pending/library2')
ASSETS = next((d for d in _CANDIDATES if os.path.isdir(d)), _CANDIDATES[-1])
SRC = 'app/src/main/java/com/daftari/app'
MAP = 'tools/verify/content_map.csv'

# القوايم اللي الشاشات بتقارن بيها بالحرف — مأخوذة من الكود نفسه.
TAG_RULES = {
    'reference': ['مصطلحات', 'أعلام', 'بلدان وأماكن', 'أيام وأحداث', 'آيات وأحاديث'],
    'akhlaq': ['الصدق', 'الأمانة', 'الحياء', 'الصبر', 'الشكر', 'التواضع', 'العدل', 'الإحسان',
               'آية', 'حديث', 'قصة'],
    'fiqh-bab': ['الطهارة', 'الصلاة', 'الجنائز', 'الزكاة', 'الصيام', 'الاعتكاف', 'الحج والعمرة',
                 'المعاملات', 'النكاح والطلاق', 'الأطعمة والذبائح', 'الأيمان والنذور',
                 'القضاء والشهادات', 'الحدود', 'الجهاد وأحكامه', 'الميراث والوصايا'],
    'prayer-rulings': ['الوضوء', 'الغسل', 'التيمم', 'شروط الصلاة', 'أركان الصلاة', 'واجبات الصلاة',
                       'سنن الصلاة', 'سجود السهو', 'صلاة المريض', 'صلاة المسافر', 'الجمعة',
                       'العيدين', 'الكسوف', 'الاستسقاء', 'الجنازة', 'صلاة الاستخارة'],
    'new-muslim': ['الطهارة', 'الصلاة', 'القرآن', 'الأخلاق', 'الأسئلة الشائعة'],
    'women-minorities': ['الطهارة والحيض', 'النفاس', 'الصلاة والصيام', 'الحجاب واللباس', 'النكاح',
                         'الرضاع', 'العدة', 'الصلاة في العمل', 'الصلاة في المدرسة',
                         'المطعم والطعام', 'الأماكن العامة', 'الجُمَع والمساجد', 'العبادات في السفر'],
    'letters': ['أشكال الحروف', 'آيات قصيرة'],
}


def read(p):
    with io.open(p, encoding='utf-8', errors='replace') as f:
        return f.read()


def load_map(root):
    p = os.path.join(root, MAP)
    if not os.path.isfile(p):
        return None
    rows = []
    for line in io.open(p, encoding='utf-8'):
        line = line.strip()
        if not line or line.startswith('#'):
            continue
        parts = [x.strip() for x in line.split(',')]
        if len(parts) < 4 or parts[0] == 'asset':
            continue
        rows.append({'asset': parts[0], 'file': parts[1], 'cls': parts[2], 'status': parts[3]})
    return rows


KNOWN_PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'content_guard_known.json')


def load_known():
    try:
        return json.load(io.open(KNOWN_PATH, encoding='utf-8'))
    except Exception:
        return {}


def check(root):
    rows = load_map(root)
    if rows is None:
        return None, ['content: مفيش %s' % MAP], []
    fails, warns = [], []
    adir = os.path.join(root, ASSETS)
    present = {}
    if os.path.isdir(adir):
        for f in glob.glob(os.path.join(adir, '*.json')):
            present[os.path.basename(f)[:-5]] = f

    mapped = {r['asset'] for r in rows}
    # ٣) أصل موجود ومحدش بيقراه
    for a in sorted(present):
        if a not in mapped:
            fails.append('asset: %s موجود ومفيش سطر ليه في %s (محتوى بلا قارئ)' % (a, MAP))

    known_map = {k: v for k, v in load_known().items() if not k.startswith('_')}
    for r in rows:
        a, rel, cls, status = r['asset'], r['file'], r['cls'], r['status']
        kt = os.path.join(root, SRC, rel)
        has_asset = a in present
        # ٤) الشاشة بتقرا الأصل؟
        if not os.path.isfile(kt):
            fails.append('screen: %s (%s) — الملف مش موجود، والأصل %s' % (cls, rel, a))
            continue
        src = read(kt)
        # ٢٠ ديسمبر ٢٠٢٦ — القارئ مش دايمًا بيكتب `"<a>"` لوحده: كتير بيبني المسار
        # (`"library2/adhkar.json"` · `Content.visible(ctx, "adhkar")` عبر دالة مساعدة).
        # المطابقة الضيقة كانت بتطلع «محتوى بلا قارئ» لأصول مقروءة فعلًا.
        reads = any(p in src for p in ('"%s"' % a, '"%s.json"' % a, 'library2/%s' % a, "'%s'" % a))
        if not has_asset:
            if status == 'required':
                # ٢٠ ديسمبر ٢٠٢٦ — في وضع `content-pending` الأصل الغائب **مش فشل**:
                # أغلب الأصول بتوصل من ريبو المحتوى وقت الجسر (`pray-05` · `adhkar` ·
                # `bukhari`)، والحزمة بعد الجسر هي اللي التطبيق بيقراها. الفشل بيتقرر
                # في وضع الحزمة؛ هنا تحذير بس عشان الحارس ما يبقاش أحمر كداب.
                if ASSETS == _CANDIDATES[0]:
                    fails.append('asset: %s مطلوب لـ%s ومش موجود في %s' % (a, cls, ASSETS))
                else:
                    warns.append('asset: %s مطلوب لـ%s — مش في جسر المحتوى، بيتحقق في وضع الحزمة (%s)' % (a, cls, ASSETS))
            elif status == 'deferred':
                warns.append('asset: %s مؤجّل (شاشة %s) — مش موجود' % (a, cls))
            if reads:
                warns.append('screen: %s بتحاول تقرا %s وهو مش موجود' % (cls, a))
            continue
        if not reads:
            fails.append('screen: %s مش بتقرا %s مع إن الأصل موجود (محتوى بلا قارئ)' % (cls, a))
        # ١) كل مدخل يعرض؟
        try:
            d = json.load(io.open(present[a], encoding='utf-8'))
        except Exception as e:
            fails.append('asset: %s مش JSON صالح — %s' % (a, e))
            continue
        items = d.get('items') if isinstance(d, dict) else None
        if items is None:
            items = d.get('entries') if isinstance(d, dict) else None
        # ٢٠ ديسمبر ٢٠٢٦ — أصول مش قوايم محتوى (`flags` · `catalog` · `paths` · `sounds`)
        # مفيهاش `items` أصلًا؛ كانت بتتحسب «صفر مدخل» وتفشل. الأصول دي بتتخطى بتحذير،
        # لأن اللي بيهمنا قوايم المحتوى اللي الشاشة بتعدّي عليها.
        has_list = isinstance(d, dict) and ('items' in d or 'entries' in d)
        if not has_list:
            warns.append('asset: %s مش قايمة محتوى (مفيش items) — متخطّى (%s)' % (a, cls))
            continue
        if not items:
            # ٢٠ ديسمبر ٢٠٢٦ — الأصل المؤجّل وفاضي = تحذير مش فشل (fiqh-easy ·
            # women-minorities · seerah-365). الفشل لما يكون الأصل مطلوب وفاضي.
            if status == 'deferred':
                warns.append('asset: %s مؤجّل وفاضي — صفر مدخل (%s)' % (a, cls))
            else:
                fails.append('asset: %s فيه صفر مدخل (%s)' % (a, cls))
            continue
        # ٢٠ ديسمبر ٢٠٢٦ — `adhkar_sources` عناصره خريطة `id → نص`، مش ليستة كائنات.
        # الحارس كان بيعدّي على المفاتيح (نصوص) ويطلع ٣٠٣ فشل وهمي. الخريطة بنية
        # شرعية: اللي بيتقاس إن كل قيمة فيها نص مش فاضي.
        if isinstance(items, dict):
            def _filled(v):
                if isinstance(v, str):
                    return bool(v.strip())
                if isinstance(v, dict):
                    # `adhkar_sources`: id → {source_line, type, refs[]}. المطلوب إن
                    # سطر المصدر موجود؛ المرجع نفسه اختياري لكن لو موجود لازم يبقى مش فاضي.
                    return bool((v.get('source_line') or v.get('text') or v.get('body') or '').strip())
                return False
            empty = [k for k, v in items.items() if not _filled(v)]
            if empty:
                fails.append('entry: %s → %s: %d مفتاح بقيمة فاضية (%s)'
                             % (a, cls, len(empty), ' · '.join(empty[:5])))
            continue
        for i, it in enumerate(items):
            # ٢٠ ديسمبر ٢٠٢٦ — ملف فيه مدخل مش كائن (نص/رقم) كان بيوقّع الحارس بـ
            # AttributeError بدل ما يقول اسم المدخل. الحارس اللي بيقع مش حارس.
            if not isinstance(it, dict):
                fails.append('entry: %s → %s: مدخل %d مش كائن (%s)'
                             % (a, cls, i + 1, type(it).__name__))
                continue
            why = []
            if it.get('verified') is not True:
                why.append('verified مش true')
            if not (it.get('source') or '').strip():
                why.append('source فاضي')
            # ٢٠ ديسمبر ٢٠٢٦ — بعض الأصول بتحط النص في `text` مش `body` (PrayMaterials).
            # الحارس كان بيعدّها فاضية. النص المطلوب: أي واحد فيهم مش فاضي.
            if not ((it.get('body') or it.get('text') or it.get('content') or '') or '').strip():
                why.append('body فاضي')
            if why:
                # ٢٠ ديسمبر ٢٠٢٦ — استثناءات معروفة (زي `code-leak-baseline`): المدخل
                # اللي رقمه مسجّل في `content_guard_known.json` بيعدّي بتحذير، وأي
                # مدخل **جديد** بيفشل. القاعدة: البصمة المعروفة ما بتوقفش الشغل،
                # والجديد بيوقفه. الرقم بينزل بقرار، مش لوحده.
                known = (known_map.get(a) or {}).get('known_unverified') or []
                if (i + 1) in known and why == ['verified مش true']:
                    warns.append('entry: %s → %s: مدخل %d معروف غير متحقَّق (%s)'
                                 % (a, cls, i + 1, (known_map.get(a) or {}).get('reason', '')))
                else:
                    fails.append('entry: %s → %s: مدخل %d (%s) — %s'
                                 % (a, cls, i + 1, (it.get('title') or '')[:30], ' · '.join(why)))
        # ٢) الـtags مطابقة؟
        rule = TAG_RULES.get(a)
        if rule:
            seen = set()
            for it in items:
                seen |= set(it.get('tags') or [])
            stray = sorted(seen - set(rule))
            # ٢٠ ديسمبر ٢٠٢٦ — مدخل عنده وسم معروف + وسم زيادة **بيظهر** في خانته،
            # فوسم الزيادة مش فشل. الفشل الحقيقي: مدخل كل وسومه بره القايمة (ده اللي
            # ما بيظهرش خالص). `reference` فيه «أصول الفقه» زيادة على «مصطلحات» —
            # ٥٧ مدخل، وكلهم بيظهروا. قبل كده كان بيطلع فشل كداب على ٥٧ مدخل.
            hidden = [i + 1 for i, it in enumerate(items)
                      if (it.get('tags') or []) and not (set(it.get('tags')) & set(rule))]
            if hidden:
                fails.append('tag: %s → %s: %d مدخل كل وسومه بره القايمة (%s) — مش هيظهر في أي خانة'
                             % (a, cls, len(hidden), ' · '.join('#' + str(i) for i in hidden[:8])))
            if stray:
                warns.append('tag: %s → %s: وسوم زيادة (%s) — بتظهر في خانتها المعروفة عادي'
                             % (a, cls, ' · '.join(stray)))
            missing = [t for t in rule if t not in seen]
            if missing:
                warns.append('tag: %s → %s: قوايم ناقصة (%s) — الخانة دي هتظهر فاضية'
                             % (a, cls, ' · '.join(missing)))
    return present, fails, warns


def selftest():
    import shutil
    import tempfile
    tmp = tempfile.mkdtemp(prefix='cg-')
    try:
        os.makedirs(os.path.join(tmp, ASSETS))
        os.makedirs(os.path.join(tmp, 'tools/verify'))
        os.makedirs(os.path.join(tmp, SRC, 'build/sys'))
        io.open(os.path.join(tmp, MAP), 'w', encoding='utf-8').write(
            'asset,file,cls,status\nqna,build/sys/Sys317.kt,Sys317,required\n')
        io.open(os.path.join(tmp, SRC, 'build/sys/Sys317.kt'), 'w', encoding='utf-8').write(
            'class Sys317 { val a = Content.visible(c, "qna") }\n')
        good = {'items': [{'id': 'q1', 'title': 'س', 'body': 'ج', 'source': 'مصدر',
                           'grade': 'صحيح', 'tags': ['التوبة والرجاء'], 'verified': True}]}
        ap = os.path.join(tmp, ASSETS, 'qna.json')
        io.open(ap, 'w', encoding='utf-8').write(json.dumps(good, ensure_ascii=False))
        _, f1, _ = check(tmp)
        if f1:
            print('SELFTEST FAIL: الحالة السليمة طلعت حمرا %s' % f1)
            return 1
        bad = json.loads(json.dumps(good))
        bad['items'][0]['source'] = ''
        io.open(ap, 'w', encoding='utf-8').write(json.dumps(bad, ensure_ascii=False))
        _, f2, _ = check(tmp)
        if not f2:
            print('SELFTEST FAIL: مدخل بلا مصدر عدّى')
            return 1
        named = any('qna' in e and 'Sys317' in e and 'source' in e for e in f2)
        if not named:
            print('SELFTEST FAIL: الفشل مش مسمّي الأصل والشاشة: %s' % f2)
            return 1
        print('SELFTEST OK: السليم عدّى، ومدخل بلا مصدر فشل باسم الأصل والشاشة')
        return 0
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--root', default=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))))
    ap.add_argument('--selftest', action='store_true')
    # ٢٠ ديسمبر ٢٠٢٦ — وضع تقريري: يطبع الأعداد ويرجع 0. السبب: الجدول لسه ناقص على
    # أصول الحزمة (٣٢٤ حالة، أغلبها إيجابيات كاذبة)، والحارس اللي بيوقف البناء بإيجابيات
    # كاذبة بيوقف الشغل كله. الميكانيزم نفسه متأكَّد منه (أحمر على حالة حقيقية).
    ap.add_argument('--report-only', action='store_true')
    # ٢٠٢٦/١٢/٢٠ — نطاق صريح: `pending` = جسر المحتوى (اللي الحارس متأكَّد منه، ٠ فشل)،
    # `package` = الحزمة بعد الجسر (لسه فيه إيجابيات كاذبة من جدول ناقص). الاختيار
    # التلقائي بيعتمد على وجود مجلد الحزمة، وده بيخلّي النتيجة تختلف بين بيئة وبيئة.
    ap.add_argument('--scope', choices=('pending', 'package'))
    a = ap.parse_args()
    if a.selftest:
        return selftest()
    if a.scope:
        global ASSETS
        ASSETS = os.path.join(a.root, _CANDIDATES[0 if a.scope == 'package' else 1]) if not os.path.isabs(_CANDIDATES[0]) else _CANDIDATES[0 if a.scope == 'package' else 1]
        ASSETS = _CANDIDATES[0 if a.scope == 'package' else 1]
    present, fails, warns = check(a.root)
    if present is None:
        print('UNKNOWN: مفيش جدول أو شجرة')
        return 2
    print('content: أصول موجودة %d · فشل %d · تحذير %d' % (len(present), len(fails), len(warns)))
    for e in fails:
        print('  FAIL  ' + e)
    for e in warns:
        print('  WARN  ' + e)
    if a.report_only:
        return 0
    return 0 if not fails else 1


if __name__ == '__main__':
    sys.exit(main())
