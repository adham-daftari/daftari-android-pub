package com.daftari.app.build.quran

/**
 * ITM-0444 — عرض التجويد البديل بلا أندرويد.
 *
 * ليه الملف ده موجود: مفتاح ألوان التجويد الرسمي ما بيتلمسش، والعرض البديل (رموز أو
 * بلا لون) لازم يغطي **كل** الأحكام. القاعدة اللي بتتقاس: كل حكم له رمز، والحكم
 * المجهول ما بيرجعش رمز غلط، والوضع برّه ٠–٢ بيرجع للوضع العادي.
 */
object Qa444Tajweed {

    const val MODE_COLOR = 0
    const val MODE_SYMBOLS = 1
    const val MODE_MONO = 2

    /** رمز لكل حكم — عرض بديل للألوان، مش بديل للحكم. */
    val SYMBOLS: Map<Char, String> = mapOf(
        'h' to "◌", 's' to "·", 'l' to "∙", 'n' to "‿", 'p' to "≈", 'm' to "≋",
        'q' to "!", 'o' to "~", 'c' to "◍", 'f' to "●", 'w' to "▲", 'i' to "↺",
        'a' to "◒", 'u' to "◓", 'd' to "◆", 'b' to "◇", 'g' to "٭"
    )

    fun symbol(ch: Char): String = SYMBOLS[ch] ?: ""

    fun hasSymbol(ch: Char): Boolean = SYMBOLS.containsKey(ch)

    /** الوضع المخزّن: ٠ ألوان · ١ رموز · ٢ بلا لون. أي رقم تاني → ٠. */
    fun mode(raw: Int): Int = if (raw in MODE_COLOR..MODE_MONO) raw else MODE_COLOR

    /** هل الحكم ده بيتعرض في الوضع الحالي؟ (في وضع الألوان: كلهم). */
    fun visible(ch: Char, mode: Int): Boolean = when (mode(mode)) {
        MODE_COLOR -> true
        else -> hasSymbol(ch)
    }
}
