package com.daftari.app

/**
 * بديل JVM خالص لـ`U` (اللي في `Util.kt`) — عشان الهارنس يقدر يترجم `ArCount.kt`
 * من غير ما يسحب `Util.kt` كله (وفيه أندرويد).
 *
 * **التنفيذ منقول حرفيًا** من `Util.kt` سطر ١١ و٥٧–٦٤: نفس المصفوفة ونفس التحويل.
 * لو `U.digits` اتغيّر في الشجرة، الملف ده لازم يتغيّر معاه — وإلا الاختبار بيقيس حاجة تانية.
 */
object U {
    private val AR = charArrayOf('٠','١','٢','٣','٤','٥','٦','٧','٨','٩')

    /** افتراضي الهارنس: أرقام لاتينية، عشان النصوص المقارَنة تكون ثابتة. */
    var arabicMode: Boolean = false

    fun digits(s: String, arabic: Boolean): String {
        if (!arabic) return s
        val sb = StringBuilder()
        for (c in s) sb.append(if (c in '0'..'9') AR[c - '0'] else c)
        return sb.toString()
    }

    fun digits(s: String): String = digits(s, arabicMode)
}
