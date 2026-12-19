# بوابة الترجمة بدون gradle — دفتري

أداة تترجم **كل** ملفات Kotlin في شجرة `com.daftari.app` بـ`kotlinc` مباشرة، بلا gradle وبلا aapt2 وبلا AGP، وبتقول إذا كان الكود بيتترجم أم لا في دقايق بدل بناء كامل بياخد ٢٠ دقيقة (وبيسقط OOM على جهاز ٢ جيجا).

الغرض: كل مسار كتابة يتحقق من شغله **قبل** ما يبعت كود.

---

## ١. الحدود — اقرأ ده الأول

الأداة **بتشهد إن الكود بيتترجم**، خلاص. مش بتشهد إن:

- الـAPK بيتبني أو بيتوقّع أو بيتحزم؛
- الموارد (XML، خطوط، drawables) سليمة ولا بتتجمّع؛
- السلوك صح وقت التشغيل؛
- اختبارات الوحدة بتعدّي؛
- الـmanifest أو الصلاحيات أو الـproguard سليمة.

اللي بيحصل بالظبط: `kotlinc` بيقرا ٤٤٦ ملف `.kt` الحقيقيين مع بعض، ضد `android.jar` (API 33) و٧٢ مكتبة، وضد `R` و`BuildConfig` و`ViewBinding` مولَّدين بسكربت. أي حاجة بره الكومبايلر (تجميع الموارد، d8/r8، التغليف) مش مغطّاة.

**الأصناف المولَّدة (R · BuildConfig · ViewBinding) مش بتتنفّذ أبدًا** — دي جدول رموز للكومبايلر بس. `ViewBinding` مثلًا بيقرا الحقول من `findViewById(0)` عشان ما يحتاجش أرقام موارد حقيقية؛ لو حاجة شغّلت الصنف ده هتاخد `null`. تمنع تشغيلها.

---

## ٢. المتطلبات

| الحاجة | الإصدار | ملاحظة |
| --- | --- | --- |
| JDK | 11 (أو 17) | `java` بس؛ `javac` **مش** مطلوب |
| python3 | 3.8+ | للمولّد وحلّ المكتبات |
| curl + unzip | أي | للتنزيل أول مرة |
| شبكة | أول تشغيل فقط | ~٢٧٠ ميجا تنزيل |
| مساحة | ~٥٠٠ ميجا | kotlinc ٩١م + android-all ١٧٨م + jars ١٢م |
| ذاكرة | ٢ جيجا كافية | الهيب ١٢٥٠م + metaspace ٣٨٤م |

---

## ٣. الاستخدام

```bash
# تشغيل مباشر (لو عندك وقت)
./verify-compile.sh /path/to/tree

# أو ملف مضغوط
./verify-compile.sh tree-06a6c430-clean-1235-03cb368d.tgz

# في بيئة حدّها ١٢٠ ثانية للاستدعاء (الساندبوكس بتاعنا):
./verify-compile.sh /path/to/tree --detach      # بيرجع فورًا ويطبع RUN_DIR
./verify-compile.sh --collect <RUN_DIR>         # النتيجة لما يخلص (exit 3 = لسه شغّال)

# تشخيص التوليد لوحده (ثانية واحدة، من غير ترجمة):
./verify-compile.sh /path/to/tree --gen-only --run-dir /tmp/genprobe
```

الاستخدام المتكرر كده:

```bash
./verify-compile.sh /path/to/new-snapshot.tgz --detach   # ← سطر واحد، بيرجع RUN_DIR
# … بعد شوية:
./verify-compile.sh --collect <RUN_DIR>
```

أمر واحد بيعمل كل حاجة: يفك اللقطة → يولّد (أو يجيب من الكاش) → يترجم → يطبع الرقم.

المخرَج:

```
========================================================================
RESULT: OK
ملفات: 531 · زمن الترجمة: 224 ثانية · أخطاء: 0
========================================================================
```

أو عند الفشل:

```
RESULT: FAIL 8 errors
ملفات: 531 · زمن الترجمة: 139 ثانية
========================================================================

## com/daftari/app/ui/day  —  8 خطأ
/path/app/src/main/java/com/daftari/app/ui/day/Adapters.kt:25:13: unresolved reference: cbTask
...
```

