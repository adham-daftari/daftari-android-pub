package com.daftari.sync

/**
 * What syncs, what stays on the device, and what must never leave it.
 *
 * This is the single source of truth for the answer the user needs before trusting sync. The
 * markdown table in docs/02-what-syncs.md is generated from this file.
 *
 * ⚠ (16 ديسمبر 2026) الجملة اللي كانت هنا قالت إن **SelfTest** بيفشل لو مفتاح في طبقة البيانات
 * ملوش تصنيف هنا. **مفيش `SelfTest` في الشجرة** — الجملة كانت بتوعد بحارس مش موجود، وده اللي
 * خلّى `daftari_khatma` (تقدّم الختمة بالصفحات) يفضل غير مصنَّف من غير ما حد ياخد باله.
 * الضمانة الفعلية دلوقتي: المفتاح غير المصنَّف **بيتحجب** من النسخة الاحتياطية
 * (`PrefsDump.mayBackUp` بيشترط `isClassified`) — وده فشل آمن، مش طمأنة.
 *
 * The default for anything unlisted is LOCAL_ONLY, never SYNC. A key added by a future screen is
 * therefore device-local until somebody decides otherwise on purpose, which is the only safe
 * direction for a rule the user is asked to trust.
 */
enum class SyncLevel {
    /** Travels to the user's Drive and comes back on another device. */
    SYNC,
    /**
     * Stays on this device: not uploaded to the user's Drive store, and not restored from it.
     * ⚠ The manual backup (`PrefsDump`) **does** carry it — that is a file the user moves by hand,
     * not an upload. Only unclassified keys and NEVER keys are withheld from it.
     */
    LOCAL_ONLY,
    /** Must never be uploaded under any setting. */
    NEVER
}

data class DataType(
    val id: String,
    val label: String,
    val store: String,
    val level: SyncLevel,
    val granularity: String,
    val reason: String,
    val conflict: String = "",
    val keys: List<String> = emptyList(),
    val prefixes: List<String> = emptyList(),
    /**
     * ملفات تفضيلات كاملة (SharedPreferences) بيخصّ النوع ده.
     * ليه محتاجينها: مفاتيح كتير بتتبني وقت التشغيل (`Store(ctx, key)` و`Kit.list(key)`)،
     * فقايمة مفاتيح بالإيد هتكون ناقصة من أول يوم وتقدّم إحساس تغطية كدّاب.
     * المفتاح اللي له تصنيف صريح بيغلب تصنيف الملف — عشان الإحداثيات تفضل `NEVER` جوّه ملف مسموح.
     */
    val files: List<String> = emptyList()
)

object SyncPolicy {

