#!/usr/bin/env bash
# ٢٨ ديسمبر ٢٠٢٦ — **بوابة نسخة التسليم نفسها: الـrelease المصغّر، مش الـdebug.**
#
# السبب (قرار Main ١:٢٢): إحنا كنا بنجرّب `app-debug` ونسلّم `release` مصغّر — وده
# بالظبط عيب ١٤ ديسمبر (نسخة بتتبعت ومحدش جرّبها). البوابة دي بتسطّب ملف الـrelease
# اللي R8 اشتغل عليه، بتفتحه، بتلمس شاشة قراءة من قاعدة البيانات (Room) وشاشة صوت
# (sherpa/onnx)، بتقعد ٥ دقايق، وبتحكم على الـlogcat: أي `FATAL EXCEPTION` أو
# `UnsatisfiedLinkError` أو `ClassNotFoundException` أو `NoSuchMethodError` = فشل.
#
# **قيود لازم تتقال:** الإيموليتور x86_64، فبيتركب عليه ملف `x86_64` من نفس بناء
# الـrelease. الكود المصغّر هو نفسه في الملفين؛ اللي بيختلف المكتبات الأصلية.
set +e
OUT=gate
mkdir -p "$OUT"
# ٢٨ ديسمبر ٢٠٢٦ — **اسم الحزمة بيتقرا من الـAPK نفسه، مش من نص مكتوب بالإيد.**
# العيب اللي وقع في رن 52194358709: الـrelease بيتبني بـDAFTARI_APP_ID=com.daftari.app27،
# والسكربت كان بيفتح com.daftari.app — حزمة مش مسطبة. فـam start فشل، والشاشة فضلت
# اللانشر، والـdump طلع نصوص اللانشر (Email | Gallery | WALLPAPERS)، وpidof رجع فاضي
# فالبوابة قالت «وقع» وهو ما اتفتحش أصلاً.
# الملفات بتبقى في مخرجات البناء جنب الجوب؛ وبنقبل `apk/` كمان لو اتنسخ.
APK=$(ls app/build/outputs/apk/release/*x86_64*.apk 2>/dev/null | head -1)
[ -n "$APK" ] || APK=$(ls apk/*x86_64*release*.apk 2>/dev/null | head -1)
[ -n "$APK" ] || APK=$(ls app/build/outputs/apk/release/*.apk 2>/dev/null | head -1)
[ -n "$APK" ] || APK=$(ls apk/*.apk 2>/dev/null | head -1)
echo "GATE_APK=$APK"
echo "GATE_APK_BYTES=$(stat -c %s "$APK" 2>/dev/null)"

AAPT=$(ls "${ANDROID_HOME:-/usr/local/lib/android/sdk}"/build-tools/*/aapt2 2>/dev/null | sort | tail -1)
APK_PKG=""
if [ -n "${AAPT:-}" ] && [ -n "$APK" ]; then
  APK_PKG=$("$AAPT" dump badging "$APK" 2>/dev/null | sed -n "s/^package: name='\([^']*\)'.*/\1/p" | head -1)
fi
PKG="${PKG:-$APK_PKG}"
[ -n "${PKG:-}" ] || PKG="com.daftari.app"
# ٢٨ ديسمبر ٢٠٢٦ — **الـActivity بتيجي من badging كمان، مش `$PKG/.MainActivity`.**
# العيب التاني في نفس البوابة: applicationId بقى com.daftari.app27 والكلاس لسه
# com.daftari.app.MainActivity. فـ`com.daftari.app27/.MainActivity` بتتفسّر
# com.daftari.app27.MainActivity — مفيش الكلاس ده، فالتطبيق ما بيفتحش خالص
# (GATE_FOREGROUND pid=none fg=0) من غير أي كراش.
LAUNCH=""
if [ -n "${AAPT:-}" ] && [ -n "$APK" ]; then
  LAUNCH=$("$AAPT" dump badging "$APK" 2>/dev/null | sed -n "s/^launchable-activity: name='\([^']*\)'.*/\1/p" | head -1)
