package com.daftari.app.library

/**
 * سطر جديد قبل بداية كل آية — **تغيير عرض بس، مش تغيير نص**: البيانات والحزمة ما بيلمسوش.
 *
 * السبب (قرار المصمم ٢٠٢٦-١٢-١٣ ٠١:٠٠): الآية الأولى في `hisn-207` بتبدأ بكلمة خضرا واحدة
 * في آخر السطر («سبحان») بعد تكبير أبيض، فالقارئ ممكن يحسبها جزء من التكبير.
 */
object AyahBreaks {

    /** يرجع (نص العرض، نطاقات الآيات بعد إزاحة الأسطر المضافة). */
    fun apply(shown: String, marks: List<IntRange>): Pair<String, List<IntRange>> {
        if (marks.isEmpty()) return shown to marks
        val sb = StringBuilder()
        val out = ArrayList<IntRange>(marks.size)
        var cursor = 0
        var shift = 0
        for (m in marks) {
            if (m.first < cursor) { out.add(IntRange(m.first + shift, m.last + shift)); continue }
            sb.append(shown, cursor, m.first)
            val atLineStart = sb.isEmpty() || sb.last() == '\n'
            if (!atLineStart) { sb.append('\n'); shift++ }
            val start = m.first + shift
            sb.append(shown, m.first, m.last + 1)
            out.add(IntRange(start, m.last + shift))
            cursor = m.last + 1
        }
        if (cursor < shown.length) sb.append(shown, cursor, shown.length)
        return sb.toString() to out
    }
}