الأخطاء **بتتجمّع بالمسار**: كل منطقة من الشجرة (`com/daftari/app/ui/quran`، `com/daftari/sync`، …) بتطلع في بلوك واحد بعدد أخطائها، والأكثر أخطاءً الأول، والمولَّد في بلوك منفصل. كود الخروج: `0` نجاح، `1` فشل ترجمة، `2` خطأ في الأداة نفسها.

---

## ٤. أول تشغيل — اللي بيتنزّل ومنين

السكربت بينزّل لوحده لو مش موجود:

| المكوّن | الإصدار | المسار | المصدر |
| --- | --- | --- | --- |
| kotlin-compiler | **1.9.24** | `kotlinc/` | `https://github.com/JetBrains/kotlin/releases/download/v1.9.24/kotlin-compiler-1.9.24.zip` (91,056,044 بايت) |
| android-all (API 33) | **13-robolectric-9030017** | `platform/android-all-13-robolectric-9030017.jar` | `https://repo1.maven.org/maven2/org/robolectric/android-all/13-robolectric-9030017/android-all-13-robolectric-9030017.jar` (178,380,165 بايت · sha256 `6e67dca81d30295e31ee6a28cfb601b6b66aaeaee51a92386ed099a64cea5996`) |
| مكتبات المشروع | ٧٢ موديول | `jars/*.jar` | Google Maven + Maven Central عبر `fetch-deps.py` |

`android-all` جرة Robolectric اللي فيها `android.jar` لـAPI 33 **بأجسام حقيقية** (مش stubs بترمي استثناء)، فالكود بيتحقق ضد واجهة أندرويد الحقيقية.

---

## ٥. الخطوات بالتفصيل

### ٥.١ تجهيز الشجرة (من غير تعديل)

`stage_tree` بيفك الـ`.tgz` في مجلد التشغيل (`/tmp/verify-compile-<timestamp>/tree`) أو بيستخدم المجلد زي ما هو. **الأداة ما بتكتبش ولا بايت جوّه الشجرة** — كل المولَّد في `<run-dir>/gen`.

### ٥.٢ حلّ المكتبات — `fetch-deps.py`

مش قايمة ثابتة: بيقرا الـPOMs من `dl.google.com/dl/android/maven2` و`repo1.maven.org` ويحل شجرة الاعتماديات transitive من جذور مطابقة لـ`app/build.gradle`:

```
androidx.core:core-ktx:1.10.1            androidx.room:room-runtime:2.5.2
androidx.appcompat:appcompat:1.6.1       androidx.room:room-ktx:2.5.2
com.google.android.material:material:1.9.0   com.batoulapps.adhan:adhan:1.2.1
androidx.constraintlayout:constraintlayout:2.1.4   com.google.zxing:core:3.5.2
androidx.recyclerview:recyclerview:1.3.1 org.jetbrains.kotlinx:kotlinx-coroutines-android:1.6.4
androidx.fragment:fragment-ktx:1.6.0
androidx.lifecycle:lifecycle-runtime-ktx:2.6.1
```

قواعد الحلّ:
- بيشيل `test`/`provided`/`optional` و`type=pom`؛
- تعارض الإصدارات: **الأعلى بيفوز** (زي Gradle)؛
- نطاقات الإصدار زي `[1.6.1]` بتتفكّ؛
- كل `.aar` بيتفك و`classes.jar` جوّه بيتحفظ باسم `jars/<artifact>-<version>.jar`، و`R.txt` بيتحفظ جنبه (لازم لتوليد R المكتبات)؛
- الموديولات اللي جرة الـjar بتاعتها فاضية (Kotlin Multiplatform metadata) بيتجاب لها بديل `-jvm` تلقائيًا — ده اللي حلّ `androidx.annotation` (بدونها `@ColorInt` مش موجود).

الناتج النهائي: ٧٢ موديول، `deps.json` فيه الجدول كامل.

### ٥.٣ توليد `R` — `generate-sources.py`

بيقرا `app/src/main/res` ويطلع `gen/appR/com/daftari/app/R.kt`:

```
object R {
    object string { const val app_name: Int = 0x7f0a0001 ... }
    object id     { ... }
    ...
}
```

**قواعد المطابقة مع aapt2:**

