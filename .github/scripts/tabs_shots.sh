#!/usr/bin/env bash
# لقطات التابات الخمسة + شاشة محتواها ناقص، من جهاز حقيقي.
# ٢٠ ديسمبر ٢٠٢٦ — الجولة كانت بتقول «اتفتحت ومش فاضية»، وده مش «شكلها صح».
# التابات أول حاجة بيشوفها المستخدم، فبتتصوّر لوحدها واحدة واحدة.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/tabs-shots"; mkdir -p "$OUT"
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb install -r apk/app-debug.apk
echo "INSTALL_EXIT=$?"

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
print(' | '.join(ts[:8]))
PY
}

# ٢٢ ديسمبر ٢٠٢٦ — الجولة كانت بتضغط على **اللانشر** مش على التطبيق: النوم ١٤ ثانية
# مش كفاية، فالشجرة اللي اتقرت كانت شاشة الأندرويد الرئيسية (Gallery | Phone | ...)،
# والتابات الخمسة كلها طلعت source=grid. الحل: نستنى لحد ما نشوف نص من التطبيق نفسه،
# ونسجّل **زمن الإقلاع** بالثانية — ده رقم لازم يتقال في التقرير.
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1

# ٢٣ ديسمبر ٢٠٢٦ — **ديالوج إذن الإشعارات على API 33+.**
# المقيس في `Route shots 51287489468` (api=33): كل مسار من الأربعة طلع
# `VERDICT ... TEXTS=[Allow دفتري to send you notifications? | ALLOW | DENY]`
# — يعني اللقطة كانت للديالوج مش للشاشة، والجولة قالت «نجحت». على API 30 الديالوج
# ده مش موجود، فالعيب مش بيبان في الجولات الافتراضية. المنح المسبق بيشيله من الصورة
# من غير ما يغيّر سلوك التطبيق على الأجهزة اللي بتسأل.
adb shell pm grant com.daftari.app27 android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true

t0=$(date +%s)
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity >/dev/null 2>&1
boot_ok=0
for i in $(seq 1 30); do
  sleep 3
  dump_ui /tmp/boot.xml >/dev/null 2>&1
  if grep -qE 'text="(الرئيسية|السبحة|المصحف|الأذكار|المزيد|دفتري)"' /tmp/boot.xml 2>/dev/null; then boot_ok=1; break; fi
  if adb shell dumpsys activity activities 2>/dev/null | grep -q "mResumedActivity.*com.daftari.app27"; then :; fi
done
COLD_START_S=$(( $(date +%s) - t0 ))
echo "COLD_START_S=$COLD_START_S boot_ok=$boot_ok"
if [ "$boot_ok" -ne 1 ]; then
  echo "APP_NOT_UP — التطبيق ما ظهرش على الشاشة في ${COLD_START_S}s، واللقطات دي مش لقطات التطبيق."
  exit 1
fi
sleep 2
SIZE=$(adb shell wm size | tr -d '\r'); echo "DEVICE=${DEVICE:-phone} SIZE=$SIZE"
W_PX=$(printf '%s' "$SIZE" | sed -n 's/.*: *\([0-9]*\)x\([0-9]*\).*/\1/p')
H_PX=$(printf '%s' "$SIZE" | sed -n 's/.*: *\([0-9]*\)x\([0-9]*\).*/\2/p')
[ -n "$W_PX" ] || { W_PX=1080; H_PX=2400; }
echo "TAP_GRID w=$W_PX h=$H_PX"

