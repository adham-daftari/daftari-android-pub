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
     * يحجز تحت `v` مساحة شريط النظام + شريط التابات، ويعيد الحجز بعد ما الشريط يتقاس.
     *
     * ٢٤ ديسمبر ٢٠٢٦ — **التاريخ بيقول الحل الصح:** حشوة جوه المحتوى (`7ca4670`) سابت
     * الزر في نفس مكانه عند أول الشاشة — الحشوة بتوسّع المحتوى مش بتزقّه لفوق، فالزر
     * فضل لازق في الشريط. والهامش على الـScrollView (`8827fde`) زقّه لفوق فعلاً، بس
     * **كشف خلفية الجذر** (كريمي) في الشريط اللي فضل. فالحل: **هامش + جذر بلون الشاشة**.
     * `root` لازم تكون FrameLayout وخلفيتها لون الشاشة.
     */
    fun reserveBelow(v: View, extraPx: Int = 0) {
        apply(v, extraPx)
        v.post { apply(v, extraPx) }
    }

    private fun apply(v: View, extraPx: Int) {
        try {
            val lp = v.layoutParams as? FrameLayout.LayoutParams ?: return
            val want = navBarHeight(v.context) + barHeight(v.context) + extraPx
            if (lp.bottomMargin != want) {
                lp.bottomMargin = want
                v.layoutParams = lp
            }
        } catch (e: Throwable) { /* الهامش تحسين عرض، مش وظيفة */ }
    }
}
