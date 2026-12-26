#!/usr/bin/env bash
# بوابة ما قبل الـpush — **الحوارس اللي بتشتغل من غير gradle ولا إيمولايتر**.
#
# ٢٤ ديسمبر ٢٠٢٦ — اتعملت بعد خسارتين في نفس اليوم:
#   ١) إصلاح `U.digits` فضل في الشغل من غير `git add`، فالحارس حمر على `main`.
#   ٢) `ink: Int = GOLD_INK` في `B2.section` كسر `verifyTextTokenGuard`، والجولة الكاملة
#      (٤٠ دقيقة × ٤ إيمولايترز) فشلت على حارس بيتلقط في ٥ ثواني محليًا.
#
# القاعدة: **مفيش push من غير ما السكربت ده يعدّي**. كل حارس هنا بيشتغل offline وبيسيب
# الشجرة زي ما هي (الفحص بس)، و`--selftest` بيزرع مخالفة ويتأكد إن الحارس بيحمر.
#
# الاستخدام:
#   bash tools/verify/preflight.sh          # كل الفحوص
#   bash tools/verify/preflight.sh --quick  # الفحوص السريعة بس (بدون سيلف-تستات الشجرة)
set -uo pipefail
cd "$(dirname "$0")/../.." || exit 2

QUICK=0
[ "${1:-}" = "--quick" ] && QUICK=1

FAIL=0
PASS=0
SKIP=0
FAILED_NAMES=""

run() {
  local name="$1"; shift
  local out code
  out=$("$@" 2>&1)
  code=$?
  if [ $code -eq 0 ]; then
    PASS=$((PASS + 1))
    printf 'PREFLIGHT OK    %-42s %s\n' "$name" "$(printf '%s' "$out" | tail -1 | cut -c1-90)"
  else
    FAIL=$((FAIL + 1))
    FAILED_NAMES="$FAILED_NAMES $name"
    printf 'PREFLIGHT RED   %-42s\n' "$name"
    printf '%s\n' "$out" | tail -12 | sed 's/^/                /'
  fi
}

skip() {
  SKIP=$((SKIP + 1))
  printf 'PREFLIGHT SKIP  %-42s %s\n' "$1" "$2"
}

