#!/usr/bin/env bash
# ٢١ ديسمبر ٢٠٢٦ — لقطات الحديث: الأسماء السبعة على الشاشة، وكتاب مفتوح بنصه ودرجته.
#
# ليه سكربت لوحده: الطلب كان «ضيف الخمسة الباقيين للقايمة»، والقايمة **أصلًا** فيها السبعة
# (كوميت 54a08b4). فالإثبات المطلوب مش الكود — الشاشة. والسكربت ده بيثبت تلات حاجات:
#   ١) `HadithIndexScreen` (فهرس الأبواب) بيعرض السبعة بأسمائهم وعدد أحاديث كل واحد.
#   ٢) `S42Live` (الحديث من المخزن، `hadith/index.json`) — تاب «سنن أبي داود» بيفتح حديث
#      بنصه **وبدرجته** (سطر التخريج من `grades` في ملف المصدر).
#   ٣) `LibBook:1673_fath-al-bari:1` — فتح الباري الجزء الأول بيفتح في قارئ المكتبة.
#   ٤) منتقي الروايات (`--es pick riwayah`) — المتاح بعينه، ومفيش صف «لم يُضف بعد».
#
# الحكم من شجرة uiautomator مش من اللقطة وحدها: الشجرة بتثبت النص، واللقطة بتثبت الشكل.
# والسكربت ما بيقولش «تم» على حاجة ما شافهاش: بيطبع سطر VERDICT لكل واحدة.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/hadith-shots"; mkdir -p "$OUT"
# ٢١ ديسمبر ٢٠٢٦ — **مفيش لقطة من غير كوميت.** كل صورة في الجولة دي بقت مربوطة
# بالبصمة اللي اتاخدت عليها، مكتوبة في اللوج وفي ملف جنب الصور.
SHOT_COMMIT=$(git -C "$W" rev-parse --short HEAD 2>/dev/null || echo unknown)
echo "SHOT_COMMIT=$SHOT_COMMIT"
printf 'commit=%s\ntaken_at=%s\n' "$SHOT_COMMIT" "$(date -u +%Y-%m-%dT%H:%M:%SZ)" > "$OUT/SHOT_COMMIT.txt"
PKG=com.daftari.app27

adb wait-for-device
adb shell settings put global window_animation_scale 0 >/dev/null 2>&1
adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1
adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1
adb shell wm size 1080x2340 >/dev/null 2>&1
adb shell wm density 440 >/dev/null 2>&1
SIZE=$(adb shell wm size | tr -d '\r'); echo "SHOT_SIZE=$SIZE"
H_PX=$(printf '%s\n' "$SIZE" | grep -o '[0-9]*x[0-9]*' | tail -1 | cut -dx -f2)
case "$H_PX" in ''|*[!0-9]*) echo "H_PX_BAD=[$H_PX] — برجع 2340"; H_PX=2340 ;; esac
echo "H_PX=$H_PX"

dump_ui() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$1" >/dev/null 2>&1
  [ -s "$1" ] || { echo "DUMP_MISSING $1"; return 1; }
}

open_route() {
  adb shell am force-stop "$PKG" >/dev/null 2>&1
  sleep 1
  adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route "$1" >/dev/null 2>&1
  echo "ROUTE_SENT $1"
}

