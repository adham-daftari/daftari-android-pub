#!/usr/bin/env python3
"""بوابة `BUILD_RED`: جولة لقطات أو قياس ما تشتغلش على كوميت البناء فيه أحمر.

السبب (٢٠ ديسمبر ٢٠٢٦): `compile-only` كان فاشل على أربع كوميتات ورا بعض، وجولات
اللقطات والقياس كملت وصوّرت وقالت أرقام — يعني الأرقام كانت من كود مش بيتجمّع.
القاعدة: مفيش run أخضر لنفس الـSHA = `BUILD_RED` وexit 1.
"""
import json
import os
import sys
import urllib.request

sha = os.environ.get('GITHUB_SHA', '')
repo = os.environ.get('GITHUB_REPOSITORY', '')
tok = os.environ.get('GITHUB_TOKEN', '')
if not sha or not repo:
    print('BUILD=UNKNOWN — مفيش SHA أو ريبو في البيئة.')
    sys.exit(1)

url = ('https://api.github.com/repos/%s/actions/workflows/compile-only.yml/runs'
       '?head_sha=%s&per_page=10' % (repo, sha))
req = urllib.request.Request(url, headers={
    'Authorization': 'Bearer ' + tok,
    'Accept': 'application/vnd.github+json',
    'User-Agent': 'daftari-build-gate',
})
try:
    with urllib.request.urlopen(req, timeout=30) as r:
        data = json.load(r)
except Exception as e:
    print('BUILD=UNKNOWN — تعذّر قراءة حالة البناء: %s' % e)
    sys.exit(1)

runs = data.get('workflow_runs') or []
if not runs:
    print('BUILD_RED — مفيش run لـcompile-only على %s. شغّله الأول، الجولة ما بتقيسش كوميت مش مبني.' % sha[:7])
    sys.exit(1)
ok = [x for x in runs if x.get('conclusion') == 'success']
bad = [x for x in runs if x.get('conclusion') in ('failure', 'cancelled', 'timed_out')]
if ok:
    print('BUILD=GREEN sha=%s run=%s' % (sha[:7], ok[0]['id']))
    sys.exit(0)
print('BUILD_RED sha=%s — %d run ومفيش ولا واحد أخضر (فشل: %s).'
      % (sha[:7], len(runs), ','.join(str(x['id']) for x in bad) or 'لسه شغال'))
sys.exit(1)
