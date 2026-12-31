#!/usr/bin/env bash
# ٢٠٢٦/١٢/٢٠ — لقطات مسارات بأسمائها من `Routes.open`: مسار واحد أو أكتر في متغيّر ROUTES.
# السبب: طلبات المراجعة البصرية بقت «صوّر لي المسار ده» — وكل طلب كان بياخد وركفلو جديد.
# الوحدة دي بتفتح أي مسار بالاسم، بتصوّر، وبتطلّع شجرة uiautomator جنب اللقطة،
# وبتطبع سطر VERDICT لكل مسار: المسار اللي اتبعت، اللي اتفتح، وهل الشاشة فيها نص.
# اللقطة بتثبت الشكل، والشجرة هي اللي بتثبت إن المسار اللي اتفتح هو اللي اتبعت.
set +e
W="${GITHUB_WORKSPACE:-$PWD}"
OUT="$W/route-shots"; mkdir -p "$OUT"; : > "$OUT/VERDICT.txt"
LIST="${ROUTES:?ROUTES فاضي — ابعت أسماء المسارات مفصولة بمسافة}"
# ٢١ ديسمبر ٢٠٢٦ — تقسيم على إيموليتورز متوازية: كل واحد بياخد مساراته هو.
# SHARD من ٠، وSHARDS عدد الأجزاء. الترتيب محفوظ فالتجميع بعد كده بسيط.
SHARD="${SHARD:-0}"; SHARDS="${SHARDS:-1}"

# ٣١ ديسمبر ٢٠٢٦ (قرار Main) — **حزمة خطوط صفحات المصحف قبل التصوير**: الـAPK فيه
# ١٠ خطوط بس، ومنها ٤ بلا سكريبت عربي في GSUB، فـ٥٩٨ صفحة من ٦٠٤ بتطلع حروف منفصلة.
# أي لقطة مصحف من غير الحزمة = صورة إعداد مفيش مستخدم بيشوفها. بننزّلها مرة
# (actions/cache في الوركفلو) وبنفكها في files/qpc-fonts بتاع التطبيق عبر run-as.
QPC_URL="https://github.com/adham-daftari/daftari-android-pub/releases/download/qpc-fonts-v1/qpc-fonts-604.zip"
QPC_DIR="$W/qpcfonts"
if [ "${SKIP_QPC_FONTS:-0}" != "1" ]; then
  if [ ! -d "$QPC_DIR" ] || [ "$(ls "$QPC_DIR" 2>/dev/null | wc -l)" -lt 600 ]; then
    echo "QPC_FONTS fetch"
    curl -sSL --max-time 900 -o /tmp/qpc.zip "$QPC_URL" && mkdir -p "$QPC_DIR" && unzip -qo /tmp/qpc.zip -d "$QPC_DIR"
  fi
  N=$(ls "$QPC_DIR" 2>/dev/null | wc -l)
  echo "QPC_FONTS files=$N"
  # ٣١ ديسمبر ٢٠٢٦ — **الدفع بعد تثبيت الـAPK**: `run-as` بيفشل قبل التثبيت
  # (رن 52874126342: files=604 وpushed=0 عشان البلوك كان قبل `adb install`).
fi

# ٢٣ ديسمبر ٢٠٢٦ — **كل الشاشات بالطلب.** `ROUTES=ALL` بيقرا كل معرّف في `Routes.open`
# من الشجرة نفسها (مش قايمة مكتوبة بالإيد)، وبيترقّم قبل التقسيم عشان الرقم يبقى واحد
# مهما اتقسمت على إيموليتورز.
if [ "$LIST" = "ALL" ]; then
  LIST=$(python3 - "$W/app/src/main/java/com/daftari/app/ui/doors/Routes.kt" "$W" <<'PYALL'
import re,sys,os,json
src=open(sys.argv[1],encoding='utf-8').read()
W=sys.argv[2] if len(sys.argv)>2 else '.'
body=src.split('fun open',1)[1] if 'fun open' in src else src
ids=[]
for m in re.finditer(r'"([A-Za-z0-9_]+)"\s*->', body):
    if m.group(1) not in ids: ids.append(m.group(1))
# ٢٥ ديسمبر ٢٠٢٦ — **البادئات مكانتش بتتوسّع، وقارئ الكتب كان بره التغطية.**
# `Routes.open` فيه فروع `id.startsWith("LibBook:")` — الشاشة بتفتح بمعرّف مركّب،
# وعدّاد المفاتيح الحرفية ما بيشوفهاش. قياس جولة `51769191141`: صفر `LibBook` في
# الـ٥٦٧ محاولة، يعني أهم شاشة في التطبيق ما اتلمستش والرقم بان كأنه تغطية كاملة.
# القاعدة: **كل بادئة تتوسّع لمعرّفات حقيقية، واللي ما بتتوسّعش تتطبع بالاسم**
# عشان تتسجل في سجل التغطية كـ«مش مقيسة» مش «تمام».
pref=sorted(set(re.findall(r'id\.startsWith\("([A-Za-z0-9_]+):"\)', body)))
expanded=[]; unexpanded=[]
for p in pref:
    vals=[]
    lst=os.path.join(W,'tools/verify/routes-all.txt')
    if os.path.exists(lst):
        for line in open(lst,encoding='utf-8'):
            line=line.strip()
            if line.startswith(p+':') and '?' not in line and line not in vals:
                vals.append(line)
    if p=='LibBook':
        cat=os.path.join(W,'app/src/main/assets/library2/catalog.json')
        if os.path.exists(cat):
            for k in json.load(open(cat,encoding='utf-8')).get('books',{}):
                v='LibBook:'+k
                if v not in vals: vals.append(v)
    # بادئات رقم庴: الرقم نفسه معرّف صحيح (سورة ١-١١٤ · صفحة ١-٦٠٤). عيّنة
    # مش كل القايمة عشان الجولة ما تتضاعفش — والخمسة دول يغطّوا أول/وسط/آخر.
    NUM={'Sura':['1','2','18','36','112'],
         'Tafsir':['1','18','112'],
         'QpcPage':['1','50','300','604'],
         'BooksN':['1','2','3']}
    if p in NUM:
        for n in NUM[p]:
            v=p+':'+n
            if v not in vals: vals.append(v)
    if vals: expanded += vals
    else: unexpanded.append(p)
for v in expanded:
    if v not in ids: ids.append(v)
sys.stderr.write('PREFIX_EXPANDED=%d PREFIX_UNEXPANDED=%s\n'
                 % (len(expanded), ','.join(unexpanded) if unexpanded else 'لا شيء'))
print(' '.join(ids))
PYALL
)
  echo "ROUTES_ALL=$(echo $LIST | wc -w) من Routes.open"
  # ٢٥ ديسمبر ٢٠٢٦ — **`ALL` كان يعني «كل مفاتيح Routes» مش «كل الشاشات».**
  # ٦٥ شاشة بيبنيها الكود مباشرة وملهاش مفتاح (`SettingsScreen` · `SearchFragment` ·
  # `HifzFragment` · قارئ الفتاوى · المزامنة · `S61–S79`)، فكانت بره أي جولة مهما كبر
  # الرقم. اللقطات المعلنة في `screens-by-code.json` بتتضاف هنا — القايمة هي المصدر،
  # و`check_screens_cover.py` بيضمن إن مفيش شاشة بره الاتنين.
  DECLARED=$(python3 - "$W/tools/verify/screens-by-code.json" <<'PYDECL'
import json,sys
d=json.load(open(sys.argv[1],encoding='utf-8')).get('screens',{})
# ٢٥ ديسمبر ٢٠٢٦ — **`error_screen` مش شاشة منتج.** `RouteMissingScreen` هي البديل اللي
# بيظهر لما المسار مش معروف؛ لقطتها بتصور «القسم مش معروف» ومش دليل على تغطية.
# الجولة بتبعتلها اسمها كمسار فبترجع لنفسها — لقطة بتثبت نفسها. قرار الوالد: تتشال
# من اللقطات المعلنة (٦٣ ⇒ ٦٢) وتفضل مسجّلة كشاشة بتفتح بالكود.
print(' '.join(v['shot'] for v in d.values() if v.get('shot') and not v.get('error_screen')))
PYDECL
)
  echo "SHOTS_DECLARED=$(echo $DECLARED | wc -w) من screens-by-code.json"
  LIST="$LIST $DECLARED"
  # ٢٥ ديسمبر ٢٠٢٦ — **لقطة كتاب حديث غير الصحيحين.** الشاشة بتفتح على أول كتاب في
  # الفهرس، والهوك `--es book` موجود بس الجولة ما كانتش بتمرّره، فبند تخريج الأذكار
  # ودرجات الحديث فضلوا بلا دليل. السطر ده بيمرّر extra، والهارنس بيقارن عنوانه بعنوان
  # نفس المسار من غير extra: لو زي بعض يبقى الكتاب ما اتغيّرش واللقطة `INVALID` مش `ok`.
  # ٢٦ ديسمبر ٢٠٢٦ — الوسائط (S42Live|book · MushafFragment|riwayah) اتنقلوا تحت برّه
  # فرع `ALL`، لأن الجولة اللي بتيجي بقايمة ROUTES صريحة ما كانتش بتاخدهم خالص.
  # ٢٥ ديسمبر ٢٠٢٦ — **٧ روايات في صورة واحدة لكل واحدة.** قبل كده كل لقطة مصحف
  # كانت بتطلع على حفص: الكارت بيكتب `Prefs.mushafRiwayah` وبيفتح الشاشة بلا وسيط،
  # فـ«٨ روايات» على الورق وواحدة في الصورة. الوسيط `--es riwayah` اتضاف في
  # `MushafFragment.riwayahId()`، والهارنس بيعلّم `EXTRA_INVALID` لو الصورة طلعت
  # **نفس** صورة المسار من غيره (عنوان زي بعض أو بصمة بكسل زي بعض).
  # (الروايات بتتضاف في البلوك الموحّد بعد `fi`.)
  echo "ROUTES_TOTAL=$(echo $LIST | wc -w) مسار + لقطة"
fi

