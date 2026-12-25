#!/usr/bin/env bash
# فحص «الشاشة دي بتفتح؟» لكل مسار — على إموليتور حقيقي.
#
#   bash tools/verify/smoke-routes.sh [ملف المسارات] [مجلد اللقطات]
#
# الملف الافتراضي: tools/verify/routes-sample20.txt (معرّف واحد في السطر).
# لكل route:
#   1. am force-stop ثم am start بنفس النشاط مع --es route <id>  (خطاف MainActivity.handleShortcut)
#   2. استنى ROUTE_WAIT ثانية (افتراضي ٤)
#   3. screencap + uiautomator dump
#   4. تصنيف:
#        opened       الصورة أكبر من ٣ كيلوبايت
#        blank        الصورة أصغر من ٣ كيلوبايت (شاشة فاضية)
#        fatal        فيه FATAL EXCEPTION في logcat، أو العملية ماتت
#        logged       استثناء اتسجل عن طريق CrashGuard (مش قاتل — الكود مسكه)
#        same_as_home عنوان الشاشة زي عنوان الرئيسية
#
# ملاحظة مهمة: وسم DAFTARI_CRASH بيتكتب للاستثناءات الممسوكة كمان
# (CrashGuard.log)، فمش كل سطر فيه معناه إن التطبيق وقع. اللي بيحدد
# الوقوع الحقيقي هو FATAL EXCEPTION من AndroidRuntime أو موت العملية.
#
# المخرَج: routes-report.csv + مجلد اللقطات. الكود بيخرج 1 لو فيه مسار وقع فعلاً.
set +e

W="${GITHUB_WORKSPACE:-$PWD}"
LIST="${1:-tools/verify/routes-sample20.txt}"
SHOTS="${2:-$W/routes-shots}"
CSV="${3:-$W/routes-report.csv}"
PKG="com.daftari.app"
ACT="$PKG/.MainActivity"
WAIT="${ROUTE_WAIT:-4}"
DUMP="${ROUTE_DUMP:-1}"

mkdir -p "$SHOTS"
echo "route,opened,blank,fatal,logged,same_as_home,error_text,title,note" > "$CSV"

if [ ! -f "$LIST" ]; then
  echo "ROUTE_LIST_MISSING=$LIST"
  exit 2
fi

# قراءة القائمة في مصفوفة أولاً: أوامر adb جوّه while read بتاكل stdin
# وبتخلي الحلقة تقف بعد أول سطر.
mapfile -t ROUTES < <(sed 's/\r$//; s/^[[:space:]]*//; s/[[:space:]]*$//' "$LIST" | grep -v '^$' | grep -v '^#')
echo "ROUTES_IN_LIST=${#ROUTES[@]}"

ui_texts() { python3 tools/verify/ui_texts.py "$1" 2>/dev/null; }

