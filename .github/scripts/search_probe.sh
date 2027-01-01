#!/usr/bin/env bash
# قياس البحث على الجهاز — «الصلاة = الصلاه» و«شيء = شئ»، والأرقام من الشاشة.
#
# ٢٥ ديسمبر ٢٠٢٦ — السبب: `adb shell input text` **مش بيكتب عربي**، فقياس البحث من
# غير تمرير الاستعلام كان مستحيل. `MainActivity` بتقبل `--es search_q` (DEBUG بس)
# وبتحطّه في arguments شاشة البحث، فالشاشة بتعمل البحث لوحدها عند الفتح.
#
# المخرج: سطر `SEARCH q=<كلمة> count=<رقم>` لكل استعلام + `SEARCH_VERDICT` بالحكم.
# الأرقام بتتقري من شجرة `uiautomator` (نص الشاشة)، **مش** من قاعدة الفهرس.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/probe"; mkdir -p "$OUT"; : > "$OUT/VERDICT.txt"
TAG="${TAG:-search}"
# الفاصل `|` مش مسافة: الاستعلامات فيها مسافات محتملة.
QUERIES="${QUERIES:-الصلاة|الصلاه|شيء|شئ}"

dump_ui() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
  local try
  for try in 1 2 3; do
    adb shell uiautomator dump /sdcard/ui.xml >>"$OUT/dump-errors.txt" 2>&1
    adb pull /sdcard/ui.xml "$1" >>"$OUT/dump-errors.txt" 2>&1
    [ -s "$1" ] && return 0
    sleep 2
  done
  return 1
}

adb wait-for-device
adb shell settings put global window_animation_scale 0 >/dev/null 2>&1
adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1
adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1
adb install -r -g apk/app-debug.apk 2>&1 | tail -2
adb shell wm size 1080x2340 >/dev/null 2>&1
adb shell wm density 440 >/dev/null 2>&1
echo "SIZE=$(adb shell wm size | tr -d '\r')"

i=0
declare -a KEYS COUNTS
IFS='|' read -ra QS <<< "$QUERIES"
for q in "${QS[@]}"; do
  [ -z "$q" ] && continue
  i=$((i+1))
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
  adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity \
    --es screen_debug com.daftari.app.library.SearchAllScreen \
    --es search_q "$q" --ez no_tick true >/dev/null 2>&1
  echo "SEARCH_SENT q=$q"
  sleep 10
  dump_ui "$OUT/$TAG-$i.xml"
  # العدّاد من نص الشاشة: «النتائج: N» أو «أكثر من 100 نتيجة».
  line=$(python3 - "$OUT/$TAG-$i.xml" <<'PY'
import re,sys
try:
    x=open(sys.argv[1],encoding='utf-8',errors='replace').read()
except Exception:
    print('MISSING'); raise SystemExit
m=re.search(r'النتائج:\s*([0-9]+)',x)
if m: print(m.group(1)); raise SystemExit
if 'أكثر من 100 نتيجة' in x: print('>100'); raise SystemExit
if 'لا توجد نتائج' in x: print('0'); raise SystemExit
if 'البحث مش جاهز' in x: print('ERROR'); raise SystemExit
print('UNREAD')
PY
)
  echo "SEARCH q=$q count=$line" | tee -a "$OUT/VERDICT.txt"
  KEYS+=("$q"); COUNTS+=("$line")
done

# الحكم: الصلاة > ٠ · الصلاة = الصلاه · شيء = شئ
python3 - "${KEYS[@]}" -- "${COUNTS[@]}" <<'PY' | tee -a "$OUT/VERDICT.txt"
import sys
a=sys.argv[1:]
k=a[:a.index('--')]; v=a[a.index('--')+1:]
d=dict(zip(k,v))
def num(x):
    try: return int(x)
    except Exception: return None
bad=[]
s=num(d.get('الصلاة')); t=num(d.get('الصلاه')); x=num(d.get('شيء')); y=num(d.get('شئ'))
if s is None or s<=0: bad.append('الصلاة مش >٠ (%s)'%d.get('الصلاة'))
if s is not None and t is not None and s!=t: bad.append('الصلاة≠الصلاه (%s vs %s)'%(s,t))
if x is not None and y is not None and x!=y: bad.append('شيء≠شئ (%s vs %s)'%(x,y))
if bad:
    print('SEARCH_VERDICT=FAIL — ' + ' · '.join(bad))
else:
    print('SEARCH_VERDICT=OK — الصلاة=%s · الصلاه=%s · شيء=%s · شئ=%s' % (s,t,x,y))
PY

echo "SEARCH_PROBE_DONE i=$i"
