#!/usr/bin/env bash
# ٢٣ ديسمبر ٢٠٢٦ — **دليل صوت الأذكار: `DAFTARI_SOUND`.**
# الـworkflow كان بيدّعي إن `adhkar_source_shots` بيطبعه، والسكربت ده ماكانش موجود فيه
# أصلًا — هو بيعد سطور المصدر بس. الدليل الحقيقي هو سطر التطبيق نفسه:
# `AdhkarAudio` بيطبع `DAFTARI_SOUND file=… state=…` عند التشغيل (`AdhkarAudio.kt:101/116`).
# الخطوة: نفتح باب أذكار، نلاقي زرار «تشغيل صوت الذكر» (بيظهر بس لو للذكر مقطع صوتي)،
# نضغطه، ونقرا اللوج. لو مفيش زرار: بنقولها صريحة `NO-CLIP-BUTTON` مش «نجاح».
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/adhkar-sources"; mkdir -p "$OUT"; : > "$OUT/SOUND-VERDICT.txt"

adb wait-for-device
adb install -r apk/*.apk 2>&1 | tail -2
adb root >/dev/null 2>&1 || true
sleep 2; adb wait-for-device || true
adb shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true

adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
# أول باب فيه أذكار — الاسم من الفهرس جوه الحزمة نفسها
unzip -p apk/*.apk assets/library2/adhkar.json > /tmp/adhkar_sound.json 2>/dev/null
BAB=$(python3 - <<'PY'
import json
try:
    d=json.load(open('/tmp/adhkar_sound.json',encoding='utf-8'))
    print(d['groups'][0]['name'].replace('\n',' '))
except Exception:
    print('الصباح والمساء')
PY
)
echo "BAB=[$BAB]" > "$OUT/sound-context.txt"
adb shell "am start -n com.daftari.app/.MainActivity --es route 'AdhkarBab:$BAB'" >/dev/null 2>&1
sleep 9
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
adb pull /sdcard/ui.xml "$OUT/sound-screen.xml" >/dev/null 2>&1
adb exec-out screencap -p > "$OUT/sound-screen.png" 2>/dev/null

COORDS=$(python3 - "$OUT/sound-screen.xml" <<'PY'
import sys,re
xml=open(sys.argv[1],encoding='utf-8',errors='replace').read()
best=None
for m in re.finditer(r'<node[^>]*>', xml):
    n=m.group(0)
    d=re.search(r'content-desc="([^"]*)"', n)
    if not d or 'تشغيل صوت الذكر' not in d.group(1): continue
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not b: continue
    x1,y1,x2,y2=map(int,b.groups())
    best=((x1+x2)//2,(y1+y2)//2)
    break
if best: print(best[0],best[1])
PY
)
if [ -z "$COORDS" ]; then
  echo "DAFTARI_SOUND NO-CLIP-BUTTON — مفيش زرار «تشغيل صوت الذكر» في الباب [$BAB]: الذكر ده مالوش مقطع صوتي في الحزمة" | tee -a "$OUT/SOUND-VERDICT.txt"
  exit 0
fi
echo "SOUND_TAP coords=$COORDS" | tee -a "$OUT/SOUND-VERDICT.txt"
adb logcat -c >/dev/null 2>&1
adb shell input tap $COORDS >/dev/null 2>&1
sleep 5
adb logcat -d 2>/dev/null | grep 'DAFTARI_SOUND' > "$OUT/sound-log.txt"
LINES=$(wc -l < "$OUT/sound-log.txt")
echo "DAFTARI_SOUND_LINES=$LINES" | tee -a "$OUT/SOUND-VERDICT.txt"
if [ "$LINES" -gt 0 ]; then
  grep -E 'state=(started|playing|completed)' "$OUT/sound-log.txt" | tail -3 | tee -a "$OUT/SOUND-VERDICT.txt"
else
  echo "DAFTARI_SOUND NO-LINE — الزرار اتضغط ومفيش سطر صوت في اللوج" | tee -a "$OUT/SOUND-VERDICT.txt"
fi
adb exec-out screencap -p > "$OUT/sound-after.png" 2>/dev/null
exit 0
