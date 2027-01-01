#!/usr/bin/env bash
# ٢٠ ديسمبر ٢٠٢٦ — رحلة قارئ الكتب كاملة على الإيموليتور:
# المكتبة (تصنيفات) ← قايمة كتب التصنيف ← القارئ بنص ظاهر.
# الحكم من شجرة uiautomator، مش من اللقطة: اللقطة للتأكيد بالعين بس.
# التصنيف والكتاب بيتقروا من كتالوج الحزمة نفسه (جوه الـAPK) — مفيش اسم مكتوب في السكربت.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/reader-journey"; mkdir -p "$OUT"
PKG=com.daftari.app27
REPORT="$OUT/reader-journey.txt"
: > "$REPORT"
log() { echo "$*" | tee -a "$REPORT"; }

adb shell settings put global window_animation_scale 0 >/dev/null 2>&1
adb install -r apk/app-debug.apk >/dev/null 2>&1
log "INSTALL_EXIT=$?"

# ---------- ٢٠ ديسمبر ٢٠٢٦) الكتاب والعبارة من الحزمة نفسها ----------
# كان بيختار من `catalog.json` بـ`_file`، وطلع `usd` — وده **مش في حزمة الكتب**،
# فالقارئ فتح «فهرس» والفحص قال OK لأن فيه عقدة نص طويلة. الفحص بقى بيسأل عن
# **عبارة من متن الكتاب** مش عن «فيه نص». والكتاب معرّفه الحقيقي من ملفات الحزمة.
unzip -p apk/app-debug.apk assets/library2/catalog.json > "$OUT/catalog.json" 2>/dev/null
BID="2348_riyad-salihin"
MARKER="ماهر ياسين الفحل"
log "PICK_BOOK=$BID MARKER=$MARKER"

# ---------- استنى الفهرس يخلص (بسقف) ----------
# بناء ٦٦ ألف سجل من ٢١١ ميجا على إموليتور مش ثواني. الهارنس كان بيفتح القارئ بعد ١٤
# ثانية ويلاقيه فاضي ويقول فشل — أو أسوأ، يلاقي الفهرس ويقول نجاح.
INDEX_WAIT_CAP=300
adb logcat -c >/dev/null 2>&1
adb shell am start -n "$PKG/com.daftari.app.MainActivity" >/dev/null 2>&1
waited=0
index_ok=0
while [ "$waited" -lt "$INDEX_WAIT_CAP" ]; do
  if adb logcat -d 2>/dev/null | grep -q "INDEX_TOTAL"; then index_ok=1; break; fi
  sleep 10; waited=$((waited+10))
done
log "INDEX_WAIT seconds=$waited cap=$INDEX_WAIT_CAP ok=$index_ok"
adb logcat -d -t 8000 2>/dev/null | grep -E "INDEX_TOTAL|INDEX_FILE" | tee -a "$REPORT" | head -30
if [ "$index_ok" -ne 1 ]; then
  log "INDEX_TIMEOUT — الفهرس ما خلصش في ${INDEX_WAIT_CAP} ثانية. القياس ده ملوش قيمة، والجولة تفشل صريح مش تستنى أكتر."
fi
# **ما نعملش force-stop هنا**: البناء شغال في ثريد جوه التطبيق، وقتله بيرجّعه لنقطة
# الاستئناف وكل لقطة بعد كده تبدأ من جديد. التطبيق يفضل مفتوح لحد ما اللقطات تبدأ.

# أول نص ظاهر في الشجرة — للمقارنة: اللي اتبعت ضد اللي اتفتح.
first_text() {
  python3 - "$1" <<'PYEOF' 2>/dev/null
import sys, xml.etree.ElementTree as ET
try:
    r = ET.parse(sys.argv[1]).getroot()
except Exception:
    print("NO_TREE"); raise SystemExit
for x in r.iter("node"):
    t = (x.get("text") or "").strip()
    if len(t) > 2:
        print(t[:40]); raise SystemExit
print("EMPTY")
PYEOF
}

shot() { # $1 name · $2 route
  adb shell am force-stop "$PKG" >/dev/null 2>&1
  sleep 2
  adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route "$2" >/dev/null 2>&1
  sleep 14
  adb exec-out screencap -p > "$OUT/$1.png"
  adb shell uiautomator dump /sdcard/u.xml </dev/null >/dev/null 2>&1
  adb pull /sdcard/u.xml "$OUT/$1.xml" >/dev/null 2>&1
  log "SHOT $1 route=$2 png=$(stat -c%s "$OUT/$1.png" 2>/dev/null)"
}

