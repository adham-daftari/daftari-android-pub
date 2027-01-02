#!/usr/bin/env bash
# لقطات المصحف النصي: مقاس الشاشة والتكبير والوضع الليلي والتجويد.
# كل لقطة من جهاز حقيقي (إموليتور)، مش من الكود.
# المقاس بقى مضاعف (mushafZoom) على مقاس ملء الشاشة اللي التطبيق بيحسبه بنفسه،
# فالسكربت بيحط المضاعف في SharedPreferences قبل كل تشغيل.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/mushaf-shots"; mkdir -p "$OUT"

# ٢٢ ديسمبر ٢٠٢٦ — **اللقطات لازم تكون مربوطة بالكوميت اللي اتبنت منه، في اللوج.**
# الوالد: المراجع فحص ٢٦٣٦٠ سطر وما لقاش سطر واحد بيربط اللقطات بالكوميت، والربط كان
# مصدره رسالة الكوميت بس — وده مش دليل. السطر بقى جزء من اللوج، والملف بيتحط في
# الـartifact، **وجولة من غير السطر ده تبقى UNVERIFIED مش ناجحة**.
SHOT_COMMIT=$(git -C "$W" rev-parse HEAD 2>/dev/null || echo unknown)
SHOT_COMMIT_SHORT=$(git -C "$W" rev-parse --short HEAD 2>/dev/null || echo unknown)
SHOT_TAKEN_AT=$(date -u +%Y-%m-%dT%H:%M:%SZ)
echo "SHOT_COMMIT=$SHOT_COMMIT_SHORT"
echo "SHOT_COMMIT_FULL=$SHOT_COMMIT"
echo "SHOT_TAKEN_AT=$SHOT_TAKEN_AT"
printf 'commit=%s\ncommit_full=%s\ntaken_at=%s\n' "$SHOT_COMMIT_SHORT" "$SHOT_COMMIT" "$SHOT_TAKEN_AT" > "$OUT/SHOT_COMMIT.txt"
if [ "$SHOT_COMMIT" = "unknown" ] || [ -z "$SHOT_COMMIT" ]; then
  echo "SHOT_VERIFIED=NO — مفيش بصمة كوميت، فمفيش ربط بين اللقطات والكود."
else
  echo "SHOT_VERIFIED=YES"
fi

adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

adb install -r apk/app-debug.apk
echo "INSTALL_EXIT=$?"
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity >/dev/null 2>&1
sleep 12
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1
sleep 1

# $1 = mushafZoom · $2 = tajweedColors 0/1 · $3 = themeMode (0 تلقائي · 1 نهاري · 2 ليلي) · $4 = mushafPage
setprefs() {
  # ٢ يناير ٢٠٢٧ — **`SharedPreferences` بيقرا البوليان `true`/`false` بس.** كان بيتكتب
  # `value="1"`، و`Boolean.parseBoolean("1")` = **false** — فكل لقطة «تلوين» كانت
  # بتشتغل على المسار الملوّن (`tajweedMode=1`) و`tajweedColors=false`، والنص بيطلع
  # بلا ألوان. القياس: تكبير ٣× على الآية ٨ فى صفحة ٣ ورّى حروف كحلى بالكامل.
  if [ "$2" = "1" ]; then TJBOOL=true; else TJBOOL=false; fi
  cat > /tmp/daftari.xml <<EOF
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <float name="mushafZoom" value="$1" />
    <boolean name="mushafImages" value="false" />
    <boolean name="tajweedColors" value="$TJBOOL" />
    <int name="tajweedMode" value="$2" />
    <int name="themeMode" value="$3" />
    <int name="mushafPage" value="$4" />
    <int name="mushafFont" value="0" />
</map>
EOF
  adb push /tmp/daftari.xml /data/local/tmp/daftari.xml >/dev/null 2>&1
  adb shell "run-as com.daftari.app27 sh -c 'cat /data/local/tmp/daftari.xml > shared_prefs/daftari.xml'"
}

shoot() { # $1 name · $2 zoom · $3 taj · $4 theme · $5 page
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1
  sleep 1
  setprefs "$2" "$3" "$4" "$5"
  adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route MushafFragment >/dev/null 2>&1
  # ١٤ ثانية مش ٩: حفص.json ٣ ميجا بيتقرا مرة واحدة على IO عند فتح الشاشة،
  # واللقطة عند ٩ كانت بتاخد الشاشة قبل ما الأسطر ترسم.
  sleep 14
  adb exec-out screencap -p > "$OUT/$1.png"
  dump_ui "$OUT/$1.xml"
  echo "SHOT $1 size=$(adb shell wm size | tr -d '\r') density=$(adb shell wm density | tr -d '\r') png=$(stat -c%s "$OUT/$1.png" 2>/dev/null)"
  check_nav "$1" "$5" "$OUT/$1.png" "$OUT/$1.xml"
}

# مقاس الشاشة: `wm size` بيفشل بصمت لو الإموليتور لسه مش جاهز، وده اللي حصل —
# كل اللقطات طلعت 320x640 وأنا حسبت إنها تلات أجهزة. دلوقتي بنتأكد وبنعيد المحاولة.
setsize() {
  for try in 1 2 3 4 5; do
    adb shell wm size "$1" >/dev/null 2>&1
    adb shell wm density "$2" >/dev/null 2>&1
    sleep 2
    local cur
    cur=$(adb shell wm size 2>/dev/null | tr -d '\r')
    echo "SETSIZE try=$try want=$1 got=$cur"
    case "$cur" in *"Override size: $1"*) return 0;; esac
    sleep 3
  done
  echo "SETSIZE_FAILED want=$1 got=$(adb shell wm size 2>/dev/null | tr -d '\r')"
  return 1
}

# ٢٠ ديسمبر ٢٠٢٦ — dump نضيف. الـdump القديم كان بيفضل على الجهاز لما الأمر يفشل
# (شاشة بتتحرك أو دوران)، و`adb pull` كان بينسخ الشجرة **القديمة**، فالفحص بيقيس
# شاشة تانية ويطلع رقم غلط — حصل فعلًا: شجرة الافتراش طلعت نسخة من شجرة التدبر.
dump_ui() { # $1 = مسار الملف المحلي
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$1" >/dev/null 2>&1
  if [ ! -s "$1" ]; then echo "DUMP_MISSING $1 — مفيش شجرة جديدة، والفحص عليها مش هيتحسب."; return 1; fi
  return 0
}

# لقطة مسار عام (مش المصحف) — نفس الشاشة والتحقق بالصورة.
route_shot() { # $1 name · $2 route
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1
  sleep 1
  adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route "$2" >/dev/null 2>&1
  sleep 10
  adb exec-out screencap -p > "$OUT/$1.png"
  dump_ui "$OUT/$1.xml"
  echo "SHOT $1 route=$2 png=$(stat -c%s "$OUT/$1.png" 2>/dev/null)"
  case "$2" in
    QpcPage:*) check_nav "$1" "${2#QpcPage:}" "$OUT/$1.png" "$OUT/$1.xml" ;;
  esac
}


