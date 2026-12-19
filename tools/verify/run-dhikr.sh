#!/usr/bin/env bash
# منطق عدّ الأذكار: JVM نقي، بلا أندرويد وبلا جهاز.
set -u
here="$(cd "$(dirname "$0")" && pwd)"; root="$(cd "$here/../.." && pwd)"
KC="${KC:-$HOME/build/kotlinc/bin/kotlinc}"
OUT="${OUT:-/tmp/daftari-verify-dhikr}"; rm -rf "$OUT"; mkdir -p "$OUT"
"$KC" -nowarn -jvm-target 11 "$root/app/src/main/java/com/daftari/app/library/DhikrCount.kt" "$root/app/src/main/java/com/daftari/app/library/DhikrCounts.kt" "$here/DhikrCountTest.kt" -include-runtime -d "$OUT/t.jar" || { echo "RESULT pass=0 fail=compile"; exit 1; }
java -Dfile.encoding=UTF-8 -jar "$OUT/t.jar"
