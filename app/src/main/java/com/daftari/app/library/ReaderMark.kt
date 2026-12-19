package com.daftari.app.library

/**
 * علامات المصدر التي تُلوَّن في متن الكتاب. لا تخمين: المدد ترجع فقط حيث وُجدت علامة
 * موجودة في النص نفسه — {…} أو ﴿…﴾ للآيات، وﷺ أو «صلى الله عليه وسلم» لاسم النبي ﷺ.
 * لا تُضاف تشكيل ولا تُغيَّر حروف.
 */
object ReaderMark {

    val QURAN_BRACE by lazy { Regex("\\{[^}]*\\}") }
    val QURAN_ORNAMENT by lazy { Regex("\uFD3F[^\uFD3E]*\uFD3E") }
    val SALAT = listOf("\uFDFA", "صلى الله عليه وسلم")

    /** المدد التي تُلوَّن في هذا النص، مرتبة ومتقاطعة الأطراف. */
    fun marks(t: String): List<IntRange> {
        if (t.isEmpty()) return emptyList()
        val out = ArrayList<IntRange>()
        QURAN_BRACE.findAll(t).forEach { out.add(it.range) }
        QURAN_ORNAMENT.findAll(t).forEach { out.add(it.range) }
        for (w in SALAT) {
            var i = t.indexOf(w)
            while (i >= 0) { out.add(i until i + w.length); i = t.indexOf(w, i + w.length) }
        }
        return out.sortedBy { it.first }
    }

    /** هل في النص أي علامة من علامات المصدر؟ لو لأ، الشاشة تفضل زي ما هي. */
    fun hasMarks(t: String) = marks(t).isNotEmpty()
}
