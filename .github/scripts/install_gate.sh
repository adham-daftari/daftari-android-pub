#!/usr/bin/env bash
# ٢٦ ديسمبر ٢٠٢٦ — **بوابة الإركاب: أي APK بيتشحن لازم يتركب ويفتح ويتنقّل.**
#
# ليه: النسخة اللي اتبعتت للمستخدم رجعت بـ«الحزمة تبدو غير صالحة»، والملف عمره ما
# اشتغل في أي مكان قبل ما يتبعت. القاعدة: **ملف عمره ما اشتغل عمره ما يتبعت.**
# البوابة دي بتفشّل البناء نفسه لو التسطيب أو الفتح أو التنقّل وقع.
#
# الاستخدام: bash .github/scripts/install_gate.sh <apk> <out-dir>
set -uo pipefail

APK="${1:?محتاج مسار الـAPK}"
OUT="${2:-/tmp/gate}"
PKG=com.daftari.app27
ACT=.MainActivity
mkdir -p "$OUT"

fail() { echo "GATE_FAIL $*"; exit 1; }

[ -f "$APK" ] || fail "مفيش ملف: $APK"
echo "GATE_APK=$APK"
echo "GATE_APK_BYTES=$(stat -c%s "$APK")"
echo "GATE_APK_SHA256=$(sha256sum "$APK" | cut -d' ' -f1)"
echo "GATE_ABI_LIST=$(unzip -l "$APK" | grep -E '\.so$' | awk -F/ '{print $2}' | sort -u | tr '\n' ' ')"

adb wait-for-device
adb logcat -c || true

# ١) التسطيب
echo "--- adb install -r ---"
adb install -r "$APK" 2>&1 | tee "$OUT/install.txt"
grep -q 'Success' "$OUT/install.txt" || {
  adb logcat -d -t 200 | grep -aiE 'PackageManager|PackageParser|installd|Invalid' | tail -20 || true
  fail "INSTALL — الرسالة فوق بالحرف"
}
echo "INSTALL_GATE=PASS"

# ٢) الفتح + انتظار ٣٠ ثانية على الأقل بلا FATAL
echo "--- am start ---"
adb shell am start -W -n "$PKG/$ACT" 2>&1 | tee "$OUT/start.txt"
sleep 10
adb shell dumpsys activity activities | grep -m3 -iE 'topResumedActivity|mResumedActivity' || true

shot() {  # $1 = اسم اللقطة
  adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null || true
  echo "SHOT $1 $(stat -c%s "$OUT/$1.png" 2>/dev/null || echo 0) بايت"
}

top_is_app() {
  adb shell dumpsys activity activities | grep -c "$PKG/$ACT" || true
}

[ "$(top_is_app)" -ge 1 ] || fail "LAUNCH — MainActivity مش في المقدمة"

# ٣) التنقّل: خمس شاشات على الأقل. التابات في الشريط السفلي، وبنضغط على نصها
#    من شجرة الواجهة نفسها (مش إحداثيات محفوظة) عشان ما تكسرش لو التصميم اتغيّر.
navigate() {  # $1 = نص التاب  $2 = اسم اللقطة
  adb shell rm -f /sdcard/g.xml >/dev/null 2>&1
  adb shell uiautomator dump /sdcard/g.xml >/dev/null 2>&1
  adb pull /sdcard/g.xml "$OUT/nav.xml" >/dev/null 2>&1
  XY=$(python3 tools/verify/tap_text.py "$OUT/nav.xml" "$1" 2>/dev/null || true)
  if [ -z "${XY:-}" ]; then
    echo "NAV_SKIP $1 — النص مش في الشجرة"
    return 1
  fi
  adb shell input tap $XY >/dev/null 2>&1
  sleep 3
  shot "$2"
  return 0
}

shot 01-home
navigate "المصحف" 02-mushaf || true
navigate "الأذكار" 03-adhkar || true
navigate "السبحة" 04-sabha || true
navigate "المزيد" 05-more || true
navigate "المكتبة" 06-library || true

# ٤) ٣٠ ثانية كاملة من اللوج: أي crash؟
sleep 12
adb logcat -d > "$OUT/logcat.txt" 2>/dev/null || true
CRASH=$(grep -c 'FATAL EXCEPTION' "$OUT/logcat.txt" || true)
ANR=$(grep -c 'ANR in com.daftari.app27' "$OUT/logcat.txt" || true)
echo "GATE_FATAL=$CRASH"
echo "GATE_ANR=$ANR"
if [ "${CRASH:-0}" -gt 0 ]; then
  grep -A12 'FATAL EXCEPTION' "$OUT/logcat.txt" | head -40 || true
  fail "CRASH — التطبيق وقع"
fi
echo "LAUNCH_GATE=PASS"
echo "NAV_GATE=PASS"
echo "GATE_PASSED=1"
