#!/usr/bin/env bash
# ٢٠ ديسمبر ٢٠٢٦ — «محتوى بلا قارئ = مش موجود»: الدليل من الشاشة، بالاسم مش بالعدد.
#
# ٥ شاشات: new-muslim ٤٠ · tibb ١٣ · topics ٢٠ · pray-05 ١٨ · pray-16 ٧.
# الحكم لكل شاشة:
#   • كل عنوان في الملف لازم يظهر على الشاشة (مقارنة **بالبادئة** لأن العنوان بيتقصّ).
#   • أي عنوان من ملف تاني يظهر هنا = FAIL بالاسم (مستبعد رجع / محتوى اتلخبط).
#   • «المحتوى محتاج مصدر» ظاهرة = FAIL (Content.visible بترمي كل حاجة).
#   • الطب النبوي: سطر التحفّظ لازم يكون **على الشاشة** مش في الملف.
#
# القوائم بتتسكرول لحد ما الشاشة تبطّل تزوّد نص، عشان `uiautomator` بيسجّل الظاهر بس —
# والقائمة الطويلة (٤٠ مدخل) مش هتبان في dump واحد.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/content-readers"; mkdir -p "$OUT"; : > "$OUT/VERDICT.txt"
: > "$OUT/assets-check.txt"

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