# ---------------------------------------------------------------- حوارس الشجرة
# ١) توكن النص مش تعبئة — اللي كسر الجولة النهاردة.
# ٢٤ ديسمبر ٢٠٢٦ — **البناء اتكسر مرتين وpreflight قال أخضر.** تعديل جراحي ساب قوسين
# زيادة في `TabInset.kt`، والـCI (بعد ~١٠ دقايق) هو اللي كشفه. الحارس ده بيمسك أشهر
# غلطة تعديل جراحي من غير gradle. مثبت أحمر على الملف المكسور نفسه (`acfcf10` = -2).
run "kotlin_balance"               python3 tools/verify/kotlin_balance.py app/src/main/java
# ٢٤ ديسمبر ٢٠٢٦ — **الحقل اللي في السجل ومحدش بيقراه.** النهاردة اتكرر ٦ مرات
# (sharh · ٧٢٦ كتلة · sharh_status · صف الصلاة · العدّاد · التاب). الحارس بيقارن
# أسماء الحقول اللي القارئ بيقراها بأسماء الحقول اللي في أول سجل من كل كتاب.
run "reader_fields"                python3 tools/verify/reader_fields.py --books app/src/main/assets/library/books
# ٢٤ ديسمبر ٢٠٢٦ — **قاعدة المستخدم: 1234 بس.** الجولة لقت ٧ شاشات فيها أرقام هندية
# جاية من المحتوى (مش من `U.digits`)، فحارس gradle عدّاها. ده بيفحص نصوص الكود؛
# والنص المعروض بيتفحص في جولة اللقطات (`route_shots.sh`).
run "hindi_digits"                 python3 tools/verify/hindi_digits.py --kotlin app/src/main/java
run "text_token_guard"            python3 tools/verify/text_token_guard.py
run "gold_text_guard"            python3 tools/verify/gold_text_guard.py
# ٢) كل مسار في Routes.open له سطر في قايمة الدخان.
run "check_route_coverage"        python3 tools/verify/check_route_coverage.py
# ٣) شاشات الدفعات: كل شاشة بتحفظ ولا لأ.
run "stream_a_check"              python3 tools/verify/stream_a_check.py
# ٢٤ ديسمبر ٢٠٢٦ — **سجل المصادر: تحذير محلي، بوابة في الـCI.** الملف بيتشحن من ريبو
# المحتوى (٣٦ عيب محتوى: ٣٥ بلا حالة و`hisnmuslim` مؤكد بلا نص)، ومش هيتصلح في كوميت
# كود. فمحليًا بيقول الرقم بـ`--warn-only`، وفي `guards-sweep` بيفشل فعلًا.
run "check_credits (warn)"        python3 tools/verify/check_credits.py --warn-only
# ٤) الشاشات اليتيمة (الاتجاه التاني) — لو السكربت موجود.
# 3b) reversed ratios - WARNING not failure. "N / M" inside an Arabic paragraph
# gets its two number runs reordered (see bidi_ratio.py). The script always exits
# 0, so the line shows OK with a count; the list itself goes to the log.
# 3c) symbols: does Obj.CONST exist inside Obj? B2.INK2 passed every guard here and
# died in CI with Unresolved reference. Seconds, no kotlinc.
run "check_symbols (changed)"      python3 tools/verify/check_symbols.py --changed
run "bidi_ratio (تحذير)"           python3 tools/verify/bidi_ratio.py app/src/main/java
run "check_color_names"            python3 tools/verify/check_color_names.py
# ٢٥ ديسمبر ٢٠٢٦ — **كل رواية بخطها.** كل الروايات كانت بترسم بخط حفص، ونص ورش طلع
# فيه «؟» والتشكيل اتزح. الحارس بيتأكد إن `riwayat/mushaf/<id>.json` → `font.file`
# موجود في `riwayat/fonts/`. محليًا مفيش assets فبيقول SKIP بالسبب (مش نجاح صامت).
run "check_riwayah_fonts"          python3 tools/verify/check_riwayah_fonts.py
# ٢٦ ديسمبر ٢٠٢٦ — **البسملة مرتين في ورش.** في ورش/قالون/السوسي/الدوري `ayah_starts[0]=4`
# (البسملة مش آية) فبتتسحب كسطر نص، والكود كان بيضيف سطر بسملة تاني بعد شريط العنوان لأن
# `firstAyahIsBasmalah(1)` بيرجّع false. الحارس بيقيس من ملفات الروايات: البسملة تترسم مرة
# واحدة في الصفحة الأولى لكل رواية، وشرط الإضافة في الكود بيشوف السطر اللي فاته.
run "check_basmalah_once"          python3 tools/verify/check_basmalah_once.py
# ٢٦ ديسمبر ٢٠٢٦ — **ماركداون سايب في نص بيظهر للمستخدم.** لقطة QItm0531 بتعرض
# «**مفيش جدول مكتوب جوّه التطبيق.**» — النجمتين حرفيتين. الحارس بيمسك `"**` في أي
# ملف Kotlin، وبيستثني ملفات توليد المستند بالاسم مع السبب.
run "check_ui_markdown"            python3 tools/verify/check_ui_markdown.py
# ٢٥ ديسمبر ٢٠٢٦ — **الاسم اللي بيتنادى ومش موجود.** إعادة تسمية توكن خلّت ٢٨٤ استدعاء
# لـ`B4.accentInk(` من غير دالة، والحراس كلها طلعت خضرا لأنها بتقيس أنماط نص مش أسماء.
run "check_names_resolve"          python3 tools/verify/check_names_resolve.py
run "check_b2_names"               python3 tools/verify/check_b2_names.py
# ٢٥ ديسمبر ٢٠٢٦ — **القايمة بتفارق الشجرة.** ١١ شاشة كانت في `Routes.open` ومش في
# `routes-all.txt`، يعني بتترسم ومحدش بيبص عليها مهما كبّرت الجولة.
run "check_routes_cover"           python3 tools/verify/check_routes_cover.py
# ٢٥ ديسمبر ٢٠٢٦ — **الاتجاه اللي مكانش موجود.** `check_routes_cover` بيسأل: كل مسار
# في `Routes` ليه لقطة؟ ده بيسأل: كل شاشة في الشجرة إما في `Routes` أو معلنة «بتتفتح
# بالكود» ومعاها لقطة. ٦٥ شاشة (فيهم قارئ الكتب والفتاوى والمزامنة) مكانوش في أي جولة.
# (المكان ده كان `if [ -f screens_reachability.py ]` — ملف مش موجود، فالحارس كان
#  بيتخطّى بصمت في كل run. بوابة بتقول «SKIP» كل مرة = بوابة مش موجودة.)
run "screens_cover"                python3 tools/verify/check_screens_cover.py

