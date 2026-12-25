#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: كل أصل في الكود موجود في الحزمة، وكل أصل في الحزمة معروف في الكود.

٢٥ ديسمبر ٢٠٢٦ — `BookCovers.kt` بيعرّف خريطة صورة ← كتاب (`covers/cover-01.jpg` …
`covers/cover-11.jpg`) و`existingAsset` بترجع `null` لو الملف مش هناك، فالشاشة بترسم
بالكود. ده سلوك سليم — **بس معناها إن الأصل لو اختفى مفيش حاجة تحمر**: لا البناء ولا
أي حارس. القاعدة اللي وُعد بها المستخدم: «الحارس يوقف البناء لو أصل اختفى».

الاتجاهين:
  ١) مسار في الكود ومش في الحزمة ⇒ أحمر — إلا لو مسجّل في `assets-pending.json` بسبب.
  ٢) ملف في الحزمة ومش في الكود ⇒ أحمر (أصل مشحون بيزود الحجم ومحدش بيستخدمه).
  ٣) مسجّل «مستني» ووصل فعلًا ⇒ أحمر (السطر بقى كذب، امسحه).

**ليه `pending` مش تخطّي:** الأصل الناقص النهاردة عيب مسجّل بالاسم، مش صمت. وأول ما
الصورة توصل الحارس بيقولك امسح السطر — فالقايمة ما تعفّنش.

