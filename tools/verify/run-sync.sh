#!/usr/bin/env bash
# Verification for the sync module on a plain JVM: no Gradle, no Android, no device, no network.
#
#   ./tools/verify/run-sync.sh                 run every group that this tree can run
#   ./tools/verify/run-sync.sh --regen-table   regenerate expected-sync-table.md from SyncPolicy
#
# Sources are named explicitly, never globbed. Anything that needs Android is left out by name.
# Each group is compiled and run as its own command, so a group that cannot compile or that fails
# does not stop the others, and a group whose sources are not in this tree is SKIPPED and says why.
# Ends with:   RESULT pass=N fail=M skip=K
# Exit code 0 only when fail=0 (skips do not fail the run).
set -u
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../.." && pwd)"

if [ -d "$root/app/src/main/java/com/daftari/sync" ]; then
  SRCDIR="$root/app/src/main/java/com/daftari/sync"
elif [ -d "$root/src/main/kotlin/com/daftari/sync" ]; then
  SRCDIR="$root/src/main/kotlin/com/daftari/sync"
else
  echo "run-sync: no sync package under $root" >&2; exit 2
fi

if [ -z "${KC:-}" ]; then
  if command -v kotlinc >/dev/null 2>&1; then KC="$(command -v kotlinc)"
  elif [ -x "$HOME/build/kotlinc/bin/kotlinc" ]; then KC="$HOME/build/kotlinc/bin/kotlinc"
  elif [ -x /downloads/tools-kt/kotlinc/bin/kotlinc ]; then KC=/downloads/tools-kt/kotlinc/bin/kotlinc
  elif [ -x "$HOME/sdk/kotlinc/bin/kotlinc" ]; then KC="$HOME/sdk/kotlinc/bin/kotlinc"
  else echo "run-sync: kotlinc not found; set KC= (looked in PATH, \$HOME/build/kotlinc, /downloads/tools-kt/kotlinc, \$HOME/sdk/kotlinc)" >&2; exit 2; fi
fi

OUT="${OUT:-/tmp/daftari-verify-sync}"
mkdir -p "$OUT"
GOLDEN="$here/expected-sync-table.md"

# The pure part of the module, by name. These compile together once and are shared by every group.
CORE="Hlc.kt HlcClock.kt Op.kt SyncWriter.kt MergeEngine.kt Snapshot.kt Json.kt
SyncPolicy.kt ImportMerge.kt LegacyV1.kt LocalMapping.kt Auth.kt Payload.kt"

# Left out on purpose, and named in README.md: TableGen.kt (has its own main),
# SyncUi.kt is in the tree but not pure JVM there, and sync/android/*.kt all need Android.

echo "== tree: $SRCDIR"

CORE_PATHS=""
for f in $CORE; do
  if [ -f "$SRCDIR/$f" ]; then CORE_PATHS="$CORE_PATHS $SRCDIR/$f"
  else echo "MISSING core source: $f"; fi
done

if [ "${1:-}" = "--regen-table" ]; then
  "$KC" -nowarn -jvm-target 11 $CORE_PATHS "$SRCDIR/TableGen.kt" -include-runtime -d "$OUT/table.jar" || {
    echo "RESULT pass=0 fail=compile skip=0"; exit 1; }
  java -Dfile.encoding=UTF-8 -jar "$OUT/table.jar" > "$GOLDEN" || exit 1
  echo "wrote $GOLDEN ($(wc -c < "$GOLDEN") bytes)"
  exit 0
fi

need_core=1
if [ -f "$OUT/core.jar" ] && [ -f "$OUT/core.src" ] && [ "$(cat "$OUT/core.src")" = "$SRCDIR" ]; then
  need_core=0
  for f in $CORE_PATHS; do [ "$f" -nt "$OUT/core.jar" ] && need_core=1 && break; done
fi
if [ "$need_core" -eq 1 ]; then
  echo "== compiling the pure core"
  if ! "$KC" -nowarn -jvm-target 11 $CORE_PATHS -d "$OUT/core.jar" 2>"$OUT/core.err"; then
    echo "GROUP core FAIL compile (the pure package itself did not compile)"
    sed -n '1,20p' "$OUT/core.err"
    echo "RESULT pass=0 fail=compile skip=0"
    exit 1
  fi
  echo "$SRCDIR" > "$OUT/core.src"
else
  echo "== pure core reused from $OUT/core.jar"
fi

# One probe for the classes that are still a held patch: are they pure JVM in this tree?
# A class that needs Android (a screen, a client) makes its group a SKIP, never a failure.
ALL_EXTRA=""
for f in RemoteWrite.kt Restore.kt Trash.kt Compactor.kt SyncUi.kt; do
  [ -f "$SRCDIR/$f" ] && ALL_EXTRA="$ALL_EXTRA $SRCDIR/$f"
