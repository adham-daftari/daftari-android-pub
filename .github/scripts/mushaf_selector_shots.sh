#!/usr/bin/env bash
# ١٩ ديسمبر ٢٠٢٦ — لقطتان للمُنتقي والدايرة ⓘ في المصحف، من بناء فيه 8c58f94.
# الحكم من uiautomator: لو البند مش موجود أو الدايرة مش موجودة، بيتكتب NOT-FOUND
# في التقرير بدل ما تتاخد لقطة من شاشة تانية وتعدّي كدليل.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/mushaf-selector"; mkdir -p "$OUT"; : > "$OUT/VERDICT.txt"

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
    <int name="mushafPage" value="2" />
    <string name="mushafRiwayah">warsh</string>
</map>
EOF
adb push /tmp/daftari.xml /data/local/tmp/daftari.xml >/dev/null 2>&1
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
adb shell "run-as com.daftari.app27 sh -c 'cat /data/local/tmp/daftari.xml > shared_prefs/daftari.xml'" >/dev/null 2>&1
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route MushafFragment >/dev/null 2>&1
sleep 14

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1; }
tap_node() { # $1 = ملف الـxml · $2 = نص مطلوب · $3 = وضع (text|desc)
  python3 - "$1" "$2" "$3" <<'PY'
import sys, re
xml=open(sys.argv[1],encoding='utf-8',errors='replace').read()
needle=sys.argv[2]; mode=sys.argv[3]
for m in re.finditer(r'<node[^>]*>', xml):
    n=m.group(0)
    val = None
    for attr in (['text'] if mode=='text' else ['content-desc']):
        a=re.search(attr+r'="([^"]*)"', n)
        if a and needle in a.group(1): val=a.group(1); break
    if val:
        b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b:
            x1,y1,x2,y2=map(int,b.groups())
            print((x1+x2)//2, (y1+y2)//2); sys.exit(0)
sys.exit(1)
PY
}

# ١) الدايرة ⓘ — الأول، قبل أي تفاعل بيفتح قايمة
dump info-base
INFO=$(tap_node "$OUT/info-base.xml" "معلومات الطبعة" desc)
if [ -n "$INFO" ]; then
  adb shell input tap $INFO >/dev/null 2>&1; sleep 3
  dump info-open
  adb exec-out screencap -p > "$OUT/info.png"
  grep -o 'text="[^"]*"' "$OUT/info-open.xml" | sed 's/text="//;s/"$//' | grep -v '^$' > "$OUT/info-open-texts.txt"
  echo "info: opened tap=$INFO" >> "$OUT/VERDICT.txt"
  grep -E "الأسطر|طبعة|ترخيص|رواية|مصدر" "$OUT/info-open-texts.txt" | head -8 | sed 's/^/info: /' >> "$OUT/VERDICT.txt"
else
  echo "info: NOT-FOUND (مفيش عنصر content-desc فيه «معلومات الطبعة»)" >> "$OUT/VERDICT.txt"
  grep -o 'content-desc="[^"]*"' "$OUT/info-base.xml" | sort -u | head -20 > "$OUT/info-descs.txt"
fi

# ٢) المُنتقي — بمسار الفحص `--es pick riwayah` (زرار الشريط مخفي في ملء الشاشة
#    ومش في شجرة uiautomator؛ الضغط على نص «المزيد» بيوقع على تاب البار السفلي).
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route MushafFragment --es pick riwayah >/dev/null 2>&1
sleep 12
dump selector-open
adb exec-out screencap -p > "$OUT/selector.png"
grep -o 'text="[^"]*"' "$OUT/selector-open.xml" | sed 's/text="//;s/"$//' | grep -v '^$' > "$OUT/selector-open-texts.txt"
N=$(grep -cE "حفص|ورش|قالون|الدوسي|السوسي|البزي|قنبل|الدوري" "$OUT/selector-open-texts.txt")
echo "selector: riwayah-lines=$N" >> "$OUT/VERDICT.txt"
grep -E "حفص|ورش|قالون|الدوسي|السوسي|البزي|قنبل|الدوري" "$OUT/selector-open-texts.txt" | head -10 | sed 's/^/selector: /' >> "$OUT/VERDICT.txt"
if grep -q "قنبل" "$OUT/selector-open-texts.txt"; then echo "selector: FAIL قنبل معروض" >> "$OUT/VERDICT.txt"; fi
if [ "$N" = "0" ]; then echo "selector: DIALOG-NOT-OPEN" >> "$OUT/VERDICT.txt"; fi

cat "$OUT/VERDICT.txt"
echo "=== الناتج ==="; ls -l "$OUT"
