#!/usr/bin/env bash
# manual-build.sh — بناء APK موقَّع من غير gradle، بخطوات مقاسة على جهاز ٢ جيجا.
#
#   ./manual-build.sh              # المسار كامل: prep → kotlinc → javac → d8 → تغليف وتوقيع
#   ./manual-build.sh --from d8    # يبدأ من خطوة معيّنة (prep | kotlinc | javac | d8 | package)
#
# الأرقام المقاسة (١٧ ديسمبر ٢٠٢٦، ١ نواة، ١٩٩٢ ميجا):
#   prep (موارد + R.jar + ViewBinding + BuildConfig + kapt) = ~٤ دقايق
#   kotlinc ٥٦٧ ملف = ٢٦٣ ثانية، RSS ذروة ١.٧ جيجا
#   javac ٦ ملفات Room _Impl = ٤ ثواني، ١١٤ كلاس
#   d8 ٧٠ مدخل = ٧٦ ثانية، dexين ١٤.٥ ميجا (multidex تلقائي)
#   تغليف + zipalign + apksigner = ~٣٥ ثانية (الأصول ٤٦٣ ميجا → APK ١٧٦ ميجا)
#
# ستة مصايد، كل واحدة كلّفت محاولة فاشلة — متشيلهاش:
#   ١) الكلاسpath من gradle: :app:dependencies --configuration releaseRuntimeClasspath.
#      «كل jar في الكاش» بيدخّل bundletool وأدوات البناء → d8 بيرفض الملف.
#   ٢) AAR كلاساتها في transforms-3/*/jars/classes.jar، مش في modules-2.
#   ٣) التوحيد بـ-jvm بس، مش -ktx: annotation-jvm بديل annotation، لكن core-ktx مش بديل core.
#   ٤) View Binding المولَّد لازم يدخل كـsources: generated/data_binding_base_class_source_out/release/out
#   ٥) d8 بيرفض المجلدات — لازم jar.
#   ٦) aapt2 مش محتاج: intermediates/processed_res/release/out/resources-release.ap_
#      هو base APK جاهز (فيه المانيفست المترجم وresources.arsc وres/).
set -uo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.." || exit 1

BT="${ANDROID_BUILD_TOOLS:-$HOME/sdk/build-tools/33.0.2}"
AJ="${ANDROID_JAR:-$HOME/sdk/platforms/android-33/android.jar}"
KOTLINC="${KOTLINC:-$HOME/build/kotlinc/bin/kotlinc}"
JAVAC="${JAVAC:-$HOME/build/jdk11/bin/javac}"
JAR="${JAR:-$HOME/build/jdk11/bin/jar}"
GRADLE="${GRADLE:-$HOME/build/gradle-7.6.3/bin/gradle}"
OUT="${MANUAL_BUILD_OUT:-/tmp/manual-build}"
FROM=prep
[ "${1:-}" = "--from" ] && FROM="${2:-prep}"

want() {
  local order=(prep kotlinc javac d8 package) i s=0
  for i in "${!order[@]}"; do [ "${order[$i]}" = "$FROM" ] && s=$i; done
  for i in "${!order[@]}"; do [ "${order[$i]}" = "$1" ] && [ "$i" -ge "$s" ] && return 0; done
  return 1
}

mkdir -p "$OUT"

build_cp() {
  "$GRADLE" --no-daemon --offline --console=plain \
    :app:dependencies --configuration releaseRuntimeClasspath > "$OUT/deps.log" 2>&1 || return 1
  python3 "$(dirname "${BASH_SOURCE[0]}")/runtime-classpath.py" "$OUT"
}

# ---------------------------------------------------------------- ٠) prep
# على شجرة نضيفة مفيش app/build. الخطوات دي بتولّد اللي المسار اليدوي بيعتمد عليه:
# resources-release.ap_ + R.txt + R.jar + كلاسات View Binding + BuildConfig + كلاسات Room.
if want prep; then
  echo "== prep (gradle intermediates)"
  S=$(date +%s)
  "$GRADLE" --no-daemon --offline --console=plain \
    :app:processReleaseResources :app:dataBindingGenBaseClassesRelease \
    :app:generateReleaseBuildConfig :app:kaptReleaseKotlin \
    > "$OUT/prep.log" 2>&1 || { echo "PREP_FAIL"; tail -15 "$OUT/prep.log"; exit 2; }
  echo "prep_ok seconds=$(( $(date +%s)-S ))"
  for f in app/build/intermediates/processed_res/release/out/resources-release.ap_ \
           app/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/release/R.jar \
           app/build/generated/data_binding_base_class_source_out/release/out \
           app/build/generated/source/kapt/release; do
    [ -e "$f" ] && echo "  ok $f" || { echo "  MISSING $f"; exit 2; }
  done
fi

# ---------------------------------------------------------------- classpath
[ -f "$OUT/rt.cp" ] || build_cp || { echo "CP_FAIL"; exit 3; }
CP_COMMON="$AJ:app/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/release/R.jar:$(cat "$OUT/rt.cp")"

