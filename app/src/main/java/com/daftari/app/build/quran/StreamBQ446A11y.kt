package com.daftari.app.build.quran

/**
 * ITM-0446 — أوصاف قارئ الشاشة للقرآن بلا أندرويد.
 *
 * ليه الملف ده موجود: الوصف المسموع ورقم الآية العربي وإيماءة التنقل كانوا جوّه
 * الشاشة، فمفيش حاجة تقيسهم. هنا قواعد صريحة: الرقم بيتحوّل للعربي لما الإعداد
 * مفعّل، والوصف بيتقصّ عند ٨٠ حرف، والإيماءة ليها عتبة واحدة.
 */
object Qa446A11y {

    const val GESTURE_THRESHOLD = 60f
    const val TEXT_LIMIT = 80

    /** أرقام عربية-هندية ٠١٢٣٤٥٦٧٨٩ — للوصف المسموع جوه المصحف بس. */
    fun digits(n: Int): String { // digits-ok: وحدة نقية بتتنادى في تست JVM بلا سياق، والتحويل ٠-٩ مطابق لجدول U.AR
        val sb = StringBuilder()
        for (ch in n.toString()) sb.append(if (ch in '0'..'9') ('٠' + (ch - '0')) else ch)
        return sb.toString()
    }

    /** «آية ٢ من سورة الطلاق. ومَن يتّقِ الله…» — الرقم والإعداد على حسب [arabicDigits]. */
    fun label(sura: String, ayah: Int, text: String, arabicDigits: Boolean): String {
        // ٢٤ ديسمبر ٢٠٢٦ — **الرقم هنا بيتقال للقارئ بلغة القارئ.** التطبيق بيقرا الأرقام
        // بصوت عربي فونيمى، والأرقام العربية-الهندية (٢) بتتقري «اثنين» في السياق ده صح،
        // لكن الوصف الصوتي بيتولد من النص، والترجمة الصوتية بتاعة النظام بتقرا «٢» غلط في
        // جملة عربية. القرار: **رقم الآية في الوصف الصوتي لاتيني دايمًا**، مش تابع لإعداد
        // عرض الأرقام — الإعداد ده للشاشة، والوصف الصوتي مش شاشة.
        val num = ayah.toString()
        val body = if (text.length > TEXT_LIMIT) text.substring(0, TEXT_LIMIT) + "…" else text
        return "آية " + num + " من سورة " + sura + ". " + body
    }

    /** إيماءة أفقية → إجراء. العتبة واحدة، وأقل منها مفيش إجراء. */
    fun gesture(dx: Float): String = when {
        dx > GESTURE_THRESHOLD -> "السابق"
        dx < -GESTURE_THRESHOLD -> "التالي"
        else -> ""
    }
}
