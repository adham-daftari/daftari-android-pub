package com.daftari.app.tools

/**
 * بطاقات المعرفة المصغّرة (البند ٦ من ضياء) — المنطق الخالص، بلا اعتماديات أندرويد.
 *
 * مكوّن بطاقة موحّد لكل مادة (آية، حديث، دعاء، معلومة، سؤال) يُقلَّب كرزمة.
 * المشاركة مسموحة بس لنص موثّق له مصدر مكتوب، وأي بطاقة فيها رقم لازم يكون
 * معاها زر «كيف حُسب؟» يشرح مصدر الرقم.
 */
object KnowledgeCards {

    enum class Kind(val label: String) { AYAH("آية"), HADITH("حديث"), DUA("دعاء"), FACT("معلومة"), QUESTION("سؤال") }

    data class Card(
        val id: String,
        val kind: Kind,
        val text: String,
        val source: String = "",
        val verified: Boolean = false,
        /** الرقم المعروض في البطاقة، أو null لو مافيهاش رقم. */
        val number: String? = null,
        /** شرح كيف اتحسب الرقم — إلزامي مع أي رقم. */
        val numberHow: String? = null
    )

    /** تقليب الرزمة بالسحب: +١ التالي، ‎-١‎ السابق، ويلفّ على الطرفين. */
    fun step(index: Int, dir: Int, size: Int): Int {
        if (size <= 0) return 0
        return ((index + dir) % size + size) % size
    }

    /** المشاركة مسموحة بس لنص موثّق وله مصدر ومنسوخ بالكامل. */
    fun shareable(c: Card): Boolean = c.verified && c.source.isNotBlank() && c.text.isNotBlank()

    /** سبب منع المشاركة، أو نص فاضي لو المشاركة مسموحة. */
    fun blockedReason(c: Card): String = when {
        !c.verified -> "لم يُضف بعد — يحتاج مراجع"
        c.source.isBlank() -> "المصدر غير مسجّل — لا يمكن المشاركة"
        c.text.isBlank() -> "البطاقة فاضية"
        else -> ""
    }

    /** أي بطاقة فيها رقم لازم يظهر معاها «كيف حُسب؟». */
    fun needsHow(c: Card): Boolean = c.number != null

    /** البطاقة اللي فيها رقم من غير شرح حساب مرفوضة — ما تتعرضش. */
    fun valid(c: Card): Boolean = !needsHow(c) || !c.numberHow.isNullOrBlank()

    /** الأنواع اللي لسه مستنية مادة موثّقة — بتظهر كسطر واحد تحت الرزمة، مش ككروت فاضية. */
    val PENDING_KINDS = listOf(Kind.AYAH, Kind.HADITH, Kind.DUA, Kind.QUESTION)

    /** سطر واحد بيقول الحقيقة: كام بطاقة مستنية مراجعة وإنها مش هتظهر قبل التوثيق. */
    fun pendingNote(): String =
        // ٢٥ ديسمبر ٢٠٢٦ — **الرقم ده عدد أنواع، مش عدد بطاقات.** «٤ بطاقات بانتظار
        // المراجعة» كانت بتقرا كأنها أربع كروت، وهي أربع أنواع (آية · حديث · دعاء ·
        // سؤال). رقم مقروء غلط = نفس عيلة «٦ كتب في المكتبة» اللي طلّعت ٥٧ في نفس البناء.
        com.daftari.app.ArCount.count(PENDING_KINDS.size.toLong(), "نوع واحد", "نوعان", "أنواع", "نوع", com.daftari.app.U.arabicMode) + " (" + PENDING_KINDS.joinToString("، ") { it.label } +
            ") بانتظار التوثيق — لن تظهر حتى تُوثَّق"

    /**
     * الرزمة الابتدائية: البطاقات الحقيقية بس. كل رقم فيها محسوب من بيانات التطبيق وقت الفتح.
     * رزمة كلها «لم يُضف بعد» بتقرأ كشاشة بايظة، فالمستني بيتقال في سطر واحد تحت الرزمة.
     */
    fun seed(illustrationCount: Int): List<Card> = listOf(
        Card(
            id = "illus-count", kind = Kind.FACT,
            text = "عدد الرسوم الهندسية التي دخلت الحزمة",
            source = "سجل الرسوم داخل التطبيق (Illustrations.shipped)",
            verified = true,
            number = illustrationCount.toString(),
            numberHow = "محسوب من عدد الرسوم التي لها سجل أصل كامل وقت فتح الشاشة، لا رقم مكتوب يدويًا."
        )
    )
}
