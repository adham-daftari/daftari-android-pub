#!/usr/bin/env bash
# ٣٠ ديسمبر ٢٠٢٦ — **جولة ٦٠ شاشة** (طلب Main): كل شاشة تتفتح وتتقعد ١٫٥ ثانية،
# من غير أي سحب أو لف. الهدف «عرض مدى» — المستخدم يشوف التطبيق كله بيمرّ.
#
# ٦٠ مسار مختارين من تقرير الراوتس المتحقق منه (`routes-report-all` من رن 52453400640):
# كلهم `opened=1` و`blank=0` و`fatal=0` ومفيش `error_text` — يعني مفيش «مش لاقيين القسم ده»
# ولا شاشة فاضية. التوزيع على الأبواب: صلاة · مصحف · مكتبة · أذكار · علم · مال · أسرة ·
# مهام · إعدادات · أدوات.
set -uo pipefail
cd "${GITHUB_WORKSPACE:-.}" || true
OUT="${OUT:-/tmp/tour}"; mkdir -p "$OUT"
PKG=com.daftari.app27
W=720; H=1280
BITRATE=2000000
LIST="${LIST:-.github/scripts/tour_routes.txt}"
# ١٫١٥ مش ١٫٥: كل `am start` بياخد ~٠٫٣٥ ثانية قبل ما الشاشة ترسم، فالشاشة بتفضل
# ظاهرة ~١٫٥ ثانية فعليًا، والمجموع ٦٠×١٫٥ ≈ ٩٠ ثانية زي ما المطلوب.
PER="${PER:-1.15}"
MAXDUR="${MAXDUR:-170}"

say() { echo "TOUR $*"; }

adb start-server >/dev/null 2>&1 || true
adb wait-for-device
adb shell settings put secure immersive_mode_confirmations confirmed >/dev/null 2>&1 || true
adb shell settings put global window_animation_scale 0 >/dev/null 2>&1 || true
adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1 || true
adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1 || true
adb shell wm size "${W}x${H}" >/dev/null 2>&1 || true
adb shell wm density 320 >/dev/null 2>&1 || true
say "SIZE=$(adb shell wm size | tr -d '\r')"
say "SCREENS=$(grep -c . "$LIST")"

APK=$(find apk -name "*.apk" | head -1)
say "APK=$APK"
[ -n "$APK" ] || { say "FAIL no apk"; exit 1; }
adb install -r -g "$APK" >/dev/null 2>&1 || adb install -r "$APK" >/dev/null
say "INSTALLED=$(adb shell pm list packages | grep -c daftari)"

# التطبيق يتفتح الأول — مفيش لانشر في الفيديو
adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
sleep 1
adb shell am start -n "$PKG/com.daftari.app.MainActivity" >/dev/null 2>&1
sleep 3

# ٣٠ ديسمبر ٢٠٢٦ — **اقفل حوارات أول تشغيل** («لكي يصل الأذان في وقته» ظهر فوق كل
# شاشة في رن 52647634017 وغطّى المحتوى). بنسحب شجرة الـuiautomator وندوس زرار الإغلاق.
python3 .github/scripts/dismiss_dialog.py || true
sleep 1

adb shell rm -f /sdcard/tour.mp4 >/dev/null 2>&1 || true
adb shell screenrecord --size "${W}x${H}" --bit-rate "$BITRATE" --time-limit "$MAXDUR" /sdcard/tour.mp4 &
REC=$!
sleep 2

n=0
while IFS= read -r R; do
  [ -n "$R" ] || continue
  n=$((n+1))
  say "screen=$n route=$R t=$(date +%s.%N | cut -c1-14)"
  # `< /dev/null` إجباري: `adb shell` بياكل stdin الـwhile، فاللوب كان بيقف بعد أول شاشة
  # (رن 52647008325: SCREENS=60 بس screens_shown=1 وفيديو ٢٫٢ ثانية).
  adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route "$R" --ez no_tick true >/dev/null 2>&1 < /dev/null
  sleep "$PER"
done < "$LIST"
say "screens_shown=$n"

# التسجيل يقف مع آخر شاشة — مفيش ذيل ثابت ومفيش قص
adb shell pkill -INT screenrecord >/dev/null 2>&1 || true
sleep 2
wait $REC 2>/dev/null || true
sleep 1

adb pull /sdcard/tour.mp4 "$OUT/tour-raw.mp4" >/dev/null 2>&1
say "RAW=$(stat -c %s "$OUT/tour-raw.mp4" 2>/dev/null)"

# أقل من ٢٥ ميجا: إعادة ترميز H.264 720p بمعدّل ١٫٤ ميجا/ث لو الملف أكبر من ٢٤ ميجا
SZ=$(stat -c %s "$OUT/tour-raw.mp4" 2>/dev/null || echo 0)
if [ "${SZ:-0}" -gt 24000000 ] && command -v ffmpeg >/dev/null 2>&1; then
  ffmpeg -y -i "$OUT/tour-raw.mp4" -vf "scale=${W}:${H}" -c:v libx264 -profile:v main \
    -pix_fmt yuv420p -b:v 1400k -maxrate 1700k -bufsize 2800k -an -movflags +faststart \
    "$OUT/tour.mp4" >/dev/null 2>&1
fi
[ -s "$OUT/tour.mp4" ] || cp "$OUT/tour-raw.mp4" "$OUT/tour.mp4"
say "FINAL_BYTES=$(stat -c %s "$OUT/tour.mp4")"
say "PROBE=$(ffmpeg -i "$OUT/tour.mp4" 2>&1 | grep -E 'Duration|Video:' | tr '\n' ' ' | cut -c1-220)"
