package com.daftari.app.build.quran

/**
 * ITM-0532 — وصف التنقل الصوتي بلا أندرويد.
 *
 * ليه الملف ده موجود: الوصف المسموع هو كل حاجة في الوضع ده — لو ناقص رقم أو حالة
 * التلاوة، المستخدم اللي مش شايف الشاشة بيضيع. الوصف كان جوّه الشاشة بلا قياس.
 */
object Qa532Nav {

    /** «الخطوة ٣ من ٥ · سورة البقرة · آية ٢٥٥ · التلاوة شغالة» */
    fun describe(step: Int, total: Int, sura: String, aya: Int, playing: Boolean): String {
        val s = step.coerceIn(0, total.coerceAtLeast(0))
        val t = total.coerceAtLeast(0)
        return "الخطوة " + s + " من " + t + " · سورة " + sura.trim() + " · آية " + aya +
            " · " + (if (playing) "التلاوة شغالة" else "التلاوة واقفة")
    }

    /** رقم الآية بالعربي-الهندي داخل الوصف — نفس قاعدة باقي المصحف. */
    fun describeArabic(step: Int, total: Int, sura: String, aya: Int, playing: Boolean): String {
        val d = Qa446A11y.digits(aya)
        val s = step.coerceIn(0, total.coerceAtLeast(0))
        val t = total.coerceAtLeast(0)
        return "الخطوة " + s + " من " + t + " · سورة " + sura.trim() + " · آية " + d +
            " · " + (if (playing) "التلاوة شغالة" else "التلاوة واقفة")
    }

    /** حالة التلاوة نصًا — للاستخدام في contentDescription لوحده. */
    fun state(playing: Boolean): String = if (playing) "التلاوة شغالة" else "التلاوة واقفة"
}
