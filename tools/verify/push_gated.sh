#!/usr/bin/env bash
# ٢٦ ديسمبر ٢٠٢٦ — **دفع ببوابة كومبايل.** قرار Main بعد ٣ كوميتات قعدوا على رأس مكسور
# بسبب سطر واحد (`Unresolved reference: R`): مفيش دفع على فرع التسليم قبل كومبايل أخضر.
#
# ليه مش كومبايل محلي: صندوق الشغل مفيهوش gradle ولا JDK ولا Android SDK
# (`which gradle` فاضي · `javac` فاضي · ANDROID_HOME مش متعرّف)، فالكومبايل الوحيد
# المتاح هو CI. فالطريقة: الكوميت يروح فرع مؤقت `ci/<sha>`، الـCI يكومبايله، ولو أخضر
# بس بيتحرّك لفرع التسليم — دفع مباشر بنفس الـSHA، بلا merge، فالتاريخ ما بيتغيّرش.
#
# الاستعمال:  bash tools/verify/push_gated.sh [target-branch]
# الافتراضي target = feat/design-v2.
#
# قواعد متبعة:
# - مفيش `|| true` على خطوة مصيرية: أي فشل بيوقف السكربت.
# - الفرع المؤقت بيتشال في كل الحالات (نجاح أو فشل أو timeout) عشان ما يتراكموش.
# - الفروع المؤقتة القديمة بتتنضّف في الأول.
set -uo pipefail

TARGET="${1:-feat/design-v2}"
# ٢٦ ديسمبر ٢٠٢٦ — **فحص الفراغ.** غلطة حقيقية: أمر دفع بمتغيّر فاضي بقى `push origin :refs/heads/…`
# = حذف الفرع من الريموت. أي متغيّر بيدخل أمر دفع بيتفحص هنا الأول، والفشل بيوقف السكربت.
SHA=$(git rev-parse HEAD)
[ -n "${SHA:-}" ] || { echo "[gate] SHA فاضي — مفيش دفع."; exit 1; }
[ -n "${TARGET:-}" ] || { echo "[gate] TARGET فاضي — مفيش دفع."; exit 1; }
# شرط Main: القيمة مش لازم تكون غير فاضية، لازم تكون SHA حقيقي (٤٠ hex) — قيمة غلط
# مش بتوقف أمر دفع، بتدفع لحاجة تانية.
case "$SHA" in
  *[!0-9a-f]*|"") echo "[gate] SHA مش ٤٠ حرف hex: «$SHA» — مفيش دفع."; exit 1 ;;
esac
[ ${#SHA} -eq 40 ] || { echo "[gate] SHA طوله ${#SHA} مش ٤٠ — مفيش دفع."; exit 1; }
# ولو أي أمر دفع جاي فيه --force أو --delete، بيخرج ويطلب تأكيد يدوي.
for a in "$@"; do
  case "$a" in
    --force*|--delete|-f) echo "[gate] الأمر فيه «$a» — الحذف/الإجبار عملية يدوية بتأكيد، مش سكربت."; exit 1 ;;
  esac
done
SHORT=$(git rev-parse --short HEAD)
TMP="ci/$SHORT"
WORKFLOW="Compile only"
TIMEOUT_SECONDS="${GATE_TIMEOUT_SECONDS:-900}"
POLL=20

say() { echo "[gate] $*"; }

# حارس الفراغ لكل أمر دفع — الحذف مش عملية بتتنفّذ من متغيّر.
safe_push() {
  local refspec="$1"
  case "$refspec" in
    :*|*::*|"") say "رفض دفع بمرجع فاضي: «$refspec»"; return 1 ;;
  esac
  git push origin "$refspec"
}

if [ -n "$(git status --porcelain)" ]; then
  say "شجرة العمل مش نضيفة — الكوميت الأول. مفيش دفع."
  git status --short
  exit 1
fi

# ١) تنضيف الفروع المؤقتة القديمة (بعيدة ومحلية)
for b in $(git ls-remote --heads origin 'refs/heads/ci/*' | awk '{print $2}' | sed 's|refs/heads/||'); do
  say "تنضيف فرع مؤقت قديم: $b"
  git push origin --delete "$b" >/dev/null 2>&1
done

# ٢) الكوميت على الفرع المؤقت
say "دفع $SHORT إلى $TMP (مؤقت)"
if ! git push --force origin "$SHA:refs/heads/$TMP" >/tmp/gate-push.log 2>&1; then
  say "فشل دفع الفرع المؤقت:"
  cat /tmp/gate-push.log
  exit 1
fi

cleanup() {
  git push origin --delete "$TMP" >/dev/null 2>&1
  say "الفرع المؤقت $TMP اتشال"
}
trap cleanup EXIT

# ٣) تشغيل الكومبايل على الفرع المؤقت
say "تشغيل «$WORKFLOW» على $TMP"
if ! gh workflow run compile-only.yml --ref "$TMP" >/tmp/gate-dispatch.log 2>&1; then
  say "فشل تشغيل الكومبايل:"
  cat /tmp/gate-dispatch.log
  exit 1
fi

# ٤) الاستنى: الرن اللي على نفس الـSHA
RUN_ID=""
ELAPSED=0
while [ "$ELAPSED" -lt "$TIMEOUT_SECONDS" ]; do
  sleep "$POLL"
  ELAPSED=$((ELAPSED + POLL))
  RUN_ID=$(gh run list --workflow="$WORKFLOW" --branch "$TMP" --limit 10 \
             --json databaseId,headSha,status,conclusion \
             -q "[.[] | select(.headSha == \"$SHA\")][0].databaseId" 2>/dev/null)
  [ -n "$RUN_ID" ] || continue
  STATE=$(gh run view "$RUN_ID" --json status,conclusion -q '.status + "/" + (.conclusion // "-")')
  say "  $((ELAPSED))s — $STATE"
  case "$STATE" in
    completed/success) break ;;
    completed/*)
      say "الكومبايل أحمر ($STATE). الفرع المؤقت بيتشال، و$TARGET ما اتلمسش."
      gh run view "$RUN_ID" --log-failed 2>/dev/null | grep -E "^.*e: |error: |FAILED" | head -20
      exit 1 ;;
  esac
done

if [ -z "$RUN_ID" ] || [ "$STATE" != "completed/success" ]; then
  say "انتهى الوقت ($TIMEOUT_SECONDS ثانية) من غير كومبايل أخضر. مفيش دفع لـ$TARGET."
  exit 1
fi

# ٥) أخضر: الدفع لفرع التسليم بنفس الـSHA
say "كومبايل أخضر (run $RUN_ID). دفع $SHORT إلى $TARGET"
if ! git push origin "$SHA:refs/heads/$TARGET" >/tmp/gate-final.log 2>&1; then
  say "فشل الدفع النهائي:"
  cat /tmp/gate-final.log
  exit 1
fi
say "تم: $SHORT على $TARGET"
