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
  • `link_url` فاضي مع `render: true` = فشل (مصدر بيتعرض بلا رابط).
  • **`render != false` و`status_ar` فاضي = فشل** — السطر ده **بيتعرض للمستخدم** بلا حالة،
    وده مش «حالة ناقصة»: ده سطر بيوعد بحاجة مش مقولة. اللي مش جاهز يا `معلّق` يا `render:false`.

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


def check(path, warn_only=False):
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
    no_status, confirmed_blank, no_link, shown_no_status = [], [], [], []
    for e in sources:
        sid = e.get('id') or '(بلا id)'
        st = (e.get('status_ar') or '').strip()
        lt = (e.get('licence_text') or '').strip()
        if not st:
            no_status.append(sid)
        elif st.startswith('مؤكد') and not lt:
            confirmed_blank.append(sid)
        if e.get('render') is True and not (e.get('link_url') or '').strip():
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
    bad = len(no_status) + len(confirmed_blank) + len(no_link)
    if bad:
        # ٢٤ ديسمبر ٢٠٢٦ — الوضع الافتراضي **بوابة** (فشل). `--warn-only` للـpreflight
        # المحلي بس، لأن الملف بيتشحن من ريبو المحتوى و٣٦ عيب محتوى مش هيتصلحوا في كوميت
        # كود. البوابة الحقيقية مكانها الـCI بعد ما المحتوى يتصلح — مش تتحول لتحذير دائم.
        print('CREDITS_GUARD %s — %d عيب: %d بلا حالة (منهم %d بيتعرضوا) · '
              '%d مؤكد بلا نص · %d بلا رابط'
              % ('WARN' if warn_only else 'FAIL', bad, len(no_status),
                 len(shown_no_status), len(confirmed_blank), len(no_link)))
        return 0 if warn_only else 1
    print('CREDITS_GUARD OK — كل مصدر له حالة، وكل «مؤكد» له نص، وكل معروض له رابط')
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
    for label, path, want in (
            ('أخضر: مصدر مكتمل', ok, 0),
            ('أخضر: معلّق بلا نص', pending, 0),
            ('أحمر: بلا حالة', no_status, 1),
            ('أحمر: مؤكد بلا نص', confirmed_blank, 1),
            ('أحمر: معروض بلا رابط', no_link, 1)):
        got = 0 if check(path) == 0 else 1
        mark = 'OK' if got == want else 'WRONG'
        print('SELFTEST %s — %s (متوقع %s · طلع %s)'
              % (mark, label, 'أخضر' if want == 0 else 'أحمر', 'أخضر' if got == 0 else 'أحمر'))
        cases.append(got == want)
    if not all(cases):
        print('SELFTEST FAIL')
        return 1
    print('SELFTEST OK — %d حالة' % len(cases))
    print('SELFTEST_EXPECTED_RED=3')
    return 0


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument('--file', default=DEFAULT)
    ap.add_argument('--selftest', action='store_true')
    ap.add_argument('--warn-only', action='store_true')
    a = ap.parse_args(argv)
    return selftest() if a.selftest else check(a.file, a.warn_only)


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
