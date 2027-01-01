#!/bin/bash
# ١٩ ديسمبر ٢٠٢٦ — تسجيل شاشة الأذان وهي شغالة فعلًا (مش صورة ساكنة)، وقياس زمن «آيات موضوعية».
#
# الهدف الأول: إثبات إن الخلفية بتتبدّل، الحركة بطيئة، والنص ثابت — والذاكرة معقولة.
# الهدف التاني: زمن أول عرض وزمن «المزيد» على أكبر قسم (آيات العذاب، ٦٣٩ آية).
# بيفشل لو مفيش فيديو، أو لو الشاشة ما فتحتش.
set -uo pipefail
OUT=adhan-shot
mkdir -p "$OUT"

echo "=== الجهاز ==="
adb wait-for-device
adb shell wm size || true
adb shell wm density || true

echo "=== التركيب ==="
adb install -r apk/*.apk 2>&1 | tail -2

# الشاشات مقفولة على التطبيق (exported=false)، فبنرفع صلاحية adb الأول.
adb root >/dev/null 2>&1 || true
sleep 2
adb wait-for-device || true

adb shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true

PRAYER="المغرب"
adb logcat -c >/dev/null 2>&1 || true

echo "=== فتح شاشة الأذان ==="
adb shell am start -n com.daftari.app27/com.daftari.app.prayer.AdhanFullScreen \
  --es prayer "$PRAYER" --el duration_ms 60000 2>&1 | tail -3
sleep 4

adb exec-out screencap -p > "$OUT/adhan-01.png"

echo "=== تسجيل ٢٢ ثانية ==="
# 60s duration so the whole 22s recording stays on the adhan screen (last run the
# screen closed at 30s and the last 2s of the video showed the launcher).
adb shell screenrecord --time-limit 22 --bit-rate 6000000 /sdcard/adhan.mp4 &
REC=$!
sleep 9
adb exec-out screencap -p > "$OUT/adhan-02.png"
sleep 9
adb exec-out screencap -p > "$OUT/adhan-03.png"
# الذاكرة والرسم وقت الشاشة **شغالة** — بعد ما تقفل بيبقي رقم تاني خالص.
adb shell dumpsys meminfo com.daftari.app27 > "$OUT/meminfo-live.txt" 2>/dev/null || true
adb shell dumpsys gfxinfo com.daftari.app27 > "$OUT/gfxinfo-live.txt" 2>/dev/null || true
wait $REC
# لوج مرحلة الأذان **قبل** أي logcat -c تاني. المرة اللي فاتت القسم اللي بعده نضّف
# اللوج، فسطور DAFTARI_ADHAN اتمسحت والقياس ضاع — والنتيجة كانت ملف لوج سليم فاضي.
adb logcat -d > "$OUT/logcat-adhan.txt" 2>/dev/null || true
adb pull /sdcard/adhan.mp4 "$OUT/adhan.mp4" 2>&1 | tail -2

adb shell dumpsys meminfo com.daftari.app27 > "$OUT/meminfo-after.txt" 2>/dev/null || true

# ---------- آيات موضوعية: أسوأ حالة (آيات العذاب = قسم ٢٨، ٦٣٩ آية) ----------
echo "=== آيات موضوعية: أول عرض ==="
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1
adb logcat -c >/dev/null 2>&1 || true
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route "AyahTopic:28" >/dev/null 2>&1
sleep 7
adb exec-out screencap -p > "$OUT/topic-28-first.png"
# زرار «المزيد» تحت الشاشة، وشريط التابات تحت فيه تاب اسمه «المزيد» برضه.
# المرة اللي فاتت الضغط راح على التاب (نفس الاسم) فالصفحة ماتقلّبتش والقياس ضاع.
# الحل: نسحب لتحت الأول، وبندوّر على «آية متبقية» — نص مش موجود غير في زرار التقسيم.
# الزرار في آخر قايمة طويلة (٤٠ آية × سطرين-تلاتة)، فـ٣ سحبات مش كفاية — المرة
# اللي فاتت الـdump طلع ٤٥ عقدة بس ومفيش «متبقي» فيه. بنسحب لحد ما يظهر، وبنسجّل
# عدد السحبات اللي احتاجها (رقم، مش إحساس).
XY=""; SWIPES=0
for i in $(seq 1 18); do
  adb shell input swipe 540 1900 540 500 120 >/dev/null 2>&1
  SWIPES=$i
  sleep 1
  if [ $((i % 3)) -eq 0 ]; then
    adb shell uiautomator dump /sdcard/topic.xml >/dev/null 2>&1
    adb pull /sdcard/topic.xml "$OUT/topic-28-first.xml" >/dev/null 2>&1
    XY=$(python3 .github/scripts/topic_tap.py "$OUT/topic-28-first.xml" "آية متبقية")
    [ -n "$XY" ] && break
  fi
done
echo "MORE_SWIPES=$SWIPES"
if [ -n "${XY:-}" ]; then
  echo "MORE_TAP=$XY"
  adb shell input tap $XY
  sleep 4
  adb exec-out screencap -p > "$OUT/topic-28-more.png"
else
  echo "MORE_TAP=none — زر «المزيد» مش في الـdump"
fi

adb logcat -d > "$OUT/logcat-topic.txt" 2>/dev/null || true
echo "=== DAFTARI_TOPIC ==="
grep -h DAFTARI_TOPIC "$OUT/logcat-topic.txt" 2>/dev/null | tail -10 || true
echo "=== DAFTARI_ADHAN ==="
grep -h DAFTARI_ADHAN "$OUT/logcat-adhan.txt" 2>/dev/null | tail -10 || true

echo "=== DAFTARI_ADHAN ==="
grep -h DAFTARI_ADHAN "$OUT/logcat-adhan.txt" 2>/dev/null | tail -20 || true

echo "=== الناتج ==="
ls -l "$OUT" || true
echo "--- ذاكرة وقت العرض ---"
grep -E 'TOTAL|Native Heap|Dalvik Heap' "$OUT/meminfo-live.txt" 2>/dev/null | head -5 || true
echo "--- ذاكرة بعد ما قفلت ---"
grep -E 'TOTAL PSS' "$OUT/meminfo-after.txt" 2>/dev/null | head -2 || true

# ٢٣ ديسمبر ٢٠٢٦ — **إعادة محاولة واحدة.** `screenrecord` بيرجع ملف ناقص أو مفيش ملف
# على الإيموليتور (اللوج: `failed to stat remote object '/sdcard/adhan.mp4'`). محاولة
# تانية قبل الحكم، وبعدها الفشل يفضل فشل.
if [ ! -s "$OUT/adhan.mp4" ]; then
  echo "ADHAN_RECORD=RETRY — مفيش فيديو في المحاولة الأولى"
  adb shell rm -f /sdcard/adhan.mp4 >/dev/null 2>&1
  adb shell screenrecord --time-limit 12 --bit-rate 6000000 /sdcard/adhan.mp4 >/dev/null 2>&1 &
  REC2=$!
  sleep 14
  wait $REC2 2>/dev/null || true
  adb pull /sdcard/adhan.mp4 "$OUT/adhan.mp4" 2>&1 | tail -2
fi
if [ ! -s "$OUT/adhan.mp4" ]; then
  echo "ADHAN_RECORD=FAILED — مفيش فيديو بعد محاولتين"
  exit 1
fi
SIZE=$(stat -c%s "$OUT/adhan.mp4")
echo "ADHAN_RECORD=OK bytes=$SIZE"
[ "$SIZE" -gt 200000 ] || { echo "ADHAN_RECORD=FAILED — الفيديو صغير قوي ($SIZE)"; exit 1; }

# ---------- سطر «مواقيت مقدّرة»: عرض عالي مقابل القاهرة، نفس اليوم ----------
echo "=== لقطات المواقيت المقدّرة ==="
bash .github/scripts/prayer_lat_shots.sh || echo "PRAYER_SHOTS=FAILED"
