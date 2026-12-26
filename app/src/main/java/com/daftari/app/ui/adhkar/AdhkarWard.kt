package com.daftari.app.ui.adhkar

import android.content.Context

/**
 * ٢٦ ديسمبر ٢٠٢٦ — **ورد اليوم: مصدر واحد لرقم واحد.**
 *
 * الرقم ده بقى بيتعرض في مكانين: شاشة الأذكار (`Adhkar2Screen`) وكارت «أذكار النهاردة»
 * على الرئيسية. لو كل واحد حسبه بنفسه، أول ما قاعدة تتغيّر بيطلعوا رقمين مختلفين لنفس
 * اليوم — وده عيب بيشوفه المستخدم فورًا. فالمنطق كله هنا، والاتنين بينادوا عليه.
 *
 * القاعدة (قرار صاحب التطبيق ٢٦ ديسمبر ٢٠٢٦، ج): ورد اليوم = «أذكار خلصت النهاردة» من
 * التلات أبواب (الصباح والمساء · النوم · بعد الصلاة). المقام = كل أذكار الأبواب التلاتة،
 * والبسط = اللي خلص عدّه. الذكر اللي بلا عدّ موثّق `repeat` بترجع ١، يعني ضغطة واحدة
 * بتخلصه — قرار مسجَّل مش افتراض.
 *
 * **`error` مش null يعني الحزمة مش مقروءة — مش «صفر إنجاز».**
 */
object AdhkarWard {

    data class Wird(val done: Int, val total: Int, val error: String? = null)

    private val WIRD_NAMES = arrayOf("الصباحوالمساء", "نوم", "بعد الصلاة")

    /** توحيد العنوان للمطابقة: بلا تشكيل، بلا مسافات، والتاء المربوطة = الهاء. */
    fun normTitle(t: String): String {
        var s = t.replace(Regex("[\\u064B-\\u0652\\u0670\\u06D6-\\u06ED]"), "")
        s = s.replace('\u0629', '\u0647')
        return s.replace(Regex("\\s+"), "")
    }

    fun today(ctx: Context): Wird {
        return try {
            val every = AdhkarStore.get(ctx)
            val secs = every.filter { s -> normTitle(s.title) in WIRD_NAMES }
            if (secs.isEmpty()) return Wird(0, 0, "أبواب الورد مش موجودة في الحزمة الحالية")
            val sp = com.daftari.app.tools.T.sp(ctx)
            val day = com.daftari.app.tools.T.today()
            var done = 0; var all = 0
            for (s in secs) {
                // باب مطابق بلا أذكار ما يعدّش بصمت: بيقول حالته بدل «٠ من ٠».
                if (s.items.isEmpty()) return Wird(0, 0, "أبواب الورد موجودة في الحزمة بس بلا أذكار")
                for (i in s.items.indices) {
                    all++
                    if (sp.getInt("adh_${day}_${s.id}_$i", 0) >= s.items[i].repeat) done++
                }
            }
            Wird(done, all)
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            Wird(0, 0, "تعذّر قراءة حزمة الأذكار")
        }
    }
}
