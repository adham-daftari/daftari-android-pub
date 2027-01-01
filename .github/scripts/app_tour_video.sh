#!/usr/bin/env bash
# ٢٩ ديسمبر ٢٠٢٦ — **جولة فيديو من جوه التطبيق** (طلب المستخدم: «فيديو من جوه التطبيق
# وهو مفتوح، بيتلف جواه»). تسجيل حقيقي من الإيمولاتور بـ`screenrecord`، مش تركيب لقطات.
#
# المخرَج: 720p · ٤٥–٩٠ ثانية · أقل من ٢٥ ميجا · بلا قص.
# المسار: الرئيسية → دايرة الأبواب (لف) → المصحف → الأذكار → المكتبة → الإعدادات.
set -uo pipefail

OUT="${OUT:-/tmp/tour}"; mkdir -p "$OUT"
PKG=com.daftari.app27
W=720; H=1280          # 720p عمودي — كفاية وبيقلّل الحجم
BITRATE=2000000        # ٢ ميجا/ث — مع ٦٠ ثانية يطلع ~١٥ ميجا
DUR="${DUR:-75}"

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

# ٣٠ ديسمبر ٢٠٢٦ — **شيل تنبيه «Viewing full screen — Got it»** بتاع أندرويد.
# النسخة التانية طلّعته فوق أول ٥ ثواني من الفيديو (شاشة التطبيق داخلة immersive،
# فأندرويد بيعرض التلميح مرة واحدة). الإعداد ده بيعتبره مقروء، فمش بيظهر تاني.
adb shell settings put secure immersive_mode_confirmations confirmed >/dev/null 2>&1 || true

# ٣٠ ديسمبر ٢٠٢٦ — **التطبيق يتفتح قبل التسجيل.** النسخة الأولى بدأت التسجيل على
# لانشر أندرويد، فأول ٤ ثواني من الفيديو كانت أيقونات مش التطبيق. المستخدم طلب
# «فيديو من جوه التطبيق»، فالتسجيل يبدأ والتطبيق مفتوح خلاص.
adb shell am start -n "$PKG/com.daftari.app.MainActivity" >/dev/null 2>&1
sleep 4
say "prelaunch=1"

# التسجيل في الخلفية
adb shell rm -f /sdcard/tour.mp4 >/dev/null 2>&1 || true
adb shell screenrecord --size "${W}x${H}" --bit-rate "$BITRATE" --time-limit "$DUR" /sdcard/tour.mp4 &
REC=$!
sleep 2

# ١) الرئيسية
say "step=home"
sleep 6

# ٢) دايرة الأبواب — **لفة دائرية حقيقية** حوالين مركز الدايرة.
# ٣٠ ديسمبر ٢٠٢٦ — النسخة الأولى كانت بتسحب تحت الدايرة (y ٦٤٠–٩٠٠) فالصفحة كانت
# بتتزحلق والدايرة ما بتلفّش. المركز على 720×1280 = (355,383) ونص القطر ~130،
# فالسحب بقى أوتار على محيط الدايرة (٦٠° كل وتر) ولفّتين كاملين.
say "step=circles"
CX=355; CY=383; R=130
ang() { python3 -c "import math,sys;a=math.radians($1);print(int($CX+$R*math.cos(a)),int($CY+$R*math.sin(a)))" 2>/dev/null || echo "$CX $CY"; }
for turn in 1 2; do
  for a in 0 60 120 180 240 300; do
    p1=$(ang $a); p2=$(ang $((a+60)))
    adb shell input swipe $p1 $p2 240; sleep 0.25
  done
done
sleep 1

# ٣) المصحف (صفحة بخط الصفحة)
say "step=mushaf"
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route "QpcPage:3" --ez no_tick true >/dev/null 2>&1
sleep 10
adb shell input swipe 360 900 360 600 500; sleep 1
adb shell input swipe 360 600 360 900 500; sleep 1

# ٤) المكتبة
say "step=library"
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route "LibraryFragment" --ez no_tick true >/dev/null 2>&1
sleep 9
adb shell input swipe 360 1000 360 500 500; sleep 1
adb shell input swipe 360 500 360 1000 500 400; sleep 1

# ٥) الإعدادات — **`SettingsGridScreen`** (شبكة ٢×٤، الشاشة اللي بنصلّح فيها). مش `MoreFragment` («المزيد»).
# ٣٠ ديسمبر ٢٠٢٦ — النسخة الأولى كتبت `SettingsFragment` وهو مسار مش موجود،
# فآخر ١٦ ثانية من الفيديو كانت شاشة «مش لاقيين القسم ده».
say "step=settings"
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route "SettingsGridScreen" --ez no_tick true >/dev/null 2>&1
sleep 9
adb shell input swipe 360 1000 360 600 500; sleep 1
adb shell input swipe 360 600 360 1000 500; sleep 5

# ٦) الأذكار
say "step=adhkar"
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route "AdhkarSections" --ez no_tick true >/dev/null 2>&1
sleep 10
adb shell input swipe 360 1000 360 500 500; sleep 1
adb shell input swipe 360 500 360 1000 500; sleep 1

# ٣٠ ديسمبر ٢٠٢٦ — **التسجيل يقف لما الجولة تخلص** بدل ما يستنى حد المدة.
# الفيديو اللي قبله كان ٨٧ ثانية منها ~٥٠ ثانية فريم ثابت على الإعدادات.
# `screenrecord` بيقفل الملف بنظافة على SIGINT، فمفيش قص ولا فقد.
adb shell pkill -INT screenrecord >/dev/null 2>&1 || true
sleep 2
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
# ٣٠ ديسمبر ٢٠٢٦ — الرَنر مفيهوش ffprobe، فالأسطر دي كانت بتطبع فاضي. البديل
# بياخد المدة والدقة من `ffmpeg -i` نفسه (موجود دايمًا على ubuntu-latest).
say "DURATION=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$OUT/tour.mp4" 2>/dev/null || true)"
say "RES=$(ffprobe -v error -select_streams v:0 -show_entries stream=width,height -of csv=p=0 "$OUT/tour.mp4" 2>/dev/null || true)"
if [ -z "${DURATION:-}" ]; then
  say "PROBE=$(ffmpeg -i "$OUT/tour.mp4" 2>&1 | grep -E "Duration|Video:" | tr '\n' ' ' | cut -c1-200)"
fi
