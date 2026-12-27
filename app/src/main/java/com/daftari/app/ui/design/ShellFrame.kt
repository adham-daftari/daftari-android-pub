package com.daftari.app.ui.design

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable

/**
 * ٢٧ ديسمبر ٢٠٢٦ — **الإطار الذهبي الرفيع في قشرة واحدة مشتركة.**
 *
 * المراجعة البصرية على `bc63f94`: الإطار كان موجود في `B5.screen` بس (١٢٨ من ٤٣٩
 * شاشة). `B2.screen` و`B4.screen` و`MoslayUi.screen` مابيرسموهوش، فنفس التطبيق
 * بيطلع بإطار في شاشة وبلا إطار في اللي جنبها.
 *
 * الشكل من التصميم المعتمد: حد ذهبي **١dp**، استدارة ١٨dp، وهامش ٦dp عن حدود
 * الشاشة — نفس أرقام `B5.screen` بالحرف، عشان الشاشات تبقى متطابقة.
 */
object ShellFrame {

    fun drawable(c: Context): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(Color.TRANSPARENT)
        setStroke(dp(c, 1f), DesignTokens.GOLD)
        cornerRadius = dp(c, 18f).toFloat()
    }

    /** الإطار كـ`foreground`/خلفية مع هامش ٦dp عن حدود الشاشة. */
    fun inset(c: Context): InsetDrawable = InsetDrawable(drawable(c), dp(c, 6f))

    private fun dp(c: Context, v: Float): Int = (v * c.resources.displayMetrics.density).toInt()
}
