# v24-final — كل بنود v24 اللي اتقالت، عدا `placement.json`

**الزيب ده بيلغي `v24-wire.zip` و`v25-prayer-tz.zip`.** لو التلاتة هيتطبّقوا، ده الأخير.
**فحص مش بناء.** كل ملف اتقرا واتعدّل واتأكد 1:1 على الشجرة. البناء والاختبارات على جهاز الباني.

## ١) مواقيت الصلاة (الأخطر)
- `data/Prefs.kt` — افتراضي `cityTz` بقى `Africa/Cairo` بدل فاضي. السبب: `zoneOf` كان بيرجع منطقة الجهاز، فأول تشغيل كان بيعرض مواقيت القاهرة بفرق توقيت الجهاز.
- `blk2/pray/P24CalcLog.kt` · `blk2/pray/P15LeaveNow.kt` · `blk2/pray/P05AdhanTrainer.kt` — تلات formatters كانوا بيصبغوا بتوقيت الجهاز مهما كانت المدينة.
- **اختبار:** `PrayerZoneTest`.

## ٢) `SearchAllScreen`
- `library/SearchAll.kt` — `headLine()` بتبني الهيد من المفتاح الطبيعي.
- `library/SearchAllScreen.kt` — المفتاح الخام `bukhari|كتاب الأنبياء|3148|1` ما بقاش يظهر.
- **اختبار:** `SearchHeadLineTest`.

## ٣) النسخة الاحتياطية
- `ui/misc/PrefsDump.kt` (جديد) — تصدير/استيراد **كل** ملفات التفضيلات بالاكتشاف، بأنواع القيم، والمفتاح اللي مش في النسخة ما بيتمسحش. `daftari_sync_auth` مستثنى (توكنات دخول).
- `ui/misc/BackupZip.kt` (جديد) — زيب واحد: `backup.json` + `review.db` + `tasmee/`. قاعدة المراجعة بتتحط في طابور وبتتنقل في الإقلاع الجاي.
- `ui/misc/MoreFragment.kt` — التصدير بقى `.zip`، والاستيراد بيفك الزيب (وبيفضل يقبل JSON قديم).
- `ui/misc/BackupImport.kt` — بلوك `prefs_all` بيتطبّق بعد نجاح الدمج، والعدد بيظهر في التقرير.
- `DaftariApp.kt` — `applyPendingReviewDb` قبل أي حاجة تفتح قاعدة المراجعة.
- **اختبارات:** `PrefsDumpTest` · `BackupZipTest`.

## ٤) `q35_names`
- `build/quran/QuranBatch3.kt` — أول فتحة بتعبّي الأسماء الـ١١٤ من `QuranDb.SURA_NAMES` بدل ما تطلب من المستخدم يكتبهم.

## ٥) حذف `S52Backup`
- الملف متشال من الشجرة. **شيله انت كمان** — مذكور في `DELETE-THESE.txt`.

## ٦) `M.money()` والأرقام السالبة
- `build/money/MoneyKit.kt` · `blk2/B2Live.kt` · `build/blk4/B4Wired.kt` · `build/quran/QuranKit.kt` — المبلغ معزول LTR بـ`U.isolate` فالإشارة السالبة ما بتتقفّاش آخر الرقم.

## ٧) `S58Coverage` و`S55Sources` بيقروا البيانات
- الأرقام (السور، الأجزاء، الصفحات) بقت من `QuranDb.SURA_NAMES` و`PageMap.starts(ctx)` بدل `"604 من 604"` مكتوبة.

## ٨) `sabhaTotal` الميّت
- اتشال من `Prefs.kt` و`SabhaFragment.kt` و`SyncPolicy.kt` و`LocalMapping.kt`. مكانش بيتقري في أي مكان.

## ٩) وثيقة المزامنة
- `sync/SyncPolicy.kt` (`toDocument`) و`docs/02-what-syncs.md` — الوعد باختبار بيفشل البيلد **مكانش موجود**؛ اتصحّح، واتضاف سطر إن `review.db` و`tasmee/` و١٩ ملف تفضيلات بره الجدول.

