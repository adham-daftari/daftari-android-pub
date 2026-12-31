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
 * ٣١ ديسمبر ٢٠٢٦ — الحكم على خط واجهة لازم يكون من **Minikin على الجهاز**، مش من HarfBuzz
 * على الكمبيوتر (رندر الكمبيوتر طلع متضارب: نفس الخط ونفس الجملة بيتغيّروا مع الحجم والموضع).
 *
 * **النسخة التانية** بعد لقطة `52988046704`: النسخة الأولى كانت بترسم نص كريمي على خلفية
 * الشاشة الكريمية (النص كله اختفى)، وكانت أطول من الشاشة (كل عائلة لوحدها). دلوقتي:
 * خلفية كحلية صريحة · كل عائلة **عمود** والتسعة **صفوف** (الصورة كلها في شاشة واحدة) ·
 * كل خلية فيها الوزنين Regular وBold · وكل `TextView` له خلفية صريحة عشان حارس التباين
 * يقدر يقيس (كان بيرجّع `bg=('—')` و`ratio=0.00`).
 */
class FontDiagScreen(private val sizeSp: Float) : ToolScreen() {
    override val screenTitle = "تشخيص الخطوط · " + sizeSp + "sp"

    private class Family(val name: String, val regular: Int, val bold: Int)

    private val families = listOf(
        Family("Cairo (الحالي)", com.daftari.app.R.font.cairo, com.daftari.app.R.font.cairo_bold),
        Family("Noto Sans Arabic", com.daftari.app.R.font.noto_arabic, com.daftari.app.R.font.noto_arabic_bold),
        Family("Almarai", com.daftari.app.R.font.almarai, com.daftari.app.R.font.almarai_bold),
        // ٣١ ديسمبر ٢٠٢٦ — الملف بقى الرسمي من Google Fonts (٦٧١٠ حرف بدل ٥٩٧٦): اللي كان عندنا
        // نسخة مقصوصة، ودي اللي كانت بتكسر «لا».
        Family("Amiri الرسمي", com.daftari.app.R.font.amiri, com.daftari.app.R.font.amiri_bold)
    )

    private val strings = listOf(
        "لاتينية", "الإعدادات", "زرّان", "القرآن", "مسؤول",
        "أولئك", "لإ", "يُؤْمِنُونَ", "ٱلضَّآلِّينَ"
    )

    private val bg = 0xFF0B1220.toInt()
    private val cream = 0xFFF8F1E0.toInt()
    private val gold = 0xFFC9A328.toInt()

    private fun face(ctx: Context, res: Int): Typeface? = try {
        ctx.resources.getFont(res)
    } catch (e: Throwable) {
        null
    }

    override fun render(ctx: Context, col: LinearLayout) {
        col.setBackgroundColor(bg)

        // صف عناوين العائلات
        val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        for (fam in families) {
            head.addView(TextView(ctx).apply {
                text = fam.name
                textSize = 9f
                maxLines = 1
                gravity = Gravity.CENTER
                setTextColor(gold) // gold-ok: عنوان عمود على خلفية #0B1220 — الحارس بيحسب على الورق
                setBackgroundColor(bg)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                typeface = face(ctx, com.daftari.app.R.font.cairo_bold)
            })
        }
        col.addView(head)

        // ٩ صفوف × ٤ عائلات، وفي كل خلية الوزنين
        for (s in strings) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setBackgroundColor(bg)
            }
            for (fam in families) {
                val cell = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setBackgroundColor(bg)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                for (res in listOf(fam.regular, fam.bold)) {
                    cell.addView(TextView(ctx).apply {
                        text = s
                        textSize = sizeSp
                        maxLines = 1
                        gravity = Gravity.CENTER
                        setTextColor(cream)
                        setBackgroundColor(bg)
                        typeface = face(ctx, res)
                    })
                }
                row.addView(cell)
            }
            col.addView(row)
        }

        // ٣١ ديسمبر ٢٠٢٦ — `XML_INCOMPLETE FontDiagSmall — آخر حد y=1724 (<2000)`: الشاشة أقصر من
        // الـviewport فحارس اكتمال الشجرة حسّها مقصوصة. الحل تذييل حقيقي بارتفاع ثابت يوصل لآخر
        // الشاشة — مش صمت ولا استثناء في الحارس.
        col.addView(TextView(ctx).apply {
            text = "نهاية الشاشة · 4 عائلات × 9 جمل × وزنين (Regular · Bold) · " + sizeSp + "sp"
            textSize = 9f
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            setTextColor(cream)
            setBackgroundColor(bg)
            layoutParams = LinearLayout.LayoutParams(-1, (300 * ctx.resources.displayMetrics.density).toInt())
        })
    }
}
