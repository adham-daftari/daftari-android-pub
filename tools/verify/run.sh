#!/bin/bash
# يشغّل التيستات التنفيذية على كود الشجرة نفسه (مش نسخة منه).
# الاستخدام:  bash tools/verify/run.sh
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
J=${JAVA_HOME:-$HOME/build/jdk11}
KC=${KOTLINC:-$HOME/build/kotlinc/bin/kotlinc}
AJAR=${ANDROID_JAR:-$HOME/sdk/platforms/android-33/android.jar}
STD=$HOME/build/kotlinc/lib/kotlin-stdlib.jar
JSON=${JSON_JAR:-$HOME/build/json.jar}
[ -f "$JSON" ] || { echo "MISSING_JSON_JAR: $JSON"; exit 3; }
JAVA_SRC=$ROOT/app/src/main/java
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
"$KC" -J-Xmx700m -no-stdlib -classpath "$STD:$JSON:$AJAR" -d "$OUT" \
  "$HERE/Harness.kt" "$HERE/KhatmaStub.kt" "$HERE/CrashGuardStub.kt" "$HERE/TStub.kt" "$HERE/RStub.kt" \
  "$JAVA_SRC/com/daftari/sync/SyncPolicy.kt" \
  "$JAVA_SRC/com/daftari/app/ui/misc/PrefsDump.kt" \
  "$JAVA_SRC/com/daftari/app/library/KhatmaStore.kt" \
  "$JAVA_SRC/com/daftari/app/tools/ToolsBackup.kt" \
  "$JAVA_SRC/com/daftari/app/hifz/PracticeRanges.kt" \
  "$JAVA_SRC/com/daftari/app/ui/design/AppColors.kt" \
  "$JAVA_SRC/com/daftari/app/ui/design/ColorStudio.kt" \
  "$ROOT/app/src/test/java/com/daftari/app/ContrastTest.kt" 2>&1 | grep -E '^error:|error:' && { echo "COMPILE_FAILED"; exit 2; }
# شيم لـandroid.graphics.Color: android.jar بيرمي Stub! على red/green/blue
SHIM="$OUT/shim"; mkdir -p "$SHIM"
"$J/bin/javac" -encoding UTF-8 -d "$SHIM" "$HERE/shim/android/graphics/Color.java" || { echo "SHIM_COMPILE_FAILED"; exit 4; }
"$J/bin/java" -cp "$SHIM:$OUT:$STD:$JSON:$AJAR" HarnessKt
H=$?
echo "--- ContrastTest (نفس الملف اللي كان JUnit/Robolectric) ---"
"$J/bin/java" -cp "$SHIM:$OUT:$STD:$JSON:$AJAR" com.daftari.app.ContrastTest "$ROOT"
C=$?
exit $(( H + C ))
