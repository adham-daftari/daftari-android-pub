#!/bin/bash
# هارنس إقلاع Robolectric — يشغّل DaftariApp.onCreate و MainActivity.onCreate على JVM.
# المتطلبات (تنزيل مرة واحدة): /tmp/rl/lib/*.jar (Robolectric 4.11.1 + تبعياتها)،
# /tmp/rl/deps/android-all-instrumented-13-robolectric-9030017-i4.jar، junit 4.13.2.
# الاستخدام: run.sh <testclass> [extra -D...]
set -u
T=${1:?testclass}; shift || true
CP=$(printf '%s:' /tmp/rl/lib/*.jar)
APP="/tmp/fix2/fix.jar:/tmp/inc/merged.jar:/tmp/rgen/R.jar:/tmp/m8/room.jar:$(cat /tmp/manual-build/rt.cp)"
exec "$HOME/build/jdk11/bin/java" -Xmx1500m -cp "/tmp/rl/test:$CP$APP:/tmp/rl/deps/android-all-instrumented-13-robolectric-9030017-i4.jar" \
  -Drobolectric.offline=true -Drobolectric.dependency.dir=/tmp/rl/deps -Drobolectric.logging=stdout \
  -Drobolectric.resourcesMode=binary -Dandroid_merged_manifest=/tmp/rl/res/AndroidManifest.xml \
  -Dandroid_resource_apk=/downloads/daftari-probe-3.apk "$@" org.junit.runner.JUnitCore "$T"
