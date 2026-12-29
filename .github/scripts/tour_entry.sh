#!/usr/bin/env bash
# ٢٩ ديسمبر ٢٠٢٦ — مدخل تسجيل جولة الفيديو. الملف ده بيتنادى بسطر واحد من الوركفلو
# (الـscript بتاع emulator-runner بيتقسم لسطور لو كانت متعددة، فالمتغيّرات بتضيع).
set -uo pipefail
cd "${GITHUB_WORKSPACE:-.}" || true
APK=$(find apk -name "*.apk" | head -1)
echo "TOUR_APK=$APK"
[ -n "$APK" ] || { echo "TOUR_FAIL no apk"; exit 1; }
adb start-server >/dev/null 2>&1 || true
adb wait-for-device
adb install -r -g "$APK" || adb install -r "$APK"
echo "TOUR_INSTALLED=$(adb shell pm list packages | grep -c daftari)"
export OUT=/tmp/tour
export DUR="${DUR:-70}"
bash .github/scripts/app_tour_video.sh
