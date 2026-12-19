package com.daftari.app.library

/**
 * توليد إحالة (Citation) بصيغ معروفة (ITM-0450).
 *
 * القاعدة الحاكمة: **ما نولّدش حقلًا مش موجود في البيانات.** الطبعة مش في بيانات التطبيق،
 * فمكانها فاضي، والشاشة بتقول «الطبعة غير مسجّلة» بدل ما تخترع «الطبعة الأولى».
 * الفواصل ما بتتكررش وما بتفضلش معلّقة لو الجزء اللي قبلها ناقص.
 */
object CitationFormat {

    /** حقل إحالة من بيانات موجودة فعلًا. */
    data class Ref(
        val collection: String,
        val number: String,
        val kitab: String? = null,
        val bab: String? = null,
        val continuousNo: String? = null,
        val edition: String? = null
    )

    enum class Style(val ar: String) {
        FULL("كاملة"),
        SHORT("مختصرة"),
        LINES("بالسطور")
    }

    private fun parts(r: Ref, style: Style): List<String> {
        val out = ArrayList<String>()
        if (r.collection.isNotBlank()) out.add(r.collection.trim())
        if (style != Style.SHORT) {
            r.kitab?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add("كتاب $it") }
            r.bab?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add("باب $it") }
        }
        if (r.number.isNotBlank()) out.add("حديث ${r.number.trim()}")
        // «بالسطور» بياخد نفس حقول «كاملة» — بس كل حقل في سطر للنسخ في ورقة بحث.
        if (style != Style.SHORT) {
            r.continuousNo?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add("ترقيم متصل $it") }
            r.edition?.trim()?.takeIf { it.isNotEmpty() }?.let { out.add("الطبعة $it") }
        }
        return out
    }

    fun format(r: Ref, style: Style): String {
        val p = parts(r, style)
        if (p.isEmpty()) return ""
        return if (style == Style.LINES) p.joinToString("\n") else p.joinToString(" · ")
    }

    /** الطبعة ناقصة؟ الشاشة بتقولها بصراحة بدل ما تسكت. */
    fun missingEditionNote(r: Ref): String? =
        if (r.edition.isNullOrBlank()) "الطبعة غير مسجّلة في بيانات التطبيق — ما نكتبهاش من عندنا." else null
}
