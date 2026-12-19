package com.daftari.app.ui.misc

import android.content.Context
import android.graphics.Paint
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.R
import com.daftari.app.ui.design.Bidi
import com.daftari.app.ui.design.LicenceText

/**
 * رخصة مطوية: سطر واحد ظاهر («اقرأ نص الرخصة») والنص الكامل بيتفتح بالضغط.
 *
 * OFL ١٫١ الشرط ٢ بيسمح بالنص «as stand-alone text files, human-readable headers or in the
 * appropriate machine-readable metadata fields … as long as those fields can be easily viewed
 * by the user» — والنص هنا جوّه التطبيق في `assets/licenses/`، مش مجلوب من الشبكة
 * (قرار ٢٠٢٦-١٢-١٣ ٠١:٢٣). النص كامل ومتاح بضغطة، ومش مفتوح على الشاشة.
 */
object LicenceRow {

    fun make(ctx: Context, label: String, body: String, d: Float, changes: String? = null): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.RIGHT
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            val full = Bidi.apply(TextView(ctx).apply {
                text = if (Bidi.isLatinBlock(body)) LicenceText.reflow(body) else body
                textSize = 11f
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                gravity = Gravity.RIGHT
                setLineSpacing(4 * d, 1f)
                setPadding(0, (6 * d).toInt(), 0, (4 * d).toInt())
                visibility = View.GONE
            })
            addView(Bidi.apply(TextView(ctx).apply {
                // التسطير على «اقرأ نص الرخصة» بس — العنوان نفسه مش رابط.
                val tail = "اقرأ نص الرخصة"
                val head = if (label.isBlank()) "" else label + " · "
                val ss = android.text.SpannableString(head + tail)
                ss.setSpan(android.text.style.UnderlineSpan(), head.length, ss.length,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                text = ss
                textSize = 12f
                setTextColor(ctx.resources.getColor(R.color.heading, null))
                gravity = Gravity.RIGHT
                isClickable = true
                setPadding(0, (6 * d).toInt(), 0, (2 * d).toInt())
                setOnClickListener {
                    full.visibility = if (full.visibility == View.GONE) View.VISIBLE else View.GONE
                }
            }))
            // سطر التغييرات: النص اللي القارئ بيقراه اتغيّر، وهو لازم يعرف إيه اللي اتغيّر.
            // مش شرط رخصة بقدر ما هو أمانة — النسبة مش بس «مين قال»، كمان «إيه اللي اتغيّر».
            if (!changes.isNullOrBlank()) addView(Bidi.apply(TextView(ctx).apply {
                text = "التغييرات: " + changes
                textSize = 10.5f
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                gravity = Gravity.RIGHT
                setLineSpacing(3 * d, 1f)
                setPadding(0, 0, 0, (2 * d).toInt())
            }))
            addView(full)
        }
}
