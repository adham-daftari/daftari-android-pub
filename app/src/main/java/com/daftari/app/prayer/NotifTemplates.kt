package com.daftari.app.prayer

import android.content.Context

/**
 * قوالب نص الإشعار — هيكل بس (16 ديسمبر 2026).
 *
 * السبيك: «نص الإشعار يتغير من قوالب ثابتة… دون ذكاء اصطناعي». الكود القديم كان بيدّي
 * المستخدم محرر نص حر — الشكل غلط مش ناقص. هنا بقى فيه قايمة قوالب بمعرّفات، والتطبيق
 * هو اللي بيملا العلامات، والتحقق بيرفض أي علامة مش في [ALLOWED].
 *
 * ⚠ القايمة فيها القالب الافتراضي اللي كان موجود في الشجرة أصلًا قبل النهاردة.
 * **مفيش نص جديد مكتوب هنا.** أي قالب تاني بيتضاف بعد اعتماد مدقق المحتوى الديني
 * وموافقة المسؤول — والمحرك جاهز ليه.
 */
object NotifTemplates {

    /** العلامات المسموحة بس. أي `{...}` تانية = قالب مرفوض. */
    val ALLOWED = listOf("الصلاة", "الوقت", "المدينة")

    /**
     * قالب معتمد. [source] بيظهر في الشاشة مع المعاينة (مش في الإشعار نفسه — طويل).
     * النصوص منقولة حرفيًا من ملف مدقق المحتوى الديني: الآيات من quran.db، والأحاديث من
     * HadeethEnc بالتشكيل كما هو، والتذكيرات صياغة الفريق.
     */
    data class Tpl(val id: String, val title: String, val body: String, val source: String = "", val whenTo: String = "")

    /** القالب الافتراضي = نفس النص اللي كان في الشجرة (s34_title/s34_body الافتراضيين). */
    const val DEFAULT_ID = "default"
    const val DEFAULT_TITLE = "حان وقت {الصلاة}"
    const val DEFAULT_BODY = "{الصلاة} بعد {الوقت} · {المدينة}"

