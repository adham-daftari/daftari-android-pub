#!/usr/bin/env bash
# ٢١ ديسمبر ٢٠٢٦ — لقطة شاشة «القرآن تدبر وعمل» (صفحة ١) من جهاز حقيقي.
#
# ليه سكربت لوحده: المسار ده أول مرة بيتصوّر، وفيه حاجتين لازم يتثبتوا في نفس الجولة:
#   ١) المقدمة بتظهر **أول مرة** المستخدم يفتح الشاشة (بعد pm clear = أول تشغيل).
#   ٢) بعد ما يقفلها، الصفحة بتظهر بالنص الكامل وبالترتيب.
# وبنستخدم نفس الحارس الموجود (check_tadabbur.py) على الشجرتين:
#   شجرة المقدمة **لازم تفشل** (مفيش أقسام) — ده إثبات إن الحارس أحمر على عيب حقيقي.
#   شجرة الصفحة **لازم تعدّي** — ده الإثبات الأخضر.
# حارس ما اتجرّبش أحمر مش حارس.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/tadabbur-shots"; mkdir -p "$OUT"
PKG=com.daftari.app27

adb wait-for-device
adb shell settings put global window_animation_scale 0 >/dev/null 2>&1
adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1
adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1
adb install -r apk/app-debug.apk 2>&1 | tail -2
echo "INSTALL_EXIT=$?"

# مقاس صفحة المراجعة المعتمد.
adb shell wm size 1080x2340 >/dev/null 2>&1
adb shell wm density 440 >/dev/null 2>&1
SIZE=$(adb shell wm size | tr -d '\r'); echo "SHOT_SIZE=$SIZE"

# أول تشغيل نظيف: مفيش إعدادات محفوظة، فالمقدمة لازم تظهر.
adb shell pm clear "$PKG" >/dev/null 2>&1
echo "PM_CLEAR=$?"

dump_ui() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$1" >/dev/null 2>&1
  [ -s "$1" ] || { echo "DUMP_MISSING $1"; return 1; }
}

