# شاشات مكرّرة — تسجيل فقط، مفيش حذف

المسار مش بيحذف. ده سجل بالاسم والملف والسطور، والقرار لك.

| الوظيفة | النسخ | الفرق | المصدر |
| --- | --- | --- | --- |
| التراخيص | `ui/misc/LicensesScreen.kt` (٣١٧ سطر) | الأوسع: جدول مصادر وتراخيص بالتفصيل، وبيوصلك من ٤ أماكن | `ReviewedMoreScreen.kt:198` · `MoreFragment.kt:154` · `Adhkar2Screen.kt:131` · `PathsScreen.kt:163/184` |
| | `tools/Screens2.kt:363` (كلاس `LicencesScreen`، مسجّل كمسار `LicencesScreen` في `Routes.kt`) | النسخة القديمة الموصولة بالمسار | `Routes.kt` · `S54About.kt` · `Sys138.kt` |
| | `blk2/S56Licenses.kt` (مسار `S56Licenses`) | نسخة «شاشات ٤١–٦٠» | `Wiring.kt:38` |
| | `build/sys/Sys138.kt` (مسار `Sys138`) | جدول مصادر البيانات المفتوحة | `Routes.kt` |
| سجل الأعطال | `ui/misc/CrashLogScreen.kt` (١١١ سطر) | بيعرض آخر ما سجّله `CrashGuard` وبيشارك الملف | `SettingsScreen.kt:242` |
| | `blk2/B2Live3.kt:380` (كلاس `S59Live`، مسار `S59Live`) | نسخة «شاشات ٤١–٦٠» لنفس الوظيفة | `Wiring.kt:36` |
| فهرس «المزيد» | `ui/misc/ReviewedMoreScreen.kt` | المعتمد: تبويب «المزيد» نفسه في `MainActivity.kt:476`، والتخطيط من `shots/more.png` | `MainActivity.kt:463/476` |
| | `ui/misc/MoreFragment.kt` (مسار `MoreFragment`) | نسخة أقدم بعنوان «الإعدادات والنسخ الاحتياطي» | `Routes.kt` |
| البحث | `ui/doors/SearchFragment.kt` (١١٧ سطر) | بحث في **أسماء الشاشات والوحدات** من خريطة التموضع | `Doors.kt:87` |
| | `library/SearchAllScreen.kt` (١٠٢ سطر) | بحث في **نص** المصحف والكتب والأذكار | `Modules.kt:19` |
| البحث في الحديث | `library/Hadith2Screen.kt` | اختيار كتاب ثم باب ثم حديث | `Modules.kt:18` |
| | `library/HadithIndexScreen.kt` (مسار `HadithIndexScreen`) | فهرس حديث موصول بالمسار | `Routes.kt` |
| الأذكار | `library/Adhkar2Screen.kt` (مسار `AdhkarFragment`) | الشاشة الحالية | `Routes.kt` |
| | `library/AdhkarSectionsScreen.kt` | شبكة أبواب + «أكمل من حيث توقفت» + شريط تقدّم | وصّلتها في `STREAM_A_ROUTES.md` |
| | `ui/adhkar/AdhkarSectionFragment.kt` | قسم واحد، محجوب بقرار في `Doors.kt:44` | — |

ملاحظة على «البحث»: `SearchFragment` و`SearchAllScreen` **مش تكرار حقيقي**، دول بحثين
على حاجتين مختلفتين (أسماء شاشات مقابل نص محتوى). سجّلتهم للاكتمال بس.
