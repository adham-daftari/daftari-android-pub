# بنود من المواصفات مش موجودة في الشجرة

قراءة ستاتيكة على `c4de493`. المصدر: `/memory/knowledge/facts/muslim-app-spec.md` و
`/memory/knowledge/decisions/muslim-app-design-direction.md`.

## الخلاصة قبل الجدول

**المواصفات مش بتطلب ٧٥ شاشة.** اللي طلبته أكتر حاجة **سلوك ومكوّنات**: تذكّر موضع التمرير ·
إشعارات أوقات النهي · الأرقام اللاتينية · الهجري مع الميلادي · منع 3D · منع أسماء الأبراج ·
الخط واللون · الثيمات الاثنا عشر · الوضع الليلي · التابلت · سهولة الاستخدام.
راجعت كل بند منها في الشجرة — **أغلبهم موجود**، والجدول تحت بيورّي الدليل.

**اللي ناقص فعلًا: بندين + قرار واحد.** مش ٧٥، ومش ٥. لو اخترت من اللي مش موجود، دول اللي عندي.

## ١) ورقة مصدر النص (دائرة «!» أو «؟»)

**الاقتباس** (`muslim-app-design-direction.md`، قسم «Source attribution»):
> «book/fatwa text stays verbatim, no links or source lines inside it; a small circle with an
> exclamation/question mark opens where it came from and how it was verified (Dec 10 8:55 PM
> and 10:02 PM)»

**الحالة في الشجرة:** مفيش. اللي موجود شاشات كاملة عن المصادر عمومًا (`library/TextsScreen.kt`
«عن النصوص» · `ui/misc/LicensesScreen.kt` التراخيص · `Sys138` مصادر البيانات المفتوحة).
مفيش حاجة **لنص واحد**: من أين جاء · كيف تم التحقق · الطبعة والمحقق · إيه اللي ما اتحقّقش.

**الشاشة المقترحة:** `SourceSheetScreen` — بتتفتح من دائرة صغيرة جنب أي نص في المكتبة،
وتعرض للنص الواحد: المصدر (كتاب/باب/رقم) · الطبعة/المحقق · حالة الاعتماد · وما لم يُشحَن.
**محتاجة بيانات؟** لأ. الحقول موجودة أصلًا في كل مدخل (`source` · `grade` · `verified`)،
الشاشة بتعرض اللي موجود بدل ما تخترع.

## ٢) هيرو المسجد: صورة حقيقية وخمسة مساجد بتتبدّل

**الاقتباس** (`muslim-app-design-direction.md`، «Other owner rules»):
> «Home screen: a real photo of a great world mosque; five famous mosques rotate and look alive
> (8:39 AM). Don't remove the mosque.»

**الحالة في الشجرة:** المسجد موجود، بس **مرسوم بالكود** مش صورة، ومفيش تبديل:
`ui/design/HomeHero.kt:136` → «مسجد مرسوم بمسارات بأسلوب رسم توضيحي ملوّن». مفيش أي صورة
مسجد في `res/drawable` (الموجود `bg_mosque_shadow.xml` و`traveller_mosques_ic.xml`، رسومات).

**الشاشة المقترحة:** `MosqueHeroScreen` — معاينة المساجد الخمسة واختيار اللي يظهر، والهيرو
بيبدّل بينهم. **محتاجة بيانات؟** أيوه: **٥ صور حقيقية بترخيص**. من غير الصور البند واقف،
ومش هعمله برسمة وأسميه «صورة حقيقية».

## ٣) قرار: مفتاح «الرجوع للشكل القديم»

**الاقتباس** (`muslim-app-spec.md`، «Design system as built (v8)»):
> «a switch back to the old look exists under المزيد»

**الحالة في الشجرة:** **اتشال بقرار مكتوب.** `ui/onboarding/TourFragment.kt:81`:
> «**الوعد اتشال.** «العودة للشكل القديم» كان بيقول إن الشكل القديم متاح، و`newShape`…»

ده **مش شاشة ناقصة**، ده تعارض بين المواصفة والتنفيذ. محتاج قرارك: نرجّعه (وساعتها محتاج
بناء الشكل القديم كامل)، ولا نحدّث المواصفة ونشيل البند؟

## بند المواصفة اللي راجعته وطلع موجود (بالدليل)

| البند | الاقتباس | الدليل في الشجرة |
| --- | --- | --- |
| تذكّر موضع التمرير بعد قفل التطبيق | «every screen remembers scroll position, including after closing the app» | `ui/design/ScrollKeeper.kt:39` بيحفظ في `SharedPreferences` |
| إشعارات أوقات النهي الثلاثة، كل واحد بمفتاح | «the three forbidden prayer times send real phone notifications, each toggleable» | `tools/Screens2.kt:416` (`Nahy.windows`) + `NahyScreen` بمفاتيح `nahyFajr` · `nahyIstiwa` · `nahyAsr` |
| ١٢ ثيم بوضع ليلي | «12 themes each with night mode» | `ui/design/ThemePacks.kt` بيقرا `themes/packs.json` (فاتح وليلي لكل حزمة)، والقايمة بتتعرض في `SettingsScreen.kt:202` و`GalleryScreen.kt:73` |
| الأرقام ٠–٩ لاتينية | «Western digits 0-9 in the app» | `U.digits` + `Prefs.arabicDigits` والافتراضي لاتيني |
| الهجري مع الميلادي | «Hijri months must be shown» | `HijriFragment` · `B2.dateLine` |
| منع 3D | «No 3D» | `ui/design/Depth.kt` ظل مرسوم، `B2.card` بيصفّر الـelevation |
| منع أسماء الأبراج | «No zodiac/horoscope names anywhere» | `AstrolabePrayerPanel` بلا أسماء أبراج |
| التابلت والطي | «tablet/landscape» | `ui/design/Adaptive.kt` + `Sys134` |
| سهولة الاستخدام | «accessibility (large buttons for elderly)» | `Sys49` قارئ الشاشة · `Sys581` الوضع المبسّط · `F09Accessibility` |
| مصادر لكل نص شرعي | «Every sharia text needs source … never invent text or attribution» | `ContentEngine.kt` حارس `visible` بيرمي أي مدخل بلا مصدر أو غير معتمد |

**اللي مش هعمله:** مش هخترع شاشات من «الشكل ناقص». كل بند فوق له سطر مقتبس، واللي مالوش سطر
مش في القايمة.
