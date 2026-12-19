package com.daftari.app

/**
 * ١٥ ديسمبر ٢٠٢٦ — **ملف مستقل، مش جوه `Util.kt`، لسبب واحد:** `Util.kt` داخل في
 * باتش v22 (التصريف + `weekdayShort`)، و`ArCount` باتش تاني بعده. لو الاتنين في نفس
 * الملف، أي باتش منهم بياخد الملف كله ويطمس التاني. الفصل بيخلّي كل باتش يتحط ويتراجع لوحده.
 */
/**
 * عدّ عربي سليم لأي عدد في جملة (١٥ ديسمبر ٢٠٢٦): **١ مفرد · ٢ مثنى · ٣–١٠ جمع · ١١+ مفرد منصوب**.
 *
 * **ليه الدالة بتاخد الصيغ الأربعة جاهزة:** الحالة بتتغيّر بالجملة نفسها — بعد «باقي» أو «بعد»
 * أو «من» المثنى مجرور («يومين»)، وكفاعل مرفوع («يومان»). فالدالة مش بتخترع الصيغة،
 * بتختار من اللي بيديه موضع النداء. أي موقع جديد يمرّر الصيغة الصح لجملته.
 */
object ArCount {
    /**
     * @param arabic تثبيت شكل الأرقام؛ `null` = يتبع إعداد المستخدم (نفس سلوك [U.digits]).
     */
    fun count(n: Long, one: String, two: String, few: String, many: String, arabic: Boolean? = null): String {
        val num = if (arabic == null) U.digits(n.toString()) else U.digits(n.toString(), arabic)
        return when {
            n == 1L -> one
            n == 2L -> two
            n in 3L..10L -> num + " " + few
            else -> num + " " + many
        }
    }
}
