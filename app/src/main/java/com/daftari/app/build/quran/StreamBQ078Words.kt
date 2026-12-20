package com.daftari.app.build.quran

/**
 * ITM-0078 — عدّ مفردات المصحف بلا أندرويد.
 *
 * ليه الملف ده موجود: «لغة القرآن» بتعدّ الكلمات من نص المصحف نفسه، والعدّ ده كان
 * جوّه الشاشة بلا أي قياس. القواعد هنا: التشكيل وعلامات الوقف وعلامة التطويل
 * بيتشالوا للمقارنة **بس** (النص المعروض ما بيتغيّرش)، والكلمة لازم تكون حرفين
 * عربيين على الأقل، والترتيب بالأكثر تكرارًا وبعدين أول ظهور.
 */
object Qa078Words {

    /** علامات الوقف والرموز القرآنية اللي بتفصل الكلمات. */
    private val SPLIT = charArrayOf(' ', '\n', '\t', '،', '.', 'ۖ', 'ۗ', 'ۚ', 'ۘ')

    /** شيل التشكيل وعلامات الوقف وعلامة التطويل — للمقارنة والعدّ بس. */
    fun bare(w: String): String {
        val sb = StringBuilder()
        for (ch in w) {
            val v = ch.code
            if (v in 0x064B..0x0652 || v == 0x0670 || v in 0x06D6..0x06ED || v == 0x0640) continue
            // ألف الوصل (ٱ) هي الألف العادية في العدّ: «ٱلله» و«الله» كلمة واحدة،
            // ومن غير التوحيد ده النص العثماني بيعدّ كل كلمة فيها ألف وصل مرتين.
            if (v == 0x0671) { sb.append('ا'); continue }
            sb.append(ch)
        }
        return sb.toString()
    }

    fun isWord(w: String): Boolean =
        w.length >= 2 && w.all { it.code in 0x0621..0x064A || it.code == 0x0629 }

    /** كلمات نص واحد بعد التقطيع والتنظيف. */
    fun split(text: String): List<String> =
        text.split(*SPLIT).map { bare(it.trim()) }.filter { isWord(it) }

    /** أكثر الكلمات تكرارًا: الأعلى عدًّا أولًا، ولو التعادل → أول ظهور. */
    fun count(texts: List<String>, limit: Int = 15): List<Pair<String, Int>> {
        val counts = LinkedHashMap<String, Int>()
        for (t in texts) for (w in split(t)) counts[w] = (counts[w] ?: 0) + 1
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { counts.keys.indexOf(it.key) })
            .take(limit.coerceAtLeast(0))
            .map { it.key to it.value }
    }
}