## ١٠) الباتش القديم (كله جوه الزيب ده)
P17 قلب الهاتف · P12/P10/F26 منبّهات · P15 دقايق · اللغة · الأكواد اللاتينية · الأرقام الهندية.
اختباراتهم: `FlipSilenceStepTest` · `AdhanFlipWatchTest` · `ToolsSchedulerRemindersTest` · `LeaveMathTest` · `PrayerLabelsTest`.

## اللي مش في الزيب
- **`placement.json` (٢٢٦ مدخل):** مستني الملف نفسه كمرفق. مش هكتبه ومش هدمج نسختي الـ٢١٤.
- **إصلاح `narration` في الأذكار:** مش متعمول، محتاج أعرف العيب المحدد.

## ١١) `narration` في الأذكار
- `library/Adhkar2Screen.kt` — البحث على `displayText` مش `text`. التلاتة `hisn-238/242/266` متنهم فاضي بقصد والحكاية في `context`، فكانوا ما بيتلاقوش.
- `ui/adhkar/AdhkarStore.kt` — `noteOf` بقى بيعرض `displayNote` (كان بيتقرا وما بيتعرضش)، وهو اللي بيفرّق بين «حكاية» و«ذكر يُتلى».
- **ما اتعملش:** شيل عدّاد التسبيح وزرار «تم» من التلاتة — فرع UI في `AdhkarSectionFragment` وبيحتاج موافقة المستخدم.

## ١٢) `placement.json` — ٢٢٦
- `app/src/main/assets/design/placement.json` — استبدال كامل. التحقق: `226 10` · `missing []` · `baddoor []` · `dup []` · `HEAD − الجديد = 0`.

## ١٣) `versionCode` ٩٥ · `versionName` 3.65.0

## ١٤) زوج الإحداثيات في RTL
- `blk2/pray/P24CalcLog.kt` و`prayer/LocationScreen.kt` — «خط العرض X · خط الطول Y» بدل الزوج المقلوب.

## ١٥) v24.1 — النسخة الاحتياطية بعد المراجعة (ثلاث مشاكل خطرة اتقفلت)
- **`BackupZip.applyPendingReviewDb`:** كان بيمسح `review.db` السليمة **قبل** ما يتأكد من الجديدة. بقى: هيدر `SQLite format 3` → `PRAGMA quick_check` → نسخ لـ`.new` → الاحتفاظ بالقديمة `.bak` → rename ذري. **وما بيمسحش الحالية غير بعد ما الجديدة تثبت.**
- **`BackupZip.write`:** كان بيلقط `Throwable` ويرجّع «نجح». بقى بيرمي `ZipFailed` برسالة عربية، والعدد النهائي بيتقارن بالمطلوب.
- **`manifest.json` جديد:** حجم + SHA-256 لكل مدخل. **القراءة بترفض الزيب كله** لو أي مدخل مختلف، وما بتكتبش حاجة قبل التحقق.
- **`tasmee/`:** كل تسجيل بيتكتب في `.part` وبعدين rename، فما بيتمسحش وهو بيتقرأ.
- **`PrefsDump`:** فلتر `SyncPolicy.mayLeaveDevice` — الموقع والإحداثيات واسم المدينة و`pdfUri` ومسارات الأصوات `snd_*` والتوكنات **ما بيتصدّروش**. والعدد الممنوع بيتكتب في الملف (`prefs_withheld`) وفي الشاشة.
- **الاستيراد بقى «يملأ الغايب بس»:** المفتاح الموجود على الجهاز ما بيتغيّرش حتى لو النسخة أقدم. التقرير بيفرّق: «إعدادات مستعادة: N · موجود عندك وسيبناه: M».
- **الشاشة:** رسالة صريحة في دايلوج النسخ إن الموقع والأصوات مش جوه النسخة.
- **الاختبارات اتعادت:** زيب تالف · بصمة مدخل غلط · قاعدة بايتين · قاعدة سليمة + `.bak` · مساحة خلصت · فلتر NEVER · الاستيراد بيملأ الغايب بس.