# ---------------------------------------------------------------- سيلف-تستات
if [ "$QUICK" -eq 0 ]; then
  run "check_symbols --selftest"      python3 tools/verify/check_symbols.py --selftest
  run "bidi_ratio --selftest"         python3 tools/verify/bidi_ratio.py --selftest
  run "coverage_register --selftest"  python3 tools/verify/coverage_register.py --selftest
  run "shard_gate --selftest"         python3 tools/verify/shard_gate.py --selftest
  # ٢٦ ديسمبر ٢٠٢٦ — بوابة البناء: «لسه شغال» ≠ «أحمر». جولة r618j ختمت كل الآرتيفاكتس
  # `red-unit-tests` والاختبارات خلصت نجاح بعدها بدقايق. السيلف-تست بيثبت الانتظار
  # وانتهاء المدة (بساعة وهمية، بلا شبكة ولا نوم).
  run "require_green_build --selftest" python3 .github/scripts/require_green_build.py --selftest
  run "text_token_guard --selftest"   python3 tools/verify/text_token_guard.py --selftest
  run "gold_text_guard --selftest"   python3 tools/verify/gold_text_guard.py --selftest
  run "kotlin_balance --selftest"     python3 tools/verify/kotlin_balance.py --selftest
  run "reader_fields --selftest"      python3 tools/verify/reader_fields.py --selftest
  run "hindi_digits --selftest"       python3 tools/verify/hindi_digits.py --selftest
  run "audit_library --selftest"      python3 tools/verify/audit_library.py --selftest
  run "asset_guard --selftest"        python3 tools/verify/asset_guard.py --selftest
  run "check_tashkeel --selftest"     python3 tools/verify/check_tashkeel.py --selftest
  run "check_color_names --selftest"  python3 tools/verify/check_color_names.py --selftest
  run "check_riwayah_fonts --selftest" python3 tools/verify/check_riwayah_fonts.py --selftest
  run "check_basmalah_once --selftest" python3 tools/verify/check_basmalah_once.py --selftest
  run "check_ui_markdown --selftest"  python3 tools/verify/check_ui_markdown.py --selftest
  # ٢٦ ديسمبر ٢٠٢٦ — شاشة المستخدم ما تعرضش مواصفة بناء: سبع شاشات كانت في شبكة
  # الأبواب ونصها معمار كود/خطوات بناء. الحارس بيربط placement بالنص المعروض.
  run "check_spec_screens --selftest" python3 tools/verify/check_spec_screens.py --selftest
  run "check_shard_inputs --selftest" python3 tools/verify/check_shard_inputs.py --selftest
# ٢٦ ديسمبر ٢٠٢٦ — **نفس الغلطة مرتين:** حارس بيقرا ملف من assets والشاردات مش
# بتستلمه (الكوربس، وبعده placement.json). القاعدة هنا: كل أداة بينده عليها الهارنس
# وبتقرا assets لازم تكون مسجّلة بملفها وطريق وصوله للشاردات. أداة جديدة = أحمر.
run "check_shard_inputs"          python3 tools/verify/check_shard_inputs.py
  # ٢٦ ديسمبر ٢٠٢٦ — `hidden` بلا `hidden_why` = فشل، والجريد والبحث لازم يتخطوه (من الكود).
  # محليًا مفيش assets، فبيقول SKIP بالسبب بدل ما يعدّي بصمت.
  if [ -f app/src/main/assets/design/placement.json ]; then
    run "check_spec_screens --hidden-contract" python3 tools/verify/check_spec_screens.py --hidden-contract
  fi
  run "check_routes_cover --selftest" python3 tools/verify/check_routes_cover.py --selftest
  # حوارس محتاجة شجرة `app/src/main/assets/` (بتتنسخ من ريبو المحتوى في CI).
  if [ -d app/src/main/assets/library ]; then
    run "check_catalog_files"         python3 tools/verify/check_catalog_files.py
    run "audit_library --guard"       python3 tools/verify/audit_library.py --guard app/src/main/assets/library/books
    run "check_tashkeel --guard"      python3 tools/verify/check_tashkeel.py --books app/src/main/assets/library/books
    # ٢٥ ديسمبر ٢٠٢٦ — **الجدول المشحون لازم يكون اشتقاق المصدر.** خلايا برايل مكتوبة
    # بالإيد في تطبيق قرآن = محتوى مخترع. الحارس بيقارن المشحون بالمصدر خلية-خلية.
    run "braille_table"               python3 tools/verify/braille_table.py --check
    # ٢٥ ديسمبر ٢٠٢٦ — الأصل اللي اختفى من الحزمة مكانش بيحمر أي حاجة: BookCovers بيرجع
    # للرسم لو الصورة مش هناك (سلوك سليم) ⇒ اختفاء أصل كان صامت. بيحتاج الأصول متزامنة.
    run "assets_present"            python3 tools/verify/check_assets_present.py
  else
    skip "catalog + audit_library + braille_table" "مفيش assets محليًا (بتتنسخ في CI)"
  fi
fi

# ---------------------------------------------------------------- ملخّص
echo "---------------------------------------------------------------"
# ٢٥ ديسمبر ٢٠٢٦ — **آخر خطوة: الكومبايلر.** كل الحوارس هنا بتقيس أنماط نص كتبتها أنا؛
# الكومبايلر وحده بيشوف الأسماء اللي أنا مش عارفها. `preflight` ماعندهاش SDK محليًا،
# فبتسأل نتيجة كومبايل الـCI للكوميت نفسه. الكوميت اللي مش بيتبني = أحمر.
run "compile_gate"                  python3 tools/verify/check_compile_gate.py

echo "PREFLIGHT_SUMMARY pass=$PASS fail=$FAIL skip=$SKIP"
if [ $FAIL -ne 0 ]; then
  echo "PREFLIGHT FAILED — مفيش push. الحوارس الحمرا:$FAILED_NAMES"
  echo "كل واحد فيهم بيتشغّل في CI، وفشله هناك بيكلّف جولة كاملة (٤٠ دقيقة × ٤ إيمولايترز)."
  exit 1
fi
echo "PREFLIGHT GREEN — الشجرة عدّت الحوارس اللي بتشتغل من غير gradle."
echo "اللي لسه مش مغطّى هنا (بيحتاج gradle): verifyDigitsGuard · verifyRoutesPlacement · verifyGuardManifest · verifyPaletteGuard."
