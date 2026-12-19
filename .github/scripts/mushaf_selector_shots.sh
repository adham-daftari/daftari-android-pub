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
if [ "$SDK" -ge 33 ] 2>/dev/null; then adb shell pm grant com.daftari.app android.permission.POST_NOTIFICATIONS 2>&1 | tail -1; fi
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
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
adb shell "run-as com.daftari.app sh -c 'cat /data/local/tmp/daftari.xml > shared_prefs/daftari.xml'" >/dev/null 2>&1
adb shell am start -n com.daftari.app/.MainActivity --es route MushafFragment >/dev/null 2>&1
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

# ٢) المُنتقي — بعد ما نقفل الحوار بـBack: بند «الرواية» مفتوح والقايمة ظاهرة
adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
dump selector-base
grep -o 'text="[^"]*"' "$OUT/selector-base.xml" | sed 's/text="//;s/"$//' | grep -v '^$' > "$OUT/selector-base-texts.txt"
# المُنتقي في PopupMenu على زرار الـoverflow (MushafFragment سطر ١٧٨: «الرواية: …» id=7)،
# مش صف ظاهر على الشاشة. بنفتح القايمة الأول وبعدين بندوّر على البند.
# الزرار في شريط المصحف نفسه: نصّه «المزيد» ووصفه «إعدادات المصحف» (MushafFragment:169).
# البحث بـ«المزيد» وقع على تاب البار السفلي وطلع شاشة «المحتوى» — الوصف هو اللي بيفرّق.
# شريط المصحف مش ظاهر في الشجرة وهو مخفي (قراءة ملء الشاشة). ضغطة على وسط الصفحة
# بتظهره، وبعدها بنعيد الـdump قبل ما ندور على الزرار.
OVF=$(tap_node "$OUT/selector-base.xml" "إعدادات المصحف" desc)
if [ -z "$OVF" ]; then
  adb shell input tap 360 800 >/dev/null 2>&1; sleep 2
  dump selector-bar
  OVF=$(tap_node "$OUT/selector-bar.xml" "إعدادات المصحف" desc)
  [ -z "$OVF" ] && OVF=$(tap_node "$OUT/selector-bar.xml" "المزيد" text)
fi
if [ -n "$OVF" ]; then adb shell input tap $OVF >/dev/null 2>&1; sleep 2; dump selector-menu; else echo "selector: NO-OVERFLOW-BUTTON" >> "$OUT/VERDICT.txt"; fi
ROW=$(tap_node "$OUT/selector-base.xml" "الرواية" text)
[ -z "$ROW" ] && ROW=$(tap_node "$OUT/selector-menu.xml" "الرواية" text)
if [ -n "$ROW" ]; then
  adb shell input tap $ROW >/dev/null 2>&1; sleep 3
  dump selector-open
  adb exec-out screencap -p > "$OUT/selector.png"
  grep -o 'text="[^"]*"' "$OUT/selector-open.xml" | sed 's/text="//;s/"$//' | grep -v '^$' > "$OUT/selector-open-texts.txt"
  N=$(grep -cE "حفص|ورش|قالون|الدوري|السوسي|البزي|قنبل" "$OUT/selector-open-texts.txt")
  echo "selector: opened row=$ROW riwayah-lines=$N" >> "$OUT/VERDICT.txt"
  if grep -q "قنبل" "$OUT/selector-open-texts.txt"; then echo "selector: FAIL قنبل معروض" >> "$OUT/VERDICT.txt"; fi
  adb shell input keyevent 4 >/dev/null 2>&1; sleep 2
else
  echo "selector: NOT-FOUND (مفيش بند فيه «الرواية»)" >> "$OUT/VERDICT.txt"
fi

cat "$OUT/VERDICT.txt"
echo "=== الناتج ==="; ls -l "$OUT"