# ٢٠ ديسمبر ٢٠٢٦ — الضغط بقى على مركز نص التاب من شجرة uiautomator نفسها،
# مش على شبكة محسوبة: الشبكة بتفترض خمس خانات متساوية، والشريط مش متساوي
# (خانة «السبحة» عرضها محتواها). ولو النص مش موجود، بنرجع للشبكة ونقولها في اللوج.
# التابات الخمسة بأسمائها الحقيقية من MainActivity: اليوم · العبادة · القرآن · العلم · المزيد.
prev_md5=""
tab_failed=0
i=0
# ٢٢ ديسمبر ٢٠٢٦ — **أسماء التابات كانت قديمة**: السكربت بيدوّر على
# اليوم/العبادة/القرآن/العلم، والشريط الحقيقي (من شجرة uiautomator) هو
# الرئيسية · المصحف · الأذكار · السبحة · المزيد — فما لاقاش ولا واحد، ورجع للشبكة،
# والشبكة كانت بتحسب y = H − H/40 = ٢٣٤٠، وده **جوّه شريط تنقّل النظام** مش شريط
# التطبيق (الشريط عند y≈٢٢٠٢–٢٢٤٩). يعني الجولة كانت بتضغط «رجوع/هوم/ريكانتس»
# وبتصوّر **اللانشر** وتقول «التطبيق ما اتغيّرش». ده مش عيب تطبيق.
TABBAR_Y=$(( H_PX * 93 / 100 ))
for pair in home:الرئيسية mushaf:المصحف adhkar:الأذكار sibha:السبحة more:المزيد; do
  name="${pair%%:*}"; label="${pair#*:}"
  dump_ui "$OUT/before-$name.xml"
  coords=$(python3 - "$OUT/before-$name.xml" "$label" <<'PYP'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print(''); raise SystemExit
lab = sys.argv[2]
best = None
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    t = m.group(1).strip()
    if t == lab or (lab in t and len(t) <= len(lab) + 3):
        x1, y1, x2, y2 = (int(m.group(k)) for k in (2, 3, 4, 5))
        cy = (y1 + y2) // 2
        if best is None or cy > best[1]:
            best = ((x1 + x2) // 2, cy)
print(f"{best[0]} {best[1]}" if best else '')
PYP
)
  if [ -n "$coords" ]; then
    x="${coords% *}"; y="${coords#* }"; src=label
  else
    # شبكة احتياطية **بالعربي**: الخانة الأولى على اليمين، وy جوّه شريط التطبيق.
    x=$(( W_PX - W_PX * (2*i + 1) / 10 )); y=$TABBAR_Y; src=grid
  fi
  adb shell input tap "$x" "$y" >/dev/null 2>&1
  sleep 6
  adb exec-out screencap -p > "$OUT/tab-$name.png"
  dump_ui "$OUT/tab-$name.xml"
  # ٢٣ ديسمبر ٢٠٢٦ — **لقطة تانية بعد التمرير.** تاب الأذكار كان بيبان فاضي تحت
  # كارت «أدوات»، ومش عارفين إذا كان فيه محتوى تحت الطية. بنمرّر ونصوّر.
  adb shell input swipe 540 1500 540 500 300 >/dev/null 2>&1
  sleep 2
  adb shell input swipe 540 1500 540 500 300 >/dev/null 2>&1
  sleep 3
  adb exec-out screencap -p > "$OUT/tab-$name-scrolled.png"
  dump_ui "$OUT/tab-$name-scrolled.xml"
  echo "TAB_SCROLLED $name texts=[$(texts_of "$OUT/tab-$name-scrolled.xml")]"
  md5=$(md5sum "$OUT/tab-$name.png" | cut -d' ' -f1)
  echo "TAB $name label=$label tap=$x,$y source=$src md5=$md5 texts=[$(texts_of "$OUT/tab-$name.xml")]"
  if [ "$md5" = "$prev_md5" ]; then echo "TAB_SAME $name — نفس صورة التاب اللي قبله، الضغط ما غيّرش الشاشة."; tab_failed=1; fi
  prev_md5=$md5
  i=$((i+1))
done

# شاشة محتواها ناقص: اقتصاد الماء (ملفها مش موجود في الحزمة)
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1
sleep 1
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route PrayWater >/dev/null 2>&1
sleep 10
adb exec-out screencap -p > "$OUT/exception-praywater.png"
dump_ui "$OUT/exception-praywater.xml"
echo "EXCEPTION praywater texts=[$(texts_of "$OUT/exception-praywater.xml")]"

# ٢٠ ديسمبر ٢٠٢٦ — «القرآن تدبر وعمل»: الترتيب اللي الشاشة بترسمه فعلًا، بالاسم، من فوق لتحت.
# المرجع: الترتيب المقروء من الطبعة (الوقفات التدبرية ← معاني الكلمات ← العمل بالآيات ← التوجيهات).
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1
sleep 1
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route TadabburFragment >/dev/null 2>&1
sleep 12
adb exec-out screencap -p > "$OUT/tadabbur-p1.png"
dump_ui "$OUT/tadabbur-p1.xml"
python3 - "$OUT/tadabbur-p1.xml" <<'PYX'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('TADABBUR_ORDER=UNKNOWN — مفيش شجرة'); raise SystemExit
# ترتيب الظهور = ترتيب الـbounds من فوق لتحت (y0 ثم x0)
nodes = []
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    t = m.group(1).strip()
    if t:
        nodes.append((int(m.group(3)), int(m.group(2)), t))
nodes.sort()
seen, order = set(), []
for y, x, t in nodes:
    if t not in seen:
        seen.add(t); order.append(t)
known = ["الوقفات التدبرية", "معاني الكلمات", "العمل بالآيات", "التوجيهات"]
found = [k for k in known if any(k in t for t in order)]
print('TADABBUR_ORDER=' + ' ← '.join(found) if found else 'TADABBUR_ORDER=NONE')
print('TADABBUR_MATCHES_EDITION=' + ('1' if found == known else '0'))
print('TADABBUR_TEXTS=' + ' | '.join(order[:12]))
PYX

adb logcat -d -t 4000 2>/dev/null | grep -E "MISSING_CONTENT|CONTENT_MISSING|NADA|مفيش محتوى|DAFTARI_" | head -20 > "$OUT/logcat-tabs.txt"
# ٢٢ ديسمبر ٢٠٢٦ — من غير السطور دي، «الشاشة ما اتغيّرتش» مش قابلة للتشخيص: مش عارف
# التطبيق وقع، ولا رجع ورا، ولا الشاشة اتقفلت. أي جولة تابات لازم تسيب أثر.
adb logcat -d -t 6000 2>/dev/null | grep -E "AndroidRuntime|FATAL EXCEPTION|DAFTARI_CRASH|Displayed com.daftari|Start proc.*daftari|Force finishing" | head -40 > "$OUT/logcat-crash.txt"
echo "CRASH_LINES=$(wc -l < "$OUT/logcat-crash.txt")"
echo "LOGCAT_LINES=$(wc -l < "$OUT/logcat-tabs.txt")"
echo "TAB_SHOTS=$(ls "$OUT"/*.png | wc -l) TAB_FAILED=$tab_failed"
[ "$tab_failed" -eq 0 ] || exit 1
exit 0
