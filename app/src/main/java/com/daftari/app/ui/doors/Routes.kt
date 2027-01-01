package com.daftari.app.ui.doors

import androidx.fragment.app.Fragment

/**
 * جدول المسارات (v8): معرّف الشاشة -> الشاشة نفسها. الأسماء العربية هنا هي اللي تظهر في الأبواب.
 */
object Routes {
    val labels: Map<String, String> = mapOf(
        "ProfileScreen" to "الملف الشخصي",
        "PrayerFragment" to "المواقيت والأذان",
        "PrayerPlusFragment" to "تذكيرات الصلاة والإقامة",
        "AdhanSettingsFragment" to "أصوات التنبيه",
        "QiblaFragment" to "القبلة",
        "WhatNowScreen" to "ماذا أفعل الآن",
        "RakatScreen" to "عدّاد الركعات",
        "KhushuScreen" to "وضع الخشوع",
        "NahyScreen" to "أوقات النهي",
        "CoverageScreen" to "لوحة التغطية",
        "CorrectionsScreen" to "سجل التصحيحات",
        "UiPackScreen" to "حزم الواجهة",
        "MihrabScreen" to "المحراب",
        "ColorStudioScreen" to "استوديو الألوان",
        "IllustrationsScreen" to "مكتبة الرسوم",
        "TypographyScreen" to "الطباعة",
        "MosquesScreen" to "أقرب المساجد",
        "FastScreen" to "صيام التطوع",
        "QuranFragment" to "المصحف والتلاوة",
        "MushafFragment" to "صفحات المصحف",
        "PdfMushafFragment" to "مصحف من ملف PDF",
        "SuraReaderFragment" to "قراءة سورة",
        "PlayerFragment" to "مشغل التلاوة",
        "HifzFragment" to "الحفظ والمراجعة",
        "TasmeeScreen" to "تسميع يدوي",
        "TasmeeVoiceScreen" to "سمّع بالصوت",
        "F01KidsMode" to "وضع الأطفال",
        "PathsScreen" to "المسارات",
        "KhatmaFragment" to "خطة الختمة",
        "KhatmaLockFragment" to "ختمة عند فتح القفل",
        "CourseFragment" to "دورة التجويد",
        "LibraryFragment" to "المكتبة",
        "LibScreenFragment" to "المكتبة (شاشة)",
        "QuizScreen" to "الاختبارات",
        "CardsScreen" to "بطاقات المتون",
        "KhatmaScreen" to "تعليم الختمة",
        "HistoryFragment" to "دفتر الأيام",
        "AdhkarFragment" to "الأذكار",
        "TadabburFragment" to "القرآن تدبر وعمل",
        "SabhaFragment" to "السبحة",
        "JournalScreen" to "مفكرة الدعاء والملاحظات",
        "GreetScreen" to "بطاقات تهنئة",
        "HijriFragment" to "التقويم الهجري",
        "RamadanFragment" to "رمضان",
        "TravelerScreen" to "وضع المسافر",
        "ZakatFragment" to "الزكاة",
        "InheritScreen" to "حاسبة المواريث",
        "LedgerScreen" to "دفتر الصدقات والديون",
        "FamilyScreen" to "الأسرة والنجوم",
        "TasksFragment" to "المهام",
        "DayFragment" to "دفتر اليوم",
        "WeeklyScreen" to "التقرير الأسبوعي",
        "S69Goals" to "أهدافي",
        "S70Week" to "أسبوعي الإيماني",
        "S77Zenith" to "الاستواء",
        "MoreFragment" to "الإعدادات والنسخ الاحتياطي",
        "SettingsGridScreen" to "الإعدادات",
        // ٣١ ديسمبر ٢٠٢٦ — تشخيص خطوط، debug فقط: الحكم على الخط لازم يكون من الجهاز.
        "FontDiag22" to "تشخيص الخطوط 22sp",
        "FontDiagSmall" to "تشخيص الخطوط 10.5sp",
        "ToolsSettingsScreen" to "إعدادات الأدوات",
        "LicencesScreen" to "تراخيص المصادر",
        "ReviewersScreen" to "سجل المراجعين",
        "PrivacyScreen" to "الخصوصية وسجل الأذان",
        "ChangelogScreen" to "ما الجديد",
        "GalleryScreen" to "معرض المكوّنات",
        "AdminFragment" to "لوحة الإدارة",
        "QrScreen" to "رمز QR",
        "TrimScreen" to "قص نغمة الأذان",
        "PodcastsFragment" to "البودكاست",
        "PlaceholderFragment" to "شاشة قيد الإنشاء",
        "ToolsHub" to "أدواتي",
        "Lib:hub" to "المكتبة",
        "Lib:hd_secs" to "أقسام الحديث",
        "Lib:hd_sec" to "قسم حديث",
        "Lib:hd_one" to "حديث",
        "Lib:wb_list" to "كتب مختارة",
        "Lib:wb_book" to "كتاب",
        "Lib:wb_sec" to "فصل",
        "Lib:adab" to "الأدب",
        "Lib:adab_ch" to "باب الأدب",
        "Lib:usul" to "الأصول الثلاثة",
        "Lib:qawaid" to "القواعد الأربع",
        "Lib:bookmarks" to "العلامات",
        "Lib:exercises" to "تمارين",
        "Lib:habits" to "العادات",
        "Lib:health_hub" to "الصحة والسكينة",
        "Lib:health_cat" to "باب الصحة",
        "Lib:mu_list" to "التفسير الميسر",
        "Lib:mu_sura" to "تفسير سورة",
        "Lib:tafsir_list" to "تفسير ابن كثير",
        "Lib:tafsir_sura" to "تفسير سورة (ابن كثير)",
        "Lib:qisas_list" to "قصص الأنبياء",
        "Lib:qisas_sec" to "فصل قصص",
        "Lib:ruqya" to "الرقية",
        "AyahTopic:28" to "آيات العذاب",
        "Lib:routine" to "روتين ثابت",
        "Lib:taj_legend" to "مفتاح التجويد",
        "Lib:user_entry" to "إدخالاتي",
        "CardsQuizScreen" to "اختبار من البطاقات",
        "MoslayHomeFragment" to "شاشة اليوم",
        "S41Live" to "الإشارات والآيات",
        "S42Live" to "الحديث",
        "S43Live" to "الدروس",
        "S44Live" to "مساراتي",
        "S45Live" to "الممارسة",
        "S46Live" to "المجتمع",
        "S47Live" to "البودكاست",
        "S48Live" to "المهام والأوراد",
        "S51Live" to "إعدادات السبحة",
        "S53Privacy" to "الخصوصية",
        "S54About" to "عن دفتري",
        "S55Sources" to "المصادر",
        "S56Licenses" to "التراخيص",
        "S57Live" to "التصحيحات",
        "S58Live" to "التغطية",
        "S59Live" to "سجل الأعطال",
        "S60Live" to "الأدمن",
        "F03ChildLib" to "مكتبة الطفل والناشئة",
        "F04TarbiyaLib" to "مكتبة التربية الإسلامية",
        "F05FamilyLib" to "مكتبة الأسرة والتربية",
        "F06Marriage" to "دليل الزواج والأسرة",
        "F07Parenting" to "دليل تربية الأبناء",
        "F09Accessibility" to "سهولة الاستخدام",
        "F11HomeMusalla" to "مصلّى البيت",
        "F12Council" to "مجلس الأسرة",
        "F13WeeklyAkhlaq" to "خُلق الأسبوع للأسرة",
        "F15Holiday" to "برنامج الإجازة",
        "F19Rights" to "الحقوق والواجبات",
        "F20AgePaths" to "مسارات الأعمار",
        "F21Questions" to "أسئلة أطفالي الكبيرة",
        "F22Table" to "مائدة الحديث",
        "F23Neighbors" to "دفتر الجيران",
        "F24Charter" to "ميثاق الأسرة",
        "F25MemoryBox" to "صندوق الذكريات",
        "F26Scheduled" to "رسائل بموعد",
        "F27Gifts" to "سجل الهدايا",
        "P03Profile" to "الملف الشخصي",
        "P04Steps" to "خطواتي إلى المسجد",
        "P05AdhanTrainer" to "مدرّس الأذان والإقامة",
        "P06Imama" to "مدرّب الإمامة والاقتداء",
        "P07TenNights" to "ليالي العشر الوترية",
        "P08Wudu" to "مدرّب الطهارة",
        "P09Volunteer" to "منسّق التطوع في المسجد",
        "P10Fitra" to "سنن الفطرة والسواك",
        "P12Medication" to "مذكّر الدواء مع الصيام",
        "P14Friday" to "دفتر الجمعة",
        "P15LeaveNow" to "اخرج الآن",
        "P16Istikhara" to "دفتر الاستخارة والاستشارة",
        "P17FlipSilence" to "قلب الهاتف يسكت الأذان",
        "P18Khutba" to "خطبك",
        "P19MosqueSilence" to "الصمت في المسجد",
        "P22Qada" to "الصلوات الفائتة",
        "P24CalcLog" to "سجل القرار الحسابي",
        "P25ClockDrift" to "مصحح انحراف الساعة",
        "S100SvgText" to "الخط على مسار",
        "S145Notification" to "إشعارات بإطار هندسي",
        "S146Modern" to "لمسات أندرويد الحديثة",
        "S149Assets" to "مدقق الأصول",
        "S151Stability" to "وضع الثبات",
        "S152Eink" to "وضع الحبر الإلكتروني",
        "S153Sun" to "وضع الشمس",
        "S154Car" to "وضع السيارة",
        "S155Vault" to "سجل الوثائق",
        "S98Sky" to "سماء اليوم",
        "B4CalcLive" to "الحاسبة",
        "B4FamilyLive" to "الأسرة",
        "B4HijriLive" to "التقويم الهجري",
        "B4InheritLive" to "المواريث",
        "B4LocationLive" to "الموقع",
        "B4NotifLive" to "الإشعارات",
        "B4SabhaLive" to "السبحة",
        "B4SuraIndexLive" to "فهرس السور",
        "B4SuraReaderLive" to "قارئ السورة",
        "B4TimersLive" to "المؤقتات",
        "B4ToolsHubLive" to "لوحة الأدوات",
        "B4ToolsSettingsLive" to "إعدادات الأدوات",
        "B4ZakatLive" to "حاسبة الزكاة",
        "F28Kinship" to "حاسبة النسب",
        "HadithIndexScreen" to "فهرس الأبواب والموضوعات",
        "K28Khutab" to "مكتبة الخطب والمواعظ",
        "CitationScreen" to "مولّد الإحالة",
        "K12AgeFit" to "مناسبة العمر",
        "K17Fatwa" to "مكتبة الفتاوى",
        "K20Seerah" to "مكتبة السيرة",
        "K22Companions" to "قصص الصحابة",
        "K26Research" to "الأبحاث والدراسات",
        "K29Articles" to "المقالات العلمية",
        "K32References" to "المراجع والقواميس",
        "K34History" to "التاريخ والحضارة",
        "K35Culture" to "الثقافة والعلوم",
        "K41Epub" to "قارئ EPUB",
        "K46Progress" to "مزامنة التقدم",
        "K50Scholars" to "موسوعة العلماء",
        "Sys28" to "عرض القوائم",
        "Sys54" to "تقليل الحركة",
        "Sys103" to "دفء القراءة",
        "Sys136" to "ميزان الشاشة",
        "Sys30" to "اتجاهات العرض",
        "Sys34" to "نص الإشعار",
        "Sys52" to "التنقل بلوحة المفاتيح",
        "Sys99" to "زر «الآن»",
        "Sys43" to "الجودة والتنزيل",
        "Sys65" to "الرجوع عن تحديث",
        "Sys91" to "بوابة النطاق",
        "Sys92" to "الجدول البصري",
        "Sys95" to "ميزانية البطارية",
        "Sys97" to "حزمة «نور»",
        "Sys104" to "إصدار «لايت»",
        "Sys137" to "عهد المجانية",
        "Sys139" to "وضع الضيف",
        "Sys143" to "استقبال المشاركة",
        "Sys144" to "الاستيراد",
        "Sys147" to "أوضاع التنبيه",
        "Quran27" to "تقسيم الورد",
        "Quran01" to "تخطيطات الرئيسية",
        "Quran26" to "سجل السجدات",
        "Quran06" to "المصطلحات",
        "Quran12" to "تصدير واستيراد البطاقات",
        "Quran24" to "خريطة معاني الصفحات",
        "Quran25" to "شريط التشكيل",
        "Quran28" to "ساحة المخارج",
        "Quran29" to "الرسم العثماني والإملائي",
        "Quran35" to "ترتيب السور",
        "Quran37" to "تدريب النحو",
        "Quran39" to "مرآة المخارج",
        // باب المال: الشاشات دي كانت مكتوبة وغير موصولة — دلوقتي ليها مسار من جدول المسارات.
        "Money04" to "أهداف الادخار والمصروفات والمشتريات",
        "Money09" to "موسوعة المعاملات المالية (15 بابًا)",
        "Money13" to "دفتر النقوط والهدايا",
        "Money14" to "الجمعية الأسرية",
        "Money15" to "جرد عروض التجارة للزكاة",
        "Money16" to "قوائم تحقق العقود",
        "Money17" to "هيكلة التمويل ومحاكاة السداد",
        "Money18" to "حاسبة المضاربة والشراكة",
        "Money21" to "دفتر الالتزامات الشهرية",
        "Money22" to "ماسح الباركود المحلي",
        "Money23" to "مخطط الأضحية والعقيقة",
        "Money26" to "رعاية الوالدين",
        "Money27" to "دفتر الكفالة الدورية",
        "Money28" to "دفتر الأمانات",
        "Money29" to "صندوق النفقات الموسمية",
        "Money30" to "حارس الاشتراكات",
        // الحزمة ٦: الشاشات التلاتة اللي كانت ناقصة وجود (مركز التنزيلات، النماذج، التعزية)
        "DownloadsCenter" to "مركز التنزيلات",
        "DocsLibrary" to "مكتبة النماذج والوثائق",
        "CondolenceScreen" to "التعزية وعيادة المريض",
        "PrayTracker" to "تتبّع الصلوات",
        "PraySchedule" to "صلاتي مع الدراسة والعمل",
        "PrayHabits" to "عادة مربوطة بصلاة",
        "PrayWomenMode" to "السجل",
        "PrayIllnessMode" to "وضع المرض والعذر",
        "PrayRakatSmart" to "عدّاد الركعات الذكي",
        "PrayDeafAccess" to "إتاحة للصم",
        "PrayRhythm" to "إنتاجية على إيقاع الصلاة",
        "PrayDawn" to "مرصد الفجر والشفق",
        "PrayDawnLog" to "دفتر رصد الفجر",
        "PrayFajrMission" to "منبّه الفجر بمهمة",
        "PrayRulings" to "أحكام الصلاة",
        "PrayFiqhEasy" to "الفقه الميسّر",
        "PrayFiqhBab" to "أبواب الفقه",
        "PrayWomenFiqh" to "فقه المرأة والأقليات",
        "PrayNewMuslim" to "دليل المسلم الجديد",
        "PraySeerah" to "حلقة اليوم",
        "PrayTopics" to "الشبكة الموضوعية",
        "DhikrTibb" to "الطب النبوي والرقية",
        "Quran23" to "المنظومة",
        "Quran30" to "دورات الحافظ",
        "Quran31" to "خزانة المنظومات",
        "Quran32" to "إذاعتي",
        "Quran34" to "ميزانية الحفظ",
        "QItm0014" to "الإتاحة",
        "QItm0030" to "علوم الآية",
        "QItm0049" to "القاموس",
        "QItm0462" to "مواضع الأسماء",
        "QItm0074" to "مسارات الفنون",
        "QItm0442" to "خطط التدبر",
        "QItm0082" to "رسالة اليوم",
        "QItm0515" to "مقدار الصاع",
        "QItm0078" to "النحو والصرف",
        "QItm0032" to "التسميع الذاتي",
        "QItm0035" to "علوم القرآن",
        "QItm0036" to "فضل السور والآيات",
        "Sys06" to "مجموعة الأيقونات",
        "Sys13" to "مؤشرات التقدم",
        "Sys31" to "درجة الحركة والمؤثرات",
        "Sys33" to "فترة الهدوء والأقسام",
        "Sys37" to "النسخ الاحتياطي",
        "Sys44" to "سلامة الملفات",
        "Sys64" to "سجل التحديثات",
        "Sys84" to "التخصيص والإصدارات",
        "Sys86" to "دليل المستخدم",
        "PrayFidya" to "الفدية والكفارات والنذور",
        "PrayEid" to "الأعياد وزكاة الفطر",
        "PrayWater" to "اقتصاد الماء في الوضوء",
        "PraySky" to "الخلفية الحيّة",
        "PrayLetters" to "قوالب خطابات",
        "PrayCaution" to "مبدأ الحذر",
        "PrayMaterials" to "المخطط الموحّد للمواد",
        "PrayVerifyGate" to "بوابة الاعتماد",
        "PrayFast" to "صيام اليوم",
        "PrayScreenFast" to "صيام الشاشة",
        "PrayEclipse" to "صلاة الكسوف",
        "Sys49" to "قارئ الشاشة",
        "Sys55" to "اللغة والاتجاه",
        "Sys66" to "مصادر النصوص",
        "Sys68" to "الأصل والشرح",
        "Sys76" to "العمل دون إنترنت",
        "Sys78" to "أخطاء الشبكة والملفات",
        "Itm113" to "سياسة الصوتيات",
        "Itm117" to "تراخيص الصوتيات",
        "Itm243" to "حالة المواد",
        "Itm351" to "لغات الواجهة",
        "Quran02" to "مكتبة القرآن وعلومه",
        "Quran03" to "الاقتباسات",
        "Quran04" to "دفتر الأسرة",
        "Quran05" to "مؤقت التركيز",
        "Quran10" to "تصنيف البطاقات",
        "Quran13" to "الاختبارات (10 أنواع)",
        "Quran14" to "خصائص الاختبار",
        "Quran15" to "مواعيد الدروس",
        "Quran16" to "الإنجازات",
        "Quran21" to "المفضلة",
        "QItm0115" to "البث من المصادر",
        "QItm0435" to "وضع الصدى",
        "QItm0042" to "قصص الأنبياء وقصص القرآن",
        "QItm0084" to "أهداف طويلة المدى",
        "QItm0401" to "مسار طالب العلم",
        "QItm0433" to "مستويات التعلّم",
        "QItm0436" to "تشغيل وصمت",
        "QItm0437" to "ضبط التكرار",
        "QItm0441" to "جلسة اليوم",
        "QItm0444" to "ألوان التجويد البديلة",
        "QItm0446" to "قارئ الشاشة للقرآن",
        "QItm0449" to "التظليل والملاحظات",
        "QItm0456" to "كلماتي الجديدة",
        "QItm0461" to "إحصاءات القرآن واللغة",
        "QItm0466" to "ألغاز القرآن",
        "QItm0482" to "محرر توقيت الآيات",
        "QItm0488" to "الحفظ البصري للمواضع",
        "QItm0489" to "تدريب ذاكرة الصفحة",
        "QItm0519" to "صندوق الأمانة",
        "QItm0521" to "قفل الورثة",
        "QItm0531" to "جداول برايل للقرآن",
        "QItm0532" to "التنقل الصوتي",
        "QItm0580" to "الأحدث والمثبّت",
        "PrayNfcTag" to "وسم السجادة",
        "PrayKids" to "مكتبة الأطفال",
        "PrayLevels" to "مستويات الظهور",
        "Sys56" to "تشفير البيانات الحساسة",
        "Sys88" to "الأخطاء المتبقية",
        "Sys94" to "حواف المواقيت",
        "Sys96" to "قائمة المواد والتهديدات",
        "Sys101" to "قشور الأبواب",
        "Sys112" to "بلا شبكة مطلق",
        "Sys124" to "انتقال بعنصر مشترك",
        "Sys131" to "الكشيدة والتشكيل",
        "Sys135" to "البلد والجهة والقبلة",
        "Sys138" to "مصادر البيانات المفتوحة",
        "DhikrLibrary" to "مكتبتي",
        "DhikrNotifTypes" to "أنواع الإشعارات",
        "DhikrTravel" to "مركز السفر",
        "DhikrQrPlaces" to "ملصقات البيت",
        "DhikrNightMushaf" to "مصحف القيام",
        "DhikrHiddenSabha" to "السبحة الخفية",
        "DhikrLovedOnes" to "مواقيت الأحبّة",
        "DhikrDuaRoster" to "دفتر الدعاء بظهر الغيب",
        "AdhanGuardScreen" to "حراسة الأذان",
        "PrayMosqueIqama" to "مواقيت جماعة مسجدي",
        "DhikrOccasions" to "مناسباتي الهجرية",
        "DhikrBreathing" to "تنفّس بإيقاع الذكر",
        "HomeWidgetsScreen" to "وحدات الرئيسية",
        "DhikrItikaf" to "العشر الأواخر",
        "DhikrModuleCard" to "بطاقة الوحدة",
        "DhikrCircle" to "حلقة الذكر",
        "DhikrBle" to "عدّاد BLE",
        "Itm73" to "التعلّم والاختبارات",
        "DhikrMorningSession" to "جلسة الصباح",
        "Itm79" to "البرنامج اليومي",
        "Itm203" to "الطباعة والتصدير",
        "Itm233" to "المجتمع بلا حسابات",
        "Itm255" to "التوثيق المعماري والإصدارات",
        "Itm263" to "ترخيص المحتوى",
        "Itm335" to "الخلوة",
        "Itm339" to "تتبع النية",
        "Itm387" to "المراجعة المتباعدة",
        "Sys08" to "بطاقات ثلاثية الأبعاد",
        "Sys24" to "نوع الخط",
        "Sys25" to "شكل البطاقات",
        "Sys26" to "ترتيب الرئيسية",
        "Sys27" to "الاختصارات",
        "Sys29" to "المسافات",
        "Sys32" to "لوحة الوحدات",
        "Sys32Preview" to "شبكة الرئيسية (معاينة)",
        "Sys102" to "تخطيطات الرئيسية",
        "Sys120" to "البطارية والذاكرة",
        "Sys134" to "الشاشات القابلة للطي",
        "Sys142" to "إقلاع أسرع",
        "QItm0171" to "حلقة التحفيظ",
        "QItm0173" to "تحضير الدرس",
        "QItm0177" to "مؤقت الخطبة",
        "QItm0272" to "علوم القرآن المتقدمة",
        "QItm0280" to "بحث الحديث",
        "QItm0309" to "اللغة العربية",
        "QItm0324" to "مسابقة عائلية",
        "QItm0332" to "دروسي",
        "QItm0337" to "مكتبتي الصوتية",
        "QItm0388" to "الطريقة الكلاسيكية",
        "QItm0397" to "متشابهات القرآن",
        "QItm0398" to "دفتر التدبر",
        "Sys04" to "خلفيات العمارة",
        "Sys11" to "تصميم الأقسام",
        "Itm111" to "دليل البناء والمحتوى",
        "Itm158" to "مدير الصوتيات",
        "Itm345" to "حزم المحتوى المرقّمة",
        "Itm615" to "حالات الشاشات",
        "Itm625" to "حزمة · تبديل · ما الجديد",
        "Itm0197" to "وضع السيارة",
        "Itm081" to "الإملاء الصوتي",
        "Itm105" to "الأخطاء بلطف",
        "Itm107" to "الخصوصية والشبكة",
        "Itm145" to "بنك الأسئلة الشرعية",
        "Itm182" to "بنية السور والروابط",
        "Itm453" to "المعاجم والنقر على الكلمة",
        "Itm465" to "صالة الألعاب",
        "Itm467" to "إعدادات الألعاب",
        "Itm472" to "القصص",
        "Itm490" to "الحفظ: المستويات والضعيف",
        "Itm520" to "سجل الحقوق والأمانات",
        "Itm524" to "تصدير كل شيء",
        "Itm529" to "الإتاحة وبرايل",
        "Itm547" to "حزم المحتوى الموقّعة",
        "Itm566" to "التقسيم والأبواب",
        "Itm577" to "الشريط العلوي",
        "Itm598" to "الحركة والانتقالات",
        "Itm605" to "حزمة الواجهة",
        "Itm617" to "نظام التصميم",
        "Itm75" to "المسابقات الثقافية",
        "Quran44A11y" to "قراءة بقارئ الشاشة",
        "Quran44Marks" to "تظليل وملاحظات ومجموعات",
        "Quran45Words" to "كلماتي الجديدة",
        "MushafatCards" to "المصاحف",
        "Quran46Dash" to "لوحات القرآن",
        "Quran46Games" to "ألغاز من مفردات القرآن",
        "Quran46Stat" to "إحصاءات القرآن",
        "Quran48Mem" to "ذاكرة الصفحة",
        "Quran48Timing" to "محرر توقيت التلاوة",
        "Quran48Vis" to "مواضع الصفحات",
        "Quran51Kaffara" to "قيم الكفارات",
        "Quran51Trust" to "صندوق الأمانة",
        "Quran52Heirs" to "قفل الورثة",
        "Quran53Braille" to "جداول برايل العربي",
        "Quran53Voice" to "تنقل صوتي بالإيماءات",
        "Quran58Resume" to "تابع من حيث توقفت",
        "Quran446" to "قارئ الشاشة للقرآن",
        // ٢٦ ديسمبر ٢٠٢٦ — كان اسمه «قارئ الشاشة للقرآن» زي تلات شاشات تانية،
        // والعنوان الحقيقي على الشاشة «التظليل والملاحظات».
        "Quran449" to "التظليل والملاحظات",
        // ٢٦ ديسمبر ٢٠٢٦ — العنوان الحقيقي على الشاشة «كلماتي الجديدة».
        "Quran456" to "كلماتي الجديدة",
        // ٢٦ ديسمبر ٢٠٢٦ — العنوان الحقيقي على الشاشة «ألغاز القرآن».
        "Quran466" to "ألغاز القرآن",
        "Quran461" to "إحصاءات القرآن واللغة",
        "Quran462" to "إحصاءات القرآن واللغة",
        "Quran482" to "إحصاءات القرآن واللغة",
        "Quran488" to "إحصاءات القرآن واللغة",
        "Quran489" to "تدريب ذاكرة الصفحة",
        "Quran515" to "تدريب ذاكرة الصفحة",
        "Quran519" to "تدريب ذاكرة الصفحة",
        "Quran521" to "تدريب ذاكرة الصفحة",
        "Quran531" to "جداول برايل للقرآن",
        "Quran532" to "جداول برايل للقرآن",
        "Quran580" to "جداول برايل للقرآن",
        "Itm0044" to "التاريخ الإسلامي",
        "Itm0061" to "الأضحية والعقيقة",
        "Itm0068" to "محاسبة شخصية",
        "Itm0087" to "المكوّنات وأرقام E",
        "Itm0090" to "أرقام الطوارئ والإسعاف",
        "Itm0175" to "منشئ الخطبة",
        "Itm0180" to "خريطة القراءة",
        "Itm0186" to "حالة القمر والهلال",
        "Itm0188" to "خريطة السماء",
        "Itm0206" to "حصاد العام",
        "Itm0208" to "الحديقة الإيمانية",
        "Itm0209" to "الحديقة الهندسية",
        "Itm0216" to "مسودة الوصية",
        "Itm0217" to "خطة سداد الديون",
        "Itm0230" to "استوديو الخط",
        "Itm0232" to "مولّد الأنماط",
        "Itm0238" to "مصليات المطارات",
        "Itm0247" to "نص المتجر والسياسات",
        "Itm0249" to "الاستدامة والمساهمة",
        "Itm0251" to "دليل المساهمة",
        "Itm0279" to "أحاديث ضعيفة مشهورة",
        "Itm0283" to "أركان الإيمان",
        "Sys284" to "ردود الشبهات",
        "Sys301" to "أخلاق المسلم",
        "Sys317" to "الأسئلة والأجوبة",
        "Sys318" to "المرجع السريع",
        "Sys320" to "الرد على الإلحاد",
        "Sys334" to "حاسبة الوقت",
        "Sys350" to "مزامنة بلا خادم",
        "Sys354" to "خطوط إضافية",
        "Sys395" to "سلاسل الأيام الرحيمة",
        "Sys426" to "مدرسة القراءة",
        "Sys427" to "مسار الحروف",
        "Sys428" to "دروس الحروف",
        "Sys429" to "اختبار المستوى",
        "Sys438" to "ربط بجدول السبق",
        "Sys439" to "جلسة التدبر",
        "Sys455" to "البحث بالجذر",
        "Sys460" to "بحث الرواة",
        "Sys473" to "حقائب المناسبات",
        "Sys476" to "قالب الحقيبة",
        "Sys481" to "محرر التوقيت",
        "Sys484" to "ملفات التوقيت",
        "Sys487" to "أعد الكلمة",
        "Sys493" to "قلب الصفحات",
        "Sys501" to "طريقة النظر",
        "Sys505" to "تصدير السجل",
        "Sys506" to "رادار الكسوف",
        "Sys517" to "توزيع الزكاة",
        "Sys528" to "حلقة القرب",
        "Sys536" to "مرساة العادات",
        "Sys541" to "الاقتصاد في الماء",
        "Sys543" to "حمية الشاشة",
        "Sys545" to "نظام الإضافات",
        "Sys546" to "واجهة الإضافات",
        "Sys552" to "التشخيص المحلي",
        "Sys581" to "الوضع المبسّط",
        "Sys588" to "الاختصارات الأربعة",
        "Sys620" to "قبل وبعد",
    )