# التطبيق لازم يكون مثبّت ومفتوح مرة واحدة عشان الصلاحيات والإقلاع يخلصوا.
adb shell am force-stop "$PKG" </dev/null >/dev/null 2>&1
sleep 1
# الأساس لازم يكون شاشة اليوم *بالمسار* مش بالإقلاع العادي: التطبيق بيرجّع
# آخر شاشة من الـprefs، فإقلاع عادي بعد خطوة الشارت خلّى الأساس نفسه هو
# HistoryFragment (same_as_home=1 غلط على المسار الصح).
adb shell am start -n "$ACT" --es route MoslayHomeFragment --ez no_tick true </dev/null >/dev/null 2>&1
sleep 8
adb exec-out screencap -p > "$SHOTS/_baseline_home.png" 2>/dev/null
base_sha=$(sha256sum "$SHOTS/_baseline_home.png" 2>/dev/null | cut -d" " -f1)
base_size=$(stat -c%s "$SHOTS/_baseline_home.png" 2>/dev/null || echo 0)
# 19 ديسمبر 2026: الأساس كان بيطلع فاضي (BASELINE_TITLE=) والجولة كانت بتكمل
# وتطلع same_as_home=0 — والرقم ده معناه إما «مفيش شاشة رجعت للرئيسية» أو
# «المقارنة ما اشتغلتش»، والتقرير مش بيفرّق بينهم. دلوقتي بنعيد المحاولة،
# ولو الأساس فضل فاضي الجولة بتفشل: رقم مجهول مش صفر.
home_title=""
# ٢٠٢٦/١٢/٢٠ — الجولة 50619289964 طلعت **صفر صف** من ١٦٣ مسار: `uiautomator dump`
# رجّع ٠ بايت ٣ مرات، والبوابة اللي بتمنع «صفر كاذب» عملت `exit 1` **قبل** الحلقة.
# الحكم الصح: الأساس المجهول يخلي عمود `same_as_home` مجهول **في كل صف**، مش يوقف
# القياس كله — الصفوف لازم تتكتب، والمجهول يتعدّ في سطله.
# ٢١ ديسمبر ٢٠٢٦ — الجولة 50688634829 طلعت `same_as_home` **مجهول في ٥١٩ صف**، والسبب
# إن `stat -c%s` على الجهاز رجّع صفر، والباب ده كان بيمنع الـpull نفسه — فالملف
# `_baseline_home.xml` عمره ما اتنسخ، والـpng لوحده موجود. الحكم كان بيقول
# «٥١٩ صف بلا عنوان شاشة» وهو غلط: العنوان موجود، اللي ناقص هو الأساس.
# الإصلاح: **نسحب دايمًا**، والحكم على الملف المحلي مش على stat الجهاز.
for attempt in 1 2 3 4 5 6; do
  adb shell rm -f /sdcard/ui-home.xml </dev/null >/dev/null 2>&1
  adb shell uiautomator dump /sdcard/ui-home.xml </dev/null >/dev/null 2>&1
  adb pull /sdcard/ui-home.xml "$SHOTS/_baseline_home.xml" </dev/null >/dev/null 2>&1
  local_bytes=$(stat -c%s "$SHOTS/_baseline_home.xml" 2>/dev/null || echo 0)
  case "$local_bytes" in ''|*[!0-9]*) local_bytes=0 ;; esac
  if [ "$local_bytes" -gt 0 ]; then
    home_title=$(ui_texts "$SHOTS/_baseline_home.xml" | cut -d'|' -f1)
  fi
  [ -n "$home_title" ] && break
  echo "BASELINE_RETRY attempt=$attempt local_bytes=$local_bytes"
  sleep 3
done
echo "BASELINE_SHA=$base_sha"
echo "BASELINE_TITLE=$home_title"
base_unknown=0
if [ -z "$home_title" ]; then
  base_unknown=1
  echo "BASELINE_UNKNOWN=1 reason=no_visible_text_in_baseline_dump — الجولة بتكمل وsame_as_home بيتسجل مجهول في كل صف."
fi

# 19 ديسمبر 2026: حوار إذن واحد قعد فوق الشاشة وعمل 159 PROCESS_GONE زائفة.
# بنمنع الحوار من أصله: مندي الأذونات قبل الحلقة بدل ما نتصيّده بعدين.
for perm in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS \
            READ_CONTACTS READ_CALENDAR READ_CALL_LOG RECORD_AUDIO CAMERA \
            BODY_SENSORS ACTIVITY_RECOGNITION READ_EXTERNAL_STORAGE; do
  adb shell pm grant "$PKG" "android.permission.$perm" </dev/null >/dev/null 2>&1
done
echo "PERMISSIONS_GRANTED=attempted"
# الحوارات اللي بتيجي من غير إذن (زي "افتح الإشعارات؟") بتتغطى بتعطيل نافذة النظام دي.
adb shell settings put global show_first_crash_dialog 0 </dev/null >/dev/null 2>&1
adb shell settings put secure immersive_mode_confirmations confirmed </dev/null >/dev/null 2>&1

