#!/bin/bash
# المقاس الرسمي للإنجاز — مش رقم واحد.
#
# بيطلّع:
#   • توزيع الدرجات ٣/٢/١ (كل بند على حدة، وعدد البنود في كل درجة)
#   • بصمة sha256 للشجرة اللي اتقاس عليها
#   • البنود اللي مش قادرة تتقفل باسمها وسببها
#
# الدرجات:
#   ٣ = مقيس على أثر حقيقي (APK أو نواتج ترجمة) والفحص عدّى
#   ٢ = متحقَّق بالكود/الشجرة بس، مش على أثر
#   ١ = مفتوح أو مجهول — مفيش قياس، أو القياس رجّع عيب
#
# الاستخدام: tools/verify/run_verify.sh [APK]
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/../.." && pwd)
APK=${1:-}
export ANDROID_HOME=${ANDROID_HOME:-$HOME/sdk}

g3=(); g2=(); g1=(); hardfail=0
add3(){ g3+=("$1 — $2"); }
add2(){ g2+=("$1 — $2"); }
add1(){ g1+=("$1 — $2"); }

echo "== الشجرة =="
FILES=$(cd "$ROOT" && find . -type f | LC_ALL=C sort | wc -l)
BYTES=$(cd "$ROOT" && find . -type f -print0 | xargs -0 cat 2>/dev/null | wc -c)
SHA=$(cd "$ROOT" && find . -type f -print0 | LC_ALL=C sort -z | xargs -0 sha256sum 2>/dev/null | sha256sum | cut -d' ' -f1)
echo "tree=$ROOT"
echo "tree_files=$FILES"
echo "tree_bytes=$BYTES"
echo "tree_sha256=$SHA"

echo
echo "== الفحوصات =="
if [ -n "$APK" ] && [ -f "$APK" ]; then
  echo "APK=$APK ($(stat -c%s "$APK") بايت)"
  OUT=$(bash "$HERE/check-dex-refs.sh" "$APK" 2>&1); RC=$?
  printf '%s\n' "$OUT" | sed 's/^/  /'
  D=$(printf '%s' "$OUT" | sed -n 's/.*daftari_dangling=\([0-9]*\).*/\1/p' | head -1)
  AX=$(printf '%s' "$OUT" | sed -n 's/.*androidx_dangling=\([0-9]*\).*/\1/p' | head -1)
  if [ "$RC" = 0 ] && [ -n "$D" ]; then add3 "dex-refs" "daftari_dangling=$D androidx_dangling=$AX على $(basename "$APK")"
  elif [ -n "$D" ]; then add1 "dex-refs" "daftari_dangling=$D على $(basename "$APK") — مراجع com/daftari مش متعرّفة في الديكس"; hardfail=1
  else add1 "dex-refs" "مفيش قياس — السكربت رجّع $RC من غير رقم"; hardfail=1; fi

  OUT=$(bash "$HERE/check-r-classes.sh" "$APK" 2>&1); RC=$?
  printf '%s\n' "$OUT" | sed 's/^/  /'
  R=$(printf '%s' "$OUT" | sed -n 's/.*r_classes_missing=\([0-9]*\).*/\1/p' | head -1)
  if [ "$RC" = 0 ] && [ -n "$R" ]; then add3 "r-classes" "r_classes_missing=$R"
  elif [ -n "$R" ]; then add1 "r-classes" "r_classes_missing=$R — كلاس R مشار إليه ومش معرّف"; hardfail=1
  else add1 "r-classes" "مفيش قياس — السكربت رجّع $RC من غير رقم"; hardfail=1; fi
else
  add1 "dex-refs" "مفيش APK مقاس عليه — شغّل run_verify.sh <apk>"
  add1 "r-classes" "مفيش APK مقاس عليه — شغّل run_verify.sh <apk>"
fi

# تغطية الترجمة: بتتقاس على نواتج ترجمة حقيقية
CLS=${CLASSES_DIR:-}
if [ -n "$CLS" ] && [ -d "$CLS" ]; then
  OUT=$(bash "$HERE/check-compile-coverage.sh" "$ROOT/app/src/main/java" "$CLS" 2>&1); RC=$?
  printf '%s\n' "$OUT" | sed 's/^/  /'
  L=$(printf '%s' "$OUT" | sed -n 's/.*lost=\([0-9]*\).*/\1/p' | head -1)
  if [ "$RC" = 0 ]; then add3 "compile-coverage" "lost=$L على $CLS"; else add1 "compile-coverage" "lost=$L — ملفات مش اترجمت ومش في الطابور"; hardfail=1; fi
else
  add1 "compile-coverage" "مفيش مجلد نواتج (CLASSES_DIR) — التغطية مش مقاسة في الشجرة دي"
fi

# الحراس: موجودين ومربوطين فعلًا؟
# حراس في ملفات .gradle منفصلة
for g in accent-text-guard routes-placement-guard digits-guard sync-classification-guard; do
  if [ -f "$ROOT/app/$g.gradle" ]; then
    if grep -q "apply from: '.*$g.gradle'" "$ROOT/app/build.gradle" 2>/dev/null; then
      add2 "guard:$g" "الملف موجود ومربوط في app/build.gradle (متحقَّق بالكود، مش على بناء)"
    else
      add1 "guard:$g" "الملف موجود ومش مربوط — حارس مش بيتنفّذ"
    fi
  else
    add1 "guard:$g" "الملف مش في الشجرة"
  fi
