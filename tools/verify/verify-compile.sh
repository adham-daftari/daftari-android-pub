#!/usr/bin/env bash
# verify-compile.sh — بوابة ترجمة لشجرة «دفتري» من غير gradle.
#
#   ./verify-compile.sh <مسار الشجرة أو ملف .tgz>
#   ./verify-compile.sh <tree> --detach      # تشغيل في الخلفية (للبيئات اللي حدّها ١٢٠ ثانية)
#   ./verify-compile.sh --collect <run-dir>  # قراءة نتيجة تشغيل سابق
#
# المخرجات: RESULT: OK  أو  RESULT: FAIL n errors، وقايمة الأخطاء بصيغة
# ملف:سطر: رسالة مجمّعة بالمسار، والزمن الكلي.
#
# حدود الأداة: بتشهد إن الـKotlin بيتترجم ضد android.jar + مكتبات المشروع،
# مش إن الـAPK بيتبني ولا إن السلوك صح. راجع verify-compile.md.
set -uo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JARS="$HERE/jars"
PLATFORM="$HERE/platform"
KOTLINC="$HERE/kotlinc/bin/kotlinc"
ANDROID_JAR="$PLATFORM/android-all-13-robolectric-9030017.jar"
ANDROID_URL="https://repo1.maven.org/maven2/org/robolectric/android-all/13-robolectric-9030017/android-all-13-robolectric-9030017.jar"
KOTLIN_ZIP="kotlin-compiler-1.9.24.zip"
KOTLIN_URL="https://github.com/JetBrains/kotlin/releases/download/v1.9.24/$KOTLIN_ZIP"
HEAP="${VERIFY_HEAP:-1250m}"

die() { echo "ERROR: $*" >&2; exit 2; }

# ---------------------------------------------------------------- toolchain
ensure_toolchain() {
  if [ ! -x "$KOTLINC" ]; then
    echo "== تنزيل kotlinc 1.9.24 (أول مرة فقط)"
    ( cd "$HERE" && curl -sSL -o "$KOTLIN_ZIP" "$KOTLIN_URL" && unzip -q "$KOTLIN_ZIP" -d "$HERE" ) \
      || die "فشل تنزيل kotlinc"
  fi
  if [ ! -f "$ANDROID_JAR" ]; then
    echo "== تنزيل android-all 13-robolectric-9030017.jar (أول مرة فقط)"
    mkdir -p "$PLATFORM"
    curl -sSL -o "$ANDROID_JAR" "$ANDROID_URL" || die "فشل تنزيل android-all"
  fi
  if [ ! -d "$JARS" ] || [ -z "$(ls -A "$JARS" 2>/dev/null)" ]; then
    echo "== حلّ وتنزيل المكتبات من POMs (أول مرة فقط)"
    python3 "$HERE/fetch-deps.py" || die "فشل تنزيل المكتبات"
  fi
}

# ---------------------------------------------------------------- tree input
stage_tree() {
  local src="$1" dest="$2"
  case "$src" in
    *.tgz|*.tar.gz|*.tar)
      mkdir -p "$dest"
      tar xzf "$src" -C "$dest" || die "فشل فك الضغط: $src"
      # الشجرة ممكن تكون ملفوفة في مجلد زيادة
      local found
      found=$(find "$dest" -maxdepth 4 -type d -path '*/app/src/main' | head -1)
      [ -n "$found" ] || die "مفيش app/src/main جوّه $src"
      echo "${found%/app/src/main}"
      ;;
    *)
      [ -d "$src/app/src/main" ] || die "المسار مش جذر شجرة أندرويد: $src"
      echo "$src"
      ;;
  esac
}

# ------------------------------------------------------------------ compile
# بصمة الموارد: R/BuildConfig/ViewBinding بيتغيروا بس لما res أو build.gradle يتغيروا
gen_key() {
  ( cd "$1" && find app/src/main/res app/build.gradle -type f -print0 2>/dev/null \
      | sort -z | xargs -0 -r sha256sum | sha256sum | cut -d" " -f1 )
}

