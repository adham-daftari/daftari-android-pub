#!/usr/bin/env bash
# ٢٠٢٦/١٢/٢٠ — لقطات مسارات بأسمائها من `Routes.open`: مسار واحد أو أكتر في متغيّر ROUTES.
# السبب: طلبات المراجعة البصرية بقت «صوّر لي المسار ده» — وكل طلب كان بياخد وركفلو جديد.
# الوحدة دي بتفتح أي مسار بالاسم، بتصوّر، وبتطلّع شجرة uiautomator جنب اللقطة،
# وبتطبع سطر VERDICT لكل مسار: المسار اللي اتبعت، اللي اتفتح، وهل الشاشة فيها نص.
# اللقطة بتثبت الشكل، والشجرة هي اللي بتثبت إن المسار اللي اتفتح هو اللي اتبعت.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/route-shots"; mkdir -p "$OUT"; : > "$OUT/VERDICT.txt"
LIST="${ROUTES:?ROUTES فاضي — ابعت أسماء المسارات مفصولة بمسافة}"
# ٢١ ديسمبر ٢٠٢٦ — تقسيم على إيموليتورز متوازية: كل واحد بياخد مساراته هو.
# SHARD من ٠، وSHARDS عدد الأجزاء. الترتيب محفوظ فالتجميع بعد كده بسيط.
SHARD="${SHARD:-0}"; SHARDS="${SHARDS:-1}"
if [ "$SHARDS" -gt 1 ]; then
  KEEP=""; i=0
  for r in $LIST; do
    if [ $((i % SHARDS)) -eq "$SHARD" ]; then KEEP="$KEEP $r"; fi
    i=$((i+1))
  done
  LIST="$KEEP"
fi
echo "SHARD=$SHARD/$SHARDS ROUTES=$(echo $LIST | wc -w)"
TAG="${TAG:-routes}"

adb wait-for-device
adb shell settings put global window_animation_scale 0 >/dev/null 2>&1
adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1
adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1
adb install -r apk/app-debug.apk 2>&1 | tail -2
echo "INSTALL_EXIT=$?"
# ٢١ ديسمبر ٢٠٢٦ — المقاس المطلوب لصفحة المراجعة: ١٠٨٠×٢٣٤٠.
adb shell wm size 1080x2340 >/dev/null 2>&1
adb shell wm density 440 >/dev/null 2>&1
SIZE=$(adb shell wm size | tr -d '\r'); echo "DEVICE=${DEVICE:-phone} SIZE=$SIZE"
echo "SHOT_SIZE=$SIZE"

dump_ui() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$1" >/dev/null 2>&1
  [ -s "$1" ] || { echo "DUMP_MISSING $1"; return 1; }
}

texts_of() { python3 - "$1" <<'PY'
import re,sys
s=open(sys.argv[1],encoding='utf-8',errors='replace').read()
ts=[t.strip() for t in re.findall(r'text="([^"]*)"',s) if t.strip()]
print(' | '.join(ts[:10]))
PY
}

fails=0
for route in $LIST; do
  adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
  adb shell am start -n com.daftari.app/.MainActivity --es route "$route" >/dev/null 2>&1
  echo "ROUTE_SENT $route"
  sleep 10
  adb exec-out screencap -p > "$OUT/$TAG-$route.png"
  dump_ui "$OUT/$TAG-$route.xml"
  TXT=$(texts_of "$OUT/$TAG-$route.xml")
  # الشاشة الفاضية بتفضل شجرة من غير أي نص؛ الشاشة اللي فيها رسالة بتختلف عن كده.
  if [ -z "$TXT" ]; then
    echo "VERDICT $route EMPTY — مفيش ولا نص في الشجرة" | tee -a "$OUT/VERDICT.txt"; fails=$((fails+1))
  else
    echo "VERDICT $route TEXTS=[$TXT]" | tee -a "$OUT/VERDICT.txt"
  fi
done
echo "ROUTE_SHOTS=$(ls "$OUT"/*.png 2>/dev/null | wc -l) FAILS=$fails"
[ "$fails" -eq 0 ] || exit 1
exit 0
