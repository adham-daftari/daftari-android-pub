#!/usr/bin/env bash
# تحقق من البحث بالرقم **من داخل التطبيق** بعد إعادة تقطيع الأبواب.
#
#   bash tools/verify/hadith-number-check.sh [مجلد اللقطات] [أرقام...]
#
# الكتاب: **جامع الترمذي** (أرقام الترمذي هي اللي اتقطعت من جديد).
# الطريقة: نفتح الكتاب مرة واحدة، وبعد كل رقم نرجع بـBACK لقايمة الأبواب —
# أسرع وأثبت من إعادة التشغيل لكل رقم (اللي كان بيرجّع NO_SEARCH_FIELD).
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="${1:-$W/hadith-check}"
shift 2>/dev/null
NUMS="${*:-2158 2200 2270 2606 2645 2700 2796 3370 2298 3650}"
BOOK="${BOOK:-جامع الترمذي}"
PKG="com.daftari.app"
ACT="$PKG/.MainActivity"
mkdir -p "$OUT"

shot() { adb exec-out screencap -p > "$OUT/$1"; echo "SHOT $1 bytes=$(stat -c%s "$OUT/$1" 2>/dev/null)"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/$1" >/dev/null 2>&1; }
findtxt() { python3 .github/scripts/ui_find.py "$OUT/$1" "$2"; }
editxy() { python3 .github/scripts/ui_first_edit.py "$OUT/$1"; }
texts() { python3 tools/verify/ui_texts.py "$OUT/$1" 2>/dev/null; }

open_book() {
  adb shell am force-stop $PKG </dev/null >/dev/null 2>&1
  sleep 1
  adb shell am start -n $ACT --es route Lib:hub </dev/null >/dev/null 2>&1
  sleep 7
  dump "ui-hub.xml"
  local c=""
  for i in 1 2 3 4 5 6 7 8; do
    c=$(findtxt "ui-hub.xml" "$BOOK")
    if [ -n "$c" ]; then adb shell input tap $c; echo "TAP '$BOOK' at $c"; return 0; fi
    adb shell input swipe 160 500 160 200 400 </dev/null >/dev/null 2>&1
    sleep 2
    dump "ui-hub.xml"
  done
  echo "BOOK_NOT_FOUND=$BOOK"
  return 1
}

open_book || exit 0
sleep 5
dump "ui-secs.xml"
coord=$(editxy "ui-secs.xml")
echo "HADITH_SEARCH_AT=${coord:-NONE}"

# عدد أحاديث «الفتن» من قايمة الأبواب: الصف بيعرض «N حديثًا، من X إلى Y».
echo "--- SECTIONS: الفتن ---"
found=""
for i in 1 2 3 4 5 6 7 8 9 10; do
  if grep -q 'الفتن' "$OUT/ui-secs.xml" 2>/dev/null; then found=1; break; fi
  adb shell input swipe 160 520 160 180 400 </dev/null >/dev/null 2>&1
  sleep 2
  dump "ui-secs.xml"
done
if [ -n "$found" ]; then
  python3 - "$OUT/ui-secs.xml" <<'PY'
import re, sys
import xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
for n in root.iter("node"):
    s = (n.get("text") or "").strip()
    if "الفتن" in s:
        print("SECTIONS_FITAN=%s" % s)
PY
else
  echo "SECTIONS_FITAN_NOT_VISIBLE"
fi

if [ -z "$coord" ]; then echo "NO_SEARCH_FIELD"; exit 0; fi

for n in $NUMS; do
  adb shell input tap $coord </dev/null >/dev/null 2>&1
  sleep 1
  adb shell input keyevent 123 </dev/null >/dev/null 2>&1   # نهاية السطر
  adb shell input keyevent 67 </dev/null >/dev/null 2>&1    # مسح حرف
  adb shell input text "$n" </dev/null >/dev/null 2>&1
  sleep 1
  adb shell input keyevent 66 </dev/null >/dev/null 2>&1    # ENTER
  sleep 3
  dump "ui-num-$n.xml"
  shot "num-$n.png"
  echo "--- NUM $n ---"
  texts "ui-num-$n.xml" | cut -d'|' -f1-6
  adb shell input keyevent 4 </dev/null >/dev/null 2>&1        # رجوع لقايمة الأبواب
  sleep 2
  dump "ui-back-$n.xml"
  coord=$(editxy "ui-back-$n.xml")
  if [ -z "$coord" ]; then
    echo "NUM $n -> LOST_SECTION_LIST (إعادة فتح الكتاب)"
    open_book >/dev/null
    sleep 5
    dump "ui-secs.xml"
    coord=$(editxy "ui-secs.xml")
  fi
done
exit 0
