#!/usr/bin/env bash
# ٢٦ ديسمبر ٢٠٢٦ — بوابة القبول على الجهاز، بالرقم مش بالصورة.
# السبب: المستخدم عنده نسخة بتقع، والكلام كان «الذروة نزلت من ٥٠–٧٠ ميجا لسجل واحد».
# الكلام مش قياس. السكربت ده بيقيس الحاجات اللي بتثبت أو تنفي:
#   ١) ٥ فتحات متتالية: TOTAL PSS لكل واحدة + العملية عايشة (مفيش قفل)
#   ٢) المكتبة أول مرة: PSS بعد بناء الفهرس + سطر LIBRARY_BOOT build_ms
#   ٣) عدد السجلات في library.db + صفوف الفهرس library-fts.db (ملفات القاعدة نفسها)
#   ٤) قفل وفتح تاني: LIBRARY_BOOT prebuilt_ms (يعني الفهرس **مش** بيتبني من الأول)
#   ٥) بحث واحد: عدد النتايج من نص الشاشة (مش من القاعدة)
# الحكم في الآخر على شكل أسطر GATE_*. أي رقم مش مقيس بيطلع UNMEASURED، مش صفر.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/lib-gate"; mkdir -p "$OUT"
R="$OUT/gate.txt"; : > "$R"
PKG=com.daftari.app27
MAX_PSS_KB=$((150 * 1024))
log() { echo "$*" | tee -a "$R"; }

adb wait-for-device
adb shell settings put global window_animation_scale 0 >/dev/null 2>&1
adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1
adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1
adb shell wm size 1080x2340 >/dev/null 2>&1
adb shell wm density 440 >/dev/null 2>&1

log "REF=${GATE_REF:-unknown}"
log "DEVICE=$(adb shell getprop ro.product.model </dev/null 2>/dev/null | tr -d '\r')"
log "ANDROID=$(adb shell getprop ro.build.version.release </dev/null 2>/dev/null | tr -d '\r')"
adb install -r -g apk/app-debug.apk >"$OUT/install.txt" 2>&1
log "INSTALL_EXIT=$? $(tail -1 "$OUT/install.txt")"

pss() { adb shell dumpsys meminfo "$PKG" </dev/null 2>/dev/null | tr -d '\r' | awk '/TOTAL PSS:/{print $3}'; }
alive() { adb shell pidof "$PKG" </dev/null 2>/dev/null | tr -d '\r '; }
boot() { adb shell "am start -n $PKG/.MainActivity --es route '$1'" >/dev/null 2>&1; }

adb logcat -c >/dev/null 2>&1
adb shell am force-stop "$PKG" >/dev/null 2>&1; sleep 2

# ---------- ١) خمس فتحات متتالية ----------
fails=0; measured=0; pss_list=""
for i in 1 2 3 4 5; do
  adb shell am force-stop "$PKG" >/dev/null 2>&1
  sleep 2
  adb shell am start -n "$PKG/com.daftari.app.MainActivity" >/dev/null 2>&1
  sleep 12
  p=$(pss); pid=$(alive)
  if [ -z "$p" ]; then
    log "LAUNCH $i pss=UNMEASURED pid=${pid:-DEAD}"
    fails=$((fails+1))
  else
    measured=$((measured+1)); pss_list="$pss_list $p"
    mb=$((p / 1024))
    state=OK; [ "$p" -ge "$MAX_PSS_KB" ] && { state=HIGH; fails=$((fails+1)); }
    [ -z "$pid" ] && { state=DEAD; fails=$((fails+1)); }
    log "LAUNCH $i pss_kb=$p pss_mb=$mb pid=${pid:-DEAD} $state"
  fi
done
if [ "$measured" = 5 ] && [ "$fails" = 0 ]; then log "GATE_LAUNCHES=PASS 5/5 under $((MAX_PSS_KB/1024))MB, no crash"
elif [ "$measured" != 5 ]; then log "GATE_LAUNCHES=UNMEASURED measured=$measured/5"
else log "GATE_LAUNCHES=FAIL fails=$fails pss_kb_list=[$pss_list ]"; fi

# ---------- ٢) المكتبة أول مرة: بناء الفهرس ----------
adb logcat -c >/dev/null 2>&1
boot LibraryFragment
# ٢٦ ديسمبر ٢٠٢٦ — **انتظار الإشارة مش رقم ثابت.** الرن 51949919263 قال
# `DB records=UNMEASURED` و`LIBRARY_BOOT` مفيهوش سطر: السكربت كان بيستنى ٤٥ ثانية
# وبعدها `force-stop` عشان يسحب القاعدة — فالبناء على الإيموليتور (أبطأ من الجهاز)
# كان بيتقتل في نصه، والقاعدة ما كانتش بتتخلق. ده مش عيب في التطبيق، ده عيب في القياس:
# الأداة قالت «مش مقيس» صح، بس السبب كان التوقيت.
BUILD_WAIT=0
for i in $(seq 1 48); do
  sleep 5; BUILD_WAIT=$((BUILD_WAIT + 5))
  if adb logcat -d -s LIBRARY_BOOT:I </dev/null 2>/dev/null | grep -qE "build_ms=|prebuilt_ms="; then break; fi