    val dataTypes: List<DataType> = listOf(

        // ─────────── يترافق ───────────
        DataType(
            id = "room:days",
            label = "يوميات الدفتر: النية + الأسئلة الستة + النجوم + التقدم",
            store = "Room · daftari.db · days",
            level = SyncLevel.SYNC,
            granularity = "سجل لكل تاريخ (yyyy-MM-dd) · كل حقل بيتزامن لوحده",
            reason = "ده قلب التطبيق: كلام المستخدم عن يومه. ضياعه أسوأ من أي حاجة تانية، " +
                "وقراءته على التابلت لازم تلاقي اللي كتبه على الموبايل.",
            conflict = "لكل حقل على حدة: الأحدث بيكسب، والقيمة المغلوبة بتتحفظ 30 يوم"
        ),
        DataType(
            id = "room:fixed_tasks",
            label = "قائمة العادات الثابتة (الاسم والترتيب والتشغيل)",
            store = "Room · daftari.db · fixed_tasks",
            level = SyncLevel.SYNC,
            granularity = "سجل لكل عادة · المفتاح id",
            reason = "قائمة العادات هي اللي بيتبني عليها ورد اليوم كله. عادة اتضافت على الموبايل " +
                "لازم تظهر على التابلت.",
            conflict = "الاسم/الترتيب/التشغيل: الأحدث بيكسب · الحذف بيكسب التعديل المتزامن"
        ),
        DataType(
            id = "room:fixed_task_state",
            label = "تنفيذ العادات كل يوم",
            store = "Room · daftari.db · fixed_task_state",
            level = SyncLevel.SYNC,
            granularity = "سجل لكل (تاريخ + عادة) · قيمة واحدة: done",
            reason = "علامة «عملتها النهاردة» هي المعلومة اللي المستخدم بيثق إنها محفوظة.",
            conflict = "أي كتابة متزامنة على نفس (اليوم، العادة) = الأحدث بيكسب؛ " +
                "مفيش حالة «نص منفّذ» فمفيش داعي لدمج"
        ),
        DataType(
            id = "room:prayer_state",
            label = "تسجيل الصلوات (أدّيتها)",
            store = "Room · daftari.db · prayer_state",
            level = SyncLevel.SYNC,
            granularity = "سجل لكل (تاريخ + صلاة) · يتزامن الحقل done فقط",
            reason = "سجل العبادة اليومي. لكن timeText نص بيتحسب من مواقيت الجهاز، " +
                "فمش بيتزامن: لو اتزامن هيظهر ميعاد مدينة تانية على جهاز تاني.",
            conflict = "done: الأحدث بيكسب · timeText: محلي، بيتحسب عند العرض"
        ),
        DataType(
            id = "room:hour_tasks",
            label = "مهام الساعات في اليوم",
            store = "Room · daftari.db · hour_tasks",
            level = SyncLevel.SYNC,
            granularity = "سجل لكل (تاريخ + ساعة) · المهمة و done",
            reason = "نفس منطق يوميات اليوم: شغل المستخدم على يومه.",
            conflict = "نص المهمة: الأحدث بيكسب · done: الأحدث بيكسب"
        ),
        DataType(
            id = "prefs:todos",
            label = "قائمة المهام (TodoStore)",
            store = "SharedPreferences · daftari_todos · todos",
            level = SyncLevel.SYNC,
            granularity = "سجل لكل مهمة · المفتاح id",
            reason = "مهام المستخدم: إضافة على جهاز لازم تظهر على التاني.",
            conflict = "لكل حقل · الحذف بيكسب التعديل المتزامن (مع نسخة في المهملات)"
        ),
        DataType(
            id = "prefs:reading",
            label = "موضع القراءة: آخر سورة وآية، صفحة المصحف، آخر كتاب",
            store = "SharedPreferences · daftari",
            level = SyncLevel.SYNC,
            granularity = "4 قيم مستقلة، كل واحدة آخر-يكسب",
            reason = "«أكمل من حيث توقفت» وعد في الماستر برومبت؛ ولازم يبقى نفس الموضع على أي جهاز.",
            conflict = "الأحدث بيكسب. تعارض موضعين مش مشكلة: الاتنين محفوظين في سطر التعارض",
            keys = listOf("lastReadSura", "lastReadAyah", "mushafPage", "libLast")
        ),
        DataType(
            id = "prefs:khatma",
            label = "الختمة: التشغيل والخطة والموضع والعدّاد",
            store = "SharedPreferences · daftari",
            level = SyncLevel.SYNC,
            granularity = "ختمة واحدة · كل حقل لوحده · العدّادات بتتجمع لكل جهاز",
            reason = "الختمة شغل متواصل على أكتر من جهاز؛ الموضع والعدد لازم يتجمّعوا مش يتنافسوا.",
            conflict = "on/days/start/sura/ayah: الأحدث بيكسب · done/count: مجموع كل الأجهزة",
            keys = listOf("khatmaOn", "khatmaDays", "khatmaStart", "khatmaSura", "khatmaAyah", "khatmaDone", "khatmaCount", "khatmaShown")
        ),
        DataType(
            id = "prefs:marks",
            label = "العلامات والمفضلة: آيات، كتب، بطاقات معرفة",
            store = "SharedPreferences · daftari",
            level = SyncLevel.SYNC,
            granularity = "مجموعة · كل عضو بيتزامن لوحده (إضافة/إزالة)",
            reason = "المفضلة بتتبني على مدى طويل؛ إزالة على جهاز وإضافة على التاني لازم يتصالحوا " +
                "عضو بعضو، مش مجموعة-بتغلب-مجموعة.",
            conflict = "لكل عضو: آخر إضافة/إزالة بتكسب · الأعضاء المختلفة بتتجمع (اتحاد)",
            keys = listOf("bookmarks", "libBm", "ayahMarks", "savedCards", "savedCardsOrder")
        ),
        DataType(
            id = "prefs:fasting",
            label = "الصيام والقضاء: أيام الصيام وقضاء الفوائت",
            store = "SharedPreferences · daftari",
            level = SyncLevel.SYNC,
            granularity = "مجموعة أيام + عدّاد واحد",
            reason = "سجل عبادة شخصي؛ المستخدم مش هيفتكر الأيام اللي صامها لو ضاعت.",
            conflict = "أيام: اتحاد الأعضاء لكل يوم · qadaFasts: الأحدث بيكسب",
            keys = listOf("fastingDays", "qadaFasts")
        ),
        DataType(
            id = "prefs:sabha",
            label = "السبحة: عدّاد النهاردة والهدف والمجموع",
            store = "SharedPreferences · daftari + sabha_log",
            level = SyncLevel.SYNC,
            granularity = "عدّاد لكل (تاريخ) بيتجمّع من الأجهزة · الهدف قيمة واحدة",
            reason = "التسبيح اللي اتعمل على الموبايل لازم يتحسب في مجموع التابلت. " +
                "لو أخدنا الأكبر بس، تسبيح جهاز كامل بيضيع.",
            conflict = "عدّادات الأيام: مجموع لكل الأجهزة · sabhaTarget: الأحدث بيكسب · " +
                "التصفير (reset) بيمسح اللي قبله بس",
            keys = listOf("sabhaCount", "sabhaTarget")
        ),
        DataType(
            id = "prefs:fiqh",
            label = "الاختيار الشرعي: المذهب وطريقة حساب المواقيت",
            store = "SharedPreferences · daftari",
            level = SyncLevel.SYNC,
            granularity = "قيمتان",
            reason = "اختيار المستخدم في الدين مش إعداد جهاز: لو ورّث على التابلت بمذهب تاني " +
                "هيقرا حكم غلط.",
            conflict = "الأحدث بيكسب",
            // ١ يناير ٢٠٢٧ — `methodManual` لازم يسافر مع `method`: لو الطريقة اتنقلت واليدوي لأ،
            // الجهاز الجديد بيرجع يغيّرها من البلد وده بيلغي اختيار المستخدم. و`methodConfirmed`
            // حالة عرض مربوطة بالطريقة، فبتسافر معاها.
            keys = listOf("madhhab", "method", "methodManual", "methodConfirmed")
        ),
        DataType(
            id = "prefs:usercontent",
            label = "محتوى المستخدم: إضافاته من لوحة الإدارة وقائمة الشيوخ",
            store = "SharedPreferences · daftari",
            level = SyncLevel.SYNC,
            granularity = "سجل لكل عنصر · حقل file بيتشال قبل الرفع",
            reason = "كتب وقصص ودروس كتبها المستخدم بنفسه. حقل file مسار ملف على الجهاز، " +
                "فبيتشال وبيتبعت باقي العنصر (والمستند نفسه محلي).",
            conflict = "لكل عنصر: الأحدث بيكسب · الحذف بيكسب (مع نسخة في المهملات)",
            keys = listOf("adminEntries", "sheikhs")
        ),

        // ─────────── محلي بس ───────────
        DataType(
            id = "prefs:look",
            label = "الشكل والخطوط: الثيم، الألوان، أحجام الخط، الأرقام، الحركة",
            store = "SharedPreferences · daftari",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "كل مفتاح مستقل",
            reason = "إعداد جهاز مش بيانات. مقاس خط 28 مناسب للموبايل ومش مناسب للتابلت، " +
                "ولون الشاشة مش حاجة المستخدم عايزها تتقلب على جهاز تاني.",
            keys = listOf(
                "home_hero", "reduce_motion", "focus_warmth", "touch_fx", "color_base", "color_accent",
                "color_paper", "mesh_tilt", "power_saving", "arabicDigits", "themeMode", "readerSize",
                "suraSize", "mushafFont", "tajweedColors", "pdfNight",
                "prevFilter", "startHour"
            )
        ),
        DataType(
            id = "prefs:alerts",
            label = "الأذان والتنبيهات: الأصوات، الإقامة، الصامت، النهي، التذكيرات",
            store = "SharedPreferences · daftari",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "كل مفتاح مستقل + off_/mode_/achoice_ لكل صلاة",
            reason = "كلها مرتبطة بالجهاز: الصوت اللي بيتشغّل، الساعة اللي المستخدم شايفها، " +
                "والاهتزاز. ناقلها بين الأجهزة بيعمل إزعاج مش راحة.",
            prefixes = listOf("off_", "mode_", "achoice_"),
            keys = listOf(
                "adhanVolume", "preReminderMin", "iqamaOn", "iqamaGapMin", "jamaahOn", "jamaahBeforeMin",
                "silenceOn", "silenceMin", "dhikrOn", "dhikrIntervalMin", "quietFrom", "quietTo",
                "jumuahOn", "jumuahAt", "fastOn", "fastAt", "barOn", "nahyMaster", "nahyFajr",
                "nahyIstiwa", "nahyAsr", "hifz_rem", "morningRem", "eveningRem", "kanzReminderMin"
            )
        ),
        // ٢٤ ديسمبر ٢٠٢٦ — الحارس (`verifySyncClassificationGuard`) رصد الملفين دول **جديدين
        // وغير مصنَّفين** على `8351ab9`. الحارس كان صح: أي ملف تفضيلات مش مصنَّف بيتحجب من
        // النسخة الاحتياطية بصمت. التصنيف تحت، ومكتوب سببه.
        DataType(
            id = "prefs:adhan_guard",
            label = "سجل حراسة الأذان: هل المنبّه ضرب، وهل الصوت اشتغل، والتعويضات",
            store = "SharedPreferences · adhan_guard · log_v1",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "صف لكل أذان في اليوم بمفتاح `yyyy-MM-dd|الصلاة`",
            reason = "ده سجل **الجهاز ده**: «المنبّه ضرب» و«الصوت اشتغل» معناهم صوت الجهاز اللي في " +
                "إيد المستخدم، مش حقيقة مشتركة. ومزامنته **بتضرّ**: لو جهاز قال «اتشغّل»، التاني " +
                "هيصدّق إن أذانه اشتغل ومش هيعوّضه — والمستخدم يفوّت الصلاة وهو مطمَّن.",
            keys = listOf("log_v1")
        ),
        DataType(
            id = "prefs:home_widgets",
            label = "وحدات الشاشة الرئيسية: أنواعها وترتيبها وحجم كل وحدة",
            store = "SharedPreferences · daftari_home_widgets · list_v1",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "مصفوفة [{id, span}] بالترتيب",
            reason = "ترتيب شبكة بيتعلق بعرض الشاشة: وحدة بعمودين مناسبة للموبايل ومش مناسبة لعمود " +
                "واحد على التابلت. نفس سبب `prefs:look` — إعداد جهاز مش بيانات.",
            keys = listOf("list_v1")
        ),
        DataType(
            id = "prefs:runtime",
            label = "حالة تشغيل مؤقتة: الترحيب، الحوارات، الشاشة المطلوب فتحها، عرض بطاقة الختمة",
            store = "SharedPreferences · daftari",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "كل مفتاح مستقل",
            reason = "لحظية أو خاصة بالجهاز؛ نقلها بين الأجهزة بيعمل سلوك غريب (حوار بيظهر تاني، " +
                "شاشة بتفتح لوحدها).",
            keys = listOf("welcomed", "batteryDialogShown", "pendingOpenDate", "khatmaCard", "khatmaSecs", "dhikrIdx")
        ),
        DataType(
            id = "prefs:pdfpage",
            label = "صفحة ملف PDF المختار",
            store = "SharedPreferences · daftari · pdfPage",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "رقم صفحة",
            reason = "رقم الصفحة معناه حاجة بالنسبة للملف الموجود على الجهاز ده بس. " +
                "الملف نفسه مش بيتزامن، فرقم صفحته مايتزامنش.",
            keys = listOf("pdfPage")
        ),
        DataType(
            id = "prefs:khatma_pages",
            label = "الختمة بالصفحات: الصفحات المعلّمة وخطتها وعدّاد ختماتها",
            store = "SharedPreferences · daftari_khatma",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "مجموعة صفحات (نص مضغوط) + مدة الخطة ويوم بدايتها + عدّاد واحد + علم ترحيل",
            reason = "دي ختمة المستخدم **بالصفحة** (604 صفحة) — غير «ختمة الآيات» اللي عدّادها " +
                "`khatmaCount` في `daftari`، والاتنين اسمهم قريب ومعناهم مختلف. المفاتيح دي كانت " +
                "**غير مصنَّفة بالسهو**، وكانت بتتحجب من النسخة الاحتياطية: المستخدم يغيّر جهاز أو " +
                "يعيد التثبيت، وختمته تروح. محلي بس دلوقتي بقصد: مزامنة الصفحات بين جهازين محتاجة " +
                "اتحاد مجموعتين مش آخر-يكسب، وسجل لطرفي التعارض. و`migrated_union_v1` علم بيوصف " +
                "الجهاز نفسه، فهو محلي بطبيعته.",
            conflict = "محلي بس: مفيش دمج دلوقتي. لما يتفعّل: الصفحات اتحاد · المدة ويوم البداية " +
                "آخر-يكسب كوحدة واحدة · العدّاد مجموع",
            keys = listOf("done_pages", "plan_days", "start_epoch_day", "pages_done", "migrated_union_v1")
        ),
        DataType(
            id = "prefs:hifz_store",
            label = "الحفظ والمراجعة: المراجعات والأخطاء والخطط وقايمة الختمات القديمة",
            store = "SharedPreferences · daftari_hifz",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "سجلات JSON لكل نوع + عدّادات",
            reason = "سجل حفظ المستخدم: المراجعات والأخطاء والخطط. الملف ده مكانش مسجّل هنا " +
                "وكان بيتحجب من النسخة الاحتياطية تمامًا — يعني سجل الحفظ بيضيع مع تغيير الجهاز. " +
                "محلي بس لأن المزامنة بين جهازين محتاجة دمج سجلات، وده شغل لوحده.",
            conflict = "محلي بس: مفيش دمج دلوقتي. المفاتيح بتتبني وقت التشغيل فالتصنيف بالملف.",
            files = listOf("daftari_hifz")
        ),
        DataType(
            id = "prefs:tools_store",
            label = "الأدوات: دفتر الصدقات والديون، مفكرة الدعاء، سجل القضاء، سجل الصيام، العائلة، البطاقات، الاجتماعات",
            store = "SharedPreferences · daftari_tools",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "قوايم JSON لكل أداة + عدّادات يومية",
            reason = "فلوس المستخدم وسجل عبادته: الصدقات والديون والقضاء والصيام والدعاء. " +
                "كان بيتصدّر بمسار تاني (`ToolsBackup`) اللي بيتكتب ومبيتقراش — فالبيانات كانت " +
                "بتطلع في ملف النسخة ومش بترجع. التصنيف هنا بيخلي `PrefsDump` يشيلها ويرجّعها.",
            conflict = "محلي بس: مفيش دمج. المفاتيح ديناميكية فالتصنيف بالملف.",
            files = listOf("daftari_tools")
        ),
        DataType(
            id = "prefs:dhikr_store",
            label = "الأذكار: عدّادات الأذكار وأهدافها وجدولة تنبيه كل نوع",
            store = "SharedPreferences · daftari_dhikr",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "مفاتيح ديناميكية بمقدمة `d_` + جدولة `nt_`/`nt_on_` لكل نوع ذكر",
            reason = "عدّاد المستخدم وأهدافه وجدولته — سجل عبادة، مش إعداد جهاز. الملف ده كان " +
                "**مش مسجّل هنا خالص**، فـ`PrefsDump` كان بيحجبه بالكامل: إعادة تثبيت أو جهاز " +
                "جديد وعدّادات الأذكار والأهداف ترجع صفر. محلي بس دلوقتي بقصد: دمج عدّادين " +
                "بين جهازين محتاج قاعدة مجموع مش آخر-يكسب، زي السبحة بالظبط.",
            conflict = "محلي بس: مفيش دمج دلوقتي. لما يتفعّل: العدّادات مجموع · الأهداف والجدولة آخر-يكسب",
            files = listOf("daftari_dhikr")
        ),
        DataType(
            id = "prefs:pray_store",
            label = "الصلاة: عدّاد الوضوء وسجل السنن وحالة أبواب الفقه",
            store = "SharedPreferences · daftari_pray",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "مفاتيح ديناميكية بمقدمة `p_` + سجلات JSON (وضوء، سنن)",
            reason = "سجل المستخدم في الوضوء والسنن — ضياعه ضياع عبادة مسجّلة، مش إعداد بيتظبط. " +
                "كان **مش مسجّل هنا خالص**، فكان بيتحجب من النسخة بالكامل. محلي بس لأن دمج " +
                "سجلين محتاج اتحاد سجلات مش آخر-يكسب.",
            conflict = "محلي بس: مفيش دمج دلوقتي. لما يتفعّل: السجلات اتحاد · العدّادات مجموع",
            files = listOf("daftari_pray")
        ),
        DataType(
            id = "prefs:podcast_store",
            label = "البودكاست: المفضلة والمضاف",
            store = "SharedPreferences · daftari_podcast",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "قايمة JSON واحدة + إعدادات",
            reason = "اختيارات المستخدم في البودكاست. كان بيتحجب من النسخة.",
            conflict = "محلي بس: مفيش دمج.",
            files = listOf("daftari_podcast")
        ),
        DataType(
            id = "prefs:ui_packs",
            label = "حزم الثيم واختيارات العرض",
            store = "SharedPreferences · daftari_ui",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "مفاتيح قصيرة",
            reason = "إعدادات عرض. مش كارثة لو ضاعت، بس بضع بايتات وفيها «الشكل اللي ظبطه».",
            conflict = "محلي بس.",
            files = listOf("daftari_ui")
        ),
        DataType(
            id = "prefs:crash_guard",
            label = "حارس الأعطال: حالة التشغيل وسلسلة التشغيل",
            store = "SharedPreferences · daftari_crash",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "مفتاحان",
            reason = "تشخيص للجهاز ده. مالوش معنى على جهاز تاني، ومش سر.",
            conflict = "محلي بس.",
            files = listOf("daftari_crash")
        ),
        DataType(
            id = "prefs:blk2_state",
            label = "شاشات بلوك 2: القضاء والخطوات وحالة الشاشات",
            store = "SharedPreferences · daftari_blk2",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "مفاتيح وسجلات JSON",
            reason = "فيه سجل قضاء المستخدم، فبيترجع. ⚠ وفيه إحداثيات المسجد " +
                "(`mosque_lat` و`mosque_lon`) — دي **`NEVER`** بتصنيف صريح للمفتاح، " +
                "والتصنيف الصريح بيغلب تصنيف الملف. من غير كده الموقع كان هيطلع في ملف النسخة.",
            conflict = "محلي بس: مفيش دمج. الإحداثيات مش بتطلع أبدًا.",
            files = listOf("daftari_blk2")
        ),
        DataType(
            id = "prefs:blk4_state",
            label = "شاشات بلوك 4: ملاحظات ومواضع",
            store = "SharedPreferences · daftari_live",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "مفاتيح وسجلات JSON",
            reason = "فيه ملاحظات ومواضع بيكتبها المستخدم. كان بيتحجب من النسخة.",
            conflict = "محلي بس: مفيش دمج.",
            files = listOf("daftari_live")
        ),
        DataType(
            id = "prefs:money_store",
            label = "شاشات المال: مبالغ وأشخاص وتواريخ",
            store = "SharedPreferences · daftari_money",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "قوايم JSON لكل شاشة",
            reason = "فلوس المستخدم. الاسم «شاشات» كان مضلّل، والمحتوى مش حالة عرض. " +
                "كان بيتحجب من النسخة.",
            conflict = "محلي بس: مفيش دمج.",
            files = listOf("daftari_money")
        ),
        DataType(
            id = "prefs:quran_store",
            label = "شاشات القرآن: ملاحظات ومصادر",
            store = "SharedPreferences · daftari_quran",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "قوايم JSON لكل شاشة",
            reason = "محتوى بيكتبه المستخدم (ملاحظات ومصادر). كان بيتحجب من النسخة.",
            conflict = "محلي بس: مفيش دمج.",
            files = listOf("daftari_quran")
        ),
        DataType(
            id = "prefs:sys_state",
            label = "شاشات النظام: عدّادات ومحاولات وعناوين",
            store = "SharedPreferences · daftari_sys",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "مفاتيح قصيرة",
            reason = "حالة شاشات وعدّادات. مش بيانات مستخدم، بس رخيصة فبتترجع بدل ما تفضل " +
                "دَين في قايمة محدش بيبص عليها.",
            conflict = "محلي بس.",
            files = listOf("daftari_sys")
        ),
        DataType(
            id = "prefs:occasions",
            label = "المناسبات: اسم المناسبة وتاريخها الهجري",
            store = "SharedPreferences · daftari_occasions",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "قايمة JSON واحدة (المفتاح items)",
            reason = "مناسبات بيكتبها المستخدم (اسم + يوم + شهر هجري). كانت **متستخبية عن الفحص** " +
                "لأن اسم الملف ثابت (`private const val SP`) مش نص حرفي جوّه النداء، فكانت بتتحجب " +
                "من النسخة من غير ما حد يشوفها.",
            conflict = "محلي بس: مفيش دمج.",
            files = listOf("daftari_occasions")
        ),
        DataType(
            id = "prefs:error_reports",
            label = "بلاغات أخطاء المحتوى اللي بيكتبها المستخدم",
            store = "SharedPreferences · error_reports",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "قايمة JSON واحدة (المفتاح list)",
            reason = "البلاغ بيتكتب بلا أي بيانات عن المبلّغ، والتوثيق في `ErrorReports` بيقول " +
                "صريح إنه **بيتقرا من النسخة الاحتياطية**. وكان متحجب عنها. " +
                "نفس سبب التخفي: اسم الملف ثابت مش نص حرفي.",
            conflict = "محلي بس: مفيش دمج.",
            files = listOf("error_reports")
        ),
        DataType(
            id = "prefs:tilawa_store",
            label = "التسميع: آخر الجلسات وعدّاد الأخطاء لكل آية",
            store = "SharedPreferences · daftari_tilawa",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "قايمتان JSON (sessions · mistakes)",
            reason = "نتايج تسميع المستخدم. منفصل عن `HifzStore` بقصد، ومكانش مسجّل هنا خالص.",
            conflict = "محلي بس: مفيش دمج.",
            files = listOf("daftari_tilawa")
        ),
        DataType(
            id = "prefs:nav_memo",
            label = "آخر شاشة مفتوحة (استعادة الموضع عند إعادة التشغيل)",
            store = "SharedPreferences · daftari_nav",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "مفتاحان (اسم الكلاس + وسائطه)",
            reason = "حالة تنقّل للجهاز ده. نقلها بين الأجهزة بيفتح شاشة غلط على الجهاز التاني، " +
                "بس رخيصة فبتترجع بدل ما تفضل دَين في قايمة.",
            conflict = "محلي بس.",
            files = listOf("daftari_nav")
        ),
        DataType(
            id = "prefs:scroll_memo",
            label = "مواضع التمرير لكل شاشة",
            store = "SharedPreferences · daftari_scroll",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "رقم لكل مفتاح شاشة",
            reason = "مواضع تمرير على جهاز واحد بمقاس شاشة واحد؛ مش بيانات مستخدم.",
            conflict = "محلي بس.",
            files = listOf("daftari_scroll")
        ),
        DataType(
            id = "file:packs",
            label = "حزم المحتوى المنزّلة (صور المصحف، التلاوات، الأذكار، الحديث، التفسير) + فهرسها",
            store = "ملفات في مجلد التطبيق الخاص ومجلده الخارجي، مع فهرسها",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "ملفات كاملة",
            reason = "محتوى قابل للتنزيل (1.5–2.5 جيجا) ليه بصمة ونسخة في الكتالوج. " +
                "رفعه لمخزن المستخدم هيملّي مساحته بلا فايدة؛ التنزيل من الكتالوج أرخص وأأمن.",
            conflict = "لا ينطبق"
        ),
        DataType(
            id = "file:eventslog",
            label = "سجل أحداث الإشعارات (filesDir/events.log)",
            store = "ملف · filesDir",
            level = SyncLevel.LOCAL_ONLY,
            granularity = "ملف",
            reason = "تشخيص لجهاز واحد؛ مفيش معنى لدمج سجلين لأجهزة مختلفة.",
            conflict = "لا ينطبق"
        ),

        // ─────────── مش بيتزامن أبدًا ───────────
        DataType(
            id = "prefs:location",
            label = "الموقع: الإحداثيات واسم المدينة والمنطقة الزمنية",
            store = "SharedPreferences · daftari",
            level = SyncLevel.NEVER,
            granularity = "5 مفاتيح",
            reason = "الإحداثيات أدق بيان شخصي في التطبيق، والماستر برومبت بيقول «مفيش جمع بيانات». " +
                "وكمان المفاتيح دي بتتكتب من GPS ومن اختيار المدينة مع بعض، فمينفعش تتزامن " +
                "من غير ما نفصل الاتنين الأول. كل جهاز بيحدد موقعه لوحده.",
            keys = listOf("lat", "lon", "cityName", "city_tz", "location_set")
        ),
        DataType(
            id = "prefs:pdfuri",
            label = "مسار ملف PDF اللي اختاره المستخدم (SAF URI)",
            store = "SharedPreferences · daftari · pdfUri",
            level = SyncLevel.NEVER,
            granularity = "نص",
            reason = "مسار داخلي على الجهاز ده، مالوش معنى على غيره، وبيكشف مكان ملفات المستخدم.",
            keys = listOf("pdfUri")
        ),
        DataType(
            id = "prefs:sounds",
            label = "أصوات نغمات اختارها المستخدم (نسخ في تخزين التطبيق)",
            store = "SharedPreferences · daftari · snd_*",
            level = SyncLevel.NEVER,
            granularity = "مسارات ملفات",
            reason = "مسارات ملفات محلية، مش بيانات.",
            prefixes = listOf("snd_")
        ),
        DataType(
            id = "prefs:mosque_location",
            label = "إحداثيات المسجد المحفوظة (جوّه ملف شاشات بلوك 2)",
            store = "SharedPreferences · daftari_blk2 · mosque_lat/mosque_lon",
            level = SyncLevel.NEVER,
            granularity = "رقمان",
            reason = "`P04Steps:76-77` بينسخ `prefs.lat/lon` هنا. ده **موقع المستخدم**، " +
                "والماستر برومبت بيقول إن الموقع ما بيطلعش من الجهاز — والنسخة الاحتياطية ملف " +
                "ممكن يتشحن على واتساب. التصنيف الصريح هنا بيغلب تصنيف الملف (`prefs:blk2_state`).",
            keys = listOf("mosque_lat", "mosque_lon")
        ),
        DataType(
            id = "prefs:sync_auth",
            label = "بصمة الجهاز وتوكنات جوجل",
            store = "SharedPreferences · daftari_sync_auth",
            level = SyncLevel.NEVER,
            granularity = "معرّفات وتوكنات",
            reason = "توكن بيفتح مخزن المستخدم، وبصمة الجهاز. مفيش نسخة منهم في أي حاجة بتطلع، " +
                "وكل جهاز بيسجّل دخوله بنفسه. (الملف ده مستثنى من `PrefsDump` أصلًا بالاسم.)",
            conflict = "مش بيتزامن أبدًا",
            files = listOf("daftari_sync_auth")
        ),
        DataType(
            id = "secret:google",
            label = "توكنات جوجل (access + refresh) وبصمة الجهاز",
            store = "AndroidKeyStore · مش في التفضيلات",
            level = SyncLevel.NEVER,
            granularity = "سر",
            reason = "التوكن بيفتح مخزن المستخدم. مفيش نسخة منه في أي حاجة بتترفع، " +
                "وكل جهاز بيسجّل دخوله بنفسه.",
            prefixes = listOf("token", "device_id", "deviceId")
        ),
        DataType(
            id = "secret:keystore",
            label = "مفاتيح مربوطة بالجهاز في AndroidKeyStore (صندوق الأمانة، توقيع الحزم، قفل المحتوى، توكنات المزامنة)",
            store = "AndroidKeyStore · مش في التفضيلات",
            level = SyncLevel.NEVER,
            granularity = "مفاتيح AES/HMAC غير قابلة للتصدير",
            reason = "أسماء `daftari_amanah_v1` · `daftari_pack_v1` · `daftari_secret_v1` · " +
                "`daftari_sync_tokens` **مش مخازن تفضيلات** — دي أسماء مفاتيح في AndroidKeyStore، " +
                "والمفتاح نفسه ما بيخرجش من الجهاز بالتصميم. أي نسخة منها على جهاز تاني بتبقى " +
                "بلا معنى (والـGCM هيرفضها)، وأي محاولة لنقلها = تسريب. **خط أحمر: لا تُسجَّل " +
                "كمخزن ولا تتحط تحت بند «محلي».**",
            conflict = "مش بيتزامن أبدًا"
        )
    )

