package com.daftari.app.data

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("daftari", Context.MODE_PRIVATE)
    /** مخزن الأدوات — fastlog وسجلات الأدوات ساكنة هنا. */
    private val tools = ctx.getSharedPreferences("daftari_tools", Context.MODE_PRIVATE)
    /** بطاقة أعلى الرئيسية: mihrab (المحراب) أو off (بدون). «سماء اليوم» من v12 لم تُبنَ بعد. */
    var homeHero: String
        get() = sp.getString("home_hero", "mihrab") ?: "mihrab"
        set(v) { sp.edit().putString("home_hero", v).apply() }

    /** ترحيب أول مرة (بند ٣٧٧): بيتعرض مرة واحدة أعلى الرئيسية وبعدها ما بيرجعش. */
    var welcomed: Boolean
        get() = sp.getBoolean("welcomed", false)
        set(v) { sp.edit().putBoolean("welcomed", v).apply() }

    /** تقليل الحركة (قسم «ضياء»: نسخة ساكنة للرسم). */
    /**
     * تقليل الحركة. **بيقرا الإعداد ووضع الثبات مع بعض** (`blk2s_mode_stability`، نفس ملف
     * الإعدادات): وضع الثبات في S151 معناه «الحركة تتوقف»، فبدل ما نلمس سبعة قراء
     * لـreduceMotion في الشجرة، الوضع بيدخل من هنا — وأي قارئ جديد بياخده تلقائيًا.
     */
    var reduceMotion: Boolean
        get() = sp.getBoolean("reduce_motion", false) || sp.getBoolean("blk2s_mode_stability", false)
        // **السيتر لازم يطفي المصدرين.** كان بيكتب `reduce_motion` بس، فلو «وضع الثبات» شغّال
        // كان الجيتر بيرجّع true تاني في نفس اللحظة — والسويتش بيرفض يقفل والمستخدم مش عارف ليه.
        // إطفاء «تقليل الحركة» معناه إطفاء الوضعين، لأن الاتنين نفس المعنى.
        set(v) { sp.edit().putBoolean("reduce_motion", v).putBoolean("blk2s_mode_stability", if (v) sp.getBoolean("blk2s_mode_stability", false) else false).apply() }

    /** وضع التركيز: دفء لون الورق بحساس الإضاءة المحيطة (مطفأ افتراضيًا). */
    var focusWarmth: Boolean
        get() = sp.getBoolean("focus_warmth", false)
        set(v) = sp.edit().putBoolean("focus_warmth", v).apply()

    /** أثر اللمس البصري (ضياء، البند ١٣): تموّج ونجمة وعلامة حفظ. */
    var touchFx: Boolean
        get() = sp.getBoolean("touch_fx", true)
        set(v) = sp.edit().putBoolean("touch_fx", v).apply()

    /** استوديو الألوان (ضياء، البند ٧): تلات ألوان يشتق منها الثيم. */
    var colorBase: Int
        get() = sp.getInt("color_base", AppColors.c_0f3d2e)
        set(v) = sp.edit().putInt("color_base", v).apply()
    var colorAccent: Int
        get() = sp.getInt("color_accent", AppColors.c_c9a227)
        set(v) = sp.edit().putInt("color_accent", v).apply()
    var colorPaper: Int
        get() = sp.getInt("color_paper", AppColors.c_fbf7ef)
        set(v) = sp.edit().putInt("color_paper", v).apply()

    /** نسيج المشربية: يتحرك مع ميل الجهاز (اختياري، مطفأ افتراضيًا). */
    var meshTilt: Boolean
        get() = sp.getBoolean("mesh_tilt", false)
        set(v) = sp.edit().putBoolean("mesh_tilt", v).apply()

    /** توفير الطاقة: يوقف الحركة والضبابية. */
    var powerSaving: Boolean
        get() = sp.getBoolean("power_saving", false)
        set(v) { sp.edit().putBoolean("power_saving", v).apply() }

    /**
     * الأرقام المعتمدة: **غربية 0-9**. ده قرار المستخدم بكلامه، مرتين:
     * · ١٢ ديسمبر ٢٠٢٦ ٧:٢١م: «احنا متفقين على ارقام هتكون مش هنديه الارقام اللي احنا
     *   معتمدينها الارقام اللي هو زي كده 123655488».
     * · ١٣ ديسمبر ٢٠٢٦ ٣:١٥م: رجع للموضوع وأكّد إن المقصود 1 2 3 4.
     * التسمية اللي بتتلخبط: «٠١٢٣» اسمها الهندية / العربية الشرقية، وهي اللي مش معتمدة.
     * القيمة الافتراضية كانت `true` (هندية) بالغلط لحد ١٤ ديسمبر — الكود مشي عكس التعليق
     * اللي فوقه. المفتاح فاضل زي ما هو: اللي عايز الهندية بيولّعها من الإعدادات واختياره بيتحفظ.
     */
    // ٢٣ ديسمبر ٢٠٢٦ — **`arabicDigits` اتمحى.** قرار المستخدم: «التطبيق كله 1234،
    // والهندي جوّه المصحف بس». مفيش إعداد ولا مفتاح محفوظ — التحويل الوحيد هو
    // `U.ayahNum()` اللي بيستخدمه المصحف. أي كود كان بيقرا المفتاح بقى `false`.


    /**
     * ITM-0057: تصحيح يدوي للتاريخ الهجري بالأيام (−٢..+٢).
     * بداية الشهر مش واحدة في كل بلد، فالمستخدم بيصحّحها بنفسه بدل ما التطبيق يفرض
     * عليه يومًا. الصفر معناه «زي أم القرى بلا تصحيح».
     */
    /**
     * ITM-0137: عدّاد الركعات بحساس القرب. الإعداد بيتحفظ، فمش لازم المستخدم يفعّله
     * من الأول كل مرة يفتح الشاشة.
     */
    var rakatProximity: Boolean
        get() = sp.getBoolean("rakatProximity", false)
        set(v) = sp.edit().putBoolean("rakatProximity", v).apply()

    var hijriOffset: Int
        get() = sp.getInt("hijriOffset", 0).coerceIn(-2, 2)
        set(v) = sp.edit().putInt("hijriOffset", v.coerceIn(-2, 2)).apply()

    /**
     * ٣١ ديسمبر ٢٠٢٦ — وقت آخر نسخة احتياطية ناجحة (ملي ثانية)، ٠ = مفيش.
     * بيتكتب في `MoreFragment` بعد ما `BackupZip.write` ترجّع عدد الملفات —
     * يعني بعد نجاح التصدير فعلًا، مش عند الضغط على الزرار.
     */
    var lastBackupAt: Long
        get() = sp.getLong("backup.lastAt", 0L)
        set(v) { sp.edit().putLong("backup.lastAt", v).apply() }
    /** 0 = حسب النظام، 1 = نهاري، 2 = ليلي */
    var themeMode: Int
        get() = sp.getInt("themeMode", 0)
        set(v) = sp.edit().putInt("themeMode", v).apply()
    var startHour: Int
        get() = sp.getInt("startHour", 7)
        set(v) = sp.edit().putInt("startHour", v).apply()
    var pendingOpenDate: String?
        get() = sp.getString("pendingOpenDate", null)
        set(v) = sp.edit().putString("pendingOpenDate", v).apply()

    var lat: Double
        get() = java.lang.Double.longBitsToDouble(sp.getLong("lat", java.lang.Double.doubleToRawLongBits(30.0444)))
        set(v) = sp.edit().putLong("lat", java.lang.Double.doubleToRawLongBits(v)).apply()
    var lon: Double
        get() = java.lang.Double.longBitsToDouble(sp.getLong("lon", java.lang.Double.doubleToRawLongBits(31.2357)))
        set(v) = sp.edit().putLong("lon", java.lang.Double.doubleToRawLongBits(v)).apply()
    /** هل اختار المستخدم مدينة أو ثبت موقعًا؟ افتراضيات القاهرة ليست موقع مستخدم. */
    var locationSet: Boolean
        get() = sp.getBoolean("location_set", false)
        set(v) = sp.edit().putBoolean("location_set", v).apply()
    var cityName: String
        get() = sp.getString("cityName", "القاهرة") ?: "القاهرة"
        set(v) = sp.edit().putString("cityName", v).apply()
    /**
     * ١ يناير ٢٠٢٧ — **المدينة بتتخزن بالـ`geonameid`** (قرار Main): الاسم للعرض بس.
     * صفر = لسه ما اتحدّدتش من الملف (الافتراضي القديم «القاهرة» اسم، مش اختيار).
     */
    var cityId: Int
        get() = sp.getInt("city_id", 0)
        set(v) = sp.edit().putInt("city_id", v).apply()
    /** تذكير التحفيظ اليومي بالدقائق من منتصف الليل. -1 = مغلق. */
    var hifzRem: Int
        get() = sp.getInt("hifz_rem", -1)
        set(v) = sp.edit().putInt("hifz_rem", v).apply()
    /** اسم المستخدم — اختياري، بيظهر في ترحيب الرئيسية. */
    var userName: String
        get() = sp.getString("user_name", "") ?: ""
        set(v) = sp.edit().putString("user_name", v).apply()
    /** الزخرفة الرمزية في الملف الشخصي (بلا صور). */
    var avatarStyle: String
        get() = sp.getString("avatar_style", "هلال") ?: "هلال"
        set(v) = sp.edit().putString("avatar_style", v).apply()
    /** منطقة زمنية للمدينة المختارة (IANA). فراغ = منطقة الجهاز. */
    /**
     * منطقة المدينة. الافتراضي **Africa/Cairo** لأن المدينة الافتراضية «القاهرة» وإحداثياتها
     * هي الافتراضي كمان (`lat`/`lon`). قبل كده كان الافتراضي فاضي، فـ`PrayerEngine.zoneOf`
     * كان بيرجع منطقة الجهاز، وأول تشغيل على جهاز بتوقيت تاني كان بيعرض مواقيت القاهرة
     * متزحلقة بفرق توقيت الجهاز — حساب صح ورسم غلط.
     * اللي بيختار «موقعي» بيكتب "" صريح (`DeviceLocation`)، والقيمة المخزّنة بتغلب الافتراضي.
     */
    var cityTz: String
        get() = sp.getString("city_tz", "Africa/Cairo") ?: "Africa/Cairo"
        set(v) = sp.edit().putString("city_tz", v).apply()
    /**
     * آخر جدولة منبّه حصلت بدقة تقريبية (الصلاحية مش ممنوحة). الشاشة بتقراها عشان تقول
     * للمستخدم إن الأذان ممكن يتأخر — بدل ما تفشل الجدولة في صمت.
     */
    var exactAlarmBlocked: Boolean
        get() = sp.getBoolean("exact_alarm_blocked", false)
        set(v) = sp.edit().putBoolean("exact_alarm_blocked", v).apply()
    /**
     * سبب رفض ملف سجل المراجعة وقت الاسترجاع. فاضي = مفيش رفض.
     * الشاشة بتقراه وتقوله للمستخدم — الرفض الصامت معناه إن المستخدم يفتكر إن النسخة رجعت.
     */
    /** عدّاد الركعات: بيتحفظ مع كل زيادة، فدوران الشاشة أو قتل التطبيق ما بيرجّعوش صفر. */
    var rakatCount: Int
        get() = sp.getInt("rakat_count", 0)
        set(v) = sp.edit().putInt("rakat_count", v).apply()
    var rakatTarget: Int
        get() = sp.getInt("rakat_target", 2)
        set(v) = sp.edit().putInt("rakat_target", v).apply()

    /**
     * المنبّه **ما اتسجّلش خالص** (الدقيق والتقريبي الاتنين فشلوا). حاجة تانية غير
     * `exactAlarmBlocked`: هناك المنبّه موجود بس متأخر، وهنا مش موجود أصلاً.
     */
    var alarmHardFail: Boolean
        get() = sp.getBoolean("alarm_hard_fail", false)
        set(v) = sp.edit().putBoolean("alarm_hard_fail", v).apply()

    // ٢٣ ديسمبر ٢٠٢٦ — `restoreReviewError` اتشال: السيتَر موجود ومحدش بينادي عليه،
    // والقيمة محدش بيقراها (`grep` على الشجرة كلها: تعريف واحد بس). كود ميت مش «احتياطي».
    var method: String
        get() = sp.getString("method", "EGYPTIAN") ?: "EGYPTIAN"
        set(v) = sp.edit().putString("method", v).apply()

    /**
     * ١ يناير ٢٠٢٧ — المستخدم اختار الطريقة بإيده. **الاختيار اليدوي فوق الكل**:
     * تحديد موقع جديد مايغيّرش الطريقة لو العلم ده true (قرار Main).
     */
    var methodManual: Boolean
        get() = sp.getBoolean("methodManual", false)
        set(v) = sp.edit().putBoolean("methodManual", v).apply()

    /**
     * ١ يناير ٢٠٢٧ — **المستخدم شاف الطريقة ووافق عليها مرة واحدة** (قرار Main).
     * السطر بيفضل ظاهر لكل مستخدم لحد ما يدوس اسم الطريقة مرة. كده مش محتاجين نغطي
     * كل بلد في العالم: كل واحد شاف اللي بيحسب عليه ووافق.
     */
    var methodConfirmed: Boolean
        get() = sp.getBoolean("methodConfirmed", false)
        set(v) = sp.edit().putBoolean("methodConfirmed", v).apply()
    var madhhab: String
        get() = sp.getString("madhhab", "SHAFI") ?: "SHAFI"
        set(v) = sp.edit().putString("madhhab", v).apply()
    fun offset(prayer: String): Int = sp.getInt("off_$prayer", 0)
    fun setOffset(prayer: String, v: Int) = sp.edit().putInt("off_$prayer", v).apply()
    fun adhanMode(prayer: String): String = sp.getString("mode_$prayer", "full") ?: "full"
    fun setAdhanMode(prayer: String, v: String) = sp.edit().putString("mode_$prayer", v).apply()
    var preReminderMin: Int
        get() = sp.getInt("preReminderMin", 15)
        set(v) = sp.edit().putInt("preReminderMin", v).apply()
    var batteryDialogShown: Boolean
        get() = sp.getBoolean("batteryDialogShown", false)
        set(v) = sp.edit().putBoolean("batteryDialogShown", v).apply()
    var khatmaDays: Int
        get() = sp.getInt("khatmaDays", 0)
        set(v) = sp.edit().putInt("khatmaDays", v).apply()
    var khatmaStart: String?
        get() = sp.getString("khatmaStart", null)
        set(v) = sp.edit().putString("khatmaStart", v).apply()
    var lastReadSura: Int
        get() = sp.getInt("lastReadSura", 1)
        set(v) = sp.edit().putInt("lastReadSura", v).apply()
    var lastReadAyah: Int
        get() = sp.getInt("lastReadAyah", 1)
        set(v) = sp.edit().putInt("lastReadAyah", v).apply()
    fun bookmarks(): Set<String> = sp.getStringSet("bookmarks", emptySet()) ?: emptySet()
    fun saveBookmarks(v: Set<String>) = sp.edit().putStringSet("bookmarks", v).apply()
    // 2026-12-12: شال مفتاح quranFontSize الميت — كان مفيش أي قراءة ولا كتابة له في التطبيق،
    // وحجم خط المصحف الحقيقي هو mushafSize (Prefs.kt:190) اللي بيستخدمه MushafFragment وبيتضبط
    // بزرّي أ+ / أ-. مصدر واحد للحقيقة بدل اتنين، والقرار متسجل في docs/vanished-features.md.
    var tajweedColors: Boolean
        get() = sp.getBoolean("tajweedColors", true)
        set(v) = sp.edit().putBoolean("tajweedColors", v).apply()

    /**
     * ٢٧ ديسمبر ٢٠٢٦ — **حالة زر التلوين، ٣ حالات مش سويتش.**
     * ٠ = عادي (الصفحة المطبوعة بلا تلوين) · ١ = ملون (تلوين التجويد على النص)
     * · ٢ = ألوان التجويد (تلوين + مفتاح الـ١٧ قاعدة تحت الصفحة).
     * الرقم هو المصدر الواحد للحقيقة، و`tajweedColors` بيفضل متزامن معاه
     * لأن مسار الرسم بيقراه.
     */
    var tajweedMode: Int
        // ١ يناير ٢٠٢٧ — **الافتراضي بقى «ملوّن» (١)**، وده **بيحل محل قرار ٢٧ ديسمبر «عادي افتراضي»**.
        // السبب: صاحب التطبيق رفض صفحة المصحف بلون واحد وقال إنها مش شكل التصميم المعتمد،
        // والتصميم هو المرجع. **الخيار نفسه ما اتلغاش** — زرار الشريط السفلي بيرجّع «عادي»
        // بضغطة واحدة؛ اللي اتقلب هو الافتراضي بس.
        // ليه ١ مش ٢: ٢ بيضيف مفتاح الـ١٧ قاعدة تحت الصفحة، وده مش في التصميم المعتمد.
        get() = sp.getInt("tajweedMode", 1)
        set(v) {
            val m = if (v < 0) 0 else if (v > 2) 2 else v
            sp.edit().putInt("tajweedMode", m).putBoolean("tajweedColors", m >= 1).apply()
        }
    var morningRem: Int
        get() = sp.getInt("morningRem", -1)
        set(v) = sp.edit().putInt("morningRem", v).apply()
    var eveningRem: Int
        get() = sp.getInt("eveningRem", -1)
        set(v) = sp.edit().putInt("eveningRem", v).apply()
    /** تذكير ورد «الكنز» اليومي: -1 مقفول، وإلا دقايق من بداية اليوم (٠..١٤٣٩). */
    var kanzReminderMin: Int
        get() = sp.getInt("kanzReminderMin", -1)
        set(v) = sp.edit().putInt("kanzReminderMin", v).apply()
    // إشعارات أوقات النهي: مفتاح رئيسي ومفتاح لكل وقت (بند «إشعارات النهي»).
    var nahyMaster: Boolean
        get() = sp.getBoolean("nahyMaster", true)
        set(v) = sp.edit().putBoolean("nahyMaster", v).apply()
    var nahyFajr: Boolean
        get() = sp.getBoolean("nahyFajr", true)
        set(v) = sp.edit().putBoolean("nahyFajr", v).apply()
    var nahyIstiwa: Boolean
        get() = sp.getBoolean("nahyIstiwa", true)
        set(v) = sp.edit().putBoolean("nahyIstiwa", v).apply()
    var nahyAsr: Boolean
        get() = sp.getBoolean("nahyAsr", true)
        set(v) = sp.edit().putBoolean("nahyAsr", v).apply()
    var sabhaCount: Int
        get() = sp.getInt("sabhaCount", 0)
        set(v) = sp.edit().putInt("sabhaCount", v).apply()
    var sabhaTarget: Int
        get() = sp.getInt("sabhaTarget", 33)
        set(v) = sp.edit().putInt("sabhaTarget", v).apply()
    var qadaFasts: Int
        get() = sp.getInt("qadaFasts", 0)
        set(v) = sp.edit().putInt("qadaFasts", v).apply()
    /**
     * أيام الصيام — **مصدر واحد: fastlog** (نفس مخزن الأدوات، سجل فيه تاريخ لكل يوم).
     *
     * كان فيه مخزنين لنفس الحقيقة: fastingDays هنا وfastlog في مخزن الأدوات. شاشة رمضان
     * بتكتب في الأول، والتقرير الأسبوعي بيعدّ من التاني — فالمستخدم يصوم ويسجّل والتقرير
     * يقول صفر. القاعدة: المخزن الأغنى هو المصدر والتاني بيبقى واجهة عليه.
     */
    fun fastingDays(): Set<String> {
        migrateFastingIfNeeded()
        return try {
            val a = org.json.JSONArray(tools.getString("fastlog", "[]"))
            val out = HashSet<String>()
            for (i in 0 until a.length()) {
                val d = a.optJSONObject(i)?.optString("d") ?: ""
                if (d.isNotBlank()) out.add(d)
            }
            out
        } catch (e: Throwable) { emptySet() }
    }

    fun saveFastingDays(v: Set<String>) {
        val a = org.json.JSONArray()
        v.sorted().forEach { a.put(org.json.JSONObject().put("d", it)) }
        tools.edit().putString("fastlog", a.toString()).apply()
        sp.edit().remove("fastingDays").apply()
    }

    /**
     * نقل لمرة واحدة: أيام مسجّلة في المفتاح القديم بتتضاف لـfastlog قبل ما المفتاح يتشال.
     * الاتحاد هو اللي بيتكتب، مش استبدال — مفيش يوم بيضيع.
     */
    private fun migrateFastingIfNeeded() {
        val old = try { sp.getStringSet("fastingDays", null) } catch (e: Throwable) { null } ?: return
        if (old.isEmpty()) { sp.edit().remove("fastingDays").apply(); return }
        val merged = HashSet(old)
        try {
            val a = org.json.JSONArray(tools.getString("fastlog", "[]"))
            for (i in 0 until a.length()) a.optJSONObject(i)?.optString("d")?.let { if (it.isNotBlank()) merged.add(it) }
        } catch (e: Throwable) { }
        saveFastingDays(merged)
    }
    var khatmaDone: Int
        get() = sp.getInt("khatmaDone", 0)
        set(v) = sp.edit().putInt("khatmaDone", v).apply()
    var readerSize: Float
        get() = sp.getFloat("readerSize", 18f)
        set(v) = sp.edit().putFloat("readerSize", v.coerceIn(13f, 34f)).apply()
    /** بطاقات المعرفة المحفوظة في «خريطتي» (ضياء، بند ٦). */
    fun cardSaved(id: String): Boolean = sp.getStringSet("savedCards", emptySet())?.contains(id) == true
    fun saveCard(id: String) {
        val s = sp.getStringSet("savedCards", emptySet())?.toMutableSet() ?: mutableSetOf()
        s.add(id); sp.edit().putStringSet("savedCards", s).apply()
    }
    /** معرّفات البطاقات المحفوظة، بترتيب الإضافة. */
    fun savedCards(): List<String> {
        val raw = sp.getString("savedCardsOrder", "") ?: ""
        return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }
    }
    fun removeCard(id: String) {
        val s = sp.getStringSet("savedCards", emptySet())?.toMutableSet() ?: mutableSetOf()
        s.remove(id); sp.edit().putStringSet("savedCards", s).apply()
        val order = savedCards().toMutableList(); order.remove(id)
        sp.edit().putString("savedCardsOrder", order.joinToString(",")).apply()
    }
    fun saveCardOrdered(id: String) {
        saveCard(id)
        val cur = savedCards().toMutableList()
        if (!cur.contains(id)) { cur.add(id); sp.edit().putString("savedCardsOrder", cur.joinToString(",")).apply() }
    }

    /** حجم آيات قارئ السورة (البند ٩: القرص بالإصبعين). */
    var suraSize: Float
        get() = sp.getFloat("suraSize", 24f)
        set(v) = sp.edit().putFloat("suraSize", v.coerceIn(14f, 44f)).apply()
    // ٢٣ ديسمبر ٢٠٢٦ — `mushafSize` اتشال: مش مقروء في أي مكان (`MushafFragment` بيستخدم
    // `mushafZoom`)، وكان بيعمل ترحيل على قيمة محدش بيشوفها. كود ميت.
    /**
     * ٢٣ ديسمبر ٢٠٢٦ — الوضع المبسّط. المفتاح `s581_simple` كان بيتقرا في شاشة المقارنة بس
     * ومفيش حد بيكتبه؛ دلوقتي الشاشة `Sys581` بتكتبه، والرئيسية بتقراه (أزرار أكبر وإحصاءات مخفية).
     */
    var simpleMode: Boolean
        get() = sp.getBoolean("s581_simple", false)
        set(v) = sp.edit().putBoolean("s581_simple", v).apply()
    var mushafPage: Int
        get() = sp.getInt("mushafPage", 1)
        set(v) = sp.edit().putInt("mushafPage", v.coerceIn(1, 604)).apply()
    var libLast: String
        get() = sp.getString("libLast", "") ?: ""
        set(v) = sp.edit().putString("libLast", v).apply()
    var adhanVolume: Int
        get() = sp.getInt("adhanVolume", 80)
        set(v) = sp.edit().putInt("adhanVolume", v.coerceIn(0, 100)).apply()
    fun adhanChoice(prayer: String): String = sp.getString("achoice_$prayer", "default") ?: "default"
    fun setAdhanChoice(prayer: String, v: String) = sp.edit().putString("achoice_$prayer", v).apply()
    var sheikhsJson: String
        get() = sp.getString("sheikhs", "[]") ?: "[]"
        set(v) = sp.edit().putString("sheikhs", v).apply()
    var adminJson: String
        get() = sp.getString("adminEntries", "[]") ?: "[]"
        set(v) = sp.edit().putString("adminEntries", v).apply()
    fun libBookmarks(): Set<String> = sp.getStringSet("libBm", emptySet()) ?: emptySet()
    fun saveLibBookmarks(v: Set<String>) = sp.edit().putStringSet("libBm", v).apply()
    /** 0 = أميري (افتراضي)، 1 = KFGQPC Hafs */
    var mushafFont: Int
        get() = sp.getInt("mushafFont", 0)
        set(v) = sp.edit().putInt("mushafFont", v).apply()
    // ٢٣ ديسمبر ٢٠٢٦ — `mushafFit` اتشال: محدش بيقراه ولا بيكتبه في الشجرة.
    /** مدة الأذان اللي بيشتغل دلوقتي بالمللي (بيكتبها AdhanPlayService لما يبدأ). ٠ = مش معروفة. */
    var lastAdhanDurMs: Long
        get() = sp.getLong("lastAdhanDurMs", 0L)
        set(v) = sp.edit().putLong("lastAdhanDurMs", v).apply()

    /** الرواية المختارة للمصحف (١٩ ديسمبر ٢٠٢٦). الافتراضي حفص — الاختيار بيتحفظ ويُعاد تحميله. */
    var mushafRiwayah: String
        get() = sp.getString("mushafRiwayah", "hafs") ?: "hafs"
        set(v) = sp.edit().putString("mushafRiwayah", v).apply()

    var mushafZoom: Float
        // ١٩ ديسمبر ٢٠٢٦: الحجم بقى **مضاعف** على مقاس الشاشة، مش رقم مطلق.
        // المصحف بيحسب مقاسه من المساحة المتاحة (١٥ سطرًا)، والمستخدم بيكبّر فوقه.
        // ١٫٠ = ملء الشاشة بالظبط · ٢٫٠ = ضعف المقاس الطبيعي.
        get() = sp.getFloat("mushafZoom", 1f).coerceIn(0.6f, 3f)
        set(v) = sp.edit().putFloat("mushafZoom", v.coerceIn(0.6f, 3f)).apply()
    var mushafImages: Boolean
        // عرض الصفحات المصوّرة بدل النص. الافتراضي نص (طلب المستخدم ١٩ ديسمبر ٢٠٢٦:
        // «انا عاوز التطبيق يكون مكتوب كتابه مش صفحه مطبوعه»).
        get() = sp.getBoolean("mushafImages", false)
        set(v) = sp.edit().putBoolean("mushafImages", v).apply()
    /** علامات المراجعة: JSON [[sura,ayah],...] */
    var ayahMarksJson: String
        get() = sp.getString("ayahMarks", "[]") ?: "[]"
        set(v) = sp.edit().putString("ayahMarks", v).apply()
    var khatmaOn: Boolean
        get() = sp.getBoolean("khatmaOn", false)
        set(v) = sp.edit().putBoolean("khatmaOn", v).apply()
    /** الآية التالية التي ستظهر عند فتح القفل */
    /** عرض الآية كبطاقة في وسط الشاشة عند فتح القفل (بدل إشعار فقط) */
    var khatmaCard: Boolean
        get() = sp.getBoolean("khatmaCard", true)
        set(v) = sp.edit().putBoolean("khatmaCard", v).apply()
    var khatmaSecs: Int
        get() = sp.getInt("khatmaSecs", 8)
        set(v) = sp.edit().putInt("khatmaSecs", v.coerceIn(3, 30)).apply()
    /** صوت تنبيه لكل نوع: ملف اختاره المستخدم (نُسخ لتخزين التطبيق) واسمه، ومفاتيح عامة للأذكار القصيرة */
    fun getS(k: String): String? = sp.getString(k, null)
    fun putS(k: String, v: String?) = sp.edit().apply { if (v == null) remove(k) else putString(k, v) }.apply()
    fun getB(k: String, d: Boolean) = sp.getBoolean(k, d)
    fun putB(k: String, v: Boolean) = sp.edit().putBoolean(k, v).apply()
    fun getI(k: String, d: Int) = sp.getInt(k, d)
    fun putI(k: String, v: Int) = sp.edit().putInt(k, v).apply()
    var khatmaSura: Int
        get() = sp.getInt("khatmaSura", 1)
        set(v) = sp.edit().putInt("khatmaSura", v.coerceIn(1, 114)).apply()
    var khatmaAyah: Int
        get() = sp.getInt("khatmaAyah", 1)
        set(v) = sp.edit().putInt("khatmaAyah", v.coerceAtLeast(1)).apply()
    var khatmaCount: Int
        get() = sp.getInt("khatmaCount", 0)
        set(v) = sp.edit().putInt("khatmaCount", v).apply()
    var khatmaShown: Int
        get() = sp.getInt("khatmaShown", 0)
        set(v) = sp.edit().putInt("khatmaShown", v).apply()
    var pdfUri: String
        get() = sp.getString("pdfUri", "") ?: ""
        set(v) = sp.edit().putString("pdfUri", v).apply()
    var pdfPage: Int
        get() = sp.getInt("pdfPage", 0)
        set(v) = sp.edit().putInt("pdfPage", v.coerceAtLeast(0)).apply()
    var pdfNight: Boolean
        get() = sp.getBoolean("pdfNight", false)
        set(v) = sp.edit().putBoolean("pdfNight", v).apply()
    var iqamaOn: Boolean
        get() = sp.getBoolean("iqamaOn", true)
        set(v) = sp.edit().putBoolean("iqamaOn", v).apply()
    var iqamaGapMin: Int
        get() = sp.getInt("iqamaGapMin", 15)
        set(v) = sp.edit().putInt("iqamaGapMin", v).apply()
    var jamaahOn: Boolean
        get() = sp.getBoolean("jamaahOn", false)
        set(v) = sp.edit().putBoolean("jamaahOn", v).apply()
    var jamaahBeforeMin: Int
        get() = sp.getInt("jamaahBeforeMin", 5)
        set(v) = sp.edit().putInt("jamaahBeforeMin", v).apply()
    var silenceOn: Boolean
        get() = sp.getBoolean("silenceOn", false)
        set(v) = sp.edit().putBoolean("silenceOn", v).apply()
    var silenceMin: Int
        get() = sp.getInt("silenceMin", 20)
        set(v) = sp.edit().putInt("silenceMin", v).apply()
    var prevFilter: Int
        get() = sp.getInt("prevFilter", -1)
        set(v) = sp.edit().putInt("prevFilter", v).apply()
    var dhikrOn: Boolean
        get() = sp.getBoolean("dhikrOn", false)
        set(v) = sp.edit().putBoolean("dhikrOn", v).apply()
    var dhikrIntervalMin: Int
        get() = sp.getInt("dhikrIntervalMin", 15)
        set(v) = sp.edit().putInt("dhikrIntervalMin", v).apply()
    var quietFrom: Int
        get() = sp.getInt("quietFrom", 1380)
        set(v) = sp.edit().putInt("quietFrom", v).apply()
    var quietTo: Int
        get() = sp.getInt("quietTo", 240)
        set(v) = sp.edit().putInt("quietTo", v).apply()
    var jumuahOn: Boolean
        get() = sp.getBoolean("jumuahOn", true)
        set(v) = sp.edit().putBoolean("jumuahOn", v).apply()
    var jumuahAt: Int
        get() = sp.getInt("jumuahAt", 480)
        set(v) = sp.edit().putInt("jumuahAt", v).apply()
    var fastOn: Boolean
        get() = sp.getBoolean("fastOn", true)
        set(v) = sp.edit().putBoolean("fastOn", v).apply()
    var fastAt: Int
        get() = sp.getInt("fastAt", 1200)
        set(v) = sp.edit().putInt("fastAt", v).apply()
    var barOn: Boolean
        get() = sp.getBoolean("barOn", true)
        set(v) = sp.edit().putBoolean("barOn", v).apply()
    var dhikrIdx: Int
        get() = sp.getInt("dhikrIdx", 0)
        set(v) = sp.edit().putInt("dhikrIdx", v).apply()
}
