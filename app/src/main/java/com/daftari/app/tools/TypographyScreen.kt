package com.daftari.app.tools

import android.content.Context
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.U
import com.daftari.app.ui.design.Typography
import com.daftari.app.ui.design.Ui

/**
 * شاشة «الطباعة» (البند ٥ من قسم «ضياء»، ملحق v14).
 *
 * مقاس مستقل لكل قسم (الواجهة، المصحف، النصوص الشرعية)، وأربعة أنماط قراءة جاهزة،
 * ومعاينة حقيقية لكل نمط بنفس المقاس وارتفاع السطر اللي هيتطبق.
 */
class TypographyScreen : ToolScreen() {
    override val screenTitle = "الطباعة"

    // نص تجريبي محايد بتشكيل كامل — ممنوع استخدام نص قرآني أو حديث كعيّنة خط
    private val sample = "نَصٌّ تَجْرِيبِيٌّ لِقِيَاسِ ارْتِفَاعِ السَّطْرِ وَالتَّشْكِيلِ، وَلَيْسَ اقْتِبَاسًا."

    override fun render(ctx: Context, col: LinearLayout) {
        col.addView(Ui.muted(ctx, "لكل قسم مقاسه المستقل: الواجهة، والمصحف، والنصوص الشرعية. النمط يغيّر المقاس وارتفاع السطر مع بعض، وارتفاع السطر مضبوط بحيث لا يقصّ التشكيل. والاختيار يُحفظ لكل قسم على حدة."))

        for (section in Typography.SECTIONS) {
            val card = Ui.card(ctx)
            card.addView(Ui.heading(ctx, Typography.sectionAr(section)))
            val cur = Typography.styleOf(ctx, section)
            val eff = Typography.effectiveSp(ctx, section)
            card.addView(Ui.body(ctx, "المقاس الحالي: " + U.digits("${Math.round(eff)}") + " نقطة • النمط: " + Typography.style(cur).name, 14f))

            // معاينة النص بالمقاس الفعلي
            val preview = TextView(ctx).apply {
                text = sample
                textSize = eff
                setLineSpacing(0f, Typography.style(cur).lineFactor)
                setTextColor(ctx.resources.getColor(com.daftari.app.R.color.ink, null))
                setPadding(0, 8, 0, 12)
            }
            card.addView(preview)

            for (s in Typography.STYLES) {
                val row = Ui.body(ctx, s.name + " — " + s.note, 13f)
                row.textSize = Typography.sizeSp(13f, "comfort", 1f)
                card.addView(row)
                if (s.id != cur) card.addView(Ui.buttonSecondary(ctx, "طبّق نمط " + s.name) {
                    Typography.setStyle(ctx, section, s.id)
                    refresh()
                })
            }
            card.addView(Ui.body(ctx, "المقاس:", 13f))
            card.addView(Ui.buttonSecondary(ctx, "أصغر") {
                Typography.setScale(ctx, section, Typography.scaleOf(ctx, section) - 0.1f); refresh()
            })
            card.addView(Ui.buttonSecondary(ctx, "أكبر") {
                Typography.setScale(ctx, section, Typography.scaleOf(ctx, section) + 0.1f); refresh()
            })
            col.addView(card)
        }
    }

    private fun refresh() {
        parentFragmentManager.beginTransaction().detach(this).commitNow()
        parentFragmentManager.beginTransaction().attach(this).commitNow()
    }
}
