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
adb shell pm grant com.daftari.app27 android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
say "INSTALL=OK"

# ---------------------------------------------------------------- ١) البناء
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
adb logcat -c >/dev/null 2>&1
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route LibraryFragment >/dev/null 2>&1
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
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
adb logcat -c >/dev/null 2>&1
# ٢٣ ديسمبر ٢٠٢٦ — **البحث لازم يتقاس على الكلمات اللي كانت بترجّع صفر.**
# القياس القديم على الفهرس الجاهز: «الصلاة» = صفر · «الصلاه» = 8,268 · «شيء» = 10,244
# مقابل «شئ» = 1,432 · «هذه» = 16,027 مقابل «هذة» = صفر. السبب: الفهرس اتولّد بأداة
# مش بتطبّع. الشرط: `الصلاة == الصلاه` و`شيء == شئ` و`الصلاة > 0`.
search=""
for q in "الصلاة" "الصلاه" "شيء" "شئ" "الصبر"; do
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
  adb logcat -c >/dev/null 2>&1
  adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route LibraryFragment --es q "$q" >/dev/null 2>&1
  sleep 22
  line=$(adb logcat -d 2>/dev/null | grep -F 'LIB_SEARCH' | tail -1)
  echo "LIB_SEARCH_ROW q=$q → ${line:-NONE}"
  search="$search
$line"
done
search=$(printf '%s' "$search" | grep -F 'LIB_SEARCH' | tail -5)
if [ -z "$search" ]; then
  say "LIB_SEARCH_LINE=NONE — البحث ما سجّلش سطر (الفهرس مش جاهز؟)"
  say "LIBRARY_SEARCH_GATE=FAILED"
  fail=1
else
  say "LIB_SEARCH_LINE=$(echo "$search" | tail -1)"
  echo "$search" > "$OUT/lib-search-log.txt"
  # ٢٣ ديسمبر ٢٠٢٦ — الحكم على **التطبيع** مش على كلمة واحدة: الصيغتين لازم يتساووا.
  n_of() { printf '%s' "$search" | grep -F "q=$1 " | sed -n 's/.*hits=\([0-9]*\).*/\1/p' | tail -1; }
  S1=$(n_of "الصلاة"); S2=$(n_of "الصلاه"); S3=$(n_of "شيء"); S4=$(n_of "شئ")
  say "LIB_SEARCH_PAIRS الصلاة=$S1 الصلاه=$S2 شيء=$S3 شئ=$S4"
  if [ -z "$S1" ] || [ "$S1" = "0" ]; then
    say "LIBRARY_SEARCH_GATE=FAILED — «الصلاة» رجّعت $S1 (لازم > 0)"; fail=1
  elif [ "$S1" != "$S2" ]; then
    say "LIBRARY_SEARCH_GATE=FAILED — «الصلاة»=$S1 و«الصلاه»=$S2 (لازم يتساووا)"; fail=1
  elif [ "$S3" != "$S4" ]; then
    say "LIBRARY_SEARCH_GATE=FAILED — «شيء»=$S3 و«شئ»=$S4 (لازم يتساووا)"; fail=1
  else
    say "LIBRARY_SEARCH_GATE=OK — الصلاة=$S1 == الصلاه=$S2 · شيء=$S3 == شئ=$S4"
  fi
fi
adb exec-out screencap -p > "$OUT/lib-search.png"
adb shell uiautomator dump /sdcard/u2.xml >/dev/null 2>&1 && adb pull /sdcard/u2.xml "$OUT/lib-search.xml" >/dev/null 2>&1

if [ "$fail" = "1" ]; then echo "VERDICT=FAILED" | tee "$OUT/VERDICT.txt"; exit 1; fi
echo "VERDICT=OK" | tee "$OUT/VERDICT.txt"