    private val byKey: Map<String, DataType> = buildMap {
        for (dt in dataTypes) for (k in dt.keys) put(k, dt)
    }

    private val prefixRules: List<Pair<String, DataType>> = buildList {
        for (dt in dataTypes) for (p in dt.prefixes) add(p to dt)
    }

    private val byFile: Map<String, DataType> = buildMap {
        for (dt in dataTypes) for (f in dt.files) put(f, dt)
    }

    /** النوع المسؤول عن ملف تفضيلات، أو null لو الملف مش مسجّل. */
    fun dataTypeForFile(file: String): DataType? = byFile[file]

    /** مستوى ملف مش مسجّل = `LOCAL_ONLY` زي المفتاح، بس **مش مصنَّف** (شوف `isFileClassified`). */
    fun classifyFile(file: String): SyncLevel = byFile[file]?.level ?: SyncLevel.LOCAL_ONLY

    /** الملف مسجّل صراحة؟ */
    fun isFileClassified(file: String): Boolean = byFile.containsKey(file)

    /**
     * المفتاح في ملف معيّن: التصنيف الصريح للمفتاح بيغلب تصنيف الملف.
     * كده إحداثيات جوّه ملف مسموح بتفضل `NEVER`.
     */
    fun levelOf(file: String, key: String): SyncLevel = dataTypeFor(key)?.level ?: classifyFile(file)

