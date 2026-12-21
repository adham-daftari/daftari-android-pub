package com.daftari.app.build.quran

/**
 * ITM-0489 — تدريب ذاكرة الصفحة بلا أندرويد.
 *
 * ليه الملف ده موجود: التدريب بيسأل «الآية دي في أي صفحة؟» أو العكس، والتصحيح كان
 * جوّه الشاشة: مطابقة الصفحة بالظبط، والموضع بعد تقليم الفراغات. القاعدة اللي بتتقاس:
 * إجابة قريبة (±١) **غلط** — التدريب على الذاكرة، مش على التقريب.
 */
object Qa489Quiz {

    data class Item(val sura: String, val aya: Int, val page: Int, val spot: String)

    data class Ask(val item: Item, val reversed: Boolean)

    /** سؤال رقم [i] من القايمة (بيلف)، والسؤال بيتبدّل اتجاهه كل مرة. */
    fun make(items: List<Item>, i: Int): Ask? {
        if (items.isEmpty()) return null
        val idx = ((i % items.size) + items.size) % items.size
        return Ask(items[idx], i % 2 == 1)
    }

    fun checkPage(ask: Ask, answer: Int): Boolean = ask.item.page == answer

    fun checkSpot(ask: Ask, answer: String): Boolean = ask.item.spot.trim() == answer.trim()

    /** نسبة الإجابات الصح — صفر لو مفيش محاولات. */
    fun percent(ok: Int, total: Int): Int {
        if (total <= 0) return 0
        return ((ok.coerceIn(0, total) * 100) / total)
    }
}
