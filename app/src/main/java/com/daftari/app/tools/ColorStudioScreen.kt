package com.daftari.app.tools

import com.daftari.app.ui.design.AppColors
import com.daftari.app.R
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.ColorStudio
import com.daftari.app.ui.design.Ui
import java.util.Locale

/**
 * شاشة «استوديو الألوان» (البند ٧ من ضياء).
 *
 * تلات ألوان (أساسي، تمييز، ورق) والتطبيق يشتق منها الثيم، ويصحّح لون النص تلقائيًا
 * لحد تباين AA. الثيم بيتحفظ على الجهاز، ويتصدّر ويتستورد كـJSON، ويرجع للافتراضي.
 */
class ColorStudioScreen : ToolScreen() {
    override val screenTitle = "استوديو الألوان"

    private fun pal(ctx: Context): ColorStudio.Palette {
        val p = Prefs(ctx)
        return ColorStudio.Palette(p.colorBase, p.colorAccent, p.colorPaper)
    }

    override fun render(ctx: Context, col: LinearLayout) {
        val prefs = Prefs(ctx)
        val pal = pal(ctx)
        val dark = U.isDarkNow(ctx)
        val t = ColorStudio.derive(pal, dark)

        col.addView(Ui.muted(ctx, "اختر ثلاثة ألوان، والتطبيق يشتق منها الثيم كله ويصحّح لون النص تلقائيًا حتى يبلغ تباين AA. يُحفظ الثيم على جهازك، ويمكنك تصديره JSON واستيراده، أو الرجوع إلى الافتراضي بضغطة."))

        val card = Ui.card(ctx, gold = true)
        // لازم نحافظ على تدوير الزوايا: setBackgroundColor بيمسح خلفية البطاقة المدوّرة
        card.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = T.dp(ctx, 16).toFloat()
            setColor(t.card)
            setStroke(T.dp(ctx, 1), ColorStudio.mix(t.line, t.card, 0.45f))
        }
        card.addView(TextView(ctx).apply { text = "عنوان تجريبي"; textSize = 18f; setTextColor(t.heading) })
        card.addView(TextView(ctx).apply {
            text = "نص تجريبي لقياس التباين في الثيم المشتق، وليس اقتباسًا."
            textSize = 14f; setTextColor(t.ink); setPadding(0, T.dp(ctx, 4), 0, 0)
        })
        card.addView(TextView(ctx).apply {
            text = "ملاحظة هامشية بلون أهدأ"
            textSize = 12f; setTextColor(t.muted); setPadding(0, T.dp(ctx, 4), 0, T.dp(ctx, 8))
        })
        card.addView(TextView(ctx).apply {
            text = "زر تجريبي"; textSize = 15f; gravity = Gravity.CENTER; setTextColor(t.onGold)
            setPadding(T.dp(ctx, 24), T.dp(ctx, 12), T.dp(ctx, 24), T.dp(ctx, 12))
            background = GradientDrawable().apply { setColor(t.gold); cornerRadius = T.dp(ctx, 22).toFloat() }
        })
        col.addView(card)

        // عزل اتجاه (U+2066 … U+2069) عشان الرقم ونقطتيه ما يتقلبوش في النص العربي
        fun isolated(s: String) = "\u2066" + s + "\u2069"
        val ratio = U.digits(String.format(Locale.US, "%.2f", t.inkRatio), prefs.arabicDigits).replace(".", "٫")
        col.addView(Ui.muted(ctx, "تباين النص مع البطاقة: " + isolated("$ratio : 1") + // digits-ok: الرقم على U.digits جوه ratio و isolated بتعزله
            if (t.correctedInk) " — صُحّح تلقائيًا حتى AA (4.5 : 1)." else " — مطابق حتى AA دون تصحيح."))

        fun swatchRow(title: String, list: List<Int>, current: Int, pick: (Int) -> Unit) {
            col.addView(Ui.heading(ctx, title))
            for (chunk in list.chunked(8)) {
            val h = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            for (c in chunk) {
                val dot = View(ctx)
                val size = T.dp(ctx, 30)
                dot.layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginEnd = T.dp(ctx, 6); topMargin = T.dp(ctx, 6); bottomMargin = T.dp(ctx, 6)
                }
                dot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(c)
                    setStroke(if (c == current) T.dp(ctx, 3) else T.dp(ctx, 1), if (c == current) AppColors.c_c9a227 else 0x33000000)
                }
                dot.contentDescription = if (c == current) "$title — مختار" else title // digits-ok: contentDescription فيه عنوان، مفيش رقم
                dot.setOnClickListener {
                    try { pick(c); draw() } catch (e: Throwable) { CrashGuard.log(e) }
                }
                h.addView(dot)
            }
            col.addView(h)
            }
        }

        val btnRatio = U.digits(String.format(Locale.US, "%.2f", ColorStudio.contrastRatio(t.gold, t.onGold)), prefs.arabicDigits).replace(".", "٫")
        col.addView(Ui.muted(ctx, "تباين نص الزر مع لون التمييز: " + isolated("$btnRatio : 1") + " — هذا الموضع أكثر ما يقع فيه الخطأ، ويُصحَّح تلقائيًا.")) // digits-ok: الرقم على U.digits جوه btnRatio

        swatchRow("اللون الأساسي", ColorStudio.SWATCHES, pal.base) { prefs.colorBase = it }
        // الافتراضي `#C9A227` مش في `SWATCHES`، فصف التمييز كان بيفتح بلا أي لون محدَّد.
        swatchRow("لون التمييز", ColorStudio.SWATCHES + listOf(ColorStudio.DEFAULT.accent), pal.accent) { prefs.colorAccent = it }
        swatchRow("لون الورق", ColorStudio.PAPER_SWATCHES, pal.paper) { prefs.colorPaper = it }

        col.addView(Ui.button(ctx, "انسخ الثيم (JSON)") {
            try {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("daftari-theme", ColorStudio.toJson(pal(ctx))))
                T.toast(ctx, "الثيم اتنسخ. الصقه في أي مكان تحبه.")
            } catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, "تعذّر النسخ على هذا الجهاز.") }
        })
        col.addView(Ui.buttonSecondary(ctx, "استورد الثيم من الحافظة") {
            try {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val s = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString() ?: ""
                val p = ColorStudio.fromJson(s)
                if (p == null) T.toast(ctx, "النص في الحافظة ليس ثيمًا صالحًا.")
                else { prefs.colorBase = p.base; prefs.colorAccent = p.accent; prefs.colorPaper = p.paper; T.toast(ctx, "الثيم اتقرأ."); draw() }
            } catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, "تعذّرت القراءة من الحافظة.") }
        })
        col.addView(Ui.buttonSecondary(ctx, "رجوع للافتراضي") {
            try {
                prefs.colorBase = ColorStudio.DEFAULT.base
                prefs.colorAccent = ColorStudio.DEFAULT.accent
                prefs.colorPaper = ColorStudio.DEFAULT.paper
                draw()
            } catch (e: Throwable) { CrashGuard.log(e) }
        })

    }
}
