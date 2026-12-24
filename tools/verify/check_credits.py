#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس سجل المصادر — **الملف ما يدّعيش أكتر من اللي فيه.**

٢٤ ديسمبر ٢٠٢٦ — المقيس على `daftari-data/credits.json` (٧٥ مصدر، `daftari-credits/1`):
- **٣٥ مصدر `status_ar` بتاعهم فاضي** — الشاشة بتعرض الحالة، فالـ٣٥ هيتعرضوا بلا حالة،
  والمستخدم مش هيفرّق بينهم وبين «مؤكد».
- **`hisnmuslim` مكتوب عليه `مؤكد` و`licence_text` فاضي** — تأكيد بلا نص رخصة.
- و**٤ من ٥** من حقول الإثبات اللي كانت في `app-credits/v4`
  (`licence_text_bytes` · `licence_text_sha256` · `licence_text_fetched_at` ·
  `licence_text_source`) **مش موجودة في المخطط الجديد خالص** — صفر من ٧٥.

الحارس ده مش بيدقّق الرخص (ده شغل المدقق، ومفيش `sha` يثبته). بيدقّق **اتساق الملف مع نفسه**:
  • `status_ar` فاضي = فشل (كل مصدر لازم يقول حالته).
  • `status_ar` بيبدأ بـ«مؤكد» و`licence_text` فاضي = فشل.
  • `licence_text` فاضي و`status_ar` = «معلّق» = يعدّي (ده معنى «معلّق»).
  • `link_url` فاضي مع `render: true` = فشل **إلا لو السطر بيقول ليه**: مصدر مطبوع بلا نسخة
    رقمية موثّقة مشكلة حقيقية، وإخفاؤه كدب بالسكوت. فالقاعدة الأدق: **لينك فاضي + سبب مكتوب
    («مفيش رابط» في `notice_ar` أو `sources_note_ar`) = يعدّي · لينك فاضي بلا سبب = فشل.**
    الحارس مش بقى أسمن — بقى بيسأل سؤالًا أدق.
  • **`render != false` و`status_ar` فاضي = فشل** — السطر ده **بيتعرض للمستخدم** بلا حالة،
    وده مش «حالة ناقصة»: ده سطر بيوعد بحاجة مش مقولة. اللي مش جاهز يا `معلّق` يا `render:false`.
  • **كتاب في `library2/catalog.json` بلا سطر بنفس الـ`id` = فشل** (٢٤ ديسمبر ٢٠٢٦).
    كان ٣٧ من ٥٧ كتاب بلا سطر — منهم البخاري وفتح الباري وشرح النووي والمغني — وشاشة
    المصادر مش بتقول عنهم حاجة. **التغطية بالـ`id` مش بالاسم في `what_ar`**: التسامح ده
    هو اللي خلّى ١٤ كتاب يختفوا جوه سطر مجموعة واحد.

**القاعدة اللي الحارس بيحققها: الملف مش بيدّعي أكتر من اللي فيه.**
مش بيثبت إن الرخصة صح — بيثبت إن السجل **مش بيكدب على نفسه**. الباقي للمدقق.