    val APPROVED: List<Tpl> = listOf(
        Tpl(DEFAULT_ID, DEFAULT_TITLE, DEFAULT_BODY, "القالب الأصلي في التطبيق", "عام"),
        Tpl("ayah_fajr_01", DEFAULT_TITLE,
            "﴿أَقِمِ ٱلصَّلَوٰةَ لِدُلُوكِ ٱلشَّمْسِ إِلَىٰ غَسَقِ ٱللَّيْلِ وَقُرْءَانَ ٱلْفَجْرِ ۖ إِنَّ قُرْءَانَ ٱلْفَجْرِ كَانَ مَشْهُودًا﴾",
            "سورة الإسراء، الآية 78 — من المصحف", "فجر"),
        Tpl("ayah_fajr_01b", DEFAULT_TITLE, "﴿وَٱلصُّبْحِ إِذَا تَنَفَّسَ﴾",
            "سورة التكوير، الآية 18 — من المصحف", "فجر"),
        Tpl("ayah_maghrib_01", DEFAULT_TITLE, "﴿فَسُبْحَٰنَ ٱللَّهِ حِينَ تُمْسُونَ وَحِينَ تُصْبِحُونَ﴾",
            "سورة الروم، الآية 17 — من المصحف", "مغرب"),
        Tpl("ayah_general_01", DEFAULT_TITLE, "﴿فَٱذْكُرُونِىٓ أَذْكُرْكُمْ وَٱشْكُرُوا۟ لِى وَلَا تَكْفُرُونِ﴾",
            "سورة البقرة، الآية 152 — من المصحف", "عام"),
        Tpl("hadith_adhan_01", DEFAULT_TITLE, "«إِذَا سَمِعْتُمُ الْمُؤَذِّنَ فَقُولُوا مِثْلَ مَا يَقُولُ»",
            "صحيح مسلم 384 · صحيح · عبد الله بن عمرو بن العاص رضي الله عنه · HadeethEnc 65087", "عام"),
        Tpl("hadith_adhan_01b", DEFAULT_TITLE, "«إِذَا سَمِعْتُمُ النِّدَاءَ، فَقُولُوا مِثْلَ مَا يَقُولُ الْمُؤَذِّنُ»",
            "صحيح البخاري 611 · صحيح مسلم 383 · متفق عليه · أبو سعيد الخدري رضي الله عنه · HadeethEnc 3013", "عام"),
        Tpl("hadith_adhan_02", DEFAULT_TITLE,
            "«مَنْ قَالَ حِينَ يَسْمَعُ النِّدَاءَ: اللَّهُمَّ رَبَّ هَذِهِ الدَّعْوَةِ التَّامَّةِ، وَالصَّلَاةِ الْقَائِمَةِ، آتِ مُحَمَّدًا الْوَسِيلَةَ وَالْفَضِيلَةَ، وَابْعَثْهُ مَقَامًا مَحْمُودًا الَّذِي وَعَدْتَهُ، حَلَّتْ لَهُ شَفَاعَتِي يَوْمَ الْقِيَامَةِ»",
            "صحيح البخاري 614 (1/126) · صحيح · جابر بن عبد الله رضي الله عنه · HadeethEnc 10635", "بعد الأذان"),
        Tpl("hadith_fajr_01", DEFAULT_TITLE, "«رَكْعَتَا الْفَجْرِ خَيْرٌ مِنَ الدُّنْيَا وَمَا فِيهَا»",
            "صحيح مسلم 725 (1/501) · صحيح · عائشة رضي الله عنها · HadeethEnc 66400", "فجر"),
        Tpl("reminder_fajr_01", DEFAULT_TITLE,
            "الفجر أذّن. لو رجعت تنام، اكتب لنفسك: النوم بعد الفجر مش راحة، ده هروب. قوم صلِّ.",
            "صياغة فريق التطبيق", "فجر"),
        Tpl("reminder_general_01", DEFAULT_TITLE, "الأذان. سيب اللي في إيدك دقيقتين وردّ.",
            "صياغة فريق التطبيق", "عام")
    )

    fun byId(id: String?): Tpl? = APPROVED.firstOrNull { it.id == id }

    /** العلامات المجهولة في نص واحد. */
    fun unknown(s: String): List<String> =
        Regex("\\{([^}]*)\\}").findAll(s).map { it.groupValues[1] }.filter { it !in ALLOWED }.toList()

    /** قالب مرفوض ليه؟ null = مقبول. */
    fun rejectReason(t: Tpl): String? {
        val bad = (unknown(t.title) + unknown(t.body)).distinct()
        return if (bad.isEmpty()) null else "علامة مجهولة: " + bad.joinToString(" · ") { "{$it}" }
    }

    /** بيملا العلامات من التطبيق — مفيش أي ذكاء، استبدال حرفي. */
    fun render(s: String, prayer: String, time: String, city: String): String =
        s.replace("{الصلاة}", prayer).replace("{الوقت}", time).replace("{المدينة}", city)

    private fun prefs(c: Context) = c.getSharedPreferences("daftari_sys", Context.MODE_PRIVATE)

    /** العنوان اللي الإشعار بيستخدمه فعلًا: المختار من القالب، وإلا الافتراضي. */
    fun title(c: Context): String = try {
        val v = prefs(c).getString("s34_title", "") ?: ""
        if (v.isBlank() || unknown(v).isNotEmpty()) DEFAULT_TITLE else v
    } catch (e: Throwable) { DEFAULT_TITLE }

    fun body(c: Context): String = try {
        val v = prefs(c).getString("s34_body", "") ?: ""
        if (v.isBlank() || unknown(v).isNotEmpty()) DEFAULT_BODY else v
    } catch (e: Throwable) { DEFAULT_BODY }
}
