#!/usr/bin/env bash
# ٢٩ ديسمبر ٢٠٢٦ — **جولة فيديو من جوه التطبيق** (طلب المستخدم: «فيديو من جوه التطبيق
# وهو مفتوح، بيتلف جواه»). تسجيل حقيقي من الإيمولاتور بـ`screenrecord`، مش تركيب لقطات.
#
# المخرَج: 720p · ٤٥–٩٠ ثانية · أقل من ٢٥ ميجا · بلا قص.
# المسار: الرئيسية → دايرة الأبواب (لف) → المصحف → الأذكار → المكتبة → الإعدادات.
set -uo pipefail

OUT="${OUT:-/tmp/tour}"; mkdir -p "$OUT"
PKG=com.daftari.app
W=720; H=1280          # 720p عمودي — كفاية وبيقلّل الحجم
BITRATE=2000000        # ٢ ميجا/ث — مع ٦٠ ثانية يطلع ~١٥ ميجا
DUR="${DUR:-70}"

say() { echo "TOUR $*"; }

adb wait-for-device
adb shell settings put global window_animation_scale 0 >/dev/null 2>&1 || true
adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1 || true
adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1 || true
adb shell wm size "${W}x${H}" >/dev/null 2>&1 || true
adb shell wm density 320 >/dev/null 2>&1 || true
say "SIZE=$(adb shell wm size | tr -d '\r')"

for perm in POST_NOTIFICATIONS ACCESS_FINE_LOCATION RECORD_AUDIO; do
  adb shell pm grant "$PKG" "android.permission.$perm" >/dev/null 2>&1 || true
done

# تنظيف أي تشغيل سابق
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 1

# التسجيل في الخلفية
adb shell rm -f /sdcard/tour.mp4 >/dev/null 2>&1 || true
adb shell screenrecord --size "${W}x${H}" --bit-rate "$BITRATE" --time-limit "$DUR" /sdcard/tour.mp4 &
REC=$!
sleep 2

# ١) الرئيسية
say "step=home"
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1
sleep 4
adb shell input swipe 360 1000 360 500 400; sleep 1

# ٢) دايرة الأبواب — لف باللمس (سحب دائري متكرر)
say "step=circles"
for i in 1 2 3 4 5; do
  adb shell input swipe 250 800 480 640 260; sleep 0.6
  adb shell input swipe 480 640 300 900 260; sleep 0.6
done
sleep 1

# ٣) المصحف (صفحة بخط الصفحة)
say "step=mushaf"
adb shell am start -n "$PKG/.MainActivity" --es route "QpcPage:3" --ez no_tick true >/dev/null 2>&1
sleep 5
adb shell input swipe 360 900 360 600 500; sleep 1
adb shell input swipe 360 600 360 900 500; sleep 1

# ٤) الأذكار
say "step=adhkar"
adb shell am start -n "$PKG/.MainActivity" --es route "AdhkarSections" --ez no_tick true >/dev/null 2>&1
sleep 4
adb shell input swipe 360 1000 360 500 500; sleep 1
adb shell input swipe 360 500 360 1000 500; sleep 1

# ٥) المكتبة
say "step=library"
adb shell am start -n "$PKG/.MainActivity" --es route "LibraryFragment" --ez no_tick true >/dev/null 2>&1
sleep 4
adb shell input swipe 360 1000 360 500 500; sleep 1
adb shell input swipe 360 500 360 1000 500 400; sleep 1

# ٦) الإعدادات
say "step=settings"
adb shell am start -n "$PKG/.MainActivity" --es route "SettingsFragment" --ez no_tick true >/dev/null 2>&1
sleep 4
adb shell input swipe 360 1000 360 600 500; sleep 1
adb shell input swipe 360 600 360 1000 500; sleep 2

wait $REC 2>/dev/null || true
sleep 1
adb pull /sdcard/tour.mp4 "$OUT/tour-raw.mp4" >/dev/null 2>&1
say "RAW=$(ls -la "$OUT/tour-raw.mp4" 2>/dev/null | awk '{print $5}')"

# ضغط لـH.264 720p مع حد ٢٤ ميجا (الشات بيرفض أكبر من ٢٥)
if command -v ffmpeg >/dev/null 2>&1; then
  ffmpeg -y -i "$OUT/tour-raw.mp4" \
    -vf "scale=${W}:${H}:force_original_aspect_ratio=decrease,pad=${W}:${H}:(ow-iw)/2:(oh-ih)/2" \
    -c:v libx264 -profile:v main -pix_fmt yuv420p -b:v 1700k -maxrate 2000k -bufsize 3400k \
    -an -movflags +faststart "$OUT/tour.mp4" >/dev/null 2>&1
fi
[ -s "$OUT/tour.mp4" ] || cp "$OUT/tour-raw.mp4" "$OUT/tour.mp4"
say "FINAL_BYTES=$(stat -c %s "$OUT/tour.mp4")"
say "DURATION=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$OUT/tour.mp4" 2>/dev/null)"
say "RES=$(ffprobe -v error -select_streams v:0 -show_entries stream=width,height -of csv=p=0 "$OUT/tour.mp4" 2>/dev/null)"
