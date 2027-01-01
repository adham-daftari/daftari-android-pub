#!/usr/bin/env bash
# ٢٨ ديسمبر ٢٠٢٦ — **بوابة «سطّب واقعد ٥ دقايق»** (طلب Main ١:١٤).
#
# ليه: كل اللقطات لحد دلوقتي على إيميولاتور API 30 بـUTC. المستخدم قال «مفيش تليفون
# أقل من أندرويد 8»، فالأرضية الحقيقية API 26. والسكربت ده بيسطّب الـAPK، بيفتحه،
# بيقعد ٥ دقايق بيراقب العملية، وبيسجّل logcat + crash buffer + لقطة كل دقيقة.
#
# **التوقيت:** الإيميولاتور في CI بيقوم على UTC. اللقطة بتاعت th12 قالت «الأحد 18 رجب»
# الساعة ١:٠٣ ص القاهرة = ٢٣:٠٣ UTC. التطبيق بياخد التاريخ من `LocalDate.now()` يعني
# توقيت الجهاز — فالعيب في الإيميولاتور مش في الكود. السكربت ده بيحط المنطقة
# Africa/Cairo **قبل** الفتح، عشان اللقطة تبقى بتوقيت القاهرة زي تليفون المستخدم.
set -uo pipefail
OUT=dwell
mkdir -p "$OUT"
PKG="${PKG:-com.daftari.app27}"
ACT="${ACT:-$PKG/.MainActivity}"
DWELL_SECONDS="${DWELL_SECONDS:-300}"

adb wait-for-device
echo "=== TZ before: $(adb shell getprop persist.sys.timezone | tr -d '\r')"
adb root >/dev/null 2>&1 || true
sleep 2
adb wait-for-device
adb shell settings put global auto_time_zone 0 >/dev/null 2>&1 || true
adb shell setprop persist.sys.timezone Africa/Cairo >/dev/null 2>&1 || true
adb shell am broadcast -a android.intent.action.TIMEZONE_CHANGED >/dev/null 2>&1 || true
sleep 2
echo "=== TZ after:  $(adb shell getprop persist.sys.timezone | tr -d '\r')"
echo "=== device date: $(adb shell date | tr -d '\r')"
echo "=== api level: $(adb shell getprop ro.build.version.sdk | tr -d '\r')"
echo "=== abi: $(adb shell getprop ro.product.cpu.abi | tr -d '\r')"
adb shell getprop ro.product.cpu.abilist | tr -d '\r' > "$OUT/abilist.txt"
cat "$OUT/abilist.txt"

adb install -r apk/app-debug.apk > "$OUT/install.txt" 2>&1
INSTALL_RC=$?
echo "INSTALL_RC=$INSTALL_RC" | tee -a "$OUT/install.txt"
cat "$OUT/install.txt"

adb logcat -c >/dev/null 2>&1 || true
adb shell am start -W -n "$ACT" > "$OUT/start.txt" 2>&1
cat "$OUT/start.txt"

PID="$(adb shell pidof "$PKG" | tr -d '\r')"
echo "PID_AFTER_START=${PID:-none}"

CRASHED=no
ELAPSED=0
while [ "$ELAPSED" -lt "$DWELL_SECONDS" ]; do
  sleep 60
  ELAPSED=$((ELAPSED + 60))
  NOW_PID="$(adb shell pidof "$PKG" | tr -d '\r')"
  echo "T+${ELAPSED}s PID=${NOW_PID:-none}"
  adb exec-out screencap -p > "$OUT/dwell-${ELAPSED}s.png" 2>/dev/null || true
  if [ -z "$NOW_PID" ]; then CRASHED=yes; echo "PROCESS_GONE at T+${ELAPSED}s"; break; fi
done

adb logcat -d -b crash > "$OUT/crash.txt" 2>&1 || true
adb logcat -d > "$OUT/logcat.txt" 2>&1 || true
adb shell dumpsys activity processes | grep -c "$PKG" > "$OUT/process-count.txt" 2>/dev/null || true

CRASH_LINES=$(grep -c "FATAL EXCEPTION" "$OUT/crash.txt" 2>/dev/null || echo 0)
{
  echo "DWELL_SECONDS=$DWELL_SECONDS"
  echo "INSTALL_RC=$INSTALL_RC"
  echo "PID_AFTER_START=${PID:-none}"
  echo "CRASHED=$CRASHED"
  echo "FATAL_LINES=$CRASH_LINES"
  echo "TZ=$(adb shell getprop persist.sys.timezone | tr -d '\r')"
  echo "DEVICE_DATE=$(adb shell date | tr -d '\r')"
  echo "API=$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
} > "$OUT/VERDICT.txt"
cat "$OUT/VERDICT.txt"
