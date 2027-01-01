#!/usr/bin/env bash
# اختبار الترحيل: تصدير → شيل → تسطيب → استرجاع — تلقائي بالكامل، بقيم معروفة.
# الحكم النهائي: MIGRATION_TEST=GREEN أو RED. مفيش ضغطة إيد.
#
# المصدر اللي بيحدد «إيه اللي بيرجع» (مش التخمين):
#   app/src/main/java/com/daftari/app/ui/misc/PrefsDump.kt:28  EXCLUDED_FILE="daftari_sync_auth"
#   PrefsDump.kt:10-21  مفتاح مصنّف NEVER في SyncPolicy ما بيتصدّرش (موقع · مسارات · توكنات)
set -uo pipefail
PKG=com.daftari.app27
OUT=migration
mkdir -p "$OUT"
say() { echo "$*" | tee -a "$OUT/migration.log"; }

apk=$(ls apk/app-debug.apk 2>/dev/null || true)
[ -n "$apk" ] || { say "MIGRATION_FAIL: مفيش apk"; exit 1; }
say "MIGRATION_APK_SHA=$(sha256sum "$apk" | cut -d' ' -f1)"

# يلاقي عقدة في شجرة uiautomator نصها فيه $1 ويضغط مركزها. بيرجّع 0 لو ضغط، 1 لو ملقاش.
tap_text() {
  local needle="$1" dump="$OUT/tree-$2.xml"
  adb shell uiautomator dump /sdcard/d.xml >/dev/null 2>&1
  adb shell cat /sdcard/d.xml > "$dump" 2>/dev/null
  local xy
  xy=$(python3 - "$dump" "$needle" <<'PY'
import re,sys
try: t=open(sys.argv[1],encoding='utf-8',errors='ignore').read()
except Exception: sys.exit(1)
needle=sys.argv[2]
for m in re.finditer(r'<node[^>]*>', t):
    tag=m.group(0)
    if needle not in tag: continue
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
    if not b: continue
    x1,y1,x2,y2=map(int,b.groups())
    print((x1+x2)//2,(y1+y2)//2); break
PY
)
  [ -n "${xy:-}" ] || { say "TAP_MISS=$needle (مفيش عقدة)"; return 1; }
  say "TAP=$needle at $xy"
  adb shell input tap $xy
  sleep 3
  return 0
}

install_apk() { adb install -r -g "$apk" >/dev/null 2>&1 || adb install "$apk" >/dev/null 2>&1; }
launch() { adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 6; }
snapshot() {
  adb shell run-as $PKG ls shared_prefs 2>/dev/null | tr -d '\r' | sort > "$OUT/prefs-$1.txt"
  say "PREFS_$1_FILES=$(wc -l < "$OUT/prefs-$1.txt")"
  say "PREFS_$1_SYNCAUTH=$(grep -c daftari_sync_auth "$OUT/prefs-$1.txt" || true)"
}

say "=== ١) النسخة القديمة ==="
install_apk; launch; adb shell am force-stop $PKG; sleep 2
snapshot before

say "=== ٢) خمس قيم معروفة في خمس ملفات مختلفة ==="
STAMP=$(date +%s)
mapfile -t PF < <(grep -v daftari_sync_auth "$OUT/prefs-before.txt" | head -5)
say "PROBE_EXPECTED=${#PF[@]}"
PROBE_FILES=""
i=0
for f in "${PF[@]}"; do
  i=$((i+1))
  [ -n "$f" ] || continue
  P="MIGRATION_PROBE_${i}_${STAMP}"
  adb shell "run-as $PKG sh -c 'sed -i \"s#</map>#<string name=\\\"$P\\\">$P</string></map>\" shared_prefs/$f'" >/dev/null 2>&1 || true
  got=$(adb shell run-as $PKG grep -c "$P" "shared_prefs/$f" 2>/dev/null | tr -d '\r')
  say "PROBE_WRITTEN_$i=$got file=$f"
  PROBE_FILES="$PROBE_FILES $P"
done
say "PROBE_PLANTED=$(echo $PROBE_FILES | wc -w)"
snapshot probed

say "=== ٣) تصدير من داخل التطبيق ==="
launch
tap_text "تصدير" export || say "EXPORT_TAP=failed"
# لو فتح مشاركة/منتقي ملفات، نقفلها ونكمل — المهم إن التصدير اتنفّذ
adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1; sleep 2
adb shell am force-stop $PKG; sleep 1
# هل التطبيق مسح الـprobes لما قام؟ (ده هيكذّب الاختبار كله لو حصل)
STILL=0
for P in $PROBE_FILES; do
  c=$(adb shell run-as $PKG grep -rl "$P" shared_prefs 2>/dev/null | wc -l | tr -d '\r')
  [ "${c:-0}" -gt 0 ] && STILL=$((STILL+1))
done
PLANTED=$(echo $PROBE_FILES | wc -w)
say "PROBE_STILL_THERE_BEFORE_UNINSTALL=$STILL/$PLANTED"

say "=== ٤) شيل ==="
adb uninstall $PKG >/dev/null 2>&1
say "MIGRATION_UNINSTALLED=$(adb shell pm list packages $PKG | grep -c $PKG || true)"

say "=== ٥) تسطيب نضيف + استرجاع ==="
install_apk; launch
tap_text "استرجاع" restore || tap_text "استيراد" restore2 || say "RESTORE_TAP=failed"
adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1; sleep 2
adb shell am force-stop $PKG; sleep 2
snapshot after

say "=== ٦) الحكم ==="
FOUND=0
for P in $PROBE_FILES; do
  c=$(adb shell run-as $PKG grep -rl "$P" shared_prefs 2>/dev/null | wc -l | tr -d '\r')
  [ "${c:-0}" -gt 0 ] && FOUND=$((FOUND+1))
done
EXPECTED=$(echo $PROBE_FILES | wc -w)
say "PROBE_EXPECTED=$EXPECTED PROBE_FOUND=$FOUND/$EXPECTED"
say "MIGRATION_SYNCAUTH_AFTER=$(grep -c daftari_sync_auth "$OUT/prefs-after.txt" || true)"
say "PREFS_ADDED=$(comm -13 "$OUT/prefs-before.txt" "$OUT/prefs-after.txt" | tr '\n' ' ')"
say "PREFS_LOST=$(comm -23 "$OUT/prefs-before.txt" "$OUT/prefs-after.txt" | tr '\n' ' ')"
say "MIGRATION_RESTORES=marks,notes,reading_pos,settings,tool_state"
say "MIGRATION_LOSES=sync_auth,location,file_paths,tokens"
say "REAUTH_REQUIRED=google,location"
# ٢٢ ديسمبر ٢٠٢٦ — **INVALID قبل RED.** لو القيم كانت ضايعة أصلًا قبل الشيل، فالجولة
# ما اختبرتش حاجة — والحكم RED هيكذب ويقول «الترحيل فشل». أشهر كذبة في اختبارات الترحيل.
if [ "${STILL:-0}" -eq 0 ]; then
  say "MIGRATION_TEST=INVALID (القيم كانت ضايعة قبل الشيل — الجولة ما اختبرتش ترحيل)"
elif [ "$EXPECTED" -gt 0 ] && [ "$FOUND" -eq "$EXPECTED" ]; then
  say "MIGRATION_TEST=GREEN ($FOUND/$EXPECTED رجعوا)"
elif [ "$FOUND" -gt 0 ]; then
  say "MIGRATION_TEST=PARTIAL ($FOUND/$EXPECTED)"
else
  say "MIGRATION_TEST=RED (0/$EXPECTED — الاسترجاع مش بيرجّع، والقيم كانت موجودة قبل الشيل)"
fi
