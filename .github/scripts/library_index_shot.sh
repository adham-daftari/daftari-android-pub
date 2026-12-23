#!/usr/bin/env bash
# ٢٣ ديسمبر ٢٠٢٦ — **قياس فهرس المكتبة على الجهاز.**
# طلب المدير: رقم `build_ms` حقيقي (مهما طال) + بحث حقيقي بيرجّع نتايج فيها اسم الكتاب
# وموضعه. الجولة القديمة كانت بتقف بعد ١٠ ثواني، وبناء ٦٦ ألف سجل محتاج أطول — فالغياب
# كان بتاع الجولة مش بتاع الكود. السكربت ده **بيستنى لحد ما الفهرس يخلص**.
set -uo pipefail
OUT=route-shots; mkdir -p "$OUT"
WAIT_MAX=${WAIT_MAX:-900}
fail=0
say() { echo "$*"; }

adb wait-for-device
adb shell settings put global window_animation_scale 0 >/dev/null 2>&1
adb install -r -t apk/app-debug.apk >/dev/null 2>&1 || { say "INSTALL=FAILED"; exit 1; }
adb shell pm grant com.daftari.app android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
say "INSTALL=OK"

# ---------------------------------------------------------------- ١) البناء
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
adb logcat -c >/dev/null 2>&1
adb shell am start -n com.daftari.app/.MainActivity --es route LibraryFragment >/dev/null 2>&1
t0=$SECONDS
line=""
while [ $((SECONDS - t0)) -lt "$WAIT_MAX" ]; do
  line=$(adb logcat -d 2>/dev/null | grep -F 'LIBRARY_BOOT' | tail -1)
  [ -n "$line" ] && break
  sleep 10
done
elapsed=$((SECONDS - t0))
if [ -z "$line" ]; then
  say "LIBRARY_BOOT_LINE=NONE — مفيش سطر بعد ${elapsed}s"
  say "LIBRARY_GATE=FAILED"
  fail=1
else
  say "LIBRARY_BOOT_LINE=$line"
  say "LIBRARY_WAIT_S=$elapsed"
  say "LIBRARY_GATE=OK"
fi
adb exec-out screencap -p > "$OUT/lib-index.png"
adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1 && adb pull /sdcard/u.xml "$OUT/lib-index.xml" >/dev/null 2>&1
adb logcat -d 2>/dev/null | grep -E 'LIBRARY_BOOT|READER_ID|READER_TITLE' | tail -10 > "$OUT/lib-index-log.txt"

# ---------------------------------------------------------------- ٢) بحث حقيقي
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
adb logcat -c >/dev/null 2>&1
# «الصبر» كلمة من متن كتب مضمونة الوجود (البخاري ومسلم والبداية والنهاية كلهم فيهم).
adb shell am start -n com.daftari.app/.MainActivity --es route LibraryFragment --es q "الصبر" >/dev/null 2>&1
sleep 25
search=$(adb logcat -d 2>/dev/null | grep -F 'LIB_SEARCH' | tail -3)
if [ -z "$search" ]; then
  say "LIB_SEARCH_LINE=NONE — البحث ما سجّلش سطر (الفهرس مش جاهز؟)"
  say "LIBRARY_SEARCH_GATE=FAILED"
  fail=1
else
  say "LIB_SEARCH_LINE=$(echo "$search" | tail -1)"
  echo "$search" > "$OUT/lib-search-log.txt"
  if echo "$search" | tail -1 | grep -qE 'hits=0 '; then
    say "LIBRARY_SEARCH_GATE=FAILED — البحث رجّع صفر"
    fail=1
  else
    say "LIBRARY_SEARCH_GATE=OK"
  fi
fi
adb exec-out screencap -p > "$OUT/lib-search.png"
adb shell uiautomator dump /sdcard/u2.xml >/dev/null 2>&1 && adb pull /sdcard/u2.xml "$OUT/lib-search.xml" >/dev/null 2>&1

if [ "$fail" = "1" ]; then echo "VERDICT=FAILED" | tee "$OUT/VERDICT.txt"; exit 1; fi
echo "VERDICT=OK" | tee "$OUT/VERDICT.txt"
