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
PKG=com.daftari.app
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
run_one kawthar kawthar.wav "POSITION surah=108 from=1"
run_one ikhlas ikhlas.wav "POSITION surah=112 from=1"
if [ "$FAILED" -eq 0 ]; then echo "TASMEE_PROBE=PASS"; exit 0; fi
echo "TASMEE_PROBE=FAIL"
exit 1
