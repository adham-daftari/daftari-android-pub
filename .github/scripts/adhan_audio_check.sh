#!/usr/bin/env bash
# ١٩ ديسمبر ٢٠٢٦ — إذن الشاشة الكاملة والصوت على أندرويد ١٤+.
# أربع حالات في رن واحد: إذن مرفوض · إذن مقبول · صامت · عدم إزعاج (+ الـoverride).
# الحكم من dump الإشعارات والـActivity والـaudio — مش من الصورة.
set +e
OUT=audio-check; mkdir -p "$OUT"

adb wait-for-device
adb install -r apk/*.apk 2>&1 | tail -2
adb root >/dev/null 2>&1 || true
sleep 2
adb wait-for-device || true
adb shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true

SDK=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
echo "SDK=$SDK" | tee "$OUT/sdk.txt"

# الحوار الأول بيتغطّى عشان ما يحجبش الشاشة
cat > /tmp/daftari.xml <<'EOF'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="batteryDialogShown" value="true" />
    <int name="themeMode" value="1" />
    <int name="adhanVolume" value="100" />
</map>
EOF
adb push /tmp/daftari.xml /data/local/tmp/daftari.xml >/dev/null 2>&1
adb shell "run-as com.daftari.app sh -c 'cat /data/local/tmp/daftari.xml > shared_prefs/daftari.xml'" >/dev/null 2>&1

snap() { # $1 = tag
  adb shell dumpsys activity activities 2>/dev/null | grep -E 'mResumedActivity|topResumedActivity' | head -2 > "$OUT/$1-activity.txt"
  adb shell dumpsys notification --noredact 2>/dev/null | grep -A3 'com.daftari.app' | head -40 > "$OUT/$1-notif.txt"
  adb shell dumpsys audio 2>/dev/null | grep -E 'STREAM_ALARM|AudioFocus|streamVolume|mode:' | head -25 > "$OUT/$1-audio.txt"
  adb logcat -d -t 400 2>/dev/null | grep -E 'DAFTARI_ADHAN|adhan_muted|adhan_fsi_denied|AdhanPlayService' | tail -20 > "$OUT/$1-log.txt"
  echo "--- $1 ---"; cat "$OUT/$1-activity.txt" "$OUT/$1-log.txt"
}

fire() { adb shell am broadcast -n com.daftari.app/.prayer.AdhanReceiver --es prayer المغرب --es kind adhan >/dev/null 2>&1; sleep 6; }

# ١) الإذن مرفوض
adb shell appops set com.daftari.app USE_FULL_SCREEN_INTENT deny >/dev/null 2>&1
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
fire; snap deny-fsi

# ٢) الإذن مقبول
adb shell appops set com.daftari.app USE_FULL_SCREEN_INTENT allow >/dev/null 2>&1
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
fire; snap allow-fsi

# ٣) صامت (ringer silent) — الشاشة تطلع والإشعار بلا صوت
adb shell am force-stop com.daftari.app >/dev/null 2>&1
adb shell cmd audio set-ringer-mode silent >/dev/null 2>&1 || adb shell settings put global zen_mode 0 >/dev/null 2>&1
adb shell dumpsys audio 2>/dev/null | grep -E 'ringer mode|Ringer mode' | head -2 > "$OUT/silent-before.txt"
fire; snap silent
adb shell cmd audio set-ringer-mode normal >/dev/null 2>&1

# ٤) عدم الإزعاج
adb shell cmd notification set_dnd on >/dev/null 2>&1 || adb shell settings put global zen_mode 1 >/dev/null 2>&1
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
fire; snap dnd
adb shell cmd notification set_dnd off >/dev/null 2>&1 || adb shell settings put global zen_mode 0 >/dev/null 2>&1

# ٥) عدم الإزعاج + الـoverride مفتوح — الحالة الوحيدة اللي الصوت المفروض يعدّي فيها
cat > /tmp/daftari2.xml <<'EOF'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <boolean name="batteryDialogShown" value="true" />
    <int name="themeMode" value="1" />
    <int name="adhanVolume" value="100" />
    <boolean name="adhan_ring_silent" value="true" />
</map>
EOF
adb push /tmp/daftari2.xml /data/local/tmp/daftari.xml >/dev/null 2>&1
adb shell "run-as com.daftari.app sh -c 'cat /data/local/tmp/daftari.xml > shared_prefs/daftari.xml'" >/dev/null 2>&1
adb shell cmd notification set_dnd on >/dev/null 2>&1 || adb shell settings put global zen_mode 1 >/dev/null 2>&1
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
adb shell dumpsys audio 2>/dev/null | grep -E 'STREAM_ALARM|AudioFocus|streamVolume' | head -15 > "$OUT/dnd-override-before.txt"
fire; snap dnd-override
adb shell cmd notification set_dnd off >/dev/null 2>&1 || adb shell settings put global zen_mode 0 >/dev/null 2>&1

echo "=== الناتج ==="; ls -l "$OUT"
