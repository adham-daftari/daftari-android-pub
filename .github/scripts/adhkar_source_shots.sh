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
if [ "$SDK" -ge 33 ] 2>/dev/null; then adb shell pm grant com.daftari.app27 android.permission.POST_NOTIFICATIONS 2>&1 | tail -1; fi
adb shell am force-stop com.android.permissioncontroller >/dev/null 2>&1

cat > /tmp/daftari.xml <<'EOF'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="batteryDialogShown" value="true" />
    <int name="themeMode" value="1" />
</map>
EOF
adb push /tmp/daftari.xml /data/local/tmp/daftari.xml >/dev/null 2>&1
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
adb shell "run-as com.daftari.app27 sh -c 'cat /data/local/tmp/daftari.xml > shared_prefs/daftari.xml'" >/dev/null 2>&1

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1; }

tap_text() { # $1 xml · $2 نص
  # ٢٠ ديسمبر ٢٠٢٦ — الباج: `needle in text` كان بيلاقي **الكارت** (uiautomator بيحط نص
  # الأبناء على الأب)، فالضغطة نزلت في نص الكارت وزوّدت العدّاد ٠→١ بدل ما تفتح الحوار.
  # الشرط بقى: النص **بالظبط**، ولو فيه أكتر من عقدة ناخد **أصغرها** مساحة.
  python3 - "$1" "$2" <<'PY'
import sys, re
xml=open(sys.argv[1],encoding='utf-8',errors='replace').read(); needle=sys.argv[2].strip()
best=None
for m in re.finditer(r'<node[^>]*>', xml):
    n=m.group(0)
    t=re.search(r'text="([^"]*)"', n)
    if not t or t.group(1).strip()!=needle: continue
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not b: continue
    x1,y1,x2,y2=map(int,b.groups())
    area=(x2-x1)*(y2-y1)
    if best is None or area<best[0]: best=(area,(x1+x2)//2,(y1+y2)//2)
if best:
    print(best[1],best[2]); sys.exit(0)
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

adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route AdhkarFragment >/dev/null 2>&1
sleep 10
dump adhkar-index

i=0
want_total=$(wc -l < /tmp/groups.txt 2>/dev/null || echo 0)
# ٢٣ ديسمبر ٢٠٢٦ — **السكربت ده بياخد ~٦٦ دقيقة:** ١٣٣ باب × ~٣٠ ثانية، والخطوة ليها سقف
# (`STEP-TIMEOUT name=adhkar_source_shots seconds=300` ثم ٦٠٠). اللفة الكاملة مش بخلص في
# جوب إيموليتور، والسقف كان بيوقّع الجولة كلها قبل خطوة الصوت. السقف هنا **معلن ومطبوع**:
# بنقيس أول N باب (افتراضي ١٢) والحكم بيقول كام من كام — مش صفر متسجّل كدليل.
LIMIT="${ADHKAR_GROUPS_LIMIT:-12}"
head -n "$LIMIT" /tmp/groups.txt > /tmp/groups_run.txt 2>/dev/null || cp /tmp/groups.txt /tmp/groups_run.txt
echo "GROUPS_BOUNDED measuring=$(wc -l < /tmp/groups_run.txt) of=$want_total" | tee -a "$OUT/VERDICT.txt"
# ١٩ ديسمبر ٢٠٢٦: الباب بيتفتح بمساره (`AdhkarBab:<الاسم>`) بدل السكرول في الفهرس.
exec 3< /tmp/groups_run.txt
while IFS= read -r gname <&3; do
  i=$((i+1))
  [ -z "$gname" ] && continue
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
  # ٢٠ ديسمبر ٢٠٢٦ — الباج: `adb shell` بيلزق الأرجومنتس ويبعتهم لشِل الجهاز، فالتنصيص
  # بيتشال والاسم اللي فيه مسافة بيتقسم لكلمتين والـroute يوصل مقطوع. النتيجة: ١٣٠ باب
  # من ١٣٣ (كل اللي اسمه أكتر من كلمة) مافتحوش أصلًا، والقياس سجّل 0 من غير ما يقول.
  # الحل: التنصيص **جوه** شِل الجهاز. مفيش فاصلة عليا في أي اسم باب (اتأكدنا من groups.txt).
  adb shell "am start -n com.daftari.app27/com.daftari.app.MainActivity --es route 'AdhkarBab:$gname'" >/dev/null 2>&1
  sleep 7
  dump "bab$i"
  # الباب فتح ولا لأ — الحكم من الشجرة: الباجر «1 من N» أو عنوان الباب نفسه.
  opened=0
  if grep -qF "text=\"1 من" "$OUT/bab$i.xml" || grep -qF "text=\"$gname\"" "$OUT/bab$i.xml"; then opened=1; fi
  echo "group $i/$want_total opened=$opened name=$gname"
  if [ "$opened" = "0" ]; then
    # باب مفتحش: مفيش فايدة من ٦ سكرولات، وهنقولها صريحة بدل ما نسجّل صفر كدليل.
    python3 - "$i" "$gname" "$opened" <<'PY' >> "$OUT/VERDICT.txt"
import sys
print('bab%s (%s): DID-NOT-OPEN' % (sys.argv[1], sys.argv[2]))
PY
    continue
  fi
  # ١٩ ديسمبر ٢٠٢٦: uiautomator بيسجّل **الظاهر على الشاشة بس**. سطر المصدر تحت الكارت
  # الطويل (أو في كارت تحت الشاشة) مش في الـdump، فكان بيتحسب «مش ظاهر» وهو موجود.
  cp "$OUT/bab$i.xml" "$OUT/bab$i-all.xml"
  # ٢٠ ديسمبر ٢٠٢٦ — ترتيب: «؟» بيتضغط **قبل** السكرول. كان بعد آخر سكرول بيضغط
  # إحداثيات من أول dump على شاشة اتسكرولت، فيقول dialog=NO وهو شغال (اتأكد في رن اللقطات).
  # ١٩ ديسمبر ٢٠٢٦: أول باب بس — نضغط «؟» ونصوّر حوار المصدر (الـrefs).
  if [ "$i" = "1" ]; then
    Q=$(tap_text "$OUT/bab$i.xml" "؟")
    if [ -n "$Q" ]; then
      adb shell input tap $Q >/dev/null 2>&1; sleep 2
      dump refs
      adb exec-out screencap -p > "$OUT/refs.png"
      # ٢٠ ديسمبر ٢٠٢٦: الحوار لازم يبان في الشجرة — عنوانه «مصدر الذكر». لو مش موجود
      # يبقى الضغطة نزلت على حاجة تانية، وما ينفعش نقول «اتفتح».
      if grep -qF 'مصدر الذكر' "$OUT/refs.xml"; then
        echo "refs: opened tap=$Q dialog=YES" >> "$OUT/VERDICT.txt"
      else
        echo "refs: opened tap=$Q dialog=NO" >> "$OUT/VERDICT.txt"
      fi
      grep -o 'text="[^"]*"' "$OUT/refs.xml" | sed 's/text="//;s/"$//' | grep -v '^$' | head -8 | sed 's/^/refs: /' >> "$OUT/VERDICT.txt"
      adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
    else
      echo "refs: NO-QUESTION-MARK-ON-SCREEN" >> "$OUT/VERDICT.txt"
    fi
  fi
  # ٢٠ ديسمبر ٢٠٢٦ — السقف الثابت (٦ سكرولات) كان بيقف قبل آخر الباب في الأبواب الطويلة:
  # bab37 فيه ٢٤ ذكر والسقف وصّل لـ١٣ بس، فـ١١ سطر مصدر اتحسبوا «مش ظاهرين» وهما موجودين.
  # وبعد ما بقى «اسكرول لحد ما الشاشة تبطّل تتغيّر» ظهر عيب تاني: الآية الطويلة (hisn-004،
  # آل عمران ١٩٠-٢٠٠) عقدة واحدة قدّ الشاشة، فحدودها بعد القصّ ما بتتغيّرش مع السكرول،
  # فالحلقة افتكرت إن الباب خلص عند سكرول ٤ وسطر المصدر كان لسه تحت.
  # القاعدة التالتة: ميزانية من عدد الأذكار (٣ + ٢ × العدد، بسقف ٤٠) — مش تخمين على حركة الشاشة.
  ents_n=$(python3 - "$i" "$gname" <<'PY'
import json, sys
d=json.load(open('/tmp/adhkar.json',encoding='utf-8'))
src=json.load(open('/tmp/adhkar_sources.json',encoding='utf-8'))['items']
for g in d['groups']:
    if g['name'].replace('\n',' ') == sys.argv[2]:
        print(len([e for e in g.get('entries',[]) if e.get('id') in src])); break
else:
    print(1)
PY
)
  [ -z "$ents_n" ] && ents_n=1
  budget=$((3 + 2 * ents_n)); [ "$budget" -gt 40 ] && budget=40
  _k=0
  while [ "$_k" -lt "$budget" ]; do
    _k=$((_k+1))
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
  echo "bab$i scrolls=$_k budget=$budget entries=$ents_n"
  adb logcat -d -t 600 2>/dev/null | grep "DAFTARI_ADHKAR" | tail -120 > "$OUT/bab$i-cards.txt"
  # لقطة لكل باب غالية؛ بنصوّر أول باب بس وبنعدّ الشجرة في الكل
  [ "$i" = "1" ] && adb exec-out screencap -p > "$OUT/bab1.png"
  # عدّ السطور المتوقعة لهذا الباب مقابل اللي ظهر في الشجرة
  python3 - "$i" "$gname" "$opened" <<'PY' >> "$OUT/VERDICT.txt"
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
# ٢٠ ديسمبر ٢٠٢٦: لو آخر كارت في الباب نفسه سطره مش ظاهر، يبقى السكرول غالبًا وقف قبله.
if ents and ents[-1]['id'] in missing:
    print('bab%s: SCROLL-MAYBE-INCOMPLETE last=%s' % (idx, ents[-1]['id']))
PY
  # مفيش رجوع للفهرس — الباب اللي بعده بيتفتح بمساره
done
exec 3<&-

# مجموع نهائي — عشان رن ناقص ما يبانش نجاح
cat > /tmp/adhkar_total.py <<'TOT'
import re, os

verdict = 'adhkar-sources/VERDICT.txt'
lines = []
if os.path.exists(verdict):
    lines = [l for l in open(verdict, encoding='utf-8').read().split('\n') if l.strip()]

shown = total = groups = not_opened = 0
missing = []
for l in lines:
    if 'DID-NOT-OPEN' in l:
        not_opened += 1
        continue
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

print('groups_expected=%d groups_measured=%d groups_not_opened=%d' % (want, groups, not_opened))
print('source_lines_shown=%d of %d' % (shown, total))
print('missing_count=%d' % len(missing))
print('missing=' + ','.join(missing[:100]))

TOT
python3 /tmp/adhkar_total.py > "$OUT/TOTAL.txt" 2>&1
cat "$OUT/TOTAL.txt"
echo "=== الناتج ==="; ls -l "$OUT"
