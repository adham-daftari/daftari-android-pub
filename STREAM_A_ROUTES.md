# مسارات مسار A — شاشات مكتوبة ومش موصولة

الملف ده هو تسليم مسار A. `Routes.kt` مش من حق المسار، فسطور المسار بتتجمّع هنا
وحد يدفعها. كل سطر هنا اتأكد من تلات حاجة: الكلاس موجود، الشاشة بتبني واجهة حقيقية،
والمعرّف مش مستخدم في `Routes.kt` ولا مكرر.

الفحص: `python3 tools/verify/stream_a_check.py` (ومعاه `--selftest`، بيرجّع ١ على
شاشة مكسورة و٠ على سليمة).

## السطور الجاهزة للصق في `Routes.open`

الجدول تحت هو المصدر. السطور دي نسخة كوتلن جاهزة، تتحط في الـ`else when (id)`:

```kotlin
// مسار A · ٢٠ ديسمبر ٢٠٢٦ — شاشات كانت مكتوبة ومش موصولة بأي مسار
"AdhkarSections" -> com.daftari.app.library.AdhkarSectionsScreen()
"K07Rulings" -> com.daftari.app.blk2.know.K07Rulings()
"Quran049" -> com.daftari.app.build.quran.Quran049()
"Quran074" -> com.daftari.app.build.quran.Quran074()
"Quran078" -> com.daftari.app.build.quran.Quran078()
"Quran082" -> com.daftari.app.build.quran.Quran082()
"Quran442" -> com.daftari.app.build.quran.Quran442()
"TextsScreen" -> com.daftari.app.library.TextsScreen()
// S69 · S70 — شاشتين مكتوبين من الأول على تخزين حقيقي (مش توصيل موك-أب)
"S69Goals" -> com.daftari.app.build.sys.S69Goals()
"S70Week" -> com.daftari.app.build.sys.S70Week()
"S77Zenith" -> com.daftari.app.build.sys.S77Zenith()
"SourceSheet" -> com.daftari.app.build.pray.SourceSheetScreen()
```

وتحتهم في `labels`:

```kotlin
"AdhkarSections" to "أبواب الأذكار",
"K07Rulings" to "الأقوال الفقهية",
"Quran049" to "القاموس",
"Quran074" to "مسارات التعلّم",
"Quran078" to "لغة القرآن",
"Quran082" to "ميزان الحسنات",
"Quran442" to "خطط التدبر",
"TextsScreen" to "عن النصوص",
"S69Goals" to "أهدافي",
"S70Week" to "أسبوعي الإيماني",
"S77Zenith" to "الاستواء",
"SourceSheet" to "مصدر النص",
```

## الجدول

| route | class | الاسم العربي | الباب | التاب | ليه اتحط هنا |
| --- | --- | --- | --- | --- | --- |
| AdhkarSections | AdhkarSectionsScreen | أبواب الأذكار | dhikr | العبادة | شبكة أبواب الأذكار بشريط تقدّم وكارت «أكمل من حيث توقفت»؛ بديل شاشة القسم القديمة المحجوبة |
| K07Rulings | K07Rulings | الأقوال الفقهية | knowledge | العلم | محرك الأقوال بالمذهب والدليل، والخلاف محسوب من المواقف |
| Quran049 | Quran049 | القاموس | quran | القرآن | بحث في معاني المفردات |
| Quran074 | Quran074 | مسارات التعلّم | quran | القرآن | دروس بمصدرها على مسار المستوى والمادة |
| Quran078 | Quran078 | لغة القرآن | quran | القرآن | تكرار المفردات محسوب من نص المصحف، وأول موضع شاهد |
| Quran082 | Quran082 | ميزان الحسنات | worship | العبادة | أرقام أسبوعية وشهرية من سجلات المستخدم نفسه |
| Quran442 | Quran442 | خطط التدبر | quran | القرآن | أيام الخطة ومقاطعها؛ **ومربوط بالفعل من تصنيف «خطط التدبر» في `QuranBatch5.kt:55` بمسار `Quran442` اللي مش موجود** |
| TextsScreen | TextsScreen | عن النصوص | knowledge | العلم | الشاشة اللي بتقول المستخدم إيه المشحون وإيه اللي مش مشحون. **محتاجة مسار لأن زرار «إيه اللي مشحون؟» في حالة الفراغ بيفتحها**؛ وهي موصولة كوحدة من الرئيسية (`Modules.kt:20`) بس مش كمسار |
| S69Goals | S69Goals | أهدافي | life | اليوم | **شاشة جديدة مكتوبة من الأول**: هدف بعدد وموعد، بيزيد وينقص بضغطة بتتحفظ في `s69_goals`، و«هدف جديد» بحوار بيكتب فعلًا |
| S70Week | S70Week | أسبوعي الإيماني | worship | العبادة | **شاشة جديدة مكتوبة من الأول**: آخر ٧ أيام من `SabhaLog` و`FastLog` وسجل الأذكار و`KhatmaStore`، وهدف أسبوع بيحفظه المستخدم في `s70_` |
| S77Zenith | S77Zenith | الاستواء | worship | العبادة | **شاشة جديدة**: نافذة الاستواء من `Nahy.windows(...)` فوق مواقيت `PrayerEngine`، ومسار الشمس، والصلاة الجاية. مفيش وقت مكتوب في الكود |
| SourceSheet | SourceSheetScreen | مصدر النص | knowledge | العلم | **شاشة جديدة من المواصفة**: الدايرة «؟» على أي نص عنده مصدر أو درجة، بتفتح مصدره واعتماده وإيه اللي مش متحقق. بلا بيانات جديدة |