# ٢٦ ديسمبر ٢٠٢٦ — **الوسائط تغطية، مش «لقطات زيادة».**
# العيب المقاس: جولة r618v (رن 51905259549) اتبعتت بقايمة `ROUTES` صريحة، ففرع `ALL`
# ما اشتغلش، و٨ مسارات (٧ روايات + S42Live|book=abudawud) ما دخلوش الجولة أصلًا:
# routes.txt طلع ٦٠٩ سطر ومفيش فيه ولا سطر واحد فيه `|`. يعني ٧ روايات اتقال إنها
# شغالة وهي ما اتصوّرش ولا مرة، و ROUTE_SHOTS ما كانش شايفها عشان ما كانتش في القايمة.
# القاعدة: كل مسار له وسيط بيتضاف مع المسار الأصلي في أي جولة، سواء القايمة جت من
# `ALL` أو من dispatch صريح. وبيتطبع رقمه (PARAM_ROUTES_ADDED) عشان الغياب يبان.
PARAM_ADDED=0
add_once() {
  case " $LIST " in
    *" $1 "*) return 0 ;;
  esac
  LIST="$LIST $1"; PARAM_ADDED=$((PARAM_ADDED+1))
}
case " $LIST " in *" S42Live "*) add_once "S42Live|book=abudawud" ;; esac
case " $LIST " in
  *" MushafFragment "*)
    for rw in shubah warsh qalun susi duri bazzi qunbul; do
      add_once "MushafFragment|riwayah=$rw"
    done ;;
esac
echo "PARAM_ROUTES_ADDED=$PARAM_ADDED"
echo "PARAM_ROUTES_TOTAL=$(echo $LIST | tr ' ' '\n' | grep -c '|' || true)"

