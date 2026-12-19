#!/usr/bin/env bash
# بوابة أصول الإصدار: تقارن محتوى APK بـtools/release-assets-allowlist.txt.
# الاستخدام: tools/verify-release-assets.sh <apk> [--internal|--final]
#   --internal (افتراضي): يفشل على DENY موجود أو مدخل غير مسجَّل.
#   --final: زيادة، يفشل على أي أصل حالته مش CLEARED.
set -euo pipefail
apk="${1:?usage: verify-release-assets.sh <apk> [--internal|--final]}"
mode="${2:---internal}"
here=$(cd "$(dirname "$0")" && pwd)
python3 - "$apk" "$here/release-assets-allowlist.txt" "$mode" <<'PY'
import sys, os, fnmatch
from zipfile import ZipFile
apk, listfile, mode = sys.argv[1], sys.argv[2], sys.argv[3]
rules = []
for raw in open(listfile, encoding='utf-8'):
    line = raw.split('#', 1)[0].strip()
    if not line:
        continue
    parts = line.split(None, 2)
    kind, pattern = parts[0].upper(), parts[1]
    status = (parts[2].split(None, 1)[0].upper() if len(parts) > 2 else 'PENDING')
    rules.append((kind, pattern, status))
allow = [(p, s) for k, p, s in rules if k == 'ALLOW']
deny = [(p, s) for k, p, s in rules if k == 'DENY']

def match(pairs, name):
    for p, s in pairs:
        if name == p or name.startswith(p.rstrip('*').rstrip('/') + '/') or fnmatch.fnmatch(name, p):
            return p, s
    return None

# مدخلات المجلدات (بتنتهي بـ/) مش أصول: بعض أدوات الزيب بتحطها، وAAPT2 ما بيحطهاش.
names = sorted(n for n in ZipFile(apk).namelist() if n.startswith('assets/') and not n.endswith('/'))
bad = []
for n in names:
    d = match(deny, n)
    if d:
        bad.append(('DENY', n, d[0]))
        continue
    a = match(allow, n)
    if not a:
        bad.append(('UNLISTED', n, '-'))
    elif mode == '--final' and a[1] != 'CLEARED':
        bad.append((a[1], n, a[0]))

print(f"apk: {apk}")
print(f"mode: {mode}")
print(f"assets entries: {len(names)}")
print(f"violations: {len(bad)}")
for kind, n, rule in bad[:80]:
    print(f"  {kind:<9} {n}   (rule {rule})")
if len(bad) > 80:
    print(f"  ... {len(bad) - 80} more")
if "--list" in sys.argv[0:1] or os.environ.get("ASSETS_LIST") == "1":
    # أي رقم عدد في تقرير لازم يبقى جنبه الأسماء — الرقم لوحده بيتقابل بالغلط.
    print("names:")
    for n in names:
        print("  " + n)
print("RESULT: " + ("FAIL" if bad else "OK"))
sys.exit(1 if bad else 0)
PY