fi
ACT="${ACT:-${LAUNCH:-$PKG/.MainActivity}}"
# ٢٨ ديسمبر ٢٠٢٦ — **`am start -n` عايز `<حزمة>/<كلاس>`.** بعد ما الـActivity بقت
# بتتقرا من badging، بقت كلاس لوحده (`com.daftari.app.MainActivity`) فالأمر رجع
# `IllegalArgumentException: Bad component name` في رن 52201932899. فبنركّب الاسم.
echo "GATE_ACT=$PKG/$ACT (من الـAPK: ${LAUNCH:-غير معروف})"
echo "GATE_PKG=$PKG (من الـAPK: ${APK_PKG:-غير معروف})"

# ٢٨ ديسمبر ٢٠٢٦ — **مفيش `adb root` هنا.** رن 52188728928 وقع بـ
# «could not connect to TCP port 5554: Connection refused» بعد ما `adb root` أعاد
# تشغيل adbd. التطبيق بقى بياخد منطقة المدينة من `Prefs.cityTz` مش من توقيت الجهاز،
# فمش محتاجين نغيّر منطقة الإيميولاتور في البوابة دي أصلاً — بنسجّلها وبس.
for i in $(seq 1 30); do adb devices | grep -q "device$" && break; sleep 2; done
adb wait-for-device
echo "GATE_DEVICE_TZ=$(adb shell getprop persist.sys.timezone | tr -d '\r')"
echo "GATE_TZ=$(adb shell getprop persist.sys.timezone | tr -d '\r')"
echo "GATE_API=$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
echo "GATE_DEVICE_DATE=$(adb shell date | tr -d '\r')"

adb logcat -c >/dev/null 2>&1 || true
adb install -r -g "$APK" > "$OUT/install.txt" 2>&1
INSTALL_RC=$?
echo "GATE_INSTALL_RC=$INSTALL_RC" | tee -a "$OUT/install.txt"
cat "$OUT/install.txt"
[ "$INSTALL_RC" -eq 0 ] || { echo "GATE_VERDICT=FAIL_INSTALL"; echo "GATE_VERDICT=FAIL_INSTALL" > "$OUT/VERDICT.txt"; exit 1; }

for perm in android.permission.ACCESS_FINE_LOCATION android.permission.POST_NOTIFICATIONS \
            android.permission.READ_MEDIA_AUDIO android.permission.RECORD_AUDIO; do
  adb shell pm grant "$PKG" "$perm" >/dev/null 2>&1 || true
done

# ٢٨ ديسمبر ٢٠٢٦ — **كل مسار من عملية جديدة.** قبل كده الأربع مسارات كانوا
# بيدخلوا على تطبيق شغّال، و`am start` كان بيطبع «Activity not started, its current
# task has been brought to the front» ويجمّد الشاشة زي ما هي — فأربع لقطات طلعت
# نفس الشاشة ومحدش عرف (رن 52225101168). دلوقتي: force-stop قبل كل مسار، فكل
# لقطة إقلاع بارد لشاشة واحدة بعينها، وسطر DAFTARI_ROUTE في اللوج بيقول إيه اللي فتح.
open_route() {
  local name="$1" route="$2"
  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
  sleep 1
  adb shell am start -n "$PKG/$ACT" --es route "$route" --ez no_tick true > "$OUT/am-$name.txt" 2>&1
  if grep -qiE "Error|does not exist" "$OUT/am-$name.txt"; then cat "$OUT/am-$name.txt"; fi
  sleep 6
  adb exec-out screencap -p > "$OUT/$name.png" 2>/dev/null || true
  adb shell uiautomator dump "/sdcard/$name.xml" >/dev/null 2>&1
  adb pull "/sdcard/$name.xml" "$OUT/$name.xml" >/dev/null 2>&1 || true
  adb logcat -d -s DAFTARI_ROUTE:V > "$OUT/route-$name.txt" 2>&1 || true
  echo "GATE_OPEN $name route=$route"
  grep -h "DAFTARI_ROUTE" "$OUT/route-$name.txt" 2>/dev/null | tail -2 | sed "s/^/GATE_ROUTE $name: /" || true
}

open_route tools-hub ToolsHub
open_route library LibraryFragment
open_route mushaf MushafFragment
open_route tasmee-voice TasmeeVoiceScreen
open_route doors DoorsGridFragment