## اللي كان في القايمة وطلع موصول فعلًا

القايمة اللي وصلتني فيها ٢٣ اسم. **٧ منهم بس مش موصولين.** الباقي بيوصلوا بطرق
مش `Routes.kt`، فمش محتاجين سطر مسار:

| الشاشة | بتتفتح من |
| --- | --- |
| ReviewedMoreScreen | `MainActivity.kt:476` — تبويب «المزيد» نفسه |
| Hadith2Screen | `ui/design/Modules.kt:18` (وحدة الرئيسية) + `ReviewedMoreScreen.kt:188` |
| SearchAllScreen | `ui/design/Modules.kt:19` |
| TextsScreen | `ui/design/Modules.kt:20` |
| LibraryCatsScreen | `library/LibraryFragment.kt:73` |
| SignsScreen | `library/LibraryCatsScreen.kt:137` · `library/BooksListScreen.kt:63` · `library/LibraryHub.kt:353` |
| LicensesScreen | `ReviewedMoreScreen.kt:198` · `ui/misc/MoreFragment.kt:154` · `Adhkar2Screen.kt:131` · `PathsScreen.kt:163` و`184` |
| CrashLogScreen | `ui/misc/SettingsScreen.kt:242` |
| SyncScreen | `ReviewedMoreScreen.kt:201` |
| TourFragment | `ReviewedMoreScreen.kt:200` · `tools/UiPackScreen.kt:58` · `MainActivity.kt:465` |
| WhereFragment | `ui/onboarding/TourFragment.kt:102` |
| SearchFragment | `ui/doors/Doors.kt:87` (شبكة الأبواب) |
| S50Live · B4Adhkar · B4Dua · B4Dialogs | `ui/doors/Wiring.kt` (تسجيل بالاسم عبر Reflection). التلاتة B4 عليهم شارة «قيد البناء» |

## حاجات لقيتها ومحتاجة قرار من برّه المسار

1. **`Quran442` رابط ميت:** `build/quran/QuranBatch5.kt:55` بيسجّل تصنيف «خطط التدبر»
   بمسار `Quran442`، والمسار مش في `Routes.open`. يعني المستخدم بيدوس ويلاقي
   «القسم مش موجود». سطر المسار اللي فوق بيقفل ده.
2. **شاشات مكرّرة بنفس الوظيفة:** `LicensesScreen` (الجديدة، ٣١٧ سطر) جنب
   `LicencesScreen` و`S56Licenses` و`Sys66` · `CrashLogScreen` جنب `S59Live` ·
   `ReviewedMoreScreen` جنب `MoreFragment` · `SearchFragment` جنب `SearchAllScreen`.
   مش وصّلت المكرر، والاختيار قرار منتج.
3. **`AdhkarSectionFragment` محجوب بقرار في الكود:** `ui/doors/Doors.kt:44`
   (`قسم قديم محجوب في هذه النسخة`). سيبته.
4. **`DeepScreen` مش شاشة:** كلاس أساس مجرّد. أبناؤه الـ١٩ (`S61Screen`…`S79Screen`)
   مسجّلين في `Wiring.kt` كمعرض «شاشات 61–79»، مش مسارات.
5. **`K07Rulings` شغّال بمحرك حقيقي بلا بيانات:** بيعرض «مفيش مسائل» لحد ما جدول
   الأقوال الأربعة يتحمّل. الشاشة سليمة، النقص في المحتوى مش في التوصيل.
6. **`TilawaFragment` و`TadabburFragment`** في `Routes.open` ومش في
   `tools/verify/routes-all.txt`، فالدخان مش بيغطيهم. سجّلتهم ومش لمستهم.
