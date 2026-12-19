#!/usr/bin/env bash
# بناء release كامل — الأمر الوحيد اللي بيشتغل على الجهاز ده (١٧ ديسمبر ٢٠٢٦).
#
# ليه detached: عملية البناء بتاخد ~٢٠ دقيقة، وسقف أمر الأداة ١٢٠ ثانية.
# ليه سكربت جوّه سكربت: اللانشر (عميل gradle) بيموت أول ما أمر الأداة يرجع،
#   والـdaemon بيفضل شغال لوحده من غير لوج — فالنتيجة بتضيع حتى لو البناء نجح (b8، ١٢:١٦).
#   الحل: الـredirect ملك السكربت اللي بيعيش، مش ملك الاستدعاء، وعلامة نهاية على القرص.
#   **الحكم على البناء: سطر `EXIT=0` في اللوج + وجود /tmp/build.done. مش آخر سطر شوفته.**
# ليه الهيب ٥٦٠م: الجهاز ٢ جيجا. **-Xmx640m و -Xmx900m و -Xmx1100m كلهم ماتوا OOM**
#   (kernel oom-kill عند RSS ~١٠٦٠ ميجا). 560m هو اللي عدّى بصفر ضغط ذاكرة — أبطأ بس بيكمل.
#   متزوّدش الهيب من غير ما تتأكد إن الجهاز بقى ٤ جيجا.

set -u
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
LOG="${LOG:-/tmp/build-$(date +%H%M%S).log}"
RUNNER="${RUNNER:-/tmp/run.sh}"
DONE="${DONE:-/tmp/build.done}"

# بصمة الشجرة **قبل** البناء: البناء مش دليل على شجرة عدّلت بعديه.
SHA=$(cd "$ROOT" && find app/src/main -name '*.kt' | sort | xargs sha256sum | sha256sum | cut -c1-64)
echo "tree_sha256=$SHA"
echo "log=$LOG"

# بوابة ذاكرة: بناء على أمل = موت OOM. b2 نجح عند ٨٦٩ ميجا متاحة.
AVAIL=$(awk '/MemAvailable/{print int($2/1024)}' /proc/meminfo)
echo "mem_available_mb=$AVAIL"
if [ "$AVAIL" -lt "${MIN_MB:-700}" ]; then
  echo "REFUSED: الذاكرة المتاحة أقل من ${MIN_MB:-700} ميجا — مفيش إطلاق."
  exit 3
fi

# السكربت اللي بيعيش: بيكتب بنفسه في اللوج وبيحط علامة النهاية.
cat > "$RUNNER" <<RUNNER_EOF
#!/bin/bash
export JAVA_HOME="\${JAVA_HOME:-$HOME/build/jdk11}"
export ANDROID_HOME="\${ANDROID_HOME:-$HOME/sdk}"
rm -f "$DONE"
cd "$ROOT" || { echo "EXIT=2 ROOT_MISSING" >> "$LOG"; touch "$DONE"; exit 2; }
{
  echo "===== START \$(date -Is) ====="
  echo "tree_sha256=$SHA"
  # الهيب على اللانشر نفسه (GRADLE_OPTS)، **مش** -Dorg.gradle.jvmargs.
  # ليه: أي -Dorg.gradle.jvmargs بيجبر gradle يفرّخ daemon منفصل بضرب «single-use Daemon
  # will be forked»، والبناء كله بيبقى معلّق على socket بين العميل والـdaemon — وأول ما
  # الساندبوكس يلمس أي عملية، الاتصال بيقطع والبناء بيرجع «Could not receive a message
  # from the daemon» حتى لو الكومبايل نفسه كان لسه شغال (b8 وb10، ١٧ ديسمبر).
  # بـGRADLE_OPTS البناء بيشتغل **جوه عملية اللانشر نفسها**: عملية واحدة، مفيش socket،
  # ومفيش ٦٤ ميجا زيادة للانشر.
  export GRADLE_OPTS="\${GRADLE_OPTS:--Xmx560m -XX:MaxMetaspaceSize=320m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k}"
  "$HOME/build/gradle-7.6.3/bin/gradle" --no-daemon --offline --console=plain \\
    -Pkotlin.compiler.execution.strategy=in-process \\
    :app:assembleRelease
  echo "EXIT=\$?"
  echo "===== END \$(date -Is) ====="
} >> "$LOG" 2>&1
touch "$DONE"
RUNNER_EOF
chmod +x "$RUNNER"
rm -f "$DONE"
setsid --fork "$RUNNER"
echo "launched"
