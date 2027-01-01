#!/usr/bin/env bash
# ٢٠ ديسمبر ٢٠٢٦ — قياس ذاكرة شاشة المكتبة من الإيموليتور، قبل/بعد.
# الرقم اللي بيتطلب مش «كود اتظبط»: TOTAL PSS + Java Heap + Native Heap بالميجا،
# مقاسين من `dumpsys meminfo` على جهاز حقيقي (إيموليتور)، ومكتوبين في تقرير.
# السبب اللي بنقيسه: `LibraryBoot` كان بيقرا نص كل كتاب في الـheap قبل بناء الفهرس،
# والقياس القديم (جولة ٦) طلع +161,878KB على شاشة المكتبة.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/lib-mem"; mkdir -p "$OUT"
PKG=com.daftari.app27
REPORT="$OUT/lib-mem.txt"
: > "$REPORT"

log() { echo "$*" | tee -a "$REPORT"; }

adb shell settings put global window_animation_scale 0 >/dev/null 2>&1
adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1
adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1

log "DEVICE=$(adb shell getprop ro.product.model 2>/dev/null | tr -d '\r')"
log "RAM_MB=$(adb shell cat /proc/meminfo </dev/null 2>/dev/null | awk '/MemTotal/{printf "%d", $2/1024}')"
adb install -r apk/app-debug.apk >/dev/null 2>&1
log "INSTALL_EXIT=$?"

# رقم واحد لكل حالة: App Summary (Java/Native/TOTAL) + TOTAL PSS.
# العمود التالت في سطور App Summary هو Pss(KB).
mem() { # $1 = tag
  adb shell dumpsys meminfo "$PKG" </dev/null 2>/dev/null | tr -d '\r' > "$OUT/mem-$1.txt"
  awk -v tag="$1" '
    /Java Heap:/   {java=$3}
    /Native Heap:/ {native=$3}
    /^ *TOTAL:/    {total=$2}
    /TOTAL PSS:/   {pss=$3}
    END {
      if (pss == "") { printf "MEM %s UNMEASURED\n", tag; exit }
      printf "MEM %s total_pss_kb=%s total_mb=%d java_mb=%d native_mb=%d\n", tag, pss, pss/1024, java/1024, native/1024
    }' "$OUT/mem-$1.txt" | tee -a "$REPORT"
}

alive() { # $1 = tag
  local p
  p=$(adb shell pidof "$PKG" </dev/null 2>/dev/null | tr -d '\r ')
  log "PID_$1=${p:-DEAD}"
}

open_route() { # $1 = route
  # ٢٠ ديسمبر ٢٠٢٦: أسماء الأبواب فيها فراغات وتشكيل، و`adb shell` بيبعت الأمر كنص واحد
  # للشل على الجهاز — فالتنصيص لازم **جوه** الأمر، وإلا الاسم بيتقطّع والمسار ما يوصلش.
  adb shell am force-stop "$PKG" >/dev/null 2>&1
  sleep 2
  adb shell "am start -n $PKG/.MainActivity --es route '$1'" >/dev/null 2>&1
}

# ---------- ١) البيت: خط الأساس ----------
adb shell am force-stop "$PKG" >/dev/null 2>&1
sleep 2
adb shell am start -n "$PKG/com.daftari.app.MainActivity" >/dev/null 2>&1
sleep 12
mem home
alive home

# ---------- ٢) المكتبة أول مرة: بناء الفهرس ----------
# ٤٥ ثانية: بناء ٦٦ ألف سجل على إيموليتور بطيء. القياس بعد ما الشاشة تستقر.
open_route LibraryFragment
sleep 45
mem library_first
alive library_first
adb shell uiautomator dump /sdcard/lib.xml </dev/null >/dev/null 2>&1
adb pull /sdcard/lib.xml "$OUT/library_first.xml" >/dev/null 2>&1
if [ -f "$OUT/library_first.xml" ]; then
  # «صحيح البخاري» صف في مركز المكتبة: وجوده = الشاشة فتحت وبتعرض، مش شاشة خطأ.
  if grep -q "صحيح البخاري" "$OUT/library_first.xml"; then
    log "LIB_SCREEN=OK"
  else
    log "LIB_SCREEN=UNKNOWN — الشجرة مفيهاش صف معروف"
  fi
