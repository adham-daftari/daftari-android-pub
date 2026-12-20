package com.daftari.app.build.quran

/**
 * ITM-0531 — خلية برايل من النقاط، بلا أندرويد.
 *
 * ليه الملف ده موجود: التحويل رياضة Unicode (U+2800 + مجموع النقاط) والنقاط نفسها
 * بتيجي من جدول بمصدره. القاعدة اللي بتتقاس: النقطة برّه ١–٦ بتترفض، والنقاط
 * المكرّرة ما بتزوّدش قيمة، والصف اللي بلا نقاط مالهوش خلية.
 */
object Qa531Braille {

    const val BASE = 0x2800

    /** «12» → 0x03 → «⠃». نقطة غلط أو مفيش نقاط → نص فاضي. */
    fun cell(dots: String): String {
        var bits = 0
        for (ch in dots) {
            val bit = when (ch) {
                '1' -> 0x01
                '2' -> 0x02
                '3' -> 0x04
                '4' -> 0x08
                '5' -> 0x10
                '6' -> 0x20
                else -> -1
            }
            if (bit < 0) return ""
            bits = bits or bit
        }
        return if (bits == 0) "" else String(Character.toChars(BASE + bits))
    }

    /** تحويل آمن: أي نقطة غلط في النص → null بدل خلية غلط. */
    fun cellOrNull(dots: String): String? {
        if (dots.isBlank()) return null
        for (ch in dots) if (ch !in '1'..'6') return null
        val c = cell(dots)
        return if (c.isEmpty()) null else c
    }

    /** الحرف من جدول (حرف → نقاط) المحمّل من مصدره. */
    fun of(table: Map<String, String>, ch: String): String? {
        val dots = table[ch] ?: return null
        return cellOrNull(dots)
    }
}
