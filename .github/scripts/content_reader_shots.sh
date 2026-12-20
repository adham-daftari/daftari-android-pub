#!/usr/bin/env bash
# ٢٠ ديسمبر ٢٠٢٦ — «محتوى بلا قارئ = مش موجود»: الدليل من الشاشة مش من الملف.
#
# التلات ملفات اللي اتدفعوا في `daftari-data f9e429a` (new-muslim ٤٠ · tibb ١٣ · topics ٢٠)
# لازم يبانوا على الشاشة. الشاشة اللي بتطلع «المحتوى محتاج مصدر» والملف فيه ٤٠ مدخل =
# عيب في `Content.visible`، مش «الملف موجود».
#
# الحكم من شجرة `uiautomator` (نص ظاهر)، واللقطة بتبان للناس بس مش هي الدليل.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/content-readers"; mkdir -p "$OUT"; : > "$OUT/VERDICT.txt"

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

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1; }

# يعدّ عناوين المداخل اللي ظهرت فعلًا في الشجرة، ويقول الشاشة فاضية ولا لأ.
# $1 = اسم الملف ($2) · $3 = xml · $4 = اسم الحالة في السجل
judge() {
  python3 - "$1" "$OUT/$2.xml" "$3" >> "$OUT/VERDICT.txt" <<'PY'
import json, re, sys
asset, xml_path, name = sys.argv[1], sys.argv[2], sys.argv[3]
try:
    items = json.load(open('/tmp/%s.json' % asset, encoding='utf-8'))['items']
except Exception as e:
    print('%s: ASSET-UNREADABLE (%s)' % (name, e)); raise SystemExit(0)
try:
    xml = open(xml_path, encoding='utf-8', errors='replace').read()
except Exception as e:
    print('%s: NO-DUMP (%s)' % (name, e)); raise SystemExit(0)
texts = re.findall(r'text="([^"]*)"', xml)
joined = ' '.join(texts)
def norm(s):
    return re.sub(r'[\u064B-\u065F\u0670\u06D6-\u06ED\u0640\u200f\u200e]', '', s).strip()
njoined = norm(joined)
visible = sum(1 for it in items if norm(it.get('title', '')) and norm(it['title'])[:24] in njoined)
empty = 'المحتوى محتاج مصدر' in joined
print('%s: total=%d visible_titles=%d empty=%s' % (name, len(items), visible, 'YES' if empty else 'NO'))
if name == 'tibb':
    warn = 'تنبيه طبي' in joined
    line = 'الطب النبوي مش بديل عن الطبيب' in joined
    disc = 'ليس وصفة علاجية' in joined
    print('%s: warning_title=%s warning_body=%s data_disclaimer_visible=%s'
          % (name, 'YES' if warn else 'NO', 'YES' if line else 'NO', 'YES' if disc else 'NO'))
PY
}

shoot() { # $1 route · $2 file name · $3 asset
  adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
  adb shell "am start -n com.daftari.app/.MainActivity --es route '$1'" >/dev/null 2>&1
  sleep 9
  dump "$2"
  adb exec-out screencap -p > "$OUT/$2.png"
  judge "$3" "$2" "$1"
}

shoot PrayNewMuslim new-muslim new-muslim
shoot DhikrTibb tibb tibb
shoot PrayTopics topics topics
# ٢٠ ديسمبر ٢٠٢٦ — نفس الفحص على شاشتين اتوصل قارئهم النهاردة: نص الأذان من pray-05.json
# (١٨) والاستخارة من pray-16.json (٧ — وp16-b3 مستبعد عن قصد فلو ظهر ٨ يبقى فيه حاجة غلط).
shoot P05AdhanTrainer p05 pray-05
shoot P16Istikhara p16 pray-16

# حكم نهائي: أي شاشة فاضية أو مفيش ولا عنوان ظاهر = FAIL
# ٢٠ ديسمبر ٢٠٢٦ — النسخة الأولى كانت بتقرا `OUT` من الـenv وهو مش متصدّر، فبتقرا ملف
# مش موجود وتطبع OK دايمًا — حكم بيمرّ من غير ما يقيس حاجة. المسار بقى بيتنادى صريح.
python3 - "$OUT/VERDICT.txt" >> "$OUT/VERDICT.txt" <<'PY'
import re, sys
path = sys.argv[1]
lines = open(path, encoding='utf-8').read().splitlines()
if not any('total=' in l for l in lines):
    print('CONTENT_READERS=FAIL: مفيش ولا قياس اتسجل — الشاشات ما اتفتحتش')
    raise SystemExit(0)
fails = []
for l in lines:
    if 'empty=YES' in l:
        fails.append(l.split(':')[0] + ' شاشة فاضية والملف فيه محتوى')
    m = re.search(r'total=(\d+) visible_titles=(\d+)', l)
    if m and int(m.group(2)) == 0:
        fails.append(l.split(':')[0] + ' ولا عنوان ظاهر')
    if m and int(m.group(2)) > int(m.group(1)):
        fails.append(l.split(':')[0] + ' ظاهر أكتر من المداخل (مستبعد رجع؟)')
print('CONTENT_READERS=' + ('FAIL: ' + ' · '.join(fails) if fails else 'OK'))
PY

echo "--- VERDICT ---"; cat "$OUT/VERDICT.txt"