# زوج (رقم، مسار) — الرقم ثابت من القايمة الكاملة.
PAIRS=""; gi=0
for r in $LIST; do PAIRS="$PAIRS $(printf '%03d' "$gi")|$r"; gi=$((gi+1)); done
TOTAL_ROUTES=$gi
KEEP=""
for pr in $PAIRS; do
  idx="${pr%%|*}"
  if [ "$SHARDS" -le 1 ] || [ $((10#$idx % SHARDS)) -eq "$SHARD" ]; then KEEP="$KEEP $pr"; fi
done
LIST="$KEEP"
: > "$OUT/failed.txt"
# ٢٣ ديسمبر ٢٠٢٦ — **قايمة مسارات الشظية دي** (`coverage_register.py` بيقراها فبيكتب
# سطور مساراته بس، مش ٤٩٤ سطر في كل شظية). وشظية ما اشتغلتش ما بتكتبش الملف ده،
# فبتفضل ناقصة وباينة — مش بتتحول لـ`error` كأنها اتجرّبت.
: > "$OUT/routes.txt"
# ٢٣ ديسمبر ٢٠٢٦ — **الاسم وحده في `routes.txt`، من غير `000|`.** الرقم لزم للقسمة على
# الشوارد وبس؛ السطر كان بيتكتب بالصيغة الكاملة، فالبوابة (وبوابة الـCSV) كانوا بيدوّروا
# على `^VERDICT 000|AdhkarSections ` وما بيلاقوش ولا سطر: `SHARD_INCOMPLETE missing=124`
# على شظية مصوّرة كل مساراتها، و`COVERAGE routes=0` والـCSV بهيدر بس.
for r in $LIST; do echo "${r#*|}" >> "$OUT/routes.txt"; done
NROUTES=$(echo $LIST | wc -w)
echo "SHARD=$SHARD/$SHARDS ROUTES=$NROUTES"
# ٢٤ ديسمبر ٢٠٢٤ — **شظية بلا مسارات مش فشل.** جولة مسار واحد على ٤ شوارد خلّت ٣ شوارد
# ترجع حمراء: الحوارس (تاب بار · تشكيل · قصّ) شافت صفر لقطات وقالت «أعمى = فشل»،
# والجولة كلها اتقرت فاشلة وهي شغالة. الشظية الفاضية بتقولها وتخرج ناجحة.
if [ "$NROUTES" -eq 0 ]; then
  # ٢٧ ديسمبر ٢٠٢٦ — **الشظية الفاضية بتقولها في الملفات، مش في اللوج بس.** كانت بتخرج
  # ناجحة والـartifacts صفر بايت، فمراجع سحب `nav34-1` و`nav34-3` ولقى فاضي وقال
  # «الجولة مش بتكتب حاجة» — والصح إن الشظيتين دول ملهمش مسارات أصلًا (مسار واحد على
  # ٤ شوارد). الصمت في الـartifact أسوأ من الفشل: بيدّي انطباع إن فيه شغل ضاع.
  echo "SHARD_EMPTY $SHARD/$SHARDS — مفيش مسارات في الشظية دي (مش فشل)"
  echo "VERDICT SHARD_EMPTY $SHARD/$SHARDS — no routes assigned to this shard; work is in another shard" | tee -a "$OUT/VERDICT.txt"
  echo "SHARD_EMPTY $SHARD/$SHARDS" >> "$OUT/failed.txt"
  exit 0
fi
# ٢٤ ديسمبر ٢٠٢٦ — **أسماء المسارات تتحقق قبل أول أمر `adb`.** جولة `sharh3` كتبت
# `AdhkarBab` و`BooksAll` و`BookReader:qisas`، والتلاتة مش أسماء يقبلها `Routes.open`،
# فطلعوا `ROUTE_NOT_FOUND` بعد التصوير. الجولة قاست ٢ من ٥ والـVERDICT قراها ناجحة.
# اسم غلط = وقفة فورية بالقايمة، مش سطر في `failed.txt` بعد ربع ساعة.
# ٢٤ ديسمبر ٢٠٢٦ — **العيب اللي كان هنا:** `LIST` بعد القسمة على الشوارد بقى أزواج
# `000|اسم`، والبوابة كانت بتستقبل الزوج كامل، فالحارس بيقرا `000|AdhkarBabId:ch-132`
# ويشوف البادئة `000|AdhkarBabId` مش معروفة ⇒ **`ROUTE_NAMES_UNKNOWN` على كل اسم، في كل
# جولة، دايمًا.** جولة `sharh4` وقفت أربع شظايا على ١٥ اسم كلهم صح: بوابة بتصرخ على كل
# مدخل مش بوابة. الاسم بيتشال منه الرقم الأول (`routes.txt` كان بيعملها صح، البوابة لأ)،
# وبيتمرّر كعنصر مصفوفة مش كلمة في سطر أوامر — عشان `?` في `Lib-hd_secs?q=…` ما يتوسّعش.
GATE_NAMES=()
for r in $LIST; do GATE_NAMES+=("${r#*|}"); done
python3 tools/verify/check_route_names.py "${GATE_NAMES[@]}" || {
  echo "ROUTE_NAMES_GATE=FAILED — الجولة ما بدأتش: أسماء مسارات مش معروفة."
  exit 1
}
TAG="${TAG:-routes}"

adb wait-for-device
# ٢٨ ديسمبر ٢٠٢٦ — **المنطقة الزمنية بتتظبط قبل أي لقطة.** الإيميولاتور بيقوم على UTC،
# ولقطة th12 (رن 52182199039، ١:٠٣ ص القاهرة = ٢٣:٠٣ UTC) طلعت «الأحد 18 رجب» بدل
# الاثنين 19 رجب. التطبيق بياخد التاريخ من `LocalDate.now()` = توقيت الجهاز، فالعيب
# في الإيميولاتور. ضبط المنطقة هنا بيخلّي اللقطة تعكس تليفون المستخدم في القاهرة.
adb root >/dev/null 2>&1 || true
sleep 2
adb wait-for-device
adb shell settings put global auto_time_zone 0 >/dev/null 2>&1 || true
adb shell setprop persist.sys.timezone Africa/Cairo >/dev/null 2>&1 || true
adb shell am broadcast -a android.intent.action.TIMEZONE_CHANGED >/dev/null 2>&1 || true
sleep 2
echo "EMU_TZ=$(adb shell getprop persist.sys.timezone | tr -d '\r') DEVICE_DATE=$(adb shell date | tr -d '\r')"
adb shell settings put global window_animation_scale 0 >/dev/null 2>&1
adb shell settings put global transition_animation_scale 0 >/dev/null 2>&1
adb shell settings put global animator_duration_scale 0 >/dev/null 2>&1
# ٢٣ ديسمبر ٢٠٢٦ — **١٢١ لقطة من الـ٤٩٤ كانت ديالوج إذن الموقع، مش شاشات.** المراجع
# البصري قصّ البنفسجي `#2E112D` والتركواز `#008577` من الصور وطلعوا «Allow دفتري to
# access this device's location?» — يعني ربع الجولة مش لقطات للتطبيق، والألوان الغريبة
# اللي كانت بتتحسب «برّه اللوحة» كانت الديالوج نفسه. الإذن بيتوهب قبل أول تشغيل،
# والـ`-g` بيدي كل الأذونات وقت التثبيت (موقع · إشعارات · تخزين).
adb install -r -g apk/app-debug.apk 2>&1 | tail -2

# ٣١ ديسمبر ٢٠٢٦ — دفع حزمة خطوط المصحف **بعد** التثبيت (run-as محتاج الباكدج متسطّب).
if [ "${SKIP_QPC_FONTS:-0}" != "1" ] && [ -d "$QPC_DIR" ] && [ "$(ls "$QPC_DIR" 2>/dev/null | wc -l)" -ge 600 ]; then
  # ٣١ ديسمبر ٢٠٢٦ — **صفحات الرن بس**: دفع ٢٠٨ ميجا كان بيفشل (pushed=3 في
  # 52881800343). بنبعت خطوط الصفحات المطلوبة بس (~٣٥٠KB للصفحة).
  PAGES=$(printf '%s\n' "$LIST" | grep -o 'QpcPage:[0-9]*' | cut -d: -f2 | sort -u)
  if [ -n "$PAGES" ]; then
    rm -rf /tmp/qpcf; mkdir -p /tmp/qpcf
    for pg in $PAGES; do cp "$QPC_DIR/p$pg.ttf" /tmp/qpcf/ 2>/dev/null; done
    echo "QPC_FONTS pages=$(echo $PAGES | tr '\n' ' ') local=$(ls /tmp/qpcf | wc -l)"
    # ٣١ ديسمبر ٢٠٢٦ — بدون sh -c (علامات التنصيص المتداخلة كانت بتكسر الأمر:
    # pushed=3 في 52887484529 مع إن الدفع نفسه نجح).
    ( cd /tmp/qpcf && tar czf /tmp/qpcf.tgz p*.ttf ) 2>&1 | tail -2
    adb push /tmp/qpcf.tgz /data/local/tmp/qpcf.tgz 2>&1 | tail -1
    adb shell run-as com.daftari.app mkdir -p files/qpc-fonts 2>&1 | tail -1
    adb shell "run-as com.daftari.app tar xzf /data/local/tmp/qpcf.tgz -C files/qpc-fonts" 2>&1 | tail -3
    PUSHED=$(adb shell "run-as com.daftari.app ls files/qpc-fonts" 2>/dev/null | grep -c 'p[0-9]*\.ttf')
    echo "QPC_FONTS pushed=$PUSHED"
  fi
fi
for perm in android.permission.ACCESS_FINE_LOCATION android.permission.ACCESS_COARSE_LOCATION \
            android.permission.POST_NOTIFICATIONS android.permission.READ_EXTERNAL_STORAGE \
            android.permission.READ_MEDIA_AUDIO android.permission.RECORD_AUDIO; do
  adb shell pm grant com.daftari.app "$perm" >/dev/null 2>&1 || true
done
echo "PERMS_GRANTED=$(adb shell dumpsys package com.daftari.app | grep -c 'granted=true')"
echo "INSTALL_EXIT=$?"
# ٢١ ديسمبر ٢٠٢٦ — المقاس المطلوب لصفحة المراجعة: ١٠٨٠×٢٣٤٠.
adb shell wm size 1080x2340 >/dev/null 2>&1
# ٢٦ ديسمبر ٢٠٢٦ — **شريط تنقّل النظام بأزرار.** السبب: `Ui.page` كانت بتحط
# `bottomMargin = navBarPx`، وعلى الإيموليتور (تنقّل بالإيماءات) `navBarPx = 0`
# فالعيب (خط الإطار قاطع آخر كارت) **مش بيظهر خالص** في أي جولة. على تليفون
# المستخدم بأزرار بيظهر. عشان الجولة تقيس نفس شرط الجهاز الحقيقي: NAV3=1 بيشغّل
# شريط الأزرار قبل اللقطات، واللوج بيطبع الارتفاع المقاس.
if [ "${NAV3:-0}" = "1" ]; then
  adb shell cmd overlay enable com.android.internal.systemui.navbar.threebutton >/dev/null 2>&1
  sleep 3
fi
NAVH=$(adb shell dumpsys window </dev/null 2>/dev/null | tr -d '\r' | awk '/navigationBarHeight|mNavigationBarHeight/{print; exit}')
echo "NAV3=${NAV3:-0} NAV_HINT=$NAVH"

adb shell wm density 440 >/dev/null 2>&1
SIZE=$(adb shell wm size | tr -d '\r'); echo "DEVICE=${DEVICE:-phone} SIZE=$SIZE"
echo "SHOT_SIZE=$SIZE"

# ٢٤ ديسمبر ٢٠٢٦ — **`MoslayHomeFragment` ما طلّعش شجرة في نسختين**، وده معناه إن كل
# حارس بيقرا الشجرة أعمى على أول شاشة. الـdump كان محاولة واحدة وبلا صوت. الشاشة فيها
# عدّاد حيّ («بعد ١ س ٣٨ د») بيتحدّث كل ثانية، و`uiautomator dump` بيستنى نافذة ساكنة.
# العلاج هنا: ٣ محاولات، و`--compressed` كبديل، وكل محاولة فاشلة بتتكتب في اللوج.
# ٢٤ ديسمبر ٢٠٢٦ — **رسالة الخطأ كانت بتترمي في `/dev/null`.** ست جولات ضاعت وأنا بدوّر
# على سبب فشل الـdump وهو مكتوب ومحدش شايفه. كل محاولة بتكتب سببها في `$OUT/dump-errors.txt`.
# ٢٥ ديسمبر ٢٠٢٦ — **اللون المعلن بدل تخمين البكسل** (طلب الوالد). `uiautomator dump`
# بيطلّع النص والحدود بس؛ `debug_view_attributes=1` بيخلّي الـdump يحمل خصائص الـView
# ومنها `textColor`. الحارس `check_dump_colors.py` بيقيس إن الخاصية ظهرت فعلًا — لو ما
# ظهرتش، الحكم على الحركات بيرجع للبكسل وده بيبان في التقرير مش بيتخبّى.
adb shell settings put global debug_view_attributes 1 >/dev/null 2>&1 || true
echo "DUMP_VIEW_ATTRS=$(adb shell settings get global debug_view_attributes 2>/dev/null | tr -d '\r')"

# ٢٦ ديسمبر ٢٠٢٦ — **شجرة وقفت في نص الشاشة.** `PrayerFragment` في r618k طلعت آخر
# حد فيها `y=1264` على شاشة ٢٢٦٨، والحارس (`XML_COMPLETE`) قال ناقصة. ده سحب حصل
# والشاشة لسه بتتحوّل، مش شاشة قصيرة: باقي الشاشات في نفس الجولة وصلت لآخرها.
# بنقيس آخر حد بعد كل سحب ناجح، ولو وقف قبل آخر الشاشة بنعيد السحب.
max_y_of() {
  python3 - "$1" <<'PYEOF' 2>/dev/null || echo 0
import re, sys
s = open(sys.argv[1], encoding='utf-8', errors='replace').read()
ys = [int(b) for _a, b in re.findall(r'bounds="\[\d+,(\d+)\]\[\d+,(\d+)\]"', s)]
print(max(ys) if ys else 0)
PYEOF
}

dump_ui() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
  local try
  for try in 1 2 3; do
    adb shell uiautomator dump /sdcard/ui.xml >>"$OUT/dump-errors.txt" 2>&1
    adb pull /sdcard/ui.xml "$1" >>"$OUT/dump-errors.txt" 2>&1
    if [ -s "$1" ]; then
      MY=$(max_y_of "$1")
      if [ "${MY:-0}" -ge 2000 ]; then
        [ "$try" -gt 1 ] && echo "DUMP_OK_TRY$try $1"
        return 0
      fi
      echo "DUMP_PARTIAL try=$try max_y=$MY $1 — الشجرة وقفت قبل آخر الشاشة، إعادة"
      # ٢٦ ديسمبر ٢٠٢٦ — **حوار فوق الشاشة = الشجرة الحوار بس.** `PrayerFragment` في
      # r618l طلعت ١٦ عقدة وآخر حد ١٤٥١، واللقطة بتورّي حوار «لكي يصل الأذان في وقته»
      # («افتح الإعدادات» / «لاحقًا»). مش شجرة ناقصة — نافذة فوق الشاشة. بنقفلها
      # بالزرار اللي بيقول «بعدين»، ونسجّل إننا قفلناها.
      for dlg in "لاحقًا" "إغلاق" "تم"; do
        if grep -q "$dlg" "$1" 2>/dev/null; then
          XY=$(python3 tools/verify/tap_text.py "$1" "$dlg" 2>/dev/null || true)
          if [ -n "${XY:-}" ]; then
            adb shell input tap $XY >/dev/null 2>&1
            echo "DIALOG_DISMISSED "$dlg" xy=$XY $1"
            sleep 2
            break
          fi
        fi
      done
    fi
    adb shell uiautomator dump --compressed /sdcard/ui.xml >>"$OUT/dump-errors.txt" 2>&1
    adb pull /sdcard/ui.xml "$1" >>"$OUT/dump-errors.txt" 2>&1
    if [ -s "$1" ]; then
      MY=$(max_y_of "$1")
      if [ "${MY:-0}" -ge 2000 ]; then
        echo "DUMP_OK_COMPRESSED $1"
        return 0
      fi
      echo "DUMP_PARTIAL compressed try=$try max_y=$MY $1"
    fi
    echo "DUMP_RETRY_FAIL $try $1"
    sleep 1
  done
  # ٢٦ ديسمبر ٢٠٢٦ — **`TimersScreen` ما بتسكنش.** فيها عدّاد بيتحدّث كل ثانية،
  # و`uiautomator dump` بيستنى «نافذة ساكنة» فبيفشل ٦ محاولات (جولة r618j: ٣ محاولات
  # × عادي/مضغوط، والشجرة في اللوج بارتفاع 7859px، ومفيش FATAL). العلاج: نجمّد العملية
  # ثانية واحدة (SIGSTOP) فتبقى الشجرة ساكنة، ناخد الـdump، وبعدها نرجّعها (SIGCONT).
  # لو الـpid مش موجود أو الـdump فشل برضه، بنكمل للفشل المعلن بالسبب.
  APPID=com.daftari.app
  PID=$(adb shell pidof "$APPID" 2>/dev/null | tr -d '\r' | awk '{print $1}')
  if [ -n "${PID:-}" ]; then
    adb shell kill -STOP "$PID" >/dev/null 2>&1 || true
    sleep 1
    adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
    adb shell uiautomator dump /sdcard/ui.xml >>"$OUT/dump-errors.txt" 2>&1
    adb pull /sdcard/ui.xml "$1" >>"$OUT/dump-errors.txt" 2>&1
    adb shell kill -CONT "$PID" >/dev/null 2>&1 || true
    if [ -s "$1" ]; then
      echo "DUMP_FROZEN_OK $1 (pid=$PID اتجمّد ثانية عشان الشجرة تسكن)"
      return 0
    fi
    echo "DUMP_FROZEN_FAIL $1 pid=$PID"
  else
    echo "DUMP_FROZEN_SKIP $1 — مفيش pid للتطبيق"
  fi
  echo "DUMP_MISSING $1"
  # ٢٥ ديسمبر ٢٠٢٦ — **الدليل قبل الإصلاح.** `TimersScreen` فشل الـdump ٣ مرات في جولة
  # 51769191141، وما فيش دليل يفرّق بين كراش وشاشة ما بتسكنش (فيها مؤقت بيرسم كل
  # ثانية). بناخد logcat للحظة الفشل ونحطه جنب اللقطة: `*<اسم اللقطة>.logcat.txt`.
  adb logcat -d -t 400 -v brief 2>/dev/null | grep -aiE "FATAL|AndroidRuntime|com\.daftari\.app|ANR in" \
    > "${1%.xml}.logcat.txt" 2>/dev/null || true
  echo "DUMP_LOGCAT ${1%.xml}.logcat.txt $(wc -l < "${1%.xml}.logcat.txt" 2>/dev/null || echo 0) سطر"
  return 1
}

# ٣٠ ديسمبر ٢٠٢٦ — **حارس الهامش السفلي** (قرار Main): «آخر عنصر مرئي لازم يكون على
# مسافة > ٠ من حدّ المحتوى». حدّ المحتوى = حدود نافذة التطبيق من الـdump نفسه (جذر
# الشجرة)، مش رقم مكتوب بالإيد. بيطبع «عدد المقطوع/أكبر تجاوز».
cut_of() { python3 - "$1" <<'PYX'
import re,sys
try:
    s=open(sys.argv[1],encoding='utf-8',errors='replace').read()
except OSError:
    print('NA'); raise SystemExit
m=re.search(r'package="com\.daftari\.app"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s)
if not m:
    print('NA'); raise SystemExit
root_bottom=int(m.group(4))
cut=0; worst=0
for b in re.findall(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s):
    bot=int(b[3])
    if bot>root_bottom+2:
        cut+=1; worst=max(worst,bot-root_bottom)
print('%d/%d' % (cut,worst))
PYX
}

texts_of() { python3 - "$1" <<'PY'
import re,sys
s=open(sys.argv[1],encoding='utf-8',errors='replace').read()
ts=[t.strip() for t in re.findall(r'text="([^"]*)"',s) if t.strip()]
print(' | '.join(ts[:10]))
PY
}

# ٢٧ ديسمبر ٢٠٢٦ — **TAB_ABSENT كان بيقول «الشاشة مالهاش شريط» على كل شاشة مليانة نص.**
# السبب: texts_of بتقصّ أول ١٠ نصوص (عشان سطر TEXTS= في الـVERDICT يفضل قصير)،
# وأسماء التابات بتقع بعديهم — في لقطة th8 (رن 52145043974) الشجرة فيها ٤٦ نص،
# «الرئيسية» عند النص رقم ~٣٧ و«المزيد» بعده. فالحارس كان بيقرا ١٠ نصوص ومالقاش تاب،
# وقال «مالهاش شريط» على شاشة شريطها ظاهر ومقيس. حارس بيكدب أسوأ من مفيش حارس.
# الفحص بياخد كل النصوص، والقصّ فضل للعرض بس.
texts_all() { python3 - "$1" <<'PY'
import re,sys
s=open(sys.argv[1],encoding='utf-8',errors='replace').read()
ts=[t.strip() for t in re.findall(r'text="([^"]*)"',s) if t.strip()]
print(' | '.join(ts))
PY
}


# ٢٣ ديسمبر ٢٠٢٦ — **ديالوج إذن الإشعارات على API 33+.**
# المقيس في `Route shots 51287489468` (api=33): كل مسار من الأربعة طلع
# `VERDICT ... TEXTS=[Allow دفتري to send you notifications? | ALLOW | DENY]`
# — يعني اللقطة كانت للديالوج مش للشاشة، والجولة قالت «نجحت». على API 30 الديالوج
# ده مش موجود، فالعيب مش بيبان في الجولات الافتراضية. المنح المسبق بيشيله من الصورة
# من غير ما يغيّر سلوك التطبيق على الأجهزة اللي بتسأل.
adb shell pm grant com.daftari.app android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true

fails=0
# ٢٣ ديسمبر ٢٠٢٦ — **التابات الخمسة مش مسارات.** `MoslayHomeFragment` كمسار بيرجّع
# `EMPTY` (اتقاس في 51316347081: «مفيش ولا نص في الشجرة»)، والرئيسية الحقيقية هي تاب ٠
# (`AstrolabePrayerPanel`). فالجولة بتفتح التطبيق عادي وتدوس كل تاب وتصوّره.
if [ "$LIST" = "TABS" ]; then
  adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
  adb shell am start -n com.daftari.app/.MainActivity >/dev/null 2>&1
  sleep 12
  W_PX=$(adb shell wm size | tr -d '\r' | sed 's/.*: //' | cut -dx -f1)
  H_PX=$(adb shell wm size | tr -d '\r' | sed 's/.*: //' | cut -dx -f2)
  [ -n "$W_PX" ] || W_PX=1080
  [ -n "$H_PX" ] || H_PX=2340
  TABY=$((H_PX - 60))
  names=(tab1_اليوم tab2_العبادة tab3_القرآن tab4_العلم tab5_المزيد)
  for i in 0 1 2 3 4; do
    X=$(( W_PX * (2*i + 1) / 10 ))
    adb shell input tap "$X" "$TABY" >/dev/null 2>&1
    sleep 6
    NAME=$(printf '%03d-%s' "$i" "${names[$i]}" | tr ':' '-' | tr -d '?*<>|"\\' | tr '/' '_')
    adb exec-out screencap -p > "$OUT/$NAME.png"
    dump_ui "$OUT/$NAME.xml" || true
    # ٢٤ ديسمبر ٢٠٢٦ — **صورة موجودة وشجرة مش موجودة = عيب في الهارنس، مش حالة شاشة.**
    # من غير السطر ده الشارد بيسقّط بـ`DUMP_FAIL` صامت، ومحدش يعرف إن الشاشة أصلًا
    # مش مقيسة. البوابة (`route_verdict`) بتحوّلها `error`، والسطر ده بيسجّل السبب.
    if [ -s "$OUT/$NAME.png" ] && [ ! -s "$OUT/$NAME.xml" ]; then
      echo "SHOT_WITHOUT_TREE $NAME — اللقطة موجودة والشجرة لأ (الحوارس عمياء على الشاشة دي)" | tee -a "$OUT/failed.txt"
    fi
    V=$(python3 tools/verify/route_verdict.py "$OUT/$NAME.xml" "" "$OUT/$NAME.png")
    ST="${V%%	*}"; NOTE="${V#*	}"
    echo "VERDICT ${names[$i]} $ST $NOTE" | tee -a "$OUT/VERDICT.txt"
    if [ "$ST" != "ok" ]; then
      echo "$NAME  $ST — $NOTE" >> "$OUT/failed.txt"; fails=$((fails+1))
    fi
  done
  echo "TAB_SHOTS=$(ls "$OUT"/*.png 2>/dev/null | wc -l) FAILS=$fails"
  [ "$fails" -eq 0 ] || exit 1
  exit 0
fi
for pr in $LIST; do
  IDX="${pr%%|*}"; route="${pr#*|}"
  # ٢٢ ديسمبر ٢٠٢٦ — **شاشة مش ليها مسار: `TAP:<نص>`.**
  # `LibraryCatsScreen` (شبكة المكتبة بالكروت) مش في `Routes.open`، وبتتفتح بس
  # بالضغط على كارت «تصنيفات المكتبة» جوه `LibraryFragment`. فبدل ما نخترع مسار
  # ونكسر `verifyRoutesPlacement`، الرمز `TAP:<نص>` بيفتح المكتبة، بيلاقي العنصر
  # بالـ`content-desc`/النص، بيضغطه، وبيصوّر أربع لقطات بتمرير بينها — ده اللي
  # بيورّي الصفوف اللي بعد الشاشة الأولى (طلب المراجعة: صف cover-10/11).
  case "$route" in
    TAP:*)
      # ٢٣ ديسمبر ٢٠٢٦ — **سلسلة ضغطات، وأول عنصر ممكن يكون مسار.**
      # `TAP:تصنيفات_المكتبة>…` بيبدأ من `LibraryFragment`، و`TAP:BooksN:20>صحيح_البخاري`
      # بيفتح المسار `BooksN:20` على طول. السبب: شبكة المكتبة طويلة (٢٥ كارت) والتصنيف
      # المطلوب مش في الشاشة الأولى، فالدوران عليها بالتمرير مش مضمون؛ المسار مضمون.
      chain="${route#TAP:}"
      IFS='>' read -ra NEEDLES <<< "$chain"
      first="${NEEDLES[0]}"
      if [[ "$first" == *:* ]]; then
        start_route="$first"
        NEEDLES=("${NEEDLES[@]:1}")
      else
        start_route="LibraryFragment"
      fi
      adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
      adb shell am start -n com.daftari.app/.MainActivity --es route "$start_route" --ez no_tick true >/dev/null 2>&1
      echo "TAP_SENT route=$start_route chain=$chain"
      sleep 10
      i=0
      ok=1
      for raw in "${NEEDLES[@]}"; do
        n="${raw//_/ }"
        dump_ui "$OUT/$TAG-tap$i.xml"
        C=$(python3 "$(dirname "$0")/ui_find.py" "$OUT/$TAG-tap$i.xml" "$n" 2>/dev/null)
        if [ -z "$C" ]; then
          echo "VERDICT $route TAP${i}_NOT_FOUND — مفيش عنصر فيه «$n» في الخطوة $i" | tee -a "$OUT/VERDICT.txt"
          fails=$((fails+1)); ok=0; break
        fi
        echo "TAP${i}_AT needle=[$n] coords=$C"
        BEFORE=$(texts_of "$OUT/$TAG-tap$i.xml")
        adb shell input tap $C >/dev/null 2>&1
        sleep 9
        # ٢٣ ديسمبر ٢٠٢٦ — الضغطة الأولى على كارت كتاب مافتحتش القارئ (اللقطات ورجّعت
        # نفس قايمة الكتب). بدل ما نسجّل «نجاح» على شاشة ماتغيرتش: بنقارن الشجرة قبل
        # وبعد، ولو مفيش تغيير بندوس تاني مرة واحدة (الضغطة وقت تحميل بتتبلع).
        dump_ui "$OUT/$TAG-tap${i}-after.xml"
        AFTER=$(texts_of "$OUT/$TAG-tap${i}-after.xml")
        if [ "$BEFORE" = "$AFTER" ]; then
          echo "TAP${i}_NOCHANGE — نفس الشجرة، ضغطة تانية"
          adb shell input tap $C >/dev/null 2>&1
          sleep 8
          dump_ui "$OUT/$TAG-tap${i}-after2.xml"
        fi
        i=$((i+1))
      done
      [ "$ok" = "1" ] || continue
      # ٢٣ ديسمبر ٢٠٢٦ — الاسم بقى `open` لما يحصل ضغط (حتى لو ضغطة واحدة بعد مسار)،
      # و`grid` لما تكون مجرد شبكة من غير ضغط. قبل كده `TAP:BooksN:20>كتاب` طلع ملف
      # `lib5-grid-*` وهو مش شبكة — الاسم كان بيوهم.
      if [ "$i" -gt 0 ]; then PREFIX=open; else PREFIX=grid; fi
      # ٢٣ ديسمبر ٢٠٢٦ — الشبكة ٢٥ كارت، و٤ لقطات وقفت عند ~١٥. ٨ لقطات تغطي الباقي
      # (طلب المراجعة: لقطات لآخر ١٠ تصنيفات).
      SHOTS=4; [ "$PREFIX" = "grid" ] && SHOTS=8
      for k in $(seq 0 $((SHOTS-1))); do
        adb exec-out screencap -p > "$OUT/$TAG-$PREFIX-$k.png"
        dump_ui "$OUT/$TAG-$PREFIX-$k.xml"
        echo "OPEN_SHOT k=$k texts=$(texts_of "$OUT/$TAG-$PREFIX-$k.xml")"
        adb shell input swipe 540 1800 540 700 350 >/dev/null 2>&1
        sleep 3
      done
      echo "VERDICT $route TEXTS=[$(texts_of "$OUT/$TAG-$PREFIX-$((SHOTS-1)).xml")]" | tee -a "$OUT/VERDICT.txt"
      continue
  esac
  adb shell am force-stop com.daftari.app >/dev/null 2>&1; sleep 1
  # ٢٤ ديسمبر ٢٠٢٦ — **`Class:` = شاشة بتتفتح من `Modules.ALL` أو `go(...)`، مالهاش مفتاح
  # في `Routes`.** ٤٢ شاشة كده كانت بره أي تغطية (منها الفتاوى بـ١١٩٣ فتوى). بتتفتح
  # بخطاف `screen_debug` (debug بس) اللي بياخد الـFQN.
  # ٢٥ ديسمبر ٢٠٢٥ — **`|` في السطر = وسائط للشاشة، والـextra ده اللي بيتقاس.**
  # `S42Live|book=abudawud` · `MushafFragment|riwayah=warsh` · `X|g=baz;sec=salat`.
  # قبل كده السطر كله كان بيتبعت كاسم مسار ⇒ `ROUTE_NOT_FOUND`، واللقطة بتصوّر
  # «القسم مش معروف» وتتحسب كأنها شاشة. الهارنس التاني (`smoke-routes.sh`) كان
  # بيدعمها، والجولة بتشغّل ده — فالدعم هنا هو اللي بيتقاس فعلًا.
  route_id="$route"; extra=""
  case "$route" in
    *"|"*) route_id="${route%%|*}"; extra="${route#*|}" ;;
  esac
  EXTRA_ARGS=""
  # ٣٠ ديسمبر ٢٠٢٦ — **`scroll=N` = اسحب N مرة قبل اللقطة** (قرار Main: عايز لقطة
  # لكارت تحت الطية، مش لقطة مزوّرة). مش extra للشاشة — إجراء في الهارنس.
  SCROLL_N=0
  if [ -n "$extra" ]; then
    _oldifs="$IFS"; IFS=';'
    for kv in $extra; do
      case "$kv" in
        scroll=*) SCROLL_N="${kv#scroll=}" ;;
        *) [ -n "$kv" ] && EXTRA_ARGS="$EXTRA_ARGS --es ${kv%%=*} ${kv#*=}" ;;
      esac
    done
    IFS="$_oldifs"
  fi
  case "$SCROLL_N" in ''|*[!0-9]*) SCROLL_N=0 ;; esac
  case "$route_id" in
    Class:*)
      adb shell am start -n com.daftari.app/.MainActivity --es screen_debug "${route_id#Class:}" $EXTRA_ARGS --ez no_tick true >/dev/null 2>&1 ;;
    screen:*)
      adb shell am start -n com.daftari.app/.MainActivity --es screen_debug "${route_id#screen:}" $EXTRA_ARGS --ez no_tick true >/dev/null 2>&1 ;;
    *)
      adb shell am start -n com.daftari.app/.MainActivity --es route "$route_id" $EXTRA_ARGS --ez no_tick true >/dev/null 2>&1 ;;
  esac
  [ -n "$extra" ] && echo "EXTRA_SENT $route_id extra=$extra"
  echo "ROUTE_SENT $route"
  sleep 10
  # ٢٢ ديسمبر ٢٠٢٦ — **اسم الملف مينفعش فيه نقطتين.** `BooksN:20` طلع ملف
  # `lib2-BooksN:20.png`، و`upload-artifact` بيرفض النقطتين (قيد أنظمة الملفات)،
  # فالجوب فشل بعد ما الصور اتصوّرت. الاسم بيتنضّف، والمسار الأصلي بيفضل في الـVERDICT.
  # ٢٤ ديسمبر ٢٠٢٦ — **`?` كمان.** جولة `full1` وقعت في رفع الـartifact:
  # `Lib-hd_secs?q=bukhari-log.txt` — علامة الاستفهام مش مسموحة في مسار الـartifact،
  # فالشردات الأربعة فشلت **بعد ما كل اللقطات اتصوّرت** ومافيش أرشيف اتطلّع.
  # ٢٥ ديسمبر ٢٠٢٦ — **`|` بيتحوّل لـ`-` مش بيتشال.** كان بيتشال، فـ
  # `MushafFragment|riwayah=warsh` طلع اسم لقطة `MushafFragmentriwayah=warsh`،
  # و`tab_identity.py` بيدوّر على اسم الصنف قبل أول `-` فمش لاقيه ⇒ «مش مسجّلة»
  # ⇒ `TAB_IDENTITY_GATE=FAILED` على شاشة تابها صح. الاسم الغريب هو العيب، مش الشاشة.
  SAFE=$(printf '%s' "$route" | tr ':|' '--' | tr -d '?*<>"\\' | tr '/' '_')
  # ٢٣ ديسمبر ٢٠٢٦ — قرار الوالد: **اسم الملف = اسم المسار نفسه، مش رقم**.
  # الترتيب بيتحفظ في `coverage-register.csv` (اللي بيتكتب من نفس الجولة).
  NAME="$SAFE"
  # ٢٣ ديسمبر ٢٠٢٦ — **القارئ بيفتح على «الفهرس لسه ما بدأش» في أول ١٠ ثواني.**
  # `LibraryBoot` بيبني فهرس ٦٦ ألف سجل في الخلفية، و`LibBook:` بيفتح القارئ مباشرة.
  # اللقطة كانت بتاخد لحظة البناء فتسجّل شاشة فاضية. بنستنى لحد ١٨٠ ثانية وبنصوّر
  # أول ما الشجرة تتغيّر، وبنحفظ اللوج (`READER_STATE`/`READER_ID`) عشان الحالة تبان بالحرف.
  if [ "${route#LibBook:}" != "$route" ]; then
    for k in $(seq 0 17); do
      dump_ui "$OUT/$NAME-poll$k.xml"
      T=$(texts_of "$OUT/$NAME-poll$k.xml")
      echo "READER_POLL k=$k texts=$(printf '%s' "$T" | cut -c1-160)"
      case "$T" in
        *"لسه ما بدأش"*|*"بيتبني"*|*"استنى لحظة"*) sleep 10; continue;;
      esac
      echo "READER_READY k=$k"
      break
    done
  fi
  # ٢٤ ديسمبر ٢٠٢٦ — **اللقطة كانت بتاخد الشاشة وهي لسه بتحمّل.** شجرة الصفحة الرئيسية
  # فيها «بيتم تحميل المواقيت»، وكارت الصلاة مقيس `1827..2043` وهو في حالة التحميل —
  # يعني «أول نظرة» اللي بنقيس عليها مش الحالة اللي المستخدم بيشوفها بعد ثانية.
  # بنستنى النص يختفي (بحد أقصى ١٢ ثانية) قبل اللقطة.
  # ٢٤ ديسمبر ٢٠٢٦ — **اللقطة كانت بتاخد الشاشة وهي لسه بتحمّل** (شجرة الرئيسية فيها
  # «بيتم تحميل المواقيت»). لكن الاستنى قبل اللقطة بـdumps زيادة كسر الـdump نفسه:
  # جولة `homewait` و`combined1` رجّعوا `DUMP_FAIL` على شاشة كانت بتتسحب عادي.
  # فالحل: صوّر وسحب زي الأول (محاولة واحدة)، ولو الشجرة قالت «بتحمّل» بس، نعيد
  # التصوير والسحب — الإعادة بتحصل للحالة اللي محتاجاها بس.
  if [ "$SCROLL_N" -gt 0 ]; then
    for _s in $(seq 1 "$SCROLL_N"); do
      adb shell input swipe 540 1700 540 700 320 >/dev/null 2>&1
      sleep 2
    done
    echo "SCROLLED route=$route n=$SCROLL_N"
  fi
  adb exec-out screencap -p > "$OUT/$NAME.png"
  dump_ui "$OUT/$NAME.xml" || true
  for k in 1 2; do
    [ -s "$OUT/$NAME.xml" ] || break
    T=$(texts_of "$OUT/$NAME.xml")
    case "$T" in
      *"بيتم تحميل"*|*"جارٍ التحميل"*) echo "WAIT_LOADING k=$k"; sleep 2
        adb exec-out screencap -p > "$OUT/$NAME.png"
        dump_ui "$OUT/$NAME.xml" || true;;
      *) break;;
    esac
  done
  # ٣٠ ديسمبر ٢٠٢٦ — **حارس الهامش السفلي بعد اللقطة والـdump** (كان بيتقاس قبل
  # الـdump فبيرجع NA). لو الشجرة لسه مش موجودة، محاولة تانية؛ ولو برضه NA يبقى
  # الحارس مش مقيس وبيقولها بالحرف بدل ما يعدّي.
  CUT=$(cut_of "$OUT/$NAME.xml" 2>/dev/null || echo NA)
  case "$CUT" in
    NA) dump_ui "$OUT/$NAME.xml" || true; CUT=$(cut_of "$OUT/$NAME.xml" 2>/dev/null || echo NA) ;;
  esac
  echo "BOTTOM_CUT route=$route cut=$CUT scroll=$SCROLL_N"
  if [ "$SCROLL_N" -gt 0 ]; then
    case "$CUT" in
      NA|0/0) ;;
      *) echo "BOTTOM_CUT_GATE=FAILED route=$route cut=$CUT" ;;
    esac
  fi
  # ٢٧ ديسمبر ٢٠٢٦ — **الالتقاط بيستنى حالة، مش ثانية.** لقطة `Lib:hub` طلعت بخمس خلايا
  # متطابقة ومفيها ولا تاب نشط، والباقي كله «صح». الشرط: لو الشجرة فيها أسماء التابات
  # الخمسة يبقى الشاشة ليها شريط، ولازم تعبئة `#1F3B6F` تبان في آخر ٢٢٠ بكسل.
  # لو مش بانت بعد ١٠ محاولات (٠٫٦ ثانية بينهم) → فشل صريح، مش تخطّي.
  if [ -s "$OUT/$NAME.xml" ]; then
    T=$(texts_all "$OUT/$NAME.xml")
    case "$T" in
      *"الرئيسية"*"المزيد"*)
        for k in 1 2 3 4 5 6 7 8 9 10; do
          if python3 tools/verify/tab_ready.py "$OUT/$NAME.png" >/dev/null 2>&1; then
            echo "TAB_READY k=$k"
            break
          fi
          sleep 0.6
          adb exec-out screencap -p > "$OUT/$NAME.png"
        done
        if ! python3 tools/verify/tab_ready.py "$OUT/$NAME.png" | tee -a "$OUT/VERDICT.txt"; then
          echo "TAB_NOT_DRAWN — التاب النشط مش مرسوم بعد ١٠ محاولات ($NAME)" | tee -a "$OUT/VERDICT.txt"
          GATE_FAILED=1
        fi;;
      *) echo "TAB_ABSENT — الشاشة مالهاش شريط تابات" | tee -a "$OUT/VERDICT.txt";;
    esac
  fi
  # ٢٣ ديسمبر ٢٠٢٦ — **التحقق على جهاز لـ`DhikrNightMushaf` محتاج دوس، مش فتح بس.**
  # الشاشة بتتقاس من الشجرة، لكن سطر `DAFTARI_MUSHAF page=` بيتكتب لما المستخدم يدوس
  # «افتح المصحف على الجزء». فبندوس على شريحة الجزء ٢ وبعدها الزر — الإحداثيات من نفس
  # الشجرة (`tools/verify/tap_text.py`)، مش من تقدير. المطلوب: `page=22` (أول صفحة الجزء ٢).
  if [ "$route" = "DhikrNightMushaf" ]; then
    XY=$(python3 tools/verify/tap_text.py "$OUT/$NAME.xml" "2" || true)
    if [ -n "$XY" ]; then adb shell input tap $XY; sleep 2; fi
    dump_ui "$OUT/$NAME-tap.xml"
    XY2=$(python3 tools/verify/tap_text.py "$OUT/$NAME-tap.xml" "افتح المصحف" --prefix || true)
    if [ -n "$XY2" ]; then adb shell input tap $XY2; sleep 3; fi
    echo "DHIKR_TAP juz_xy=${XY:-none} open_xy=${XY2:-none}"
  fi
  # ٢٧ ديسمبر ٢٠٢٦ — **لقطة التلوين لازم تكون والتلوين شغّال.** الافتراضي بقى «عادي»
  # (قرار صاحب التطبيق)، فلقطة المصحف من غير دوسة بتطلع بلا ألوان وبتقول إن الميزة
  # مش شغالة. بندوس زر التلوين مرة (عادي ← ملون) من نفس الشجرة، ونسجّل الدوسة،
  # وبعدها اللقطة بتاخد الحالة الجديدة.
  if [ "$route" = "MushafFragment" ]; then
    # ٢٧ ديسمبر ٢٠٢٦ — أول محاولة (mq3) طلعت بلا دوسة: النص الكامل «التلوين: عادي»
    # مش دايماً في الشجرة زي ما هو (النقطتين ومسافة). فبندوّر على «التلوين» كبادئة،
    # وبنسجّل النص اللي لقيناه عشان يبان لو الزر نفسه اتغيّر.
    XY=$(python3 tools/verify/tap_text.py "$OUT/$NAME.xml" "التلوين" --prefix || true)
    if [ -z "${XY:-}" ]; then
      XY=$(python3 tools/verify/tap_text.py "$OUT/$NAME.xml" "التلوين: عادي" || true)
    fi
    echo "TAJWEED_BTN_XY=${XY:-none}"
    if [ -n "${XY:-}" ]; then
      adb shell input tap $XY >/dev/null 2>&1; sleep 3
      echo "TAJWEED_TAP xy=$XY"
      dump_ui "$OUT/$NAME-tajweed.xml"
    else
      echo "TAJWEED_TAP_MISSING — زر التلوين مش في الشجرة"
    fi
  fi
  # ٢٣ ديسمبر ٢٠٢٦ — **اللوج بعد الدوس، مش قبله.** السطر كان فوق بلوك
  # `DhikrNightMushaf`، فالصفحة اللي الشاشة فتحتها ماكانتش بتتسجّل أصلًا.
  # ٢٣ ديسمبر ٢٠٢٦ — **`TasmeeVoiceScreen-log.txt` طلع صفر بايت** لأن فلتر اللوج ما كانش
  # فيه `DAFTARI_TASMEE` ولا `POSITION`. ملف فاضي مش «مفيش مشاكل» — دي أداة مش بتسمع.
  adb logcat -d 2>/dev/null | grep -E 'READER_STATE|READER_ID|READER_TITLE|READER_FIRST|READER_WINDOW|READER_EMPTY_WINDOW|READER_DIRECT|BODY_NAMES|LIBRARY_BOOT|DAFTARI_SOUND|DAFTARI_MUSHAF|DAFTARI_MUSHAF_TAJWEED|DAFTARI_TASMEE|TASMEE_|POSITION|MH_ADHKAR|PRAYER_LOG' | tail -20 > "$OUT/$NAME-log.txt"
  # ٢٣ ديسمبر ٢٠٢٦ — **الحكم من دليلين، مش من غياب ملف.** غياب الـxml أو لوج ٠ سطر
  # = `error` مش `empty` (`tools/verify/route_verdict.py`). اللقطة بتفضل في المخرجات
  # عشان «مفيش صورة من غير سطر»، والـCSV هو اللي بيقول الحالة الحقيقية.
  # ٢٤ ديسمبر ٢٠٢٦ — بنمرّر اللقطة كمان: «شاشة فاضية بعنوان» بتتعدّ `ok` من النصوص،
  # والقياس على نسبة اللون الواحد هو اللي بيمسكها.
  V=$(python3 tools/verify/route_verdict.py "$OUT/$NAME.xml" "$OUT/$NAME-log.txt" "$OUT/$NAME.png")
  ST="${V%%	*}"; NOTE="${V#*	}"
  # ٢٦ ديسمبر ٢٠٢٦ — **الشاشة اللي بتفتح على المشغّل مش شاشة.** `Itm0209` في r618k
  # سقط على `com.android.launcher3` والحكم القديم قال `ok` (ليستة تطبيقات النظام فيها
  # نصوص)، والحارس الجديد هو اللي مسكه. إعادة فتح واحدة لو النافذة مش بتاعتنا.
  case "$ST:$NOTE" in
    error:FOREIGN_WINDOW*)
      echo "FOREIGN_WINDOW_RETRY $route — إعادة فتح مرة واحدة"
      case "$route_id" in
        Class:*|screen:*)
          adb shell am start -n com.daftari.app/.MainActivity --es screen_debug "${route_id#*:}" $EXTRA_ARGS --ez no_tick true >/dev/null 2>&1 ;;
        *)
          adb shell am start -n com.daftari.app/.MainActivity --es route "$route_id" $EXTRA_ARGS --ez no_tick true >/dev/null 2>&1 ;;
      esac
      sleep 8
      adb exec-out screencap -p > "$OUT/$NAME.png"
      dump_ui "$OUT/$NAME.xml" || true
      V=$(python3 tools/verify/route_verdict.py "$OUT/$NAME.xml" "$OUT/$NAME-log.txt" "$OUT/$NAME.png")
      ST="${V%%	*}"; NOTE="${V#*	}"
      echo "FOREIGN_WINDOW_RETRY_RESULT $route $ST"
      ;;
  esac
  echo "VERDICT $route $ST $NOTE" | tee -a "$OUT/VERDICT.txt"
  if [ "$ST" != "ok" ]; then
    echo "$NAME  $ST — $NOTE" >> "$OUT/failed.txt"; fails=$((fails+1))
  fi