الاستخدام: check_credits.py [--file PATH] [--selftest]
"""
import argparse
import json
import os
import sys
import tempfile

DEFAULT = 'app/src/main/assets/credits.json'
CATALOG = 'app/src/main/assets/library2/catalog.json'


def check(path, warn_only=False, catalog=None):
    if not os.path.isfile(path):
        print('CREDITS_GUARD SKIP — مفيش %s (بيتشحن من ريبو المحتوى)' % path)
        return 0
    try:
        doc = json.load(open(path, encoding='utf-8'))
    except Exception as e:
        print('CREDITS_GUARD FAIL — الملف مش JSON سليم: %s' % e)
        return 1
    sources = doc.get('sources') or []
    if not sources:
        print('CREDITS_GUARD FAIL — مفيش مصادر في %s' % path)
        return 1
    no_status, confirmed_blank, no_link, shown_no_status, no_link_excused = [], [], [], [], []
    for e in sources:
        sid = e.get('id') or '(بلا id)'
        st = (e.get('status_ar') or '').strip()
        lt = (e.get('licence_text') or '').strip()
        if not st:
            no_status.append(sid)
        elif st.startswith('مؤكد') and not lt:
            confirmed_blank.append(sid)
        if e.get('render') is True and not (e.get('link_url') or '').strip():
            # ٢٤ ديسمبر ٢٠٢٦ — القاعدة الأدق: لينك فاضي مسموح لو السطر بيقول ليه.
            excuse = ((e.get('notice_ar') or '') + ' ' + (e.get('sources_note_ar') or '')).strip()
            if 'مفيش رابط' in excuse:
                no_link_excused.append(sid)
            else:
                no_link.append(sid)
        if e.get('render') is not False and not st:
            shown_no_status.append(sid)
    print('CREDITS_GUARD sources=%d schema=%s' % (len(sources), doc.get('schema', '?')))
    for sid in no_status:
        print('  CREDITS_NO_STATUS id=%s' % sid)
    for sid in confirmed_blank:
        print('  CREDITS_CONFIRMED_WITHOUT_TEXT id=%s' % sid)
    for sid in no_link:
        print('  CREDITS_NO_LINK id=%s' % sid)
    for sid in shown_no_status:
        print('  CREDITS_SHOWN_WITHOUT_STATUS id=%s' % sid)
    # ٢٤ ديسمبر ٢٠٢٦ — القاعدة الخامسة: كل كتاب في الكتالوج له سطر بنفس الـ`id`.
    missing_books = []
    if catalog and os.path.isfile(catalog):
        try:
            cat = json.load(open(catalog, encoding='utf-8'))
            books = cat.get('books') or {}
            keys = list(books.keys()) if isinstance(books, dict) else [b.get('id') for b in books]
            have = {e.get('id') for e in sources}
            missing_books = [b for b in keys if b and b not in have]
        except Exception as e:
            print('CREDITS_GUARD FAIL — الكتالوج مش مقروء: %s' % e)
            return 1
        print('CREDITS_GUARD catalog books=%d covered=%d missing=%d'
              % (len(keys), len(keys) - len(missing_books), len(missing_books)))
        for b in missing_books:
            print('  CREDITS_BOOK_WITHOUT_ROW id=%s' % b)
    elif catalog:
        print('CREDITS_GUARD SKIP — مفيش كتالوج على %s' % catalog)

    bad = len(no_status) + len(confirmed_blank) + len(no_link) + len(missing_books)
    if bad:
        # ٢٤ ديسمبر ٢٠٢٦ — الوضع الافتراضي **بوابة** (فشل). `--warn-only` للـpreflight
        # المحلي بس، لأن الملف بيتشحن من ريبو المحتوى و٣٦ عيب محتوى مش هيتصلحوا في كوميت
        # كود. البوابة الحقيقية مكانها الـCI بعد ما المحتوى يتصلح — مش تتحول لتحذير دائم.
        print('CREDITS_GUARD %s — %d عيب: %d بلا حالة (منهم %d بيتعرضوا) · '
              '%d مؤكد بلا نص · %d بلا رابط · %d كتاب بلا سطر'
              % ('WARN' if warn_only else 'FAIL', bad, len(no_status),
                 len(shown_no_status), len(confirmed_blank), len(no_link),
                 len(missing_books)))
        return 0 if warn_only else 1
    if no_link_excused:
        print('CREDITS_GUARD بلا رابط بسبب مكتوب: %d — %s'
              % (len(no_link_excused), ', '.join(no_link_excused[:8])))
    print('CREDITS_GUARD OK — كل مصدر له حالة، وكل «مؤكد» له نص، وكل معروض له رابط أو سبب، '
          'وكل كتاب في الكتالوج له سطر')
    return 0


def selftest():
    cases = []
    d = tempfile.mkdtemp(prefix='credits-guard-')

    def write(name, sources):
        p = os.path.join(d, name)
        json.dump({'schema': 'x', 'sources': sources}, open(p, 'w', encoding='utf-8'),
                  ensure_ascii=False)
        return p

    ok = write('ok.json', [{'id': 'a', 'status_ar': 'مؤكد', 'licence_text': 'نص',
                            'render': True, 'link_url': 'https://x'}])
    pending = write('pending.json', [{'id': 'b', 'status_ar': 'معلّق', 'licence_text': '',
                                      'render': False}])
    no_status = write('nostatus.json', [{'id': 'c', 'status_ar': '', 'licence_text': 'نص',
                                         'render': False}])
    confirmed_blank = write('blank.json', [{'id': 'd', 'status_ar': 'مؤكد', 'licence_text': '',
                                            'render': False}])
    no_link = write('nolink.json', [{'id': 'e', 'status_ar': 'مؤكد', 'licence_text': 'نص',
                                     'render': True}])
    no_link_excused = write('nolinkexcused.json', [{'id': 'f', 'status_ar': 'معلّق',
                                                   'licence_text': '',
                                                   'render': True, 'link_url': '',
                                                   'notice_ar': 'المصدر مطبوع — مفيش نسخة رقمية موثّقة، فمفيش رابط.'}])
    cat_full = os.path.join(d, 'cat2.json')
    json.dump({'books': {'a': {}, 'z': {}}}, open(cat_full, 'w', encoding='utf-8'))
    cat_empty = os.path.join(d, 'cat0.json')
    json.dump({'books': {}}, open(cat_empty, 'w', encoding='utf-8'))
    for label, path, want, cat in (
            ('أخضر: مصدر مكتمل', ok, 0, None),
            ('أخضر: معلّق بلا نص', pending, 0, None),
            ('أحمر: بلا حالة', no_status, 1, None),
            ('أحمر: مؤكد بلا نص', confirmed_blank, 1, None),
            ('أحمر: معروض بلا رابط', no_link, 1, None),
            ('أخضر: بلا رابط بسبب مكتوب', no_link_excused, 0, None),
            ('أحمر: كتاب في الكتالوج بلا سطر', ok, 1, cat_full),
            ('أخضر: كتالوج فاضي', ok, 0, cat_empty)):
        got = 0 if check(path, catalog=cat) == 0 else 1
        mark = 'OK' if got == want else 'WRONG'
        print('SELFTEST %s — %s (متوقع %s · طلع %s)'
              % (mark, label, 'أخضر' if want == 0 else 'أحمر', 'أخضر' if got == 0 else 'أحمر'))
        cases.append(got == want)
    if not all(cases):
        print('SELFTEST FAIL')
        return 1
    print('SELFTEST OK — %d حالة' % len(cases))
    print('SELFTEST_EXPECTED_RED=4')
    return 0


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--file', default=DEFAULT)
    ap.add_argument('--selftest', action='store_true')
    ap.add_argument('--warn-only', action='store_true')
    ap.add_argument('--catalog', default=CATALOG)
    a = ap.parse_args(argv)
    return selftest() if a.selftest else check(a.file, a.warn_only, a.catalog)


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
