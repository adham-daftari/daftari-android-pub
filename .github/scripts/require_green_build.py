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
import time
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


FREE_SUFFIXES = ('.md',)


def changed_files(since_sha):
    """ملفات اتغيرت بعد الـSHA الأخضر. يرجّع None لو مش قادر يقرا git (ساعتها نفشل بأمان)."""
    import subprocess
    try:
        out = subprocess.run(['git', 'diff', '--name-only', since_sha + '..HEAD'],
                             capture_output=True, text=True, timeout=30)
        if out.returncode != 0:
            return None
        return [l.strip() for l in out.stdout.splitlines() if l.strip()]
    except Exception:
        return None


def only_docs(files):
    """كل الملفات المتغيرة وثائق؟ (`.md` بس).

    **الوركفلو مستثنى عن قصد:** تعديل `.github/workflows/*.yml` بيغيّر الـCI نفسه، فالبناء
    اللي هيطلع منه محتاج دورة كاملة على الكوميت ده. الوثائق بس هي اللي «مجانية».
    """
    return bool(files) and all(f.endswith(FREE_SUFFIXES) and not f.startswith('.github/') for f in files)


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


FILE_CASES = (
    ('وثائق بس = مجاني', ['tools/ADHKAR_SCHEMA.md', 'docs/x.md'], True),
    ('كود kotlin = مش مجاني', ['app/src/main/java/A.kt'], False),
    ('gradle = مش مجاني', ['app/build.gradle'], False),
    ('وركفلو = مش مجاني', ['.github/workflows/unit-tests.yml'], False),
    ('وثيقة وسط كود = مش مجاني', ['a.md', 'app/src/x.kt'], False),
    ('مفيش تغيير = مش مجاني', [], False),
)


def selftest():
    bad = 0
    for name, files, expect in FILE_CASES:
        got = only_docs(files)
        ok = (got == expect)
        print('GATE_SELFTEST %s %s — only_docs=%s' % ('OK' if ok else 'FAIL', name, got))
        if not ok:
            bad += 1
    for name, runs, expect in SELFTEST_CASES:
        got, msg = decide(runs, 'deadbee')
        ok = (got == expect)
        print('GATE_SELFTEST %s %s — %s' % ('OK' if ok else 'FAIL', name, msg))
        if not ok:
            bad += 1
    # ٢٦ ديسمبر ٢٠٢٦ — الانتظار بيتجرّب بلا شبكة ولا نوم: ساعة وهمية ودالة جلب مزروعة.
    seq = [
        {'guards': [_r(1, 'success')], 'unit-tests': [{'id': 2, 'conclusion': None, 'status': 'in_progress'}]},
        {'guards': [_r(1, 'success')], 'unit-tests': [_r(2, 'success')]},
    ]
    calls = {'n': 0}

    def fake_fetch():
        i = min(calls['n'], len(seq) - 1)
        calls['n'] += 1
        return seq[i]

    ticks = {'t': 0}
    got_runs = wait_for_runs(fake_fetch, 120, step=30,
                             sleep=lambda s: ticks.__setitem__('t', ticks['t'] + s),
                             clock=lambda: ticks['t'])
    waited_ok = bool(got_runs.get('unit-tests')) and got_runs['unit-tests'][0].get('conclusion') == 'success'
    print('GATE_SELFTEST %s انتظار اللي لسه شغال لحد ما يخلص — %s' %
          ('OK' if waited_ok else 'FAIL', got_runs))
    if not waited_ok:
        bad += 1
    # ولو ما خلصش في المدة، بيرجع زي ما هو (والحكم بعدها بيقول «لسه شغال» مش «نجح»)
    seq2 = [{'guards': [_r(1, 'success')], 'unit-tests': [{'id': 3, 'conclusion': None, 'status': 'in_progress'}]}]
    ticks2 = {'t': 0}
    r2 = wait_for_runs(lambda: seq2[0], 60, step=30,
                       sleep=lambda s: ticks2.__setitem__('t', ticks2['t'] + s),
                       clock=lambda: ticks2['t'])
    timeout_ok = (r2['unit-tests'][0].get('conclusion') is None) and ticks2['t'] >= 60
    print('GATE_SELFTEST %s مدة الانتظار بتخلص وما بتدّعيش النجاح' % ('OK' if timeout_ok else 'FAIL'))
    if not timeout_ok:
        bad += 1
    if bad:
        print('GATE_SELFTEST FAILED: %d حالة من %d' % (bad, len(SELFTEST_CASES)))
        return False
    print('GATE_SELFTEST OK: %d حالة، الأخضر مش بيتقبل غير بحوارس واختبارات.' % len(SELFTEST_CASES))
    return True


