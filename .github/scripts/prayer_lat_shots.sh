#!/usr/bin/env bash
# ١٩ ديسمبر ٢٠٢٦ — لقطتان لسطر «مواقيت مقدّرة»: عرض عالي في يوم مافيهوش فجر حقيقي، والقاهرة
# في نفس اليوم (المفروض السطر مايظهرش). القيم بتتحط في SharedPreferences قبل كل لقطة —
# نفس طريقة mushaf_shots.sh (run-as + ملف XML).
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/prayer-shots"; mkdir -p "$OUT"

adb wait-for-device
adb install -r apk/*.apk 2>&1 | tail -2
adb root >/dev/null 2>&1 || true
sleep 2
adb wait-for-device || true
adb shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true
# ١٩ ديسمبر ٢٠٢٦: لقطات ٥٠٥٣١٣٧٠٨٨٩ طلعت كلها لحوار إذن الإشعارات مش لشاشة المواقيت.
# الإذن بيتمنح قبل التصوير، ولو الحوار ظهر تاني اللقطة بتتكتب BLOCKED بدل ما تعدّي.
SDK=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
if [ "$SDK" -ge 33 ] 2>/dev/null; then adb shell pm grant com.daftari.app27 android.permission.POST_NOTIFICATIONS 2>&1 | tail -1; fi
adb shell am force-stop com.android.permissioncontroller >/dev/null 2>&1

# ٢١ يونيو ٢٠٢٦ — الشمس في أوسلو ما بتنزلش تحت زاوية الفجر في اليوم ده.
adb shell "date 062112002026.00" >/dev/null 2>&1 || true
adb shell "settings put global auto_time 0" >/dev/null 2>&1 || true

shoot() { # $1 name · $2 lat-bits · $3 lon-bits · $4 city
  cat > /tmp/daftari.xml <<EOF
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <long name="lat" value="$2" />
    <long name="lon" value="$3" />
    <int name="themeMode" value="1" />
    <boolean name="batteryDialogShown" value="true" />
    <string name="cityName">$4</string>
</map>
EOF
  adb push /tmp/daftari.xml /data/local/tmp/daftari.xml >/dev/null 2>&1
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1
  sleep 1
  adb shell "run-as com.daftari.app27 sh -c 'cat /data/local/tmp/daftari.xml > shared_prefs/daftari.xml'" >/dev/null 2>&1
  adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity --es route PrayerFragment >/dev/null 2>&1
  sleep 8
  adb exec-out screencap -p > "$OUT/$1.png"
  adb shell uiautomator dump /sdcard/p.xml >/dev/null 2>&1
  adb pull /sdcard/p.xml "$OUT/$1.xml" >/dev/null 2>&1
  echo "--- $1 ---"
  if grep -q "send you notifications" "$OUT/$1.xml" 2>/dev/null; then
    echo "$1: BLOCKED-BY-PERMISSION-DIALOG"
    adb shell input tap 540 1200 >/dev/null 2>&1; sleep 3
    adb exec-out screencap -p > "$OUT/$1.png"
    adb shell uiautomator dump /sdcard/p.xml >/dev/null 2>&1
    adb pull /sdcard/p.xml "$OUT/$1.xml" >/dev/null 2>&1
    grep -q "send you notifications" "$OUT/$1.xml" 2>/dev/null && echo "$1: STILL-BLOCKED"
  fi
  grep -o 'text="[^"]*"' "$OUT/$1.xml" 2>/dev/null | grep -E 'مقدّرة|مقدرة|فجر|أوسلو|القاهرة|حقيقي|موقع مخصص' | head -8
}

shoot oslo-hilat 4633628949113071678 4622242568543935031 أوسلو
shoot cairo-normal 4629149964472414529 4629485285612169934 القاهرة

adb shell "date 062119302026.00" >/dev/null 2>&1 || true
echo "=== الناتج ==="
ls -l "$OUT" || true