الاستخدام: python3 tools/verify/check_assets_present.py [--selftest]
"""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, 'app/src/main/assets')
PENDING = os.path.join(ROOT, 'tools/verify/assets-pending.json')
COVERS_KT = os.path.join(ROOT, 'app/src/main/java/com/daftari/app/library/BookCovers.kt')

# مجلدات الأصول اللي ليها خريطة في الكود. كل واحد: (ملف الكود، بادئة المجلد)
FAMILIES = [
    (COVERS_KT, 'covers/'),
]
PATH_RE = re.compile(r'"(covers/[A-Za-z0-9._-]+)"')


def mapped_paths():
    out = {}
    for kt, prefix in FAMILIES:
        if not os.path.isfile(kt):
            continue
        src = open(kt, encoding='utf-8').read()
        for m in PATH_RE.finditer(src):
            out[m.group(1)] = os.path.basename(kt)
    return out


def present(prefix):
    """**الملفات المشحونة بس** — اللي على مستوى `covers/` نفسه.

    ٢٥ ديسمبر ٢٠٢٦ — أول نسخة كانت بتعدّ كل ملف في المجلد، فطلعت `covers/_source/` و
    `covers/_tafsir/` و`covers/source/` «أصول مشحونة بلا خريطة» وهي أصول خام مقصود
    وجودها (مصادر الأغلفة). المشحون اللي الخريطة بتحكم عليه هو `covers/cover-*.jpg`
    في الجذر. المجلدات الفرعية مصادر، مش أغلفة معروضة.
    """
    d = os.path.join(ASSETS, prefix.rstrip('/'))
    if not os.path.isdir(d):
        return set()
    return set(prefix + f for f in os.listdir(d)
               if os.path.isfile(os.path.join(d, f)) and f.startswith('cover-'))


def evaluate(mapped, have, pending):
    missing = sorted(p for p in mapped if p not in have and p not in pending)
    unused = sorted(p for p in have if p not in mapped
                    and not (p in UNUSED_KNOWN and not _expired(UNUSED_KNOWN[p][1])))
    stale = sorted(p for p in pending if p in have)
    return missing, unused, stale


def selftest():
    ok = True
    mapped = {'covers/a.jpg': 'x', 'covers/b.jpg': 'x'}
    have = {'covers/a.jpg', 'covers/c.jpg'}
    pending = {'covers/b.jpg', 'covers/a.jpg'}
    missing, unused, stale = evaluate(mapped, have, pending)
    if missing:
        print('SELFTEST_FAIL 1 — مسجّل «مستني» لازم يعدّي: %s' % missing)
        ok = False
    if unused != ['covers/c.jpg']:
        print('SELFTEST_FAIL 2 — أصل مشحون بلا خريطة لازم يحمر: %s' % unused)
        ok = False
    if stale != ['covers/a.jpg']:
        print('SELFTEST_FAIL 3 — «مستني» وصل لازم يحمر: %s' % stale)
        ok = False
    missing, unused, stale = evaluate(mapped, set(), set())
    if missing != ['covers/a.jpg', 'covers/b.jpg']:
        print('SELFTEST_FAIL 4 — مسار مش في الحزمة ومش مسجّل لازم يحمر: %s' % missing)
        ok = False
    print('ASSETS_PRESENT_SELFTEST=%s' % ('OK' if ok else 'FAIL'))
    return 0 if ok else 1


# ٢٥ ديسمبر ٢٠٢٦ — **ملفات محتوى بيقراها التطبيق بمسارها المباشر.**
# مش أغلفة ومش ليها خريطة في الكود، فمش داخلة في الاتجاهين اللي فوق. ولحد النهارده
# الحارس ده كان **أداة يدوية مش موصولة بأي workflow**، يعني ملف محتوى ناقص كان بيعدّي
# وينتج APK ناقص بصمت. القاعدة اللي وعدنا بها المستخدم: «الحارس يوقف البناء لو أصل اختفى».
# `app/src/main/assets/*` مستثنى في `.gitignore` (المحتوى بيتنسخ من الريبو الخاص وقت
# البناء) — فالملف ممكن يبان في الريبو ومش يوصل الحزمة. الفحص ده هو اللي بيمنع ده.
# ٢٥ ديسمبر ٢٠٢٦ — **أصول مشحونة ولسه مش مربوطة، بسبب مكتوب.** الحارس بقى موصول
# بالبناء، فأول تشغيل حقيقي كشف ٣ أغلفة في الحزمة ومش في أي خريطة في الكود
# (`cover-12/13/14`). دول أغلفة المستخدم الحقيقية اللي وصلت ٢٥ ديسمبر ومحتاجة
# **تصنيف بالعين** (بند مؤجّل بعد ٢٧). تسجيلهم هنا **إقرار بالعيب مش تخطّي له**:
# الحارس بيفضل أحمر لو ظهر أصل رابع مش مسجّل.
UNUSED_KNOWN = {
    # ٢٥ ديسمبر ٢٠٢٦ — فُتحت الستة واتقرأ الاسم المحفور على كل واحد. دول أغلفة
    # **تفسير** دخلت على ترقيم أغلفة الكتب: ١٠/١١/١٢ «تفسير القرآن العظيم» ج١/ج٢/ج٣،
    # ١٣ «التفسير الميسر»، ١٤ «علامات الساعة».
    # ١٠ و١١ كانوا مربوطين بالبداية والنهاية ج١/ج٢ — يعني اسم تفسير على كتاب تاريخ.
    # الربط اتشال، والملفات على الرف لحد ما `forLibrary` تتعامل مع معرّفات مش رقمية
    # (`tafsir` مش بيبدأ برقم، فالدالة بترجع null من أول سطر).
    'covers/cover-10.jpg': ('تفسير القرآن العظيم ج١ — محتاج ربط بمفتاح tafsir بعد تعديل forLibrary (٢٥ ديسمبر)', '2026-12-28'),
    'covers/cover-11.jpg': ('تفسير القرآن العظيم ج٢ — محتاج ربط بمفتاح tafsir بعد تعديل forLibrary (٢٥ ديسمبر)', '2026-12-28'),
    'covers/cover-12.jpg': ('تفسير القرآن العظيم ج٣ — محتاج ربط بمفتاح tafsir بعد تعديل forLibrary (٢٥ ديسمبر)', '2026-12-28'),
    'covers/cover-13.jpg': ('التفسير الميسر — الكتاب مش في library2/catalog.json، ممنوع غلاف لكتاب مش موجود (٢٥ ديسمبر)', '2026-12-28'),
    'covers/cover-14.jpg': ('علامات الساعة — الكتاب مش في library2/catalog.json، ممنوع غلاف لكتاب مش موجود (٢٥ ديسمبر)', '2026-12-28'),
}


def _expired(until, today=None):
    """الإقرار المؤقت بيخلص. **إقرار بلا مدة بيبقى تخطّي بعد أسبوع.**

    ٢٥ ديسمبر ٢٠٢٦ — طلب الوالد: «حط تاريخ: لو التصنيف ما حصلش قبل ٢٨ ديسمبر،
    الحارس يحمرّ تاني». التاريخ جزء من الاستثناء مش حاشية عليه.
    """
    import datetime
    t = today or datetime.date.today().isoformat()
    return str(until) < str(t)


REQUIRED = {
    'tajweed/makharij_letters.jsonl':
        'جدول الحرف ← المخرج (٢٩ حرف · ١٧ مخرجًا) — شاشة التجويد بتقراه',
}


def required_missing():
    return sorted(p for p in REQUIRED if not os.path.isfile(os.path.join(ASSETS, p)))


def main():
    if '--selftest' in sys.argv:
        return selftest()
    if not os.path.isfile(COVERS_KT):
        print('FAIL ASSETS_PRESENT_NO_MAP — مفيش %s' % COVERS_KT)
        return 2
    mapped = mapped_paths()
    pending = {}
    if os.path.isfile(PENDING):
        try:
            pending = json.load(open(PENDING, encoding='utf-8')).get('pending', {})
        except Exception as e:
            print('FAIL ASSETS_PENDING_INVALID — %s: %s' % (PENDING, e))
            return 2
    have = set()
    for _, prefix in FAMILIES:
        have |= present(prefix)
    missing, unused, stale = evaluate(mapped, have, pending)
    print('ASSETS_PRESENT mapped=%d in_package=%d pending=%d missing=%d unused=%d stale=%d'
          % (len(mapped), len(have), len(pending), len(missing), len(unused), len(stale)))
    for p in missing:
        print('FAIL ASSET_MISSING %s — في الكود ومش في الحزمة ومش مسجّل «مستني»' % p)
    for p in unused:
        print('FAIL ASSET_UNUSED %s — في الحزمة ومش في أي خريطة في الكود' % p)
    for p in sorted(UNUSED_KNOWN):
        if p in have:
            why, until = UNUSED_KNOWN[p]
            if _expired(until):
                print('FAIL KNOWN_UNUSED_EXPIRED %s — الإقرار المؤقت خلص (%s) والملف لسه بلا استخدام'
                      % (p, until))
            else:
                print('KNOWN_UNUSED %s — %s — لحد %s' % (p, why, until))
    for p in stale:
        print('FAIL ASSET_PENDING_STALE %s — مسجّل «مستني» وهو موجود؛ امسح السطر من assets-pending.json' % p)
    bad = bool(missing or unused or stale)
    rm = required_missing()
    print('ASSETS_REQUIRED declared=%d missing=%d' % (len(REQUIRED), len(rm)))
    for p in rm:
        print('FAIL CONTENT_MISSING %s — التطبيق بيقراه بالمسار ده ومش في الحزمة (%s)'
              % (p, REQUIRED[p]))
    if rm:
        bad = True
    print('ASSETS_PRESENT_RESULT=%s' % ('FAIL' if bad else 'OK'))
    return 2 if bad else 0


if __name__ == '__main__':
    sys.exit(main())