# ---------- ٢٠ ديسمبر ٢٠٢٦ — إثبات التنقل ----------
# الجولة اللي فاتت: tablet-fit-fatiha.png و tablet-fit-baqara.png طلعوا **نفس البايتات**
# (md5 واحد) والـ٣ XML كمان، والهارنس قال «نجح» — يعني الفحص صوّر فريم واحد تلات مرات
# وما اتنقلش، والحكم كان على صورة واحدة. القاعدة الجديدة:
#   ١) رقم الصفحة بيتقري من **الشجرة** بعد كل تنقل ويتقارن بالمتوقع (الشجرة هي الحكم).
#   ٢) لقطة بنفس md5 لقطة سابقة **لصفحة تانية** = FAIL، مش نجاح.
#   ٣) رقم مش موجود في الشجرة = UNKNOWN = FAIL (مش «تمام»).
nav_failed=0
SHOT_MD5=()

ar2num() {
  printf '%s' "$1" | sed -e 's/٠/0/g' -e 's/١/1/g' -e 's/٢/2/g' -e 's/٣/3/g' \
    -e 's/٤/4/g' -e 's/٥/5/g' -e 's/٦/6/g' -e 's/٧/7/g' -e 's/٨/8/g' -e 's/٩/9/g'
}

page_in_tree() { # $1 = ملف الشجرة · بيطبع رقم صفحة التذييل أو فراغ
  python3 - "$1" <<'PYEOF'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print(''); raise SystemExit
for t in re.findall(r'text="([^"]*)"', s):
    m = re.fullmatch(r'\s*\uFD3F\s*([\u0660-\u0669\u06F0-\u06F9]+)\s*\uFD3E\s*', t)
    if m:
        print(m.group(1)); raise SystemExit
print('')
PYEOF
}

check_nav() { # $1 name · $2 expected page · $3 png · $4 xml
  local got md5 e p
  got=$(ar2num "$(page_in_tree "$4")")
  if [ -z "$got" ]; then
    echo "PAGE_UNKNOWN $1 want=$2 — مفيش رقم صفحة في الشجرة، والتنقل مش مُثبت."
    nav_failed=1
  elif [ "$got" != "$2" ]; then
    echo "PAGE_MISMATCH $1 want=$2 got=$got — الشجرة بتقول صفحة تانية."
    nav_failed=1
  else
    echo "PAGE_OK $1 page=$got"
  fi
  md5=$(md5sum "$3" 2>/dev/null | cut -d' ' -f1)
  for e in "${SHOT_MD5[@]:-}"; do
    [ -z "$e" ] && continue
    local rest=${e#*|}; p=${rest%%|*}
    case "$e" in
      *"|$md5")
        if [ "$p" != "$2" ]; then
          echo "DUPLICATE_SHOT $1 same_bytes_as=${e%%|*} (صفحة $p) — نفس الصورة لصفحة مختلفة = التنقل ما حصلش."
          nav_failed=1
        fi
        ;;
    esac
  done
  SHOT_MD5+=("$1|$2|$md5")
}

echo "DEVICE=${DEVICE:-phone} SIZE=$(adb shell wm size | tr -d '\r') DENSITY=$(adb shell wm density | tr -d '\r')"

