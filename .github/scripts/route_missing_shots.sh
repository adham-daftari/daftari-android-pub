#!/usr/bin/env bash
# ٢٠ ديسمبر ٢٠٢٦ — شاشتين بندقق عليهما بالعين **وبالشجرة**:
#   ١) «القسم مش موجود»: مسار أو اسم باب مش معروف. قبل الإصلاح كانت بتطلع صفحة فاضية بلا رسالة.
#   ٢) حوار مصدر الذكر («؟»): لازم يفتح، وعنوانه «مصدر الذكر».
# الحكم من شجرة uiautomator، واللقطة للتأكيد بالعين مش للقياس.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/route-missing"; mkdir -p "$OUT"; : > "$OUT/VERDICT.txt"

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

# أصغر عقدة نصها **بالظبط** المطلوب (uiautomator بيحط نص الأبناء على الأب، فالاحتواء لوحده بيغلط)
tap_exact() { # $1 xml · $2 نص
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

# $1 = اسم اللقطة · $2 = المسار
shot() {
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
  # التنصيص جوه شِل الجهاز — `adb shell` بيشيل تنصيص الأرجومنتس اللي برّه.
  adb shell "am start -n com.daftari.app27/com.daftari.app.MainActivity --es route '$2'" >/dev/null 2>&1
  sleep 8
  dump "$1"
  adb exec-out screencap -p > "$OUT/$1.png"
  local texts shown
  texts=$(grep -o 'text="[^"]\+"' "$OUT/$1.xml" 2>/dev/null | sed 's/^text="//;s/"$//' | tr '\n' ' | ')
  shown=0
  case "$texts" in *"مش لاقيين القسم ده"*) shown=1;; esac
  echo "$1 (route=$2): missing_screen_shown=$shown" >> "$OUT/VERDICT.txt"
  echo "$1 texts: $texts" >> "$OUT/VERDICT.txt"
  echo "$1 (route=$2): missing_screen_shown=$shown"
}

# ١) اسم باب مش موجود (نفس الحالة اللي ضربت في رن f43aab8 لما الـroute وصل مقطوع)
shot missing-bab 'AdhkarBab:باب-مش-موجود'
# ٢) مسار مش معروف خالص
shot missing-route 'NoSuchRoute-XYZ'

# ٣) حوار مصدر الذكر: باب الصباح والمساء، نضغط «؟» ونشوف الحوار
adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
adb shell "am start -n com.daftari.app27/com.daftari.app.MainActivity --es route 'AdhkarBab:الصباح والمساء'" >/dev/null 2>&1
sleep 8
dump refs-before
adb exec-out screencap -p > "$OUT/refs-before.png"
Q=$(tap_exact "$OUT/refs-before.xml" "؟")
if [ -n "$Q" ]; then
  adb shell input tap $Q >/dev/null 2>&1; sleep 3
  dump refs
  adb exec-out screencap -p > "$OUT/refs.png"
  if grep -qF 'مصدر الذكر' "$OUT/refs.xml"; then
    echo "refs: tapped=$Q dialog_shown=1" >> "$OUT/VERDICT.txt"
  else
    echo "refs: tapped=$Q dialog_shown=0" >> "$OUT/VERDICT.txt"
  fi
  grep -o 'text="[^"]\+"' "$OUT/refs.xml" | sed 's/^text="//;s/"$//' | head -8 | sed 's/^/refs: /' >> "$OUT/VERDICT.txt"
else
  echo "refs: NO-EXACT-QUESTION-MARK" >> "$OUT/VERDICT.txt"
fi

echo "--- VERDICT ---"
cat "$OUT/VERDICT.txt"
