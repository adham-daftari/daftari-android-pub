package com.daftari.app.build.quran

/**
 * ITM-0173 — نموذج تحضير الدرس بلا أندرويد: التحقق والتصدير.
 *
 * ليه الملف ده موجود: النموذج بيتصدّر نص للطباعة، والقواعد كانت جوّه الشاشة.
 * القاعدة اللي بتتقاس: المادة والهدف مطلوبين (درس بلا هدف مش تحضير)، والتصدير
 * بيطلع كل الحقول بترتيبها حتى لو فاضية — عشان الورقة المطبوعة تبان كاملة.
 */
object Qa173Lesson {

    data class Lesson(
        val subject: String,
        val date: String,
        val goal: String,
        val tools: String,
        val steps: String,
        val evaluation: String
    )

    /** رسالة الخطأ، أو null لو النموذج سليم. */
    fun validate(l: Lesson): String? {
        if (l.subject.isBlank()) return "المادة مطلوبة."
        if (l.goal.isBlank()) return "الهدف مطلوب."
        if (l.steps.isBlank()) return "الخطوات مطلوبة."
        return null
    }

    fun export(l: Lesson): String {
        val sb = StringBuilder()
        sb.append("تحضير درس").append('\n')
        sb.append("المادة: ").append(l.subject.trim()).append('\n')
        sb.append("التاريخ: ").append(l.date.trim()).append('\n')
        sb.append("الهدف: ").append(l.goal.trim()).append('\n')
        sb.append("الوسائل: ").append(l.tools.trim()).append('\n')
        sb.append("الخطوات: ").append(l.steps.trim()).append('\n')
        sb.append("التقويم: ").append(l.evaluation.trim())
        return sb.toString()
    }

    /** عدد الحقول الممتلئة من ٦ — لعرض «مكتمل ٤/٦». */
    fun filled(l: Lesson): Int =
        listOf(l.subject, l.date, l.goal, l.tools, l.steps, l.evaluation).count { it.isNotBlank() }
}