# ٢٨ ديسمبر ٢٠٢٦ — **أربع مسارات لازم يطلعوا أربع شاشات.** اللي كان بيحصل: اللقطات
# كلها متطابقة بايت-بايت ومحدش لاحظ. المقارنة على نص الـuiautomator، مش على حجم الملف.
DISTINCT=$(python3 - "$OUT" <<'PYX'
import sys, re, os, pathlib
out = pathlib.Path(sys.argv[1])
def texts(n):
    p = out / (n + '.xml')
    if not p.exists(): return None
    s = p.read_text('utf-8', errors='ignore')
    t = [x for x in re.findall(r'text="([^"]+)"', s) if x.strip()]
    return tuple(t[:12])
base = texts('tools-hub')
if base is None:
    print('NO_BASE'); raise SystemExit
diff = 0
for n in ('library', 'mushaf', 'tasmee-voice'):
    t = texts(n)
    if t is not None and t != base: diff += 1
print(diff)
PYX
)
echo "GATE_ROUTE_DISTINCT=${DISTINCT:-0}/3" | tee -a "$OUT/VERDICT.txt"
if [ "${DISTINCT:-0}" -lt 3 ]; then
  echo "GATE_ROUTE_FIX=FAIL — مسارات مختلفة طلعت نفس الشاشة" | tee -a "$OUT/VERDICT.txt"
  ROUTE_FAIL=1
else
  echo "GATE_ROUTE_FIX=OK — كل مسار فتح شاشة مختلفة" | tee -a "$OUT/VERDICT.txt"
  ROUTE_FAIL=0
fi

# ٠) التطبيق لازم يكون اتفتح فعلًا: العملية موجودة والشاشة في المقدمة.
PID_START=$(adb shell pidof "$PKG" | tr -d '\r')
# ٢٨ ديسمبر ٢٠٢٦ — **API 26 مابيعرفش `topResumedActivity`** (ده اسم أحدث)، بيكتب
# `mResumedActivity`. رن 52205003731: العملية كانت عايشة (pid=2949) والفحص قال fg=0
# فالبوابة حكمت FAIL — عيب في الفحص مش في التطبيق. بنقبل الاسمين.
FG_START=$(adb shell dumpsys activity activities 2>/dev/null | grep -ciE "(topResumedActivity|mResumedActivity).*$PKG" || true)
echo "GATE_FOREGROUND pid=${PID_START:-none} fg=${FG_START:-0}" | tee -a "$OUT/VERDICT.txt"
if [ -z "$PID_START" ] || [ "${FG_START:-0}" = "0" ]; then
  echo "GATE_VERDICT=FAIL_NOT_LAUNCHED — الحزمة $PKG ما وصلتش للمقدمة" | tee -a "$OUT/VERDICT.txt"
  adb logcat -d > "$OUT/logcat.txt" 2>&1 || true
  exit 1
fi

# ٢٨ ديسمبر ٢٠٢٦ — **الدليل مش RC=0** (طلب Main ٣:٥٢): اسم الـactivity المستأنفة،
# ولقطة بعد ٨ ثواني، وأول ٣ سطور من أي crash. البوابة دي اتصلحت تلات مرات والغلط
# كان فيها هي — فدلوقتي لازم تثبت إنها فتحت التطبيق نفسه.
RESUMED=$(adb shell dumpsys activity activities 2>/dev/null | grep -iE "mResumedActivity|topResumedActivity" | head -2)
echo "GATE_RESUMED=$RESUMED" | tee -a "$OUT/VERDICT.txt"
echo "$RESUMED" > "$OUT/resumed.txt"
sleep 8
adb exec-out screencap -p > "$OUT/after-open.png" 2>/dev/null || true
PID_8=$(adb shell pidof "$PKG" | tr -d '\r')
echo "GATE_PID_8S=${PID_8:-none}" | tee -a "$OUT/VERDICT.txt"
FIRST_CRASH=$(adb logcat -d -b crash 2>/dev/null | head -3)
echo "GATE_CRASH_HEAD=${FIRST_CRASH:-مفيش}" | tee -a "$OUT/VERDICT.txt"

