#!/usr/bin/env bash
# ٢٠ ديسمبر ٢٠٢٦ — نشر لقطات الجولة في فرع `shots` في نفس الريبو العام.
#
# ليه: المراجع البصري بينزّل اللقطات بـcurl من غير توكن، وartifacts جيتهاب
# مش بتتنزّل كده. الفرع منفصل عشان main ما يتلوّثش بلقطات.
#
# الاستخدام: publish_shots.sh <مجلد اللقطات> <اسم المجموعة>
# المسار الناتج: shots/<sha-٧>/<اسم المجموعة>/<الملفات>
set +e
SRC="${1:-}"; LABEL="${2:-shots}"
[ -n "$SRC" ] && [ -d "$SRC" ] || { echo "PUBLISH_SKIP no_dir=$SRC"; exit 0; }
[ -n "${GITHUB_TOKEN:-}" ] || { echo "PUBLISH_SKIP no_token"; exit 0; }
REPO="${GITHUB_REPOSITORY:-adham-daftari/daftari-android-pub}"
SHA="$(git -C "${GITHUB_WORKSPACE:-$PWD}" rev-parse HEAD 2>/dev/null)"
SHA="${SHA:0:7}"
[ -n "$SHA" ] || { echo "PUBLISH_SKIP no_sha"; exit 0; }
D="$RUNNER_TEMP/shots-pub"
rm -rf "$D"; mkdir -p "$D"
URL="https://x-access-token:$GITHUB_TOKEN@github.com/$REPO.git"
if ! git clone -q --depth 1 --branch shots "$URL" "$D" 2>/dev/null; then
  git -C "$D" init -q
  git -C "$D" checkout -q --orphan shots
  git -C "$D" remote add origin "$URL"
fi
mkdir -p "$D/shots/$SHA/$LABEL"
# logcat العام (logcat.txt) بيتشال: مش لقطة، وحجمه بيتراكم في الريبو كل جولة.
( cd "$SRC" && find . -type f ! -name 'logcat.txt' -print0 | while IFS= read -r -d '' f; do
    mkdir -p "$D/shots/$SHA/$LABEL/$(dirname "$f")"; cp "$f" "$D/shots/$SHA/$LABEL/$f"; done )
cd "$D"
git add -A
if git diff --cached --quiet; then echo "PUBLISH_NOTHING_NEW sha=$SHA label=$LABEL"; exit 0; fi
git -c user.email=bot@daftari.local -c user.name=daftari-bot commit -q -m "shots $SHA $LABEL"
# ٢٢ ديسمبر ٢٠٢٦ — **الرفع المتوازي كان بيرمي نص اللقطات.** جولة `review2` طلعت على
# أربع شاردات في نفس الوقت، وكل واحدة بتعمل clone للفرع و push: الشارد ٠ نجح،
# والشارد ٢ رجع `! [rejected] shots -> shots (fetch first)` — و`git push` هنا كان
# جوّه `if` فالفشل اتاكل والخطوة قالت success. النتيجة: `shots/a4c031c` فيه
# `route-shots-review2-0` و`-3` بس، ومجلد شبكة المكتبة (اللي كان في شارد ١/٢) ضاع.
# دلوقتي: ٦ محاولات، كل محاولة فاشلة بتعمل fetch + rebase على الفرع البعيد (الكوميت
# بتاعنا بيضاف فوق الجديد)، ولو كله فشل الخطوة **تفشل** بـ`PUBLISH_FAILED` بدل ما
# تدّي success كذاب.
ok=0
try=1
while [ "$try" -le 6 ]; do
  if git push -q origin shots 2>/dev/null; then ok=1; break; fi
  echo "PUBLISH_RETRY try=$try sha=$SHA label=$LABEL"
  git fetch -q origin shots 2>/dev/null || true
  git rebase -q origin/shots 2>/dev/null || { git rebase --abort 2>/dev/null || true; }
  sleep $((try * 3))
  try=$((try + 1))
done
if [ "$ok" = "1" ]; then
  echo "PUBLISH_OK path=shots/$SHA/$LABEL files=$(find "shots/$SHA/$LABEL" -type f | wc -l)"
else
  echo "PUBLISH_FAILED sha=$SHA label=$LABEL — الفرع البعيد اترفض ٦ مرات"
  exit 1
fi
exit 0
