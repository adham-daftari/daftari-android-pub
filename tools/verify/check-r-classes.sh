#!/bin/bash
# فحص دائم: كل كلاس R مشار إليه في الديكس لازم يكون معرَّف فيه.
# الاستخدام: tools/verify/check-r-classes.sh <apk>   (DEXDUMP=path اختياري)
set -u
APK=${1:-}
[ -n "$APK" ] || { echo "UNKNOWN no_apk (usage: check-r-classes.sh <apk>)"; exit 2; }
[ -f "$APK" ] || { echo "UNKNOWN apk_missing=$APK"; exit 2; }
DEXDUMP=${DEXDUMP:-}
if [ -z "$DEXDUMP" ]; then
  for c in "${ANDROID_HOME:-/nonexistent}"/build-tools/*/dexdump "$HOME"/sdk/build-tools/*/dexdump; do
    [ -x "$c" ] && DEXDUMP=$c
  done
fi
[ -n "$DEXDUMP" ] || { echo "UNKNOWN no_dexdump"; exit 2; }
command -v strings >/dev/null || { echo "UNKNOWN no_strings"; exit 2; }
D=$(mktemp -d); trap 'rm -rf "$D"' EXIT
unzip -q -o "$APK" 'classes*.dex' -d "$D" || { echo "UNKNOWN no_dex_in_apk"; exit 2; }
for f in "$D"/classes*.dex; do strings -a "$f"; done | grep -E '^L[^;]*/R(\$[A-Za-z0-9_]+)?;$' | sort -u > "$D/ref.txt"
"$DEXDUMP" "$D"/classes*.dex 2>/dev/null | sed -n "s/^  Class descriptor  : '\(.*\)'$/\1/p" | sort -u > "$D/def.txt"
MISS=$(comm -23 "$D/ref.txt" "$D/def.txt")
N=$(printf '%s' "$MISS" | grep -c . || true)
echo "r_classes_referenced=$(wc -l < "$D/ref.txt") r_classes_missing=$N"
[ "$N" = 0 ] && { echo "OK"; exit 0; }
printf '%s\n' "$MISS" | head -20
exit 1