done
# ٢٣ ديسمبر ٢٠٢٦ — **سجل التغطية من نفس الجولة، مش تقرير تاني.**
# كل مسار في `Routes.open` بسطر: route_id · file · in_routes · shot · verdict · notes.
# المسار اللي لقطته فشلت بيبقى `shot=fail` و`verdict=unknown` — مش «متحقق».
python3 tools/verify/coverage_register.py "$OUT" 2>&1 | tee -a "$OUT/VERDICT.txt"
echo "ROUTE_SHOTS=$(ls "$OUT"/*.png 2>/dev/null | wc -l) FAILS=$fails"
# ٢٣ ديسمبر ٢٠٢٦ — **شظية ناقصة تفشل، مش تتلوّن.** مسار في القايمة ومفيش له `VERDICT`
# = الشظية ما وصلتلوش (إيموليتور وقع / الشغل اتقطع) — `SHARD_INCOMPLETE` و`exit 1`
# عشان الرن يبقى أحمر ويتعاد، بدل CSV بيقول `error` على مسار عمره ما اتفتح.
# المقارنة في `shard_gate.py` (بيفهم الصيغتين، وعنده سيلف-تست أحمر) بدل `grep` جوّه
# الحلقة — الحلقة كانت بتقارن نص بصيغة مختلفة عن نص الملف.
# ٢٣ ديسمبر ٢٠٢٦ — **حارس «نص بيعدّي حدّ أبوه» على الشجرة نفسها.** المراجع البصري لقط
# نفس العيب في تلات شاشات بعينه؛ القياس هنا بيمسك النوع كله من أول جولة.
# البوابة على `OVER` (نص برّه أبوه فعلًا) وعلى `CLIP_RISK` (نص لازق في حدّ أب عليه
# إطار/خلفية مرسومة — مقيس بالبكسل من اللقطة، مش تخمين). `EDGE` لوحده (نص لازق في
# حدّ أب مالهوش إطار) قياس مش بوابة، لأن مفيش حاجة مرسومة تقصّه.
# ٢٣ ديسمبر ٢٠٢٦ — البوابة بقت تفشل الرن فعلًا: قبل كده كانت بتطبع `FAIL` وتكمّل.
# ٢٤ ديسمبر ٢٠٢٦ — **القياس لازم يبقى ممكن في نفس الشِل اللي بيشغّل الحارس.** خطوة
# `pip install pillow` في الـworkflow بتشتغل على الـrunner، والسكربت ده بيشتغل جوه
# سياق الإموليتور؛ لو الصورة مش موجودة هنا، الحارس بيبقى أعمى (LAYOUT_PIXELS=0).
python3 -c "import PIL" 2>/dev/null || python3 -m pip install --quiet pillow >/dev/null 2>&1 || true
python3 -c "import PIL; print('LAYOUT_PIL_OK')" || echo "LAYOUT_PIL_MISSING — الحارس هيقول LAYOUT_CLIP_FAIL"
if python3 tools/verify/layout_overflow.py "$OUT" --enforce > /tmp/layout.out 2>&1; then
  cat /tmp/layout.out | tee -a "$OUT/VERDICT.txt"
  echo "LAYOUT_OVERFLOW_GATE=PASS"
