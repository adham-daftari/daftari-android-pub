#!/usr/bin/env bash
# ٢٠ ديسمبر ٢٠٢٦ — شاشة «القسم مش موجود»: الحكم من شجرة uiautomator، واللقطة للتأكيد بالعين.
# الحالة اللي بنفحصها: مسار أو اسم باب مش معروف. قبل الإصلاح كانت بتطلع صفحة فاضية بلا رسالة.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/route-missing"; mkdir -p "$OUT"; : > "$OUT/VERDICT.txt"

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

# $1 = اسم اللقطة · $2 = المسار
shot() {
  adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
  # التنصيص جوه شِل الجهاز — `adb shell` بيشيل تنصيص الأرجومنتس اللي برّه.
  adb shell "am start -n com.daftari.app/.MainActivity --es route '$2'" >/dev/null 2>&1
  sleep 8
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1
  adb exec-out screencap -p > "$OUT/$1.png"
  local texts shown
  texts=$(grep -o 'text="[^"]\+"' "$OUT/$1.xml" 2>/dev/null | sed 's/^text="//;s/"$//' | tr '\n' ' | ')
  shown=0
  case "$texts" in *"مش لاقيين القسم ده"*) shown=1;; esac
  echo "$1 (route=$2): missing_screen_shown=$shown" >> "$OUT/VERDICT.txt"
  echo "$1 texts: $texts" >> "$OUT/VERDICT.txt"
  echo "$1 (route=$2): missing_screen_shown=$shown"
  echo "$1 texts: $texts"
}

# ١) اسم باب مش موجود (نفس الحالة اللي ضربت في رن f43aab8 لما الـroute وصل مقطوع)
shot missing-bab 'AdhkarBab:باب-مش-موجود'
# ٢) مسار مش معروف خالص
shot missing-route 'NoSuchRoute-XYZ'

echo "--- VERDICT ---"
cat "$OUT/VERDICT.txt"
