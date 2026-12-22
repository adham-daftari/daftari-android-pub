#!/usr/bin/env bash
# ٢٠ ديسمبر ٢٠٢٦ — نشر لقطات الجولة في فرع `shots` في نفس الريبو العام.
#
# ليه: المراجع البصري بينزّل اللقطات بـcurl من غير توكن، وartifacts جيتهاب
# مش بتتنزّل كده. الفرع منفصل عشان main ما يتلوّثش بلقطات.
#
# الاستخدام: publish_shots.sh <مجلد اللقطات> <اسم المجموعة>
# المسار الناتج: shots/<sha-٧>/<اسم المجموعة>/<الملفات>
#
# ٢٢ ديسمبر ٢٠٢٦ — **الرفع المتوازي كان بيرمي نص اللقطات، والخطوة كانت بتقول success.**
# جولة `review2` طلعت على أربع شاردات في نفس اللحظة؛ الشارد ٠ نجح و٢ رجع
# `! [rejected] shots -> shots (fetch first)` — و`git push` كان جوّه `if` فالفشل اتاكل.
# محاولة تانية بـ`fetch` + `rebase` على نسخة `--depth 1` فشلت ست مرات (rebase على
# تاريخ مقطوع)، فالجولة `review3` طلعت `PUBLISH_FAILED` للشارد ١.
# القاعدة دلوقتي: **كل محاولة بتعمل clone جديد للفرع** (بياخد آخر tip دايمًا)،
# بتنسخ الملفات، بتعمل كوميت وpush. ٦ محاولات بفاصل متزايد، ولو كلها فشلت
# الخطوة تفشل بـ`PUBLISH_FAILED` — الفشل بيبان مش بيتاكل.
set +e
SRC="${1:-}"; LABEL="${2:-shots}"
[ -n "$SRC" ] && [ -d "$SRC" ] || { echo "PUBLISH_SKIP no_dir=$SRC"; exit 0; }
[ -n "${GITHUB_TOKEN:-}" ] || { echo "PUBLISH_SKIP no_token"; exit 0; }
REPO="${GITHUB_REPOSITORY:-adham-daftari/daftari-android-pub}"
SHA="$(git -C "${GITHUB_WORKSPACE:-$PWD}" rev-parse HEAD 2>/dev/null)"
SHA="${SHA:0:7}"
[ -n "$SHA" ] || { echo "PUBLISH_SKIP no_sha"; exit 0; }
URL="https://x-access-token:$GITHUB_TOKEN@github.com/$REPO.git"

# محاولة نشر واحدة: clone جديد → نسخ → كوميت → push.
# بترجع ٠ لو حصل نشر أو مفيش جديد، وغير صفر لو الـpush اترفض.
publish_once() {
  local n="$1"
  local D="${RUNNER_TEMP:-/tmp}/shots-pub-$n"
  rm -rf "$D"; mkdir -p "$D"
  if ! git clone -q --depth 1 --branch shots "$URL" "$D" 2>/dev/null; then
    git -C "$D" init -q
    git -C "$D" checkout -q --orphan shots
    git -C "$D" remote add origin "$URL"
  fi
  mkdir -p "$D/shots/$SHA/$LABEL"
  # logcat العام (logcat.txt) بيتشال: مش لقطة، وحجمه بيتراكم في الريبو كل جولة.
  ( cd "$SRC" && find . -type f ! -name 'logcat.txt' -print0 | while IFS= read -r -d '' f; do
      mkdir -p "$D/shots/$SHA/$LABEL/$(dirname "$f")"; cp "$f" "$D/shots/$SHA/$LABEL/$f"; done )
  (
    cd "$D" || exit 2
    git add -A
    if git diff --cached --quiet; then echo "PUBLISH_NOTHING_NEW sha=$SHA label=$LABEL"; exit 0; fi
    git -c user.email=bot@daftari.local -c user.name=daftari-bot commit -q -m "shots $SHA $LABEL"
    git push -q origin shots
  )
}

ok=0
try=1
while [ "$try" -le 6 ]; do
  if publish_once "$try"; then ok=1; break; fi
  echo "PUBLISH_RETRY try=$try sha=$SHA label=$LABEL"
  sleep $((try * 3))
  try=$((try + 1))
done

if [ "$ok" = "1" ]; then
  echo "PUBLISH_OK path=shots/$SHA/$LABEL files=$(find "$SRC" -type f ! -name 'logcat.txt' | wc -l)"
  exit 0
fi
echo "PUBLISH_FAILED sha=$SHA label=$LABEL — الفرع البعيد اترفض ٦ مرات"
exit 1