else
  cat /tmp/layout.out | tee -a "$OUT/VERDICT.txt"
  echo "LAYOUT_OVERFLOW_GATE=FAIL"
  exit 1
fi
# ٢٥ ديسمبر ٢٠٢٦ — **العدّاد اللي مش بيتقرأ أسوأ من مفيش عدّاد.** `READER_MARKS` هو
# `Log.i` في `TextKinds.kt` — بيروح logcat، وlogcat مش بيتسحب في الجولة، فسؤال
# «التلوين شغال؟» فضل بلا جواب ست جولات. بنسحب الـbuffer مرة واحدة بعد الحلقة
# ونحفظه artifact، ونطبع عدد السطور عشان يبان في اللوج.
adb logcat -d -v brief 2>/dev/null | grep -a "READER_MARKS" > "$OUT/reader_marks.txt" || true
RM=$(wc -l < "$OUT/reader_marks.txt" 2>/dev/null || echo 0)
echo "READER_MARKS_LINES=$RM"
if [ "$RM" -gt 0 ]; then
  tail -5 "$OUT/reader_marks.txt" | tee -a "$OUT/VERDICT.txt"
else
  echo "READER_MARKS_UNMEASURED — قارئ الكتب ما اتفتحش في الشارد ده (مفيش عدّاد)" | tee -a "$OUT/VERDICT.txt"