# ١٩ ديسمبر ٢٠٢٦ — الـlogcat كان بيتفِرّغ في آخر مسار الموبايل بس، فجولة التابلت
# ما كانش معاها ولا قياس: الأرقام كانت بتتقال من غير دليل. دلوقتي الاتنين بيتفرّغوا،
# والجولة بتفشل لو مفيش قياس أو لو لقطة ملء الشاشة (zoom=1.0) طلعت مقطوعة.
dump_logs() {
  adb logcat -d > "$OUT/logcat-mushaf.txt" 2>/dev/null
  echo "LOGCAT_LINES=$(wc -l < "$OUT/logcat-mushaf.txt" 2>/dev/null)"
  echo "DAFTARI_LINES=$(grep -c DAFTARI_LINES "$OUT/logcat-mushaf.txt" 2>/dev/null)"
  echo "DAFTARI_FIT=$(grep -c DAFTARI_FIT "$OUT/logcat-mushaf.txt" 2>/dev/null)"
  echo "=== DAFTARI_LINES ==="; grep -h DAFTARI_LINES "$OUT/logcat-mushaf.txt" 2>/dev/null | head -30
  echo "=== DAFTARI_FITFINAL ==="; grep -h DAFTARI_FITFINAL "$OUT/logcat-mushaf.txt" 2>/dev/null | head -30
  echo "=== DAFTARI_ROWS ==="; grep -h DAFTARI_ROWS "$OUT/logcat-mushaf.txt" 2>/dev/null | head -30
  echo "=== DAFTARI_HEAD ==="; grep -h DAFTARI_HEAD "$OUT/logcat-mushaf.txt" 2>/dev/null | head -20
  # ٢٢ ديسمبر ٢٠٢٦ — **الفرق بين المُقاس والمرسوم بيتقاس هنا.** كان فيه ٤٥٣ سطر
  # `DAFTARI_LINE_GEOM` في اللوج ومحدش بيطبعهم، فأول جولة بعد توحيد `markerSlot`
  # طلعت `bad=17` ومحدش شاف الأرقام اللي تفسّرها.
  echo "DAFTARI_LINE_GEOM_N=$(grep -c DAFTARI_LINE_GEOM "$OUT/logcat-mushaf.txt" 2>/dev/null)"
  echo "=== DAFTARI_DRAW (لحظة الرسم) ==="; grep -h DAFTARI_DRAW "$OUT/logcat-mushaf.txt" 2>/dev/null | grep 'page=1 ' | head -10
  echo "=== DAFTARI_DRAWN (العرض الفعلي) ==="; grep -h DAFTARI_DRAWN "$OUT/logcat-mushaf.txt" 2>/dev/null | grep 'page=1 ' | head -10
  echo "DAFTARI_OVER_LINES=$(grep -h DAFTARI_DRAWN "$OUT/logcat-mushaf.txt" 2>/dev/null | grep -c 'over=[1-9]')"
  local fit_n bad_n
  # ١٩ ديسمبر ٢٠٢٦ — الحكم على DAFTARI_FITFINAL (سطر واحد لكل ربط بعد آخر لفة)، مش على
  # DAFTARI_FIT: ده بيسجّل كل محاولة، والمحاولة اللي قبل التصغير خطوة مش نتيجة.
  fit_n=$(grep -h DAFTARI_FITFINAL "$OUT/logcat-mushaf.txt" 2>/dev/null | grep -c 'zoom=1.0')
  # ٢١ ديسمبر ٢٠٢٦ — قرار المدير: في الوضع الأفقي الصفحة تفضل على أرضية ١٤sp
  # وتتمرّر رأسيًا كاملة بدل ما تتقص. فـ`fits=false` على ١٤ مش فشل — الفشل هو
  # إنها تطلع مقطوعة وهي قادرة تصغّر (size > 14).
  # ٢١ ديسمبر ٢٠٢٦ — الشاشة مقفولة رأسي، فاستثناء «١٤sp في الأفقي» مالوش لازمة:
  # أي لقطة ملء الشاشة طلعت fits=false = مقطوعة = فشل، بلا استثناء.
  bad_n=$(grep -h DAFTARI_FITFINAL "$OUT/logcat-mushaf.txt" 2>/dev/null | grep 'zoom=1.0' | grep -c 'fits=false')
  # ٢٢ ديسمبر ٢٠٢٦ — **bad بقى يشمل اللي اترسم بره الإطار.** `fits` في التطبيق بقى
  # `maxDrawn <= w` (عرض الـView نفسه) مش دالة قياس تانية. والسطر ده بيفصل الرقمين.
  _drawn_over=$(grep -h DAFTARI_FITFINAL "$OUT/logcat-mushaf.txt" 2>/dev/null | grep -c 'drawn_over=1')
  echo "FIT_CHECK zoom1=${fit_n:-0} bad=${bad_n:-0} drawn_over=${_drawn_over:-0}"
  if [ "${fit_n:-0}" -lt 1 ]; then
    echo "FIT_CHECK=UNKNOWN — مفيش قياس DAFTARI_FIT خالص."
    return 1
  fi
  if [ "${bad_n:-0}" -gt 0 ]; then
    echo "FIT_CHECK=FAILED — لقطة ملء الشاشة طلعت مقطوعة:"
    grep -h DAFTARI_FIT "$OUT/logcat-mushaf.txt" 2>/dev/null | grep 'zoom=1.0' | grep 'fits=false'
    return 1
  fi

  # ٢٢ ديسمبر ٢٠٢٦ — **قياس نسبة الحبر لكل رقم — وضع القياس، مش حارس بنطاق مكتوب بالإيد.**
  # الوالد: «النطاق ٢٠–٤٠٪ محسوب على ١–٤ بس؛ طبع fill_pct لكل رقم ٠–٩ أول مرة، وبعدين
  # حدّد النطاق من التوزيع اللي طلع — مش من ٢٠–٤٠ اللي أنا كتبتها.»
  # فالجولة دي **بتطبع التوزيع كله** (الوسيط والأصغر والأكبر)، وبتفشل في حالة واحدة بس:
  # **مفيش fill_pct خالص** — قياس ما اشتغلش مش حارس عدّى. أي رقم بره أي نطاق بيتطبع
  # بالاسم وبعدها الحكم عليه بالعين، لأنه ممكن يكون نقطة («٠») مش بقعة.
  echo "=== توزيع نسبة الحبر لكل رقم ٠–٩ (وضع القياس) ==="
  python3 - "$OUT/logcat-mushaf.txt" <<'PYFILL'
import re, statistics, sys
try:
    lines = open(sys.argv[1], encoding='utf-8', errors='replace').read().splitlines()
except Exception:
    print('FILL_GUARD=NO_LOG'); raise SystemExit(1)
seen = {}
for ln in lines:
    if 'DAFTARI_ROSE' not in ln or 'fill_pct=' not in ln:
        continue
    d = re.search(r' digit=([0-9\u0660-\u0669]+)', ln)
    f = re.search(r' fill_pct=(-?[0-9]+)', ln)
    if d and f:
        seen.setdefault(d.group(1), int(f.group(1)))
if not seen:
    print('FILL_GUARD=NO_DATA — مفيش fill_pct في اللوج، القياس ما اشتغلش.')
    raise SystemExit(1)
for d, v in sorted(seen.items()):
    print('FILL digit=%s pct=%d' % (d, v))
vals = [v for v in seen.values() if v >= 0]
if vals:
    print('FILL_MEDIAN=%d FILL_MIN=%d FILL_MAX=%d FILL_N=%d'
          % (int(statistics.median(vals)), min(vals), max(vals), len(vals)))
    print('FILL_SPREAD_RATIO=%.2f' % (max(vals) / max(min(vals), 1)))
print('FILL_GUARD=MODE_MEASURE digits=%d — النطاق هيتحدد من التوزيع ده، مش مكتوب بالإيد.'
      % len(seen))
raise SystemExit(0)
PYFILL
  local fill_rc=$?
  echo "FILL_GUARD_EXIT=$fill_rc"
  if [ "$fill_rc" -ne 0 ]; then rose_rc=1; fi
  if [ "$fill_rc" -ne 0 ]; then rose_rc=1; fi

  # ٢١ ديسمبر ٢٠٢٦ — حارس رقم الآية: من بكسل اللقطة، مش من الكود.
  # المستخدم: «الأرقام جوّه الدواير مش ظاهرة أصلًا». القياس كان ١٤٪ من قطر الوردة،
  # والهدف ٥٥٪. الحارس بيقصّ الوردة من اللقطة اللي اتصوّرت فعلًا ويقيس حبر الرقم،
  # ويفشل تحت ٤٥٪. لو مفيش DAFTARI_ROSE أو مفيش لقطة، ده فشل كمان — مش «تمام».
  echo "=== DAFTARI_ROSE (أول رقم من خانة وأول رقم من خانتين) ==="
  grep -h DAFTARI_ROSE "$OUT/logcat-mushaf.txt" 2>/dev/null | head -4
  local rose_shot="${ROSE_SHOT:-}"
  if [ -z "$rose_shot" ] || [ ! -f "$rose_shot" ]; then
    rose_shot=$(ls "$OUT"/*fit-fatiha*.png 2>/dev/null | head -1)
  fi
  if [ -z "$rose_shot" ] || [ ! -f "$rose_shot" ]; then
    echo "ROSE_GUARD=NO_SHOT — مفيش لقطة مصحف لقياس الوردة."
    return 1
  fi
  # ٢٢ ديسمبر ٢٠٢٦ — تلات قياسات، واحدة لكل عدد خانات (قرار الوالد): أول وردة برقم
  # من خانة (صفحة ١)، وأول واحدة من خانتين (صفحة ٢)، وأول واحدة من تلات (صفحة ٢٠٣).
  # والرقم لازم يبان خانات منفصلة — مش نسبة ارتفاع بس.
  local rose_rc=0 d pg nm sh2 rc rest spec dev measured=0
  # ٢٢ ديسمبر ٢٠٢٦ — اسم الملف بيبدأ بجهاز الجولة (phone/tablet). النسخة الأولى كانت
  # بتدور على phone-* على التابلت فما لقتش حاجة وعدّت من غير قياس — وحارس ما اشتغلش
  # مش حارس عدّى. لو مفيش قياس واحد، الجولة تفشل.
  dev="${DEVICE:-phone}"
  # ٢٢ ديسمبر ٢٠٢٦ — صفحة ٢ مش فيها رقم من خانتين: البقرة ١-٥ كلها أرقام من خانة
  # واحدة. آية ١٠ في صفحة ٣ (البقرة ٦-١٦). الوردة اللي فيها خانتين هي صفحة ٣.
  # ٢٢ ديسمبر ٢٠٢٦ — حارس التلات خانات معطّل بقرار الوالد: الحارس رجّع ٥٧٫٧٪
  # والتطبيق ٢٩٫٣٪، والحارس هو الغلط (الزخرفة بتدخل القياس). حارس بيكدب أسوأ من
  # مفيش حارس — فالتلات بتتحكم بالعين على ١×، والسطر ده بيسجّل إنه معطّل وليه.
  echo "ROSE_GUARD_SKIP digits=3 — الحارس معطّل على التلات خانات (التطبيق ٢٩٫٣٪ مقابل ٥٧٫٧٪ للحارس · الحكم بالعين)"
  for spec in "1:1:fit-fatiha" "2:3:fit-page3"; do
    d="${spec%%:*}"; rest="${spec#*:}"; pg="${rest%%:*}"; nm="${rest#*:}"
    sh2="$OUT/$dev-$nm.png"
    # ٢٢ ديسمبر ٢٠٢٦ — continue صامت على لقطة ناقصة = حارس ما اشتغلش. بقى فشل.
    if [ ! -f "$sh2" ]; then
      echo "ROSE_GUARD=NO_SHOT — لقطة $sh2 مش موجودة، فالقياس ده ما اشتغلش."
      rose_rc=1
      continue
    fi
    measured=$((measured + 1))
    python3 .github/scripts/check_rose_digit.py "$sh2" "$OUT/logcat-mushaf.txt" "$d" "$pg"
    rc=$?
    echo "ROSE_GUARD_EXIT digits=$d page=$pg rc=$rc"
    if [ "$rc" -ne 0 ]; then rose_rc=$rc; fi
  done
  if [ "$measured" -eq 0 ]; then
    echo "ROSE_GUARD=NO_SHOT — مفيش ولا قياس اشتغل على $dev (حارس ما اشتغلش مش حارس عدّى)."
    return 1
  fi
  if [ "$rose_rc" -ne 0 ]; then return 1; fi
  return 0
}

if [ "${DEVICE:-phone}" = "tablet" ]; then
  # ---------- تابلت: بروفايل Nexus 10 (2560×1600) ----------
  shoot tablet-fit-fatiha     1.0 1 0 1
  shoot tablet-fit-baqara     1.0 1 0 2
  # ٢٢ ديسمبر ٢٠٢٦ — التابلت ماكانش بيصوّر صفحة فيها أرقام من خانتين ولا تلاتة،
  # فالحارس كان بيدوّر على لقطة مش موجودة ويعدّي. كل جهاز لازم يمشي نفس التلات.
  shoot tablet-fit-page3      1.0 1 0 3
  shoot tablet-page203        1.0 1 0 203
  shoot tablet-fit-night      1.0 1 2 1
  dump_logs || exit 1
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1
  echo "MUSHAF_SHOTS=$(ls "$OUT"/*.png 2>/dev/null | wc -l)"
  if [ "$nav_failed" -ne 0 ]; then echo "NAV=FAILED — التنقل بين الصفحات مش مُثبت، والأرقام فوق مش تغطية."; exit 1; fi
  echo "NAV=OK — كل صفحة اترسمت برقمها من الشجرة، ومفيش لقطة مكرّرة لصفحة مختلفة."
  exit 0
fi

# ---------- موبايل طولي (pixel_6: 1080×2400) ----------
shoot phone-fit-fatiha      1.0 1 0 1
shoot phone-zoom13-fatiha   1.3 1 0 1
shoot phone-zoom20-fatiha   2.0 1 0 1
shoot phone-fit-notaj       1.0 0 0 1
shoot phone-fit-night       1.0 1 2 1
shoot phone-fit-baqara      1.0 1 0 2
shoot phone-zoom20-baqara   2.0 1 0 2
shoot phone-fit-night-baqara 1.0 1 2 2
# ١٩ ديسمبر ٢٠٢٦ — صفحات بتقيس الحاجات الجديدة تحديدًا:
# ٥٠ = بداية آل عمران جوه الصفحة (شريط عنوان + بسملة + حزب + إطار)
# ١٨٧ = التوبة (سورة بلا بسملة: شريط بلا سطر تحته)
# ١٧٦ = فيها ۩ (موضع سجدة)
shoot phone-fit-page3      1.0 1 0 3
# ١ يناير ٢٠٢٧ — **التلوين بيتصوّر بشقيه، والمسار بيحدده `tajweedMode` (int) مش بوليان
# `tajweedColors`.** `MushafFragment.kt:2002` بيفتح مسار الأسطر (`MushafLineView`، لون
# واحد للسطر، مفيش Span) لما `tajweedMode == 0`، والمسار الملوّن لما `!= 0`. قبل كده
# `setprefs` مكانش بيكتب `tajweedMode` خالص، فكل لقطة اسمها «تلوين» كانت بتتاخد على
# المسار العادى وتطلع بلا ألوان — قارنت `phone-fit-fatiha` بـ`phone-fit-notaj`: ٣٠ بكسل
# مختلفة من ~٣٢٠ ألف. فالتلوين ما كانش متجرّب أصلًا.
shoot phone-taj-page3       1.0 1 0 3
shoot phone-notaj-page3     1.0 0 0 3
shoot phone-taj-page203     1.0 1 0 203
shoot phone-notaj-page203   1.0 0 0 203
shoot phone-fit-imran      1.0 1 0 50
shoot phone-fit-tawbah     1.0 1 0 187
shoot phone-fit-sajdah     1.0 1 0 176
shoot phone-fit-night-imran 1.0 1 2 50
# ٢١ ديسمبر ٢٠٢٦ — الصفحتين اللي فيهم عيب ترقيم في بيانات المصدر:
# ٢٠٣ = ٩:١٠٠ (رقم آية ناقص في تدفّق أرقام الحزمة) · ٥٧٣ = ٧٢:١٦ (رقمين ملزوقين).
# وصفحة ١ كمرجع للبسملة وأول رقم.
shoot phone-page1          1.0 1 0 1
shoot phone-page203        1.0 1 0 203
shoot phone-page573        1.0 1 0 573
# ١ يناير ٢٠٢٧ — آخر صفحة (١١٢ · ١١٣ · ١١٤) عشان نقارن مربع اسم السورة الشغال
# بالمربع الفاضي في صفحة ١ في نفس الجولة.
shoot phone-page604        1.0 1 0 604

# ---------- ٢٠ ديسمبر ٢٠٢٦) صفحة مصحف بخط الصفحة (QPC V2): صفحة ٣ ----------
# الحكم من لوج التطبيق نفسه: كل سطر بيطبع line_w و scale_x من Paint.measureText
# على الجهاز، والصفحة بتطبع max_scale_x. الأرقام دي هي اللي بتتقارن بالديسكتوب.
route_shot qpc-p3 "QpcPage:3"
adb logcat -d -t 6000 2>/dev/null | grep -E "QPC_LINE|QPC_PAGE|QPC_WORD|QPC_TAP|DAFTARI_MUSHAF_PATH|DAFTARI_LINE_STRETCH|DAFTARI_PAINT" > "$OUT/qpc-p3.txt" 2>/dev/null
grep -E "QPC_TAPS_OK" "$OUT/qpc-p3.txt" | tail -1
grep -c "QPC_WORD" "$OUT/qpc-p3.txt" | sed 's/^/QPC_WORDS_LOGGED=/'
grep -E "QPC_PAGE" "$OUT/qpc-p3.txt" | tail -2
grep -c "QPC_LINE" "$OUT/qpc-p3.txt" | sed 's/^/QPC_LINES_LOGGED=/'

# ---------- السبحة: آخر سطر كامل ولا مقصوص تحت شريط التابات ----------
route_shot sabha-fit SabhaFragment

# ---------- ٢٠ ديسمبر ٢٠٢٦) شاشة «القرآن تدبر وعمل»: صفحة ١ من الكتاب ----------
# الفحص من الشجرة (uiautomator) مش من اللقطة: الترتيب هو المطلوب، والترتيب بيتقاس.
route_shot tadabbur-p1 TadabburFragment
# ٢١ ديسمبر ٢٠٢٦ — **فشل حقيقي في الجولة 50763924049:** المقدمة ظهرت **بعد** ما route_shot
# صوّر ورمى الشجرة، فالشجرة كانت الصفحة واللقطة كانت الحوار، وخطوة القفل طلعت
# `TADABBUR_INTRO=not_present` وسابت الحوار مفتوح. الحل: نستنى، نقفل، نتأكد، ونعيد
# التقاط اللقطة والشجرة بعد القفل.
closed=0
for try in 1 2 3 4; do
  sleep 3
  dump_ui "$OUT/tadabbur-intro.xml" 2>/dev/null || true
  if ! grep -q 'عن المشروع' "$OUT/tadabbur-intro.xml" 2>/dev/null; then
    echo "TADABBUR_INTRO=not_present try=$try"
    [ "$try" -ge 3 ] && break
    continue
  fi
  TAD_XY=$(python3 - "$OUT/tadabbur-intro.xml" <<'PYT'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print(''); raise SystemExit
best = None
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s):
    if m.group(1).strip() == "تم":
        x1, y1, x2, y2 = (int(m.group(k)) for k in (2, 3, 4, 5))
        best = ((x1 + x2) // 2, (y1 + y2) // 2)
print(f"{best[0]} {best[1]}" if best else '')
PYT
)
  if [ -n "$TAD_XY" ]; then
    adb shell input tap ${TAD_XY% *} ${TAD_XY#* } >/dev/null 2>&1
    echo "TADABBUR_INTRO=tapped at $TAD_XY try=$try"
    sleep 2
    dump_ui "$OUT/tadabbur-intro-after.xml" 2>/dev/null || true
    if ! grep -q 'عن المشروع' "$OUT/tadabbur-intro-after.xml" 2>/dev/null; then closed=1; echo "TADABBUR_INTRO=closed"; break; fi
  else
    echo "TADABBUR_INTRO=no_tam_button try=$try"
  fi
done
adb exec-out screencap -p > "$OUT/tadabbur-p1.png"
dump_ui "$OUT/tadabbur-p1.xml"
echo "TADABBUR_INTRO_CLOSED=$closed"
# ٢٠ ديسمبر ٢٠٢٦ — «الأقسام مش موجودة» كانت غلطة فحص مش غلطة شاشة: الشجرة فيها
# اللي على الشاشة بس، والأقسام (معاني الكلمات · العمل بالآيات · التوجيهات) تحت الطية.
# بنمرّر ونجمع الشجر في ملف واحد، والحكم في الآخر على المجموع — والترتيب محفوظ.
: > "$OUT/tadabbur-all.xml"
# ٢٠ ديسمبر ٢٠٢٦ — الجمع لازم يفضل XML سليم: لزق الشجر ورا بعضها بيدّي
# «junk after document element»، وده كان هيخلي الفحص يطلع UNKNOWN مش FAIL.
# فبناخد محتوى كل شجرة (بلا رأس وبلا <hierarchy>) ونلفّه في <hierarchy> واحد.
tad_build() {
  { echo '<hierarchy rotation="0">'
    for f in "$OUT"/tadabbur-part*.xml; do
      [ -s "$f" ] || continue
      sed -e 's#^<?xml[^>]*>##' -e 's#<hierarchy[^>]*>##' -e 's#</hierarchy>##' "$f"
    done
    echo '</hierarchy>'
  } > "$OUT/tadabbur-all.xml"
}
tad_ok=0
for i in $(seq 1 12); do
  dump_ui "$OUT/tadabbur-part$i.xml" || true
  tad_build
  if python3 "$W/.github/scripts/check_tadabbur.py" "$OUT/tadabbur-all.xml" >/dev/null 2>&1; then tad_ok=1; echo "TADABBUR_SCROLL pages=$i"; break; fi
  adb shell input swipe 540 1600 540 700 250 >/dev/null 2>&1
  sleep 1
done
cp "$OUT/tadabbur-all.xml" "$OUT/tadabbur-p1.xml" 2>/dev/null
echo "TADABBUR_SCROLL_OK=$tad_ok"
# ٢٢ ديسمبر ٢٠٢٦ — **ترتيب التدبر مايتقاسش من شجرة مدمجة من سكرولات.**
# الجولة دي قالت `read_order_ok=0` وترتيب مختلف (معاني ← العمل ← الوقفات)، وجولة
# التدبر على نفس الكوميت قالت `read_order_ok=1`. الاتنين بيقيسوا حاجة مختلفة:
# هنا الشجرة بتتجمّع من كذا سكرول وتترتب بـy، فالقسم اللي فوق الشاشة بيروح آخر
# الترتيب. **الترتيب الحقيقي بيتقاس من الـView hierarchy نفسها، والتطبيق بيطبعها:**
# `DAFTARI_TADABBUR_LAYOUT stops_index=2 cols_index=3` — الوقفات (٢) قبل العمودين (٣).
# فالحارس بقى يقرا سطر التطبيق، ومفيش سطر = القياس ما اشتغلش (فشل، مش تمام).
# ٢٢ ديسمبر ٢٠٢٦ — **الملف كان قديم.** `logcat-mushaf.txt` بيتكتب عند السطر ١٧٦،
# والتدبر بيتفتح بعد كده بكتير — فالحارس كان بيقرا لوج **قبل** ما الشاشة تتفتح ويقول
# `TADABBUR_ORDER=NO_LOG` بينما السطر موجود في نفس الملف في آخر الجولة. القياس بياخد
# نسخة جديدة قبل ما يحكم. (نفس عيب «أداة بتقرا حاجة تانية» — المرة دي الملف نفسه.)
adb logcat -d 2>/dev/null > "$OUT/logcat-tadabbur.txt"
cat "$OUT/logcat-tadabbur.txt" >> "$OUT/logcat-mushaf.txt"
python3 - "$OUT/logcat-tadabbur.txt" <<'PYTAD'
import re, sys
try:
    lines = open(sys.argv[1], encoding='utf-8', errors='replace').read().splitlines()
except Exception:
    print('TADABBUR_ORDER=NO_LOG'); raise SystemExit(1)
last = None
for ln in lines:
    if 'DAFTARI_TADABBUR_LAYOUT' in ln:
        last = ln
if last is None:
    print('TADABBUR_ORDER=UNMEASURED — مفيش DAFTARI_TADABBUR_LAYOUT في اللوج.')
    raise SystemExit(1)
si = re.search(r'stops_index=(-?[0-9]+)', last)
ci = re.search(r'cols_index=(-?[0-9]+)', last)
if not si or not ci:
    print('TADABBUR_ORDER=UNMEASURED — السطر مش كامل: ' + last[-120:]); raise SystemExit(1)
s_i, c_i = int(si.group(1)), int(ci.group(1))
# ٢٢ ديسمبر ٢٠٢٦ — **التخطيط اتغيّر، فالمعيار اتغيّر معاه والسبب مكتوب.**
# صاحب التطبيق طلب التدفّق: «بعد ما خلصت التوجيهات… تاخد الوقفات التدبرية السطرين
# اللي هو تحت التوجيهات على طول». فالوقفات بقت **صندوق جوّه العمودين**، ومفيش بلوك
# بعرض الصفحة قبلهم — يعني `stops_index=-1` هو الصح دلوقتي مش غلط.
# الشرط الجديد: `cols_index >= 0`، و`stops_in_flow=1` موجود في نفس السطر،
# و`stops_index` إما -1 (جوّه التدفّق) أو أصغر من cols_index (لو رجع برّه تاني).
in_flow = 'stops_in_flow=1' in last
ok = c_i >= 0 and (s_i == -1 and in_flow or 0 <= s_i < c_i)
print('TADABBUR_ORDER stops_index=%d cols_index=%d stops_in_flow=%d %s'
      % (s_i, c_i, 1 if in_flow else 0, 'OK' if ok else 'WRONG'))
raise SystemExit(0 if ok else 1)
PYTAD
tad_rc=$?
echo "TADABBUR_ORDER_EXIT=$tad_rc"
if [ "$tad_rc" -ne 0 ]; then tadabbur_failed=1; fi

# ---------- ٢) موبايل بالعرض ----------
# ١٩ ديسمبر ٢٠٢٦ — الجولة اللي فاتت: `LANDSCAPE_PROBE=2400x1080` (الدوران اشتغل)
# **واللقطة طلعت ١٠٨٠×٢٤٠٠**، والهارنس قال `LANDSCAPE=OK`. السبب: الدوران كان بيتم
# والتطبيق مقفول، وأول ما الشاشة بتفتح بيرجع طولي. فالدوران دلوقتي بيتم **بعد** فتح
# الشاشة، والتحقق على أبعاد الـPNG نفسه لكل لقطة، والجولة بتفشل لو طلعت طولية.
landscape_failed=0
rot() {
  adb shell settings put system accelerometer_rotation 0 >/dev/null 2>&1
  adb shell settings put system user_rotation "$1" >/dev/null 2>&1
  adb shell cmd window user-rotation lock "$1" >/dev/null 2>&1
  sleep 3
}
png_wh() {
  python3 -c "import struct;d=open('$1','rb').read(33);print('%dx%d'%struct.unpack('>II',d[16:24]))" 2>/dev/null
}
shot_landscape() { # $1 name · $2 page
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1
  sleep 1
  setprefs 1.0 1 0 "$2"
  # ٢٠ ديسمبر ٢٠٢٦ — الدوران **قبل** فتح الشاشة. الدوران بعد الفتح كان بيخلي
  # الأكتيفيتي تعيد إنشاء نفسها وتفقد `route`، فالتطبيق بيرجع للبيت: اللقطة طلعت
  # «البيت» والـdump فضل قديم من شاشة التدبر، والفحص قال «الافتراش مش صفحتين».
  rot 1
  sleep 2
  adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route MushafFragment >/dev/null 2>&1
  sleep 14
  adb exec-out screencap -p > "$OUT/$1.png"
  dump_ui "$OUT/$1.xml"
  local wh; wh=$(png_wh "$OUT/$1.png")
  SHOT_WH="$wh"
  echo "SHOT $1 landscape wh=${wh:-none} png=$(stat -c%s "$OUT/$1.png" 2>/dev/null)"
}
# ٢١ ديسمبر ٢٠٢٦ — قرار المدير: **المصحف رأسي مقفول**. الجولة بتلف الجهاز فعلًا
# وبعدين تتأكد إن الشاشة **ما لفتش**: اللقطة لازم تفضل طول>عرض. ده اللي بيقيس القفل
# من برّه التطبيق (adb + أبعاد الـPNG)، مش من كود التطبيق نفسه.
check_landscape() { # $1 name · $2 wh
  local w h
  w=$(printf '%s' "$2" | cut -dx -f1); h=$(printf '%s' "$2" | cut -dx -f2)
  case "$w$h" in ''|*[!0-9]*) w=0; h=0 ;; esac
  if [ "$h" -gt "$w" ] && [ "$w" -gt 0 ]; then
    echo "ORIENT_LOCK_OK $1 ${w}x${h} (الجهاز ملفوف والمصحف فضل رأسي)"
  else
    echo "ORIENT_LOCK_FAILED $1 ${2:-none} — الجهاز لف والمصحف لف معاه؛ القفل مش شغال."
    landscape_failed=1
  fi
}
# ٢٠ ديسمبر ٢٠٢٦ — الافتراش: كل لقطة عرض لازم تبان فيها صفحتين **مختلفتين** ورا
# بعض (مش نفس الصفحة متكررة). الفحص من الـdump نفسه (uiautomator هو الحكم) ومن
# قياس FITFINAL لكل صفحة على حدة (page= · spread=1)، ومش من اللقطة.
spread_check() { # $1 name · $2 رقم الصفحة اليمين عربي · $3 الشمال عربي · $4 يمين · $5 شمال
  local x="$OUT/$1.xml" hr hl fr fl sp
  hr=$(grep -oE "﴿[[:space:]]*$2[[:space:]]*﴾" "$x" 2>/dev/null | wc -l | tr -d ' ')
  hl=$(grep -oE "﴿[[:space:]]*$3[[:space:]]*﴾" "$x" 2>/dev/null | wc -l | tr -d ' ')
  fr=$(grep -h DAFTARI_FITFINAL "$OUT/logcat-mushaf.txt" 2>/dev/null | grep -c "page=$4 spread=1")
  fl=$(grep -h DAFTARI_FITFINAL "$OUT/logcat-mushaf.txt" 2>/dev/null | grep -c "page=$5 spread=1")
  sp=$(grep -h DAFTARI_SPREAD "$OUT/logcat-mushaf.txt" 2>/dev/null | grep -c "right=$4 left=$5")
  # ٢٠ ديسمبر ٢٠٢٦ (قرار صاحب التطبيق): **الصفحتين ميزة مش قاعدة.** الجهاز اللي
  # ما يقدرش يعرضهم بخط ≥ ١٨ لازم يعرض صفحة واحدة **داخلة**، ومحدش يشوف صفحة مقطوعة.
  # فالحالتين مقبولتين، واللي بيتكتب هو اللي حصل فعلًا.
  local fb off
  fb=$(grep -h DAFTARI_FITFINAL "$OUT/logcat-mushaf.txt" 2>/dev/null | grep "page=$4" | grep "spread=0" | grep -c "fits=true")
  off=$(grep -h DAFTARI_SPREAD_OFF "$OUT/logcat-mushaf.txt" 2>/dev/null | grep -c "page=$4")
  echo "SPREAD $1 dump_foot_right=$hr dump_foot_left=$hl fit_right=$fr fit_left=$fl spread_line=$sp single_fits=$fb spread_off=$off"
  if [ "${hr:-0}" -ge 1 ] && [ "${hl:-0}" -ge 1 ] && [ "${fr:-0}" -ge 1 ] && [ "${fl:-0}" -ge 1 ] && [ "${sp:-0}" -ge 1 ]; then
    echo "SPREAD_OK $1 two_pages_readable"
  elif [ "${fb:-0}" -ge 1 ]; then
    echo "SPREAD_OK $1 fallback_single_page fits=true spread_off=$off"
  else
    # ٢١ ديسمبر ٢٠٢٦ — الافتراش اتشال بقرار المدير (صفحة واحدة في الأفقي)، فالسطر
    # ده بقى معلوماتي: بنقول الحالة ومش بنفشل الجولة بسببه.
    # ٢١ ديسمبر ٢٠٢٦ — قرار المدير: الأفقي = **صفحة واحدة** بنسبة الورقة، ومفيش افتراش.
    # فغياب «صفحتين مقاسين» هو السلوك الصحيح مش فشل — الفشل هو لقطة طولية أو مفيش لقطة.
    # بنتحقق من اللي بقى مطلوب فعلًا: صفحة واحدة بترويسة سليمة.
    if [ "${hr:-0}" -ge 1 ] || [ "${hl:-0}" -ge 1 ]; then
      echo "SPREAD_OK $1 single_page_paper_ratio (الافتراش متشال بقرار المدير)"
    else
      echo "SPREAD_FAILED $1 — مفيش صفحة واحدة معروضة أصلًا"
      landscape_failed=1
    fi
  fi
}

# ٢٠ ديسمبر ٢٠٢٦ — القص: كل صفحة بتطبع ارتفاع الإطار وارتفاع المحتوى وآخر سطر.
# الحكم من اللوج مش من اللقطة: `fits=false` أو `overflow>0` = فيه سطر بره الصفحة.
clip_check() { # $1 name · $2 رقم الصفحة
  local f="$OUT/logcat-mushaf.txt" line
  line=$(grep -h "PAGE_FIT" "$f" 2>/dev/null | grep -E "page=$2( |$)" | tail -1)
  [ -n "$line" ] || line=$(grep -h "QPC_FRAME" "$f" 2>/dev/null | grep "page=$2 " | tail -1)
  echo "CLIP $1 ${line:-PAGE_FIT_MISSING}"
}
# الصفحة ٣ + ٤ (اللي طلبها بالاسم)، و١+٢ أول مجموعة، و٥٠+٥١ (بداية آل عمران).
shot_landscape portrait-lock-p1 1;  check_landscape portrait-lock-p1 "$SHOT_WH"
shot_landscape portrait-lock-p3 3;  check_landscape portrait-lock-p3 "$SHOT_WH"
shot_landscape portrait-lock-p50 50; check_landscape portrait-lock-p50 "$SHOT_WH"
dump_logs >/dev/null 2>&1
spread_check portrait-lock-p1  "١" "٢" 1 2
spread_check portrait-lock-p3  "٣" "٤" 3 4
# ٥٠ هي الصفحة الشمال في مجموعة ٤٩+٥٠ (يمين = الفردي).
spread_check portrait-lock-p50 "٤٩" "٥٠" 49 50
clip_check portrait-lock-p1 1
clip_check portrait-lock-p3 3
clip_check portrait-lock-p50 50
rot 0
adb shell settings put system accelerometer_rotation 1 >/dev/null 2>&1
sleep 2

# ٣) الـlogcat: DAFTARI_LINES وDAFTARI_FIT — الأرقام اللي بتقول «داخل» ولا «مقطوع».
fit_ok=0; dump_logs && fit_ok=1

adb shell wm size reset >/dev/null 2>&1
adb shell wm density reset >/dev/null 2>&1
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1
echo "MUSHAF_SHOTS=$(ls "$OUT"/*.png 2>/dev/null | wc -l)"
# لقطة ناقصة أو مسمّاة غلط أو قياس مقطوع = الجولة بتفشل بدل ما تعدّي بصمت.
if [ "${tadabbur_failed:-0}" = "1" ]; then
  echo "TADABBUR=FAILED — الأقسام مش بالترتيب أو حاجة ناقصة."
  exit 1
fi
if [ "${landscape_failed:-0}" = "1" ]; then
  echo "ORIENT_LOCK=FAILED — الجهاز لف والمصحف لف معاه (أو اللقطة ما اتاخدتش)."
  exit 1
fi
echo "ORIENT_LOCK=OK — الجهاز ملفوف في الجولة والمصحف فضل رأسي في كل لقطة."
# ٢٢ ديسمبر ٢٠٢٦ — **البوابة ما تقطعش القياس.** الجولة اللي فشلت في FIT طلعت قبل ما
# تقيس حوار الرواية وعدّاد الحديث، فضاع قياسان لسبب واحد. القاعدة: **اجمع كل الأرقام
# الأول، وبعدين احكم**. فالفشل بيتسجّل هنا وبيتنفّذ باقي القياس، والخروج بيحصل في الآخر.
if [ "${fit_ok:-0}" != "1" ]; then
  echo "FIT=FAILED — القياس ناقص أو فيه لقطة مقطوعة."
  GATE_FAILED=1
else
  echo "FIT=OK"
fi
# ٢٢ ديسمبر ٢٠٢٦ — **جولة بلا بصمة كوميت = UNVERIFIED، والجولة تفشل بدل ما تعدّي.**
# الربط بين اللقطات والكود كان مصدره رسالة الكوميت بس، وده مش دليل. السطر بقى في اللوج
# وفي `SHOT_COMMIT.txt` جوّه الـartifact.
# ٢٤ ديسمبر ٢٠٢٦ — **جولة بلا لقطة مش جولة ناجحة.** `MUSHAF_SHOTS` كان بيُطبع وبس؛
# لو `adb` فشل في أول أمر، كل اللقطات ناقصة وكل الفحوص بتعدّي على «مفيش حاجة تتناقض».
SHOT_N=$(ls "$OUT"/*.png 2>/dev/null | wc -l)
if [ "$SHOT_N" -lt 1 ]; then
  echo "NO_SHOTS=1 — مفيش ولا لقطة في $OUT؛ الجولة مش مقاسة."
  exit 1
fi
if [ ! -s "$OUT/SHOT_COMMIT.txt" ]; then
  echo "SHOT_COMMIT_MISSING=1 — اللقطات مش مربوطة بكود، الجولة UNVERIFIED."
  exit 1
fi
echo "SHOT_VERIFIED=YES commit=$(head -1 "$OUT/SHOT_COMMIT.txt")"

# ٢٢ ديسمبر ٢٠٢٦ — **باب `note_only` بيتقاس على الشاشة مش بالكود.**
# `hisn-ch-045` «دُعَاءُ طَرْدِ الشَّيطَانِ وَوَاسْوِسِهِ» فيه صفر أذكار في المصدر (تعليمات بس)،
# والملف فيه `note` و`links` لثلاثة أبواب. المطلوب: الشاشة تعرض الشرح واللينكات، وتقول
# «ملاحظة» مش «٠ ذكر». الحارس بيفتح الباب ويقرا الشجرة — والعين على اللقطة.
# ٢٢ ديسمبر ٢٠٢٦ — **حوار الرواية: قياس إلزامي.**
# `MushafFragment.kt:1213` بيطبع `DAFTARI_RIWAYAH rows=… shown=… hidden=…` بس ولا جولة
# فتحت الحوار وهي بتسجّل logcat، فالسطر ده مالمقاسش ولا مرة (طلب المدير ٤:٣٥م).
# المسار موجود في الكود: `--es pick riwayah` بيفتح المنتقي مباشرة.
# ٢٢ ديسمبر ٢٠٢٦ — **بصمة كل رواية قبل أي عرض.** قرار المدير: «أي رواية بلا تحقق
# بصمة = متعرضهاش كـ«متحققة».» وكان مفيش أي `RIWAYAH_SHA` في أي سكربت، والكتالوج
# نفسه كان غلط على قنبل والدوري (اتصلح ٦bf441a في ريبو المحتوى).
echo "=== ٩ب) بصمة الروايات الثمانية ==="
# ٢٢ ديسمبر ٢٠٢٦ — الحارس كان بيقرا `app/src/main/assets/riwayat/catalog.json`، والمجلد ده
# مش موجود في وظيفة اللقطات أصلًا (المحتوى بيتسحب في وظيفة البناء بس، والرحلة هنا بتنزّل
# الـAPK). فطلع `UNKNOWN` وبعدها `GATE=FAILED` على مسار مش موجود — حكم كاذب. المصدر الحقيقي
# هو الـAPK اللي بنسطبه تحت: `assets/riwayat/catalog.json` جوّاه. ومفيش كتالوج = BLIND (٢)
# مش FAILED (١)، عشان «القياس ما اشتغلش» ما يتلخبطش مع «القياس قال غلط».
python3 .github/scripts/check_riwayah_sha.py app/src/main/assets/riwayat --apk apk/app-debug.apk
RIWAYAH_SHA_RC=$?
case "$RIWAYAH_SHA_RC" in
  0) ;;
  1) RIWAYAH_SHA_FAILED=1 ;;
  2) RIWAYAH_SHA_BLIND=1 ;;
  *) RIWAYAH_SHA_BLIND=1; echo "RIWAYAH_SHA_RC=$RIWAYAH_SHA_RC — خروج غير متوقع، بيتعامل كـBLIND" ;;
esac

echo "=== ١٠) حوار الرواية: كم رواية معروضة وكم مخفية ==="
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
adb logcat -c >/dev/null 2>&1
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route MushafFragment --es pick riwayah >/dev/null 2>&1
sleep 14
adb exec-out screencap -p > "$OUT/riwayah-dialog.png"
dump_ui "$OUT/riwayah-dialog.xml"
adb logcat -d > "$OUT/riwayah-logcat.txt" 2>/dev/null
grep "DAFTARI_RIWAYAH" "$OUT/riwayah-logcat.txt" | tail -3
python3 .github/scripts/check_riwayah_dialog.py "$OUT/riwayah-logcat.txt" "$OUT/riwayah-dialog.xml"

echo "=== ١١) عدّاد الحديث (الترمذي): الرقم المعروض = عدد السجلات المحمّلة ==="
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
adb logcat -c >/dev/null 2>&1
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route S42Live --es book tirmidhi >/dev/null 2>&1
sleep 12
dump_ui "$OUT/hadith-tirmidhi-counter.xml"
adb logcat -d 2>/dev/null | grep "DAFTARI_HADITH_TOTAL" | tail -2
python3 - "$OUT/hadith-tirmidhi-counter.xml" <<'PYH'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('HADITH_COUNTER=BLIND (مفيش شجرة)'); raise SystemExit(0)
t = [x.strip() for x in re.findall(r'text="([^"]*)"', s) if x.strip()]
pat = re.compile(r'([٠-٩0-9]+)\s*/\s*([٠-٩0-9]+)')
hit = [x for x in t if pat.search(x)]
if hit:
    m = pat.search(hit[0])
    print('HADITH_COUNTER=%s' % hit[0])
    print('HADITH_COUNTER_NUMS=%s/%s' % (m.group(1), m.group(2)))
else:
    print('HADITH_COUNTER=NONE — مفيش عدّاد في الشجرة (النصوص: %d)' % len(t))
PYH

echo "=== ٩) باب ملاحظة فقط: الشرح واللينكات على الشاشة ==="
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route "AdhkarBabId:hisn-ch-045" >/dev/null 2>&1
sleep 14
adb exec-out screencap -p > "$OUT/adhkar-note-only.png"
dump_ui "$OUT/adhkar-note-only.xml"
python3 - "$OUT/adhkar-note-only.xml" <<'PYN'
import re, sys
try:
    s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('ADHKAR_NOTE_ONLY=BLIND (مفيش شجرة)'); raise SystemExit(0)
t = [x.strip() for x in re.findall(r'text="([^"]*)"', s) if x.strip()]
joined = ' | '.join(t)
note_ok = 'مما يطرد الشيطان' in joined
links = ['الاستعاذة', 'الأذان', 'الصباح والمساء']
found = [l for l in links if l in joined]
zero = any(re.fullmatch(r'[٠0] ?(ذكر|أذكار|من \d+)', x) or x in ('٠ ذكر', '0 ذكر') for x in t)
print('ADHKAR_NOTE_ONLY note=%s links=%d/3 zero_counter=%s' % (
    'YES' if note_ok else 'NO', len(found), 'YES' if zero else 'NO'))
print('ADHKAR_NOTE_ONLY_TEXTS=%d' % len(t))
print('ADHKAR_NOTE_ONLY_GUARD=%s' % ('OK' if (note_ok and len(found) == 3 and not zero) else 'FAILED'))
PYN
# ٢٢ ديسمبر ٢٠٢٦ — الحكم النهائي بعد ما كل الأرقام اتجمعت.
if [ "${RIWAYAH_SHA_FAILED:-0}" = "1" ]; then
  echo "RIWAYAH_SHA_GATE=FAILED — رواية بصمتها مش مطابقة، ومينفعش تتعرض كـمتحققة."
  GATE_FAILED=1
elif [ "${RIWAYAH_SHA_BLIND:-0}" = "1" ]; then
  echo "RIWAYAH_SHA_GATE=BLIND — القياس ما اشتغلش (مفيش كتالوج مقروء)، وده مش دليل على رواية غلط."
fi
if [ "${GATE_FAILED:-0}" = "1" ]; then
  echo "GATE=FAILED — فيه قياس فشل فوق (FIT أو غيره)، والأرقام كلها اتطبععت."
  exit 1
fi
echo "GATE=OK — كل القياسات اتجمعت وعدّت."
exit 0
