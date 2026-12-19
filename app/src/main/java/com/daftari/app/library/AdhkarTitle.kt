package com.daftari.app.library

/**
 * تنضيف عنوان الباب للعرض، **بديل مؤقت** لما الحزمة ما تجيبش `title_clean`.
 *
 * بيشيل: التطويل، والحركات، والمسافة اللي دخلت قبل الحركة («ب َ ع ْ دَ»)، والافتتاحية
 * الرقمية. وما بيحاولش يلزق الحروف المفرّقة، لأن ده تخمين لحدود الكلمة. الحل الصح إن
 * الحزمة تجيب `title_clean` زي ما كانت في scan-18 — وv9 جابته ناقص (١٢٠ عنوان من ١٣١
 * فيهم أثر المسافة ده).
 *
 * ما ينفعش يتنادى على متن ذكر — ده للعناوين بس.
 */
object AdhkarTitle {

    private const val TATWEEL = '\u0640'
    private val DIA = "\u064B-\u0652\u0670\u06D6-\u06ED"

    /**
     * مسافة قبل حركة = أثر تحويل («ب َ ع ْ دَ»)، مش فاصل كلمة. **ما ينفعش** نشيل مسافة
     * بعد حركة: دي فاصل كلمة طبيعي في كل عنوان مشكَّل، وشيلها بيلزق الكلمات.
     */
    private val SPACE_BEFORE_MARK by lazy { Regex(" (?=[$DIA])") }
    private val MARKS by lazy { Regex("[$DIA]") }
    /** «١. » أو «12 - » أو «باب: » في أول العنوان. */
    private val LEADING_NUMBER by lazy { Regex("^[\\d\u0660-\u0669]+\\s*[.\\-]\\s*") }
    private val LEADING_BAB by lazy { Regex("^باب\\s*:?\\s*") }
    private val SPACES by lazy { Regex("\\s+") }

    fun clean(raw: String): String {
        if (raw.isBlank()) return ""
        var s = raw.replace(TATWEEL.toString(), "")
        s = SPACE_BEFORE_MARK.replace(s, "")
        s = MARKS.replace(s, "")
        s = LEADING_NUMBER.replace(s, "")
        s = LEADING_BAB.replace(s, "")
        return SPACES.replace(s, " ").trim()
    }
}