generate() {
  local tree="$1" gen="$2" rundir="$3"
  local gstart gend key cache status
  gstart=$(date +%s%N)
  mkdir -p "$gen"
  key=$(gen_key "$tree")
  cache="$HERE/cache/gen-$key"
  if [ "${VERIFY_NO_CACHE:-0}" != "1" ] && [ -d "$cache" ]; then
    cp -a "$cache/." "$gen/" && status="كاش"
  else
    echo "== توليد R + BuildConfig + ViewBinding من res/" >&2
    python3 "$HERE/generate-sources.py" "$tree" "$gen" > "$rundir/generate.log" 2>&1 \
      || die "فشل توليد المصادر — راجع $rundir/generate.log"
    mkdir -p "$HERE/cache"
    rm -rf "$cache"; cp -a "$gen" "$cache"
    status="توليد جديد"
  fi
  gend=$(date +%s%N)
  echo "$(( (gend - gstart) / 1000000 ))" > "$rundir/gen-ms"
  echo "$status" > "$rundir/gen-cache"
  echo "$key" > "$rundir/gen-key"
}

run_compile() {
  local tree="$1" rundir="$2"
  local gen="$rundir/gen" log="$rundir/compile.log"
  generate "$tree" "$gen" "$rundir"

  local cp="$ANDROID_JAR" j
  for j in "$JARS"/*.jar; do
    case "$j" in *kotlin-stdlib*) continue;; esac
    cp="$cp:$j"
  done

  find "$tree/app/src/main/java" -name '*.kt' | sort > "$rundir/sources.txt"
  find "$gen" -name '*.kt' | sort >> "$rundir/sources.txt"
  local nfiles
  nfiles=$(wc -l < "$rundir/sources.txt")

  local start end rc
  start=$(date +%s)
  "$KOTLINC" -J-Xmx"$HEAP" -J-XX:MaxMetaspaceSize=384m -nowarn \
      -cp "$cp" -d "$rundir/classes.jar" @"$rundir/sources.txt" > "$log" 2>&1
  rc=$?
  end=$(date +%s)
  echo "$nfiles" > "$rundir/nfiles"
  echo "$rc" > "$rundir/rc"
  echo "$((end - start))" > "$rundir/seconds"
  echo "$((end - start + $(cat "$rundir/gen-ms" 2>/dev/null || echo 0) / 1000))" > "$rundir/total-seconds"
  touch "$rundir/done"
}

# ------------------------------------------------------------------- report
report() {
  local rundir="$1"
  local log="$rundir/compile.log" rc secs nfiles gsecs total gcache
  rc=$(cat "$rundir/rc" 2>/dev/null || echo 1)
  secs=$(cat "$rundir/seconds" 2>/dev/null || echo '?')
  nfiles=$(cat "$rundir/nfiles" 2>/dev/null || echo '?')
  gsecs=$(cat "$rundir/gen-ms" 2>/dev/null || echo '?')
  total=$(cat "$rundir/total-seconds" 2>/dev/null || echo '?')
  gcache=$(cat "$rundir/gen-cache" 2>/dev/null || echo '-')

  python3 - "$log" "$rc" "$secs" "$nfiles" "$gsecs" "$total" "$gcache" <<'PY'
import sys, re, collections
log, rc, secs, nfiles = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]
gsecs, total, gcache = sys.argv[5], sys.argv[6], sys.argv[7]
timing = "توليد: %s مللي ث (%s) · ترجمة: %s ث · كلي: %s ث" % (gsecs, gcache, secs, total)
lines = open(log, encoding="utf-8", errors="replace").read().splitlines() if log else []
pat = re.compile(r"^(?:file://)?(.+?\.kt):(\d+):(\d+): error: (.*)$")
errs = []
other = []
for ln in lines:
    m = pat.match(ln)
    if m:
        errs.append((m.group(1), int(m.group(2)), m.group(4)))
    elif ln.startswith("error:") or "error:" in ln:
        other.append(ln)

def area(path):
    p = path.replace("\\", "/")
    if "/gen/" in p or p.startswith("gen/"):
        return "مولَّد: R / BuildConfig / ViewBinding"
    i = p.find("app/src/main/java/")
    rel = p[i + len("app/src/main/java/"):] if i >= 0 else p
    parts = rel.split("/")
    if parts[:3] == ["com", "daftari", "app"]:
        return "/".join(parts[:5]) if len(parts) > 5 else "/".join(parts[:-1])
    return "/".join(parts[:4]) if len(parts) > 4 else "/".join(parts[:-1])

groups = collections.OrderedDict()
for f, l, msg in errs:
    groups.setdefault(area(f), []).append((f, l, msg))

total = len(errs) + len(other)
print("=" * 72)
if total == 0 and rc == "0":
    print("RESULT: OK")
    print("ملفات: %s · %s · أخطاء: 0" % (nfiles, timing))
    print("=" * 72)
    sys.exit(0)

print("RESULT: FAIL %d errors" % total)
print("ملفات: %s · %s" % (nfiles, timing))
print("=" * 72)
for a, items in sorted(groups.items(), key=lambda kv: -len(kv[1])):
    print("")
    print("## %s  —  %d خطأ" % (a, len(items)))
    for f, l, msg in items:
        print("%s:%d: %s" % (f, l, msg))
if other:
    print("")
    print("## أخطاء عامة (%d)" % len(other))
    for o in other:
        print(o)
print("")
print("=" * 72)
print("RESULT: FAIL %d errors" % total)
PY
}

# --------------------------------------------------------------------- main
MODE=run
TREE_ARG=""
RUN_DIR=""
while [ $# -gt 0 ]; do
  case "$1" in
    --detach) MODE=detach; shift;;
    --collect) MODE=collect; RUN_DIR="${2:-}"; shift 2;;
    --gen-only) MODE=genonly; shift;;
    --worker) MODE=worker; TREE_ARG="${2:-}"; RUN_DIR="${3:-}"; shift 3;;
    --run-dir) RUN_DIR="${2:-}"; shift 2;;
    -h|--help) sed -n '1,20p' "$0"; exit 0;;
    *) TREE_ARG="$1"; shift;;
  esac
done

if [ "$MODE" = collect ]; then
  [ -d "$RUN_DIR" ] || die "مفيش مجلد تشغيل: $RUN_DIR"
  if [ ! -f "$RUN_DIR/done" ]; then
    echo "لسه شغّال… (اللوج: $RUN_DIR/compile.log)"
    exit 3
  fi
  report "$RUN_DIR"
  exit 0
fi

[ -n "$TREE_ARG" ] || die "استخدم: $0 <مسار الشجرة>"
ensure_toolchain

if [ -z "$RUN_DIR" ]; then
  RUN_DIR="${TMPDIR:-/tmp}/verify-compile-$(date +%Y%m%d-%H%M%S)"
fi
mkdir -p "$RUN_DIR"

if [ "$MODE" = genonly ]; then
  TREE=$(stage_tree "$TREE_ARG" "$RUN_DIR/tree") || exit 2
  mkdir -p "$RUN_DIR"
  generate "$TREE" "$RUN_DIR/gen" "$RUN_DIR"
  echo "توليد: $(cat "$RUN_DIR/gen-ms") مللي ث · $(cat "$RUN_DIR/gen-cache") · $(find "$RUN_DIR/gen" -name '*.kt' | wc -l) ملف مولَّد"
  exit 0
fi

if [ "$MODE" = worker ]; then
  TREE=$(stage_tree "$TREE_ARG" "$RUN_DIR/tree") || exit 2
  echo "$TREE" > "$RUN_DIR/tree"
  run_compile "$TREE" "$RUN_DIR"
  exit 0
fi

if [ "$MODE" = detach ]; then
  # الشجرة بتتنسخ لمجلد التشغيل عشان ما تتغيّرش، والتشغيل بيكمل لو الاستدعاء قطع
  setsid nohup bash "$0" --worker "$TREE_ARG" "$RUN_DIR" \
      > "$RUN_DIR/detach.out" 2>&1 < /dev/null &
  echo "RUN_DIR: $RUN_DIR"
  echo "بيكمل في الخلفية. للنتيجة: $0 --collect $RUN_DIR"
  exit 0
fi

echo "== تجهيز الشجرة"
TREE=$(stage_tree "$TREE_ARG" "$RUN_DIR/tree") || exit 2
echo "   الشجرة: $TREE"
run_compile "$TREE" "$RUN_DIR"
report "$RUN_DIR"
