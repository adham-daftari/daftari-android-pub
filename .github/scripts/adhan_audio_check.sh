#!/usr/bin/env bash
# ١٩ ديسمبر ٢٠٢٦ — إذن الشاشة الكاملة والصوت على أندرويد ١٤+. نسخة ٣.
# خمس حالات: إذن مرفوض · إذن مقبول · صامت · عدم إزعاج · عدم إزعاج + override.
#
# ليه اتغيرت تاني (النسخة ٢ خلّصت «نجاح» وفشلت في حاجتين):
#   ١) الشاشة الكاملة (FSI) مش بتفتح والتليفون صاحي ومفتوح — أندرويد بيفتحها
#      والشاشة مقفولة. فكل لقطات النسخة ٢ كانت للانشر، وده مش فشل تطبيق.
#   ٢) `cmd audio set-ringer-mode silent` مارجعش خطأ بس الرنّر فضل عادي،
#      فحالة الصامت اتسجلت mayRing=true وهي أصلًا مش مكتومة. بقت بتتحقق وتتكتب UNVERIFIED.
#   ٣) لوج الحالة كان بياخد أقدم سطر من نافذة مشتركة. بقى logcat -c قبل كل حالة.
set +e
OUT=audio-check; mkdir -p "$OUT"; : > "$OUT/VERDICT.txt"

adb wait-for-device
adb install -r apk/*.apk 2>&1 | tail -2
adb root >/dev/null 2>&1 || true
sleep 2; adb wait-for-device || true
adb shell settings put system screen_off_timeout 600000 >/dev/null 2>&1 || true

SDK=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
echo "SDK=$SDK" | tee "$OUT/sdk.txt"
if [ "$SDK" -ge 33 ] 2>/dev/null; then adb shell pm grant com.daftari.app27 android.permission.POST_NOTIFICATIONS 2>&1 | tail -1; fi
adb shell am force-stop com.android.permissioncontroller >/dev/null 2>&1
adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
for u in 0 current; do
  adb shell settings put --user "$u" secure enabled_notification_policy_access_packages com.daftari.app27 >/dev/null 2>&1
done
adb shell dumpsys notification --noredact 2>/dev/null | grep -i "policy access" | head -3 > "$OUT/policy-access.txt"

APP_DIR=$(adb shell run-as com.daftari.app27 pwd 2>/dev/null | tr -d '\r')
echo "APP_DIR=$APP_DIR" > "$OUT/seed-audio.txt"

# الـprefs: مفيش اختيار صوت — عشان مسار الرجوع لأذان التطبيق المضمّن هو اللي يتجرب.
# وmode_* = full عشان القناة تبقى adhan_full (صوت) مش قناة اهتزاز.
write_prefs() { # $1 = override on/off
  python3 - "$1" <<'PY' > /tmp/daftari.xml
import sys
override = sys.argv[1]
rows = [
    "<boolean name=\"batteryDialogShown\" value=\"true\" />",
    "<int name=\"themeMode\" value=\"1\" />",
    "<int name=\"adhanVolume\" value=\"100\" />",
    "<string name=\"sheikhsJson\">[]</string>",
]
for p in ["الفجر", "الظهر", "العصر", "المغرب", "العشاء"]:
    rows.append("<string name=\"mode_%s\">full</string>" % p)
    rows.append("<string name=\"achoice_%s\">default</string>" % p)
if override == "on":
    rows.append("<boolean name=\"adhan_ring_silent\" value=\"true\" />")
print("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>")
print("<map>")
for r in rows: print("    " + r)
print("</map>")
PY
  adb push /tmp/daftari.xml /data/local/tmp/daftari.xml >/dev/null 2>&1
  adb shell "run-as com.daftari.app27 sh -c 'cat /data/local/tmp/daftari.xml > shared_prefs/daftari.xml'" >/dev/null 2>&1
}

ringer_mode() { adb shell dumpsys audio 2>/dev/null | grep -i "ringer mode:" | head -1 | sed 's/.*: *//'; }
zen_mode()   { adb shell dumpsys audio 2>/dev/null | grep -o "zen mode:[A-Z_]*" | head -1; }

