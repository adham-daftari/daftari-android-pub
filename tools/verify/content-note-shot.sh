#!/usr/bin/env bash
# إثبات إن حقل الـ`note` بيتعرض فعلًا على شاشة المستخدم:
#   ١) شاشة fadail (QItm0036) — `QUR-0036-001` نصه أثر موقوف على ابن مسعود،
#      فالـnote هو اللي بيقول إنه مش كلام النبي ﷺ. لو مش معروض، الأثر بيقرا حديثًا.
#   ٢) شاشة قراءة الحديث — هل الدرجة (صحيح موقوف) بتظهر تحت الحديث؟
#
# الاستخدام: bash tools/verify/content-note-shot.sh [مجلد اللقطات]
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="${1:-$W/content-shots}"
PKG="com.daftari.app"
ACT="$PKG/.MainActivity"
mkdir -p "$OUT"

shot() { adb exec-out screencap -p > "$OUT/$1"; echo "SHOT $1 bytes=$(stat -c%s "$OUT/$1" 2>/dev/null)"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/$1" >/dev/null 2>&1; echo "DUMP $1 bytes=$(stat -c%s "$OUT/$1" 2>/dev/null)"; }
findtxt() { python3 .github/scripts/ui_find.py "$OUT/$1" "$2"; }
tapf() {
  local f="$1"; shift
  for n in "$@"; do
    local c; c=$(findtxt "$f" "$n")
    if [ -n "$c" ]; then adb shell input tap $c; echo "TAP '$n' at $c"; return 0; fi
  done
  echo "TAP none of: $*"; return 1
}
has() { python3 .github/scripts/ui_find.py "$OUT/$1" "$2" >/dev/null 2>&1 && echo "HIT $1 :: $2"; }

# ---------------------------------------------------------------- ١) شاشة fadail
adb shell am force-stop $PKG </dev/null >/dev/null 2>&1
sleep 1
adb shell am start -n $ACT --es route QItm0036 </dev/null >/dev/null 2>&1
sleep 5
shot fadail-1.png; dump ui-fadail-1.xml
for i in 2 3 4; do
  adb shell input swipe 160 520 160 160 350 </dev/null >/dev/null 2>&1
  sleep 2
  shot fadail-$i.png; dump ui-fadail-$i.xml
done
echo "--- FADAIL: هل نص QUR-0036-001 ونوته على الشاشة؟ ---"
for i in 1 2 3 4; do
  has "ui-fadail-$i.xml" "ما خلق الله من سماء ولا أرض أعظم"
  has "ui-fadail-$i.xml" "سنن الترمذي:2884"
  has "ui-fadail-$i.xml" "موقوف على ابن مسعود"
  has "ui-fadail-$i.xml" "ليس مرفوعًا إلى النبي"
  has "ui-fadail-$i.xml" "من كلامه لا من الحديث"
  has "ui-fadail-$i.xml" "محتاج مصدر"
done
echo "FADAIL_SHOTS=$(ls "$OUT"/fadail-*.png 2>/dev/null | wc -l)"

# ------------------------------------------------- ٢) شاشة قراءة الحديث: الدرجة
# المسار المباشر `Lib:hub` بيعرض المكتبة بالكتب (البخاري/مسلم/أبو داود).
# تاب «العلم» بيفتح فهرسًا تاني مفيهوش الكتب — عشان كده بنبدأ من الـroute.
adb shell am force-stop $PKG </dev/null >/dev/null 2>&1
sleep 1
adb shell am start -n $ACT --es route Lib:hub </dev/null >/dev/null 2>&1
sleep 6
shot hd-1-hub.png; dump ui-hd-1-hub.xml
found=""
for i in 1 2 3 4 5; do
  if tapf "ui-hd-1-hub.xml" "سنن أبي داود" "أبي داود"; then found=1; break; fi
  adb shell input swipe 160 500 160 200 400 </dev/null >/dev/null 2>&1
  sleep 2
  shot hd-1-hub-s$i.png; dump ui-hd-1-hub.xml
done
if [ -z "$found" ]; then echo "HADITH_BOOK_NOT_FOUND"; fi
sleep 4
shot hd-2-secs.png; dump ui-hd-2.xml

# خانة البحث في «أقسام الحديث»: أول EditText، والرقم لوحده بيفتح الحديث نفسه
coord=$(python3 .github/scripts/ui_first_edit.py "$OUT/ui-hd-2.xml")
if [ -n "$coord" ]; then
  echo "HADITH_SEARCH_AT=$coord"
  adb shell input tap $coord </dev/null >/dev/null 2>&1
  sleep 1
  adb shell input text "22" </dev/null >/dev/null 2>&1
  sleep 1
  adb shell input keyevent 66 </dev/null >/dev/null 2>&1
  sleep 4
  shot hd-3-grade.png; dump ui-hd-3-grade.xml
  # نص الحديث طويل والدرجة تحتيه — بنسحب ونفحص كل شاشة لحد ما نلاقيها.
  for i in 1 2 3 4; do
    adb shell input swipe 160 560 160 150 900 </dev/null >/dev/null 2>&1
    sleep 2
    adb shell input keyevent 93 </dev/null >/dev/null 2>&1
    sleep 1
    shot hd-3-grade-s$i.png; dump ui-hd-3-grade-s$i.xml
  done
  echo "--- HADITH: هل الدرجة معروضة؟ ---"
  for f in ui-hd-3-grade.xml ui-hd-3-grade-s1.xml ui-hd-3-grade-s2.xml ui-hd-3-grade-s3.xml ui-hd-3-grade-s4.xml; do
    has "$f" "الدرجة كما في المصدر"
    has "$f" "موقوف"
    has "$f" "لا درجة لهذا الحديث في المصدر"
    has "$f" "تعذّر تحميل الكتاب"
  done
else
  echo "HADITH_SEARCH_FIELD_NOT_FOUND"
fi
exit 0