else
  log "LIB_SCREEN=UNKNOWN — مفيش dump"
fi

# ---------- ٣) رجوع للبيت ----------
adb shell input keyevent KEYCODE_BACK >/dev/null 2>&1
sleep 4
mem home_after
alive home_after

# ---------- ٤) المكتبة تاني: الفهرس مبني ----------
open_route LibraryFragment
sleep 20
mem library_second
alive library_second

# ---------- ٤.٥) سطر الحكم: الخلاف لازم يظهر كله (٢٠ ديسمبر ٢٠٢٦) ----------
# الحكم على الذكر معلومة دينية، والحكم الواحد على بند فيه خلاف = اختيار نيابة عن المستخدم.
# القاضي هنا dump الشجرة (uiautomator) مش صورة: الصورة بتوري الشكل، والـdump بيوري النص.
# المتوقع هو السطر كامل بترتيبه زي ما وصل من المدقق، وقائل كل حكم جنبه.
grade_check() { # $1 = معرّف الباب (ch-132) · $2 = السطر المتوقع · $3 = اسم ملف الـdump
  # ٢٠ ديسمبر ٢٠٢٦ — بالمعرّف مش بالاسم: الاسم العربي بالتشكيل بيتقطّع في `adb shell`،
  # والرن اللي فات فتح «أول باب» أو «القسم مش موجود» بدل الباب المطلوب، فالفحص قال MISS
  # وهو بيقيس شاشة تانية.
  open_route "AdhkarBabId:$1"
  sleep 12
  local i hit=0
  for i in $(seq 1 30); do
    adb shell uiautomator dump /sdcard/g.xml </dev/null >/dev/null 2>&1
    adb pull /sdcard/g.xml "$OUT/$3.xml" >/dev/null 2>&1
    if grep -qF "$2" "$OUT/$3.xml" 2>/dev/null; then hit=1; break; fi
    adb shell input swipe 540 1700 540 600 250 </dev/null >/dev/null 2>&1
    sleep 1
  done
  if [ "$hit" = 1 ]; then log "GRADE_LINE ok $3 :: $2"
  else log "GRADE_LINE MISS $3 :: $2 (دورنا ٣٠ تمريرة على الشجرة)"; fi
  HIT=$hit
}

grade_check "ch-132" "ضعيف — دار السلام · حسن — الألباني · لم يصح — ابن العربي" grade209; g209=$HIT
grade_check "ch-058" "ضعيف — دار السلام · صحيح — الألباني" grade152; g152=$HIT
grade_check "ch-014" "ضعيف — دار السلام · صحيح — الألباني · أخرجه في صحيحه — ابن حبان" grade008; g008=$HIT
found=$(( ${g209:-0} + ${g152:-0} + ${g008:-0} ))
log "GRADES_FOUND=$found/3"
[ "$found" = 3 ] && log "GRADES=PASS" || log "GRADES=FAIL — سطر حكم مش زي ما وصل"

# ---------- ٥) الفروق ----------
first=$(awk '/^MEM library_first /{for(i=1;i<=NF;i++) if($i ~ /^total_pss_kb=/){sub("total_pss_kb=","",$i); print $i}}' "$REPORT")
base=$(awk  '/^MEM home /{for(i=1;i<=NF;i++) if($i ~ /^total_pss_kb=/){sub("total_pss_kb=","",$i); print $i}}' "$REPORT")
if [ -n "$first" ] && [ -n "$base" ]; then
  log "DELTA library_first_minus_home_kb=$((first - base)) delta_mb=$(( (first - base) / 1024 ))"
else
  log "DELTA=UNMEASURED"
fi

dead=$(grep -c "PID_.*=DEAD" "$REPORT")
log "CRASHES_DURING_RUN=$dead"
[ "$dead" = "0" ] && log "LIB_MEM=PASS" || log "LIB_MEM=FAIL — العملية وقعت"
adb shell am force-stop "$PKG" >/dev/null 2>&1
exit 0