done
log "INDEX_WAIT_S=$BUILD_WAIT"
p1=$(pss); log "LIB_FIRST pss_kb=${p1:-UNMEASURED} pss_mb=$( [ -n "$p1" ] && echo $((p1/1024)) || echo UNMEASURED )"
adb logcat -d -s LIBRARY_BOOT:I </dev/null 2>/dev/null | tr -d '\r' > "$OUT/boot-first.txt"
grep -o "build_ms=[0-9]*" "$OUT/boot-first.txt" | tail -1 | sed 's/^/LIBRARY_BOOT_FIRST /' | tee -a "$R"
grep -o "prebuilt_ms=[0-9]*" "$OUT/boot-first.txt" | tail -1 | sed 's/^/LIBRARY_BOOT_FIRST /' | tee -a "$R"

# ---------- ٣) عدّ السجلات من ملفات القاعدة ----------
adb shell am force-stop "$PKG" >/dev/null 2>&1; sleep 3
pull_db() { # $1 = tag
  local f
  for f in library.db library.db-wal library.db-shm library-fts.db library-fts.db-wal library-fts.db-shm; do
    adb shell "run-as $PKG cat databases/$f" </dev/null > "$OUT/$1-$f" 2>/dev/null
    [ -s "$OUT/$1-$f" ] || rm -f "$OUT/$1-$f"
  done
}
count_db() { # $1 = db file, $2 = sql
  python3 - "$1" "$2" <<'PY'
import sqlite3, sys
try:
    c = sqlite3.connect(sys.argv[1])
    print(c.execute(sys.argv[2]).fetchone()[0])
except Exception as e:
    print("UNMEASURED:" + str(e).splitlines()[0][:80])
PY
}
pull_db after
rec=$(count_db "$OUT/after-library.db" "select count(*) from records")
fts=$(count_db "$OUT/after-library-fts.db" "select count(*) from search")
log "DB records=$rec"
log "DB fts_rows=$fts"
log "DB files=$(ls -l "$OUT"/after-library*.db 2>/dev/null | awk '{printf "%s:%s ", $9, $5}')"

# ---------- ٤) قفل وفتح تاني: الفهرس مش بيتبني من الأول ----------
adb logcat -c >/dev/null 2>&1
adb shell am start -n "$PKG/com.daftari.app.MainActivity" >/dev/null 2>&1
sleep 15
boot LibraryFragment
sleep 20
p2=$(pss); log "LIB_SECOND pss_kb=${p2:-UNMEASURED} pss_mb=$( [ -n "$p2" ] && echo $((p2/1024)) || echo UNMEASURED )"
adb logcat -d -s LIBRARY_BOOT:I </dev/null 2>/dev/null | tr -d '\r' > "$OUT/boot-second.txt"
pre=$(grep -o "prebuilt_ms=[0-9]*" "$OUT/boot-second.txt" | tail -1)
reb=$(grep -o "build_ms=[0-9]*" "$OUT/boot-second.txt" | tail -1)
log "LIBRARY_BOOT_SECOND ${pre:-prebuilt_ms=UNMEASURED}"
if [ -n "$pre" ] && [ -z "$reb" ]; then log "GATE_NO_REBUILD=PASS $pre"
elif [ -z "$pre" ] && [ -z "$reb" ]; then log "GATE_NO_REBUILD=UNMEASURED (مفيش سطر LIBRARY_BOOT خالص)"
else log "GATE_NO_REBUILD=FAIL ${reb:-build_ms=MISSING} ${pre:-}"; fi

# ---------- ٥) بحث واحد: العدد من نص الشاشة ----------
adb shell am force-stop "$PKG" >/dev/null 2>&1; sleep 2
adb shell am start -n "$PKG/com.daftari.app.MainActivity" --es screen_debug com.daftari.app.library.SearchAllScreen \
  --es search_q 'أسد' --ez no_tick true >/dev/null 2>&1
sleep 12
adb shell uiautomator dump /sdcard/gate.xml </dev/null >/dev/null 2>&1
adb pull /sdcard/gate.xml "$OUT/search.xml" >/dev/null 2>&1
hits=$(python3 - "$OUT/search.xml" <<'PY'
import re, sys
try:
    x = open(sys.argv[1], encoding='utf-8', errors='replace').read()
except Exception:
    print('UNMEASURED'); raise SystemExit
m = re.search(r'النتائج:\s*([0-9]+)', x)
if m: print(m.group(1)); raise SystemExit
if 'أكثر من 100 نتيجة' in x: print('>100'); raise SystemExit
if 'لا توجد نتائج' in x: print('0'); raise SystemExit
if 'البحث مش جاهز' in x: print('NOT_READY'); raise SystemExit
print('UNMEASURED')
PY
)
log "SEARCH q=أسد hits=$hits"
if [ "$hits" = "UNMEASURED" ] || [ "$hits" = "NOT_READY" ]; then log "GATE_SEARCH=UNMEASURED hits=$hits"
elif [ "$hits" = "0" ]; then log "GATE_SEARCH=FAIL صفر نتيجة"
else log "GATE_SEARCH=PASS hits=$hits"; fi

log "GATE_DONE"
adb shell am force-stop "$PKG" >/dev/null 2>&1
exit 0
