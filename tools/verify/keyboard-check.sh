#!/usr/bin/env bash
# هل الكيبورد بينزل بعد البحث؟ قياس بحالة الـIME نفسها، مش بالنظر.
#
#   bash tools/verify/keyboard-check.sh [مجلد اللقطات]
#
# لكل شاشة فيها خانة بحث: نفتحها، ندوس الخانة، نكتب حرف، نقيس حالة الكيبورد،
# ندوس مفتاح البحث، ونقيس تاني. المطلوب: before=1 after=0.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="${1:-$W/keyboard-check}"
PKG="com.daftari.app"
ACT="$PKG/.MainActivity"
mkdir -p "$OUT"

# route|نص الخانة (للتأكيد إننا لاقينا الخانة الصح)
CASES="
AdhkarFragment|ابحث في الأذكار
LibraryFragment|ابحث في الأحاديث
PodcastsFragment|ابحث في الحلقات
F11HomeMusalla|اسم الدور أو الشخص
"

shot() { adb exec-out screencap -p > "$OUT/$1"; echo "SHOT $1 bytes=$(stat -c%s "$OUT/$1" 2>/dev/null)"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml </dev/null >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/$1" >/dev/null 2>&1; }
kbshown() { adb shell dumpsys input_method </dev/null 2>/dev/null | grep -c 'mInputShown=true'; }

echo "$CASES" | while IFS='|' read -r route hint; do
  [ -z "$route" ] && continue
  safe=$(printf '%s' "$route" | tr ':?*"<>|\\' '_________')
  adb shell am force-stop $PKG </dev/null >/dev/null 2>&1
  sleep 1
  adb shell am start -n $ACT --es route "$route" </dev/null >/dev/null 2>&1
  sleep 5
  dump "ui-$safe.xml"
  c=$(python3 .github/scripts/ui_first_edit.py "$OUT/ui-$safe.xml")
  if [ -z "$c" ]; then echo "KB $route NO_FIELD"; continue; fi
  adb shell input tap $c </dev/null >/dev/null 2>&1
  sleep 1
  adb shell input text "a" </dev/null >/dev/null 2>&1
  sleep 2
  before=$(kbshown)
  shot "kb-$safe-before.png"
  adb shell input keyevent 66 </dev/null >/dev/null 2>&1
  sleep 2
  after=$(kbshown)
  shot "kb-$safe-after.png"
  echo "KB $route before=$before after=$after"
done

# المكتبة: البحث بالرقم في «أقسام الحديث» — الوصول من الـhub.
adb shell am force-stop $PKG </dev/null >/dev/null 2>&1
sleep 1
adb shell am start -n $ACT --es route Lib:hub </dev/null >/dev/null 2>&1
sleep 7
dump "ui-libhub.xml"
for i in 1 2 3 4 5; do
  c=$(python3 .github/scripts/ui_find.py "$OUT/ui-libhub.xml" "سنن أبي داود")
  if [ -n "$c" ]; then adb shell input tap $c; break; fi
  adb shell input swipe 160 500 160 200 400 </dev/null >/dev/null 2>&1
  sleep 2
  dump "ui-libhub.xml"
done
sleep 4
dump "ui-hdsecs.xml"
c=$(python3 .github/scripts/ui_first_edit.py "$OUT/ui-hdsecs.xml")
if [ -n "$c" ]; then
  adb shell input tap $c </dev/null >/dev/null 2>&1
  sleep 1
  adb shell input text "22" </dev/null >/dev/null 2>&1
  sleep 2
  before=$(kbshown)
  shot "kb-hd_secs-before.png"
  adb shell input keyevent 66 </dev/null >/dev/null 2>&1
  sleep 3
  after=$(kbshown)
  shot "kb-hd_secs-after.png"
  dump "ui-hd_secs-after.xml"
  echo "KB Lib:hd_secs before=$before after=$after"
else
  echo "KB Lib:hd_secs NO_FIELD"
fi
exit 0