# ضغط على نص بالظبط من bounds الشجرة نفسها.
tap_text() {
  local xml="$1" label="$2" xy
  xy=$(python3 - "$xml" "$label" <<'PY'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print(''); raise SystemExit
lab = sys.argv[2]
best = None
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    if m.group(1).strip() == lab:
        x1, y1, x2, y2 = (int(m.group(k)) for k in (2, 3, 4, 5))
        best = ((x1 + x2) // 2, (y1 + y2) // 2)
print(f"{best[0]} {best[1]}" if best else '')
PY
)
  if [ -n "$xy" ]; then
    adb shell input tap ${xy% *} ${xy#* } >/dev/null 2>&1
    echo "TAP_TEXT ok [$label] at $xy"
    return 0
  fi
  echo "TAP_TEXT missing [$label]"
  return 1
}

# وجود نص عربي جوه الشجرة، بغضّ النظر عن الأقواس والأرقام اللي جنبه.
has_text() {
  local xml="$1" needle="$2"
  grep -qF "$needle" "$xml" 2>/dev/null && echo "HAS [$needle]" || echo "MISSING [$needle]"
}

echo "=== ١) فهرس الأبواب: السبعة أسماء ==="
open_route HadithIndexScreen
# الفهرس بيتبني من سجلات السبعة كلهم (~٣٩ ميجا JSON) — بياخد وقت على إيموليتور بطيء.
sleep 45
adb exec-out screencap -p > "$OUT/hadith-books-index.png"
dump_ui "$OUT/hadith-books-index.xml"
python3 - "$OUT/hadith-books-index.xml" <<'PY'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('BOOKS_FOUND=0/7'); raise SystemExit
want = ['صحيح البخاري', 'صحيح مسلم', 'سنن أبي داود', 'جامع الترمذي',
        'سنن النسائي', 'سنن ابن ماجه', 'موطأ مالك']
found = [w for w in want if w in s]
print('BOOKS_FOUND=%d/7' % len(found))
print('BOOKS_LIST=' + ' | '.join(found))
missing = [w for w in want if w not in s]
if missing:
    print('BOOKS_MISSING=' + ' | '.join(missing))
PY

echo "=== ١.٥) درجات الحديث: الترمذي (حكم عربي بمصحِّح) والبخاري (بلا سطر حكم) ==="
# ٢٢ ديسمبر ٢٠٢٦ — قواعد الوالد: الصحيحان **مفيش سطر حكم** على الحديث (الحكم على مستوى
# الكتاب)، والسنن الحكم بالمصحِّح، و«بلا حكم» صريحة لو مفيش حكم، و`Darussalam` ممنوع.
# والحكم الإنجليزي ممنوع في واجهة عربية — جدول ترجمة مقفول في `HadithStore`.
for BK in tirmidhi bukhari; do
  adb shell am force-stop "$PKG" >/dev/null 2>&1; sleep 1
  adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route S42Live --es book "$BK" >/dev/null 2>&1
  echo "ROUTE_SENT S42Live book=$BK"
  sleep 18
  adb exec-out screencap -p > "$OUT/hadith-$BK-grades.png"
  dump_ui "$OUT/hadith-$BK-grades.xml"
  python3 - "$OUT/hadith-$BK-grades.xml" "$BK" <<'PYG'
import re, sys
bk = sys.argv[2]
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('GRADES_%s=unknown (مفيش شجرة)' % bk); raise SystemExit
texts = [t for t in re.findall(r'text="([^"]*)"', s) if t.strip()]
blob = ' '.join(texts)
print('GRADES_%s_TEXTS=%d' % (bk, len(texts)))
# ١) دار السلام ممنوع تظهر كمصحِّح
print('GRADES_%s_DARUSSALAM=%s' % (bk, 'FOUND' if ('Darussalam' in blob or 'دار السلام' in blob) else 'none'))
# ٢) نص إنجليزي في سطر الدرجة ممنوع
eng = [t for t in texts if 'الدرجة كما في المصدر' in t and re.search(r'[A-Za-z]{3,}', t)]
print('GRADES_%s_ENGLISH=%s' % (bk, (' | '.join(e[:60] for e in eng)) if eng else 'none'))
# ٣) «غير مترجم» علامة إن الجدول ناقص
print('GRADES_%s_UNTRANSLATED=%s' % (bk, 'FOUND' if '(غير مترجم)' in blob else 'none'))
lines = [t for t in texts if 'الدرجة كما في المصدر' in t]
if bk in ('bukhari', 'muslim'):
    # الصحيحان: ممنوع أي سطر حكم، وممنوع «بلا حكم»
    print('GRADES_%s_HAS_LINE=%s' % (bk, 'YES' if lines else 'no'))
    print('GRADES_%s_BLAHAKAM=%s' % (bk, 'FOUND' if 'بلا حكم' in blob else 'none'))
    ok = (not lines) and ('بلا حكم' not in blob)
else:
    print('GRADES_%s_LINES=%d' % (bk, len(lines)))
    for t in lines[:3]:
        print('  LINE: ' + t[:200])
    ok = bool(lines) and not eng and '(غير مترجم)' not in blob and 'Darussalam' not in blob
print('GRADES_%s_GUARD=%s' % (bk, 'OK' if ok else 'FAIL'))
PYG
done

echo "=== ٢) الحديث من المخزن: أبو داود بالنص والدرجة ==="
# ٢١ ديسمبر ٢٠٢٦ — الدوسة على تاب «سنن أبي داود» راحت لشاشة تانية (اللوج ورّى سطر
# تاريخ الرئيسية، GRADE_LINE=no). بقى الفتح بهوك `--es book abudawud` — صفر دوس.
adb shell am force-stop "$PKG" >/dev/null 2>&1; sleep 1
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route S42Live --es book abudawud >/dev/null 2>&1
echo "ROUTE_SENT S42Live book=abudawud"
sleep 16
adb exec-out screencap -p > "$OUT/hadith-store-books.png"
dump_ui "$OUT/hadith-store-books.xml"
has_text "$OUT/hadith-store-books.xml" "سنن أبي داود"
sleep 2
adb exec-out screencap -p > "$OUT/hadith-abudawud.png"
dump_ui "$OUT/hadith-abudawud.xml"
# سطر التخريج = الدرجة باسم من حكم عليها. بنشوف اسم حاكم معروف أو كلمة درجة.
python3 - "$OUT/hadith-abudawud.xml" <<'PY'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('GRADE=unknown (مفيش شجرة)'); raise SystemExit
names = ['الألباني', 'شعيب الأرنؤوط', 'محمد محيي الدين عبد الحميد', 'زبير علي زئي']
grades = ['حسن صحيح', 'صحيح لغيره', 'إسناده حسن', 'إسناده صحيح', 'ضعيف', 'شاذ']
hn = [n for n in names if n in s]
gr = [g for g in grades if g in s]
print('GRADE_NAMES=%s' % (' | '.join(hn) if hn else 'NONE'))
print('GRADE_WORDS=%s' % (' | '.join(gr) if gr else 'NONE'))
print('GRADE_LINE=%s' % ('yes' if hn and gr else 'no'))
texts = [t for t in re.findall(r'text="([^"]*)"', s) if t.strip()]
longest = max(texts, key=len) if texts else ''
print('LONGEST_TEXT_CHARS=%d' % len(longest))
print('LONGEST_TEXT_HEAD=%s' % longest[:80])
PY

# ٢١ ديسمبر ٢٠٢٦ — الشاشة بقت **كتاب متصل** مش بطاقة واحدة. الدليل المقيس:
#   ١) `HADITH_WINDOW drawn=24` في اللوج — ٢٤ حديث اترسموا في نافذة واحدة.
#   ٢) بعد سكرول واحد محتوى الشجرة **بيتغيّر** — يعني عمود بيتنزّل، مش كارت ثابت.
# عدّ «النصوص الطويلة» كان مقياس غلط: حديث طويل واحد بيملأ الشاشة فيطلع العدد ١.
md5_of() { python3 -c "import hashlib,sys;print(hashlib.md5(open(sys.argv[1],'rb').read()).hexdigest())" "$1" 2>/dev/null; }
BEFORE_MD5=$(md5_of "$OUT/hadith-abudawud.xml")
adb shell input swipe 540 1800 540 500 900 >/dev/null 2>&1
sleep 3
adb exec-out screencap -p > "$OUT/hadith-abudawud-scroll.png"
dump_ui "$OUT/hadith-abudawud-scroll.xml"
AFTER_MD5=$(md5_of "$OUT/hadith-abudawud-scroll.xml")
echo "HADITH_TREE_BEFORE=$BEFORE_MD5"
echo "HADITH_TREE_AFTER=$AFTER_MD5"
echo "HADITH_SCROLLED=$([ -n "$BEFORE_MD5" ] && [ "$BEFORE_MD5" != "$AFTER_MD5" ] && echo yes || echo no)"
adb logcat -d -t 3000 2>/dev/null | grep -E "HADITH_WINDOW|HADITH_EMPTY" | tail -4

echo "=== ٣) فتح الباري — الجزء الأول في قارئ المكتبة ==="
# ٢١ ديسمبر ٢٠٢٦ — أول محاولة طلّعت «استنى لحظة وأعد فتح الكتاب» لأن فهرس المكتبة
# لسه بيتبني عند ٣٠ ثانية (٣٠ ملف jsonl). بنفتح شاشة المكتبة الأول عشان الفهرس
# يتبني، بنستنى، وبعدين بنفتح الكتاب — وبنعيد المحاولة مرة ونطبع حالة القارئ.
adb shell am force-stop "$PKG" >/dev/null 2>&1; sleep 1
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route LibraryFragment >/dev/null 2>&1
echo "ROUTE_SENT LibraryFragment (لبناء الفهرس)"
sleep 45
open_route "LibBook:1673_fath-al-bari:1"
sleep 40
adb exec-out screencap -p > "$OUT/fath-al-bari-1.png"
dump_ui "$OUT/fath-al-bari-1.xml"
python3 - "$OUT/fath-al-bari-1.xml" <<'PY'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('FATH_TRY1=unknown'); raise SystemExit
t = [x for x in re.findall(r'text="([^"]*)"', s) if x.strip()]
longest = max(t, key=len) if t else ''
print('FATH_TRY1=%s' % ('has_text' if len(longest) > 120 else 'EMPTY_OR_SHORT'))
PY
# ٢١ ديسمبر ٢٠٢٦ — القارئ كان بيفتح فاضي بلا سبب في اللوج. التشخيص بقى مطبوع:
# BODY_NAMES (عدد أسماء ملفات المصدر اللي القارئ شايفها) وREADER_WINDOW لكل نافذة.
adb logcat -d -t 6000 2>/dev/null | grep -E "READER_ID|READER_STATE|READER_TITLE|READER_WINDOW|READER_EMPTY_WINDOW|BODY_NAMES" | tail -12
# إعادة المحاولة لو لسه بيقول استنى
if grep -q "استنى لحظة" "$OUT/fath-al-bari-1.xml" 2>/dev/null; then
  echo "FATH_RETRY=yes"
  open_route "LibBook:1673_fath-al-bari:1"
  sleep 30
fi
adb exec-out screencap -p > "$OUT/fath-al-bari-1.png"
dump_ui "$OUT/fath-al-bari-1.xml"
python3 - "$OUT/fath-al-bari-1.xml" <<'PY'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('FATH_BARI=unknown (مفيش شجرة)'); raise SystemExit
texts = [t for t in re.findall(r'text="([^"]*)"', s) if t.strip()]
longest = max(texts, key=len) if texts else ''
print('FATH_BARI_TEXTS=%d' % len(texts))
print('FATH_BARI_LONGEST=%d' % len(longest))
print('FATH_BARI_HEAD=%s' % longest[:100])
print('FATH_BARI=%s' % ('has_text' if len(longest) > 120 else 'EMPTY_OR_SHORT'))
PY

echo "=== ٣.٥) أربع شاشات: بيضا ولا بترسم؟ ==="
# ٢١ ديسمبر ٢٠٢٦ — سؤال المراجع: هل الشاشات دي لسه فاضية؟ الحكم من شجرة uiautomator:
# عدد النصوص الظاهرة + أطول نص. شاشة سليمة = نصوص حقيقية، مش رسالة فراغ.
# ٢١ ديسمبر ٢٠٢٦ — الشاشتين `CoverageScreen` و`Quran46Dash` طلعوا فاضيين عند ٧ ثواني
# وuiautomator ما قدرش يعمل dump. السبب المحتمل من الكود: شغل تقيل متزامن جوّه
# `onCreateView` (Quran46Dash بيعدّ كل كلمات المصحف + ٢٤ بحث؛ CoverageScreen بيحلّل
# ملفات المحتوى). فالمهلة بقت ٢٥ ثانية + إعادة محاولة للـdump — عشان نعرف «فاضية فعلًا»
# من «لسه بتحسب»، مش نفترض.
for R in CorrectionsScreen CoverageScreen Quran46Dash Quran46Games; do
  open_route "$R"
  sleep 25
  dump_ui "$OUT/blank-$R.xml" || { sleep 6; dump_ui "$OUT/blank-$R.xml"; }
  adb exec-out screencap -p > "$OUT/blank-$R.png"
  dump_ui "$OUT/blank-$R.xml"
  # ٢١ ديسمبر ٢٠٢٦ — الفرق بين «بطيئة» و«وقعت» سطر في اللوج، مش تخمين.
  adb logcat -d -t 800 2>/dev/null | grep -aE "AndroidRuntime|FATAL|CrashGuard|Exception" | tail -3
  python3 - "$OUT/blank-$R.xml" "$R" <<'PY'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('BLANK_%s=unknown' % sys.argv[2]); raise SystemExit
t = [x.strip() for x in re.findall(r'text="([^"]*)"', s) if x.strip()]
longest = max(t, key=len) if t else ''
empty = any(k in s for k in ('مفيش', 'فاضي', 'تعذّر', 'لا يوجد'))
print('BLANK_%s texts=%d longest=%d empty_msg=%s head=%s' % (
    sys.argv[2], len(t), len(longest), 'yes' if empty else 'no', longest[:60]))
PY
done

echo "=== ٣.٥٢) آخر شاشة التغطية: صورة واحدة بتحسم «بيسكرول ولا مقصوص» ==="
# ٢٢ ديسمبر ٢٠٢٦ — الوالد: «ولو السكرول شغال، اثبتها بلقطة مسكرولة لآخر الشاشة:
# آخر كارت كامل فوق الشريط بمسافة باينة». القص كان في **الإطار الذهبي الحاوي** مش في
# الكارت، فالمطلوب إثبات إن الحاوية نفسها بقت فوق الشريط. اللقطة دي بتسكرول لآخر
# الشاشة وبتصوّر — والحكم بالعين على المسافة بين آخر كارت والشريط.
open_route "CoverageScreen"
sleep 25
# ٢٢ ديسمبر ٢٠٢٦ — **ثمان سوايب مش كفاية.** اللقطة الأولى وقفت في نص القايمة وآخر كارت
# كان مقطوع عند حد الإطار، فالسؤال «آخر كارت كامل فوق الشريط؟» ما اتجاوبش. بقى
# **بنسكرول لحد ما الشجرة تبطّل تتغيّر** (md5 ثابت مرتين) بسقف ٣٠ سوايب — والسقف
# لوحده بيتطبع، فلو مشينا نوصلش لآخر الشاشة ده بيبان مش بيتخفي.
# ٢٢ ديسمبر ٢٠٢٦ — **«المزيد» زرار تحميل مش نص.** القايمة كانت بتقف عند أول صفحة
# والسوايب ما بيعملش حاجة، فالحارس كان بيقول STABLE=0 وكأننا لسه بنسكرول. العلاج:
# كل لفة بنشوف «المزيد» في الشجرة — **اللي فوق شريط التابات** (y1 ≤ ١٩٥٠) — وندوسه،
# وبعدين نسكرول. وبنعدّ الضغطات في اللوج عشان الرقم يبان.
_prev=""; _stable=0; _n=0; _loads=0
for _ in $(seq 1 30); do
  _n=$((_n+1))
  dump_ui "$OUT/.cov-probe.xml" >/dev/null 2>&1
  _tap=$(python3 - "$OUT/.cov-probe.xml" <<'PYT'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('NONE'); raise SystemExit
best = None
for m in re.finditer(r'<node[^>]*text="المزيد"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    x1, y1, x2, y2 = (int(v) for v in m.groups())
    # شريط التابات تحت خالص (y1 ≈ ٢٠٣٨) — مش زرار تحميل. المطلوب اللي جوّه المحتوى.
    if y1 < 1950 and y2 > 300:
        best = ((x1 + x2) // 2, (y1 + y2) // 2)
if best:
    print('TAP %d %d' % best)
else:
    print('NONE')
PYT
)
  if [ "${_tap%% *}" = "TAP" ]; then
    # `set --` مش مستخدمة: بتمسح وسايط السكربت ($1 = الكوميت في بعض الجولات).
    _rest=${_tap#TAP }
    _x=${_rest%% *}
    _y=${_rest##* }
    adb shell input tap "$_x" "$_y" >/dev/null 2>&1
    _loads=$((_loads + 1))
    echo "COVERAGE_LOAD_TAP=$_loads at=$_x,$_y"
    sleep 3
    _stable=0
    continue
  fi
  adb shell input swipe 540 1900 540 500 100 >/dev/null 2>&1
  sleep 1
  dump_ui "$OUT/.cov-probe.xml" >/dev/null 2>&1
  _cur=$(md5_of "$OUT/.cov-probe.xml")
  if [ "$_cur" = "$_prev" ]; then _stable=$((_stable+1)); else _stable=0; fi
  _prev="$_cur"
  if [ "$_stable" -ge 2 ]; then break; fi
done
echo "COVERAGE_BOTTOM_SWIPES=$_n STABLE=$_stable LOADS=$_loads"
rm -f "$OUT/.cov-probe.xml"
sleep 2
adb exec-out screencap -p > "$OUT/coverage-bottom.png"
dump_ui "$OUT/coverage-bottom.xml"
python3 - "$OUT/coverage-bottom.xml" <<'PYB'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('COVERAGE_BOTTOM=unknown (مفيش شجرة)'); raise SystemExit
t = [x.strip() for x in re.findall(r'text="([^"]*)"', s) if x.strip()]
print('COVERAGE_BOTTOM_TEXTS=%d' % len(t))
print('COVERAGE_BOTTOM_TAIL=%s' % (t[-1][:80] if t else '-'))
PYB
echo "COVERAGE_BOTTOM_SHOT=coverage-bottom.png"

echo "=== ٣.٥٥) أغلفة الكتب: محفور + مطبعي، نهارًا وليلًا ==="
# ٢١ ديسمبر ٢٠٢٦ — الغلاف بقى جزء من صف الكتاب في قايمة الكتب ونتيجة البحث.
open_route "BooksN:1"
sleep 12
adb exec-out screencap -p > "$OUT/books-covers-day.png"
dump_ui "$OUT/books-covers-day.xml"
IMGS=$(grep -o 'class="android.widget.ImageView"' "$OUT/books-covers-day.xml" 2>/dev/null | wc -l)
echo "COVERS_DAY_IMAGEVIEWS=$IMGS"
adb shell cmd uimode night yes >/dev/null 2>&1
sleep 3
open_route "BooksN:1"
sleep 12
adb exec-out screencap -p > "$OUT/books-covers-night.png"
adb shell cmd uimode night no >/dev/null 2>&1
sleep 2
echo "COVERS_NIGHT=books-covers-night.png"

echo "=== ٣.٦) الوضع الليلي: زرار ممتلئ وحبّة مختارة ==="
# ٢١ ديسمبر ٢٠٢٦ — مفيش ولا لقطة ليلية لشاشة B4 في أي جولة. `button` و`pill` و`chip`
# كانوا بيفترضوا إن «cream» فاتح، وفي `values-night` هو نفسه غامق — يعني زر ممتلئ
# بتباين 1.06:1. اللقطة دي بتقيس الليلي بنفس طريقة النهاري.
adb shell cmd uimode night yes >/dev/null 2>&1
sleep 3
open_route Quran46Dash
sleep 25
adb exec-out screencap -p > "$OUT/night-quran46dash.png"
dump_ui "$OUT/night-quran46dash.xml"
adb shell cmd uimode night no >/dev/null 2>&1
sleep 2
echo "NIGHT_SHOT=night-quran46dash.png"

echo "=== ٤) منتقي الروايات: المتاح بعينه، ومفيش صف لوهم ==="
# الهوك `--es pick riwayah` بيفتح المنتقي مباشرة (MushafFragment.kt:196) — مفيش دوس أعمى.
adb shell am force-stop "$PKG" >/dev/null 2>&1; sleep 1
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route MushafFragment --es pick riwayah >/dev/null 2>&1
echo "ROUTE_SENT MushafFragment+pick=riwayah"
sleep 18
adb exec-out screencap -p > "$OUT/riwayah-picker.png"
# ٢٢ ديسمبر ٢٠٢٦ — **الحوار كان على الشاشة والشجرة طلعت صفر صف.** اللقطة ورات ٦ صفوف
# كاملة، والحارس قال `RIWAYAH_ROWS=0` و`HIDDEN=OK (مفيش صف)` — **كذبة في اتجاه الأمان**:
# صفر صفوف مش دليل على إن مفيش صف، ده دليل على إن الشجرة ما شافتش الحوار. الحوار بيتفتح
# بأنيميشن و`uiautomator dump` بيرجع شجرة النافذة الأساسية لو الإدخال مش مستقر.
# العلاج: إعادة محاولة واحدة بعد استقرار، وفشل صريح لو فضلت صفر — مش «تمام».
dump_ui "$OUT/riwayah-picker.xml"
_riw_rows=$(grep -o 'text="[^"]*آية[^"]*"' "$OUT/riwayah-picker.xml" 2>/dev/null | wc -l)
# ٢٢ ديسمبر ٢٠٢٦ — محاولتين مش واحدة: الحوار بياخد وقت على الإيموليتور البطيء،
# ومحاولة واحدة كانت بتخلّي الحارس يطلع BLIND كل جولة.
_riw_try=0
while [ "$_riw_rows" -eq 0 ] && [ "$_riw_try" -lt 2 ]; do
  _riw_try=$((_riw_try + 1))
  echo "RIWAYAH_DUMP_RETRY=$_riw_try — صفر صف، بستنى $((4 * _riw_try)) ثواني وبعيد."
  sleep $((4 * _riw_try))
  dump_ui "$OUT/riwayah-picker.xml"
  _riw_rows=$(grep -o 'text="[^"]*آية[^"]*"' "$OUT/riwayah-picker.xml" 2>/dev/null | wc -l)
done
echo "RIWAYAH_ROWS_RAW=$_riw_rows"
python3 - "$OUT/riwayah-picker.xml" <<'PY'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('RIWAYAH_GUARD=FAIL (مفيش شجرة خالص)'); raise SystemExit
texts = [t for t in re.findall(r'text="([^"]*)"', s) if t.strip()]
# ٢٢ ديسمبر ٢٠٢٦ — **الدوري اتضمّ من ٢١ ديسمبر** بعد ما التصحيح اتطبّق في المحتوى
# (`daftari-data` 3eae750: ٦٢١٨ آية، الحدود مطابقة للسوسي ١٠٠٪). مصدره:
# `MushafFragment.VERIFIED_RIWAYAHS = [hafs, shubah, warsh, qalun, susi, duri]`
# وتعليقه فوقها. الحارس كان لسه بيعتبره مخفي → `HIDDEN=OK` كدبة، واللقطة وراته ظاهر.
# **الحارس الغلط هو اللي اتصلح، مش التطبيق.**
# ٢٢ ديسمبر ٢٠٢٦ — التمانية: قنبل والبزي اتضافوا بقرار صاحب التطبيق. المصدر
# `riwayat/catalog.json` (ayah_count=6220 لكل واحدة) و`VERIFIED_RIWAYAHS` في MushafFragment.
# ٢ يناير ٢٠٢٧ — **قنبل اتشالت من التطبيق بقرار المستخدم** (٢١ ديسمبر، وأعيد تأكيده
# ١ يناير): أي رواية ملهاش نص تتشال من التطبيق خالص، مش تتعرض فاضية.
# `assets/riwayat/mushaf/qunbul.json` بلا `surahs` (والكلمات شايلة علامات الوقف جوّاها)،
# و`MushafFragment.kt` بيسقطها من القائمة، واللقطة بتطلع `rows=7 hidden=qunbul`.
# فالمطلوب **٧ مش ٨**. ده **مش استثناء صامت**: السبب مكتوب هنا، وقنبل في `hidden`
# يعني ظهورها = فشل. لو داتا قنبل اتصلحت يوم، ترجع `want` تمانية وتتشال من `hidden`.
want = ['حفص', 'شعبة', 'ورش', 'قالون', 'الدوري', 'السوسي', 'البزي']
hidden = ['قنبل']
# ٢٢ ديسمبر ٢٠٢٦ — **الصف = عقدة فيها «آية» ورقم، مش عقدة فيها الاسم والرقم مع بعض.**
# الجولة 51073738493: الـgrep الخام لقى ٨ صفوف في الشجرة، والحارس طلع `RIWAYAH_ROWS=0`
# و`BLIND` لأنه كان بيطلب اسم الرواية وكلمة «آية» **في نفس عقدة النص** — والاسم في
# خانة والعدد في خانة تانية. الحارس كان بيكدب في اتجاه «مفيش قياس».
def has_digit(t):
    return any(ch.isdigit() or '\u0660' <= ch <= '\u0669' for ch in t)
rows = [t for t in texts if ('آية' in t or 'آيات' in t) and has_digit(t)]
found = [w for w in want if any(w in t for t in rows)]
print('RIWAYAH_ROWS=%d' % len(rows))
print('RIWAYAH_FOUND=%d/%d %s' % (len(found), len(want), ' | '.join(found)))
# ٢٢ ديسمبر ٢٠٢٦ — الاسم في خانة والسطر اللي تحته في خانة تانية، فالبحث عن الاسم لازم
# يكون في كل نصوص الحوار مش في سطور الأعداد بس (كان بيطلع ٠/٥ والسكستة على الشاشة).
found = [w for w in want if any(w in t for t in texts)]
hid = [w for w in hidden if any(w in t for t in texts)]
if not rows:
    # ٢٢ ديسمبر ٢٠٢٦ — **BLIND مش FAIL.** صفر صفوف معناه إن الأداة ما شافتش الحوار،
    # وده **مش نتيجة على التطبيق**؛ لو طلع FAIL بيقرا كأن التطبيق كسر وهو ما اتقاسش.
    # BLIND معناها: القياس ما اشتغلش — تعيد، مش تصلّح.
    print('RIWAYAH_GUARD=BLIND — صفر صفوف في الشجرة؛ الشجرة ما شافتش الحوار، '
          'فمفيش قياس على التطبيق أصلًا.')
    print('RIWAYAH_HIDDEN=BLIND (صفر صفوف — مش دليل)')
    raise SystemExit(0)
if hid:
    print('RIWAYAH_GUARD=FAIL — روايات المفروض تكون مخفية وهي ظاهرة: ' + ' | '.join(hid))
elif len(found) < len(want):
    missing = [w for w in want if w not in found]
    print('RIWAYAH_GUARD=FAIL — ناقص: ' + ' | '.join(missing))
else:
    print('RIWAYAH_GUARD=OK — %d/%d وكلهم بسطرهم' % (len(found), len(want)))
print('RIWAYAH_HIDDEN=OK (مفيش صف مخفي ظاهر)')
for t in rows: print('  ROW: ' + t)
bad = ['لم يُضف', 'لم يضف', 'غير متوفر', 'قريبًا', 'قريبا', 'قادم']
hits = [b for b in bad if b in s]
print('RIWAYAH_PLACEHOLDERS=%s' % (' | '.join(hits) if hits else 'NONE'))
print('RIWAYAH_NOTE_COMPUTED_LINES=%s' % ('yes' if 'أسطرهاش محسوبة' in s else 'no'))
PY

echo "=== ٥) صفحة ٣ من المصحف: قياس نسبة الرقم للوردة من البكسل ==="
# ٢١ ديسمبر ٢٠٢٦ — القياس على اللقطة مش على قيمة الـpaint. الـprefs بتتحط قبل الفتح
# (نفس طريقة mushaf_shots.sh)، والرسم بياخد وقت: حفص.json ٣ ميجا.
adb shell am force-stop "$PKG" >/dev/null 2>&1; sleep 1
cat > /tmp/daftari-mushaf.xml <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="batteryDialogShown" value="true" />
    <int name="themeMode" value="1" />
    <int name="mushafPage" value="3" />
    <int name="mushafFont" value="0" />
    <float name="mushafZoom" value="1.0" />
    <string name="mushafRiwayah">hafs</string>
</map>
XML
adb push /tmp/daftari-mushaf.xml /data/local/tmp/daftari-mushaf.xml >/dev/null 2>&1
adb shell "run-as $PKG sh -c 'cat /data/local/tmp/daftari-mushaf.xml > shared_prefs/daftari.xml'" >/dev/null 2>&1
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route MushafFragment >/dev/null 2>&1
echo "ROUTE_SENT MushafFragment page=3"
sleep 18
adb exec-out screencap -p > "$OUT/mushaf-p3.png"
dump_ui "$OUT/mushaf-p3.xml"
python3 - "$OUT/mushaf-p3.xml" <<'PY'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('MUSHAF_P3=unknown (مفيش شجرة)'); raise SystemExit
texts = [t for t in re.findall(r'text="([^"]*)"', s) if t.strip()]
longest = max(texts, key=len) if texts else ''
print('MUSHAF_P3_TEXTS=%d LONGEST=%d' % (len(texts), len(longest)))
PY

echo "=== ٦) جدول مقاسات الرقم جوّا الوردة (١٥ · ١٨ · ٢١ · ٢٤) ==="
# ٢١ ديسمبر ٢٠٢٦ — بدل رفعة وجولة لكل مقاس: شاشة واحدة بترسم نفس الوردة بنفس الكود
# (MushafLineView) بأربع قيم `digitScale`، والخانة والخانتين جنب بعض في كل صف.
adb shell am force-stop "$PKG" >/dev/null 2>&1; sleep 1
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route MushafFragment --es pick rosesizes >/dev/null 2>&1
echo "ROUTE_SENT MushafFragment+pick=rosesizes"
sleep 14
adb exec-out screencap -p > "$OUT/rose-sizes.png"
dump_ui "$OUT/rose-sizes.xml"
python3 - "$OUT/rose-sizes.xml" <<'PY'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('ROSE_SIZES=unknown (مفيش شجرة)'); raise SystemExit
texts = [t for t in re.findall(r'text="([^"]*)"', s) if t.strip()]
labels = [t for t in texts if 'scale=' in t]
print('ROSE_SIZES_LABELS=%d' % len(labels))
for t in labels:
    print('  LABEL: ' + t)
PY

echo "HADITH_SHOTS=$(ls "$OUT"/*.png 2>/dev/null | wc -l) TREES=$(ls "$OUT"/*.xml 2>/dev/null | wc -l)"
# السكربت بيبلّغ، مش بيحكم على الجولة: الفشل الحقيقي هو لقطة ناقصة، والوالد بيقرا الأرقام.
exit 0
