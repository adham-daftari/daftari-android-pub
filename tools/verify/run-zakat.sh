#!/bin/bash
# حاسبة الزكاة: تيستات تنفيذية على المحرك النقي (بلا أندرويد، فبتتكومبايل لوحدها).
# الاستخدام: bash tools/verify/run-zakat.sh
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
J=${JAVA_HOME:-$HOME/build/jdk11}
KC=${KOTLINC:-$HOME/build/kotlinc/bin/kotlinc}
STD=$HOME/build/kotlinc/lib/kotlin-stdlib.jar
OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
"$KC" -J-Xmx500m -no-stdlib -classpath "$STD" -d "$OUT" \
  "$ROOT/app/src/main/java/com/daftari/app/zakat/Zakat.kt" "$HERE/ZakatTest.kt" 2>&1 | grep -E '^error:' && { echo "COMPILE_FAILED"; exit 2; }
"$J/bin/java" -cp "$OUT:$STD" ZakatTestKt
