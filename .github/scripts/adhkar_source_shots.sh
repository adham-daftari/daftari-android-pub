#!/usr/bin/env bash
# ١٩ ديسمبر ٢٠٢٦ — سطر المصدر في شاشة الأذكار: قياس من الشاشة مش من الملف.
# لكل باب: بنفتحه، بنعدّ سطور `source_line` المتوقعة اللي ظهرت فعلًا في شجرة uiautomator،
# وبنصوّر الباب. الحكم من الشجرة — صورة لوحدها مش دليل على نص.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/adhkar-sources"; mkdir -p "$OUT"; : > "$OUT/VERDICT.txt"

adb wait-for-device
adb install -r apk/*.apk 2>&1 | tail -2
adb root >/dev/null 2>&1 || true
sleep 2; adb wait-for-device || true
adb shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true
SDK=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
if [ "$SDK" -ge 33 ] 2>/dev/null; then adb shell pm grant com.daftari.app android.permission.POST_NOTIFICATIONS 2>&1 | tail -1; fi
adb shell am force-stop com.android.permissioncontroller >/dev/null 2>&1

cat > /tmp/daftari.xml <<'EOF'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="batteryDialogShown" value="true" />
    <int name="themeMode" value="1" />
</map>
EOF
adb push /tmp/daftari.xml /data/local/tmp/daftari.xml >/dev/null 2>&1
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
adb shell "run-as com.daftari.app sh -c 'cat /data/local/tmp/daftari.xml > shared_prefs/daftari.xml'" >/dev/null 2>&1

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1; }

tap_text() { # $1 xml · $2 نص
  python3 - "$1" "$2" <<'PY'
import sys, re
xml=open(sys.argv[1],encoding='utf-8',errors='replace').read(); needle=sys.argv[2]
for m in re.finditer(r'<node[^>]*>', xml):
    n=m.group(0)
    t=re.search(r'text="([^"]*)"', n)
    if t and needle in t.group(1):
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b:
            x1,y1,x2,y2=map(int,b.groups()); print((x1+x2)//2,(y1+y2)//2); sys.exit(0)
sys.exit(1)
PY
}

# أسماء **كل** الأبواب اللي فيها سطور مصدر متوقعة — اللفة الكاملة
# ١٩ ديسمبر ٢٠٢٦: جوب التسجيل مابينزّلش ريبو المحتوى (الـassets بتتنسخ في جوب البناء بس)،
# فالحزمة بتتقرا من الـAPK نفسه — نفس اللي على الجهاز بالحرف.
unzip -p apk/*.apk assets/library2/adhkar.json > /tmp/adhkar.json 2>/dev/null
unzip -p apk/*.apk assets/library2/adhkar_sources.json > /tmp/adhkar_sources.json 2>/dev/null
python3 - > /tmp/groups.txt <<'PY'
import json
d=json.load(open('/tmp/adhkar.json',encoding='utf-8'))
src=json.load(open('/tmp/adhkar_sources.json',encoding='utf-8'))['items']
n=0
for g in d['groups']:
    ents=[e for e in g.get('entries',[]) if e.get('id') in src]
    if not ents: continue
    print(g['name'].replace('\n',' '))
    n+=1
PY
# تشخيص: عدد الأبواب اللي اتقرت من الحزمة، والحزمة نفسها موجودة ولا لأ
ls -l /tmp/adhkar.json /tmp/adhkar_sources.json > "$OUT/assets-check.txt" 2>&1
wc -l < /tmp/groups.txt > "$OUT/groups-count.txt" 2>&1
cp /tmp/groups.txt "$OUT/groups.txt" 2>/dev/null
head -3 /tmp/groups.txt
cat /tmp/groups.txt

adb shell am start -n com.daftari.app/.MainActivity --es route AdhkarFragment >/dev/null 2>&1
sleep 10
dump adhkar-index

i=0
# ١٩ ديسمبر ٢٠٢٦: `adb` بياكل stdin، فالـloop كان بيقف بعد أول باب (طلع 1 من 2 وسكت).
# الملف على واصف منفصل عشان ما يتاكلش.
exec 3< /tmp/groups.txt
while IFS= read -r gname <&3; do
  i=$((i+1))
  [ -z "$gname" ] && continue
  # الفهرس قايمة بتتسكرول: ١٥ باب بس ظاهرين في الشجرة، والباقي كان بيرجع
  # NOT-FOUND لأنهم تحت الشاشة. بنسكرول لحد ما الاسم يظهر.
  P=""
  try=0
  while [ "$try" -lt 30 ]; do
    P=$(tap_text "$OUT/adhkar-index.xml" "$gname")
    [ -n "$P" ] && break
    adb shell input swipe 360 1300 360 520 220 >/dev/null 2>&1
    sleep 1
    dump adhkar-index
    try=$((try+1))
  done
  if [ -z "$P" ]; then echo "group$i: NOT-FOUND-AFTER-SCROLL ($gname) swipes=$try" >> "$OUT/VERDICT.txt"; continue; fi
  adb shell input tap $P >/dev/null 2>&1; sleep 6
  dump "bab$i"
  # ١٩ ديسمبر ٢٠٢٦: uiautomator بيسجّل **الظاهر على الشاشة بس**. سطر المصدر تحت الكارت
  # الطويل (أو في كارت تحت الشاشة) مش في الـdump، فكان بيتحسب «مش ظاهر» وهو موجود.
  cp "$OUT/bab$i.xml" "$OUT/bab$i-all.xml"
  for _k in 1 2 3 4 5 6; do
    adb shell input swipe 360 1200 360 400 250 >/dev/null 2>&1
    sleep 1
    dump "bab$i-scroll$_k"
    python3 - "$OUT/bab$i-all.xml" "$OUT/bab$i-scroll$_k.xml" <<'MERGE'
import re, sys
a=open(sys.argv[1],encoding='utf-8',errors='replace').read()
b=open(sys.argv[2],encoding='utf-8',errors='replace').read()
extra=''.join(re.findall(r'<node[^>]*/?>', b))
open(sys.argv[1],'w',encoding='utf-8').write(a.replace('</hierarchy>', extra+'</hierarchy>') if '</hierarchy>' in a else a+extra)
MERGE
  done
  adb logcat -d -t 600 2>/dev/null | grep "DAFTARI_ADHKAR" | tail -120 > "$OUT/bab$i-cards.txt"
  # لقطة لكل باب غالية؛ بنصوّر أول باب بس وبنعدّ الشجرة في الكل
  [ "$i" = "1" ] && adb exec-out screencap -p > "$OUT/bab1.png"
  # عدّ السطور المتوقعة لهذا الباب مقابل اللي ظهر في الشجرة
  python3 - "$i" "$gname" <<'PY' >> "$OUT/VERDICT.txt"
