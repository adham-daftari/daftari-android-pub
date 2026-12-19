#!/usr/bin/env bash
# نسخة QA داخلية صغيرة: نفس المسارات (الأذكار، الشريط، المزيد، الحفظ/الختمة، خريطة الصفحات)
# بأقل أصول متحقَّقة. مش إثبات إن الحزمة الكاملة تفتح أو فيها كل الصفحات.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
assets="$root/app/src/main/assets"
hold="$root/.assets-full"
out="${1:-/downloads/daftari-qa-minimal.apk}"
[ -e "$hold" ] && { echo "hold dir exists: $hold" >&2; exit 1; }
mv "$assets" "$hold"
trap 'rm -rf "$assets"; mv "$hold" "$assets"' EXIT
mkdir -p "$assets"
copy() { for p in "$@"; do [ -e "$hold/$p" ] || continue; mkdir -p "$assets/$(dirname "$p")"; cp -r "$hold/$p" "$assets/$p"; done; }
copy quran.db people.json tajweed_hafs.txt docs licenses design themes packs khatma pages \
     reciters.json dhikr.json dhikr_list.json mosque health.json kanz.json tuhfa.json ruqya.json \
     manifest_ship_1080.json manifest_ship_1080.csv
mkdir -p "$assets/library2"
for f in adhkar.json limits.txt flags.json paths.json; do cp "$hold/library2/$f" "$assets/library2/"; done
mkdir -p "$assets/tafsir3"; cp "$hold/tafsir3/jalalayn.json" "$hold/tafsir3/limits.txt" "$assets/tafsir3/"
mkdir -p "$assets/ship_1080"; cp "$hold/ship_1080/manifest.json" "$assets/ship_1080/"
for p in 001 176 604; do cp "$hold/ship_1080/page_$p.webp" "$assets/ship_1080/"; done
echo "staged assets:"; du -sh "$assets"
export ANDROID_HOME="${ANDROID_HOME:-/home/sandbox/sdk}"
/home/sandbox/build/gradle-7.6.3/bin/gradle --no-daemon \
  -Dorg.gradle.jvmargs='-Xmx560m -XX:MaxMetaspaceSize=240m' \
  -Dkotlin.compiler.execution.strategy=in-process :app:assembleDebug --offline --console=plain > /tmp/qa-minimal.log 2>&1 || { tail -25 /tmp/qa-minimal.log; exit 1; }
tail -3 /tmp/qa-minimal.log
cp "$root/app/build/outputs/apk/debug/app-debug.apk" "$out"
ls -l "$out"; sha256sum "$out"