# ضغط على نص بالظبط، من bounds اللي في الشجرة نفسها.
tap_text() {
  local xml="$1" label="$2"
  local xy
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

echo "=== ١) أول تشغيل: المقدمة لازم تظهر"
adb shell am force-stop "$PKG" >/dev/null 2>&1
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route TadabburFragment >/dev/null 2>&1
sleep 14
adb exec-out screencap -p > "$OUT/tadabbur-intro.png"
dump_ui "$OUT/tadabbur-intro-01.xml"
grep -q 'عن المشروع' "$OUT/tadabbur-intro-01.xml" && echo "INTRO_SHOWN=yes" || echo "INTRO_SHOWN=no"

# الحارس على شجرة المقدمة: لازم يفشل — إثبات أحمر على عيب حقيقي.
python3 .github/scripts/check_tadabbur.py "$OUT/tadabbur-intro-01.xml" > "$OUT/guard-intro.txt" 2>&1
echo "GUARD_INTRO_EXIT=$? (المتوقع 1 = أحمر)"
cat "$OUT/guard-intro.txt"

echo "=== ٢) قفل المقدمة، ثم الصفحة بالنص الكامل"
# ٢٣ ديسمبر ٢٠٢٦ — **اللقطة طلعت الديالوج تلات مرات.** السبب: الضغط على «تم» مرة واحدة
# بلا تحقق — لو الزر اسمه غير كده أو الضغطة جت قبل ما الديالوج يترسم، الديالوج بيفضل،
# واللقطة اللي اسمها «الصفحة» بتطلع الديالوج، والرقم اللي جنبها بيبقى بلا عنصر.
# القاعدة: **الديالوج يتقفل الأول ويتأكد إنه اتقفل، وبعدين تتاخد اللقطة.**
dismiss_intro() {
  local tree="$1"
  for label in "تم" "حسناً" "حسنا" "موافق" "فهمت" "إغلاق" "ابدأ"; do
    if grep -q "$label" "$tree" 2>/dev/null; then
      tap_text "$tree" "$label" >/dev/null 2>&1 && { sleep 3; return 0; }
    fi
  done
  # آخر حل: زرار الرجوع بيقفل أي ديالوج.
  adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
  return 0
}
dismiss_intro "$OUT/tadabbur-intro-01.xml"
dump_ui "$OUT/tadabbur-after-dismiss.xml"
if grep -q 'عن المشروع' "$OUT/tadabbur-after-dismiss.xml" 2>/dev/null; then
  echo "INTRO_DISMISS=FAILED — الديالوج لسه موجود بعد كل المحاولات"
else
  echo "INTRO_DISMISS=OK"
fi
sleep 2
adb shell am force-stop "$PKG" >/dev/null 2>&1
# إعادة الفتح: المقدمة اتسجلت إنها اتشافت، فلازم تفتح على المحتوى مباشرة.
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route TadabburFragment >/dev/null 2>&1
sleep 12
adb exec-out screencap -p > "$OUT/tadabbur-page1.png"
dump_ui "$OUT/tadabbur-page1-01.xml"
# ٢٣ ديسمبر ٢٠٢٦ — **لقطة بلا الشاشة = رقم بلا عنصر.** لو الشجرة فيها الديالوج، اللقطة
# مش شاشة التدبر، والقياس اللي بعدها (TADABBUR_BALANCE) بيتحسب على الهوا. الحكم يفشل.
if grep -q 'عن المشروع' "$OUT/tadabbur-page1-01.xml" 2>/dev/null; then
  echo "INTRO_REPEATED=yes (غلط — لازم مرة واحدة)"
  echo "TADABBUR_P1=DIALOG — اللقطة ديالوج مش الشاشة، القياس باطل"
  GATE_FAILED=1
else
  echo "INTRO_REPEATED=no"
  echo "TADABBUR_P1=SCREEN"
fi

echo "=== ٢.٥) التدبر في الوضع الليلي: زر «إزاي أستخدم التدبر؟» على ورق كريمي"
# ٢٢ ديسمبر ٢٠٢٦ — المراجع قاس الزر في النهاري ١٫٨٨:١ (ذهبي #C9A227 على #E6E3D2)،
# والإصلاح (`gold_text`) **مش متقاس في الليلي خالص**: `gold_text` في `values-night`
# هو #D9B44A — لو الزر فضل على خلفية كريمي في الليلي، العيب رجع ~٢٫١:١.
# إصلاح مش متقاس = مش موجود. اللقطة دي هي المقياس.
adb shell cmd uimode night yes >/dev/null 2>&1
sleep 3
adb shell am force-stop "$PKG" >/dev/null 2>&1
sleep 1
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es route TadabburFragment >/dev/null 2>&1
sleep 14
adb exec-out screencap -p > "$OUT/tadabbur-night.png"
dump_ui "$OUT/tadabbur-night-01.xml"
adb shell cmd uimode night no >/dev/null 2>&1
sleep 2
echo "TADABBUR_NIGHT=tadabbur-night.png"

echo "=== ٢.٤) لقطة الأقسام بعد السكرول (اللي المستخدم بيشوفها فعلًا)"
# ٢٢ ديسمبر ٢٠٢٦ — المراجع: «لقطة التدبر مش بتثبت حاجة — الصفحة واقفة على المصحف،
# وأول قسم رأسه بس باين عند الحد السفلي». `read_order_ok=1` جاي من الشجرة، واللقطة
# لازم توري التخطيط: الوقفات بعرض الصفحة كامل، وبعدها العمودين.
adb shell input swipe 540 1800 540 700 500 >/dev/null 2>&1
sleep 3
adb shell input swipe 540 1800 540 900 500 >/dev/null 2>&1
sleep 3
adb exec-out screencap -p > "$OUT/tadabbur-sections.png"
dump_ui "$OUT/tadabbur-sections.xml"
python3 - "$OUT/tadabbur-sections.xml" <<'PY2'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('SECTIONS_SHOT=unknown (مفيش شجرة)'); raise SystemExit
ts = [t.strip() for t in re.findall(r'text="([^"]*)"', s) if t.strip()]
want = ['الوقفات التدبرية', 'معاني الكلمات', 'العمل بالآيات', 'التوجيهات']
seen = [w for w in want if any(w in t for t in ts)]
# ٢٢ ديسمبر ٢٠٢٦ — **العدّ ده معلوماتي، مش حارس.** الجولة طلعت `SECTIONS_VISIBLE=0/4`
# والصورة كانت سليمة: السكرول وصل نصّ قسم (تفسير + آيات ٢–٦)، والعناوين الأربعة
# متفرّقة بين المحتوى فمش بيتلمّوا في كادر واحد. **حارس بيتوقع كادر مستحيل = كذبة**،
# والشكل بيتحكم عليه بالعين على اللقطة نفسها.
print('SECTIONS_VISIBLE=%d/4 %s (معلوماتي — الشكل بالعين)' % (len(seen), ' | '.join(seen)))
print('SECTIONS_TEXTS=%d' % len(ts))
PY2
echo "SECTIONS_SHOT=tadabbur-sections.png"

# الشاشة أطول من الكادر: بنمرّر ونصوّر شجرة كل موضع، والحارس بيقرا الشجرات كلها بالترتيب.
# ٢١ ديسمبر ٢٠٢٦ — الجولة الأولى وقعت هنا: `wm size` بيرجّع سطرين
# («Physical size: 1080x2400» + «Override size: 1080x2340»)، فالـsed طلّع
# "2400\n2340" والـ$(( )) وقع بـarithmetic syntax error، وحلقة التمرير ما اشتغلتش
# خالص. الحارس قال «ناقص» وهو مش ناقص. بناخد آخر رقم، وبنتأكد إنه رقم واحد.
H_PX=$(printf '%s\n' "$SIZE" | grep -o '[0-9]*x[0-9]*' | tail -1 | cut -dx -f2)
case "$H_PX" in
  ''|*[!0-9]*) echo "H_PX_BAD=[$H_PX] — برجع 2340"; H_PX=2340 ;;
