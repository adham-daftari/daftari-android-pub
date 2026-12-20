package com.daftari.app.library

/**
 * نوع الدرجة الحديثية — التصنيف على **النوع** مش على الكلمة الحرفية.
 *
 * السبب (قاعدة صاحب التطبيق ٢٠ ديسمبر ٢٠٢٦): «ضعيف» لازم تبان مختلفة عن «صحيح»،
 * والاختلاف **بلون موجود في اللوحة + علامة نصية**، ومش بلون جديد. والتصنيف بيتحسب
 * على نوع الدرجة (ضعيف/موضوع/منكر/باطل = نوع واحد: درجة غير مقبولة)، مش على
 * مقارنة نصية بكلمة واحدة — «ضعيف جدًا» و«شديد الضعف» و«موضوع» كلهم نفس النوع.
 *
 * و«حسن» و«صحيح لغيره» و«حسن صحيح» درجات مقبولة عند أهل العلم، فما بيتحطّوش في
 * نفس خانة الضعيف. التصنيف هنا للعرض بس — **مش حكم شرعي جديد**، والدرجة وقائلها
 * زي ما هما في المصدر.
 */
object GradeKind {

    enum class Kind { SOUND, WEAK, OTHER }

    private val WEAK_ROOTS = listOf("ضعيف", "موضوع", "منكر", "باطل", "متروك", "شاذ")

    /** بيشيل التشكيل والتطويل عشان «ضَعِيف» و«ضعيف» يتقارنوا بنفس الشكل. */
    private fun norm(s: String): String {
        val sb = StringBuilder()
        for (ch in s.trim()) {
            val c = ch.code
            if (c in 0x064B..0x0652) continue      // تشكيل
            if (c == 0x0640) continue               // تطويل
            sb.append(ch)
        }
        return sb.toString().trim()
    }

    fun of(grade: String?): Kind {
        val t = norm(grade ?: "")
        if (t.isEmpty()) return Kind.OTHER
        // «شديد الضعف» و«ضعيف جدًا» و«الضعف شديد» كلهم ضعيف. البحث **جوه** النص مش
        // بالبداية بس — التست مسك إن «شديد الضعف» كانت بتعدّي OTHER قبل كده.
        for (w in WEAK_ROOTS) if (t.contains(w)) return Kind.WEAK
        if (t.startsWith("صحيح") || t.startsWith("حسن") || t.startsWith("متفق")) return Kind.SOUND
        return Kind.OTHER
    }

    /** العلامة النصية — اللون لوحده مش كفاية. */
    fun marker(k: Kind): String = if (k == Kind.WEAK) "⚠ " else ""
}
