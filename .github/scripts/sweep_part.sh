#!/usr/bin/env bash
# جزء واحد من جولة كل المسارات. الأسطر جوّه الـemulator-runner بتتنفّذ كل
# واحد في shell لوحده، فكل الخطوات هنا في ملف واحد وبيتنادى بسطر واحد.
set +e
PART="${1:-1}"
W="${GITHUB_WORKSPACE:-$PWD}"
adb install -r apk/app-debug.apk
echo "INSTALL_EXIT=$?"

# 18 ديسمبر 2026 (جولة 50376355617): QiblaFragment طلّع حوار صلاحية الموقع
# («Allow دفتري to access this device's location?») عند المسار الرابع، وقعد
# فوق الشاشة لآخر الجزء الأول — 159 مسار اتسجّلوا PROCESS_GONE والسبب الحوار،
# مش 159 وقوع. بنمنح الصلاحيات قبل الجولة عشان الشاشة تتقيس مش الحوار.
for P in android.permission.ACCESS_FINE_LOCATION \
         android.permission.ACCESS_COARSE_LOCATION \
         android.permission.POST_NOTIFICATIONS \
         android.permission.CAMERA \
         android.permission.RECORD_AUDIO \
         android.permission.BLUETOOTH_CONNECT \
         android.permission.BLUETOOTH_SCAN; do
  adb shell pm grant com.daftari.app27 "$P" 2>/dev/null && echo "GRANTED $P" || echo "GRANT_SKIP $P"
done
adb shell appops set com.daftari.app27 SYSTEM_ALERT_WINDOW allow 2>/dev/null
adb shell appops set com.daftari.app27 SCHEDULE_EXACT_ALARM allow 2>/dev/null
# 18 ديسمبر 2026: حوار «لكي يصل الأذان في وقته» (استثناء تحسين البطارية) مش
# بيتشال بـpm grant. بيتشال بالـdeviceidle whitelist. من غيره PrayerFragment
# بيتصوّر وفوقه حوار، والـuiautomator dump بيطلع نصوص الحوار مش الشاشة.
adb shell dumpsys deviceidle whitelist +com.daftari.app27 2>/dev/null && echo "BATTERY_WHITELIST=ok" || echo "BATTERY_WHITELIST=skip"
echo "GRANTS_DONE"

# 18 ديسمبر 2026: الإموليتور بيبدأ بلا موقع. شاشات القبلة والمواقيت بتقرا موقع،
# فبندّيها القاهرة (31.2357, 30.0444) عشان تتقاس على بيانات حقيقية مش على صفر.
adb emu geo fix 31.2357 30.0444 2>/dev/null && echo "GEO_FIX=ok" || echo "GEO_FIX=failed"
bash tools/verify/smoke-routes.sh \
  "tools/verify/routes-all-${PART}.txt" \
  "routes-shots-${PART}" \
  "routes-report-${PART}.csv"
echo "SWEEP_EXIT=$?"
exit 0