# الحزمة اللي على الجهاز بالحرف: بنقرا الـJSON من الـAPK نفسه
for f in new-muslim tibb topics pray-05 pray-16; do
  unzip -p apk/*.apk "assets/library2/$f.json" > "/tmp/$f.json" 2>/dev/null
  echo "$f: $(stat -c%s /tmp/$f.json 2>/dev/null || echo 0) bytes" >> "$OUT/assets-check.txt"
done

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$1" >/dev/null 2>&1; }

# يفتح المسار، ويجمع نصوص الشاشة وهو بيسكرول لحد ما النص يبطّل يزيد.
collect() { # $1 route · $2 name · $3 outdir
  adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
  adb shell "am start -n com.daftari.app/.MainActivity --es route '$1'" >/dev/null 2>&1
  sleep 9
  local acc="$3/$2-texts.txt"; : > "$acc"
  local prev=0 n=0
  while [ "$n" -lt 14 ]; do
    dump "$3/$2-$n.xml"
    python3 - "$3/$2-$n.xml" "$acc" <<'PY'
import re, sys
xml = open(sys.argv[1], encoding='utf-8', errors='replace').read()
texts = [t for t in re.findall(r'text="([^"]*)"', xml) if t.strip()]
seen = set(open(sys.argv[2], encoding='utf-8').read().splitlines()) if __import__('os').path.getsize(sys.argv[2]) else set()
with open(sys.argv[2], 'a', encoding='utf-8') as fh:
    for t in texts:
        if t not in seen:
            fh.write(t.replace('\n', ' ') + '\n'); seen.add(t)
PY
    cur=$(wc -l < "$acc")
    [ "$n" = "0" ] && cp "$3/$2-0.xml" "$3/$2.xml" && adb exec-out screencap -p > "$3/$2.png"
    [ "$cur" = "$prev" ] && break
    prev=$cur
    adb shell input swipe 360 1900 360 700 300 >/dev/null 2>&1
    sleep 2
    n=$((n+1))
  done
  echo "collected $2: lines=$cur dumps=$((n+1))"
}

collect PrayNewMuslim new-muslim "$OUT"
collect DhikrTibb tibb "$OUT"
collect PrayTopics topics "$OUT"
collect P05AdhanTrainer p05 "$OUT"
collect P16Istikhara p16 "$OUT"

python3 - "$OUT" >> "$OUT/VERDICT.txt" <<'PY'
import json, os, re, sys
out = sys.argv[1]

def norm(s):
    return re.sub(r'[\u064B-\u065F\u0670\u06D6-\u06ED\u0640\u200f\u200e]', '', s).strip()

SCREENS = [
    ('PrayNewMuslim', 'new-muslim'),
    ('DhikrTibb', 'tibb'),
    ('PrayTopics', 'topics'),
    ('P05AdhanTrainer', 'p05'),
    ('P16Istikhara', 'p16'),
]

# عناوين كل ملف — للمقارنة العابرة (عنوان من ملف تاني = غلط)
all_titles = {}
for _, asset in SCREENS:
    try:
        items = json.load(open('/tmp/%s.json' % asset, encoding='utf-8'))['items']
    except Exception:
        items = []
    all_titles[asset] = [(it.get('id', '?'), norm(it.get('title', ''))) for it in items if it.get('title')]

fails = []
for route, asset in SCREENS:
    path = os.path.join(out, '%s-texts.txt' % asset)
    try:
        lines = [norm(l) for l in open(path, encoding='utf-8').read().splitlines() if l.strip()]
    except Exception:
        print('%s: NO-COLLECT (ملف النصوص مش موجود)' % asset); fails.append('%s NO-COLLECT' % asset); continue
    joined = ' '.join(lines)
    titles = all_titles.get(asset, [])
    if not titles:
        print('%s: ASSET-UNREADABLE (مفيش مداخل في الملف)' % asset); fails.append('%s ASSET-UNREADABLE' % asset); continue

    # الظهور = سطر على الشاشة يطابق العنوان (أو بادئته لو اتقصّ). المطابقة على **سطر كامل**
    # مش على «النص فيه كذا»: ٢٤ حرف من عنوان ممكن تكون جوه عنوان أطول في ملف تاني.
    def visible(title, lineset):
        for l in lineset:
            if l == title:
                return True
            short = min(len(l), len(title))
            if short >= 12 and (l.startswith(title[:short]) or title.startswith(l[:short])):
                return True
        return False

    lineset = set(lines)
    missing, found = [], []
    for iid, t in titles:
        if visible(t, lineset):
            found.append(iid)
        else:
            missing.append(iid)
    # غريب = عنوان **حاضر في ملف واحد بس** وهو ملف تاني. العناوين المشتركة بين ملفين
    # (زي «فضل الوضوء» في topics وtibb) مش دليل على حاجة، فبتتسجل كمعلومة مش فشل.
    foreign, shared = [], 0
    for iid, t in all_titles.get(asset, []):
        pass
    for other, otitles in all_titles.items():
        if other == asset:
            continue
        for iid, t in otitles:
            if not visible(t, lineset):
                continue
            owners = [a for a, ts in all_titles.items() if any(visible(tt, lineset) for _, tt in ts)]
            if len(owners) > 1:
                shared += 1
            else:
                foreign.append('%s(%s)' % (iid, other))

    empty = 'المحتوى محتاج مصدر' in ' '.join(lines)
    print('%s: total=%d found=%d missing=%d shared_titles=%d foreign=%d empty=%s'
          % (asset, len(titles), len(found), len(missing), shared, len(foreign), 'YES' if empty else 'NO'))
    if missing:
        print('%s: MISSING_IDS=%s' % (asset, ','.join(missing)))
    if foreign:
        print('%s: FOREIGN_TITLES=%s' % (asset, ','.join(foreign)))
    if empty:
        fails.append('%s شاشة «محتاج مصدر» والملف فيه %d' % (asset, len(titles)))
    if missing:
        fails.append('%s ناقص %d عنوان: %s' % (asset, len(missing), ','.join(missing[:5])))
    if foreign:
        fails.append('%s عنوان من ملف تاني: %s' % (asset, ','.join(foreign[:3])))
    if asset == 'tibb':
        warn = 'تنبيه طبي' in joined
        body = 'الطب النبوي مش بديل عن الطبيب' in joined
        disc = 'ليس وصفة علاجية' in joined
        print('tibb: warning_title=%s warning_body=%s data_disclaimer_visible=%s'
              % ('YES' if warn else 'NO', 'YES' if body else 'NO', 'YES' if disc else 'NO'))
        if not (warn and body):
            fails.append('tibb سطر التحفّظ مش على الشاشة')

print('CONTENT_READERS=' + ('FAIL: ' + ' · '.join(fails) if fails else 'OK'))
PY

echo "--- VERDICT ---"; cat "$OUT/VERDICT.txt"