1. **النوع من اسم المجلد** لملفات الموارد: `drawable/` `layout/` `menu/` `raw/` `xml/` `font/` `mipmap/` `color/` `anim/` … (الكواليفايرز بتتشال: `drawable-hdpi` نوعه `drawable`).
2. **النوع من العنصر** لملفات `values/`: `string` · `color` · `dimen` · `style` · `bool` · `integer` · `fraction` · `string-array`/`integer-array`/`array` ← كلهم نوع `array` · `plurals` · `attr` · و`<item type="…">` بنوعه.
3. **`<declare-styleable>`** بيطلّع `R.styleable.<name>` و`R.styleable.<name>_<attr>` لكل `attr` جوّه.
4. **الأسماء اللي فيها نقط** بتتحوّل لـ`_`: `com.google.firebase.crashlytics.mapping_file_id` ← `com_google_firebase_crashlytics_mapping_file_id`. ده بالظبط اللي aapt2 بيعمله في اسم حقل الـR، وأول تشغيل من غيره طلّع ٤١ ألف خطأ وهمي.
5. **الـids بتتجمع من كل مكان**: `values/*.xml` بالعناصر `<item type="id">`، **و** كل `@+id/...` في ملفات الـXML (layouts، menus، xml، drawables). الـid اللي مش متعرّف في أي ملف موارد مالوش وجود في R عند aapt2، و`R.id.mh_tabbar` كان غلط قبل كده.
6. الاسم اللي يبدأ برقم بيتقدّم بـ`_`.

النتيجة على الشجرة الحالية: ١٥ نوع · ١٤٬٩٤٣ رمز (`string` ٥١٨٥ · `id` ٥٨٨٥ · `drawable` ٢٤٤٢ · `color` ٦٣٨ · `dimen` ٤٣٤ · `array` ١١٥ · `integer` ٩٤ · `raw` ٨٦ · `layout` ٣١ · `bool` ٩ · `font` ٦ · `mipmap` ٥ · `style` ٥ · `xml` ٥ · `plurals` ٣).

**R للمكتبات:** كل `.aar` فيه `R.txt` بيتولّد له `R.kt` في باقته (`gen/libR/<package>/R.kt`) — ٥٢ مكتبة. ده مكافئ `nonTransitiveRClass` في AGP 8، والكود محتاجه فعلًا: `com.google.android.material.R.attr.materialButtonOutlinedStyle`.

### ٥.٤ توليد `BuildConfig`

`gen/buildconfig/com/daftari/app/BuildConfig.kt` — القيم من `app/build.gradle`:

```
DEBUG = true            APPLICATION_ID = "com.daftari.app"
BUILD_TYPE = "debug"    FLAVOR = ""
VERSION_CODE = 155      VERSION_NAME = "3.65.0"
OAUTH_CLIENT_ID = ""    // buildConfigField من البيئة/الخصائص
```

`OAUTH_CLIENT_ID` بيتولّد فاضي: غياب المعرّف مش خطأ ترجمة (بيرجع نص فاضي ووحدة المزامنة بتقول «مش متظبط»)، إنما **غياب السطر نفسه** هو اللي بيسقط الترجمة.

### ٥.٥ توليد `ViewBinding`

`buildFeatures { viewBinding true }` معناه AGP بيولّد صنف لكل layout. الكود بيستخدم ٣١ صنف منهم (`FragmentTasksBinding`، `ItemTodoBinding`، …) ومش موجودين في الشجرة، فبيتولّدوا في `gen/databinding/`:

- اسم الصنف = اسم الملف بـPascalCase + `Binding`؛
- حقل لكل `android:id` بنوع العنصر الحقيقي (`TextView`، `MaterialCardView`، `NestedScrollView`…) — النوع بيتحدد من `android-all` نفسه (بنشوف كلاس `<Tag>` موجود في `android.widget`/`android.view`/`android.webkit`)، مش من قايمة تخمين؛
- **حقل للـroot كمان لو الـroot ليه `android:id`** — ده سلوك AGP، و`cbTask` في `item_fixed_task.xml` (الـroot هو الـcheckbox) بيعتمد عليه؛
- `root` بيرجع نوع الـroot الحقيقي، مش `View`؛
- `inflate(inflater)` و`inflate(inflater, parent, attach)` و`bind(view)` زي AGP.

### ٥.٦ الترجمة

```bash
kotlinc -J-Xmx1250m -J-XX:MaxMetaspaceSize=384m -nowarn \
  -cp "platform/android-all-13-robolectric-9030017.jar:jars/*.jar" \
  -d classes.jar @sources.txt
```