# ١) شاشة التصنيفات
# ٢٠ ديسمبر ٢٠٢٦ — المسارات بالمعرّف/الرقم مش بالاسم العربي: الاسم بيتقطّع في
# `adb shell`، والرن اللي فات فتح «مش لاقيين القسم ده» في أول تخطيتين والقارئ فاضي
# في التالتة — والفحص قال «القارئ مكسور» وهو بيقيس شاشة خطأ. وبنطبع اللي اتبعت
# واللي اتفتح جنب بعض، فلو اختلفوا المشكلة في النقل مش في الشاشة.
R1="LibraryFragment"
R2="BooksN:${CATN:-1}"
R3="LibBook:$BID"
log "ROUTE_SENT=$R1"
shot 1-cats "$R1"
log "ROUTE_OPENED_1=$(first_text "$OUT/1-cats.xml")"
log "ROUTE_SENT=$R2"
shot 2-books "$R2"
log "ROUTE_OPENED_2=$(first_text "$OUT/2-books.xml")"
log "ROUTE_SENT=$R3"
shot 3-reader "$R3"
log "ROUTE_OPENED_3=$(first_text "$OUT/3-reader.xml")"

chk() { # $1 file · $2 needle · $3 tag
  if grep -q -- "$2" "$1" 2>/dev/null; then log "HOP_$3=OK"; else log "HOP_$3=MISSING ($2)"; fi
}
chk "$OUT/1-cats.xml"   "$CAT"   CATS
chk "$OUT/2-books.xml"  "$BTITLE" BOOKS
# نص ظاهر: أي عقدة نصها أطول من ٨٠ حرف = متن مقروء، مش عنوان ولا زر.
BODY=$(python3 - "$OUT/3-reader.xml" <<'PY'
import sys, xml.etree.ElementTree as ET
try:
    r = ET.parse(sys.argv[1]).getroot()
except Exception:
    print(0); raise SystemExit
n = sum(1 for x in r.iter("node") if len((x.get("text") or "")) > 80)
print(n)
PY
)
MARK=$(grep -c "$MARKER" "$OUT/3-reader.xml" 2>/dev/null)
log "READER_BODY_NODES=$BODY READER_MARKER_HITS=${MARK:-0} ($MARKER)"
# ٢٠ ديسمبر ٢٠٢٦ — «فيه نص» مش دليل. عقدة نص واحدة عدّت OK والشاشة كانت الفهرس.
# الشرط بقى: عبارة من **متن الكتاب** ظاهرة + سطر READER_KIND (يعني سجلات اترسمت فعلًا).
KINDS_N=$(adb logcat -d -t 4000 2>/dev/null | grep -c "READER_KIND kind=")
if [ "${BODY:-0}" -ge 1 ] && [ "${MARK:-0}" -ge 1 ] && [ "${KINDS_N:-0}" -ge 1 ]; then
  log "HOP_READER=OK (marker=$MARK kinds=$KINDS_N)"
elif [ "${BODY:-0}" -ge 1 ] && [ "${MARK:-0}" -ge 1 ]; then
  log "HOP_READER=UNMEASURED — العبارة ظاهرة بس مفيش READER_KIND (kind=0)"
else
  log "HOP_READER=MISSING (marker=$MARK kinds=$KINDS_N — المتن مش ظاهر)"
fi

# ---------- ٢٠٢٦/١٢/٢٠) ألوان أنواع النص في القارئ ----------
# كتاب فيه آيات وأحاديث ومتن مع بعض: التفسير (tafsir). اللقطة + عدّ الأنواع من
# سطر `READER_KIND` اللي القارئ بيطبعه لكل سجل — العدد من اللوج مش من الصورة.
shot 4-reader-colors "LibBook:2348"
adb logcat -d -t 4000 2>/dev/null | grep -o "READER_KIND kind=[A-Z]*" | sort | uniq -c > "$OUT/reader-kinds.txt" 2>/dev/null
# ٢٠ ديسمبر ٢٠٢٦ — `READER_TITLE` (اسم الكتاب اللي اتفتح فعلًا) مكانش بيتجمع خالص.
adb logcat -d -t 4000 2>/dev/null | grep -E "READER_TITLE|READER_ID|READER_STATE" | tail -6 | tee -a "$REPORT"
log "READER_KINDS: $(tr '\n' ' ' < "$OUT/reader-kinds.txt" 2>/dev/null)"
KEY_N=$(grep -c "مفتاح الألوان" "$OUT/4-reader-colors.xml" 2>/dev/null)
log "READER_KEY_PRESENT=$KEY_N"

# ٢٠ ديسمبر ٢٠٢٦ — HOP_CATS مش شرط للرحلة: التصنيف شاشة تانية، والقارئ هو اللي بيتقاس هنا.
if grep -q "HOP_READER=OK" "$REPORT"; then
  log "READER_JOURNEY=OK"
  RC=0
else
  log "READER_JOURNEY=FAIL — الرحلة مقطوعة"
  RC=1
fi
adb shell am force-stop "$PKG" >/dev/null 2>&1
exit $RC
