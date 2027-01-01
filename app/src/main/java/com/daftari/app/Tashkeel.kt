package com.daftari.app

/**
 * ١ يناير ٢٠٢٧ — **حارس الخط: نص فيه تشكيل ⇒ Amiri.**
 *
 * السبب مقيس على جهاز حقيقي (`FontDiagSmall.png`، رن ٥٣١١٧٨٢١٠٧٧): خط Cairo بيرسم
 * «زَرَان» كـ«ززان» و«يُؤْمِنُونَ» و«الضَّالِّينَ» غلط، وAmiri وAlmarai وNoto التلاتة
 * بيرسموها صح. والقياس على الملف: **Cairo عنده قاعدة mark-to-base واحدة، Almarai عنده ٢٥،
 * Amiri ١٢.** ونزّلت Cairo الكامل من Google Fonts — **نفس الكسر بالظبط**، يعني العيب في
 * الخط نفسه مش في الملف المشحون.
 *
 * القاعدة الملزمة (قرار Main): **أي نص فيه حرف تشكيل واحد → Amiri، أي حجم. Cairo لغير المشكّل.**
 * والنظام خطّين بس: Cairo · Amiri. مفيش خط تالت.
 *
 * الحارس محطوط في الـhelpers المشتركة (`B4.text` · `B2.t` · `B5.tv`) مش في ٤١٤ ملف:
 * التعديل في مكان واحد بيغطي كل نداء، ومفيش نص ظاهر بيتفوّت.
 */
object Tashkeel {

    /**
     * الحركات: الفتحة · الضمة · الكسرة · الشدة · السكون · التنوين · الألف الخنجرية ·
     * وعلامات الوقف القرآنية (المدى والوقف) — كلها بتحتاج تموضع فوق الحرف.
     */
    private val MARKS = Regex("[\u0610-\u061A\u064B-\u0652\u0670\u06D6-\u06ED\u0653-\u0655\u0656-\u065F]")

    /** هل النص فيه أي حركة؟ النص الفاضي = false. */
    fun has(s: CharSequence?): Boolean {
        if (s.isNullOrEmpty()) return false
        for (i in s.indices) if (MARKS.matches(s[i].toString())) return true
        return false
    }
}