import json, re, sys
idx, gname = sys.argv[1], sys.argv[2]
d=json.load(open('/tmp/adhkar.json',encoding='utf-8'))
src=json.load(open('/tmp/adhkar_sources.json',encoding='utf-8'))['items']
grp=None
for g in d['groups']:
    if g['name'].replace('\n',' ') == gname: grp=g; break
xml=open('adhkar-sources/bab%s-all.xml'%idx,encoding='utf-8',errors='replace').read()
texts=re.findall(r'text="([^"]*)"', xml)
joined=' | '.join(texts)
if grp is None:
    print('bab%s: GROUP-NOT-FOUND'%idx); raise SystemExit
ents=[e for e in grp.get('entries',[]) if e.get('id') in src]
shown=0; missing=[]
for e in ents:
    line=src[e['id']]['source_line']
    # الأرقام اتحوّلت لاتيني وقت العرض
    tr=''.join(chr(ord('0')+ord(c)-ord('٠')) if '٠'<=c<='٩' else c for c in line)
    if tr in joined: shown+=1
    else: missing.append(e['id'])
print('bab%s (%s): source_lines_shown=%d of %d%s' % (idx, gname, shown, len(ents),
      ('  missing=' + ','.join(missing[:6])) if missing else ''))
PY
  # ١٩ ديسمبر ٢٠٢٦: أول باب بس — نضغط «؟» ونصوّر حوار المصدر (الـrefs).
  if [ "$i" = "1" ]; then
    Q=$(tap_text "$OUT/bab$i.xml" "؟")
    if [ -n "$Q" ]; then
      adb shell input tap $Q >/dev/null 2>&1; sleep 2
      dump refs
      adb exec-out screencap -p > "$OUT/refs.png"
      echo "refs: opened tap=$Q" >> "$OUT/VERDICT.txt"
      grep -o 'text="[^"]*"' "$OUT/refs.xml" | sed 's/text="//;s/"$//' | grep -v '^$' | head -8 | sed 's/^/refs: /' >> "$OUT/VERDICT.txt"
      adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
    else
      echo "refs: NO-QUESTION-MARK-ON-SCREEN" >> "$OUT/VERDICT.txt"
    fi
  fi
  # نرجع للفهرس من الأول (من غير سكرول متراكم) للباب اللي بعده
  adb shell am start -n com.daftari.app/.MainActivity --es route AdhkarFragment >/dev/null 2>&1
  sleep 4
  dump adhkar-index
done
exec 3<&-

# مجموع نهائي — عشان رن ناقص ما يبانش نجاح
cat > /tmp/adhkar_total.py <<'TOT'
import re, os

verdict = 'adhkar-sources/VERDICT.txt'
lines = []
if os.path.exists(verdict):
    lines = [l for l in open(verdict, encoding='utf-8').read().split('\n') if l.strip()]

shown = total = groups = 0
missing = []
for l in lines:
    m = re.search(r'source_lines_shown=(\d+) of (\d+)', l)
    if m:
        groups += 1
        shown += int(m.group(1))
        total += int(m.group(2))
        mm = re.search(r'missing=([^\s]+)', l)
        if mm:
            missing += [x for x in mm.group(1).split(',') if x]

want = 0
if os.path.exists('/tmp/groups.txt'):
    want = sum(1 for _ in open('/tmp/groups.txt', encoding='utf-8'))

print('groups_expected=%d groups_measured=%d' % (want, groups))
print('source_lines_shown=%d of %d' % (shown, total))
print('missing_count=%d' % len(missing))
print('missing=' + ','.join(missing[:100]))

TOT
python3 /tmp/adhkar_total.py > "$OUT/TOTAL.txt" 2>&1
cat "$OUT/TOTAL.txt"
echo "=== الناتج ==="; ls -l "$OUT"
