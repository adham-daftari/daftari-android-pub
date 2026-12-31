package com.daftari.app.ui.design

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * ٣١ ديسمبر ٢٠٢٦ — **الشاشة اللي بتقع لازم تقول للمستخدم حاجة.**
 *
 * المشكلة اللي اتقاست: النمط `try { … } catch (e: Throwable) { CrashGuard.log(e) }`
 * متكرر **٤١٦ مرة في ١٠٩ ملف** (منهم ٢١١ في ٤٢ ملف شاشة). النتيجة إن أي شاشة بتقع
 * بتفضل **فاضية أو بشرطة** والمستخدم مش عارف ليه — والمراجعة البصرية كمان بتحسبها
 * «مش متعمولة» وهي متعمولة.
 *
 * القاعدة الجديدة (قرار الوالد): الخطأ **يظهر على الشاشة**، واللوج يفضل مكانه —
 * بس ما يبقاش الطريقة الوحيدة للعلم.
 *
 * الاستخدام (بدل ما الشاشة تبلع):
 * ```
 * } catch (e: Throwable) {
 *     CrashGuard.log(e)
 *     col.addView(ScreenState.error(ctx, "مش قادر أحمّل البيانات", e) { render(ctx, col) })
 * }
 * ```
 */
object ScreenState {

    /** سطر خطأ ظاهر: عنوان قصير + سبب مختصر (لو موجود) + زر «حاول تاني» اختياري. */
    fun error(
        ctx: Context,
        message: String,
        cause: Throwable? = null,
        onRetry: (() -> Unit)? = null
    ): View = block(ctx, message, cause?.let { brief(it) }, onRetry, isError = true)

    /** سطر معلوماتي (مش خطأ): «مفيش بيانات لسه» · «حدد مدينتك الأول». */
    fun note(ctx: Context, message: String, onAction: (() -> Unit)? = null, actionLabel: String = "افتح"): View =
        block(ctx, message, null, onAction?.let { act -> { act() } }, isError = false, actionLabel = actionLabel)

    private fun brief(t: Throwable): String {
        val m = t.message?.trim().orEmpty()
        val head = if (m.isNotEmpty()) m else t.javaClass.simpleName
        return if (head.length > 120) head.take(120) + "…" else head
    }

    private fun block(
        ctx: Context,
        message: String,
        detail: String?,
        action: (() -> Unit)?,
        isError: Boolean,
        actionLabel: String = "حاول تاني"
    ): View {
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Float) = (v * d).toInt()
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(8f); bottomMargin = dp(8f)
            }
        }
        col.addView(TextView(ctx).apply {
            text = message
            textSize = 13.5f
            setTextColor(if (isError) DesignTokens.GOLD_ON_DARK else DesignTokens.MUTED)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        if (!detail.isNullOrBlank()) {
            col.addView(TextView(ctx).apply {
                text = detail
                textSize = 11f
                setTextColor(DesignTokens.MUTED)
                gravity = Gravity.CENTER
                setPadding(0, dp(3f), 0, 0)
            })
        }
        if (action != null) {
            col.addView(TextView(ctx).apply {
                text = actionLabel
                textSize = 12.5f
                setTextColor(DesignTokens.GOLD_ON_DARK)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(10f), dp(7f), dp(10f), dp(7f))
                isClickable = true
                setOnClickListener { action() }
            })
        }
        return col
    }

    /**
     * ٣١ ديسمبر ٢٠٢٦ — **حالة فراغ مقروءة** (قرار الوالد بعد مسح ١٠٩ مسار):
     * «كارت أبيض فاضي ممنوع — يا محتوى، يا رسالة، يا هيكل تحميل».
     * أي شاشة مصدرها فاضي (شرعي أو لسه بلا محتوى) تعرض ده بدل مستطيل أبيض.
     * [kind] بيغيّر الصياغة: "شرعي" = مخزن المستخدم فاضي · "محتوى" = المحتوى لسه ماوصلش.
     */
    fun empty(
        ctx: Context,
        title: String,
        hint: String? = null,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ): View {
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Float) = (v * d).toInt()
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER
            setPadding(dp(18f), dp(28f), dp(18f), dp(28f))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        col.addView(TextView(ctx).apply {
            text = title
            textSize = 14f
            setTextColor(DesignTokens.CREAM)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        if (!hint.isNullOrBlank()) {
            col.addView(TextView(ctx).apply {
                text = hint
                textSize = 12f
                setTextColor(DesignTokens.MUTED)
                gravity = Gravity.CENTER
                setPadding(0, dp(6f), 0, 0)
            })
        }
        if (onAction != null && actionLabel != null) {
            col.addView(TextView(ctx).apply {
                text = actionLabel
                textSize = 12.5f
                setTextColor(DesignTokens.GOLD_ON_DARK)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(dp(12f), dp(10f), dp(12f), dp(6f))
                isClickable = true
                setOnClickListener { onAction() }
            })
        }
        return col
    }
}
