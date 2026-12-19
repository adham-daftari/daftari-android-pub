#!/bin/bash
# فحص دائم: كل كلاس من كودنا (com/daftari) مشار إليه من تعليمات الديكس لازم يكون معرَّف جوه الديكس.
#
# البوابة بتفشل على مراجع كودنا بس. مراجع المكتبات (androidx · com.google · sun · net · org …)
# بتتطبع في اللوج كأرقام وتحذير، ومش بتفشل — لأنها مراجع مش متعبّأة في مسارات مش بتتنفّذ،
# وموجودة في كل APK حقيقي. اللي وقّع الـAPK كان كلاس com/daftari، مش androidx.
#
# الاستخدام: tools/verify/check-dex-refs.sh <apk>        (DEXDUMP=path اختياري)
set -u
APK=${1:?usage: check-dex-refs.sh <apk>}
DEXDUMP=${DEXDUMP:-}
if [ -z "$DEXDUMP" ]; then
  for c in "${ANDROID_HOME:-/nonexistent}"/build-tools/*/dexdump "$HOME"/sdk/build-tools/*/dexdump; do
    [ -x "$c" ] && DEXDUMP=$c
  done
fi
[ -n "$DEXDUMP" ] || { echo "NO_DEXDUMP"; exit 2; }
D=$(mktemp -d); trap 'rm -rf "$D"' EXIT
unzip -q -o "$APK" 'classes*.dex' -d "$D" || { echo "NO_DEX"; exit 1; }
"$DEXDUMP" -d "$D"/classes*.dex 2>/dev/null > "$D/dump.txt"
# كلاسات معرَّفة
grep '^  Class descriptor  : ' "$D/dump.txt" | sed "s/.*: '//;s/'$//" | sort -u > "$D/defined.txt"
# كلاسات مشار إليها من تعليمات (مالك الحقل/الدالة)
grep -oE 'L[A-Za-z0-9_/$]+;\.[A-Za-z0-9_$<>]+:' "$D/dump.txt" | sed 's/\..*//' | sort -u > "$D/refs.txt"
# كودنا
grep -E '^Lcom/daftari/' "$D/refs.txt" > "$D/refs_app.txt"
MISS=$(comm -23 "$D/refs_app.txt" "$D/defined.txt")
N=$(printf '%s' "$MISS" | grep -c . || true)
# مكتبات (كل حاجة مش كودنا ومش منصة)
grep -vE '^L(android|java|javax|kotlin|kotlinx|dalvik|junit)/' "$D/refs.txt" | grep -v '^Lcom/daftari/' > "$D/refs_lib.txt"
LIB_MISS=$(comm -23 "$D/refs_lib.txt" "$D/defined.txt")
LIB=$(printf '%s' "$LIB_MISS" | grep -c . || true)
AX=$(printf '%s' "$LIB_MISS" | grep -c '^Landroidx/' || true)
echo "defined_classes=$(wc -l < "$D/defined.txt") daftari_refs=$(wc -l < "$D/refs_app.txt") daftari_dangling=$N androidx_dangling=$AX library_dangling=$LIB"
[ "$LIB" != 0 ] && echo "تحذير: $LIB مرجع مكتبة مش متعبّأ (مش فايل — البوابة بتفشل على com/daftari بس)"
[ "$N" = 0 ] && { echo "OK"; exit 0; }
echo "مراجع كودنا المش متعرَّفة:"
printf '%s\n' "$MISS" | head -20
exit 1
