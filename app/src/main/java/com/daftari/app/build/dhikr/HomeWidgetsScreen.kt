package com.daftari.app.build.dhikr

import android.app.AlertDialog
import android.content.Context
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.U
import com.daftari.app.tools.ToolScreen
import com.daftari.app.ui.design.Ui

/**
 * DHIKR-01 — شاشة نظام الوحدات الداخلية (أحجام وترتيب).
 *
 * الشبكة حقيقية: كل وحدة بتترسم بعرضها (`span` = ١ أو ٢ من عمودين)، والقيمة اللي جواها
 * بتتقرا من مصدرها وقت الرسم (`HomeWidgets.value`). الضغط على وحدة بيفتح: تكبير/تصغير ·
 * تحريك لفوق/لتحت · حذف. و«ضيف وحدة» بتضيف النوع اللي لسه مش موجود.
 *
 * مفيش وحدة بتتعرض فاضية: القيمة إما رقم/حالة حقيقية، وإما «—» ومعاها سبب في السطر التحتاني.
 */
class HomeWidgetsScreen : ToolScreen() {
    override val screenTitle = "وحدات الرئيسية"

    override fun render(ctx: Context, col: LinearLayout) {
        // ٢٤ ديسمبر ٢٠٢٦ — **إعادة صياغة:** «(ودجت الصلاة النظامي مكانه بره)» جملة مكانتش مفهومة
        // (صاحب التطبيق نفسه وقف عندها). الجملة الجديدة تقول نفس الحاجة بكلام الناس.
        col.addView(Ui.muted(ctx, "وحدات صغيرة بتظبط حجمها وترتيبها. دي وحدات جوّه دفتري نفسه، مش على شاشة الموبايل. الودجت الوحيد اللي بيظهر على الشاشة هو ودجت الصلاة، وله إعداد لوحده."))

        val list = HomeWidgets.load(ctx)
        if (list.isEmpty()) {
            col.addView(Ui.muted(ctx, "مفيش وحدات. اضغط «ضيف وحدة» تحت واختار من الموجود."))
        } else {
            // شبكة بعمودين: كل صف بيتجمع لحد ما يتم عمودين.
            var row: LinearLayout? = null
            var used = 0
            for ((index, w) in list.withIndex()) {
                val span = w.optInt("span", 1).coerceIn(1, 2)
                if (row == null || used + span > 2) {
                    row = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                            topMargin = dp(ctx, 8)
                        }
                    }
                    col.addView(row)
                    used = 0
                }
                row!!.addView(cell(ctx, index, w.optString("id"), span), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, span.toFloat()).apply {
                    marginStart = dp(ctx, 8)
                })
                used += span
            }
        }

        col.addView(Ui.button(ctx, "ضيف وحدة") {
            val have = HomeWidgets.load(ctx).map { it.optString("id") }.toSet()
            val missing = HomeWidgets.TYPES.filter { it.id !in have }
            if (missing.isEmpty()) {
                com.daftari.app.tools.T.toast(ctx, "كل الوحدات مضافة")
                return@button
            }
            AlertDialog.Builder(ctx).setTitle("ضيف وحدة")
                .setItems(missing.map { it.label }.toTypedArray()) { _, n ->
                    HomeWidgets.add(ctx, missing[n].id)
                    draw()
                }
                .setNegativeButton("إلغاء", null).show()
        })
        col.addView(Ui.muted(ctx, "الترتيب والأحجام بيتحفظوا على الجهاز. مفيش وحدة بتظهر على شاشة الجهاز من هنا."))
    }

    private fun cell(ctx: Context, index: Int, id: String, span: Int): LinearLayout {
        val card = Ui.card(ctx, true)
        card.addView(Ui.heading(ctx, HomeWidgets.title(id)))
        val value = TextView(ctx).apply {
            text = HomeWidgets.value(ctx, id)
            textSize = 22f
            setTextColor(com.daftari.app.ui.design.DesignTokens.INK)
            setPadding(0, dp(ctx, 4), 0, 0)
        }
        card.addView(value)
        card.addView(Ui.muted(ctx, HomeWidgets.sub(ctx, id)))
        card.addView(Ui.muted(ctx, "حجم " + U.digits(span.toString()) + " · ترتيب " + U.digits((index + 1).toString())))
        card.isClickable = true
        card.setOnClickListener {
            val actions = ArrayList<String>()
            if (span == 1) actions.add("كبّر لعمودين") else actions.add("صغّر لعمود")
            if (index > 0) actions.add("حرّك لفوق")
            if (index < HomeWidgets.load(ctx).size - 1) actions.add("حرّك لتحت")
            actions.add("احذف")
            AlertDialog.Builder(ctx).setTitle(HomeWidgets.title(id))
                .setItems(actions.toTypedArray()) { _, n ->
                    val a = actions[n]
                    when {
                        a.startsWith("كبّر") -> HomeWidgets.setSpan(ctx, index, 2)
                        a.startsWith("صغّر") -> HomeWidgets.setSpan(ctx, index, 1)
                        a.startsWith("حرّك لفوق") -> HomeWidgets.move(ctx, index, -1)
                        a.startsWith("حرّك لتحت") -> HomeWidgets.move(ctx, index, 1)
                        else -> HomeWidgets.removeAt(ctx, index)
                    }
                    draw()
                }
                .setNegativeButton("إغلاق", null).show()
        }
        return card
    }

    private fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
}
