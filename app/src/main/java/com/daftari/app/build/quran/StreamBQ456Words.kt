package com.daftari.app.build.quran

/**
 * ITM-0456 — سجل «كلماتي الجديدة» بلا أندرويد.
 *
 * ليه الملف ده موجود: الشاشة بتضيف الكلمة، ولو موجودة بتزوّد عدّادها، وبتعرض الأكثر
 * تكرارًا. القواعد كانت جوّاها: مفيش كلمة فاضية، والتطبيع قبل المقارنة (فراغات
 * زيادة أو تطويل ما يعملوش كلمتين)، والعدّاد بيزيد مرة واحدة في كل إضافة.
 */
object Qa456Words {

    data class Word(val text: String, val sura: String, val aya: Int, val hits: Int)

    /** تطبيع للمقارنة بس: تقليم + توحيد الفراغات + شيل التطويل. النص المعروض ما بيتغيّرش. */
    fun key(word: String): String =
        word.trim().replace("ـ", "").replace(Regex("\\s+"), " ")

    /** إضافة كلمة: موجودة → عدّادها +١ (وبيتحدّث مكانها)، جديدة → في الأول. */
    fun add(list: List<Word>, word: String, sura: String, aya: Int): List<Word> {
        val k = key(word)
        if (k.isEmpty()) return list
        val out = ArrayList<Word>(list.size + 1)
        var found = false
        for (w in list) {
            if (!found && key(w.text) == k) {
                out.add(Word(w.text, if (sura.isNotBlank()) sura else w.sura, if (aya > 0) aya else w.aya, w.hits + 1))
                found = true
            } else out.add(w)
        }
        if (!found) out.add(0, Word(word.trim(), sura, aya, 1))
        return out
    }

    /** الأكثر تكرارًا أولًا، والتعادل بترتيب الإضافة. */
    fun top(list: List<Word>, n: Int): List<Word> =
        list.sortedWith(compareByDescending<Word> { it.hits })
            .take(n.coerceAtLeast(0))
}