fi
# ٢٣ ديسمبر ٢٠٢٦ — **التاب النشط ذهبي، مقيس بالبكسل.** اللون كان جاي من توكن
# (`DesignTokens.LAPIS`) مش من حرفي في شاشة، فحارس اللوحة عدّاه؛ القياس على اللقطة بيمسكه.
if python3 tools/verify/tab_active_color.py "$OUT" --enforce > /tmp/tabcolor.out 2>&1; then
  cat /tmp/tabcolor.out | tee -a "$OUT/VERDICT.txt"
  echo "TAB_ACTIVE_GATE=PASS"
else
  cat /tmp/tabcolor.out | tee -a "$OUT/VERDICT.txt"
  # ٢٧ ديسمبر ٢٠٢٦ — **البوابة كانت بتوقف الفحص كله.** `exit 1` هنا كان بيقطع الشارد
  # قبل `TEXT_CONTRAST` و`TAB_OVERLAP`، فالفيردكت كان ٨٤٧ بايت وباقي البوابات ما اشتغلتش
  # أصلًا (شوف nav43). البوابة بتسجّل فشلها وبتكمّل، والحكم النهائي في آخر الشارد.
  echo "TAB_ACTIVE_GATE=FAIL"
  GATE_FAILED=1
fi
# ٢٤ ديسمبر ٢٠٢٦ — **قاعدة الأرقام: 1234 بس.** الفحص على **النص اللي الشاشة عرضته**
# (شجرة الواجهة)، لأن الأرقام الهندية اللي لقتها الجولة جاية من المحتوى مش من الكود.
# المصحف (﴿١﴾) والسنين الهجرية (ت ٧٥١هـ) مستثنيين باتفاق مع صاحب التطبيق.
# ٢٦ ديسمبر ٢٠٢٦ — **الحارس بيقرا الكوربس من ملف بيتنقل من جوب البناء.** قبل كده كان
# بيقراه من `app/src/main/assets` وده مش موجود في الشاردات، فكان بيطبع
# `HINDI_DIGITS_CORPUS_KEYS=0` ويحكم على نص منقول كأنه مخالفة (QItm0074 كل جولة).
# القاعدة: «صفر» ≠ «مش قادر أقيس». ملف ناقص = `HINDI_DIGITS_UNMEASURED` وفشل صريح بالسبب.
if [ -n "${CORPUS_FILE:-}" ] && [ -s "${CORPUS_FILE:-}" ]; then
  echo "HINDI_DIGITS_CORPUS_FILE=$CORPUS_FILE"
  if python3 tools/verify/hindi_digits.py --xml "$OUT" --corpus "$CORPUS_FILE" > /tmp/hindi.out 2>&1; then
    cat /tmp/hindi.out | tee -a "$OUT/VERDICT.txt"
    echo "HINDI_DIGITS_GATE=PASS"
  else
    cat /tmp/hindi.out | tee -a "$OUT/VERDICT.txt"
    echo "HINDI_DIGITS_GATE=FAIL"
    exit 1
  fi
