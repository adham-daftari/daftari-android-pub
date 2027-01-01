#!/usr/bin/env bash
# ٢٦ ديسمبر ٢٠٢٦ — **فحص قارئ الكتب على الإيموليتور: ٣ كتب من ٣ تصنيفات، بلقطات وأرقام.**
#
# الحكم من حاجتين، مش من اللقطة لوحدها:
#   ١) شجرة `uiautomator`: فيه نص كتاب حقيقي — **جملة من ملف الكتاب نفسه** (ماركر مقروء
#      من الـAPK)، مش «فيه نص».
#   ٢) لوج القارئ: `READER_LINES ... rendered=N visible=M` — السطور المرسومة والظاهرة
#      مقيسة من تخطيط الـTextView، مش مقدّرة.
# وكمان **رحلة الضغط الحقيقية** (اللي المستخدم بيشتكي منها): المكتبة ← تصنيفات المكتبة ←
# تصنيف ← كتاب ← قارئ بنص. الرحلة بتتقاس لوحدها وتطبع `JOURNEY=`.
#
# الاستخدام: book_reader_shots.sh   (بيتوقع apk/app-debug.apk في جذر الريبو)
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/book-reader-shots"
mkdir -p "$OUT"
PKG=com.daftari.app27
REPORT="$OUT/verdict.txt"
: > "$REPORT"
log() { echo "$*" | tee -a "$REPORT"; }

adb shell settings put global window_animation_scale 0 >/dev/null 2>&1
adb install -r apk/app-debug.apk >/dev/null 2>&1
log "INSTALL_EXIT=$?"
# ديالوج إذن الإشعارات على API 33+ بيغطي الشاشة وبيتحسب لقطة الشاشة.
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true

# ---------- الكتب والتصنيفات من الحزمة نفسها ----------
unzip -p apk/app-debug.apk assets/library2/catalog.json > "$OUT/catalog.json" 2>/dev/null
unzip -l apk/app-debug.apk 2>/dev/null | awk '{print $4}' | grep '^assets/library/books/' \
  | sed 's|assets/library/books/||' | sort -u > "$OUT/files.txt"
log "BOOK_FILES=$(wc -l < "$OUT/files.txt" 2>/dev/null)"
log "CATALOG_BYTES=$(stat -c%s "$OUT/catalog.json" 2>/dev/null)"

python3 "$W/.github/scripts/book_reader_pick.py" "$OUT" >> "$REPORT" 2>&1

if [ ! -s "$OUT/picks.txt" ]; then
  log "VERDICT=FAIL — مفيش ولا كتاب بملف متن في الحزمة. الفحص ملوش قيمة."
  echo "FAIL" > "$OUT/VERDICT.txt"
  exit 1
fi

dump() { # $1 = اسم الملف بلا امتداد
  adb shell uiautomator dump "/sdcard/$1.xml" </dev/null >/dev/null 2>&1
  adb pull "/sdcard/$1.xml" "$OUT/$1.xml" </dev/null >/dev/null 2>&1
  [ -s "$OUT/$1.xml" ]
}

tap_text() { # $1 = xml · $2 = نص مطلوب · بيطبع "x y"
  python3 "$W/.github/scripts/book_reader_tap.py" "$1" "$2" 2>/dev/null
}

# ---------- فتح كل كتاب بالمسار: لقطة + شجرة + عدّ سطور ----------
shot() { # $1 index · $2 bookId · $3 file
  local i="$1" bid="$2" f="$3"
  adb shell am force-stop "$PKG" </dev/null >/dev/null 2>&1
  sleep 2
  adb logcat -c </dev/null >/dev/null 2>&1
  adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route "LibBook:$bid" --ez no_tick true </dev/null >/dev/null 2>&1
  local waited=0 got=0
  while [ "$waited" -lt 45 ]; do
    sleep 5; waited=$((waited + 5))
    if adb logcat -d </dev/null 2>/dev/null | grep -q "READER_LINES"; then got=1; break; fi
  done
  sleep 2
  adb exec-out screencap -p </dev/null > "$OUT/book$i.png"
  dump "book$i"
  adb logcat -d </dev/null 2>/dev/null | grep -E "READER_OPEN|READER_PAGE|READER_LINES" > "$OUT/book$i.log"
  # ٢٦ ديسمبر ٢٠٢٦ — اللوج الكامل جنب اللقطة: لو التطبيق وقع، السبب في `AndroidRuntime`.
  adb logcat -d </dev/null 2>/dev/null | tail -400 > "$OUT/book$i-logcat.txt"
  local crashes
  crashes=$(grep -c -E 'FATAL EXCEPTION|AndroidRuntime.*FATAL' "$OUT/book$i-logcat.txt" 2>/dev/null)
  log "CRASH$i=${crashes:-0}"
  log "BOOK$i id=$bid file=$f wait=${waited}s lines_logged=$got png=$(stat -c%s "$OUT/book$i.png" 2>/dev/null)"
  grep -E "READER_OPEN|READER_LINES" "$OUT/book$i.log" | sed 's/^/  /' | tee -a "$REPORT"
}

