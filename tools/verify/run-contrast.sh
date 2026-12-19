#!/bin/bash
# تباين أزواج (نص، خلفية) المستخدمة في الشجرة — تنفيذي على ColorStudio.contrastRatio.
set -u
HERE=$(cd "$(dirname "$0")" && pwd); ROOT=$(cd "$HERE/../.." && pwd)
J=${JAVA_HOME:-$HOME/build/jdk11}; KC=${KOTLINC:-$HOME/build/kotlinc/bin/kotlinc}
AJAR=${ANDROID_JAR:-$HOME/sdk/platforms/android-33/android.jar}; STD=$HOME/build/kotlinc/lib/kotlin-stdlib.jar
OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
cd "$ROOT" || exit 5
"$KC" -J-Xmx700m -no-stdlib -classpath "$STD:$AJAR" -d "$OUT" \
  "$HERE/Contrast.kt" "$HERE/RStub.kt" \
  app/src/main/java/com/daftari/app/ui/design/AppColors.kt \
  app/src/main/java/com/daftari/app/ui/design/ColorStudio.kt 2>&1 | grep -E 'error:' && { echo COMPILE_FAILED; exit 2; }
SHIM="$OUT/shim"; mkdir -p "$SHIM"
"$J/bin/javac" -encoding UTF-8 -d "$SHIM" "$HERE/shim/android/graphics/Color.java" || exit 4
"$J/bin/java" -cp "$SHIM:$OUT:$STD:$AJAR" ContrastKt