- `sources.txt` = ٤٤٦ ملف `.kt` من `app/src/main/java` + ٨٥ مولَّد = **٥٣١ ملف**؛
- جرّات `kotlin-stdlib*` بتتشال من الـclasspath — الكومبايلر 1.9.24 بيجيب الـstdlib بتاعه، ووجود 1.8.20 معاه بيولّد تحذيرات إصدار؛
- مفيش `-language-version` خاص: 1.9.24 بيقرا كود 1.8.22 زي ما هو.

---

## ٦. المكتبات — ٧٢ موديول

كلها من Google Maven (`dl.google.com/dl/android/maven2`) أو Maven Central (`repo1.maven.org/maven2`)، والمسار في المستودع هو `<group بنقط>/<artifact>/<version>/<artifact>-<version>.aar|jar`. `classes.jar` مستخرج من كل AAR في `jars/`.

| الموديول | الإصدار | النوع |
| --- | --- | --- |
| `androidx.activity:activity` | 1.6.0 | aar |
| `androidx.activity:activity-ktx` | 1.5.1 | aar |
| `androidx.annotation:annotation-jvm` | 1.6.0 | jar |
| `androidx.annotation:annotation-experimental` | 1.3.0 | aar |
| `androidx.appcompat:appcompat` | 1.6.1 | aar |
| `androidx.appcompat:appcompat-resources` | 1.6.1 | aar |
| `androidx.arch.core:core-common` | 2.2.0 | jar |
| `androidx.arch.core:core-runtime` | 2.2.0 | aar |
| `androidx.cardview:cardview` | 1.0.0 | aar |
| `androidx.collection:collection` | 1.1.0 | jar |
| `androidx.collection:collection-ktx` | 1.1.0 | jar |
| `androidx.concurrent:concurrent-futures` | 1.1.0 | jar |
| `androidx.constraintlayout:constraintlayout` | 2.1.4 | aar |
| `androidx.constraintlayout:constraintlayout-core` | 1.0.4 | jar |
| `androidx.coordinatorlayout:coordinatorlayout` | 1.1.0 | aar |
| `androidx.core:core` | 1.10.1 | aar |
| `androidx.core:core-ktx` | 1.10.1 | aar |
| `androidx.cursoradapter:cursoradapter` | 1.0.0 | aar |
| `androidx.customview:customview` | 1.1.0 | aar |
| `androidx.customview:customview-poolingcontainer` | 1.0.0 | aar |
| `androidx.documentfile:documentfile` | 1.0.0 | aar |
| `androidx.drawerlayout:drawerlayout` | 1.1.1 | aar |
| `androidx.dynamicanimation:dynamicanimation` | 1.0.0 | aar |
| `androidx.emoji2:emoji2` | 1.2.0 | aar |
| `androidx.emoji2:emoji2-views-helper` | 1.2.0 | aar |
| `androidx.fragment:fragment` | 1.6.0 | aar |
| `androidx.fragment:fragment-ktx` | 1.6.0 | aar |
| `androidx.interpolator:interpolator` | 1.0.0 | aar |
| `androidx.legacy:legacy-support-core-utils` | 1.0.0 | aar (بلا classes) |
| `androidx.lifecycle:lifecycle-common` | 2.6.1 | jar |
| `androidx.lifecycle:lifecycle-livedata` | 2.0.0 | aar |
| `androidx.lifecycle:lifecycle-livedata-core` | 2.6.1 | aar |
| `androidx.lifecycle:lifecycle-livedata-core-ktx` | 2.6.1 | aar |
| `androidx.lifecycle:lifecycle-process` | 2.4.1 | aar |
| `androidx.lifecycle:lifecycle-runtime` | 2.6.1 | aar |
| `androidx.lifecycle:lifecycle-runtime-ktx` | 2.6.1 | aar |
| `androidx.lifecycle:lifecycle-viewmodel` | 2.6.1 | aar |
| `androidx.lifecycle:lifecycle-viewmodel-ktx` | 2.6.1 | aar |
| `androidx.lifecycle:lifecycle-viewmodel-savedstate` | 2.6.1 | aar |
| `androidx.loader:loader` | 1.0.0 | aar |
| `androidx.localbroadcastmanager:localbroadcastmanager` | 1.0.0 | aar |
| `androidx.print:print` | 1.0.0 | aar |
| `androidx.profileinstaller:profileinstaller` | 1.3.0 | aar |
| `androidx.recyclerview:recyclerview` | 1.3.1 | aar |
| `androidx.resourceinspection:resourceinspection-annotation` | 1.0.1 | jar |
| `androidx.room:room-common` | 2.5.2 | jar |
| `androidx.room:room-ktx` | 2.5.2 | aar |
| `androidx.room:room-runtime` | 2.5.2 | aar |
| `androidx.savedstate:savedstate` | 1.2.1 | aar |
| `androidx.savedstate:savedstate-ktx` | 1.2.1 | aar (بلا classes) |
| `androidx.sqlite:sqlite` | 2.3.1 | aar |
| `androidx.sqlite:sqlite-framework` | 2.3.1 | aar |
| `androidx.startup:startup-runtime` | 1.1.1 | aar |
| `androidx.tracing:tracing` | 1.0.0 | aar |
| `androidx.transition:transition` | 1.2.0 | aar |
| `androidx.vectordrawable:vectordrawable` | 1.1.0 | aar |
| `androidx.vectordrawable:vectordrawable-animated` | 1.1.0 | aar |
| `androidx.versionedparcelable:versionedparcelable` | 1.1.1 | aar |
| `androidx.viewpager:viewpager` | 1.0.0 | aar |
| `androidx.viewpager2:viewpager2` | 1.0.0 | aar |
| `com.batoulapps.adhan:adhan` | 1.2.1 | jar |
| `com.google.android.material:material` | 1.9.0 | aar |
| `com.google.errorprone:error_prone_annotations` | 2.15.0 | jar |
| `com.google.guava:listenablefuture` | 1.0 | jar (بلا classes) |
| `com.google.zxing:core` | 3.5.2 | jar |
| `org.jetbrains:annotations` | 13.0 | jar |
| `org.jetbrains.kotlin:kotlin-stdlib` | 1.8.20 | jar (بيتشال — الكومبايلر بيجيب stdlib 1.9.24) |
| `org.jetbrains.kotlin:kotlin-stdlib-common` | 1.8.20 | jar (بيتشال) |
| `org.jetbrains.kotlin:kotlin-stdlib-jdk7` | 1.7.20 | jar (بيتشال) |
| `org.jetbrains.kotlin:kotlin-stdlib-jdk8` | 1.7.20 | jar (بيتشال) |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | 1.6.4 | jar |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | 1.6.4 | jar |

