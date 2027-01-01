#!/usr/bin/env bash
# الإموليتور: يركّب، يفتح، يمشي على الواجهة بالضغط على النصوص، ويصوّر كل خطوة.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"

adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb logcat -c

adb install -r apk/app-debug.apk
echo "INSTALL_EXIT=$?"
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity
echo "START_EXIT=$?"
sleep 12

shot() { adb exec-out screencap -p > "$W/$1"; echo "SHOT $1 bytes=$(stat -c%s "$W/$1" 2>/dev/null)"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$W/$1" >/dev/null 2>&1; echo "DUMP $1 bytes=$(stat -c%s "$W/$1" 2>/dev/null)"; }
tapfirst() {
  local f="$1"; shift
  for needle in "$@"; do
    local c
    c=$(python3 .github/scripts/ui_find.py "$W/$f" "$needle")
    if [ -n "$c" ]; then adb shell input tap $c; echo "TAP '$needle' at $c"; return 0; fi
  done
  echo "TAP none of: $*"
  return 1
}

shot home.png; dump ui-home.xml
# وزن أيقونات الشريط السفلي: الرقم هو الحكم على تجانس المجموعة.
python3 tools/verify/tabbar-weight.py "$W/home.png" "$W/ui-home.xml" || true

# ١) تاب العلم
tapfirst ui-home.xml "العلم"
sleep 4
shot step1.png; dump ui-step1.xml

# ٢) الباب فيه «أقسام الحديث» تحت — نسحب الأول
adb shell input swipe 160 520 160 200 400
sleep 2
dump ui-step1b.xml
tapfirst ui-step1b.xml "أقسام الحديث" "المكتبة" "المكتبة (شاشة)"
sleep 4
shot step2.png; dump ui-step2.xml

# ٣) جوّه: مجموعة حديث
tapfirst ui-step2.xml "صحيح" "البخاري" "مسلم" "رياض" "الحديث" "حديث"
sleep 4
shot step3.png; dump ui-step3.xml

# ٤) ولو لسه قايمة، ندوس أول عنصر قابل للضغط في النص
adb shell input swipe 160 480 160 220 400
sleep 2
shot step4.png; dump ui-step4.xml

# ٥) افتح أول باب في الكتاب — المفروض يعرض أحاديث فعلية
tapfirst ui-step4.xml "بدء الوحي" "الإيمان" "العلم" "باب"
sleep 4
shot step5.png; dump ui-step5.xml

# ٦) المصحف: عدد الصفحات وجزء العنوان جايين من خريطة الصفحات (PageMap).
#    لو الخريطة رجعت لازم يظهر «صفحة ١ من ٦٠٤».
adb shell am force-stop com.daftari.app27 </dev/null >/dev/null 2>&1
sleep 1
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route MushafFragment </dev/null >/dev/null 2>&1
sleep 5
shot step6-mushaf.png; dump ui-step6-mushaf.xml
# عرض صف أزرار المصحف مقابل الشاشة: لازم يبقى فيه فايض مش تعادل.
python3 tools/verify/row-width.py "$W/ui-step6-mushaf.xml" || true

# 6b) نفس المصحف بكثافة 2x (640x1280 = 320x640dp).
#     useImages = density >= 2f && imagesInBuild — على 320x640dp الكثافة 1.0
#     فالتطبيق مشي على مسار النص و604 صورة webp ما اتجربتش ولا مرة.
adb shell wm size 640x1280 </dev/null >/dev/null 2>&1
adb shell wm density 320 </dev/null >/dev/null 2>&1
sleep 3
adb shell am force-stop com.daftari.app27 </dev/null >/dev/null 2>&1
sleep 1
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route MushafFragment </dev/null >/dev/null 2>&1
sleep 8
echo "DENSITY=$(adb shell wm density </dev/null 2>/dev/null | tr -d '\r')"
echo "SCREEN_SIZE=$(adb shell wm size </dev/null 2>/dev/null | tr -d '\r')"
shot step6b-mushaf-images.png; dump ui-step6b-mushaf-images.xml
# **الـlogcat لازم يتاخد هنا، مش في آخر السكربت:** فحص المسارات بينفّذ
# `adb logcat -c` قبل كل مسار (٢٤ مرة)، فبيمسح سطور المصحف قبل الـdump
# النهائي. ده اللي خلّى DAFTARI_IMG ما يوصلش في البناء اللي فات.
# نسبة صفحة المصحف المعروضة مقابل الأصل (755x1080): الفرق لازم <= 2%.
# الـlogcat الأول: الأداة بتقيس على سطر DAFTARI_IMGCHAIN (الصورة نفسها)،
# والـdump بيرجّع صندوق مقصوص على الـviewport.
adb logcat -d > "$W/logcat-mushaf.txt" 2>/dev/null
python3 tools/verify/page-ratio.py "$W/ui-step6b-mushaf-images.xml" "$W/logcat-mushaf.txt" || true
echo "--- DAFTARI_IMG (تشخيص مسار صور المصحف) ---"
grep 'DAFTARI_IMG' "$W/logcat-mushaf.txt" | head -20 || true
echo "DAFTARI_IMG_LINES=$(grep -c 'DAFTARI_IMG' "$W/logcat-mushaf.txt" 2>/dev/null || echo 0)"
adb shell wm size reset </dev/null >/dev/null 2>&1
adb shell wm density reset </dev/null >/dev/null 2>&1
sleep 3

# 7) دفتر الأيام: شارت أسبوعي (7 أعمدة) وشارت 30 يوم بمحور أرقام.
#    المقصود فحص المحور: 30 لابل على عرض الكارت يعني ~8 بكسل للّابل.
adb shell am force-stop com.daftari.app27 </dev/null >/dev/null 2>&1
sleep 1
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route HistoryFragment </dev/null >/dev/null 2>&1
sleep 5
shot step7-chart.png; dump ui-step7-chart.xml
adb shell input swipe 160 480 160 220 400 </dev/null >/dev/null 2>&1
sleep 2
shot step7b-chart-month.png; dump ui-step7b-chart-month.xml
# قياس لابلات الشارت من البكسلات: مفصولة ولا متلاصقة.
python3 tools/verify/chart-labels.py "$W/step7-chart.png" "$W/ui-step7-chart.xml" || true
python3 tools/verify/chart-labels.py "$W/step7b-chart-month.png" "$W/ui-step7b-chart-month.xml" || true

# الكيبورد: هل بينزل بعد البحث في التسعة؟
bash tools/verify/keyboard-check.sh "$W/keyboard-check"
echo "KEYBOARD_CHECK_EXIT=$?"

# التحقق من البحث بالرقم بعد إعادة تقطيع الأبواب (الترمذي ٤٩ باب).
bash tools/verify/hadith-number-check.sh "$W/hadith-check"
echo "HADITH_CHECK_EXIT=$?"

# إثبات حقل الـnote: شاشة fadail (QUR-0036-001 أثر موقوف) + درجة الحديث في القارئ.
bash tools/verify/content-note-shot.sh "$W/content-shots"
echo "CONTENT_NOTE_EXIT=$?"

# فحص المسارات: كل مسار في routes-sample20.txt بيتفتح ويتصوّر ويتصنّف.
bash tools/verify/smoke-routes.sh tools/verify/routes-sample20.txt "$W/routes-shots"
echo "ROUTES_EXIT=$?"

adb shell pidof com.daftari.app27 || echo "PROCESS_NOT_RUNNING"
adb shell dumpsys activity activities | grep -m1 -E "mResumedActivity|topResumedActivity" || true
adb logcat -d > "$W/logcat.txt"
echo "LOGCAT_LINES=$(wc -l < "$W/logcat.txt")"
echo "FATAL_COUNT=$(grep -c 'FATAL EXCEPTION' "$W/logcat.txt")"
echo "CRASH_BLOCKS=$(grep -c 'الشاشة:' "$W/logcat.txt")"
exit 0
