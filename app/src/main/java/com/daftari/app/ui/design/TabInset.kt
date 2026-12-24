package com.daftari.app.ui.design

import android.app.Activity
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout

/**
 * ٢٤ ديسمبر ٢٠٢٦ — **ارتفاع شريط التابات كهامش سفلي للمحتوى.**
 *
 * العيب اللي اتعمل عشانه: زر «تصفير عدّاد اليوم» في شاشة السبحة كان **مقطوع نصّه**
 * عند حد التاب بار. السبب إن المحتوى كان بيحجز هامش **شريط النظام** بس
 * (`navigation_bar_height`)، وشريط التابات بتاع التطبيق (`mh_tabbar`) بيرسم فوق
 * الـcontainer — فآخر عنصر بيروح تحته.
 *
 * القاعدة: أي حاوية بتمتد لآخر الشاشة تحجز **شريط النظام + شريط التابات**.
 *
 * والقياس مش تقدير: بنقرا ارتفاع الشريط الفعلي بعد ما يتقاس (`post`)، وبنرجّع ٠ قبل
 * كده عشان ما نظلّش نضيف هامش مش موجود.
 */
object TabInset {

    /** ارتفاع شريط التابات داخل التطبيق بالبكسل، أو ٠ لو لسه ما اتقاسش. */
    fun barHeight(ctx: Context): Int = try {
        (ctx as? Activity)?.findViewById<View>(com.daftari.app.R.id.mh_tabbar)?.height ?: 0
    } catch (e: Throwable) { 0 }

    /** ارتفاع شريط النظام بالبكسل (اللي `B2.screen` كان بيحجزه لوحده). */
    fun navBarHeight(ctx: Context): Int = try {
        val id = ctx.resources.getIdentifier("navigation_bar_height", "dimen", "android")
        if (id > 0) ctx.resources.getDimensionPixelSize(id) else 0
    } catch (e: Throwable) { 0 }

    /**
     * يحجز أسفل **المحتوى** مساحة شريط التابات، ويعيد الحجز بعد ما الشريط يتقاس.
     *
     * ٢٤ ديسمبر ٢٠٢٦ — **الهامش على الـScrollView كان حل غلط:** بيقصّر النافذة، فبيسيب
     * شريط فاضي كبير فوق التاب بار والمحتوى بيتزحلق تحته — زر «تصفير عدّاد اليوم» طلع
     * بره الشاشة في لقطة `8827fde` بعد ما كان مقطوع. الحشوة جوه المحتوى بتخلي النافذة
     * كاملة **وآخر عنصر يقف فوق الشريط** (مع `clipToPadding = false`).
     */
    fun padContent(scroll: View, extraPx: Int = 0) {
        apply(scroll, extraPx)
        scroll.post { apply(scroll, extraPx) }
    }

    private fun apply(scroll: View, extraPx: Int) {
        try {
            val want = barHeight(scroll.context) + extraPx
            if (want <= 0) return
            val pad = scroll.paddingBottom
            if (pad >= want) return
            scroll.setPadding(scroll.paddingLeft, scroll.paddingTop, scroll.paddingRight, want)
        } catch (e: Throwable) { /* الحشوة تحسين عرض، مش وظيفة */ }
    }
}