total=0; fatal_n=0; blank_n=0; logged_n=0; same_n=0; err_n=0
# مجهول ≠ صفر: نفس_الرئيسية وفرق الذاكرة بيتعدّوا في سطل منفصل لما القياس ما يتمّش.
same_unknown_n=0; mem_unknown_n=0; dialog_covered_n=0; shot_failed_n=0; extra_invalid_n=0
for route in "${ROUTES[@]}"; do
  total=$((total + 1))

  # ٢٥ ديسمبر ٢٠٢٦ — **سطر فيه `|` معناه «مرّر extra للشاشة»:** `S42Live|book=abudawud`.
  # ليه: شاشة الحديث بتفتح على أول كتاب في الفهرس (البخاري)، والهوك `--es book` موجود
  # في `B2Live3.kt:227` بس الجولة ما كانتش بتمرّره، فلقطة «سنن أبي داود بنصه ودرجته»
  # كانت مستحيلة تتاخد. النقطة اللي بعدها: الهوك **بيرجع للبخاري بالسكوت** لو المفتاح
  # مش في الفهرس، فاللقطة اللي فيها `book=` لازم تتقارن بلقطة نفس المسار من غيره.
  route_id="$route"; extra=""; extra_invalid=0
  case "$route" in
    *"|"*) route_id="${route%%|*}"; extra="${route#*|}" ;;
  esac

  # اسم الملف: معرّفات المسارات فيها ':' (زي Lib:wb_book) والنقطتين مش مسموحة
  # في مسار أرتيفاكت GitHub — الرفع بيرفض الملف كله. المعرّف الأصلي بيفضل في CSV.
  safe=$(printf '%s' "$route" | tr ':?*"<>|\\' '_________')

  # 18 ديسمبر 2026: قياس الذاكرة على الشاشات اللي بتقرا ملفات كبيرة (البخاري 9.27 ميجا).
  # Hadith2.records بيقرا الملف كله في الذاكرة، والرقم لازم يتقاس مش يتخم.
  # 19 ديسمبر 2026: النسخة الأولى كانت `cut -f3` وبتطلع «PSS:» مش الرقم،
  # فـ`$(( PSS: - PSS: ))` رمى arithmetic syntax error ووقف الجولة كلها عند
  # أول مسار — الجولة 50392856610 طلعت صفر صف. القاعدة: أي أداة قياس
  # لازم تتأكد إن اللي رجع رقم فعلًا، وإلا ترجع صفر مش توقف التشغيل.
  mem_before=$(adb shell dumpsys meminfo "$PKG" </dev/null 2>/dev/null \
    | awk '/TOTAL PSS:/{v=$3; gsub(/[^0-9]/,"",v); print v+0; exit}')
  # 19 ديسمبر 2026: قبل كده كان بيقع لصفر، فـmem_delta كان بيطلع رقمًا
  # واثقًا من قراءتين فاشلتين. الصفر هنا معناه «مقروء» — والمجهول بيتسجل مجهول.
  case "$mem_before" in ''|*[!0-9]*) mem_before="" ;; esac
  adb logcat -c </dev/null >/dev/null 2>&1
  adb shell am force-stop "$PKG" </dev/null >/dev/null 2>&1
  sleep 1
  # ٢٤ ديسمبر ٢٠٢٦ — شاشات مالهاش مفتاح في Routes (بتتبنى مباشرة في الكود):
  # بتتفتح بخطاف التشخيص `screen_debug` بالاسم الكامل (MainActivity.kt:157-170، DEBUG فقط).
  # السطر في القايمة بيبدأ بـ`screen:` — من غيره التطبيق يفتح RouteMissingScreen ويطلع «عيب» كاذب.
  case "$route_id" in
    screen:*) adb shell am start -n "$ACT" --es screen_debug "${route_id#screen:}" --ez no_tick true </dev/null >/dev/null 2>&1 ;;
    *)        if [ -n "$extra" ]; then
                adb shell am start -n "$ACT" --es route "$route_id" --es "${extra%%=*}" "${extra#*=}" --ez no_tick true </dev/null >/dev/null 2>&1
              else
                adb shell am start -n "$ACT" --es route "$route_id" --ez no_tick true </dev/null >/dev/null 2>&1
              fi ;;
  esac
  sleep "$WAIT"
  adb exec-out screencap -p > "$SHOTS/$safe.png" 2>/dev/null

  mem_after=$(adb shell dumpsys meminfo "$PKG" </dev/null 2>/dev/null \
    | awk '/TOTAL PSS:/{v=$3; gsub(/[^0-9]/,"",v); print v+0; exit}')
  case "$mem_after" in ''|*[!0-9]*) mem_after="" ;; esac
  if [ -n "$mem_before" ] && [ -n "$mem_after" ]; then
    mem_delta=$(( mem_after - mem_before ))
    if [ "$mem_delta" -gt 40000 ]; then echo "MEM_HIGH $route +${mem_delta}KB"; fi
  else
    mem_unknown_n=$((mem_unknown_n + 1))
    echo "MEM_UNMEASURED $route before=${mem_before:-unknown} after=${mem_after:-unknown}"
  fi
  size=$(stat -c%s "$SHOTS/$safe.png" 2>/dev/null || echo 0)
  shot_sha=$(sha256sum "$SHOTS/$safe.png" 2>/dev/null | cut -d" " -f1)
  pid=$(adb shell pidof "$PKG" </dev/null 2>/dev/null | tr -d '\r ')

  # same_home فاضي = مش مقاس. صفر = مقاس وطلع مش زي الرئيسية. واحد = زيها.
  title=""; same_home=""
  if [ "$DUMP" = "1" ]; then
    # ٢٤ ديسمبر ٢٠٢٦ — رسالة الفشل بتروح لملف: ست جولات ضاعت وأنا بدوّر على سبب
    # فشل الـdump وهو مكتوب ومحدش شايفه.
    adb shell uiautomator dump /sdcard/ui-route.xml </dev/null >>"$SHOTS/dump-errors.txt" 2>&1
    adb pull /sdcard/ui-route.xml "$SHOTS/$safe.xml" >>"$SHOTS/dump-errors.txt" 2>&1
    title=$(ui_texts "$SHOTS/$safe.xml" | cut -d'|' -f1)
    if [ -z "$title" ]; then
      same_home=""
    else
      same_home=0
      [ "$title" = "$home_title" ] && same_home=1
    fi
    # شاشة بتفتح وبتعرض «تعذّر …» مش شاشة سليمة. من غير العمود ده التقرير
    # بيقول opened=1 على ١٢ route فاشلة.
    err_text=$(python3 tools/verify/ui_error.py "$SHOTS/$safe.xml" 2>/dev/null)
    # ٢٥ ديسمبر ٢٠٢٦ — **اللقطة اللي فيها `book=` ولقت نفس عنوان نفس المسار من غير
    # `book=` مالهاش قيمة:** معناها إن المفتاح مش في الفهرس والشاشة رجعت للكتاب الأول
    # بالسكوت. بتتسجل `INVALID` و`opened` بتفضى (مجهول) — مش `ok`.
    if [ -n "$extra" ]; then
      base_t="$SHOTS/.title_${route_id}.txt"
      base_s="$SHOTS/.sha_${route_id}.txt"
      # ٢٥ ديسمبر ٢٠٢٦ — **الفحص اتعمّم على أي extra، مش `book=` بس.** سببين:
      # (١) `riwayah=` مش بيغيّر العنوان — بيفتح رواية تانية بنفس الشاشة، فمقارنة
      #     العنوان لوحدها بتقول «اتغيّر» وهي ما اتغيّرتش.
      # (٢) نفس العيب بيتكرر مع أي وسيط جديد، والقاعدة لازم تكون واحدة.
      # الحكم: نفس عنوان المسار من غيره **أو** نفس بصمة الصورة ⇒ الوسيط ما عملش حاجة.
      if { [ -f "$base_t" ] && [ "$(cat "$base_t")" = "$title" ]; } \
         || { [ -f "$base_s" ] && [ "$(cat "$base_s")" = "$shot_sha" ]; }; then
        extra_invalid=1
        echo "EXTRA_INVALID $route $extra — نفس نتيجة $route_id من غير الوسيط (title=${title:-EMPTY})، الوسيط ما عملش حاجة"
      else
        echo "EXTRA_SHOT $route $extra title=${title:-EMPTY}"
      fi
      if [ ! -f "$base_t" ] && [ ! -f "$base_s" ]; then
        echo "EXTRA_UNCOMPARED $route $extra — المسار الأصلي مش في نفس الشارد، فمفيش مقارنة (مش دليل)"
      fi
    fi
    printf '%s' "$title" > "$SHOTS/.title_${route_id}.txt" 2>/dev/null
    printf '%s' "$shot_sha" > "$SHOTS/.sha_${route_id}.txt" 2>/dev/null
  fi

  # الوقوع الحقيقي: FATAL EXCEPTION أو العملية اختفت
  fatal=0; note=""
  fatal_line=$(adb logcat -d </dev/null 2>/dev/null | grep -m1 -A3 'FATAL EXCEPTION' | tr '\n' ' ' | sed 's/  */ /g; s/,/;/g')
  if [ -n "$fatal_line" ]; then
    fatal=1; note="FATAL: $fatal_line"
  elif [ -z "$pid" ]; then
    # 18 ديسمبر 2026: العملية اختفت ومعندهاش FATAL EXCEPTION - لازم نعرف السبب
    # مش نسجّله وقوع. جولة 50376355617 سجّلت 159 PROCESS_GONE والسبب حوار
    # صلاحية موقع قعد فوق الشاشة. بنسجّل النافذة اللي فوق عشان السبب يبان.
    top_win=$(adb shell dumpsys window windows </dev/null 2>/dev/null | grep -m1 'mCurrentFocus' | tr '\n' ' ' | sed 's/  */ /g; s/,/;/g')
    # 19 ديسمبر 2026: الحوار فوق الشاشة مش وقوع تطبيق. جولة سجّلت 159 PROCESS_GONE
    # والسبب حوار صلاحية واحد قعد فوق الشاشة: التطبيق ما خدش فرصة يرسم أصلًا،
    # فالرقم كان بيوصف الهارنس مش التطبيق. دلوقتي الحوار بيتسجل لوحده،
    # والجولة بتفشل بيه — لأن القياس نفسه بقي مجهولًا على المسار ده.
    case "$top_win" in
      *permissioncontroller*|*GrantPermissions*|*packageinstaller*|*PermissionController*)
        dialog_covered_n=$((dialog_covered_n + 1))
        note="DIALOG_COVERED top=$top_win"
        ;;
      *)
        fatal=1; note="PROCESS_GONE top=${top_win:-unknown}"
        ;;
    esac
  fi

  # استثناءات مسكها الكود واتسجلت — مش وقوع، بس بنعدّها
  logged=0
  # 18 ديسمبر 2026: قبل كده كنا بناخد آخر سطر من البلوك، فبنرمي سطر
  # «الشاشة: X» اللي CrashGuard بيكتبه أول سطر — وده اللي بيقول الشاشة اللي
  # رمت الاستثناء فعلًا. من غيره الإسناد للمسار غلط: Lib:mu_list اتسجل عليه
  # health.json وهو مش بيقراه (بيبني من QuranDb.SURA_NAMES).
  # دلوقتي بناخد البلوك كامل، وبنستخرج منه الشاشة + أول فريم من الستاك.
  crash_block=$(adb logcat -d </dev/null 2>/dev/null | grep -m1 -A25 'E DAFTARI_CRASH' | sed 's/^[0-9-]* [0-9:.]* *[0-9]* *[0-9]* E DAFTARI_CRASH: //')
  crash_screen=$(printf '%s' "$crash_block" | grep -m1 -o 'الشاشة: [^ ]*' | sed 's/الشاشة: //')
  crash_where=$(printf '%s' "$crash_block" | grep -m1 -oE 'at com\.daftari[^)]*\)' | head -1)
  log_line=$(printf '%s' "$crash_block" | grep -m1 -v '^$' | tr '\n' ' ' | sed 's/,/;/g')
  [ -n "$crash_where" ] && log_line="$log_line WHERE=$crash_where"
  [ -n "$crash_screen" ] && log_line="$log_line SCREEN=$crash_screen"
  case "$log_line" in
    *JobCancellationException*) log_line="" ;;   # إلغاء coroutine عادي
  esac
  [ -n "$log_line" ] && logged=1

  err_text=$(printf '%s' "${err_text:-}" | tr '\n' ' ')
  [ -n "$err_text" ] && err_n=$((err_n + 1))

  # 19 ديسمبر 2026: «فاضي» كان بيتقاس بحجم الـPNG بس (<٣ كيلو)، فشاشة فاضية
  # فيها توست أو سطر واحد كانت بتعدّ سليمة (opened=1). الحكم دلوقتي على
  # شجرة الـUI: مفيش نص خالص = فاضي. والحجم بقى دليل مساعد مش الحكم.
  # ولقطة صفر بايت = القياس نفسه فشل، مش شاشة فاضية.
  if [ "$size" -eq 0 ]; then
    shot_failed_n=$((shot_failed_n + 1))
    is_blank=""; opened=""
    note="SHOT_FAILED screencap=0B ${note:-}"
  else
    is_blank=0
    if [ "$DUMP" = "1" ]; then
      text_n=$(printf '%s' "$title" | awk -F'|' '{n=0; for(i=1;i<=NF;i++) if($i!="") n++; print n}')
      [ "${text_n:-0}" -eq 0 ] && is_blank=1
    else
      [ "$size" -lt 3000 ] && is_blank=1
    fi
    opened=0
    [ "$is_blank" -eq 0 ] && opened=1
  fi

  if [ "$extra_invalid" -eq 1 ]; then
    opened=""; is_blank=""
    note="EXTRA_INVALID ${note:-}"
    extra_invalid_n=$((extra_invalid_n + 1))
  fi
  [ "$fatal" -eq 1 ] && fatal_n=$((fatal_n + 1))
  [ "$is_blank" -eq 1 ] && blank_n=$((blank_n + 1))
  [ "$logged" -eq 1 ] && logged_n=$((logged_n + 1))
  if [ "$DUMP" = "1" ] && { [ -z "$same_home" ] || [ "$base_unknown" = "1" ]; }; then
    same_home=""
    same_unknown_n=$((same_unknown_n + 1))
    [ "$base_unknown" = "1" ] && note="BASELINE_UNKNOWN ${note:-}"
  fi
  [ "$same_home" = "1" ] && same_n=$((same_n + 1))

  [ -z "$note" ] && [ -n "$log_line" ] && note="$log_line"
  csv_q() { printf '"%s"' "$(printf '%s' "$1" | tr '\n' ' ' | tr -d '"')"; }
  echo "$route,$opened,$is_blank,$fatal,$logged,$same_home,$(csv_q "${err_text:-}"),$(csv_q "$title"),$(csv_q "$note")" >> "$CSV"
  echo "ROUTE $route size=$size pid=$pid opened=$opened blank=$is_blank fatal=$fatal logged=$logged same_as_home=$same_home err=${err_text:0:40} title=${title:0:30} note=${note:0:140}"
done

echo "ROUTES_TOTAL=$total"
echo "ROUTES_OPENED=$((total - blank_n))"
echo "ROUTES_FATAL=$fatal_n"
echo "ROUTES_BLANK=$blank_n"
echo "ROUTES_LOGGED=$logged_n"
echo "ROUTES_SAME_AS_HOME=$same_n"
echo "ROUTES_SAME_AS_HOME_UNMEASURED=$same_unknown_n"
echo "ROUTES_MEM_UNMEASURED=$mem_unknown_n"
echo "ROUTES_DIALOG_COVERED=$dialog_covered_n"
echo "ROUTES_SHOT_FAILED=$shot_failed_n"
echo "ROUTES_WITH_ERROR=$err_n"
echo "ROUTES_EXTRA_INVALID=$extra_invalid_n"
echo "REPORT=$CSV"
# ٢٤ ديسمبر ٢٠٢٦ — **جولة صفر مسار مش جولة ناجحة.** لو قايمة المسارات فاضية أو الملف
# مش موجود، كل العدادات بتطلع صفر والحكم `exit 0`. الأداة اللي بتقول «تمام» وهي ما
# قاستش ولا مسار بتطمّن على حاجة مش موجودة — نفس عيب `PIL` الغايبة في `route_verdict`.
if [ "${total:-0}" -lt 1 ]; then
  echo "NO_ROUTES=1 — الجولة ما لقتش ولا مسار تقيسه (القايمة فاضية أو مش موجودة)."
  exit 1
fi
[ "$fatal_n" -eq 0 ] || exit 1
# مقياس ما اتمّش على مسار = مجهول، والجولة بتفشل: رقم مجهول أنفع من صفر واثق.
if [ "$same_unknown_n" -gt 0 ] || [ "$mem_unknown_n" -gt 0 ] \
   || [ "$dialog_covered_n" -gt 0 ] || [ "$shot_failed_n" -gt 0 ] \
   || [ "$extra_invalid_n" -gt 0 ]; then
  echo "UNMEASURED same_as_home=$same_unknown_n mem=$mem_unknown_n dialog=$dialog_covered_n shot=$shot_failed_n extra=$extra_invalid_n — الجولة بتفشل لأن فيه أرقام مجهولة."
  exit 1
fi
exit 0
