package com.daftari.app.ui.misc

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.tools.ToolScreen

/**
 * شاشة تشخيص الخطوط — **`debug` فقط، مش في مسار المستخدم.**
 *
 * ٣١ ديسمبر ٢٠٢٦ — السبب: الحكم على خط واجهة لازم يكون من **Minikin على الجهاز**، مش من
 * HarfBuzz على الكمبيوتر. رندر الكمبيوتر طلع متضارب (نفس الخط ونفس الجملة بيتغيّروا مع
 * الحجم والموضع)، فمش صالح إنه يحكم على قرار بيخص ٥٣٠ مسار.
 *
 * الشاشة بترسم: التسعة اللي طلبها الوالد (لاتينية · الإعدادات · زرّان · القرآن · مسؤول ·
 * أولئك · لإ · يُؤْمِنُونَ · ٱلضَّآلِّينَ) + النصوص الحقيقية من التطبيق (عنوان «الإعدادات»
 * بنفس ستايل `Ui.title` · قيمة «لاتينية» بنفس ستايل قيمة الكارت)، في أربع عائلات خطوط
 * (Noto Sans Arabic · Almarai · IBM Plex Sans Arabic · Amiri كمرجع) × تلات أوزان.
 *
 * الحجم بيتحدد من الراوت: `FontDiag22` (22sp) و`FontDiagSmall` (10.5sp) — الاتنين على
 * نفس التخطيط عشان المقارنة تبقى بالعين على نفس العمود.
 */
class FontDiagScreen(private val sizeSp: Float) : ToolScreen() {
    override val screenTitle = "تشخيص الخطوط · " + sizeSp + "sp"

    private class Family(val name: String, val weights: List<Pair<String, Int>>)

    private val families = listOf(
        Family("Noto Sans Arabic", listOf(
            "R" to com.daftari.app.R.font.noto_arabic,
            "M" to com.daftari.app.R.font.noto_arabic_medium,
            "B" to com.daftari.app.R.font.noto_arabic_bold
        )),
        Family("Almarai", listOf(
            "R" to com.daftari.app.R.font.almarai,
            "M" to com.daftari.app.R.font.almarai,
            "B" to com.daftari.app.R.font.almarai_bold
        )),
        Family("IBM Plex Sans Arabic", listOf(
            "R" to com.daftari.app.R.font.plex_arabic,
            "M" to com.daftari.app.R.font.plex_arabic_medium,
            "B" to com.daftari.app.R.font.plex_arabic_bold
        )),
        Family("Amiri (مرجع)", listOf(
            "R" to com.daftari.app.R.font.amiri,
            "M" to com.daftari.app.R.font.amiri,
            "B" to com.daftari.app.R.font.amiri_bold
        ))
    )

    private val strings = listOf(
        "لاتينية", "الإعدادات", "زرّان", "القرآن", "مسؤول",
        "أولئك", "لإ", "يُؤْمِنُونَ", "ٱلضَّآلِّينَ"
    )

    private fun dp(ctx: Context, v: Float): Int = (v * ctx.resources.displayMetrics.density).toInt()

    private fun face(ctx: Context, res: Int): Typeface? = try {
        ctx.resources.getFont(res)
    } catch (e: Throwable) {
        null
    }

    override fun render(ctx: Context, col: LinearLayout) {
        // عنوان الشاشة نفسه بنفس ستايل Ui.title (Amiri Bold 22sp) — ده اللي اتكسر في settings3
        col.addView(TextView(ctx).apply {
            text = "الإعدادات"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(0xFFF8F1E0.toInt())
            typeface = face(ctx, com.daftari.app.R.font.amiri_bold)
        })
        // وقيمة كارت حقيقية بنفس ستايل القيمة (10.5sp)
        col.addView(TextView(ctx).apply {
            text = "لاتينية"
            textSize = 10.5f
            gravity = Gravity.CENTER
            setTextColor(0xFFB6C0D2.toInt())
            typeface = face(ctx, com.daftari.app.R.font.cairo)
        })

        for (fam in families) {
            col.addView(TextView(ctx).apply {
                text = fam.name
                textSize = 12f
                setPadding(0, dp(ctx, 14f), 0, dp(ctx, 4f))
                setTextColor(0xFFC9A328.toInt())
                typeface = face(ctx, com.daftari.app.R.font.cairo_bold)
            })
            for (s in strings) {
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                for ((tag, res) in fam.weights) {
                    row.addView(TextView(ctx).apply {
                        text = s
                        textSize = sizeSp
                        maxLines = 1
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        setTextColor(0xFFF8F1E0.toInt())
                        typeface = face(ctx, res)
                        contentDescription = fam.name + " " + tag + " " + s
                    })
                }
                col.addView(row)
            }
        }
    }
}
