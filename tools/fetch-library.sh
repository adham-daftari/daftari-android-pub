#!/usr/bin/env bash
# يجيب نصوص المكتبة من مصادرها الأصلية ويتحقق من البصمة.
#
# النصوص نفسها مش متسجّلة في git (نصوص طرف تالت). اللي متسجّل: بيانات كل كتاب
# في library-src/meta/*.json وفيها corpus_raw_url و original_sha256، والبصمات
# في library-src/SHA256SUMS.txt.
#
# الاستخدام:  ./tools/fetch-library.sh [--verify-only]
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
meta="$here/library-src/meta"
out="$here/library-src/texts"
mkdir -p "$out"
python3 - "$meta" "$out" "$here/library-src/SHA256SUMS.txt" "${1:-}" <<'PY'
import glob, hashlib, json, os, sys, urllib.request
meta, out, sums_path, mode = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
sums = {}
if os.path.exists(sums_path):
    for line in open(sums_path, encoding='utf-8'):
        parts = line.split()
        if len(parts) == 2:
            sums[parts[1]] = parts[0]
rows = []
for f in sorted(glob.glob(os.path.join(meta, '*.json'))):
    d = json.load(open(f, encoding='utf-8'))
    rows.append((d.get('id', ''), d.get('corpus_raw_url', ''), d.get('original_sha256', '')))
fetched = verified = 0
for name, url, sha in rows:
    if not url:
        print('SKIP (no source url):', name)
        continue
    dest = os.path.join(out, name)
    if not os.path.exists(dest) and mode != '--verify-only':
        print('FETCH', name)
        urllib.request.urlretrieve(url, dest)
        fetched += 1
    if os.path.exists(dest):
        h = hashlib.sha256(open(dest, 'rb').read()).hexdigest()
        ok = (not sha) or h == sha
        print(('OK   ' if ok else 'BAD  '), name, h[:16])
        verified += 1 if ok else 0
print('fetched', fetched, '| verified', verified, 'of', len(rows))
PY