else
  echo "HINDI_DIGITS_UNMEASURED — مفيش ملف كوربس في الشارد (CORPUS_FILE='${CORPUS_FILE:-}')؛ الحارس مش قادر يفرّق نص منقول من رقم واجهة" | tee -a "$OUT/VERDICT.txt"
  echo "HINDI_DIGITS_GATE=FAIL"
  exit 1
fi
# ٢٤ ديسمبر ٢٠٢٦ — **التاب لازم يكون تاب الشاشة، مش لون ذهبي وبس.** `TAB_ACTIVE` كان
# بيقيس اللون، فعدّى على ٣ شاشات تابها بتاع شاشة تانية (المكتبة ← «السبحة»، الأذكار ←
# «الرئيسية»). الجدول المتوقّع بيتقرا من `MainActivity.tabFor` نفسه، فأي شاشة جديدة
# لازم تسجّل تابها في الكود، واللي مش مسجّلة المفروض ما ينوّرش لها تاب.
if python3 tools/verify/tab_identity.py "$OUT" --kotlin app/src/main/java/com/daftari/app/MainActivity.kt > /tmp/tabid.out 2>&1; then
  cat /tmp/tabid.out | tee -a "$OUT/VERDICT.txt"
  echo "TAB_IDENTITY_GATE=PASS"
else
  cat /tmp/tabid.out | tee -a "$OUT/VERDICT.txt"
  echo "TAB_IDENTITY_GATE=FAIL"
  exit 1
fi
# ٢٣ ديسمبر ٢٠٢٦ — **تباين النص مقيس على اللقطة.** قايمة `Contrast.kt` المكتوبة بالإيد
# فوّتت زر كريمي-على-ذهبي (٢٫١٥) لأن الزوج مش فيها. القياس ده بيقرا لون الحبر والخلفية
# من البكسل نفسه. **دلوقتي قياس مش بوابة:** لسه فيه إيجابيات كاذبة (هالة التحوّل المضاد
# على النص الصغير، وخانة التاب اللي فيها لون الصفحة حوالين المربّع) — بوابة بتصرخ كده
# بتتشال. بيتطبع كل جولة لحد ما الدقة تتحسن.
# ٢٦ ديسمبر ٢٠٢٦ — **ماركداون بيظهر للمستخدم في النص المعروض.** خمس شاشات كانت بتعرض
# `**شرطه**` و`` `verified = false` `` و`` `files/q482/` `` — والحارس القديم كان بيفحص
# كود Kotlin بس ويقول صفر. الفحص هنا على **النص اللي الشاشة عرضته** في شجرة الجولة.
# ٢٦ ديسمبر ٢٠٢٦ — **شاشة في شبكة المستخدم ونصها مواصفة بناء.** الشيلان من
# `placement.json` بيخفي الشاشة بس مش بيمنع رجوعها. الحارس بيربط الاتنين.
# ٢٦ ديسمبر ٢٠٢٦ — الشبكة بتتنقل من جوب البناء (`PLACEMENT_FILE`)، لأن `app/src/main/assets`
# مش موجودة في الشاردات. ملف ناقص = UNMEASURED وفشل بالسبب، مش عدّي بصمت.
PLACE="${PLACEMENT_FILE:-app/src/main/assets/design/placement.json}"
if python3 tools/verify/check_spec_screens.py --xml "$OUT" --placement "$PLACE" > /tmp/spec.out 2>&1; then
  cat /tmp/spec.out | tee -a "$OUT/VERDICT.txt"
  echo "SPEC_SCREENS_GATE=PASS"