esac
echo "H_PX=$H_PX"
n=1
# ٢١ ديسمبر ٢٠٢٦ — **خطوات تمرير أصغر.** الوالد عايز صورة واحدة طويلة للشاشة كلها
# يحكم منها على التقسيمة. التمرير القديم (نص الشاشة) كان بيسيب تداخل ١٥٠–٢٢٠ بكسل
# بس، وأول كام لقطة ما كانش فيه تداخل موثوق أصلاً فالتدميج بيسيب فجوات. الخطوة بقت
# ربع الشاشة، والتدميج بيشوف تداخل ~٧٥٠ بكسل في كل وصلة. وبنسيب اللقطات كلها في
# الـartifact — التدميج نفسه بيتم بره الجولة (numpy) والملف الناتج هو اللي يتبعت.
while [ "$n" -lt 20 ]; do
  n=$((n+1))
  # ٢١ ديسمبر ٢٠٢٦ — سحب **بطيء** (٩٠٠ms) مش نقرة سريعة: الـswipe السريع بيعمل fling،
  # والقياس على جولة 2a58045 طلّع مسافات تمرير ١٧٥٨px في لقطة ولقطة تانية ٨٣٩ — يعني
  # المحتوى طار أكتر من إيدنا فمفيش تداخل موثوق. السحب البطيء بيمشي بقدر الإيد.
  adb shell input swipe $((1080/2)) $((H_PX*7/10)) $((1080/2)) $((H_PX*45/100)) 900 >/dev/null 2>&1
  sleep 3
  dump_ui "$(printf '%s/tadabbur-page1-%02d.xml' "$OUT" "$n")"
  adb exec-out screencap -p > "$(printf '%s/scroll-%02d.png' "$OUT" "$n")"
  # قف لما الصفحة تخلص: لو شجرة uiautomator ما اتغيرتش عن اللي قبلها، مفيش جديد.
  if [ -f "$(printf '%s/tadabbur-page1-%02d.xml' "$OUT" "$((n-1))")" ]; then
    if cmp -s "$(printf '%s/tadabbur-page1-%02d.xml' "$OUT" "$((n-1))")" "$(printf '%s/tadabbur-page1-%02d.xml' "$OUT" "$n")"; then
      echo "SCROLL_END=yes at frame $n"
      break
    fi
  fi
done
adb exec-out screencap -p > "$OUT/tadabbur-page1-bottom.png"

echo "=== ٢.٥) FIT_CHECK لصفحة التدبر — من اللوج، مش من اللقطة"
# ٢١ ديسمبر ٢٠٢٦ — الوالد طلب رقم `fits` لصفحة التدبر. الرقم بيتطبع من
# `DAFTARI_FITFINAL` في MushafFragment (drawn_h/avail_h/fits)، والجولة دي ما كانتش
# بتلمّ اللوج خالص. بنلمّه من أول الجولة لآخرها ونطبع آخر سطر للصفحة.
adb logcat -d -t 20000 2>/dev/null | grep -E "DAFTARI_FITFINAL|DAFTARI_LINES" | tail -4 > "$OUT/fit.txt"
if [ -s "$OUT/fit.txt" ]; then
  cat "$OUT/fit.txt"
  if grep -q "fits=true" "$OUT/fit.txt"; then echo "FIT_CHECK=OK"; else echo "FIT_CHECK=BAD"; fi
else
  echo "FIT_CHECK=NO_LOG (مفيش DAFTARI_FITFINAL في اللوج)"
fi