    // مسار A · أسماء الشاشات السبعة (بتستخدمها شاشات الفهرسة والعنوان).
    private val streamALabels = mapOf(
        "AdhkarSections" to "أبواب الأذكار",
        "K07Rulings" to "الأقوال الفقهية",
        "Quran049" to "القاموس",
        "Quran074" to "مسارات المستويات",
        "Quran078" to "لغة القرآن",
        "Quran082" to "ميزان الحسنات",
        "Quran442" to "خطط التدبر")

    fun label(id: String) = labels[id] ?: streamALabels[id] ?: id

    fun open(id: String): Fragment? = try {
        // ٢٠٢٦/١٢/٢٠ — **كل** فروع البادئة لازم تكون سلسلة واحدة تنتهي بـ `else when`:
        // `open` جسمها تعبير، فقيمة آخر تعبير هي اللي بترجع. أول ما `if (Books:)` كانت
        // statement مستقل، نتيجتها كانت بتترمي والـ `when` اللي بعدها بترجّع null،
        // فالمسار يفتح «مش لاقيين القسم ده» — حصل فعلًا مع `BooksN:1` و`QpcPage:3`.
        // ٢٤ ديسمبر ٢٠٢٦ — **الاستعلام في المسار لازم يتفكّك.** `Lib:hd_secs?q=bukhari`
        // كان بيوصل كـ`mode = "hd_secs?q=bukhari"` (مفيش فرع ليه) → عنوان وفراغ. المسارات
        // السبعة اللي المراجع لقاها فاضية كلها من الباب ده.
        if (id.startsWith("Lib:")) {
            val rest = id.removePrefix("Lib:")
            val qm = rest.indexOf('?')
            val mode = if (qm >= 0) rest.substring(0, qm) else rest
            var q = ""
            var a = 0
            if (qm >= 0) {
                for (kv in rest.substring(qm + 1).split('&')) {
                    val eq = kv.indexOf('=')
                    if (eq <= 0) continue
                    val k = kv.substring(0, eq)
                    val v = kv.substring(eq + 1)
                    if (k == "q") q = v
                    if (k == "a") a = v.toIntOrNull() ?: 0
                }
            }
            com.daftari.app.library.LibScreenFragment.make(mode, a, q)
        }
        // ٢٠ ديسمبر ٢٠٢٦ — هوكس مسارات لمسار القارئ، عشان الفحص يوصله من غير دوس أعمى:
        // Books:<اسم التصنيف> · LibBook:<bookId>[:<رقم السجل>]
        // ٢٤ ديسمبر ٢٠٢٦ — مفتاح لمدخل «كل الكتب» عشان الجولة تقدر تلقطه بالاسم.
        else if (id == "BooksAll") com.daftari.app.library.BooksListScreen.makeAll()
        else if (id.startsWith("Books:")) com.daftari.app.library.BooksListScreen.make(id.removePrefix("Books:"))
        // ٢٠ ديسمبر ٢٠٢٦ — مسار الفحص بالرقم: `BooksN:1`. الاسم العربي في `adb shell` بيتقطّع،
        // والفحص كان بيفتح شاشة «مش لاقيين القسم ده» ويقول القارئ مكسور.
        // ٢٠٢٦/١٢/٢٠ — صفحة مصحف بخط الصفحة (QPC V2): `QpcPage:3`. مسار فحص للرسم الجديد.
        // ٢١ ديسمبر ٢٠٢٦ — مسار فحص لقارئ سورة برقمها: `Sura:2`. ليه: التحقق من البسملة
        // محتاج لقطات لسورة فيها بسملة (٢)، وسورة بلا بسملة (٩)، والفاتحة (بسملتها آية).
        // ٢١ ديسمبر ٢٠٢٦ — مسار فحص لشاشة التفسير برقم السورة والآية: `Tafsir:2:255`.
        // ليه: التحقق من إن الستة الجداد بيتقروا محتاج لقطة لآية ليها تفسير في كل الكتب.
        else if (id.startsWith("Tafsir:")) {
            val q = id.removePrefix("Tafsir:").split(":")
            com.daftari.app.tools.Tafsir3Screen.of(q.getOrNull(0)?.toIntOrNull() ?: 1, q.getOrNull(1)?.toIntOrNull() ?: 1)
        }
        else if (id.startsWith("Sura:")) com.daftari.app.quran.SuraReaderFragment.new(
            id.removePrefix("Sura:").toIntOrNull() ?: 1, 1)
        else if (id.startsWith("QpcPage:")) {
            // ٢٩ ديسمبر ٢٠٢٦ — `QpcPage:<n>` صفحة بالخط المطبوع · `QpcPage:<n>:c`
            // ٣٠ ديسمبر ٢٠٢٦ — **`:c` بقى نفس صفحة الخط ملوّنة**، مش مسار نص تاني.
            // قرار Main: «خد المصحف اللي شغال وحطّ فيه اللون» — التخطيط مقبول (١٥ سطر)
            // واللي كان ناقص اللون بس. مسار النص الملوّن فضل متاح من جوّه الصفحة
            // (`MushafFragment.newColored`) لكنه مش هو اللي بيتصوّر.
            val qp = id.removePrefix("QpcPage:").split(":")
            val pg = qp.getOrNull(0)?.toIntOrNull() ?: 3
            com.daftari.app.quran.QpcPageScreen.make(pg, colored = qp.getOrNull(1) == "c")
        }
        // ٢٩ ديسمبر ٢٠٢٦ — هوك صفحة لقارئ المصحف: `MushafFragment:604`.
        // ليه: هوك المسار الحالي بينده `MushafFragment.new(0)` والصفحة بتيجي من
        // `prefs.mushafPage`، فمفيش طريقة تصوّر صفحة محددة (شعبة ٦٠٤ مثالًا) من غير
        // دوس أعمى. الرواية بتوصل أصلًا كـextra (`--es riwayah`)، فالاتنين بيشتغلوا مع بعض:
        // `MushafFragment:604` + `--es riwayah shubah`.
        else if (id.startsWith("MushafFragment:")) com.daftari.app.quran.MushafFragment.new(
            id.removePrefix("MushafFragment:").toIntOrNull() ?: 1)
        else if (id.startsWith("BooksN:")) com.daftari.app.library.BooksListScreen.makeByNumber(
            id.removePrefix("BooksN:").toIntOrNull() ?: 0)
        else if (id.startsWith("LibBook:")) {
            val p = id.removePrefix("LibBook:").split(":", limit = 2)
            com.daftari.app.library.BookReaderFragment.make(p[0], "", p.getOrNull(1)?.toIntOrNull() ?: 1)
        }
        // ١٩ ديسمبر ٢٠٢٦ — مسار فحص: `AdhkarBab:<اسم الباب>` يفتح الباب مباشرة.
        // ليه: فهرس الأذكار قايمة بتتسكرول، والوصول لباب تحت الشجرة كان بيحتاج سكرول
        // لكل باب (الرن قعد ٤٠ دقيقة على ١٥ باب واتلغى). المسار بيشيل السكرول من الحساب.
        else if (id == "AdhkarBab") com.daftari.app.library.AdhkarBabScreen.first()
        else if (id.startsWith("AdhkarBab:")) com.daftari.app.library.AdhkarBabScreen.make(id.removePrefix("AdhkarBab:"))
        // ٢٠ ديسمبر ٢٠٢٦ — مسار الفحص بالمعرّف: `AdhkarBabId:ch-132` بدل اسم الباب.
        // ليه: الاسم العربي بالتشكيل والفراغات بيتقطّع في `adb shell` (والاسم اللي مبيوصلش
        // بيرجع «القسم مش موجود» أو أول باب)، فالفحص بيقيس شاشة تانية ويطلع رقم غلط.
        // المعرّف ASCII فمفيش تحويل ولا تنصيص.
        else if (id.startsWith("AdhkarBabId:")) com.daftari.app.library.AdhkarBabScreen.makeById(id.removePrefix("AdhkarBabId:"))
        // ١٩ ديسمبر ٢٠٢٦ — قسم آيات موضوعية بالرقم: `AyahTopic:28` (آيات العذاب، أكبر قسم).
        // موجود عشان أداة الفحص تقيس زمن الرسم على أسوأ حالة، وعشان الشاشة تتفحص آليًا.
        else if (id.startsWith("AyahTopic:")) com.daftari.app.tools.AyahTopicScreen(
            id.removePrefix("AyahTopic:").toIntOrNull() ?: 0)
        else when (id) {
            // مسار A · ٢٠ ديسمبر ٢٠٢٦ — ٧ شاشات كانت مكتوبة ومش موصولة بأي مسار،
            // منهم `Quran442` اللي تصنيف «خطط التدبر» بيفتحه للمستخدم فيلاقي «القسم مش موجود».
            "AdhkarSections" -> com.daftari.app.library.AdhkarSectionsScreen()
            "K07Rulings" -> com.daftari.app.blk2.know.K07Rulings()
            "Quran049" -> com.daftari.app.build.quran.Quran049()
            "Quran074" -> com.daftari.app.build.quran.Quran074()
            "Quran078" -> com.daftari.app.build.quran.Quran078()
            "Quran082" -> com.daftari.app.build.quran.Quran082()
            "Quran442" -> com.daftari.app.build.quran.Quran442()
            "PrayerFragment" -> com.daftari.app.prayer.PrayerFragment()
            "PrayerPlusFragment" -> com.daftari.app.prayer.PrayerPlusFragment()
            "AdhanSettingsFragment" -> com.daftari.app.prayer.AdhanSettingsFragment()
            "QiblaFragment" -> com.daftari.app.tools.QiblaScreen()
            "WhatNowScreen" -> com.daftari.app.tools.WhatNowScreen()
            "RakatScreen" -> com.daftari.app.tools.RakatScreen()
            "KhushuScreen" -> com.daftari.app.tools.KhushuScreen()
            "NahyScreen" -> com.daftari.app.tools.NahyScreen()
            "CoverageScreen" -> com.daftari.app.tools.CoverageScreen()
            "CorrectionsScreen" -> com.daftari.app.tools.CorrectionsScreen()
            "UiPackScreen" -> com.daftari.app.tools.UiPackScreen()
            "MihrabScreen" -> com.daftari.app.tools.MihrabScreen()
            "TypographyScreen" -> com.daftari.app.tools.TypographyScreen()
            "ColorStudioScreen" -> com.daftari.app.tools.ColorStudioScreen()
            "IllustrationsScreen" -> com.daftari.app.tools.IllustrationsScreen()
            "MosquesScreen" -> com.daftari.app.tools.MosquesScreen()
            "FastScreen" -> com.daftari.app.tools.FastScreen()
            "QuranFragment" -> com.daftari.app.quran.QuranFragment()
            // 0 = ارجع لآخر صفحة قرأها المستخدم (Prefs.mushafPage). قبل كده كان new(1)
                // و`arguments` بيغلب على prefs دايمًا، فالمستخدم كان بيرجع لصفحة ١ كل مرة.
                "MushafFragment" -> com.daftari.app.quran.MushafFragment.new(0)
            "PdfMushafFragment" -> com.daftari.app.quran.PdfMushafFragment()
            "SuraReaderFragment" -> com.daftari.app.quran.SuraReaderFragment()
            "PlayerFragment" -> com.daftari.app.quran.PlayerFragment()
            // ١ يناير ٢٠٢٧ — **الاسم على الباب بيوصّل للشاشة اللي اسمها على الباب** (قرار Main).
            // كان بيرجّع `PracticeScreen.open(0)`، و`Sys438.kt:79` بينادي `Routes.open("HifzFragment")`
            // فالمستخدم بيدوس باب «الحفظ والمراجعة» ويفتح شاشة تانية.
            "HifzFragment" -> com.daftari.app.hifz.HifzFragment()
            "TasmeeScreen" -> com.daftari.app.tasmee.TasmeeScreen()
            "TasmeeVoiceScreen" -> com.daftari.app.tasmee.TasmeeVoiceScreen()
            "F01KidsMode" -> com.daftari.app.blk2.family.F01KidsMode()
            "PathsScreen" -> com.daftari.app.library.PathsScreen.make("doaa")
            "KhatmaFragment" -> com.daftari.app.quran.KhatmaFragment()
            "KhatmaLockFragment" -> com.daftari.app.quran.KhatmaFragment()
            "CourseFragment" -> com.daftari.app.course.CourseFragment()
            "LibraryFragment" -> com.daftari.app.library.LibraryFragment()
            "LibScreenFragment" -> com.daftari.app.library.LibScreenFragment.make("hub")
            "QuizScreen" -> com.daftari.app.tools.QuizScreen()
            "CardsScreen" -> com.daftari.app.tools.CardsScreen()
            "KhatmaScreen" -> com.daftari.app.tools.KhatmaScreen()
            "HistoryFragment" -> com.daftari.app.ui.history.HistoryFragment()
            // ٢٠ ديسمبر ٢٠٢٦ — التسميع بالصوت: المحرك كان مبني بلا شاشة ولا مسار.
            "TilawaFragment" -> com.daftari.app.tasmee.TilawaScreen()
            // ٢٠ ديسمبر ٢٠٢٦ — شاشة «القرآن تدبر وعمل»: صفحة الكتاب نفسها بترتيبها.
            "TadabburFragment" -> com.daftari.app.quran.TadabburFragment()
            "AdhkarFragment" -> com.daftari.app.library.Adhkar2Screen()
            "SabhaFragment" -> com.daftari.app.ui.misc.SabhaFragment()
            "JournalScreen" -> com.daftari.app.tools.JournalScreen.make("dua")
            "GreetScreen" -> com.daftari.app.tools.GreetScreen()
            "HijriFragment" -> com.daftari.app.ui.misc.HijriFragment()
            "RamadanFragment" -> com.daftari.app.ui.misc.RamadanFragment()
            "TravelerScreen" -> com.daftari.app.tools.TravelerScreen()
            "ZakatFragment" -> com.daftari.app.ui.misc.ZakatFragment()
            "Money04" -> com.daftari.app.build.money.Money04()
            "Money09" -> com.daftari.app.build.money.Money09()
            "Money13" -> com.daftari.app.build.money.Money13()
            "Money14" -> com.daftari.app.build.money.Money14()
            "Money15" -> com.daftari.app.build.money.Money15()
            "Money16" -> com.daftari.app.build.money.Money16()
            "Money17" -> com.daftari.app.build.money.Money17()
            "Money18" -> com.daftari.app.build.money.Money18()
            "Money21" -> com.daftari.app.build.money.Money21()
            "Money22" -> com.daftari.app.build.money.Money22()
            "Money23" -> com.daftari.app.build.money.Money23()
            "Money26" -> com.daftari.app.build.money.Money26()
            "Money27" -> com.daftari.app.build.money.Money27()
            "Money28" -> com.daftari.app.build.money.Money28()
            "Money29" -> com.daftari.app.build.money.Money29()
            "Money30" -> com.daftari.app.build.money.Money30()
            "InheritScreen" -> com.daftari.app.tools.InheritScreen()
            "LedgerScreen" -> com.daftari.app.tools.LedgerScreen.make(false)
            "FamilyScreen" -> com.daftari.app.tools.FamilyScreen()
            "TasksFragment" -> com.daftari.app.ui.tasks.TasksFragment()
            "DayFragment" -> com.daftari.app.ui.day.DayFragment()
            "WeeklyScreen" -> com.daftari.app.tools.WeeklyScreen()
            "MoreFragment" -> com.daftari.app.ui.misc.MoreFragment()
            "SettingsGridScreen" -> com.daftari.app.ui.misc.SettingsGridScreen()
            "FontDiag22" -> com.daftari.app.ui.misc.FontDiagScreen(22f)
            "FontDiagSmall" -> com.daftari.app.ui.misc.FontDiagScreen(10.5f)
            "ProfileScreen" -> com.daftari.app.ui.misc.ProfileScreen()
            "ToolsSettingsScreen" -> com.daftari.app.tools.ToolsSettingsScreen()
            "LicencesScreen" -> com.daftari.app.tools.LicencesScreen()
            "ReviewersScreen" -> com.daftari.app.tools.ReviewersScreen()
            "PrivacyScreen" -> com.daftari.app.tools.PrivacyScreen()
            "ChangelogScreen" -> com.daftari.app.tools.ChangelogScreen()
            "GalleryScreen" -> com.daftari.app.ui.design.GalleryScreen()
            "AdminFragment" -> com.daftari.app.ui.misc.AdminFragment()
            "QrScreen" -> com.daftari.app.tools.QrScreen()
            "TrimScreen" -> com.daftari.app.tools.TrimScreen()
            "PodcastsFragment" -> com.daftari.app.podcast.PodcastsFragment()
            "PlaceholderFragment" -> com.daftari.app.ui.misc.PlaceholderFragment()
            "ToolsHub" -> com.daftari.app.tools.ToolsHub()
            "Sys28" -> com.daftari.app.build.sys.Sys28()
            "Sys54" -> com.daftari.app.build.sys.Sys54()
            "Sys103" -> com.daftari.app.build.sys.Sys103()
            "Sys136" -> com.daftari.app.build.sys.Sys136()
            "Sys30" -> com.daftari.app.build.sys.Sys30()
            "Sys34" -> com.daftari.app.build.sys.Sys34()
            "Sys52" -> com.daftari.app.build.sys.Sys52()
            "Sys99" -> com.daftari.app.build.sys.Sys99()
            "Sys43" -> com.daftari.app.build.sys.Sys43()
            "Sys65" -> com.daftari.app.build.sys.Sys65()
            "Sys91" -> com.daftari.app.build.sys.Sys91()
            "Sys92" -> com.daftari.app.build.sys.Sys92()
            "Sys95" -> com.daftari.app.build.sys.Sys95()
            "Sys97" -> com.daftari.app.build.sys.Sys97()
            "Sys104" -> com.daftari.app.build.sys.Sys104()
            "Sys137" -> com.daftari.app.build.sys.Sys137()
            "Sys139" -> com.daftari.app.build.sys.Sys139()
            "Sys143" -> com.daftari.app.build.sys.Sys143()
            "Sys144" -> com.daftari.app.build.sys.Sys144()
            "Sys147" -> com.daftari.app.build.sys.Sys147()
            "Quran27" -> com.daftari.app.build.quran.Quran27()
            "Quran01" -> com.daftari.app.build.quran.Quran01()
            "Quran26" -> com.daftari.app.build.quran.Quran26()
            "Quran06" -> com.daftari.app.build.quran.Quran06()
            "Quran12" -> com.daftari.app.build.quran.Quran12()
            "Quran24" -> com.daftari.app.build.quran.Quran24()
            "Quran25" -> com.daftari.app.build.quran.Quran25()
            "Quran28" -> com.daftari.app.build.quran.Quran28()
            "Quran29" -> com.daftari.app.build.quran.Quran29()
            "Quran35" -> com.daftari.app.build.quran.Quran35()
            "Quran37" -> com.daftari.app.build.quran.Quran37()
            "Quran39" -> com.daftari.app.build.quran.Quran39()
            "HadithIndexScreen" -> com.daftari.app.library.HadithIndexScreen()
            "K28Khutab" -> com.daftari.app.blk2.know.K28Khutab()
            "CitationScreen" -> com.daftari.app.library.CitationScreen()
            "K12AgeFit" -> com.daftari.app.blk2.know.K12AgeFit()
            "K17Fatwa" -> com.daftari.app.blk2.know.K17Fatwa()
            "K20Seerah" -> com.daftari.app.blk2.know.K20Seerah()
            "K22Companions" -> com.daftari.app.blk2.know.K22Companions()
            "K26Research" -> com.daftari.app.blk2.know.K26Research()
            "K29Articles" -> com.daftari.app.blk2.know.K29Articles()
            "K32References" -> com.daftari.app.blk2.know.K32References()
            "K34History" -> com.daftari.app.blk2.know.K34History()
            "K35Culture" -> com.daftari.app.blk2.know.K35Culture()
            "K41Epub" -> com.daftari.app.blk2.know.K41Epub()
            "K46Progress" -> com.daftari.app.blk2.know.K46Progress()
            "K50Scholars" -> com.daftari.app.blk2.know.K50Scholars()
            "MoslayHomeFragment" -> com.daftari.app.ui.home.MoslayHomeFragment()
            "S41Live" -> com.daftari.app.blk2.S41Live()
            "S42Live" -> com.daftari.app.blk2.S42Live()
            "S43Live" -> com.daftari.app.blk2.S43Live()
            "S44Live" -> com.daftari.app.blk2.S44Live()
            "S45Live" -> com.daftari.app.blk2.S45Live()
            "S46Live" -> com.daftari.app.blk2.S46Live()
            "S47Live" -> com.daftari.app.blk2.S47Live()
            "S48Live" -> com.daftari.app.blk2.S48Live()
            "S51Live" -> com.daftari.app.blk2.S51Live()
            "S53Privacy" -> com.daftari.app.blk2.S53Privacy()
            "S54About" -> com.daftari.app.blk2.S54About()
            "S55Sources" -> com.daftari.app.blk2.S55Sources()
            "S56Licenses" -> com.daftari.app.blk2.S56Licenses()
            "S57Live" -> com.daftari.app.blk2.S57Live()
            "S58Live" -> com.daftari.app.blk2.S58Live()
            "S59Live" -> com.daftari.app.blk2.S59Live()
            "S60Live" -> com.daftari.app.blk2.S60Live()
            "F03ChildLib" -> com.daftari.app.blk2.family.F03ChildLib()
            "F04TarbiyaLib" -> com.daftari.app.blk2.family.F04TarbiyaLib()
            "F05FamilyLib" -> com.daftari.app.blk2.family.F05FamilyLib()
            "F06Marriage" -> com.daftari.app.blk2.family.F06Marriage()
            "F07Parenting" -> com.daftari.app.blk2.family.F07Parenting()
            "F09Accessibility" -> com.daftari.app.blk2.family.F09Accessibility()
            "F11HomeMusalla" -> com.daftari.app.blk2.family.F11HomeMusalla()
            "F12Council" -> com.daftari.app.blk2.family.F12Council()
            "F13WeeklyAkhlaq" -> com.daftari.app.blk2.family.F13WeeklyAkhlaq()
            "F15Holiday" -> com.daftari.app.blk2.family.F15Holiday()
            "F19Rights" -> com.daftari.app.blk2.family.F19Rights()
            "F20AgePaths" -> com.daftari.app.blk2.family.F20AgePaths()
            "F21Questions" -> com.daftari.app.blk2.family.F21Questions()
            "F22Table" -> com.daftari.app.blk2.family.F22Table()
            "F23Neighbors" -> com.daftari.app.blk2.family.F23Neighbors()
            "F24Charter" -> com.daftari.app.blk2.family.F24Charter()
            "F25MemoryBox" -> com.daftari.app.blk2.family.F25MemoryBox()
            "F26Scheduled" -> com.daftari.app.blk2.family.F26Scheduled()
            "F27Gifts" -> com.daftari.app.blk2.family.F27Gifts()
            "P03Profile" -> com.daftari.app.blk2.pray.P03Profile()
            "P04Steps" -> com.daftari.app.blk2.pray.P04Steps()
            "P05AdhanTrainer" -> com.daftari.app.blk2.pray.P05AdhanTrainer()
            "P06Imama" -> com.daftari.app.blk2.pray.P06Imama()
            "P07TenNights" -> com.daftari.app.blk2.pray.P07TenNights()
            "P08Wudu" -> com.daftari.app.blk2.pray.P08Wudu()
            "P09Volunteer" -> com.daftari.app.blk2.pray.P09Volunteer()
            "P10Fitra" -> com.daftari.app.blk2.pray.P10Fitra()
            "P12Medication" -> com.daftari.app.blk2.pray.P12Medication()
            "P14Friday" -> com.daftari.app.blk2.pray.P14Friday()
            "P15LeaveNow" -> com.daftari.app.blk2.pray.P15LeaveNow()
            "P16Istikhara" -> com.daftari.app.blk2.pray.P16Istikhara()
            "P17FlipSilence" -> com.daftari.app.blk2.pray.P17FlipSilence()
            "P18Khutba" -> com.daftari.app.blk2.pray.P18Khutba()
            "P19MosqueSilence" -> com.daftari.app.blk2.pray.P19MosqueSilence()
            "P22Qada" -> com.daftari.app.blk2.pray.P22Qada()
            "P24CalcLog" -> com.daftari.app.blk2.pray.P24CalcLog()
            "P25ClockDrift" -> com.daftari.app.blk2.pray.P25ClockDrift()
            "S100SvgText" -> com.daftari.app.blk2.sys.S100SvgText()
            "S145Notification" -> com.daftari.app.blk2.sys.S145Notification()
            "S146Modern" -> com.daftari.app.blk2.sys.S146Modern()
            "S149Assets" -> com.daftari.app.blk2.sys.S149Assets()
            "S151Stability" -> com.daftari.app.blk2.sys.S151Stability()
            "S152Eink" -> com.daftari.app.blk2.sys.S152Eink()
            "S153Sun" -> com.daftari.app.blk2.sys.S153Sun()
            "S154Car" -> com.daftari.app.blk2.sys.S154Car()
            "S155Vault" -> com.daftari.app.blk2.sys.S155Vault()
            "S98Sky" -> com.daftari.app.blk2.sys.S98Sky()
            "B4CalcLive" -> com.daftari.app.build.blk4.B4CalcLive()
            "B4FamilyLive" -> com.daftari.app.build.blk4.B4FamilyLive()
            "B4HijriLive" -> com.daftari.app.build.blk4.B4HijriLive()
            "B4InheritLive" -> com.daftari.app.build.blk4.B4InheritLive()
            "B4LocationLive" -> com.daftari.app.build.blk4.B4LocationLive()
            "B4NotifLive" -> com.daftari.app.build.blk4.B4NotifLive()
            "B4SabhaLive" -> com.daftari.app.build.blk4.B4SabhaLive()
            "B4SuraIndexLive" -> com.daftari.app.build.blk4.B4SuraIndexLive()
            "B4SuraReaderLive" -> com.daftari.app.build.blk4.B4SuraReaderLive()
            "B4TimersLive" -> com.daftari.app.build.blk4.B4TimersLive()
            "B4ToolsHubLive" -> com.daftari.app.build.blk4.B4ToolsHubLive()
            "B4ToolsSettingsLive" -> com.daftari.app.build.blk4.B4ToolsSettingsLive()
            // ٣١ ديسمبر ٢٠٢٦ — **شاشة زكاة واحدة** (قرار الوالد): المسار القديم بيودّي على `ZakatFragment`
            "B4ZakatLive" -> com.daftari.app.ui.misc.ZakatFragment()
            "F28Kinship" -> com.daftari.app.blk2.family.F28Kinship()
            "CardsQuizScreen" -> com.daftari.app.library.CardsQuizScreen()
            "DownloadsCenter" -> com.daftari.app.build.blk6.DownloadsCenter()
            "DocsLibrary" -> com.daftari.app.build.blk6.DocsLibrary()
            "CondolenceScreen" -> com.daftari.app.build.blk6.CondolenceScreen()
            "PrayTracker" -> com.daftari.app.build.pray.PrayTracker()
            "PraySchedule" -> com.daftari.app.build.pray.PraySchedule()
            "PrayHabits" -> com.daftari.app.build.pray.PrayHabits()
            "PrayWomenMode" -> com.daftari.app.build.pray.PrayWomenMode()
            "PrayIllnessMode" -> com.daftari.app.build.pray.PrayIllnessMode()
            "PrayRakatSmart" -> com.daftari.app.build.pray.PrayRakatSmart()
            "PrayDeafAccess" -> com.daftari.app.build.pray.PrayDeafAccess()
            "PrayRhythm" -> com.daftari.app.build.pray.PrayRhythm()
            "PrayDawn" -> com.daftari.app.build.pray.PrayDawn()
            "PrayDawnLog" -> com.daftari.app.build.pray.PrayDawnLog()
            "PrayFajrMission" -> com.daftari.app.build.pray.PrayFajrMission()
            "PrayRulings" -> com.daftari.app.build.pray.PrayRulings()
            "PrayFiqhEasy" -> com.daftari.app.build.pray.PrayFiqhEasy()
            "PrayFiqhBab" -> com.daftari.app.build.pray.PrayFiqhBab()
            "PrayWomenFiqh" -> com.daftari.app.build.pray.PrayWomenFiqh()
            "PrayNewMuslim" -> com.daftari.app.build.pray.PrayNewMuslim()
            "PraySeerah" -> com.daftari.app.build.pray.PraySeerah()
            "PrayTopics" -> com.daftari.app.build.pray.PrayTopics()
            "DhikrTibb" -> com.daftari.app.build.dhikr.DhikrTibb()
            "Quran23" -> com.daftari.app.build.quran.Quran23()
            "Quran30" -> com.daftari.app.build.quran.Quran30()
            "Quran31" -> com.daftari.app.build.quran.Quran31()
            "Quran32" -> com.daftari.app.build.quran.Quran32()
            "Quran34" -> com.daftari.app.build.quran.Quran34()
            "QItm0014" -> com.daftari.app.build.quran.QItm0014()
            "QItm0030" -> com.daftari.app.build.quran.QItm0030()
            "QItm0049" -> com.daftari.app.build.quran.QItm0049()
            "QItm0462" -> com.daftari.app.build.quran.QItm0462()
            "QItm0074" -> com.daftari.app.build.quran.QItm0074()
            "QItm0442" -> com.daftari.app.build.quran.QItm0442()
            "QItm0082" -> com.daftari.app.build.quran.QItm0082()
            "QItm0515" -> com.daftari.app.build.quran.QItm0515()
            "QItm0078" -> com.daftari.app.build.quran.QItm0078()
            "QItm0032" -> com.daftari.app.build.quran.QItm0032()
            "QItm0035" -> com.daftari.app.build.quran.QItm0035()
            "QItm0036" -> com.daftari.app.build.quran.QItm0036()
            "QItm0042" -> com.daftari.app.build.quran.Quran042()   // الشاشة اسمها Quran042 (الكائن المساعد Qa042)
            "QItm0084" -> com.daftari.app.build.quran.Quran084()   // الشاشة اسمها Quran084 (الكائن المساعد Qa084)
            "QItm0115" -> com.daftari.app.build.quran.Quran115()   // الشاشة اسمها Quran115 (الكائن المساعد Qa115)
            "QItm0401" -> com.daftari.app.build.quran.Quran401()   // الشاشة اسمها Quran401 (الكائن المساعد Qa401)
            "QItm0433" -> com.daftari.app.build.quran.Quran433()   // الشاشة اسمها Quran433 (الكائن المساعد Qa433)
            "QItm0435" -> com.daftari.app.build.quran.Quran435()   // الشاشة اسمها Quran435 (الكائن المساعد Qa435)
            "QItm0436" -> com.daftari.app.build.quran.Quran436()   // الشاشة اسمها Quran436 (الكائن المساعد Qa436)
            "QItm0437" -> com.daftari.app.build.quran.Quran437()   // الشاشة اسمها Quran437 (الكائن المساعد Qa437)
            "QItm0441" -> com.daftari.app.build.quran.Quran441()   // الشاشة اسمها Quran441 (الكائن المساعد Qa441)
            "QItm0444" -> com.daftari.app.build.quran.Quran444()   // الشاشة اسمها Quran444 (الكائن المساعد Qa444)
            "QItm0446" -> com.daftari.app.build.quran.Quran446()   // الشاشة اسمها Quran446 (الكائن المساعد Qa446)
            "QItm0449" -> com.daftari.app.build.quran.Quran449()   // الشاشة اسمها Quran449 (الكائن المساعد Qa449)
            "QItm0456" -> com.daftari.app.build.quran.Quran456()   // الشاشة اسمها Quran456 (الكائن المساعد Qa456)
            "QItm0461" -> com.daftari.app.build.quran.Quran461()   // الشاشة اسمها Quran461 (الكائن المساعد Qa461)
            "QItm0466" -> com.daftari.app.build.quran.Quran466()   // الشاشة اسمها Quran466 (الكائن المساعد Qa466)
            "QItm0482" -> com.daftari.app.build.quran.Quran482()   // الشاشة اسمها Quran482 (الكائن المساعد Qa482)
            "QItm0488" -> com.daftari.app.build.quran.Quran488()   // الشاشة اسمها Quran488 (الكائن المساعد Qa488)
            "QItm0489" -> com.daftari.app.build.quran.Quran489()   // الشاشة اسمها Quran489 (الكائن المساعد Qa489)
            "QItm0519" -> com.daftari.app.build.quran.Quran519()   // الشاشة اسمها Quran519 (الكائن المساعد Qa519)
            "QItm0521" -> com.daftari.app.build.quran.Quran521()   // الشاشة اسمها Quran521 (الكائن المساعد Qa521)
            "QItm0531" -> com.daftari.app.build.quran.Quran531()   // الشاشة اسمها Quran531 (الكائن المساعد Qa531)
            "QItm0532" -> com.daftari.app.build.quran.Quran532()   // الشاشة اسمها Quran532 (الكائن المساعد Qa532)
            "QItm0580" -> com.daftari.app.build.quran.Quran580()   // الشاشة اسمها Quran580 (الكائن المساعد Qa580)
            "Sys06" -> com.daftari.app.build.sys.Sys06()
            "Sys13" -> com.daftari.app.build.sys.Sys13()
            "Sys31" -> com.daftari.app.build.sys.Sys31()
            "Sys33" -> com.daftari.app.build.sys.Sys33()
            "Sys37" -> com.daftari.app.build.sys.Sys37()
            "Sys44" -> com.daftari.app.build.sys.Sys44()
            "Sys64" -> com.daftari.app.build.sys.Sys64()
            "Sys84" -> com.daftari.app.build.sys.Sys84()
            "Sys86" -> com.daftari.app.build.sys.Sys86()
            "PrayFidya" -> com.daftari.app.build.pray.PrayFidya()
            "PrayEid" -> com.daftari.app.build.pray.PrayEid()
            "PrayWater" -> com.daftari.app.build.pray.PrayWater()
            "PraySky" -> com.daftari.app.build.pray.PraySky()
            "PrayLetters" -> com.daftari.app.build.pray.PrayLetters()
            "PrayCaution" -> com.daftari.app.build.pray.PrayCaution()
            "PrayMaterials" -> com.daftari.app.build.pray.PrayMaterials()
            "PrayVerifyGate" -> com.daftari.app.build.pray.PrayVerifyGate()
            "PrayFast" -> com.daftari.app.build.pray.PrayFast()
            "PrayScreenFast" -> com.daftari.app.build.pray.PrayScreenFast()
            "PrayEclipse" -> com.daftari.app.build.pray.PrayEclipse()
            "Sys49" -> com.daftari.app.build.sys.Sys49()
            "Sys55" -> com.daftari.app.build.sys.Sys55()
            "Sys66" -> com.daftari.app.build.sys.Sys66()
            "Sys68" -> com.daftari.app.build.sys.Sys68()
            "Sys76" -> com.daftari.app.build.sys.Sys76()
            "Sys78" -> com.daftari.app.build.sys.Sys78()
            "Itm113" -> com.daftari.app.build.sys.Itm113()
            "Itm117" -> com.daftari.app.build.sys.Itm117()
            "Itm243" -> com.daftari.app.build.sys.Itm243()
            "Itm351" -> com.daftari.app.build.sys.Itm351()
            "Quran02" -> com.daftari.app.build.quran.Quran02()
            "Quran03" -> com.daftari.app.build.quran.Quran03()
            "Quran04" -> com.daftari.app.build.quran.Quran04()
            "Quran05" -> com.daftari.app.build.quran.Quran05()
            "Quran10" -> com.daftari.app.build.quran.Quran10()
            "Quran13" -> com.daftari.app.build.quran.Quran13()
            "Quran14" -> com.daftari.app.build.quran.Quran14()
            "Quran15" -> com.daftari.app.build.quran.Quran15()
            "Quran16" -> com.daftari.app.build.quran.Quran16()
            "Quran21" -> com.daftari.app.build.quran.Quran21()
            "PrayNfcTag" -> com.daftari.app.build.pray.PrayNfcTag()
            "PrayKids" -> com.daftari.app.build.pray.PrayKids()
            "PrayLevels" -> com.daftari.app.build.pray.PrayLevels()
            "Sys56" -> com.daftari.app.build.sys.Sys56()
            "Sys88" -> com.daftari.app.build.sys.Sys88()
            "Sys94" -> com.daftari.app.build.sys.Sys94()
            "Sys96" -> com.daftari.app.build.sys.Sys96()
            "Itm0044" -> com.daftari.app.build.sys.Itm0044()
            "Itm0061" -> com.daftari.app.build.sys.Itm0061()
            "Itm0068" -> com.daftari.app.build.sys.Itm0068()
            "Itm0087" -> com.daftari.app.build.sys.Itm0087()
            "Itm0090" -> com.daftari.app.build.sys.Itm0090()
            "Itm0175" -> com.daftari.app.build.sys.Itm0175()
            "Itm0180" -> com.daftari.app.build.sys.Itm0180()
            "Itm0186" -> com.daftari.app.build.sys.Itm0186()
            "Itm0188" -> com.daftari.app.build.sys.Itm0188()
            "Itm0206" -> com.daftari.app.build.sys.Itm0206()
            "Itm0208" -> com.daftari.app.build.sys.Itm0208()
            "Itm0209" -> com.daftari.app.build.sys.Itm0209()
            "Itm0216" -> com.daftari.app.build.sys.Itm0216()
            "Itm0217" -> com.daftari.app.build.sys.Itm0217()
            "Itm0230" -> com.daftari.app.build.sys.Itm0230()
            "Itm0232" -> com.daftari.app.build.sys.Itm0232()
            "Itm0238" -> com.daftari.app.build.sys.Itm0238()
            "Itm0247" -> com.daftari.app.build.sys.Itm0247()
            "Itm0249" -> com.daftari.app.build.sys.Itm0249()
            "Itm0251" -> com.daftari.app.build.sys.Itm0251()
            "Itm0279" -> com.daftari.app.build.sys.Itm0279()
            "Itm0283" -> com.daftari.app.build.sys.Itm0283()
            "Sys284" -> com.daftari.app.build.sys.Sys284()
            "Sys301" -> com.daftari.app.build.sys.Sys301()
            "Sys317" -> com.daftari.app.build.sys.Sys317()
            "Sys318" -> com.daftari.app.build.sys.Sys318()
            "Sys320" -> com.daftari.app.build.sys.Sys320()
            "Sys334" -> com.daftari.app.build.sys.Sys334()
            "Sys350" -> com.daftari.app.build.sys.Sys350()
            "Sys354" -> com.daftari.app.build.sys.Sys354()
            "Sys395" -> com.daftari.app.build.sys.Sys395()
            "Sys426" -> com.daftari.app.build.sys.Sys426()
            "Sys427" -> com.daftari.app.build.sys.Sys427()
            "Sys428" -> com.daftari.app.build.sys.Sys428()
            "Sys429" -> com.daftari.app.build.sys.Sys429()
            "Sys438" -> com.daftari.app.build.sys.Sys438()
            "Sys439" -> com.daftari.app.build.sys.Sys439()
            "Sys455" -> com.daftari.app.build.sys.Sys455()
            "Sys460" -> com.daftari.app.build.sys.Sys460()
            "Sys473" -> com.daftari.app.build.sys.Sys473()
            "Sys476" -> com.daftari.app.build.sys.Sys476()
            "Sys481" -> com.daftari.app.build.sys.Sys481()
            "Sys484" -> com.daftari.app.build.sys.Sys484()
            "Sys487" -> com.daftari.app.build.sys.Sys487()
            "Sys493" -> com.daftari.app.build.sys.Sys493()
            "Sys501" -> com.daftari.app.build.sys.Sys501()
            "Sys505" -> com.daftari.app.build.sys.Sys505()
            "Sys506" -> com.daftari.app.build.sys.Sys506()
            "Sys517" -> com.daftari.app.build.sys.Sys517()
            "Sys528" -> com.daftari.app.build.sys.Sys528()
            "Sys536" -> com.daftari.app.build.sys.Sys536()
            "Sys541" -> com.daftari.app.build.sys.Sys541()
            "Sys543" -> com.daftari.app.build.sys.Sys543()
            "Sys545" -> com.daftari.app.build.sys.Sys545()
            "Sys546" -> com.daftari.app.build.sys.Sys546()
            "Sys552" -> com.daftari.app.build.sys.Sys552()
            "Sys581" -> com.daftari.app.build.sys.Sys581()
            "Sys588" -> com.daftari.app.build.sys.Sys588()
            "Sys620" -> com.daftari.app.build.sys.Sys620()
            "Sys101" -> com.daftari.app.build.sys.Sys101()
            "Sys112" -> com.daftari.app.build.sys.Sys112()
            "Sys124" -> com.daftari.app.build.sys.Sys124()
            "Sys131" -> com.daftari.app.build.sys.Sys131()
            "Sys135" -> com.daftari.app.build.sys.Sys135()
            "Sys138" -> com.daftari.app.build.sys.Sys138()
            "DhikrLibrary" -> com.daftari.app.build.dhikr.DhikrLibrary()
            "DhikrNotifTypes" -> com.daftari.app.build.dhikr.DhikrNotifTypes()
            "DhikrTravel" -> com.daftari.app.build.dhikr.DhikrTravel()
            "Itm081" -> com.daftari.app.build.sys.Itm081()
            "Itm105" -> com.daftari.app.build.sys.Itm105()
            "Itm107" -> com.daftari.app.build.sys.Itm107()
            "Itm145" -> com.daftari.app.build.sys.Itm145()
            "Itm182" -> com.daftari.app.build.sys.Itm182()
            "Itm453" -> com.daftari.app.build.sys.Itm453()
            "Itm465" -> com.daftari.app.build.sys.Itm465()
            "Itm467" -> com.daftari.app.build.sys.Itm467()
            "Itm472" -> com.daftari.app.build.sys.Itm472()
            "Itm490" -> com.daftari.app.build.sys.Itm490()
            "Itm520" -> com.daftari.app.build.sys.Itm520()
            "Itm524" -> com.daftari.app.build.sys.Itm524()
            "Itm529" -> com.daftari.app.build.sys.Itm529()
            "Itm547" -> com.daftari.app.build.sys.Itm547()
            "Itm566" -> com.daftari.app.build.sys.Itm566()
            "Itm577" -> com.daftari.app.build.sys.Itm577()
            "Itm598" -> com.daftari.app.build.sys.Itm598()
            "Itm605" -> com.daftari.app.build.sys.Itm605()
            "Itm617" -> com.daftari.app.build.sys.Itm617()
            "Itm75" -> com.daftari.app.build.sys.Itm75()
            "Quran44A11y" -> com.daftari.app.build.sys.Quran44A11y()
            "Quran44Marks" -> com.daftari.app.build.sys.Quran44Marks()
            "Quran45Words" -> com.daftari.app.build.sys.Quran45Words()
            "MushafatCards" -> com.daftari.app.quran.MushafatCardsFragment()
            "Quran46Dash" -> com.daftari.app.build.sys.Quran46Dash()
            "Quran46Games" -> com.daftari.app.build.sys.Quran46Games()
            "Quran46Stat" -> com.daftari.app.build.sys.Quran46Stat()
            "Quran48Mem" -> com.daftari.app.build.sys.Quran48Mem()
            "Quran48Timing" -> com.daftari.app.build.sys.Quran48Timing()
            "Quran48Vis" -> com.daftari.app.build.sys.Quran48Vis()
            "Quran51Kaffara" -> com.daftari.app.build.sys.Quran51Kaffara()
            "Quran51Trust" -> com.daftari.app.build.sys.Quran51Trust()
            "Quran52Heirs" -> com.daftari.app.build.sys.Quran52Heirs()
            "Quran53Braille" -> com.daftari.app.build.sys.Quran53Braille()
            "Quran53Voice" -> com.daftari.app.build.sys.Quran53Voice()
            "Quran58Resume" -> com.daftari.app.build.sys.Quran58Resume()
            "Quran446" -> com.daftari.app.build.quran.Quran446()
            "Quran449" -> com.daftari.app.build.quran.Quran449()
            "Quran456" -> com.daftari.app.build.quran.Quran456()
            "Quran466" -> com.daftari.app.build.quran.Quran466()
            "Quran461" -> com.daftari.app.build.quran.Quran461()
            "Quran462" -> com.daftari.app.build.quran.Quran462()
            "Quran482" -> com.daftari.app.build.quran.Quran482()
            "Quran488" -> com.daftari.app.build.quran.Quran488()
            "Quran489" -> com.daftari.app.build.quran.Quran489()
            "Quran515" -> com.daftari.app.build.quran.Quran515()
            "Quran519" -> com.daftari.app.build.quran.Quran519()
            "Quran521" -> com.daftari.app.build.quran.Quran521()
            "Quran531" -> com.daftari.app.build.quran.Quran531()
            "Quran532" -> com.daftari.app.build.quran.Quran532()
            "Quran580" -> com.daftari.app.build.quran.Quran580()
            "DhikrQrPlaces" -> com.daftari.app.build.dhikr.DhikrQrPlaces()
            "DhikrNightMushaf" -> com.daftari.app.build.dhikr.DhikrNightMushaf()
            "DhikrHiddenSabha" -> com.daftari.app.build.dhikr.DhikrHiddenSabha()
            "DhikrLovedOnes" -> com.daftari.app.build.dhikr.DhikrLovedOnes()
            "DhikrDuaRoster" -> com.daftari.app.build.dhikr.DhikrDuaRoster()
            "AdhanGuardScreen" -> com.daftari.app.prayer.AdhanGuardScreen()
            "PrayMosqueIqama" -> com.daftari.app.build.dhikr.PrayMosqueIqama()
            "DhikrOccasions" -> com.daftari.app.build.dhikr.DhikrOccasions()
            "DhikrBreathing" -> com.daftari.app.build.dhikr.DhikrBreathing()
            "HomeWidgetsScreen" -> com.daftari.app.build.dhikr.HomeWidgetsScreen()
            "DhikrItikaf" -> com.daftari.app.build.dhikr.DhikrItikaf()
            "DhikrModuleCard" -> com.daftari.app.build.dhikr.DhikrModuleCard()
            "DhikrCircle" -> com.daftari.app.build.dhikr.DhikrCircle()
            "DhikrBle" -> com.daftari.app.build.dhikr.DhikrBle()
            "Itm73" -> com.daftari.app.build.sys.Itm73()
            "DhikrMorningSession" -> com.daftari.app.build.dhikr.DhikrMorningSession()
            "Itm79" -> com.daftari.app.build.sys.Itm79()
            "Itm203" -> com.daftari.app.build.sys.Itm203()
            "Itm233" -> com.daftari.app.build.sys.Itm233()
            "Itm255" -> com.daftari.app.build.sys.Itm255()
            "Itm263" -> com.daftari.app.build.sys.Itm263()
            "Itm335" -> com.daftari.app.build.sys.Itm335()
            "Itm339" -> com.daftari.app.build.sys.Itm339()
            "Itm387" -> com.daftari.app.build.sys.Itm387()
            "Sys08" -> com.daftari.app.build.sys.Sys08()
            "Sys24" -> com.daftari.app.build.sys.Sys24()
            "Sys25" -> com.daftari.app.build.sys.Sys25()
            "Sys26" -> com.daftari.app.build.sys.Sys26()
            "Sys27" -> com.daftari.app.build.sys.Sys27()
            "Sys29" -> com.daftari.app.build.sys.Sys29()
            "Sys32" -> com.daftari.app.build.sys.Sys32()
            "Sys32Preview" -> com.daftari.app.build.sys.Sys32Preview()
            "Sys102" -> com.daftari.app.build.sys.Sys102()
            "Sys120" -> com.daftari.app.build.sys.Sys120()
            "Sys134" -> com.daftari.app.build.sys.Sys134()
            "Sys142" -> com.daftari.app.build.sys.Sys142()
            "QItm0171" -> com.daftari.app.build.quran.QItm0171()
            "QItm0173" -> com.daftari.app.build.quran.QItm0173()
            "QItm0177" -> com.daftari.app.build.quran.QItm0177()
            "QItm0272" -> com.daftari.app.build.quran.QItm0272()
            "QItm0280" -> com.daftari.app.build.quran.QItm0280()
            "QItm0309" -> com.daftari.app.build.quran.QItm0309()
            "QItm0324" -> com.daftari.app.build.quran.QItm0324()
            "QItm0332" -> com.daftari.app.build.quran.QItm0332()
            "QItm0337" -> com.daftari.app.build.quran.QItm0337()
            "QItm0388" -> com.daftari.app.build.quran.QItm0388()
            "QItm0397" -> com.daftari.app.build.quran.QItm0397()
            "QItm0398" -> com.daftari.app.build.quran.QItm0398()
            "Sys04" -> com.daftari.app.build.sys.Sys04()
            "Sys11" -> com.daftari.app.build.sys.Sys11()
            "Itm111" -> com.daftari.app.build.sys.Itm111()
            "Itm158" -> com.daftari.app.build.sys.Itm158()
            "Itm345" -> com.daftari.app.build.sys.Itm345()
            "Itm615" -> com.daftari.app.build.sys.Itm615()
            "Itm625" -> com.daftari.app.build.sys.Itm625()
            "Itm0197" -> com.daftari.app.build.sys.Itm0197()
            "S69Goals" -> com.daftari.app.build.sys.S69Goals()
            "S70Week" -> com.daftari.app.build.sys.S70Week()
            "S77Zenith" -> com.daftari.app.build.sys.S77Zenith()
            else -> null
        }
    } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null }
}
