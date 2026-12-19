package com.daftari.app.ui.design

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.ui.home.HomePalette

/**
 * kit الحالة الموحّد — يقفل ITM-0615 وITM-0105.
 *
 * الحالات الأربعة: فاضي · خطأ · تحميل · بلا اتصال.
 * النصوص كلها باراميترات، والقيم الافتراضية من spec الوكيل بالحرف (strings.xml: `state_*`).
 * مفيش نص ديني ولا نص مخترع هنا.
 *
 * تحويل المقاسات: الـspec مكتوب بوحدات تصميم على ١٠٨٠px، والتطبيق على ٣٦٠dp،
 * فالسطر [PX] = 1/3 هو التحويل، ومقياس النص بيروح على [Tokens.typeScale] المعتمد
 * (.s20→13 · .s24→14 · .s26→16 · .s36→22 · .s66→34).
 */
object StateView {

    enum class Kind { EMPTY, ERROR, LOADING, OFFLINE }

    private const val PX = 1f / 3f

    private fun dp(ctx: Context, px: Int): Int = (px * PX * ctx.resources.displayMetrics.density).toInt()

    /** نص العنوان/السطر/الزرار الافتراضي من الـspec — المستدعي يقدر يغيّره. */
    fun defaultTitle(kind: Kind, thing: String): String = when (kind) {
        Kind.EMPTY -> "لسه مفيش $thing"
        Kind.ERROR -> "حصلت مشكلة"
        Kind.OFFLINE -> "لا يوجد اتصال بالإنترنت"
        Kind.LOADING -> "بيتم تحميل $thing"
    }

    fun defaultBody(kind: Kind, thing: String): String = when (kind) {
        Kind.ERROR -> "حاول تاني بعد شوية. لو المشكلة كملت، ابعتلنا سجل الأعطال من الإعدادات."
        Kind.OFFLINE -> "$thing محتاج اتصال في أول مرة. بعد كده بيشتغل بلا إنترنت."
        else -> ""
    }

    fun defaultAction(kind: Kind): String? = when (kind) {
        Kind.ERROR, Kind.OFFLINE -> "حاول تاني"
        Kind.EMPTY, Kind.LOADING -> null
    }

    /**
     * القرار بحت وقابل للاختبار من غير أندرويد:
     * تحميل > بلا اتصال > خطأ > فاضي. لو فيه محتوى بيرجع null والشاشة بترسم نفسها.
     */
    fun kindFor(total: Int, loading: Boolean = false, offline: Boolean = false, error: String? = null): Kind? = when {
        loading -> Kind.LOADING
        offline -> Kind.OFFLINE
        !error.isNullOrBlank() -> Kind.ERROR
        total <= 0 -> Kind.EMPTY
        else -> null
    }

    /** بيرسم الحالة جوه [col]. [rows] للهيكل العظمي في التحميل — بعدد الصفوف الحقيقي. */
    fun show(
        ctx: Context,
        col: LinearLayout,
        kind: Kind,
        title: String,
        body: String = "",
        action: Pair<String, () -> Unit>? = null,
        rows: Int = 0,
        // ١٤ ديسمبر ٢٠٢٦: على خلفية لوحة الرئيسية الغامقة `Tokens.ink` (#2A251F) بيطلع غامق على
        // غامق — تباين مقيس 1.08 على العشاء · 1.14 على الفجر · 1.23 على الليل · 1.80 على المغرب،
        // فعنوان الخطأ كان مش باين في أربع لوحات من تمانية. اللي بيرسم على لوحة يمرّرها، والباقي
        // بيفضل على `Tokens` زي ما هو. الافتراضي null = صفر تغيير في الـ١٣ مكان التانية.
        palette: HomePalette.Palette? = null
    ): View = when (kind) {
        Kind.LOADING -> loading(ctx, col, title, rows, palette)
        Kind.EMPTY -> block(ctx, col, kind, title, body, action, palette)
        Kind.ERROR, Kind.OFFLINE -> card(ctx, col, kind, title, body, action, palette)
    }