echo "=== ٢.٦) أرقام التدبر: مقاسات النص وفرق العمودين (من اللوج، مش من العين)"
# ٢١ ديسمبر ٢٠٢٦ — المستخدم طلب رقمين: حجم نص الآية مقابل الشرح بالـsp، وفرق طول
# العمودين بالبكسل. التطبيق بيطبعهم بنفسه (DAFTARI_TADABBUR_SIZES/COLS) بعد القياس.
# ٢٢ ديسمبر ٢٠٢٦ — `DAFTARI_TADABBUR_COLS` بقى اسم قديم: بعد التدفّق (masonry) التطبيق
# بيطبع `DAFTARI_TADABBUR_MASONRY` و`DAFTARI_TADABBUR_LAYOUT`. الحارس كان بيدوّر على
# الاسم القديم فطلع `TADABBUR_COLS=NO_LOG` على شاشة شغّالة — أداة بتقول رقم غلط.
adb logcat -d -t 20000 2>/dev/null | grep -E "DAFTARI_TADABBUR_SIZES|DAFTARI_TADABBUR_MASONRY|DAFTARI_TADABBUR_LAYOUT|DAFTARI_TADABBUR_COLS" | tail -6 > "$OUT/tadabbur-nums.txt"
cat "$OUT/tadabbur-nums.txt"
if grep -q "DAFTARI_TADABBUR_SIZES" "$OUT/tadabbur-nums.txt"; then
  echo "TADABBUR_SIZES=$(grep DAFTARI_TADABBUR_SIZES "$OUT/tadabbur-nums.txt" | tail -1 | sed 's/.*DAFTARI_TADABBUR_SIZES //')"
else
  echo "TADABBUR_SIZES=NO_LOG"
fi
python3 .github/scripts/check_tadabbur_cols.py "$OUT/tadabbur-nums.txt"
COLS_RC=$?
echo "TADABBUR_COLS_EXIT=$COLS_RC"

# ٢٢ ديسمبر ٢٠٢٦ — **الانهيار لازم يبان كسطر، مش كـ«أقسام ناقصة».**
# الجولة اللي فاتت الشاشة ما اتعرضتش أصلًا (التطبيق وقع) والحارس طلع
# `sections_missing=4` — يعني بلّغ عن عيب محتوى بدل عيب تشغيل. بنقرا بافر الكراش.
echo "=== ٢.٧) بافر الكراش: لو التطبيق وقع، السبب هنا ==="
adb logcat -d -b crash -v time 2>/dev/null | grep -aE "com.daftari|Exception|at com\\.daftari" | tail -40 > "$OUT/crash.txt"
if [ -s "$OUT/crash.txt" ]; then
  echo "CRASH_STACK=YES"
  head -40 "$OUT/crash.txt"
else
  echo "CRASH_STACK=NONE"
fi
adb shell "dumpsys activity activities 2>/dev/null | grep -m1 mResumedActivity" 2>/dev/null | sed 's/^/FOREGROUND=/' 

echo "=== ٣) الحارس على شجرة الصفحة: لازم يعدّي"
# ٢٢ ديسمبر ٢٠٢٦ — **المتوقع من البيانات مش من الحارس.** لو الصفحة اللي بتتعرض
# (p011) مستبعدة «معاني الكلمات» بسباب مكتوب، غياب الجدول صح. الحارس بياخد العلم ده.
_words_flag=""
_p011="app/src/main/assets/tadabbur/p011.json"
if [ -f "$_p011" ]; then
  _words_flag=$(python3 - "$_p011" <<'PYW'
import json, sys
try:
    d = json.load(open(sys.argv[1], encoding='utf-8'))
except Exception:
    print(''); raise SystemExit
for s in d.get('sections', []):
    if 'معاني' in (s.get('heading') or '') and s.get('included') is False:
        print('--words-excluded'); break
PYW
)
  echo "TADABBUR_WORDS_FLAG=${_words_flag:-none} (من p011.json نفسه)"
fi
python3 .github/scripts/check_tadabbur.py $_words_flag "$OUT"/tadabbur-page1-*.xml > "$OUT/guard-page.txt" 2>&1
GRC=$?
echo "GUARD_PAGE_EXIT=$GRC (المتوقع 0 = أخضر)"
cat "$OUT/guard-page.txt"

echo "TADABBUR_SHOTS=$(ls "$OUT"/*.png 2>/dev/null | wc -l) TREES=$(ls "$OUT"/*.xml 2>/dev/null | wc -l)"
# العمودين المتوازنين شرط من المستخدم، مش زينة: فراغ ميت = أحمر.
if [ "$COLS_RC" -ne 0 ]; then exit "$COLS_RC"; fi
# ٢٣ ديسمبر ٢٠٢٦ — لقطة الصفحة وهي ديالوج = القياس كله باطل. تفشل الجولة.
if [ "${GATE_FAILED:-0}" = "1" ]; then
  echo "TADABBUR_GATE=FAILED — لقطة الصفحة مش الشاشة"
  exit 1
fi
exit "$GRC"