    /** المفتاح ده مسموح يطلع من الجهاز؟ (باسم الملف، عشان المفاتيح الديناميكية). */
    fun mayLeaveDevice(file: String, key: String): Boolean = levelOf(file, key) != SyncLevel.NEVER

    /** المفتاح ده مصنَّف — بمفتاحه أو بملفه؟ */
    fun isClassified(file: String, key: String): Boolean = dataTypeFor(key) != null || isFileClassified(file)

    /** The level for one SharedPreferences key. Unlisted keys are device-local by design. */
    fun classifyKey(key: String): SyncLevel {
        byKey[key]?.let { return it.level }
        for ((prefix, dt) in prefixRules) if (key.startsWith(prefix)) return dt.level
        return SyncLevel.LOCAL_ONLY
    }

    fun dataTypeFor(key: String): DataType? {
        byKey[key]?.let { return it }
        for ((prefix, dt) in prefixRules) if (key.startsWith(prefix)) return dt
        return null
    }

    fun dataType(id: String): DataType = dataTypes.first { it.id == id }

    fun syncKeys(): List<String> = dataTypes.filter { it.level == SyncLevel.SYNC }.flatMap { it.keys }


    /** Record prefix -> data type id. A record type with no entry is treated as LOCAL_ONLY. */
    private val recordTypes: Map<String, String> = mapOf(
        "days" to "room:days",
        "fixed_tasks" to "room:fixed_tasks",
        "fixed_task_state" to "room:fixed_task_state",
        "prayer_state" to "room:prayer_state",
        "hour_tasks" to "room:hour_tasks",
        "todo" to "prefs:todos",
        "sabha" to "prefs:sabha",
        "admin" to "prefs:usercontent",
        "sheikh" to "prefs:usercontent",
        "packs" to "file:packs",
        "events" to "file:eventslog",
        "secret" to "secret:google"
    )