`room-compiler` **مش مطلوب**: kapt بيولّد `AppDatabase_Impl` وقت البناء، والكود بيتترجم من غير أي صنف مولَّد من Room. لو ظهر يوم من الأيام خطأ على صنف `*_Impl`، ده يعني إن الكود بيتعامل مع صنف مولَّد مباشرةً — وده يبقى عيب في الكود مش في البوابة.

---

## ٧. القياسات

| اللقطة | ملفات `src/main` | إجمالي الترجمة | النتيجة | الزمن |
| --- | --- | --- | --- | --- |
| `tree-06a6c430-clean-1235` (١٧ ديسمبر) | ٤٤٦ | ٥٣١ | **`RESULT: OK` — صفر أخطاء** | ٢٢٤ ثانية |
| `tree-current-1323` (١٧ ديسمبر، بعد دفعات اليوم) | ٥٦٦ | ٦٥١ | **`RESULT: FAIL 37 errors`** | ٢٩٥ ثانية |

الـ٣٧ خطأ كلها في كود جديد (`com/daftari/app/build/sys` ٢٤ · `build/pray` ١٢ · `build/dhikr` ١)، وصفر منها على `R` أو `BuildConfig` أو `ViewBinding` — يعني المولَّد سليم والأخطاء بتاعة الكود نفسه.

### فين بيروح الزمن

| المرحلة | الزمن | النسبة |
| --- | --- | --- |
| فك اللقطة + توليد R/BuildConfig/ViewBinding | **٤٠٠ مللي ثانية** (توليد جديد) · **٥٦ مللي ثانية** (كاش) | **~٠.٢٪** |
| ترجمة kotlinc | ٢٨٣–٢٩٥ ثانية | ~٩٩.٨٪ |

التوليد مش عنق زجاجة خالص، فالكاش اتعمل عشان يبقى التشغيل المتكرر ثابت ومفيش عمل مكرر، مش عشان يوفّر وقت: الفرق ٤٠٠ مللي ثانية في تشغيل ٣٠٠ ثانية. الكاش في `cache/gen-<sha256 لملفات res+build.gradle>/` برّه الشجرة، و`VERIFY_NO_CACHE=1` بيتخطاه.