def fetch(repo, tok, workflow_file, sha):
    q = ('?head_sha=%s&per_page=10' % sha) if sha else '?branch=main&per_page=30'
    url = 'https://api.github.com/repos/%s/actions/workflows/%s/runs%s' % (repo, workflow_file, q)
    req = urllib.request.Request(url, headers={
        'Authorization': 'Bearer ' + tok,
        'Accept': 'application/vnd.github+json',
        'User-Agent': 'daftari-build-gate',
    })
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.load(r).get('workflow_runs') or []


IN_FLIGHT = ('queued', 'in_progress', 'waiting', 'pending', 'requested')


def in_flight(runs):
    """فيه run على نفس الـSHA لسه ما خلصش؟ (منطق خالص، بيتجرّب في السيلف-تست)."""
    return any((r.get('conclusion') is None) and (str(r.get('status') or '') in IN_FLIGHT)
               for r in (runs or []))


def wait_for_runs(fetch_all, seconds, step=30, sleep=None, clock=None):
    """يستنى الوركفلوات اللي لسه شغالة على نفس الـSHA بدل ما يختمها حمرا.

    ٢٦ ديسمبر ٢٠٢٦ — **العيب اللي اتقاس:** جولة `r618j` على `c102efd` ختمت كل
    الآرتيفاكتس `red-unit-tests` مع إن Unit tests خلصت `success` بعد كده بدقايق.
    البوابة كانت بتقرا «لسه شغال» وتحوّلها «أحمر» — فجولة كاملة على كود سليم كانت
    هتترمي. القاعدة: **«لسه شغال» ≠ «أحمر»** — نستنى، ولو ما خلصش في المدة نقولها.
    """
    if sleep is None:
        sleep = time.sleep
    if clock is None:
        clock = time.time
    t0 = clock()
    runs = fetch_all()
    while True:
        pending = [label for _, label in REQUIRED
                   if not [r for r in (runs.get(label) or []) if r.get('conclusion') == 'success']
                   and in_flight(runs.get(label))]
        if not pending:
            return runs
        if clock() - t0 >= seconds:
            print('GATE_WAIT_TIMEOUT بعد %d ثانية — لسه شغال: %s' % (int(clock() - t0), ','.join(pending)))
            return runs
        print('GATE_WAIT %s لسه شغال على نفس الـSHA — استنى %d ثانية (من %d)' %
              (','.join(pending), step, seconds))
        sleep(step)
        runs = fetch_all()


def red_label(runs_by_workflow):
    """أسماء الوركفلوات الحمرا على نفس الـSHA — دي اللي بتتحط علامة على اللقطات."""
    red = []
    for _, label in REQUIRED:
        runs = runs_by_workflow.get(label) or []
        if not [r for r in runs if r.get('conclusion') == 'success']:
            red.append(label)
    return ','.join(red) if red else 'unknown'