    /** The level for one record id such as `days:2026-12-13` or `prefs:bookmarks`. */
    fun levelForRecord(record: String): SyncLevel {
        val prefix = record.substringBefore(':')
        if (prefix == "prefs") return classifyKey(record.substringAfter(':', ""))
        val typeId = recordTypes[prefix] ?: return SyncLevel.LOCAL_ONLY
        return dataTypes.firstOrNull { it.id == typeId }?.level ?: SyncLevel.LOCAL_ONLY
    }

    /** Whether anything belonging to this record may leave the device. */
    fun mayLeaveRecord(record: String): Boolean = levelForRecord(record) != SyncLevel.NEVER

    /** Whether a key is allowed to appear in anything that leaves the device. */
    fun mayLeaveDevice(key: String): Boolean = classifyKey(key) != SyncLevel.NEVER

    /**
     * المفتاح له تصنيف صريح؟ المفتاح اللي مش في الجدول بيقع على `LOCAL_ONLY`، **وده غياب
     * تصنيف مش تصنيف**. الفرق مهم في مسار النسخ: «مسموح إلا» بيطلّع أي مفتاح جديد حد نسي
     * يصنّفه، و«ممنوع إلا» بيحجبه. في تطبيق فيه إحداثيات وسجلات، الفشل الآمن هو الحجب.
     */
    fun isClassified(key: String): Boolean = dataTypeFor(key) != null

