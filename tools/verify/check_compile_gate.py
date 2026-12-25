#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""حارس: الكوميت الحالي عدّى الكومبايلر؟

٢٥ ديسمبر ٢٠٢٦ — **السبب.** جولة `full1` اتحرقت على `Unresolved reference: gold`: عشرة
استدعاءات عارية جوّه `B4Kit.kt` فضلت بتنده اسم دالة اتغيّر. كل الحوارس الساكنة قالت أخضر
(بتقيس أنماط نص كتبتها أنا)، والكومبايلر وحده شافها — بعد ما الجولة كاملة راحت.

`preflight` ماعندهاش Android SDK ولا gradle wrapper محليًا، فمستحيل تعمل `compileDebugKotlin`
بنفسها. اللي بتعمله البوابة دي: تسأل **نتيجة الكومبايل في CI للكوميت نفسه**.
- `success` ⇒ OK
- `failure` / `cancelled` / `timed_out` ⇒ **FAIL** (متـpushش ومتبعتش تقرير)
- `queued` / `in_progress` ⇒ NOTE (لسه بيتبني، متستناش عليه هنا)
- مفيش رن للكوميت ⇒ NOTE (لسه متدفعش: البوابة بتشتغل على push)

الاستخدام: python3 tools/verify/check_compile_gate.py [--selftest]
"""
import json
import os
import subprocess
import sys
import urllib.request

REPO = 'adham-daftari/daftari-android-pub'
WORKFLOW = 'compile-only.yml'
TOKEN_PATHS = ['/workspace/.secrets/gh_token', os.path.expanduser('~/.gh_token')]


def token():
    for p in TOKEN_PATHS:
        if os.path.exists(p):
            t = open(p, encoding='utf-8').read().strip()
            if t:
                return t
    return os.environ.get('GH_TOKEN') or os.environ.get('GITHUB_TOKEN')


def head_sha():
    try:
        out = subprocess.run(['git', 'rev-parse', 'HEAD'], capture_output=True, text=True, timeout=20)
        return out.stdout.strip()
    except Exception:
        return ''


def runs_for(sha, tok):
    url = ('https://api.github.com/repos/%s/actions/workflows/%s/runs?head_sha=%s&per_page=5'
           % (REPO, WORKFLOW, sha))
    req = urllib.request.Request(url, headers={
        'Authorization': 'Bearer %s' % tok,
        'Accept': 'application/vnd.github+json',
        'User-Agent': 'daftari-guard',
    })
    with urllib.request.urlopen(req, timeout=25) as r:
        return json.load(r).get('workflow_runs', [])


def decide(runs):
    """(حالة, تفاصيل) — الحالة: ok / fail / pending / none."""
    if not runs:
        return 'none', ''
    r = runs[0]
    st, cc = r.get('status'), r.get('conclusion')
    if st != 'completed':
        return 'pending', '%s %s' % (st, r.get('id'))
    if cc == 'success':
        return 'ok', '%s' % r.get('id')
    return 'fail', '%s %s' % (cc, r.get('id'))


def selftest():
    cases = [
        ([], 'none'),
        ([{'status': 'completed', 'conclusion': 'success', 'id': 1}], 'ok'),
        ([{'status': 'completed', 'conclusion': 'failure', 'id': 2}], 'fail'),
        ([{'status': 'in_progress', 'conclusion': None, 'id': 3}], 'pending'),
    ]
    bad = 0
    for runs, want in cases:
        got, _ = decide(runs)
        if got != want:
            print('COMPILE_GATE_SELFTEST_FAIL want=%s got=%s' % (want, got))
            bad += 1
    print('COMPILE_GATE_SELFTEST=%s (حالات=%d · غلط=%d)' % ('OK' if bad == 0 else 'FAIL', len(cases), bad))
    return 0 if bad == 0 else 1


def main():
    if '--selftest' in sys.argv:
        return selftest()
    tok = token()
    if not tok:
        print('COMPILE_GATE=SKIP (مفيش توكن — البوابة بتقرا نتيجة CI)')
        return 0
    sha = head_sha()
    if not sha:
        print('COMPILE_GATE=SKIP (مش ريبو git)')
        return 0
    try:
        runs = runs_for(sha, tok)
    except Exception as e:
        print('COMPILE_GATE=SKIP (تعذّر قراءة API: %s)' % type(e).__name__)
        return 0
    state, detail = decide(runs)
    short = sha[:7]
    if state == 'ok':
        print('COMPILE_GATE=OK sha=%s run=%s' % (short, detail))
        return 0
    if state == 'fail':
        print('FAIL COMPILE_GATE sha=%s %s — الكوميت ده مش بيتبني. متبعتش تقرير ولا جولة.' % (short, detail))
        return 2
    if state == 'pending':
        print('COMPILE_GATE=PENDING sha=%s %s — لسه بيتبني؛ استنى الإشارة قبل أي جولة.' % (short, detail))
        return 0
    print('COMPILE_GATE=NONE sha=%s — مفيش رن كومبايل للكوميت ده (لسه متدفعش، أو البوابة ماشتغلتش عليه).' % short)
    return 0


if __name__ == '__main__':
    sys.exit(main())
