#!/usr/bin/env bash
# ٢٠ ديسمبر ٢٠٢٦ — رحلة قارئ الكتب كاملة على الإيموليتور:
# المكتبة (تصنيفات) ← قايمة كتب التصنيف ← القارئ بنص ظاهر.
# الحكم من شجرة uiautomator، مش من اللقطة: اللقطة للتأكيد بالعين بس.
# التصنيف والكتاب بيتقروا من كتالوج الحزمة نفسه (جوه الـAPK) — مفيش اسم مكتوب في السكربت.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/reader-journey"; mkdir -p "$OUT"
PKG=com.daftari.app
REPORT="$OUT/reader-journey.txt"
: > "$REPORT"
log() { echo "$*" | tee -a "$REPORT"; }

adb shell settings put global window_animation_scale 0 >/dev/null 2>&1
adb install -r apk/app-debug.apk >/dev/null 2>&1
log "INSTALL_EXIT=$?"

# ---------- اختيار تصنيف وكتاب من الكتالوج ----------
unzip -p apk/app-debug.apk assets/library2/catalog.json > "$OUT/catalog.json" 2>/dev/null
PICK=$(python3 - "$OUT/catalog.json" <<'PY'
import json, sys
try:
    c = json.load(open(sys.argv[1], encoding="utf-8"))
except Exception:
    print(""); raise SystemExit
books = c.get("books") or {}
present = {k: v for k, v in books.items() if (v.get("_file") or "").strip()}
for cat in c.get("categories") or []:
    for bid in cat.get("books") or []:
        if bid in present:
            print("%s\t%s\t%s\t%s" % (cat.get("n", 0), bid, present[bid].get("title", ""), cat.get("name", "")))
            raise SystemExit
print("")
PY
)
CATN=$(printf '%s' "$PICK" | cut -f1)
BID=$(printf '%s' "$PICK" | cut -f2)
BTITLE=$(printf '%s' "$PICK" | cut -f3)
CAT=$(printf '%s' "$PICK" | cut -f4)
log "PICK_CATEGORY_N=${CATN:-NONE} PICK_BOOK=${BID:-NONE} PICK_CATEGORY=${CAT:-NONE}"
if [ -z "$BID" ]; then
  log "READER_JOURNEY=FAIL — الكتالوج مفيهوش كتاب متنه موجود في الحزمة."
  exit 1
fi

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
  adb shell am start -n "$PKG/.MainActivity" --es route "$2" >/dev/null 2>&1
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
log "READER_BODY_NODES=$BODY"
if [ "${BODY:-0}" -ge 1 ]; then log "HOP_READER=OK"; else log "HOP_READER=MISSING (مفيش عقدة نص طويلة)"; fi

# ---------- ٢٠٢٦/١٢/٢٠) ألوان أنواع النص في القارئ ----------
# كتاب فيه آيات وأحاديث ومتن مع بعض: التفسير (tafsir). اللقطة + عدّ الأنواع من
# سطر `READER_KIND` اللي القارئ بيطبعه لكل سجل — العدد من اللوج مش من الصورة.
shot 4-reader-colors "LibBook:tafsir"
adb logcat -d -t 4000 2>/dev/null | grep -o "READER_KIND kind=[A-Z]*" | sort | uniq -c > "$OUT/reader-kinds.txt" 2>/dev/null
log "READER_KINDS: $(tr '\n' ' ' < "$OUT/reader-kinds.txt" 2>/dev/null)"
KEY_N=$(grep -c "مفتاح الألوان" "$OUT/4-reader-colors.xml" 2>/dev/null)
log "READER_KEY_PRESENT=$KEY_N"

if grep -q "HOP_CATS=OK" "$REPORT" && grep -q "HOP_BOOKS=OK" "$REPORT" && grep -q "HOP_READER=OK" "$REPORT"; then
  log "READER_JOURNEY=OK"
  RC=0
else
  log "READER_JOURNEY=FAIL — الرحلة مقطوعة"
  RC=1
fi
adb shell am force-stop "$PKG" >/dev/null 2>&1
exit $RC
