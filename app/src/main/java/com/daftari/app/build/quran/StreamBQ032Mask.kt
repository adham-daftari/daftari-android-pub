package com.daftari.app.build.quran

/**
 * ITM-0032 — قناع التسميع الذاتي بلا أندرويد.
 *
 * ثلاثة أوضاع: إخفاء الآية كلها · إخفاء كلمة من كل تلاتة · كشف تدريجي كلمة كلمة.
 * القواعد كانت جوّه الشاشة، فمفيش حاجة تقيس إن الكشف بيسيب النص الأصلي زي ما هو
 * وإن الإخفاء ما بيسرّبش كلمة.
 */
object Qa032Mask {

    const val HIDDEN = "▬▬▬▬▬▬▬▬▬▬"
    const val WORD = "▬▬▬"

    const val MODE_AYAH = 0
    const val MODE_WORDS = 1
    const val MODE_STEP = 2

    fun words(text: String): List<String> =
        if (text.isBlank()) emptyList() else text.split(" ").filter { it.isNotEmpty() }

    fun wordCount(text: String): Int = words(text).size

    /**
     * النص اللي بيتعرض:
     * - وضع الكشف التدريجي: أول [step] كلمة (مقصوصة على عدد الكلمات).
     * - مكشوف: النص كامل زي ما هو.
     * - إخفاء الآية: كتلة إخفاء واحدة.
     * - إخفاء الكلمات: كل تالت كلمة (ابتداءً من التانية) بتتخفي.
     */
    fun masked(text: String, mode: Int, revealed: Boolean, step: Int): String {
        val w = words(text)
        if (w.isEmpty()) return ""
        if (mode == MODE_STEP) {
            val n = step.coerceIn(0, w.size)
            return w.take(n).joinToString(" ")
        }
        if (revealed) return w.joinToString(" ")
        if (mode == MODE_AYAH) return HIDDEN
        return w.mapIndexed { i, x -> if (i % 3 == 1) WORD else x }.joinToString(" ")
    }
}
