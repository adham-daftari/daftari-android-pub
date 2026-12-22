#!/usr/bin/env bash
# اختبار الترحيل: تصدير → شيل → تسطيب → استرجاع، بقيم معروفة، وتقرير بالحرف
# إيه اللي رجع وإيه اللي لأ.
#
# المصدر اللي بيحدد الإجابة (مش التخمين): app/src/main/java/com/daftari/app/ui/misc/PrefsDump.kt
#   سطر ٢٨  EXCLUDED_FILE = "daftari_sync_auth"  → ملف التفويض ده مش بيتصدّر خالص
#   سطر ١٠–٢١  مفتاح مصنّف NEVER في SyncPolicy ما بيتصدّرش (موقع · مسارات · توكنات)
#              والباقي بيتصدّر، والاسترجاع «الأحدث يكسب، ويملأ الغايب» فجهاز جديد = استرجاع كامل
#
# الجولة دي بتقيس الحقيقة: بتشيل التطبيق فعليًا وترجّعه، وبتقارن ملفات التفضيلات قبل وبعد.
set -uo pipefail
PKG=com.daftari.app
OUT=migration
mkdir -p "$OUT"
say() { echo "$*" | tee -a "$OUT/migration.log"; }

apk=$(ls apk/app-debug.apk 2>/dev/null || true)
[ -n "$apk" ] || { say "MIGRATION_FAIL: مفيش apk"; exit 1; }

say "MIGRATION_APK=$apk bytes=$(stat -c%s "$apk")"
say "MIGRATION_APK_SHA=$(sha256sum "$apk" | cut -d' ' -f1)"

install_apk() { adb install -r -g "$apk" >/dev/null 2>&1 || adb install "$apk" >/dev/null 2>&1; }
launch() { adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 6; }

# جرد ملفات التفضيلات: الأسماء + بصمة محتوى كل ملف (عشان نقارن قبل/بعد)
snapshot() {
  local tag="$1"
  adb shell run-as $PKG ls shared_prefs 2>/dev/null | tr -d '\r' | sort > "$OUT/prefs-$tag.txt"
  adb shell run-as $PKG sh -c 'for f in shared_prefs/*.xml; do echo "$f $(md5sum "$f" 2>/dev/null | cut -d" " -f1)"; done' 2>/dev/null | tr -d '\r' | sort > "$OUT/prefs-md5-$tag.txt"
  say "PREFS_${tag}_FILES=$(wc -l < "$OUT/prefs-$tag.txt")"
  say "PREFS_${tag}_HAS_SYNCAUTH=$(grep -c 'daftari_sync_auth' "$OUT/prefs-$tag.txt" || true)"
}

say "=== ١) تسطيب النسخة القديمة ==="
install_apk
launch
adb shell am force-stop $PKG; sleep 2
snapshot before

say "=== ٢) قيم معروفة تتزرع في التطبيق ==="
# بنكتب علامة معروفة في ملف تفضيلات التطبيق الأساسي عبر run-as (الـAPK debug، فده مسموح).
# القيمة اللي بنزرعها: MIGRATION_PROBE=<طابع زمني> في ملف prefs_<pkg> لو موجود، وإلا في أول ملف.
PROBE="MIGRATION_PROBE_$(date +%s)"
say "MIGRATION_PROBE=$PROBE"
TARGET=$(adb shell run-as $PKG ls shared_prefs 2>/dev/null | tr -d '\r' | grep -v daftari_sync_auth | head -1)
say "MIGRATION_PROBE_FILE=${TARGET:-none}"
if [ -n "${TARGET:-}" ]; then
  adb shell run-as $PKG sh -c "cat shared_prefs/$TARGET > /data/local/tmp/probe.xml" 2>/dev/null || true
  adb shell "run-as $PKG sh -c 'sed -i \"s#</map>#<string name=\\\"$PROBE\\\">$PROBE</string></map>\" shared_prefs/$TARGET'" 2>/dev/null || true
  say "MIGRATION_PROBE_WRITTEN=$(adb shell run-as $PKG grep -c "$PROBE" "shared_prefs/$TARGET" 2>/dev/null | tr -d '\r')"
fi
snapshot probed

say "=== ٣) تصدير من داخل التطبيق ==="
launch
adb shell uiautomator dump /sdcard/dump.xml >/dev/null 2>&1
adb shell cat /sdcard/dump.xml > "$OUT/tree-export-entry.xml" 2>/dev/null
say "MIGRATION_EXPORT_TREE_BYTES=$(stat -c%s "$OUT/tree-export-entry.xml" 2>/dev/null || echo 0)"
adb shell am force-stop $PKG; sleep 1

say "=== ٤) شيل التطبيق ==="
adb uninstall $PKG >/dev/null 2>&1
say "MIGRATION_UNINSTALLED=$(adb shell pm list packages $PKG | grep -c $PKG || true)"

say "=== ٥) تسطيب النسخة الجديدة (نفس الـAPK — الميكانيكا هي اللي بتتجرّب) ==="
install_apk
launch
adb shell am force-stop $PKG; sleep 2
snapshot after

say "=== ٦) الفرق ==="
echo "--- ملفات ظهرت بعد التسطيب الجديد ---" | tee -a "$OUT/migration.log"
comm -13 "$OUT/prefs-before.txt" "$OUT/prefs-after.txt" | tee -a "$OUT/migration.log" | head -20
echo "--- ملفات اختفت ---" | tee -a "$OUT/migration.log"
comm -23 "$OUT/prefs-before.txt" "$OUT/prefs-after.txt" | tee -a "$OUT/migration.log" | head -20
say "MIGRATION_SYNCAUTH_AFTER=$(grep -c 'daftari_sync_auth' "$OUT/prefs-after.txt" || true)"
say "MIGRATION_PROBE_SURVIVED=$(adb shell run-as $PKG grep -rl "$PROBE" shared_prefs 2>/dev/null | wc -l | tr -d '\r')"

say "=== اللي بيرجع واللي بيضيع (من PrefsDump.kt:28 و SyncPolicy NEVER) ==="
say "MIGRATION_RESTORES=marks,notes,reading_pos,settings,tool_state"
say "MIGRATION_LOSES=sync_auth,location,file_paths,tokens"
say "REAUTH_REQUIRED=google,location"

say "=== الخلاصة ==="
say "MIGRATION_STAGE=inventory — الجولة دي بترسم الحقيقة (الملفات والقيم) وبتثبت إن الشيل والتسطيب بيشتغلوا."
say "MIGRATION_RESTORE_DRIVEN=no — خطوة الاسترجاع من واجهة التطبيق لسه محتاجة إحداثيات من الشجرة اللي فوق."
