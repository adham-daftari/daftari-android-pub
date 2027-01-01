#!/usr/bin/env bash
# ٢٣ ديسمبر ٢٠٢٦ — **التسميع على جهاز، بصوت حقيقي، من غير ما نمسك تليفون.**
#
# اللي بيحصل: بينسخ موديل المحرك الحقيقي + تسجيلين من صاحب المشروع (الكوثر · الإخلاص)
# على الإيموليتور، بيفتح `TasmeeProbeActivity` (debug) بملف الصوت، وبعدين بيقرا السطور
# اللي التطبيق نفسه طبعها. المطلوب من الساندبوكس: surah=108 للكوثر · surah=112 للإخلاص.
#
# **الفشل مش «مفيش سطر» بس:** أي `ok=false` بيبان في اللوج بنفس السبب
# (`TASMEE_MODEL` · `TASMEE_TOKENS` · `TASMEE_WAV` · `TASMEE_ENGINE` · `POSITION none`).
set +e
PKG=com.daftari.app27
ACT=$PKG/.tasmee.TasmeeProbeActivity
OUT=tasmee-probe
mkdir -p "$OUT"
APK=$(ls apk/*.apk 2>/dev/null | head -1)
echo "APK=$APK"
[ -n "$APK" ] || { echo "TASMEE_PROBE=FAIL no_apk"; exit 1; }
adb install -r -t "$APK" > "$OUT/install.txt" 2>&1
tail -3 "$OUT/install.txt"
adb shell pm grant $PKG android.permission.RECORD_AUDIO 2>/dev/null
for f in kawthar.wav ikhlas.wav tilawa-model.bin; do
  adb push "/tmp/fx/$f" "/data/local/tmp/$f" > "$OUT/push-$f.txt" 2>&1
  tail -1 "$OUT/push-$f.txt"
done
FAILED=0
run_one() {
  local name="$1" wav="$2" want="$3"
  adb shell am force-stop $PKG
  adb logcat -c
  adb shell am start -n $ACT --es wav "/data/local/tmp/$wav" --es model /data/local/tmp/tilawa-model.bin > "$OUT/start-$name.txt" 2>&1
  local i=0 got=""
  while [ "$i" -lt 60 ]; do
    sleep 5
    got=$(adb logcat -d | grep -E 'POSITION (surah|none)' | tail -1)
    [ -n "$got" ] && break
    i=$((i + 1))
  done
  adb logcat -d | grep -E 'TASMEE_|POSITION' > "$OUT/$name.txt"
  echo "---- $name"
  cat "$OUT/$name.txt"
  if echo "$got" | grep -q "$want"; then
    echo "TASMEE_$name=PASS [$got]"
  else
    echo "TASMEE_$name=FAIL got=[$got] want=[$want]"
    FAILED=1
  fi
}
# ٢٣ ديسمبر ٢٠٢٦ — الشرط بقى يشمل `from=1` مش السورة بس: جولة `3e8f21e` طلعت
# `surah=108 from=2` وعدّت، و«من الآية ٢» للمستخدم اللي بدأ من الآية ١ غلط في الصلاة.
# ٢٤ ديسمبر ٢٠٢٦ — **وضع الدفعة: تلاوة كاملة بدل ملف واحد.** لو الوركفلو نزّل
# `/tmp/fx/calib` (سور من mp3quran)، بنرفع المجلد ونشغّل النشاط بـ`--es dir` مرة
# واحدة. كل ملف بيطبع `TASMEE_FILE` + `TASMEE_TEXT` + `POSITION` + `TASMEE_TIME`،
# وزمن الجدار ده هو اللي بيطلع «ثانية صوت لكل ثانية جدار».
if [ -d /tmp/fx/calib ] && [ "$(ls /tmp/fx/calib/*.wav 2>/dev/null | wc -l)" -gt 0 ]; then
  adb shell rm -rf /data/local/tmp/calib
  adb shell mkdir -p /data/local/tmp/calib
  adb push /tmp/fx/calib/. /data/local/tmp/calib/ > "$OUT/push-calib.txt" 2>&1
  tail -2 "$OUT/push-calib.txt"
  adb shell am force-stop $PKG
  adb logcat -c
  # ٢٤ ديسمبر ٢٠٢٦ — مخزن اللوج أكبر: مصحف كامل = مئات آلاف الحروف في سطور TASMEE_TEXT،
  # والمخزن الافتراضي بيلفّ ويمسح أول الجولة قبل ما نقراها.
  adb logcat -G 16M >/dev/null 2>&1
  adb shell am start -n $ACT --es dir /data/local/tmp/calib --es model /data/local/tmp/tilawa-model.bin > "$OUT/start-batch.txt" 2>&1
  # ٢٤ ديسمبر ٢٠٢٦ — السقف ٨٠٠٠ ث. القياس على ٤ سور (رن 51540668499) قال 0.078 ث جدار
  # لكل ثانية صوت، يعني المصحف كامل (١٠٤٠٤٠ ث) ≈ ٦٦٢١ ث. السقف القديم (٣٦٠٠) كان هيقطع.
  i=0
  while [ "$i" -lt 1600 ]; do
    sleep 5
    if adb logcat -d | grep -q 'TASMEE_BATCH done'; then break; fi
    i=$((i + 1))
  done
  adb logcat -d | grep -E 'TASMEE_FILE|TASMEE_TEXT|POSITION|TASMEE_TIME|TASMEE_WAV|TASMEE_BATCH' > "$OUT/batch.txt"
  echo "---- batch"
  tail -20 "$OUT/batch.txt"
  echo "BATCH_FILES=$(grep -c 'TASMEE_FILE' "$OUT/batch.txt")"
  echo "BATCH_POSITIONS=$(grep -c 'POSITION surah=' "$OUT/batch.txt")"
fi
run_one kawthar kawthar.wav "POSITION surah=108 from=1"
run_one ikhlas ikhlas.wav "POSITION surah=112 from=1"
# ٢٣ ديسمبر ٢٠٢٦ — **فرع «المحرك جاهز» على الشاشات.** الـprobe بيثبّت الموديل قبل
# ما يشغّل المحرك، فالشاشتين لازم يقولوا الحقيقة الجديدة: `TasmeeScreen` يقول جاهز
# ويطلّع طريق للشاشة الصوتية، و`TasmeeVoiceScreen` يقول جاهز وتطلّع زرار «ابدأ التسميع».
# من غير كده الفرع ده مايتشافش غير على تليفون صاحب المشروع.
shot_route() {
  local route="$1"
  adb shell am force-stop $PKG
  adb shell am start -n $PKG/.MainActivity --es route "$route" >/dev/null 2>&1
  sleep 6
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/$route.xml" >/dev/null 2>&1
  adb exec-out screencap -p > "$OUT/$route.png" 2>/dev/null
  grep -o 'text="[^"]*"' "$OUT/$route.xml" 2>/dev/null | sed 's/text="//;s/"$//' > "$OUT/$route.txt"
  echo "---- $route"
  cat "$OUT/$route.txt"
}
want_in() {
  local route="$1" needle="$2"
  if grep -q "$needle" "$OUT/$route.txt" 2>/dev/null; then
    echo "SCREEN_$route=PASS [$needle]"
  else
    echo "SCREEN_$route=FAIL مش لاقي [$needle]"
    FAILED=1
  fi
}
shot_route TasmeeScreen
want_in TasmeeScreen "محرّك الصوت جاهز"
want_in TasmeeScreen "افتح «سمّع بالصوت»"
shot_route TasmeeVoiceScreen
want_in TasmeeVoiceScreen "المحرك جاهز"
want_in TasmeeVoiceScreen "ابدأ التسميع"

if [ "$FAILED" -eq 0 ]; then echo "TASMEE_PROBE=PASS"; exit 0; fi
echo "TASMEE_PROBE=FAIL"
exit 1