    // ── فاضي: بلوك في التلت العلوي، مش في نص الشاشة ─────────────────────────
    private fun block(ctx: Context, col: LinearLayout, kind: Kind, title: String, body: String, action: Pair<String, () -> Unit>?, palette: HomePalette.Palette?): View {
        val small = ctx.resources.displayMetrics.heightPixels < dp(ctx, 720)
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(ctx, 40), if (small) dp(ctx, 80) else dp(ctx, 160), dp(ctx, 40), dp(ctx, 24))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val ringPx = if (small) 120 else 150
        box.addView(TextView(ctx).apply {
            text = "○"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(palette?.muted ?: Tokens.muted)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0x00000000)
                setStroke(dp(ctx, 1).coerceAtLeast(1), 0x38C9A227)
            }
            layoutParams = LinearLayout.LayoutParams(dp(ctx, ringPx), dp(ctx, ringPx)).apply { bottomMargin = dp(ctx, 24) }
        })
        box.addView(TextView(ctx).apply {
            text = title
            textSize = Tokens.typeScale.getOrElse(5) { 22f }
            setTextColor(palette?.ink ?: Tokens.ink)
            gravity = Gravity.CENTER
            typeface = try { ctx.resources.getFont(com.daftari.app.R.font.amiri_bold) } catch (e: Throwable) { Typeface.DEFAULT_BOLD }
        })
        if (body.isNotBlank()) {
            box.addView(TextView(ctx).apply {
                text = body
                textSize = Tokens.typeScale.getOrElse(3) { 16f }
                setTextColor(palette?.muted ?: Tokens.muted)
                gravity = Gravity.CENTER
                maxLines = 3
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(ctx, 12), 0, 0)
            })
        }
        if (action != null) box.addView(button(ctx, action))
        col.addView(box)
        return box
    }

    // ── خطأ / بلا اتصال: كارت بإطار متقطّع جوه المحتوى ───────────────────────
    private fun card(ctx: Context, col: LinearLayout, kind: Kind, title: String, body: String, action: Pair<String, () -> Unit>?, palette: HomePalette.Palette?): View {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(ctx, 38), dp(ctx, 48), dp(ctx, 38), dp(ctx, 40))
            background = GradientDrawable().apply {
                cornerRadius = dp(ctx, 34).toFloat()
                setColor(0x05FFFFFF)
                setStroke(dp(ctx, 2).coerceAtLeast(1), 0x61C9A227)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 24) }
        }
        box.addView(TextView(ctx).apply {
            text = if (kind == Kind.OFFLINE) "⌁" else "!"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(palette?.accentText ?: Tokens.accent)
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44))
        })
        box.addView(TextView(ctx).apply {
            text = title
            textSize = Tokens.typeScale.getOrElse(5) { 22f }
            setTextColor(palette?.ink ?: Tokens.ink)
            gravity = Gravity.CENTER
            setPadding(0, dp(ctx, 28), 0, 0)
            typeface = Typeface.DEFAULT_BOLD
        })
        if (body.isNotBlank()) {
            box.addView(TextView(ctx).apply {
                text = body
                textSize = Tokens.typeScale.getOrElse(3) { 16f }
                setTextColor(palette?.muted ?: Tokens.muted)
                gravity = Gravity.CENTER
                setPadding(0, dp(ctx, 14), 0, 0)
            })
        }
        if (action != null) box.addView(button(ctx, action, tall = true))
        col.addView(box)
        return box
    }

    // ── تحميل: شريط + تسمية فوق المحتوى + هيكل عظمي بعدد الصفوف ─────────────
    private fun loading(ctx: Context, col: LinearLayout, label: String, rows: Int, palette: HomePalette.Palette?): View {
        val wrap = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 40), dp(ctx, 12), dp(ctx, 40), dp(ctx, 12))
        }
        val line = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        line.addView(TextView(ctx).apply {
            text = label
            textSize = Tokens.typeScale.getOrElse(1) { 13f }
            setTextColor(palette?.muted ?: Tokens.muted)
            setPadding(0, 0, dp(ctx, 16), 0)
        })
        line.addView(View(ctx).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(ctx, 6).toFloat()
                setColor(0x24C9A227)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 10).coerceAtLeast(3), 1f)
        })
        wrap.addView(line)
        // الهيكل العظمي بعدد الصفوف الحقيقي — مش عدد ثابت.
        repeat(rows.coerceIn(0, 12)) {
            wrap.addView(View(ctx).apply {
                background = GradientDrawable().apply {
                    cornerRadius = dp(ctx, 38).toFloat()
                    setColor(0x1AC9A227)
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 76).coerceAtLeast(8)
                ).apply { topMargin = dp(ctx, 10) }
            })
        }
        col.addView(wrap)
        return wrap
    }

    private fun button(ctx: Context, action: Pair<String, () -> Unit>, tall: Boolean = false): TextView = TextView(ctx).apply {
        text = action.first
        textSize = Tokens.typeScale.getOrElse(3) { 16f }
        setTextColor(Tokens.onAccent)
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(ctx, 40), if (tall) dp(ctx, 20) else dp(ctx, 18), dp(ctx, 40), if (tall) dp(ctx, 20) else dp(ctx, 18))
        background = GradientDrawable().apply {
            cornerRadius = dp(ctx, 34).toFloat()
            setColor(Tokens.accent)
        }
        isClickable = true
        setOnClickListener { action.second() }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(ctx, 16) }
    }
}
