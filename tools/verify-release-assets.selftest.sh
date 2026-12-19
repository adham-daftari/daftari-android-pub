#!/usr/bin/env bash
# فحص انحدار على بوابة الأصول: بيتأكد إن القواعد بتطابق **بالمسار** مش بالاسم.
#
# السبب: ١٤ ديسمبر ٢٠٢٦ سكربت تغليف استثنى `adhkar.json` بالاسم فشال معاه
# `library2/adhkar.json` (حزمة الأذكار v44) — النسخة كانت هتطلع بأذكار فاضية.
# التست بيبني APK وهمي فيه الملفين، وبيتأكد إن البوابة بتقفل الجذري بس.
set -uo pipefail
here=$(cd "$(dirname "$0")" && pwd)
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/assets/library2" "$tmp/assets/library/chapters"
: > "$tmp/assets/adhkar.json"
: > "$tmp/assets/library2/adhkar.json"
: > "$tmp/assets/library/chapters/1956_adhkar.json"
( cd "$tmp" && zip -q -r "$tmp/fake.apk" assets )

out=$("$here/verify-release-assets.sh" "$tmp/fake.apk" --internal 2>&1)
echo "$out"
fail=0
if ! printf '%s\n' "$out" | grep -q 'DENY      assets/adhkar.json'; then
  echo "FAIL: assets/adhkar.json (الجذري) ما اتقفلش"; fail=1
fi
if printf '%s\n' "$out" | grep -q 'assets/library2/adhkar.json'; then
  echo "FAIL: library2/adhkar.json اتمنع — دي حزمة v44 والمنع بالاسم مش بالمسار"; fail=1
fi
if printf '%s\n' "$out" | grep -q 'assets/library/chapters/1956_adhkar.json'; then
  echo "FAIL: ملف فصول المكتبة اتمنع"; fail=1
fi
[ "$fail" = 0 ] && echo "SELFTEST OK: الجذري مقفول · library2 وlibrary ممرّرين · المطابقة بالمسار"
exit "$fail"
