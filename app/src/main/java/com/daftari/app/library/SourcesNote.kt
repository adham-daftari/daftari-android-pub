package com.daftari.app.library

import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.R

/**
 * سطر تنزيل الواحد: شرط الترخيص إن النسبة تظهر في الشاشة اللي فيها نص قرآني،
 * ومش ٨٨ سطرًا — سطر واحد في آخر شاشة الأذكار وآخر شاشة الدعاء
 * (قرار المحتوى ٢٠٢٦-١٢-١٣ ٠٠:١٧). النص بالحرف ومينفعش يتغيّر.
 */
object SourcesNote {

    const val TANZIL_LINE = "بعض النصوص هنا آيات قرآنية، ونصها من مشروع تنزيل."
    const val LINK_WORD = "المصادر"

    fun view(ctx: Context, onOpenSources: () -> Unit): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.RIGHT
            // حاوية عربية لوحدها: العناصر بره الكارت كانت بتطلع شمال لأن أبوها LTR.
            // الاتجاه بيورث من الحاوية، مش بيتحط يدوي على كل نص.
            layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
            val d = ctx.resources.displayMetrics.density
            setPadding(0, (18 * d).toInt(), 0, (8 * d).toInt())
            addView(TextView(ctx).apply {
                text = TANZIL_LINE
                textSize = 12f
                gravity = Gravity.RIGHT
                setLineSpacing(0f, 1.4f)
                setTextColor(ctx.resources.getColor(R.color.muted, null))
            })
            addView(TextView(ctx).apply {
                text = LINK_WORD
                textSize = 12f
                gravity = Gravity.RIGHT
                // لون السبيك (قرار المصمم 2026-12-13 01:00): الذهبي العريض بقى أقوى عنصر لوني
                // في الشاشة وبيتقرا عنوان قسم. الخط السفلي هو اللي بيقول «رابط».
                setTextColor(ctx.resources.getColor(R.color.heading, null))
                // مواصفات المصمم (٢٠٢٦-١٢-١٣ ٠٠:٢٩): الرابط = لون + خط سفلي ١px + وزن ٦٠٠.
                // **الخط السفلي هو اللي بيقول «رابط»** — اللون لوحده مش كفاية.
                paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
                isClickable = true
                setPadding(0, (4 * d).toInt(), 0, 0)
                setOnClickListener {
                    try { onOpenSources() } catch (e: Throwable) { CrashGuard.log(e) }
                }
            })
        }
}
