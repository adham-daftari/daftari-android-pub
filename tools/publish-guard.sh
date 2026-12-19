#!/bin/bash
# حارس النشر: يتأكد إن اللي على الصفحة الحية هو نفس الـAPK اللي في الزيب.
# الاستخدام: publish-guard.sh <الزيب> <ملف نص الصفحة الحية>
set -u
ZIP="$1"; PAGE="$2"
APK=$(unzip -Z1 "$ZIP" | grep -E '\.apk$' | head -1)
[ -z "$APK" ] && { echo "GUARD FAIL: مفيش APK جوه الزيب"; exit 1; }
TMP=$(mktemp -d); unzip -q -o "$ZIP" "$APK" -d "$TMP"
BADGE=$(PATH=$HOME/sdk/build-tools/33.0.2:$PATH aapt dump badging "$TMP/$APK" | head -1)
VER=$(echo "$BADGE" | sed -n "s/.*versionName='\([^']*\)'.*/\1/p")
CODE=$(echo "$BADGE" | sed -n "s/.*versionCode='\([^']*\)'.*/\1/p")
echo "APK: $APK versionName=$VER versionCode=$CODE"
FAIL=0
grep -q "daftari-$VER" "$PAGE" || { echo "GUARD FAIL: اسم ملف التحميل على الصفحة مش daftari-$VER"; FAIL=1; }
grep -q "نسخة $VER" "$PAGE" || { echo "GUARD FAIL: سطر النسخة على الصفحة مش 'نسخة $VER'"; FAIL=1; }
grep -qF "$APK" "$PAGE" || { echo "GUARD FAIL: الصفحة ما بتذكرش $APK"; FAIL=1; }
# مفيش سطور تشخيص (println / Log.d) في الكود اللي بيتنشر
SRC=/home/sandbox/daftari/app/src/main/java
HITS=$(grep -rn -E 'println\(|Log\.d\(' "$SRC" 2>/dev/null | grep -v 'CrashGuard' | wc -l)
if [ "$HITS" != "0" ]; then echo "GUARD FAIL: فيه $HITS سطر تشخيص في الكود:"; grep -rn -E 'println\(|Log\.d\(' "$SRC" | grep -v 'CrashGuard' | head -5; FAIL=1; fi
[ "$FAIL" = 0 ] && echo "GUARD OK: الصفحة الحية مطابقة لـ$VER ($CODE)" || echo "GUARD FAILED — ما تقولش إن النشر تم"
rm -rf "$TMP"; exit $FAIL
