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
  # ٢٢ ديسمبر ٢٠٢٦ — **شاشة مش ليها مسار: `TAP:<نص>`.**
  # `LibraryCatsScreen` (شبكة المكتبة بالكروت) مش في `Routes.open`، وبتتفتح بس
  # بالضغط على كارت «تصنيفات المكتبة» جوه `LibraryFragment`. فبدل ما نخترع مسار
  # ونكسر `verifyRoutesPlacement`، الرمز `TAP:<نص>` بيفتح المكتبة، بيلاقي العنصر
  # بالـ`content-desc`/النص، بيضغطه، وبيصوّر أربع لقطات بتمرير بينها — ده اللي
  # بيورّي الصفوف اللي بعد الشاشة الأولى (طلب المراجعة: صف cover-10/11).
  case "$route" in
    TAP:*)
      # ٢٢ ديسمبر ٢٠٢٦ — الشرطة السفلية بتتحوّل مسافة: قايمة ROUTES بتتقسم على المسافات،
      # فـ`TAP:تصنيفات_المكتبة` معناها العنصر اللي نصّه «تصنيفات المكتبة».
      needle="${route#TAP:}"
      # ٢٢ ديسمبر ٢٠٢٦ — **ضغطتين: `TAP:<أول>><تاني>`.** الكارت في الشبكة بيفتح شاشة
      # التصنيف، والكتاب جوّاها. الضغطة الواحدة مكانتش تقدر تثبت إن كتاب بيفتح ويتقري،
      # فالسهم بيفصل الضغطتين: الأولى بتوصل للتصنيف، والتانية بتفتح الكتاب.
      tap_second=""
      case "$needle" in *">"*) tap_second="${needle#*>}"; needle="${needle%%>*}" ;; esac
      needle="${needle//_/ }"; tap_second="${tap_second//_/ }"
      adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
      adb shell am start -n com.daftari.app/.MainActivity --es route LibraryFragment >/dev/null 2>&1
      echo "TAP_SENT $needle"
      sleep 10
      dump_ui "$OUT/$TAG-tap0.xml"
      COORDS=$(python3 "$(dirname "$0")/ui_find.py" "$OUT/$TAG-tap0.xml" "$needle" 2>/dev/null)
      if [ -z "$COORDS" ]; then
        echo "VERDICT $route TAP_NOT_FOUND — مفيش عنصر فيه «$needle» في شجرة المكتبة" | tee -a "$OUT/VERDICT.txt"
        fails=$((fails+1))
        continue
      fi
      echo "TAP_AT $COORDS"
      adb shell input tap $COORDS >/dev/null 2>&1
      sleep 8
      if [ -n "$tap_second" ]; then
        dump_ui "$OUT/$TAG-tap1.xml"
        C2=$(python3 "$(dirname "$0")/ui_find.py" "$OUT/$TAG-tap1.xml" "$tap_second" 2>/dev/null)
        if [ -z "$C2" ]; then
          echo "VERDICT $route TAP2_NOT_FOUND — مفيش عنصر فيه «$tap_second» بعد «$needle»" | tee -a "$OUT/VERDICT.txt"
          fails=$((fails+1))
          continue
        fi
        echo "TAP2_AT $C2"
        adb shell input tap $C2 >/dev/null 2>&1
        sleep 10
        for k in 0 1; do
          adb exec-out screencap -p > "$OUT/$TAG-open-$k.png"
          dump_ui "$OUT/$TAG-open-$k.xml"
          echo "OPEN_SHOT k=$k texts=$(texts_of "$OUT/$TAG-open-$k.xml")"
          adb shell input swipe 540 1600 540 600 350 >/dev/null 2>&1
          sleep 2
        done
        echo "VERDICT $route OPEN_TEXTS=[$(texts_of "$OUT/$TAG-open-1.xml")]" | tee -a "$OUT/VERDICT.txt"
        continue
      fi
      for k in 0 1 2 3; do
        adb exec-out screencap -p > "$OUT/$TAG-grid-$k.png"
        dump_ui "$OUT/$TAG-grid-$k.xml"
        echo "GRID_SHOT k=$k texts=$(texts_of "$OUT/$TAG-grid-$k.xml")"
        adb shell input swipe 540 1800 540 700 350 >/dev/null 2>&1
        sleep 3
      done
      LAST=$(texts_of "$OUT/$TAG-grid-3.xml")
      echo "VERDICT $route TEXTS=[$LAST]" | tee -a "$OUT/VERDICT.txt"
      continue
      ;;
  esac
  adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
  adb shell am start -n com.daftari.app/.MainActivity --es route "$route" >/dev/null 2>&1
  echo "ROUTE_SENT $route"
  sleep 10
  # ٢٢ ديسمبر ٢٠٢٦ — **اسم الملف مينفعش فيه نقطتين.** `BooksN:20` طلع ملف
  # `lib2-BooksN:20.png`، و`upload-artifact` بيرفض النقطتين (قيد أنظمة الملفات)،
  # فالجوب فشل بعد ما الصور اتصوّرت. الاسم بيتنضّف، والمسار الأصلي بيفضل في الـVERDICT.
  SAFE=$(printf '%s' "$route" | tr ':' '-')
  adb exec-out screencap -p > "$OUT/$TAG-$SAFE.png"
  dump_ui "$OUT/$TAG-$SAFE.xml"
  TXT=$(texts_of "$OUT/$TAG-$SAFE.xml")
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