snap() { # $1 = tag
  adb shell dumpsys activity activities 2>/dev/null | grep -E 'mResumedActivity|topResumedActivity' | head -2 > "$OUT/$1-activity.txt"
  adb shell dumpsys notification --noredact 2>/dev/null > "$OUT/$1-notif-full.txt"
  grep -E "NotificationRecord.*daftari|AppSettings: com.daftari.app27|mBypassDnd=true" "$OUT/$1-notif-full.txt" | head -6 > "$OUT/$1-notif.txt"
  grep -oE "mId='adhan[^']*'[^}]*mImportance=[0-9]+[^}]*mSound=[^,]*" "$OUT/$1-notif-full.txt" | head -4 > "$OUT/$1-channels.txt"
  adb shell dumpsys audio 2>/dev/null | grep -E 'STREAM_ALARM|AudioFocus|Audio Focus|usage=USAGE_|streamVolume|zen mode|Ringer mode' | head -30 > "$OUT/$1-audio.txt"
  adb shell dumpsys media.audio_flinger 2>/dev/null | grep -E 'Tracks of which|active' | head -6 > "$OUT/$1-flinger.txt"
  # ٢٠ ديسمبر ٢٠٢٦ — `ADHAN_PLAY` هو **الدليل الوحيد على الصوت**: `service_start accepted=true`
  # معناها الخدمة قبلت الطلب بس. لازم السطر ده معاه `state=started` و`dur=` موجب.
  # ٢٣ ديسمبر ٢٠٢٦ — **`-t 900` كان بيقصّ الدليل.** الجولة اللي فاتت طلعت كل الحالات الست
  # `play=NO-STARTED-LINE — الصوت مش مقيس`، بينما `deny-fsi-log.txt` فيه سطور تشغيل حقيقية
  # (`swap=1 … at_ms=9088` و`decode slot=2`) — يعني الصوت اشتغل، وسطّر `ADHAN_PLAY
  # state=started` كان أقدم من آخر ٩٠٠ سطر فاتشال مع القص. الحكم مايتقاسش بنافذة قصيرة:
  # بنقرا البَفّر كله (مفضل من `logcat -c`) ونسجّل الكل، والحكم بيقرا من الملف الكامل.
  adb logcat -d 2>/dev/null | grep -E 'DAFTARI_ADHAN|ADHAN_PLAY' > "$OUT/$1-log-all.txt"
  tail -40 "$OUT/$1-log-all.txt" > "$OUT/$1-log.txt"
  adb logcat -d 2>/dev/null | grep -E 'ForegroundServiceStartNotAllowed|ForegroundServiceDidNotStart|AndroidRuntime.*(FATAL|daftari)|SecurityException' | grep -v 'Background started FGS: Allowed' | tail -6 > "$OUT/$1-crash.txt"
  adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null
  echo "--- $1 ---"; cat "$OUT/$1-activity.txt" "$OUT/$1-log.txt" "$OUT/$1-crash.txt"
}

# الرن من منبّه حقيقي جوه التطبيق، مش am broadcast: البرودكاست من الشل مابيديش
# استثناء بدء خدمة أمامية (uidState: TRNB) فكان بيقول «الصوت ممنوع» بسبب الهارنس.
fire() { adb shell am broadcast -n com.daftari.app27/com.daftari.app.prayer.AdhanReceiver --es prayer المغرب --es kind schedtest --ei secs 6 >/dev/null 2>&1; sleep 9; }

lock()   { adb shell input keyevent 26 >/dev/null 2>&1; sleep 1; }
unlock() { adb shell input keyevent 224 >/dev/null 2>&1; adb shell wm dismiss-keyguard >/dev/null 2>&1; sleep 1; }

state() { # $1 = tag
  adb logcat -c >/dev/null 2>&1
  adb shell am force-stop com.daftari.app27 >/dev/null 2>&1; sleep 1
  # ٢٣ ديسمبر ٢٠٢٦ — **حالة `restart` كانت بتطلع `NO-STARTED-LINE` ومفيش ولا سطر في اللوج.**
  # `am force-stop` بيحط التطبيق في «stopped state»، والبث الصريح مش بيتسلّم لتطبيق في الحالة
  # دي. فبنفتح التطبيق مرة ونرجّعه للخلفية قبل البث — مش تخفيف للحكم، ده تصحيح للهارنس:
  # اللي بنقيسه هو «الأذان بيرن ولا لأ»، مش «البث بيوصل لتطبيق مقفول».
  adb shell am start -n com.daftari.app27/com.daftari.app.MainActivity >/dev/null 2>&1; sleep 3
  adb shell input keyevent 3 >/dev/null 2>&1; sleep 1
  lock
  echo "$1: ringer=$(ringer_mode) $(zen_mode)" >> "$OUT/VERDICT.txt"
  fire; snap "$1"; unlock
}

# ١) الإذن مرفوض — المفروض إشعار عالي بصوته ومفيش شاشة
write_prefs off
adb shell appops set com.daftari.app27 USE_FULL_SCREEN_INTENT deny >/dev/null 2>&1
state deny-fsi

# ٢) الإذن مقبول — المفروض الشاشة تطلع
adb shell appops set com.daftari.app27 USE_FULL_SCREEN_INTENT allow >/dev/null 2>&1
state allow-fsi

# ٣) صامت — لازم الرنّر يبقى SILENT فعلًا، وإلا الحالة UNVERIFIED
adb shell cmd audio set-ringer-mode silent >/dev/null 2>&1
sleep 1
state silent
adb shell cmd audio set-ringer-mode normal >/dev/null 2>&1

# ٤) عدم إزعاج
adb shell cmd notification set_dnd on >/dev/null 2>&1 || adb shell settings put global zen_mode 1 >/dev/null 2>&1
sleep 1
state dnd

# ٥) عدم إزعاج + الـoverride مفتوح
write_prefs on
state dnd-override
adb shell cmd notification set_dnd off >/dev/null 2>&1 || adb shell settings put global zen_mode 0 >/dev/null 2>&1