    /*
     * (15 ديسمبر 2026) قايمة `APP_PREFS_KEYS` اتشالت: 80 مفتاح مكتوبين بالإيد وما كانش ليهم
     * ولا قارئ واحد في الشجرة — تعريف وبس.
     * (16 ديسمبر 2026) تصحيح: الجملة اللي كانت هنا قالت «أي مفتاح جديد بيتصدّر تلقائيًا»، ودي
     * **غلط**. `PrefsDump` بيكتشف كل ملفات التفضيلات، لكن `mayBackUp` بيشترط `isClassified`
     * كمان — فالمفتاح اللي مش مكتوب في الجدول ده **بيتحجب**. اللي بيتصدّر تلقائيًا هو المفتاح
     * **المصنَّف**، مش أي مفتاح.
     */

    /** Dynamic keys the app builds per prayer; listed so the table shows them by name. */
    val DYNAMIC_KEY_SAMPLES: List<String> = listOf(
        "off_Fajr", "off_Dhuhr", "off_Asr", "off_Maghrib", "off_Isha",
        "mode_Fajr", "mode_Dhuhr", "mode_Asr", "mode_Maghrib", "mode_Isha",
        "achoice_Fajr", "achoice_Dhuhr", "achoice_Asr", "achoice_Maghrib", "achoice_Isha",
        "snd_adhan_custom"
    )