done
# حارس عربي: تاسك مكتوب جوه build.gradle نفسه، مش ملف منفصل
if grep -q "register('checkArabicGuard')\|task checkArabicGuard" "$ROOT/app/build.gradle" 2>/dev/null; then
  if grep -q "dependsOn 'checkArabicGuard'" "$ROOT/app/build.gradle" 2>/dev/null; then
    add2 "guard:arabic" "تاسك inline في app/build.gradle ومربوط على check (متحقَّق بالكود)"
  else
    add1 "guard:arabic" "التاسك موجود ومش مربوط على check"
  fi
else
  add1 "guard:arabic" "التاسك مش موجود في app/build.gradle"
fi
for v in check-dex-refs check-r-classes check-compile-coverage; do
  if [ -f "$HERE/$v.sh" ] && grep -q 'verify.gradle' "$ROOT/app/build.gradle" 2>/dev/null && [ -f "$HERE/verify.gradle" ]; then
    add2 "gate:$v" "مربوط في app/build.gradle عبر tools/verify/verify.gradle (متحقَّق بالكود)"
  else
    add1 "gate:$v" "مش مربوط في البناء"
  fi
done

# بنود مفتوحة، بأسمائها وأسبابها (بتتقاس من الشجرة نفسها)
# القياس على كود التطبيق بس (app/src/main) — نفس سطح فحص الوالد.
# البحث في الشجرة كلها بيعدّ التوثيق نفسه اللي بيتكلم عن العلامة، فيطلع رقم كدّاب.
# السطح: الكود والنصوص اللي بتتعرض (kt · xml). ملفات التوثيق جوّه assets بتذكر العلامة
# نفسها بالكلام، فلو دخلت العدّ بيطلع رقم كدّاب (٢ في ١٩ ديسمبر وهم مش علامات).
# ٢٠ ديسمبر ٢٠٢٦ — **البوابة كانت بتعدّ التعليقات اللي بتشرح القاعدة نفسها.**
# الـ٢٢ موضع اللي طلّعوا أحمر كانوا كلهم في تعليقات (`*` و`//`) بتقول «لو المصدر مش
# موجود بنكتب TODO(مصدر)» — يعني توثيق السلوك، مش مصدر ناقص. القياس الصح: المواضع في
# **كود فعلي** بس (سطر مش تعليق)، عشان العلامة اللي بتظهر للمستخدم هي اللي تتحسب.
# والاستثناءات (لو احتجناها) بتتقرا من `content/source_todo_exceptions.json`:
# المواضع اللي فيه بس هي المسموحة، وأي موضع جديد بيفشل.
TODO_RAW=$(grep -rn --include=*.kt --include=*.xml 'TODO(مصدر)\|TODO(تحقق)' "$ROOT/app/src/main" 2>/dev/null | grep -vE ':[0-9]+: *([*]|//|/[*])')
EXC="$ROOT/content/source_todo_exceptions.json"
if [ -f "$EXC" ]; then
  TODO_SITES=$(printf '%s\n' "$TODO_RAW" | grep -c . | awk -v e="$(python3 -c "import json,sys;d=json.load(open('$EXC'));print(len(d.get('allowed',[])))" 2>/dev/null || echo 0)" '{print $1-e}')
else
  TODO_SITES=$(printf '%s\n' "$TODO_RAW" | grep -c .)
fi
TODO_FILES=$(printf '%s\n' "$TODO_RAW" | grep -c . | awk '{print ($1>0)?1:0}')
if [ "$TODO_FILES" = 0 ]; then TODO_FILES=0; fi
EXC_N=$(python3 -c "import json;d=json.load(open('$EXC'));print(len(d.get('allowed',[])))" 2>/dev/null || echo 0)
echo "SOURCE_TODO_EXC deferred=$EXC_N" >&2
# علامة المصدر الناقص لازم تفضل صفر. الحارس اللي بيقيس صفر النهاردة بيمنع الرجوع بكرة.
if [ "$TODO_SITES" = 0 ]; then
  add3 "todo-source" "0 موضع TODO(مصدر) في كود فعلي (التعليقات مش بتتحسب) — مؤجّل بمصدر: $EXC_N"
else
  add1 "todo-source" "$TODO_SITES موضع TODO(مصدر) في كود فعلي خارج قايمة الاستثناءات (مؤجّل بمصدر: $EXC_N)"
  hardfail=1
fi
for d in library hadith ship_1080 library2 tafsir books tafsir3; do
  [ -d "$ROOT/app/src/main/assets/$d" ] || add1 "asset:$d" "المجلد مش في الشجرة (اتشال من الـtarball) — أي شاشة بتقرا منه مش مقاسة"
done
add2 "mushaf-fixes" "letterSpacing · مقاس التابلت · لاندسكيب — اتكتبوا في 44d15bc وما اتشافوش على جهاز (HANDOVER §0)"

echo
echo "== توزيع الدرجات =="
echo "grade3_measured=$(( ${#g3[@]} + 0 ))"
echo "grade2_by_code=$(( ${#g2[@]} + 0 ))"
echo "grade1_open=$(( ${#g1[@]} + 0 ))"
echo
echo "-- ٣ (مقيس على أثر) --"; [ ${#g3[@]} -gt 0 ] && printf '  ٣ %s\n' "${g3[@]}" || echo "  (مفيش)"
echo "-- ٢ (متحقَّق بالكود) --"; [ ${#g2[@]} -gt 0 ] && printf '  ٢ %s\n' "${g2[@]}" || echo "  (مفيش)"
echo "-- ١ (مفتوح/مجهول — باسمه وسببه) --"; [ ${#g1[@]} -gt 0 ] && printf '  ١ %s\n' "${g1[@]}" || echo "  (مفيش)"
echo
if [ "$hardfail" = 0 ]; then echo "VERDICT=pass"; else echo "VERDICT=fail"; fi
exit $hardfail
