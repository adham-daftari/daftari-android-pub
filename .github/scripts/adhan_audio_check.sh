#!/usr/bin/env bash
# ١٩ ديسمبر ٢٠٢٦ — إذن الشاشة الكاملة والصوت على أندرويد ١٤+.
# خمس حالات في رن واحد: إذن مرفوض · إذن مقبول · صامت · عدم إزعاج · عدم إزعاج + override.
# الحكم من dumpsys (activity/notification/audio/flinger) + سطر DAFTARI_ADHAN من اللوج + الصورة.
#
# ليه اتغير: الرن الأول على API 34 خلّص «نجاح» وهو مابيثبتش حاجة —
#   ١) إذن الإشعارات كان مرفوض (AppSettings importance=NONE) فمفيش إشعار بيطلع أصلًا.
#   ٢) حوار إذن الإشعارات فضل فوق كل الحالات، فكل لقطة activity كانت بتصور الحوار.
#   ٣) مفيش ملف صوت أذان على الجهاز (AdhanStore.fileFor → null)، ف«الصوت مايشتغلش» كانت تتحقق من غير ما يكون فيه صوت ممكن يشتغل.
# عشان كده: الإذن بيتمنح بالـpm، والحوار بيتقفل، وملف صوت بيتزرع، والاختيار بيتكتب في الـprefs.
set +e
OUT=audio-check; mkdir -p "$OUT"