n=0
FIRST_CAT=""; FIRST_TITLE=""; FIRST_ID=""; FIRST_FILE=""
while IFS='|' read -r cname bid f title; do
  [ -z "$bid" ] && continue
  n=$((n + 1))
  if [ -z "$FIRST_ID" ]; then FIRST_CAT="$cname"; FIRST_TITLE="$title"; FIRST_ID="$bid"; FIRST_FILE="$f"; fi
  log "--- كتاب $n: [$cname] $title (id=$bid)"
  shot "$n" "$bid" "$f"
  python3 "$W/.github/scripts/book_reader_check.py" "$OUT" "$n" "$f" >> "$REPORT" 2>&1
  [ "$n" -ge 3 ] && break
done < "$OUT/picks.txt"

# ---------- رحلة الضغط الحقيقية: المكتبة ← تصنيفات ← تصنيف ← كتاب ← قارئ ----------
journey() {
  local cname="$1" btitle="$2" bid="$3" f="$4"
  [ -z "$bid" ] && { log "JOURNEY=SKIP — مفيش كتاب"; return 0; }
  adb shell am force-stop "$PKG" </dev/null >/dev/null 2>&1
  sleep 2
  adb logcat -c </dev/null >/dev/null 2>&1
  adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route "LibraryFragment" --ez no_tick true </dev/null >/dev/null 2>&1
  sleep 10
  dump "j1"; adb exec-out screencap -p </dev/null > "$OUT/journey1-library.png"
  local xy; xy=$(tap_text "$OUT/j1.xml" "تصنيفات المكتبة")
  log "JOURNEY_STEP1 tap=تصنيفات المكتبة xy=${xy:-none}"
  [ -z "$xy" ] && { log "JOURNEY=FAIL — مدخل «تصنيفات المكتبة» مش في الشجرة"; return 0; }
  adb shell input tap $xy </dev/null >/dev/null 2>&1
  sleep 7
  dump "j2"; adb exec-out screencap -p </dev/null > "$OUT/journey2-categories.png"
  xy=$(tap_text "$OUT/j2.xml" "$cname")
  log "JOURNEY_STEP2 tap=التصنيف [$cname] xy=${xy:-none}"
  [ -z "$xy" ] && { log "JOURNEY=FAIL — كارت التصنيف مش في الشجرة"; return 0; }
  adb shell input tap $xy </dev/null >/dev/null 2>&1
  sleep 7
  dump "j3"; adb exec-out screencap -p </dev/null > "$OUT/journey3-books.png"
  xy=$(tap_text "$OUT/j3.xml" "$btitle")
  log "JOURNEY_STEP3 tap=الكتاب [$btitle] xy=${xy:-none}"
  [ -z "$xy" ] && { log "JOURNEY=FAIL — صف الكتاب مش في قايمة التصنيف"; return 0; }
  adb shell input tap $xy </dev/null >/dev/null 2>&1
  sleep 14
  dump "book9"; adb exec-out screencap -p </dev/null > "$OUT/journey4-reader.png"
  adb logcat -d </dev/null 2>/dev/null | grep -E "READER_OPEN|READER_PAGE|READER_LINES" > "$OUT/book9.log"
  adb logcat -d </dev/null 2>/dev/null | tail -400 > "$OUT/book9-logcat.txt"
  log "JOURNEY_STEP4 png=$(stat -c%s "$OUT/journey4-reader.png" 2>/dev/null) log=$(wc -l < "$OUT/book9.log" 2>/dev/null)"
  grep -E "READER_OPEN|READER_LINES" "$OUT/book9.log" | sed 's/^/  /' | tee -a "$REPORT"
  python3 "$W/.github/scripts/book_reader_check.py" "$OUT" 9 "$f" >> "$REPORT" 2>&1
  local v; v=$(grep -c "^CHECK n=9 .*verdict=PASS" "$REPORT")
  if [ "$v" -ge 1 ]; then log "JOURNEY=PASS — الضغط من التصنيف فتح القارئ بنص الكتاب"; else log "JOURNEY=FAIL — الضغط ما وصّلش لنص الكتاب"; fi
  return 0
}
journey "$FIRST_CAT" "$FIRST_TITLE" "$FIRST_ID" "$FIRST_FILE"

log "===== الحصيلة ====="
grep -E "^(PICK |BOOK|  READER_LINES|CHECK|JOURNEY)" "$REPORT" | grep -v "^=====" > "$OUT/summary.txt"
cat "$OUT/summary.txt" | tee -a "$REPORT"

if grep -q "CHECK.*verdict=FAIL" "$REPORT"; then
  echo "FAIL" > "$OUT/VERDICT.txt"
  log "VERDICT=FAIL"
  exit 1
fi
if [ "$n" -lt 3 ]; then
  echo "FAIL" > "$OUT/VERDICT.txt"
  log "VERDICT=FAIL — اتفتح $n كتاب بس من ٣."
  exit 1
fi
if grep -q "JOURNEY=FAIL" "$REPORT"; then
  echo "FAIL" > "$OUT/VERDICT.txt"
  log "VERDICT=FAIL — القارئ بيفتح بالمسار، لكن الضغط من التصنيف ما وصّلش."
  exit 1
fi
echo "PASS" > "$OUT/VERDICT.txt"
log "VERDICT=PASS — $n كتب من تصنيفات مختلفة بنصها من ملفها + رحلة الضغط."
exit 0