    /** The whole markdown document (header + table + limits) that docs/02-what-syncs.md must equal. */
    fun toDocument(): String {
        val sb = StringBuilder()
        sb.append("# إيه اللي بيتزامن في دفتري ، الجدول الكامل\n\n")
        sb.append("**ده الجدول اللي المستخدم لازم يعرفه قبل ما يعتمد على المزامنة.** مفيش صف هنا مكتوب بالرأي:\n")
        sb.append("كل نوع بيانات موجود فعلًا في طبقة البيانات، ومصنَّف في جدول واحد،\n")
        sb.append("والجدول نفسه هو المرجع الوحيد،\n")
        sb.append("**تصحيح (15 ديسمبر 2026): مفيش اختبار بيفرض ده.** الجملة دي كانت بتوعد بحماية مش موجودة في الشجرة. الضمانة الفعلية الوحيدة إن **النسخة الاحتياطية اليدوية بتكتشف كل ملفات التفضيلات** (`PrefsDump`)، فأي مفتاح **مصنَّف** بيتصدّر تلقائيًا، والمفتاح اللي ملوش تصنيف هنا **بيتحجب**. التصنيف هنا بيفرق في مزامنة Drive، وفي النسخة الاحتياطية اليدوية كمان.\n\n")
        sb.append("**التلات مستويات:**\n\n")
        sb.append("· **بيتزامن**: بيروح لمخزن المستخدم الخاص (مجلد بيانات التطبيق في Google Drive) وبيرجع على أي جهاز.\n")
        sb.append("· **محلي بس**: بيفضل على الجهاز. مش بيترفع ومش بيرجع. مش ضياع: الإعدادات بتتظبط في ثانية.\n")
        sb.append("· **مش بيتزامن أبدًا**: خط أحمر مبرمج: الموقع، مسارات ملفات، توكنات. مفيش إعداد بيفتحه.\n\n")
        sb.append("**بره الجدول ده خالص:** قاعدة المراجعة (8 جداول) وتسجيلات التسميع و19 ملف تفضيلات تاني — دول كلهم في **النسخة الاحتياطية اليدوية** ومش في مزامنة Drive.\n\n")
        sb.append("**القاعدة الافتراضية:** أي مفتاح جديد مش موجود في الجدول = **محلي بس**. يعني مفتاح بيضيفه مطور\n")
        sb.append("في شاشة جديدة مايقدرش يتسرّب للمخزن بالغلط؛ لازم حد يقرر ويتكتب في الجدول.\n\n")
        sb.append(toMarkdown())
        sb.append("## إجمالي الصورة\n\n")
        val byLevel = dataTypes.groupBy { it.level }
        for (level in listOf(SyncLevel.SYNC, SyncLevel.LOCAL_ONLY, SyncLevel.NEVER)) {
            val list = byLevel[level] ?: emptyList()
            sb.append("· **").append(level.name).append("**: ").append(list.size).append(" نوع بيانات، ")
                .append(list.sumOf { it.keys.size + it.prefixes.size }).append(" مفتاح/نمط.\n")
        }
        sb.append("\n## اللي مش بيتزامن أبدًا ، وليه ده مش تنازل\n\n")
        sb.append("· **الموقع** مش بيترفع. الماستر برومبت بيقول «مفيش جمع بيانات»، والإحداثيات أدق بيان شخصي في\n")
        sb.append("  التطبيق. كل جهاز بيحدد موقعه بنفسه، ومواقيت الصلاة بتتحسب على الجهاز.\n")
        sb.append("· **توكنات جوجل** مش بتترفع (بديهي)، وكل جهاز بيسجّل دخوله بنفسه.\n")
        sb.append("· **مسارات الملفات** (صوت اختاره المستخدم، ملف PDF) مالهاش معنى على جهاز تاني.\n\n")
        sb.append("## حدود لازم تتقال للمستخدم\n\n")
        sb.append("· **المزامنة مش نسخة احتياطية سحابية عامة**: الملفات بتتحفظ في مجلد بيانات التطبيق الخاص، مش في\n")
        sb.append("  Drive بتاع المستخدم اللي بيشوفه. لو مسح التطبيق ومسح بياناته من جوجل، البيانات بتروح.\n")
        sb.append("· **حزم المحتوى (صور المصحف والتلاوات) مش بتتزامن**: بتتنزّل تاني من الكتالوج على كل جهاز.\n")
        sb.append("· **الاستيراد اليدوي بيحل محل الأقدم بس**: ملف قديم مش بيمسح قيمة أحدث على الجهاز.\n")
        return sb.toString()
    }

    /** Markdown for docs/02-what-syncs.md; the doc is generated, never hand-edited. */
    fun toMarkdown(): String {
        val sb = StringBuilder()
        val order = listOf(SyncLevel.SYNC, SyncLevel.LOCAL_ONLY, SyncLevel.NEVER)
        val titles = mapOf(
            SyncLevel.SYNC to "بيتزامن",
            SyncLevel.LOCAL_ONLY to "محلي بس",
            SyncLevel.NEVER to "مش بيتزامن أبدًا"
        )
        for (level in order) {
            sb.append("## ").append(titles[level]).append('\n').append('\n')
            sb.append("| # | نوع البيانات | مكانه | التفصيل | ليه | قاعدة التعارض |\n")
            sb.append("|---|---|---|---|---|---|\n")
            var i = 0
            for (dt in dataTypes.filter { it.level == level }) {
                i++
                sb.append("| ").append(i).append(" | **").append(dt.label).append("** | `")
                    .append(dt.store).append("` | ").append(dt.granularity).append(" | ")
                    .append(dt.reason).append(" | ")
                    .append(if (dt.conflict.isEmpty()) "،" else dt.conflict).append(" |\n")
            }
            sb.append('\n')
        }
        return sb.toString()
    }
}