# ٦) بعد إعادة تشغيل الموبايل — هل الإذان لسه بيرن؟ (البث المسجل لازم يفضل بعد الريبوت)
# ٢٠ ديسمبر ٢٠٢٦ — الحالة دي ما كانتش موجودة، وهي اللي بتكشف لو الـreceiver ضاع بعد الريبوت.
adb reboot >/dev/null 2>&1
adb wait-for-device >/dev/null 2>&1
# استنى البوت يكتمل (sys.boot_completed=1) — بحد أقصى ~٩٠ ثانية
for i in $(seq 1 45); do
  bc=$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
  [ "$bc" = "1" ] && break
  sleep 2
done
sleep 20
write_prefs on
adb shell appops set com.daftari.app27 USE_FULL_SCREEN_INTENT allow >/dev/null 2>&1
# ٢٣ ديسمبر ٢٠٢٦ — دليل مستقل عن الهارنس: هل منبّهات التطبيق رجعت بعد البوت؟
# 24 Dec 2026 - the count alone is not evidence. dumpsys alarm mentions the same
# alarm in several sections (RTC / Pending alarm batches / Past-due), so "12 lines"
# is not "12 alarms". Save the full dump so each alarm can be read by type, time and
# tag; the count stays only as a quick comparison.
adb shell dumpsys alarm 2>/dev/null > "$OUT/restart-alarms-full.txt"
grep -c 'com.daftari.app27' "$OUT/restart-alarms-full.txt" > "$OUT/restart-alarms.txt"
echo "restart: alarms_after_boot=$(cat "$OUT/restart-alarms.txt" 2>/dev/null)" >> "$OUT/VERDICT.txt"
state restart

# الحكم: لكل حالة — الشاشة، سطر القرار، الـcrash، والصوت الحي
for t in deny-fsi allow-fsi silent dnd dnd-override restart; do
  {
    if grep -q "com.daftari.app27" "$OUT/$t-activity.txt" 2>/dev/null; then echo "$t: screen=APP"; else echo "$t: screen=not-app"; fi
    # ٢٠ ديسمبر ٢٠٢٦ — دليل الصوت: `ADHAN_PLAY state=started dur=<موجب>`. أي حالة بلا السطر ده = UNMEASURED.
    if grep -qE 'ADHAN_PLAY.*state=started' "$OUT/$t-log-all.txt" 2>/dev/null; then
      echo "$t: play=$(grep -E 'ADHAN_PLAY.*state=started' "$OUT/$t-log.txt" | tail -1 | sed 's/.*ADHAN_PLAY: //')"
    else
      echo "$t: play=NO-STARTED-LINE — الصوت مش مقيس"
    fi
    if grep -q "mayRing=" "$OUT/$t-log-all.txt" 2>/dev/null; then echo "$t: $(grep 'decide' "$OUT/$t-log.txt" | tail -1 | sed 's/.*DAFTARI_ADHAN: //')"; else echo "$t: NO-DECISION-LOG"; fi
    if grep -q "file=" "$OUT/$t-log-all.txt" 2>/dev/null; then echo "$t: $(grep 'file=' "$OUT/$t-log.txt" | tail -1 | sed 's/.*DAFTARI_ADHAN: //')"; else echo "$t: NO-FILE-LOG"; fi
    # ٢٠ ديسمبر ٢٠٢٦ — `AdhanPlayService` كان في فلتر الأعطال، فسطر
    # «Background started FGS: Allowed … AdhanPlayService» كان بيتقرا **عطل**.
    # خمس حالات اتصنّفت «مرفوضة» وهي مرفوضة في الأداة بس. الفلتر بقى على الأعطال
    # الحقيقية، و«Allowed» مستثنى بالنص.
    if [ -s "$OUT/$t-crash.txt" ]; then echo "$t: CRASH $(head -2 "$OUT/$t-crash.txt" | tr -s ' ')"; else echo "$t: no-crash"; fi
    # الثواني اللي الصوت رنّ فيها فعلًا (مكتوبة من التطبيق وقت الإيقاف) — مش استنتاج.
    echo "$t: $(grep -o 'played_ms=[0-9-]* pos_ms=[0-9-]*' "$OUT/$t-log-all.txt" 2>/dev/null | tail -1 | sed 's/^/played /')"
    echo "$t: $(grep -c 'schedtest at=' "$OUT/$t-log.txt") alarm-lines"
    cat "$OUT/$t-channels.txt" 2>/dev/null | sed "s/^/$t: chan /"
    echo "$t: flinger=$(head -1 "$OUT/$t-flinger.txt" | tr -s ' ')"
    echo "$t: $(grep -o 'channel=[a-z_]*' "$OUT/$t-notif.txt" | head -1) $(grep -o 'importance=[0-9]*' "$OUT/$t-notif.txt" | head -1)"
  } >> "$OUT/VERDICT.txt"
done
cat "$OUT/VERDICT.txt"

echo "=== الناتج ==="; ls -l "$OUT"