# ٢٨ ديسمبر ٢٠٢٦ — **التحكم السالب**: لو NEGATIVE_CONTROL=1 بنوقف العملية بنفسنا
# بعد الفتح. بوابة بتعدّي على نسخة مكسورة مش بوابة. ده يثبت إن كشف «وقع» شغال.
if [ "${NEGATIVE_CONTROL:-0}" = "1" ]; then
  echo "GATE_NEGATIVE_CONTROL=force-stop after open" | tee -a "$OUT/VERDICT.txt"
  adb shell am force-stop "$PKG" >/dev/null 2>&1 || true
fi

# ١) Room: الشاشة اللي بتقرأ من قاعدة البيانات لازم تبقى فيها نصوص، مش شاشة خطأ.
for f in library mushaf; do
  TEXTS=$(python3 - "$OUT/$f.xml" <<'PYX'
import sys,re,os
p=sys.argv[1]
if not os.path.exists(p): print('NO_XML'); raise SystemExit
s=open(p,encoding='utf-8',errors='ignore').read()
t=re.findall(r'text="([^"]+)"',s)
print(' | '.join([x for x in t if x.strip()][:6]))
PYX
)
  echo "GATE_TEXTS $f=$TEXTS" | tee -a "$OUT/VERDICT.txt"
done

# ٢) المكتبات الأصلية: تحميل sherpa/onnxruntime لازم ينجح.
if adb logcat -d | grep -qiE "UnsatisfiedLinkError|dlopen failed|couldn't find \"lib"; then
  echo "GATE_NATIVE=FAIL" | tee -a "$OUT/VERDICT.txt"
  adb logcat -d | grep -iE "UnsatisfiedLinkError|dlopen failed" | head -5 > "$OUT/native-fail.txt"
else
  echo "GATE_NATIVE=OK" | tee -a "$OUT/VERDICT.txt"
fi
grep -qiE "sherpa|onnxruntime" <(adb logcat -d) && echo "GATE_NATIVE_MENTION=yes" | tee -a "$OUT/VERDICT.txt"

# ٣) خمس دقايق مراقبة.
ELAPSED=0
DWELL="${DWELL_SECONDS:-300}"
CRASHED=no
while [ "$ELAPSED" -lt "$DWELL" ]; do
  sleep 60
  ELAPSED=$((ELAPSED+60))
  P=$(adb shell pidof "$PKG" | tr -d '\r')
  FG=$(adb shell dumpsys activity activities 2>/dev/null | grep -ciE "(topResumedActivity|mResumedActivity).*$PKG" || true)
  echo "GATE_DWELL t=${ELAPSED}s pid=${P:-none} fg=${FG:-0}"
  if [ -z "$P" ]; then CRASHED=yes; break; fi
done

adb logcat -d -b crash > "$OUT/crash.txt" 2>&1 || true
adb logcat -d > "$OUT/logcat.txt" 2>&1 || true
FATAL=$(grep -c "FATAL EXCEPTION" "$OUT/crash.txt" 2>/dev/null || echo 0)
REFLECT=$(grep -cE "ClassNotFoundException|NoSuchMethodError|NoClassDefFoundError|UnsatisfiedLinkError" "$OUT/logcat.txt" 2>/dev/null || echo 0)
echo "GATE_CRASHED=$CRASHED"
echo "GATE_FATAL_LINES=$FATAL"
echo "GATE_REFLECTION_ERRORS=$REFLECT"
{
  echo "GATE_CRASHED=$CRASHED"
  echo "GATE_FATAL_LINES=$FATAL"
  echo "GATE_REFLECTION_ERRORS=$REFLECT"
  echo "GATE_APK=$APK"
} >> "$OUT/VERDICT.txt"

if [ "$CRASHED" = "yes" ] || [ "$FATAL" -gt 0 ] || [ "$REFLECT" -gt 0 ]; then
  echo "GATE_VERDICT=FAIL" | tee -a "$OUT/VERDICT.txt"
  exit 1
fi
if [ "${ROUTE_FAIL:-0}" = "1" ]; then
  echo "GATE_VERDICT=FAIL_ROUTES — المسارات مش بتفتح شاشات مختلفة" | tee -a "$OUT/VERDICT.txt"
  exit 1
fi
echo "GATE_VERDICT=PASS" | tee -a "$OUT/VERDICT.txt"
exit 0