# ---------------------------------------------------------------- ١) kotlinc
if want kotlinc; then
  echo "== kotlinc"
  mapfile -t SRC < <(find app/src/main/java -name '*.kt')
  mapfile -t GEN < <(find app/build/generated/data_binding_base_class_source_out/release/out \
                          app/build/generated/source/buildConfig/release -name '*.java')
  S=$(date +%s)
  "$KOTLINC" -J-Xmx1500m -nowarn -jvm-target 1.8 -classpath "$CP_COMMON" -d "$OUT/classes" \
    "${SRC[@]}" "${GEN[@]}" > "$OUT/kotlinc.log" 2>&1
  E=$?
  echo "kotlinc_exit=$E sources=${#SRC[@]} errors=$(grep -c 'error:' "$OUT/kotlinc.log") seconds=$(( $(date +%s)-S ))"
  [ "$E" -eq 0 ] || { grep 'error:' "$OUT/kotlinc.log" | head -20; exit 4; }
  rm -f "$OUT/kotlin.jar"; "$JAR" cf "$OUT/kotlin.jar" -C "$OUT/classes" .
fi

# ---------------------------------------------------------------- ٢) javac
if want javac; then
  echo "== javac"
  mapfile -t GEN < <(find app/build/generated/source/kapt/release -name '*.java')
  S=$(date +%s)
  "$JAVAC" -nowarn -source 11 -target 11 -encoding UTF-8 \
    -classpath "$OUT/classes:$CP_COMMON" -d "$OUT/room" "${GEN[@]}" > "$OUT/javac.log" 2>&1 \
    || { echo "JAVAC_FAIL"; head -20 "$OUT/javac.log"; exit 5; }
  echo "javac_ok sources=${#GEN[@]} classes=$(find "$OUT/room" -name '*.class' | wc -l) seconds=$(( $(date +%s)-S ))"
  rm -f "$OUT/room.jar"; "$JAR" cf "$OUT/room.jar" -C "$OUT/room" .
fi

# ---------------------------------------------------------------- ٣) d8
if want d8; then
  echo "== d8"
  rm -rf "$OUT/dex"; mkdir -p "$OUT/dex"
  S=$(date +%s)
  JAVA_OPTS="-Xmx900m" "$BT/d8" --release --min-api 26 --lib "$AJ" --output "$OUT/dex" \
    "$OUT/kotlin.jar" "$OUT/room.jar" $(tr ':' ' ' < "$OUT/rt.cp") > "$OUT/d8.log" 2>&1 \
    || { echo "D8_FAIL"; grep -E "Error|error" "$OUT/d8.log" | head -10; exit 6; }
  echo "d8_ok dex=$(find "$OUT/dex" -name '*.dex' | wc -l) bytes=$(find "$OUT/dex" -name '*.dex' -printf '%s\n' | awk '{s+=$1} END {print s+0}') seconds=$(( $(date +%s)-S ))"
fi

# ---------------------------------------------------------------- ٤) تغليف وتوقيع
if want package; then
  echo "== package"
  APK="$OUT/daftari-release.apk"
  rm -rf "$OUT/pkg"; mkdir -p "$OUT/pkg"
  cp app/build/intermediates/processed_res/release/out/resources-release.ap_ "$OUT/pkg/unsigned.apk"
  (cd "$OUT/dex" && zip -X -q "$OUT/pkg/unsigned.apk" ./*.dex) || { echo "DEX_ZIP_FAIL"; exit 7; }
  (cd app/src/main && zip -r -X -q "$OUT/pkg/unsigned.apk" assets) || { echo "ASSETS_ZIP_FAIL"; exit 7; }
  "$BT/zipalign" -p -f 4 "$OUT/pkg/unsigned.apk" "$OUT/pkg/aligned.apk" || { echo "ZIPALIGN_FAIL"; exit 7; }
  SP=$(grep -E '^storePassword=' keystore/signing.properties | cut -d= -f2-)
  KA=$(grep -E '^keyAlias=' keystore/signing.properties | cut -d= -f2-)
  KP=$(grep -E '^keyPassword=' keystore/signing.properties | cut -d= -f2-)
  "$BT/apksigner" sign --ks keystore/daftari.jks --ks-key-alias "$KA" \
    --ks-pass pass:"$SP" --key-pass pass:"$KP" --min-sdk-version 26 \
    --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true \
    --out "$APK" "$OUT/pkg/aligned.apk" || { echo "SIGN_FAIL"; exit 8; }
  "$BT/apksigner" verify --print-certs "$APK" | grep -E "SHA-256 digest|DN:"
  echo "apk=$APK size=$(stat -c%s "$APK") sha256=$(sha256sum "$APK" | cut -d' ' -f1)"
  echo "meta_inf=$(unzip -l "$APK" | grep -c 'META-INF/') dex=$(unzip -l "$APK" | grep -cE 'classes[0-9]*\.dex')"
  "$BT/aapt2" dump badging "$APK" | head -1
fi
echo "RESULT: OK"
