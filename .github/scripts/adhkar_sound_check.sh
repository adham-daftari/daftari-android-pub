#!/usr/bin/env bash
# ٢٣ ديسمبر ٢٠٢٦ — **دليل صوت الأذكار: `DAFTARI_SOUND` + لقطة الزرار.**
# الجولة الأولى طلعت `NO-CLIP-BUTTON` على باب «الصباح والمساء»، والاستنتاج كان غلط:
# المقاطع **موجودة في الحزمة** (١٢٦ ملف في `assets/sounds/adhkar/` + `assets/sounds/sounds.json`
# فيه ٨٤ ذكر بمقطع، كلهم بصوت «حمد الدريهم» — ولا واحد لمحمد جمعة). المشكلة إن الباب
# اللي اتفتح مالهوش ولا ذكر بمقطع. فالباب بيتختار من **البيانات نفسها**: أكتر باب فيه
# أذكار لها مقاطع مفهرسة. ولو الزرار مش ظاهر على الشاشة، السكربت بيمرّر ويدوّر.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/adhkar-sources"; mkdir -p "$OUT"; : > "$OUT/SOUND-VERDICT.txt"

adb wait-for-device
adb install -r apk/*.apk 2>&1 | tail -2
adb root >/dev/null 2>&1 || true
sleep 2; adb wait-for-device || true
adb shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1

# الباب اللي فيه أكتر أذكار لها مقاطع — من فهرس الأصوات جوه الحزمة نفسها
IFS=$'\t' read -r BAB CLIPPED <<EOF2
$(python3 - <<'PY'
import json,zipfile,glob
apk=sorted(glob.glob('apk/*.apk'))[0]
z=zipfile.ZipFile(apk)
try:
    snd=json.loads(z.read('assets/sounds/sounds.json').decode('utf-8'))
except Exception:
    print("NA 0"); raise SystemExit
ids={x.get('adhkar_id') for x in snd.get('sounds',[]) if x.get('adhkar_id')}
voices={}
for x in snd.get('sounds',[]):
    v=x.get('voice') or '—'
    voices[v]=voices.get(v,0)+1
adh=json.loads(z.read('assets/library2/adhkar.json').decode('utf-8'))
best=None
for g in adh.get('groups',[]):
    n=sum(1 for e in g.get('entries',[]) if e.get('id') in ids)
    if n and (best is None or n>best[0]): best=(n,g['name'].replace('\n',' '))
print((best[1] if best else 'NA') + "\t" + str(best[0] if best else 0))
PY
)
EOF2
echo "BAB=[$BAB] clipped_entries=$CLIPPED" > "$OUT/sound-context.txt"
python3 - >> "$OUT/sound-context.txt" <<'PY'
import json,zipfile,glob,collections
apk=sorted(glob.glob('apk/*.apk'))[0]
z=zipfile.ZipFile(apk)
snd=json.loads(z.read('assets/sounds/sounds.json').decode('utf-8'))
v=collections.Counter((x.get('voice') or '—') for x in snd.get('sounds',[]))
print("VOICES:", dict(v))
print("CLIP_FILES_IN_APK:", sum(1 for n in z.namelist() if n.startswith('assets/sounds/adhkar/')))
print("MUHAMMAD_JUMA_CLIPS:", sum(1 for n in z.namelist() if 'jum' in n.lower() or 'juma' in n.lower()))
PY
cat "$OUT/sound-context.txt"

adb shell "am start -n com.daftari.app27/com.daftari.app.MainActivity --es route 'AdhkarBab:$BAB'" >/dev/null 2>&1
sleep 9

FOUND=""
for k in 0 1 2 3 4 5; do
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/sound-scroll$k.xml" >/dev/null 2>&1
  COORDS=$(python3 - "$OUT/sound-scroll$k.xml" <<'PY'
import sys,re
try: xml=open(sys.argv[1],encoding='utf-8',errors='replace').read()
except Exception: raise SystemExit
for m in re.finditer(r'<node[^>]*>', xml):
    n=m.group(0)
    d=re.search(r'content-desc="([^"]*)"', n)
    if not d or 'تشغيل صوت الذكر' not in d.group(1): continue
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not b: continue
    x1,y1,x2,y2=map(int,b.groups())
    print((x1+x2)//2,(y1+y2)//2); raise SystemExit
PY
)
  if [ -n "$COORDS" ]; then FOUND="$COORDS"; echo "SOUND_BUTTON scroll=$k coords=$COORDS" | tee -a "$OUT/SOUND-VERDICT.txt"; break; fi
  adb shell input swipe 540 1700 540 700 350 >/dev/null 2>&1
  sleep 2
done

if [ -z "$FOUND" ]; then
  echo "DAFTARI_SOUND NO-CLIP-BUTTON — مفيش زرار «تشغيل صوت الذكر» في الباب [$BAB] بعد ٦ تمريرات (الباب فيه $CLIPPED ذكر بمقطع في الفهرس)" | tee -a "$OUT/SOUND-VERDICT.txt"
  adb exec-out screencap -p > "$OUT/sound-screen.png" 2>/dev/null
  exit 0
fi

adb exec-out screencap -p > "$OUT/sound-screen.png" 2>/dev/null
adb logcat -c >/dev/null 2>&1
adb shell input tap $FOUND >/dev/null 2>&1
sleep 6
adb exec-out screencap -p > "$OUT/sound-after.png" 2>/dev/null
adb logcat -d 2>/dev/null | grep 'DAFTARI_SOUND' > "$OUT/sound-log.txt"
LINES=$(wc -l < "$OUT/sound-log.txt")
echo "DAFTARI_SOUND_LINES=$LINES" | tee -a "$OUT/SOUND-VERDICT.txt"
if [ "$LINES" -gt 0 ]; then
  grep -E 'state=(started|playing|completed|failed|error|no_clip)' "$OUT/sound-log.txt" | tail -4 | tee -a "$OUT/SOUND-VERDICT.txt"
  grep -q 'state=started' "$OUT/sound-log.txt" || echo "DAFTARI_SOUND NO-STARTED — الزرار اتضغط ومفيش state=started" | tee -a "$OUT/SOUND-VERDICT.txt"
else
  echo "DAFTARI_SOUND NO-LINE — الزرار اتضغط ومفيش سطر صوت في اللوج" | tee -a "$OUT/SOUND-VERDICT.txt"
fi
exit 0
