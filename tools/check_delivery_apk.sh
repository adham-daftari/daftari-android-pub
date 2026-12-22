#!/usr/bin/env bash
# بوابة تسليم: أي APK بيتسلّم للمستخدم لازم يعدّي الفحصين دول.
#   1. موقّع بمفتاح الإصدار المسجّل في جوجل (SHA-1) — مش مفتاح debug ولا مفتاح QA مؤقت.
#   2. جواه أصول التطبيق (مكتبة/أذكار/خطوط)، مش نسخة ناقصة بتشتغل وتبان سليمة.
# الاستخدام: tools/check_delivery_apk.sh app/build/outputs/apk/release/app-release.apk
set -uo pipefail
APK="${1:?usage: check_delivery_apk.sh <apk>}"
# ٢٢ ديسمبر ٢٠٢٦ — البصمة دي كانت **مختلفة** عن اللي في gradle.properties
# (a0250b65… مقابل E5:4E:03…)؛ الاتنين بقوا قيمة واحدة من مصدر واحد:
# `keytool -list -v -keystore daftari-release.jks -alias daftari` → سطر SHA1.
EXPECTED_SHA1="f818da84d51b96e390c9bba702774f700542f004"
MIN_ASSETS=1000
fail=0

[ -f "$APK" ] || { echo "FAIL: مفيش ملف في $APK"; exit 1; }
AS=$(ls "${ANDROID_HOME:-$HOME/sdk}"/build-tools/*/apksigner 2>/dev/null | tail -1)
[ -n "$AS" ] || { echo "FAIL: apksigner مش موجود"; exit 1; }

CERTS=$("$AS" verify --print-certs "$APK" 2>&1) || { echo "FAIL: apksigner رفض الملف"; echo "$CERTS" | head -5; exit 1; }
GOT_SHA1=$(printf '%s\n' "$CERTS" | grep -m1 'SHA-1 digest' | sed 's/.*: *//' | tr -d ':' | tr 'A-F' 'a-f')
GOT_DN=$(printf '%s\n' "$CERTS" | grep -m1 'certificate DN' | sed 's/.*: *//')
if [ "$GOT_SHA1" = "$EXPECTED_SHA1" ]; then
  echo "OK   التوقيع: $GOT_DN · SHA-1 $GOT_SHA1"
else
  echo "FAIL التوقيع: $GOT_DN · SHA-1 $GOT_SHA1 — المفروض $EXPECTED_SHA1"; fail=1
fi

N=$(unzip -l "$APK" | grep -c ' assets/')
if [ "$N" -ge "$MIN_ASSETS" ]; then
  echo "OK   الأصول: $N ملف جوه الـAPK"
else
  echo "FAIL الأصول: $N ملف بس (الحد $MIN_ASSETS) — النسخة ناقصة"; fail=1
fi

# الـdex لازم يكون فيه مكتباته، مش كلاساتنا بس.
# النسخة اللي فيها ٣٢٦٤ كلاس كلهم com.daftari بتتثبت وبتقفل فورًا: AppCompatActivity
# مش موجودة، والـmanifest بيشاور على CoreComponentFactory وInitializationProvider.
# الفحص بيقرا جدول class_defs جوه الـdex (dexdump -l plain) — تعريفات فعلية مش بحث نصّي.
DD=$(ls "${ANDROID_HOME:-$HOME/sdk}"/build-tools/*/dexdump 2>/dev/null | tail -1)
AAPT=$(ls "${ANDROID_HOME:-$HOME/sdk}"/build-tools/*/aapt2 2>/dev/null | tail -1)
MIN_CLASSES=8000
TDX=$(mktemp -d); trap 'rm -rf "$TDX"' EXIT
if [ -n "$DD" ]; then
  unzip -o -q "$APK" 'classes*.dex' -d "$TDX" 2>/dev/null
  NDEX=$(ls "$TDX"/classes*.dex 2>/dev/null | wc -l)
  for f in "$TDX"/classes*.dex; do "$DD" -l plain "$f" 2>/dev/null; done \
    | grep 'Class descriptor' | sed 's/.*: //' | sort -u > "$TDX/cls.txt"
  NCLS=$(wc -l < "$TDX/cls.txt")
  for need in 'Landroidx/appcompat/app/AppCompatActivity;' 'Lkotlin/jvm/internal/Intrinsics;' \
              'Landroidx/core/app/CoreComponentFactory;' 'Landroidx/startup/InitializationProvider;'; do
    if grep -qxF "'$need'" "$TDX/cls.txt"; then
      echo "OK   dex: $need موجود"
    else
      echo "FAIL dex: $need مش موجود — المكتبات ما دخلتش الـdex، التطبيق هيقفل عند الإقلاع"; fail=1
    fi
  done
  if [ "$NCLS" -ge "$MIN_CLASSES" ]; then
    echo "OK   dex: $NCLS كلاس في $NDEX ملف"
  else
    echo "FAIL dex: $NCLS كلاس بس في $NDEX ملف (الحد $MIN_CLASSES) — dex من غير مكتبات"; fail=1
  fi
else
  echo "FAIL dex: dexdump مش موجود فمقدرناش نفحص الـdex"; fail=1
fi

# مكتبة الكتب: لو ناقصة، التطبيق بيفتح ويقول «ستُحمَّل كتب المكتبة في تحديث قادم»
# — نسخة بتفتح ومكتبتها فاضية، وده أسوأ من نسخة مش بتفتح لأنها بتبان سليمة.
LIB_SRC="$(dirname "$APK")/../nonexistent"
for cand in "app/src/main/assets/library" "$HOME/daftari-assets/tree/app/src/main/assets/library"; do
  [ -d "$cand" ] && { LIB_SRC="$cand"; break; }
done
if [ -d "$LIB_SRC" ]; then
  unzip -l "$APK" | awk '$4 ~ /^assets\/library\// {print $1"\t"$4}' > "$TDX/lib_apk.txt" 2>/dev/null
  NAPK=$(wc -l < "$TDX/lib_apk.txt")
  NSRC=$(find "$LIB_SRC" -type f | wc -l)
  if [ "$NAPK" -ge "$NSRC" ] && [ "$NSRC" -gt 0 ]; then
    echo "OK   مكتبة: $NAPK ملف جوه الـAPK (السورس $NSRC)"
  else
    echo "FAIL مكتبة: $NAPK ملف جوه الـAPK والسورس $NSRC — ناقص $((NSRC - NAPK)) ملف"; fail=1
  fi
  MISS=$(python3 - "$LIB_SRC" "$TDX/lib_apk.txt" <<'PY'
import os, sys
src, lst = sys.argv[1], sys.argv[2]
seen = {}
for line in open(lst):
    parts = line.rstrip("\n").split("\t")
    if len(parts) == 2:
        seen[parts[1].replace("assets/library/", "")] = int(parts[0])
bad = []
for root, _, files in os.walk(src):
    for fn in files:
        p = os.path.join(root, fn); rel = os.path.relpath(p, src)
        if rel not in seen:
            bad.append(rel + " (غايب)")
        elif seen[rel] != os.path.getsize(p):
            bad.append(rel + " (" + str(seen[rel]) + " != " + str(os.path.getsize(p)) + ")")
print("\n".join(bad[:8]))
print("COUNT=" + str(len(bad)))
PY
)
  NBAD=$(printf '%s\n' "$MISS" | sed -n 's/^COUNT=//p')
  if [ "${NBAD:-0}" = 0 ]; then
    echo "OK   مكتبة: كل ملف مطابق في الحجم للسورس"
  else
    echo "FAIL مكتبة: $NBAD ملف ناقص أو مقصوص"; printf '%s\n' "$MISS" | grep -v '^COUNT=' | sed 's/^/     - /'; fail=1
  fi
else
  echo "تخطّي: مجلد مكتبة السورس مش موجود فمقدرناش نقارن"
fi
# ملفات البحث والقرآن: بتتقرا من الـassets مباشرة ومش بتتبني، فلازم تكون جوّه.
for f in assets/fts.db assets/quran.db assets/library/library-fts.db assets/library2/adhkar.json; do
  SZ=$(unzip -l "$APK" "$f" 2>/dev/null | awk 'NR==4{print $1}')
  if [ -n "${SZ:-}" ] && [ "${SZ:-0}" -gt 1000 ] 2>/dev/null; then
    echo "OK   أصل: $f ($SZ بايت)"
  else
    echo "FAIL أصل: $f مش موجود أو فاضي جوه الـAPK"; fail=1
  fi
done

# ملفات dex لازم تكون في جذر الأرشيف بالاسم الصح — لو اتحطت في مجلد، أندرويد بيقرا
# classes.dex بس والباقي يضيع.
ROOTDEX=$(unzip -l "$APK" | awk '{print $4}' | grep -E '^classes[0-9]*\.dex$' | sort | tr '\n' ' ')
NROOT=$(printf '%s' "$ROOTDEX" | wc -w)
STRAYDEX=$(unzip -l "$APK" | awk '{print $4}' | grep -E 'classes[0-9]*\.dex$' | grep -vE '^classes[0-9]*\.dex$' | head -5)
if [ "$NROOT" -ge 1 ] && [ -z "$STRAYDEX" ]; then
  echo "OK   dex: في الجذر: $ROOTDEX"
else
  echo "FAIL dex: مكان خاطئ — في الجذر [$ROOTDEX] وفي مجلد [$STRAYDEX]"; fail=1
fi
# كل كلاس مذكور في الـmanifest لازم يكون موجود في الـdex — مش بس الأربعة المشهورة.
if [ -n "$AAPT" ] && [ -s "$TDX/cls.txt" ]; then
  "$AAPT" dump xmltree --file AndroidManifest.xml "$APK" 2>/dev/null \
    | grep -oE 'android:name\(0x01010003\)="[^"]+"' | sed 's/.*="//; s/"$//' | sort -u > "$TDX/mannames.txt"
  NMAN=$(python3 - "$TDX/cls.txt" "$TDX/mannames.txt" <<'PY'
import sys
alldex = set(l.strip() for l in open(sys.argv[1]))
names = [l.strip() for l in open(sys.argv[2]) if l.strip()]
skip_prefix = ('android.permission.', 'android.intent.', 'android.appwidget.action.',
               'androidx.profileinstaller.action.', 'android.hardware.', 'android.app.shortcuts',
               'android.appwidget.provider', 'android.support.FILE_PROVIDER_PATHS')
miss = []
for n in names:
    if n.startswith(skip_prefix) or '.' not in n:
        continue
    if n.split('.')[-1].isupper():
        continue
    if "'L" + n.replace('.', '/') + ";'" not in alldex:
        miss.append(n)
print(len(miss))
for m in miss[:8]:
    print('     - ' + m)
PY
)
  NMANN=$(printf '%s\n' "$NMAN" | head -1)
  if [ "${NMANN:-0}" = 0 ]; then
    echo "OK   manifest: كل كلاس مذكور فيه موجود في الـdex"
  else
    echo "FAIL manifest: $NMANN كلاس مذكور ومش موجود في الـdex"; printf '%s\n' "$NMAN" | tail -n +2; fail=1
  fi
fi

# سلامة المراجع: كل نوع بيشاور عليه الـdex لازم يكون معرَّف جوّاه أو في android.jar.
# ده بيمسك كل عيلة «جرة ناقصة» مرة واحدة (مثلًا R.jar ما دخلش الـd8 → ٦٢ مرجع معلّق).
if [ -n "$DD" ] && [ -s "$TDX/cls.txt" ]; then
  "$DD" -d "$TDX"/classes*.dex 2>/dev/null | grep -oE 'L[A-Za-z0-9_$]+(/[A-Za-z0-9_$]+)+;' | sort -u > "$TDX/refs.txt"
  if [ -n "$AAPT" ]; then
    unzip -l "${ANDROID_HOME:-$HOME/sdk}/platforms/android-33/android.jar" 2>/dev/null \
      | grep -oE '[A-Za-z0-9_/$]+\.class' | sed 's#\.class#;#; s#^#L#' | sort -u > "$TDX/android.txt"
  fi
  cat "$TDX/cls.txt" "$TDX/android.txt" 2>/dev/null | tr -d "'" | sort -u > "$TDX/have.txt"
  comm -23 "$TDX/refs.txt" "$TDX/have.txt" > "$TDX/missing.txt"
  ALLOWF="$(dirname "$0")/dangling-refs-allowlist.txt"
  [ -f "$ALLOWF" ] && grep -v '^#' "$ALLOWF" | grep -v '^$' | cut -d'|' -f1 | sort -u > "$TDX/allow.txt" || : > "$TDX/allow.txt"
  comm -23 "$TDX/missing.txt" "$TDX/allow.txt" > "$TDX/unexplained.txt"
  KNOWN=$(comm -12 "$TDX/missing.txt" "$TDX/allow.txt" | wc -l)
  UNEX=$(wc -l < "$TDX/unexplained.txt")
  if [ "$UNEX" -eq 0 ]; then
    echo "OK   مراجع: مفيش مرجع ناقص غير مفسر (معلّق معروف ومكتوب: $KNOWN)"
  else
    echo "FAIL مراجع: $UNEX نوع بيشاور عليه الـdex ومش موجود — NoClassDefFoundError وقت التشغيل"; head -12 "$TDX/unexplained.txt"; fail=1
  fi
fi

# الموارد: كل رقم R في الكود لازم يكون موجود في resources.arsc اللي جوّه الـAPK.
# لو R.jar اتولّد قبل آخر تعديل على res/، الأرقام تختلف — والنتيجة Resources$NotFoundException عند inflate.
RJR="app/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/release/R.jar"
JAVAP=$(ls "${JAVA_HOME:-}"/bin/javap 2>/dev/null || which javap 2>/dev/null)
if [ -f "$RJR" ] && [ -n "$JAVAP" ] && [ -n "$AAPT" ]; then
  RDX="$TDX/rjar"; mkdir -p "$RDX"
  unzip -o -q "$PWD/$RJR" -d "$RDX" 2>/dev/null
  find "$RDX" -name '*.class' | sed 's#^'"$RDX"'/##; s#\.class$##; s#/#.#g' > "$TDX/rc.txt"
  "$JAVAP" -constants -p -cp "$RDX" $(cat "$TDX/rc.txt") 2>/dev/null > "$TDX/rj.txt"
  "$AAPT" dump resources "$APK" > "$TDX/arsc.txt" 2>&1
  RESOUT=$(python3 - "$TDX/rj.txt" "$TDX/arsc.txt" <<'PY'
import re, sys
ids=set()
for line in open(sys.argv[2], errors='ignore'):
    m=re.search(r'resource (0x7f[0-9a-f]+)', line)
    if m: ids.add(int(m.group(1),16))
cur=None; miss=[]; total=0
for line in open(sys.argv[1], errors='ignore'):
    mm=re.search(r'class (\S+)', line)
    if mm: cur=mm.group(1)
    m2=re.search(r'static final int (\w+) = (-?\d+)', line)
    if m2 and cur and 'R$styleable' not in cur:
        total+=1
        v=int(m2.group(2))
        if v not in ids: miss.append(cur+'.'+m2.group(1)+'='+hex(v))
print('TOTAL='+str(total)); print('MISS='+str(len(miss)))
for m in miss[:8]: print('  - '+m)
PY
)
  MT=$(printf '%s\n' "$RESOUT" | sed -n 's/^MISS=//p')
  TT=$(printf '%s\n' "$RESOUT" | sed -n 's/^TOTAL=//p')
  if [ "${MT:-1}" = 0 ]; then
    echo "OK   موارد: $TT رقم R كلهم موجودين في resources.arsc"
  else
    echo "FAIL موارد: $MT من $TT رقم R مش موجودين في resources.arsc — Resources\$NotFoundException"; printf '%s\n' "$RESOUT" | grep '^  - '
    fail=1
  fi
else
  echo "تخطّي: R.jar أو javap مش موجودين، فحص الموارد ما اتعملش"
fi

# نسخة debug بتبان شغالة وبتتركب، بس مش هي اللي المفروض تتسلّم (وفيها debuggable).
if [ -n "$AAPT" ]; then
  if "$AAPT" dump badging "$APK" 2>/dev/null | grep -q 'application-debuggable'; then
    echo "FAIL النسخة debuggable — دي build من نوع debug، مش release"; fail=1
  else
    echo "OK   مش debuggable (release)"
  fi
else
  echo "تخطّي: aapt2 مش موجود، فحص debuggable ما اتعملش"
fi

# البند ١٩: أنماط Regex لازم تكون مقبولة عند ICU (محرّك أندرويد) مش عند JVM بس.
# `}` غير متهرّبب جوّه character class بيموت الكلاس كله في <clinit> على الجهاز.
REGEX_SRC=""
for cand in "app/src/main" "$HOME/dfin2/app/src/main"; do
  [ -d "$cand" ] && { REGEX_SRC="$cand"; break; }
done
if [ -n "$REGEX_SRC" ]; then
  ROUT=$(python3 "$(dirname "$0")/check_regex_icu.py" "$REGEX_SRC" 2>&1); RRC=$?
  if [ "$RRC" = 0 ]; then
    echo "OK   regex: $(printf '%s\n' "$ROUT" | tail -1) — مفيش قوس غير متهرّب"
  else
    echo "FAIL regex: نمط بيرمي PatternSyntaxException على ICU"; printf '%s\n' "$ROUT" | grep '^FAIL' | head -8; fail=1
  fi
else
  echo "تخطّي: مجلد السورس مش موجود ففحص الـregex ما اتعملش"
fi

# البند ٢٠: ممنوع أي مدخل META-INF. بلوك توقيع v1 (JAR signing) هو اللي كان بيخلي
# أندرويد يقول «الحزمة تبدو غير صالحة» في v6 وv7. التوقيع v2+v3 بيعيش في APK Signing
# Block مش في الأرشيف — فأي مدخل META-INF معناه إن v1 اتشغّل، والبند ده FAIL.
NMETA=$(unzip -l "$APK" | awk '{print $4}' | grep -ci '^META-INF/' || true)
if [ "${NMETA:-0}" = 0 ]; then
  echo "OK   META-INF: صفر مدخل (توقيع v2+v3 بس)"
else
  echo "FAIL META-INF: $NMETA مدخل — بلوك v1 رجع، لازم توقيع جديد بـ--v1-signing-enabled false"; unzip -l "$APK" | awk '{print $1, $4}' | grep -i '^ *[0-9]* META-INF/' | head -5; fail=1
fi

# البند ٢١: ممنوع نداء قاعدة بيانات «حاجز» من الخيط الرئيسي في مسار رسم شاشة.
# الشجرة مفيهاش allowMainThreadQueries، ودوال Room غير suspend بترمي
# IllegalStateException على Main — الشاشة تطلع فاضية أو الزر يسجّل في صمت.
# دوال suspend آمنة (Room بيحوّلها على queryExecutor) فمش بتتحسب.
DBSRC=""
for cand in "app/src/main" "$HOME/dfin2/app/src/main"; do
  [ -d "$cand" ] && { DBSRC="$cand"; break; }
done
if [ -n "$DBSRC" ]; then
  DOUT=$(python3 "$(dirname "$0")/check_mainthread_db.py" "$DBSRC" 2>&1); DRC=$?
  if [ "$DRC" = 0 ]; then
    echo "OK   DB-main: $(printf '%s\n' "$DOUT" | tail -1) — مفيش نداء حاجز على Main في مسار شاشة"
  else
    echo "FAIL DB-main: نداء قاعدة بيانات حاجز على الخيط الرئيسي"; printf '%s\n' "$DOUT" | grep '^FAIL' | head -8; fail=1
  fi
else
  echo "تخطّي: مجلد السورس مش موجود ففحص الـDB ما اتعملش"
fi

SIZE=$(du -h "$APK" | cut -f1); echo "الحجم: $SIZE"
[ "$fail" = 0 ] && echo "النسخة صالحة للتسليم" || echo "مش صالحة للتسليم"
exit "$fail"
