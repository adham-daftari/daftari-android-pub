#!/usr/bin/env bash
# أرشيف الشجرة للتحقق — بيستثني الأسرار ومخرجات البناء.
#
# القاعدة (١٧ ديسمبر ٢٠٢٦، بعد ما أرشيف prebuild طلع فيه keystore): **مفيش أرشيف
# بيطلع من الجهاز ده وفيه `keystore/` أو `local.properties`**. المفتاح والباسورد
# للتوقيع بس، ومالهمش أي لازمة في أرشيف تحقق.
#
# كمان مستثنى `app/build/` (مخرجات) و`.gradle/` — بس بـ`--anchored` على مسار كامل،
# لأن `--exclude='app/build'` بياكل كمان `app/src/main/java/com/daftari/app/build/`
# اللي هو **كود مصدر** (اتشال مرة بالغلط، ١٧ ديسمبر).
#
# الاستخدام: tools/snapshot.sh [ملف الخرج]

set -eu
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
NAME="$(basename "$ROOT")"
PARENT="$(dirname "$ROOT")"
OUT="${1:-/downloads/${NAME}-$(date +%H%M%S).tgz}"

cd "$PARENT"
tar czf "$OUT" --anchored \
  --exclude="${NAME}/app/build" \
  --exclude="${NAME}/.gradle" \
  --exclude="${NAME}/keystore" \
  --exclude="${NAME}/local.properties" \
  --exclude="${NAME}/tools/verify/out" \
  "$NAME"

# تحقّق: أي ملف سري في الأرشيف = فشل، مش تحذير.
LEAK=$(tar tzf "$OUT" | grep -cE "^${NAME}/(keystore/|local\.properties$)" || true)
if [ "$LEAK" -ne 0 ]; then
  echo "REFUSED: الأرشيف فيه $LEAK ملف سري — ميتسلّمش."
  rm -f "$OUT"
  exit 4
fi

echo "file=$OUT"
echo "bytes=$(stat -c%s "$OUT")"
echo "sha256=$(sha256sum "$OUT" | cut -d' ' -f1)"
echo "entries=$(tar tzf "$OUT" | wc -l)"
echo "kt=$(tar tzf "$OUT" | grep -c '\.kt$')"
echo "tree_sha256=$(cd "$ROOT" && find app/src/main -name '*.kt' | sort | xargs sha256sum | sha256sum | cut -c1-64)"