adb wait-for-device
adb install -r apk/*.apk 2>&1 | tail -2
adb root >/dev/null 2>&1 || true
sleep 2; adb wait-for-device || true
adb shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true

SDK=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
echo "SDK=$SDK" | tee "$OUT/sdk.txt"

# ── ٠) تجهيز: إذن الإشعارات، ملف صوت، اختيار الصلاة، صلاحية عدم الإزعاج ──────────
if [ "$SDK" -ge 33 ] 2>/dev/null; then
  adb shell pm grant com.daftari.app android.permission.POST_NOTIFICATIONS 2>&1 | tail -1
fi
# الحوار اللي بيفضل فوق كل حاجة لو الإذن اتطلب في الواجهة
adb shell am force-stop com.android.permissioncontroller >/dev/null 2>&1
adb shell input keyevent 4 >/dev/null 2>&1; sleep 1

# ملف صوت حقيقي (٣ ثواني نغمة) عشان «الصوت اشتغل / ماشتغلش» يبقى قابل للقياس
python3 - <<'PY' > /tmp/adhan.wav
import wave, math, struct
w = wave.open('/dev/stdout', 'wb') if False else None
import sys, io
buf = io.BytesIO()
w = wave.open(buf, 'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(16000)
w.writeframes(b''.join(struct.pack('<h', int(12000*math.sin(2*math.pi*440*i/16000))) for i in range(16000*6)))
w.close()
sys.stdout.buffer.write(buf.getvalue())
PY
ls -l /tmp/adhan.wav | tee "$OUT/seed-audio.txt"
adb push /tmp/adhan.wav /data/local/tmp/adhan.wav >/dev/null 2>&1
APP_DIR=$(adb shell run-as com.daftari.app pwd 2>/dev/null | tr -d '\r')
echo "APP_DIR=$APP_DIR" | tee -a "$OUT/seed-audio.txt"
adb shell "run-as com.daftari.app mkdir -p files/adhan" >/dev/null 2>&1
adb shell "run-as com.daftari.app sh -c 'cat /data/local/tmp/adhan.wav > files/adhan/test.aud'" >/dev/null 2>&1
adb shell "run-as com.daftari.app ls -l files/adhan" 2>&1 | tee -a "$OUT/seed-audio.txt"

# صلاحية عدم الإزعاج — الـoverride مايشتغلش على القنوات من غيرها
adb shell settings put secure enabled_notification_policy_access_packages com.daftari.app >/dev/null 2>&1

write_prefs() { # $1 = override on/off
  python3 - "$1" "$APP_DIR" <<'PY' > /tmp/daftari.xml
import sys, json
override, app_dir = sys.argv[1], sys.argv[2]
path = (app_dir or "/data/data/com.daftari.app") + "/files/adhan/test.aud"
sheikhs = json.dumps([{"id": "s_test", "name": "فحص", "path": path}], ensure_ascii=False)
rows = [
    "<boolean name=\"batteryDialogShown\" value=\"true\" />",
    "<int name=\"themeMode\" value=\"1\" />",
    "<int name=\"adhanVolume\" value=\"100\" />",
    "<string name=\"sheikhsJson\">%s</string>" % sheikhs.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"),
]
for p in ["الفجر", "الظهر", "العصر", "المغرب", "العشاء"]:
    rows.append("<string name=\"achoice_%s\">s_test</string>" % p)
if override == "on":
    rows.append("<boolean name=\"adhan_ring_silent\" value=\"true\" />")
print("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>")
print("<map>")
for r in rows: print("    " + r)
print("</map>")
PY
  adb push /tmp/daftari.xml /data/local/tmp/daftari.xml >/dev/null 2>&1
  adb shell "run-as com.daftari.app sh -c 'cat /data/local/tmp/daftari.xml > shared_prefs/daftari.xml'" >/dev/null 2>&1
}

snap() { # $1 = tag
  adb shell dumpsys activity activities 2>/dev/null | grep -E 'mResumedActivity|topResumedActivity' | head -2 > "$OUT/$1-activity.txt"
  adb shell dumpsys notification --noredact 2>/dev/null > "$OUT/$1-notif-full.txt"
  grep -E "AppSettings: com.daftari.app|mBypassDnd|adhan_full|adhan_short|importance=" "$OUT/$1-notif-full.txt" | head -8 > "$OUT/$1-notif.txt"
  adb shell dumpsys audio 2>/dev/null | grep -E 'STREAM_ALARM|AudioFocus|Audio Focus|usage=USAGE_|streamVolume|zen mode|Ringer mode' | head -30 > "$OUT/$1-audio.txt"
  adb shell dumpsys media.audio_flinger 2>/dev/null | grep -E '^\s*[0-9]+ Tracks|active|USAGE' | head -12 > "$OUT/$1-flinger.txt"
  adb logcat -d -t 800 2>/dev/null | grep -E 'DAFTARI_ADHAN|adhan_muted' | tail -10 > "$OUT/$1-log.txt"
  adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null
  echo "--- $1 ---"; cat "$OUT/$1-activity.txt" "$OUT/$1-log.txt"
}

fire() { adb shell am broadcast -n com.daftari.app/.prayer.AdhanReceiver --es prayer المغرب --es kind adhan >/dev/null 2>&1; sleep 3; }

# ١) الإذن مرفوض — إشعار عالي بصوته ومفيش شاشة
write_prefs off
adb shell appops set com.daftari.app USE_FULL_SCREEN_INTENT deny >/dev/null 2>&1
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
fire; snap deny-fsi

# ٢) الإذن مقبول — الشاشة تطلع
adb shell appops set com.daftari.app USE_FULL_SCREEN_INTENT allow >/dev/null 2>&1
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
fire; snap allow-fsi

# ٣) صامت — الشاشة تطلع، الصوت مايشتغلش، مستوى ALARM والـfocus قبل وبعد زي بعض
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
adb shell cmd audio set-ringer-mode silent >/dev/null 2>&1 || adb shell settings put global zen_mode 0 >/dev/null 2>&1
sleep 1
adb shell dumpsys audio 2>/dev/null | grep -E 'STREAM_ALARM|AudioFocus|Audio Focus|streamVolume|Ringer mode' | head -20 > "$OUT/silent-before.txt"
fire; snap silent
adb shell cmd audio set-ringer-mode normal >/dev/null 2>&1

# ٤) عدم الإزعاج — الشاشة والإشعار، بلا صوت
adb shell cmd notification set_dnd on >/dev/null 2>&1 || adb shell settings put global zen_mode 1 >/dev/null 2>&1
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
adb shell dumpsys audio 2>/dev/null | grep -E 'STREAM_ALARM|streamVolume|zen mode|muted streams' | head -20 > "$OUT/dnd-before.txt"
fire; snap dnd

# ٥) عدم الإزعاج + الـoverride مفتوح — الحالة الوحيدة اللي الصوت المفروض يعدّي فيها
write_prefs on
adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
adb shell dumpsys audio 2>/dev/null | grep -E 'STREAM_ALARM|streamVolume|zen mode|muted streams' | head -20 > "$OUT/dnd-override-before.txt"
fire; snap dnd-override
adb shell cmd notification set_dnd off >/dev/null 2>&1 || adb shell settings put global zen_mode 0 >/dev/null 2>&1

# حارس: لو لقطة activity مش بتاعة التطبيق، الحالة مش متحققة — يتكتب صريح بدل ما يعدّي
for t in deny-fsi allow-fsi silent dnd dnd-override; do
  if grep -q "com.daftari.app" "$OUT/$t-activity.txt" 2>/dev/null; then
    echo "$t: activity=app" >> "$OUT/VERDICT.txt"
  else
    echo "$t: activity=NOT-app ($(head -1 "$OUT/$t-activity.txt" | tr -s ' '))" >> "$OUT/VERDICT.txt"
  fi
  if grep -q "mayRing=" "$OUT/$t-log.txt" 2>/dev/null; then
    echo "$t: $(grep -m1 'decide' "$OUT/$t-log.txt" | sed 's/.*DAFTARI_ADHAN //')" >> "$OUT/VERDICT.txt"
  else
    echo "$t: NO-DECISION-LOG" >> "$OUT/VERDICT.txt"
  fi
done
cat "$OUT/VERDICT.txt"

echo "=== الناتج ==="; ls -l "$OUT"
