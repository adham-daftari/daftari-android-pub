#!/usr/bin/env python3
"""بوابة `BUILD_RED`: جولة لقطات أو قياس ما تشتغلش على كوميت البناء فيه أحمر.

**٢٠٢٦/١٢/٢٠ — البوابة كانت بتوهم.** كانت بتفحص `compile-only` بس، و`compile-only`
مابيشغّلش اختبارات الوحدة. النتيجة: ٤٠ كوميت ورا بعض طلعوا «BUILD=GREEN» والاختبارات
فيهم حمرا (٩ اختبارات مكتبة بتموت على `SQLiteException` في `LibraryStore`)، وجولات
اللقطات صوّرت على كود مش متأكد إنه شغال. القاعدة الجديدة: **أخضر = تجميع + اختبارات**،
والاتنين لازم يكونوا نجحوا على نفس الـSHA.

الفحص بيتجرّب على حالات مزروعة قبل ما يشتغل على الحقيقة (`--selftest`): حالة كومبايل
أخضر لوحده لازم تفشل، وحالة اختبارات حمرا لازم تفشل، والاتنين خضر لازم يعدّوا.
بوابة ما اتجرّبتش على عيب مش بوابة.
"""
import json
import os
import sys
import urllib.request

# الوركفلوات اللي لازم تكون خضر على نفس الـSHA. الترتيب مش مهم؛ الاتنين شرط.
# ٢٠٢٦/١٢/٢٠ — الحوارس والاختبارات في جوبين منفصلين بيتشغلوا مع بعض. البوابة بتطلب الاتنين:
# قبل كده جوب واحد كان بيموت في أول حارس، والاختبارات ما بتوصلش أبدًا، وأهم سؤال فضل بلا جواب ساعات.
REQUIRED = (
    ('guards-sweep.yml', 'guards'),
    ('unit-tests.yml', 'unit-tests'),
)

RED = ('failure', 'cancelled', 'timed_out', 'action_required', 'stale')


def decide(runs_by_workflow, sha):
    """يرجّع (green, message). منطق خالص: مدخلاته قوايم runs، مفيش شبكة ولا بيئة."""
    short = sha[:7]
    missing, red = [], []
    for _, label in REQUIRED:
        runs = runs_by_workflow.get(label) or []
        if not runs:
            missing.append(label)
            continue
        if not [r for r in runs if r.get('conclusion') == 'success']:
            done = [r for r in runs if r.get('conclusion') in RED]
            if done:
                red.append('%s (فشل: %s)' % (label, ','.join(str(r['id']) for r in done)))
            else:
                missing.append('%s (لسه شغال)' % label)
    if red:
        return False, 'BUILD_RED sha=%s — %s' % (short, ' · '.join(red))
    if missing:
        return False, 'BUILD_RED sha=%s — ناقص: %s. البوابة بتحتاج حوارس + اختبارات على نفس الكوميت.' % (
            short, ' · '.join(missing))
    return True, 'BUILD=GREEN sha=%s (تجميع + اختبارات)' % short


def _r(run_id, conclusion):
    return {'id': run_id, 'conclusion': conclusion}


SELFTEST_CASES = (
    # (اسم الحالة، runs، المتوقع)
    ('حوارس خضرا والاختبارات ما اشتغلتش = أحمر',
     {'guards': [_r(1, 'success')], 'unit-tests': []}, False),
    ('حوارس خضرا واختبارات حمرا = أحمر',
     {'guards': [_r(1, 'success')], 'unit-tests': [_r(2, 'failure')]}, False),
    ('حوارس واختبارات خضرا = أخضر',
     {'guards': [_r(1, 'success')], 'unit-tests': [_r(2, 'success')]}, True),
    ('مفيش ولا run = أحمر',
     {'guards': [], 'unit-tests': []}, False),
    ('اختبارات لسه شغالة = أحمر',
     {'guards': [_r(1, 'success')], 'unit-tests': [_r(2, None)]}, False),
)


def selftest():
    bad = 0
    for name, runs, expect in SELFTEST_CASES:
        got, msg = decide(runs, 'deadbee')
        ok = (got == expect)
        print('GATE_SELFTEST %s %s — %s' % ('OK' if ok else 'FAIL', name, msg))
        if not ok:
            bad += 1
    if bad:
        print('GATE_SELFTEST FAILED: %d حالة من %d' % (bad, len(SELFTEST_CASES)))
        return False
    print('GATE_SELFTEST OK: %d حالة، الأخضر مش بيتقبل غير بحوارس واختبارات.' % len(SELFTEST_CASES))
    return True


def fetch(repo, tok, workflow_file, sha):
    url = ('https://api.github.com/repos/%s/actions/workflows/%s/runs'
           '?head_sha=%s&per_page=10' % (repo, workflow_file, sha))
    req = urllib.request.Request(url, headers={
        'Authorization': 'Bearer ' + tok,
        'Accept': 'application/vnd.github+json',
        'User-Agent': 'daftari-build-gate',
    })
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.load(r).get('workflow_runs') or []


def main():
    if '--selftest' in sys.argv:
        return 0 if selftest() else 1
    # البوابة بتجرّب نفسها في كل تشغيل: لو منطقها اتكسر، التشغيل يفشل قبل أي قرار.
    if not selftest():
        return 1

    sha = os.environ.get('GITHUB_SHA', '')
    repo = os.environ.get('GITHUB_REPOSITORY', '')
    tok = os.environ.get('GITHUB_TOKEN', '')
    if not sha or not repo:
        print('BUILD=UNKNOWN — مفيش SHA أو ريبو في البيئة.')
        return 1

    runs_by_workflow = {}
    for workflow_file, label in REQUIRED:
        try:
            runs_by_workflow[label] = fetch(repo, tok, workflow_file, sha)
        except Exception as e:
            print('BUILD=UNKNOWN — تعذّر قراءة حالة %s: %s' % (label, e))
            return 1

    green, msg = decide(runs_by_workflow, sha)
    print(msg)
    return 0 if green else 1


if __name__ == '__main__':
    sys.exit(main())
