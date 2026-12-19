package com.daftari.app.ui.design

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout

/**
 * تخطيطات تكيفية للشاشات الكبيرة (بند ٣٧٦ من ضياء).
 *
 * ثلاث درجات عرض زي ما أندرويد بيقيسها: مضغوطة أقل من ٦٠٠dp، متوسطة ٦٠٠–٨٣٩،
 * موسّعة ٨٤٠ وأكثر. المضغوطة هي الشكل الحالي بالحرف (عمودان، حشو ١٤dp، بلا حد عرض)،
 * فالشاشات الصغيرة ما بتتغيّرش؛ اللي بيتغيّر بس التابلت والطي.
 */
object Adaptive {

    const val COMPACT = 0
    const val MEDIUM = 1
    const val EXPANDED = 2

    fun widthClass(widthDp: Int): Int = when {
        widthDp < 600 -> COMPACT
        widthDp < 840 -> MEDIUM
        else -> EXPANDED
    }

    fun widthClass(ctx: Context): Int = widthClass(ctx.resources.configuration.screenWidthDp)

    fun isLarge(ctx: Context): Boolean = widthClass(ctx) != COMPACT

    /** أقصى عرض للمحتوى: الشاشة الصغيرة بتاخد عرضها، والكبيرة بتتقفل عند حد مقروء. */
    fun contentMaxWidthDp(widthDp: Int): Int = when (widthClass(widthDp)) {
        COMPACT -> widthDp
        MEDIUM -> 640
        else -> 760
    }

    /** عدد أعمدة الشبكة: عمودان في المضغوطة زي ما كانت، وتلاتة وأربعة في الأكبر. */
    fun gridColumns(widthDp: Int): Int = when (widthClass(widthDp)) {
        COMPACT -> 2
        MEDIUM -> 3
        else -> 4
    }

    /** حشو الصفحة الجانبي: ١٤ في المضغوطة زي الحالي، وبيزيد في الأكبر. */
    fun outerPaddingDp(widthDp: Int): Int = when (widthClass(widthDp)) {
        COMPACT -> 14
        MEDIUM -> 24
        else -> 32
    }

    /** عرض المحتوى بالبكسل بعد تقفيله عند الحد المقروء. */
    fun contentWidthPx(ctx: Context): Int {
        val w = ctx.resources.displayMetrics.widthPixels
        val max = (contentMaxWidthDp(ctx.resources.configuration.screenWidthDp) * ctx.resources.displayMetrics.density).toInt()
        return if (w > max) max else w
    }

    fun paddingPx(ctx: Context): Int =
        (outerPaddingDp(ctx.resources.configuration.screenWidthDp) * ctx.resources.displayMetrics.density).toInt()

    /**
     * يلفّ محتوى في صندوق بيتوسّط أفقيًا وبيقفّل عرضه عند الحد المقروء.
     * بيرجّع الصندوق اللي المفروض يتضاف بدل المحتوى.
     */
    fun centered(ctx: Context, content: View): FrameLayout {
        content.layoutParams = FrameLayout.LayoutParams(contentWidthPx(ctx), FrameLayout.LayoutParams.WRAP_CONTENT)
            .apply { gravity = Gravity.CENTER_HORIZONTAL }
        return FrameLayout(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
            addView(content)
        }
    }
}
