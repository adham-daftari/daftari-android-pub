#!/usr/bin/env bash
# ٢١ ديسمبر ٢٠٢٦ — تشغيل الموديل فعليًا على الإيموليتور. السؤال: ORT Mobile
# بيحمّله ويشغّل inference على أندرويد ولا لأ، وكام مللي.
# كل سطر من التطبيق بيبدأ بـORTPROBE_، والحكم على اللوج مش على الشاشة.
set -uo pipefail
MODEL=tools/models/hisnlabs_tajweed_v2_int8_ort.onnx
OUT=ort-probe.txt
APK=$(ls apk/*.apk 2>/dev/null | head -1)
[ -n "$APK" ] || { echo "PROBE_FAIL no apk"; exit 1; }
if [ ! -f "$MODEL" ]; then
  echo "PROBE_FAIL model missing in tree"
  echo "PROBE_PWD $(pwd)"
  echo "PROBE_HEAD $(git rev-parse HEAD 2>/dev/null)"
  echo "PROBE_GITFILES $(git ls-files tools/models 2>/dev/null | tr '\n' ' ')"
  echo "PROBE_LS $(ls -la tools/models 2>&1 | tr '\n' '|')"
  exit 1
fi
echo "PROBE_MODEL_MD5 $(md5sum "$MODEL" | cut -d' ' -f1)"
adb wait-for-device
adb shell getprop ro.product.cpu.abi
adb install -r -t "$APK" || { echo "PROBE_FAIL install"; exit 1; }
adb shell am force-stop com.daftari.app27
adb push "$MODEL" /sdcard/Download/hislabs_tajweed_v2_int8_ort.onnx
adb logcat -c
adb shell am start -n com.daftari.app27/com.daftari.app27.ort.OrtProbeActivity
for i in $(seq 1 24); do
  sleep 5
  adb logcat -d | grep -q 'ORTPROBE RUN_OK\|ORTPROBE RUN_FAIL\|ORTPROBE SESSION_FAIL\|ORTPROBE EXCEPTION\|ORTPROBE MODEL_MISSING' && break
done
adb logcat -d | grep 'ORTPROBE' | sed 's/^.*ORTPROBE/ORTPROBE/' > "$OUT"
cat "$OUT"
echo "-----"
fail=0
grep -q 'ORTPROBE RUN_OK' "$OUT" || { echo "PROBE_FAIL no RUN_OK"; fail=1; }
grep -q 'ORTPROBE MODEL_VERIFY ok' "$OUT" || { echo "PROBE_FAIL md5 verify not ok"; fail=1; }
grep -q 'ORTPROBE MODEL_VERIFY_CORRUPT ACCEPTED_BAD_FILE' "$OUT" && { echo "PROBE_FAIL corrupted file accepted — check is fake"; fail=1; }
grep -Eq 'ORTPROBE (SESSION_FAIL|RUN_FAIL|EXCEPTION)' "$OUT" && { echo "PROBE_FAIL engine error"; fail=1; }
[ "$fail" = 0 ] && echo "PROBE_GREEN"
exit "$fail"