def main():
    if '--selftest' in sys.argv:
        return 0 if selftest() else 1
    # البوابة بتجرّب نفسها في كل تشغيل: لو منطقها اتكسر، التشغيل يفشل قبل أي قرار.
    if not selftest():
        return 1

    # ٢٠ ديسمبر ٢٠٢٦ — مع `workflow_run` الـGITHUB_SHA بيبقى رأس الفرع مش بصمة اللي فتح
    # الجولة. `GATE_SHA` بيقول البوابة تفحص البصمة الصح.
    sha = os.environ.get('GATE_SHA') or os.environ.get('GITHUB_SHA', '')
    repo = os.environ.get('GITHUB_REPOSITORY', '')
    tok = os.environ.get('GITHUB_TOKEN', '')
    if not sha or not repo:
        print('BUILD=UNKNOWN — مفيش SHA أو ريبو في البيئة.')
        return 1

    def fetch_all():
        out = {}
        for workflow_file, label in REQUIRED:
            try:
                out[label] = fetch(repo, tok, workflow_file, sha)
            except Exception as e:
                print('BUILD=UNKNOWN — تعذّر قراءة حالة %s: %s' % (label, e))
                out[label] = []
        return out

    try:
        # ٢٧ ديسمبر ٢٠٢٦ — **الانتظار ٢٠ دقيقة كان بيختم جولات سليمة حمرا.**
        # `Unit tests` على 5dab081 و6f25347 خدت ١٩–٢٠ دقيقة، والبوابة كانت بتضرب
        # timeout قبلها بدقيقة وتسمّي الآرتيفاكت `red-unit-tests` والاختبارات نجحت.
        # الأحمر معناه «البناء مش متحقق» — مش «استعجلت». ٤٥ دقيقة تغطي أسوأ يوم شفناه.
        wait_seconds = int(os.environ.get('GATE_WAIT_SECONDS', '2700'))
    except ValueError:
        wait_seconds = 1200
    runs_by_workflow = wait_for_runs(fetch_all, wait_seconds)

    green, msg = decide(runs_by_workflow, sha)
    if not green:
        # ٢٠٢٦/١٢/٢٠ — «أخضر على أب قريب»: لو آخر كوميت أخضر وكل اللي بعده وثائق، البناء متطابق.
        # بنسأل عن آخر تشغيل ناجح على الفرع (مش على نفس الـSHA)، وبنقارن الشجرة.
        ok_run = None
        for workflow_file, label in REQUIRED:
            try:
                branch_runs = fetch(repo, tok, workflow_file, None)
            except Exception:
                branch_runs = []
            for r in branch_runs:
                if r.get('conclusion') == 'success' and r.get('head_sha') and r['head_sha'] != sha:
                    ok_run = r
                    break
            if ok_run:
                break
        if ok_run:
            files = changed_files(ok_run.get('head_sha', ''))
            if files is None:
                print('ANCESTOR_GREEN unverifiable — مش قادر أقرا git diff، ومش هعتبره أخضر.')
            else:
                print('ANCESTOR_CHANGED_FILES ' + (', '.join(files) if files else '(none)'))
                if only_docs(files):
                    print('BUILD=GREEN sha=%s (وثائق فقط بعد %s — البناء متطابق)' % (sha[:7], str(ok_run.get('head_sha', ''))[:7]))
                    return 0
                print('ANCESTOR_REJECTED — فيه ملفات مش وثائق، محتاج دورة كاملة على %s' % sha[:7])
    # ٢٤ ديسمبر ٢٠٢٦ — فصل «متعرفش تشحن» عن «متعرفش تبص».
    # حارس أحمر = مفيش شحن، **بس البص مسموح**: من غير الفصل ده، حارس واحد عطلان بيقفل
    # كل جولات اللقطات (حصل مرتين النهاردة)، وإحنا مش قادرين نشوف شاشة واحدة.
    # الأمان في العلامة: كل لقطة على SHA أحمر بتطلع معلّمة `red_guard=<اسم الحارس>`
    # في اسم الـartifact وفي `coverage-register.csv` — و«شافها بعينه» مش «متحقق».
    if not green and '--allow-red' in sys.argv:
        print(msg)
        print('BUILD_RED_OVERRIDE sha=%s red_guard=%s' % (sha[:7], red_label(runs_by_workflow)))
        print('BUILD_RED_OVERRIDE_NOTE — اللقطات دي «شافها بعينه» مش «متحقق»: الشحن لسه ممنوع لحد بناء أخضر.')
        return 0
    print(msg)
    return 0 if green else 1


if __name__ == '__main__':
    sys.exit(main())
