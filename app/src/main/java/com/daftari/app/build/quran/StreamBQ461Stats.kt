package com.daftari.app.build.quran

/**
 * ITM-0461 — إحصاءات القرآن واللغة بلا أندرويد.
 *
 * ليه الملف ده موجود: عدّ الكلمات والحروف ومتوسط طول الكلمة بيتحسبوا من نص المصحف،
 * والقواعد كانت جوّه الشاشة: التشكيل والتطويل بيتشالوا، وعلامات الوقف بتفصل كلمات،
 * والحروف بتتعدّ من مجموعة الحروف العربية بس. التعادل في الترتيب بيحسم بأول ظهور
 * (مش بترتيب HashMap العشوائي).
 */
object Qa461Stats {

    const val ARABIC = "ابتثجحخدذرزسشصضطظعغفقكلمنهويىءأإآؤئة"

    private val SPLIT = charArrayOf(' ', '\n', '\t', '،', '.', 'ۖ', 'ۗ', 'ۘ', 'ۙ', 'ۚ')

    fun bare(s: String): String {
        val sb = StringBuilder()
        for (ch in s) if (ch.code !in 0x064B..0x065F && ch.code != 0x0670 && ch.code != 0x0640) sb.append(ch)
        return sb.toString().trim()
    }

    fun words(text: String): List<String> =
        text.split(*SPLIT).map { bare(it) }.filter { it.isNotBlank() }

    fun letters(text: String): Map<Char, Int> {
        val m = LinkedHashMap<Char, Int>()
        for (ch in text) if (ARABIC.indexOf(ch) >= 0) m[ch] = (m[ch] ?: 0) + 1
        return m
    }

    /** الأكثر تكرارًا؛ والتعادل بيتحسم بترتيب أول ظهور في النص. */
    fun topWords(text: String, n: Int): List<Pair<String, Int>> {
        val counts = LinkedHashMap<String, Int>()
        for (w in words(text)) counts[w] = (counts[w] ?: 0) + 1
        val order = counts.keys.toList()
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { order.indexOf(it.key) })
            .take(n.coerceAtLeast(0))
            .map { it.key to it.value }
    }

    fun topLetters(text: String, n: Int): List<Pair<Char, Int>> {
        val m = letters(text)
        val order = m.keys.toList()
        return m.entries
            .sortedWith(compareByDescending<Map.Entry<Char, Int>> { it.value }.thenBy { order.indexOf(it.key) })
            .take(n.coerceAtLeast(0))
            .map { it.key to it.value }
    }

    fun avgWordLen(text: String): Double {
        val w = words(text)
        if (w.isEmpty()) return 0.0
        return w.sumOf { it.length }.toDouble() / w.size
    }
}