done
# Helpers من باكدج التطبيق اللي الطبقات دي بتستخدمها (زي ArCount) — لازم تدخل الفحص،
# وإلا الطبقة تتحسب «مش JVM خالص» وهي مجرد محتاجة مساعد نقي. بتتضاف بالاسم الصريح.
APPHELP=""
# ArCount.kt من الشجرة + بديل JVM لـU من الهارنس (UJvm.kt) — عشان الطبقات اللي بتستخدمها
# تتحسب JVM خالص بدل ما تتخطّى. البديل منقول حرفيًا من Util.kt.
for h in "$(dirname "$SRCDIR")/app/ArCount.kt" "$here/sync/UJvm.kt"; do
  [ -f "$h" ] && APPHELP="$APPHELP $h"
done
IMPURE=""
if [ -n "$ALL_EXTRA" ]; then
  if ! "$KC" -nowarn -jvm-target 11 -cp "$OUT/core.jar" $ALL_EXTRA $APPHELP -d "$OUT/probe.jar" 2>"$OUT/probe.err"; then
    IMPURE=$(sed -n "s|.*/\([A-Za-z0-9_]*\.kt\):.*|\1|p" "$OUT/probe.err" | sort -u | tr '\n' ' ')
    if [ -z "$IMPURE" ]; then
      IMPURE="RemoteWrite.kt Restore.kt Trash.kt Compactor.kt SyncUi.kt"
    fi
    echo "NOTE classes that are not pure JVM in this tree: $IMPURE"
    sed -n '1,2p' "$OUT/probe.err"
  fi
fi
# stdlib for the group runs
STDLIB=""
for c in "$(dirname "$(dirname "$KC")")/lib/kotlin-stdlib.jar" "$(dirname "$KC")/../lib/kotlin-stdlib.jar"; do
  [ -f "$c" ] && STDLIB="$c" && break
done

total_pass=0; total_fail=0; total_skip=0; bad=0

# name | test file | extra tree sources the group needs (space separated)
run_group() {
  local name="$1" test="$2" extra="$3"
  local paths="" missing=""
  for f in $extra; do
    if [ -f "$SRCDIR/$f" ]; then paths="$paths $SRCDIR/$f"
    elif [ -f "$here/sync/$f" ]; then paths="$paths $here/sync/$f"
    else missing="$missing $f"; fi
  done
  if [ -n "$missing" ]; then
    echo "GROUP $name SKIP (not in this tree:$missing)"
    total_skip=$((total_skip+1)); return
  fi
  local bad=""
  for f in $extra; do
    case " $IMPURE " in *" $f "*) bad="$bad $f";; esac
  done
  if [ -n "$bad" ]; then
    echo "GROUP $name SKIP (needs a class that is not pure JVM:$bad)"
    total_skip=$((total_skip+1)); return
  fi
  if ! "$KC" -nowarn -jvm-target 11 -cp "$OUT/core.jar" \
        "$here/sync/Harness.kt" "$here/sync/$test" $paths $APPHELP -d "$OUT/$name.jar" 2>"$OUT/$name.err"; then
    echo "GROUP $name FAIL compile"
    sed -n '1,12p' "$OUT/$name.err"
    total_fail=$((total_fail+1)); bad=1; return
  fi
  local out; out=$(java -Dfile.encoding=UTF-8 -cp "$OUT/$name.jar:$OUT/core.jar${STDLIB:+:$STDLIB}" \
        -Dverify.root="$root" -Dverify.golden="$GOLDEN" \
        "com.daftari.sync.${test%.kt}Kt" 2>&1)
  local rc=$?
  echo "$out" | grep -E '^  (FAIL|SKIP) ' || true
  local p f
  p=$(echo "$out" | sed -n 's/^RESULT pass=\([0-9]*\).*/\1/p' | tail -1)
  f=$(echo "$out" | sed -n 's/^RESULT pass=[0-9]* fail=\([0-9]*\).*/\1/p' | tail -1)
  p=${p:-0}; f=${f:-0}
  total_pass=$((total_pass+p)); total_fail=$((total_fail+f))
  [ "$rc" -ne 0 ] && [ "$f" -eq 0 ] && { f=1; total_fail=$((total_fail+1)); bad=1; }
  echo "GROUP $name pass=$p fail=$f"
  [ "$f" -ne 0 ] && bad=1
  return 0
}

run_group merge-rule       MergeRuleTest.kt        ""
run_group sync-table       SyncTableTest.kt        ""
run_group import-legacy    ImportLegacyTest.kt     ""
run_group first-sync-restore FirstSyncRestoreTest.kt "RemoteWrite.kt FakeRemote.kt"
run_group remote-write     RemoteWriteTest.kt      "RemoteWrite.kt FakeRemote.kt"
run_group ui-strings       UiStringsTest.kt        "SyncUi.kt Trash.kt Compactor.kt"
run_group trash-compaction TrashCompactionTest.kt  "Trash.kt Compactor.kt Restore.kt SyncUi.kt"

echo "RESULT pass=$total_pass fail=$total_fail skip=$total_skip"
[ "$bad" -ne 0 ] && exit 1
exit 0
