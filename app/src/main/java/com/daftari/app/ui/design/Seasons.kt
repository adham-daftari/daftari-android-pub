package com.daftari.app.ui.design

import java.time.LocalDate

/**
 * مواسم «ضياء» (بند ٣٧٨ من ملحق v14).
 *
 * تغيير بصري بحت: الشهر الهجري بيحدد لون تمييز الموسم وسطر صغير في الرئيسية.
 * مفيش أي حكم شرعي ولا فضل شهر ولا نص — الأسماء أسماء شهور هجرية فقط،
 * وكل النصوص من عند المساعد — ليست من المستخدم.
 */
object Seasons {

    /**
     * colorRes: مورد لون الموسم السادة (مش لون مكتوب، ومش تدرّج).
     * ١٦ ديسمبر ٢٠٢٦: الشيب بقى سادة بلون واحد مقروء؛ التدرّج القديم (accent→bar) كان بيحط
     * النص الأبيض على درجة فاتحة تباينها ٢.٤٢ و١.٩٣ و٢.١٧ — غير مقروء. الـ`bar` اتشال لأن
     * مفيش حاجة في الكود كانت بتستخدمه غير التدرّج ده.
     */
    data class Season(val id: String, val label: String, @androidx.annotation.ColorRes val colorRes: Int, val note: String)

    val DEFAULT = Season(
        "عام", "الموسم العام", com.daftari.app.R.color.heading,
        "لون التمييز الافتراضي طول السنة (heading · 11.67 على الكارت)."
    )
    val RAMADAN = Season(
        "رمضان", "موسم رمضان", com.daftari.app.R.color.c_643c0a,
        "لون تمييز رمضان (c_643c0a · 9.58)."
    )
    val HAJJ = Season(
        "الحج", "موسم الحج", com.daftari.app.R.color.c_5a2e2e,
        "لون تمييز ذي الحجة (c_5a2e2e · 11.26)."
    )

    /** الشهر الهجري من التاريخ الميلادي (١..١٢). بيرجّع ٠ لو الحساب فشل. */
    fun hijriMonth(d: LocalDate): Int = try {
        // **مصدر واحد للتاريخ الهجري.** `IslamicCalendar()` الافتراضي جدولي وبيطلع يوم قبل
        // أم القرى، فالموسم (رمضان · الحج · عاشوراء) كان ممكن يتحدد غلط. و`U.hijriFields`
        // بتحترم تصحيح الهلال اللي المستخدم بيختاره.
        com.daftari.app.U.hijriFields(d).second
    } catch (e: Throwable) { 0 }

    fun of(hijriMonth: Int): Season = when (hijriMonth) {
        9 -> RAMADAN
        12 -> HAJJ
        else -> DEFAULT
    }

    /**
     * حَقن للاختبار فقط: لو متسجل، بيتغلب على تاريخ النهارده — فالشهر الهجري المعروض
     * والموسم الاتنين يبقوا من نفس التاريخ (لقطة متسقة، مش تاريخ في شهر وموسم في شهر تاني).
     * مفيش أي كود إنتاج بيحطّ فيه قيمة؛ الاختبارات هي الوحيدة اللي بتستخدمه وبترجّعه null بعده.
     */
    @Volatile
    internal var injectedToday: LocalDate? = null

    /** النهارده اللي الشاشات بتستخدمه — بيتغيّر في الاختبار بس. */
    fun today(): LocalDate = injectedToday ?: LocalDate.now()

    fun current(today: LocalDate = today()): Season = of(hijriMonth(today))

    /** السطر اللي بيتعرض في الرئيسية: الموسم بس لما يكون غير العام. */
}
