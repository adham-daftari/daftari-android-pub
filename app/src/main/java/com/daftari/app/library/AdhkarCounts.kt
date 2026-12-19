package com.daftari.app.library

import com.daftari.app.U

/**
 * صيغ الأعداد: من ١ لـ١٠ بالكلام، وفوق ١٠ بأرقام تتبع إعداد «أرقام عربية» في التطبيق
 * (غربي افتراضيًا). مفيش فرض لأرقام هندية على المستخدم.
 */
object AdhkarCounts {
    private val words = arrayOf("", "واحد", "اثنان", "ثلاثة", "أربعة", "خمسة", "ستة", "سبعة", "ثمانية", "تسعة", "عشرة")

    /**
     * أرقام العدد بصيغة إعداد «أرقام عربية». `U.digits` بيتحقق من `U.arabicMode` بنفسه،
     * فتمرير `true` معناه «اتبع إعداد المستخدم» — غربي لو الإعداد مقفول.
     */
    // تنبيه: `true` هنا مش معناها «حوّل هندي» — معناها «اتبع إعداد المستخدم»،
    // لأن U.digits بيرجع النص زي ما هو لو arabicMode مقفول. متغيّرهاش لـfalse.
    fun digits(n: Int): String = U.digits(n.toString()) // digits-ok: تفويض مباشر لـU.digits

    fun dhikr(n: Int): String = when {
        n == 0 -> "لا أذكار"
        n == 1 -> "ذكر واحد"
        n == 2 -> "ذكران"
        n in 3..10 -> words[n] + " أذكار"
        else -> digits(n) + " ذكرًا"
    }

    fun bab(n: Int): String = when {
        n == 0 -> "لا أبواب"
        n == 1 -> "باب واحد"
        n == 2 -> "بابان"
        n in 3..10 -> words[n] + " أبواب"
        else -> digits(n) + " بابًا"
    }

    fun totals(entries: Int, groups: Int): String = dhikr(entries) + " في " + bab(groups)

    fun position(index: Int, total: Int): String = com.daftari.app.U.digits("$index") + " من " + com.daftari.app.U.digits("$total")
}
