package com.daftari.app.prayer

/**
 * ITM-0158 — مدير صوتيات مركزي: مكان واحد بيقرر هل الصوت ده يتشغّل ولا لأ.
 *
 * القاعدة: **صوت مالهوش سطر في جدول التراخيص مايتشغّلش**، ولو مفيش جدول أصلًا
 * مفيش صوت بيتشغّل. الصمت أمانة؛ صوت مش عارفين ترخيصه مش أمانة.
 *
 * الجدول نفسه بييجي من بيانات التطبيق (`assets`) وغير مكتوب هنا: مفيش ولا سطر
 * ترخيص مخترع في الكود. لحد ما البيانات توصل، الجدول فاضي وكل صوت مرفوض —
 * وده مطابق للواقع الحالي: مكتبة الأصوات خرجت من الحزمة.
 *
 * الشاشات مش بتقرر لوحدها: بتحاول تشغّل، ولو المدير رفض بترجع لصوت النظام
 * (نغمة الجهاز) بدل ما تسكت من غير ما تقول ليه.
 */
object SoundPolicy {

    /** سطر ترخيص لصوت واحد: معرّف الصوت، معرّف الترخيص، والنسبة المطلوبة. */
    data class Licensed(val id: String, val licenceId: String, val attribution: String)

    @Volatile
    private var table: Map<String, Licensed> = emptyMap()

    /** بتحمّل جدول التراخيص اللي جاي من البيانات. الفاضي معناه: مفيش صوت مسموح. */
    fun install(rows: List<Licensed>) { table = rows.associateBy { it.id } }

    fun licenceOf(id: String): Licensed? = table[id]

    fun hasTable(): Boolean = table.isNotEmpty()

    /** هل يتشغّل الصوت؟ لازم الملف موجود **و** له سطر ترخيص. */
    fun mayPlay(id: String, fileExists: Boolean): Boolean = fileExists && table.containsKey(id)

    /** سبب الرفض بكلام ينفع يتعرض أو يتسجل. سلسلة فاضية معناها مسموح. */
    fun reason(id: String, fileExists: Boolean): String = when {
        !fileExists -> "الملف غير موجود على الجهاز"
        !table.containsKey(id) -> "مفيش سطر ترخيص للصوت ده"
        else -> ""
    }
}