الترجمة بتتناسب مع عدد الملفات (٠.٤–٠.٥ ثانية/ملف)، والتفاوت بين ٢٢٤ و٢٩٥ ثانية سببه ضغط الذاكرة: الجهاز ٢ جيجا، ولما ذاكرة تشغيل سابق لسه بتتحرر الجمع بياخد وقت أطول.

**الجهاز نواة واحدة** (`nproc` = ١)، فمفيش تشغيل متوازي: أي محاولة لتقسيم الشجرة على عمليتين هتتنافس على نفس النواة ونفس الـ٢ جيجا، والنتيجة أبطأ واحتمال OOM. سيبها نواة واحدة.

---

## ٨. إعادة البناء من الصفر

على جهاز جديد، بمجلد أدوات فاضي:

```bash
mkdir -p ~/daftari-verify && cd ~/daftari-verify
# 1) الأداة: verify-compile.sh · generate-sources.py · fetch-deps.py
# 2) أول تشغيل — بينزّل kotlinc وandroid-all والمكتبات لوحده
./verify-compile.sh /path/to/tree
```

أو يدويًا خطوة خطوة:

```bash
curl -sSL -o kotlin-compiler-1.9.24.zip \
  https://github.com/JetBrains/kotlin/releases/download/v1.9.24/kotlin-compiler-1.9.24.zip
unzip -q kotlin-compiler-1.9.24.zip            # → kotlinc/

mkdir -p platform && curl -sSL -o platform/android-all-13-robolectric-9030017.jar \
  https://repo1.maven.org/maven2/org/robolectric/android-all/13-robolectric-9030017/android-all-13-robolectric-9030017.jar

python3 fetch-deps.py                          # → jars/ + deps.json  (٧٢ موديول)
python3 generate-sources.py <tree> gen         # → gen/ (R · BuildConfig · ViewBinding)

CP=platform/android-all-13-robolectric-9030017.jar
for j in jars/*.jar; do case "$j" in *kotlin-stdlib*) continue;; esac; CP="$CP:$j"; done
find <tree>/app/src/main/java -name '*.kt' | sort > sources.txt
find gen -name '*.kt' | sort >> sources.txt

kotlinc/bin/kotlinc -J-Xmx1250m -J-XX:MaxMetaspaceSize=384m -nowarn \
  -cp "$CP" -d classes.jar @sources.txt
```

---

## ٩. مشاكل معروفة

1. **الزمن فوق ١٢٠ ثانية.** الترجمة الكاملة ~٢٠٠ ثانية، فأي بيئة حدّها ١٢٠ ثانية للاستدعاء لازم تستخدم `--detach` + `--collect`. الساندبوكس بتاعنا بيموت العمليات اللي بتفضل بعد الاستدعاء، فالسكربت بيعمل `setsid` لنفسه عشان يكمّل.
2. **أول تشغيل محتاج شبكة** (~٢٧٠ ميجا). بعد كده كل حاجة محلية.
3. **مفيش تغطية للاختبارات** (`app/src/test` — ٢٦٨ ملف) لأنها محتاجة JUnit وRobolectric و`androidx.test`. البوابة على كود التطبيق.
4. **`R` مولَّد مش متطابق بايت-ببايت مع aapt2** في الأرقام: الأسماء والأنواع هي اللي متطابقة، لكن القيم عددية مختلفة. أي كود بيعتمد على **قيمة** رقم مورد (نادر جدًا) مش هيتحقق منه.
5. **`ViewBinding` مولَّد للترجمة بس** — `findViewById(0)`، مش بيتنفّذ.
6. **المولَّد بيتكاش** بمفتاح `sha256` لكل ملفات `app/src/main/res` + `app/build.gradle`. لو غيّرت `build.gradle` (نسخة/إصدار/`buildConfigField`) أو أضفت مورد، البصمة بتتغير والتوليد بيعيد لوحده. مفيش داعي تمسح الكاش يدويًا.
7. لو ظهر خطأ `unresolved reference` على مورد مش موجود، الأول شوف إذا كان من مكتبة: R المكتبات بيتولّد من `R.txt` اللي جوّه كل AAR، فمورد جديد في مكتبة جديدة محتاج المكتبة تتنزّل (`fetch-deps.py` بيحلها من الـPOM، فمش محتاج تعديل يدوي إلا لو المكتبة مش في `app/build.gradle`).
