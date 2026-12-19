package com.daftari.app.ui.design

/**
 * إعادة تلف نص الرخصة على عرض الشاشة: **الكلمات زي ما هي**، المسافات والأسطر بس هي اللي تتظبط.
 *
 * الملفات الأصلية مكسورة عند ٦٠ حرف، ولو عرضناها زي ما هي العين بتقف في نص الجملة.
 * الرخصة بتشترط إن الإشعار والنص «يُضمَّنا» — وضمّهم بمسافات مختلفة هو نفس الضم.
 * اللي ممنوع هو حذف كلمة أو تغييرها، والتست `mitTextWordsUnchangedAfterReflow` بيمنع ده.
 */
object LicenceText {

    /** سطر جديد جوّه الفقرة → مسافة. السطر الفاضي بين فقرتين = فاصل حقيقي ويفضل. */
    fun reflow(text: String): String {
        val paragraphs = text.replace("\r\n", "\n").split(Regex("\n[ \t]*\n"))
        return paragraphs.joinToString("\n\n") { p ->
            p.split('\n').joinToString(" ") { it.trim() }
                .replace(Regex("[ \t]{2,}"), " ")
                .trim()
        }.trim()
    }

    /** تسلسل الكلمات — للمقارنة قبل وبعد. */
    fun words(text: String): List<String> =
        text.replace("\r\n", "\n").split(Regex("\\s+")).filter { it.isNotEmpty() }
}