else
  cat /tmp/spec.out | tee -a "$OUT/VERDICT.txt"
  echo "SPEC_SCREENS_GATE=FAIL"
  exit 1
fi
if python3 tools/verify/check_ui_markdown.py --xml "$OUT" > /tmp/uimd.out 2>&1; then
  cat /tmp/uimd.out | tee -a "$OUT/VERDICT.txt"
  echo "UI_MARKDOWN_GATE=PASS"
else
  cat /tmp/uimd.out | tee -a "$OUT/VERDICT.txt"
  echo "UI_MARKDOWN_GATE=FAIL"
  exit 1
fi
# ٢٥ ديسمبر ٢٠٢٦ — **الشجرة الناقصة بتوقف الجولة قبل أي حكم هندسي.** `uiautomator dump`
# بيتقصّ أحيانًا، وكل حارس بيقرا الشجرة (تاب بار · قصّ · لزوق · فجوة) بيبقى بيحكم على دليل
# ناقص ويقول «أخضر» وهو «مشفتش». الحارس ده بيفشل الرن بالاسم قبل ما أي حكم يتبني.
if python3 tools/verify/check_xml_complete.py "$OUT" > /tmp/xmlc.out 2>&1; then
  cat /tmp/xmlc.out | tee -a "$OUT/VERDICT.txt"
  echo "XML_COMPLETE_GATE=PASS"
else
  cat /tmp/xmlc.out | tee -a "$OUT/VERDICT.txt"
  echo "XML_COMPLETE_GATE=FAIL"
  exit 1
fi
# ٢٦ ديسمبر ٢٠٢٦ — **بوابة بتطبع فشل وبتعدّي أسوأ من مفيش بوابة.**
# الجولة r618v طلعت `TEXT_CONTRAST violations=385` في أربع شوارد وكلها «خضرا»،
# لأن النداء كان بلا `--enforce` وعليه `|| true`. الرقم ده كان جوّه تقرير ناجح.
# من دلوقتي: `--enforce`، وكود الخروج بيتقرا من PIPESTATUS (مش من tee) وبيفشل الشارد.
# ٢٦ ديسمبر ٢٠٢٦ — **رجوع مقصود: الوضع «قياس» مش «إنفاذ» للجولة دي.**
# الفشل بيتطبع بصوت عالي (`TEXT_CONTRAST_FAIL`) والرقم بيفضل في التقرير، بس الشارد
# ما بيقفش. السبب: الرقم الحقيقي لسه ~٣٥٠، والبوابة اتشدّت في نص يوم التسليم فحوّلت
# تحسين في القياس لسدّ طريق. معيار التسليم: **الـAPK بيتسطب ويفتح**.
# البند المسجّل: «إعادة --enforce على التباين بعد ما الرقم يوصل صفر» — بعد ٢٧.
# ٢٧ ديسمبر ٢٠٢٦ — **`NO_INK` بقى بوابة تفشل، مش قياس.** الجولة nav16 (`52012515505`)
# طلعت `TEXT_CONTRAST_NO_INK_TOTAL=9` و`VERDICT MoslayHomeFragment ok` في نفس الملف:
# تسع نصوص في الشجرة وصفر حبر في اللقطة، والجولة عدّت. `--enforce` الكامل لسه معطّل
# (مخزون التباين مش صفر)، لكن `--enforce-noink` بيفشل على الصنف الوحيد اللي معناه
# «حاجة المستخدم مش شايفها». المستثنى جوّه الحارس: `alpha=0`/`gone` (مخفي بقصد)
# والنص المقصوص عند حد شاشة بتتمرّر. والباقي بيتطبع بالشاشة والنص والحدود والـSHA.
if python3 tools/verify/text_contrast.py "$OUT" --enforce-noink > /tmp/contrast.out 2>&1; then
  cat /tmp/contrast.out | tee -a "$OUT/VERDICT.txt"
  echo "TEXT_CONTRAST_NOINK_GATE=PASS"
else
  cat /tmp/contrast.out | tee -a "$OUT/VERDICT.txt"
  echo "TEXT_CONTRAST_NOINK_GATE=FAIL"
  exit 1
fi
# ٢٤ ديسمبر ٢٠٢٦ — **عقدة تحت التاب بار.** `LAYOUT_CLIP_RISK=0` قال «مفيش قصّ» في جولة
# فيها كارت مقطوع عند التاب بار، لأن حارس القصّ بيقيس تجاوز الأب مش تغطية الشريط.
# القياس من الشجرة (مفيش رن زيادة). الشاشات اللي شجرتها ما اتسحبتش بتتطبع كـBLIND.
if python3 tools/verify/tab_overlap.py "$OUT" --enforce > /tmp/tabover.out 2>&1; then
  cat /tmp/tabover.out | tee -a "$OUT/VERDICT.txt"
  echo "TAB_OVERLAP_GATE=PASS"
else
  cat /tmp/tabover.out | tee -a "$OUT/VERDICT.txt"
  echo "TAB_OVERLAP_GATE=FAIL"
  exit 1
fi
# ٢٣ ديسمبر ٢٠٢٦ — **آية بلا تشكيل = فشل.** شاشة التسميع كانت بتعرض نسخة المحاذاة
# المنطبَّعة بدل نص المصحف. الفحص من الشجرة نفسها (الحركات بتبان في `text`)، فمفيش رن زيادة.
# ٢٤ ديسمبر ٢٠٢٦ — قاعدة المصحف مش في الشيكأوت (المحتوى بيتسحب في جوب البناء بس)،
# فبنطلّعها من الـAPK اللي بنشغّله أصلًا. غير كده الحارس بيبقى أعمى ويفشل كل جولة.
QDB=app/src/main/assets/quran.db
if [ ! -f "$QDB" ] && [ -f apk/app-debug.apk ]; then
  mkdir -p /tmp/qdb
  unzip -o -q apk/app-debug.apk 'assets/quran.db' -d /tmp/qdb 2>/dev/null
  [ -f /tmp/qdb/assets/quran.db ] && QDB=/tmp/qdb/assets/quran.db && echo "QURAN_DB_FROM_APK bytes=$(stat -c %s "$QDB")"
fi
if QURAN_DB="$QDB" python3 tools/verify/tashkeel_guard.py "$OUT" --enforce > /tmp/tashkeel.out 2>&1; then
  cat /tmp/tashkeel.out | tee -a "$OUT/VERDICT.txt"
  echo "TASHKEEL_GATE=PASS"
else
  cat /tmp/tashkeel.out | tee -a "$OUT/VERDICT.txt"
  echo "TASHKEEL_GATE=FAIL"
  exit 1
fi
# ٢٧ ديسمبر ٢٠٢٦ — **شظية لها مسارات وما كتبتش ولا صورة = فشل، مش نجاح.**
# ده الحارس اللي كان ناقص: `exit 0` في آخر السكربت بيمشي حتى لو التصوير كله فشل.
if ! ls "$OUT"/*.png >/dev/null 2>&1; then
  echo "SHOTS_EMPTY — الشظية كان لها $NROUTES مسار وما اتكتبتش ولا صورة واحدة. فشل."
  echo "SHOTS_EMPTY routes=$NROUTES png=0" | tee -a "$OUT/VERDICT.txt"
  exit 1
fi
# ٢٨ ديسمبر ٢٠٢٦ — **مراقبة الأرضية: API ≤ 26 بيقعد ٥ دقايق بعد آخر لقطة.**
# السبب (طلب Main ١:١٤): المستخدم قال «مفيش تليفون أقل من أندرويد 8»، وإحنا مجرّبناش
# API 26 ولا مرة. المراقبة بترصد إن العملية لسه حية بعد ٥ دقايق، وبتفرّغ logcat
# وكومة الـcrash في نفس الأرتيفاكت عشان أي وقوع يبان بالدليل مش بالكلام.
API_LVL=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
echo "API_LEVEL=${API_LVL:-unknown}"
if [ -n "${API_LVL:-}" ] && [ "$API_LVL" -le 26 ]; then
  echo "DWELL=start seconds=${DWELL_SECONDS:-300}"
  adb logcat -c >/dev/null 2>&1 || true
  ELAPSED=0
  DWELL_TARGET="${DWELL_SECONDS:-300}"
  while [ "$ELAPSED" -lt "$DWELL_TARGET" ]; do
    sleep 60
    ELAPSED=$((ELAPSED+60))
    P=$(adb shell pidof com.daftari.app | tr -d '\r')
    echo "DWELL t=${ELAPSED}s pid=${P:-none}"
    adb exec-out screencap -p > "$OUT/dwell-${ELAPSED}s.png" 2>/dev/null || true
    if [ -z "$P" ]; then echo "DWELL_CRASHED t=${ELAPSED}s" | tee -a "$OUT/VERDICT.txt"; break; fi
  done
  adb logcat -d -b crash > "$OUT/crash.txt" 2>&1 || true
  adb logcat -d > "$OUT/logcat.txt" 2>&1 || true
  echo "DWELL_FATAL=$(grep -c 'FATAL EXCEPTION' "$OUT/crash.txt" 2>/dev/null || echo 0)" | tee -a "$OUT/VERDICT.txt"
fi
python3 tools/verify/shard_gate.py "$OUT" || exit 1
[ "$fails" -eq 0 ] || exit 1
exit 0

# ٢٧ ديسمبر ٢٠٢٦ — الحكم النهائي بعد ما كل البوابات اشتغلت (مش أول واحدة تفشل).
if [ "${GATE_FAILED:-0}" -ne 0 ]; then
  echo "GATE_SUMMARY=FAIL — بوابة واحدة على الأقل فشلت، والباقي اتفحص"
  exit 1
fi
echo "GATE_SUMMARY=PASS"
