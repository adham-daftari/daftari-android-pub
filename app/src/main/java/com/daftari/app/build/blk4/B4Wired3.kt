package com.daftari.app.build.blk4

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** ٨٥ — حساب التركة: الوعاء القابل للتقسيم (التركة ناقص الديون والوصية بحد الثلث). الأنصبة لا تُحسب هنا. */
class B4InheritLive : Fragment() {
    private lateinit var col: LinearLayout
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val estate = W.num(W.get(c, "in_estate", "0"))
        val debts = W.num(W.get(c, "in_debts", "0"))
        val wasiyya = W.num(W.get(c, "in_wasiyya", "0"))
        val third = estate / 3.0
        val wasiyyaOk = wasiyya <= third
        val effectiveW = if (wasiyyaOk) wasiyya else third
        val net = (estate - debts - effectiveW).coerceAtLeast(0.0)

        val a = B4.card(c, col); B4.cardHead(c, a, "التركة", "تُخرج الديون والوصية أولًا", "▤")
        fun field(key: String, label: String, v: Double) {
            B4.hr(c, a, 4, 4)
            B4.row(c, a, label, "", B4.text(c, "\u200E" + W.money(v) + "\u00A0ج.م\u200E", 13f, B4.ink(c), bold = true)).also {
                a.getChildAt(a.childCount - 1).setOnClickListener {
                    W.ask(requireContext(), label, listOf("المبلغ" to v.toString()), setOf(0)) { x -> W.put(requireContext(), key, x[0]); reload() }
                }
            }
        }
        // **تحذير قبل الأرقام، مش بعدها.** المستخدم بيقرا الأرقام ويمشي، وسطر تحت الأرقام
        // مش بيوقّفه. الشاشة دي وعاء مش أنصبة، والفرق ده لازم يبان قبل أي رقم.
        a.addView(B4.text(c, "⚠ دي حاسبة وعاء، مش حاسبة مواريث. الأنصبة الشرعية مش محسوبة هنا — راجع عالمًا أو جهة إفتاء.", 11f, B4.accentInk(c), bold = true).apply { setPadding(0, 0, 0, B4.dp(c, 6)) })
        field("in_estate", "قيمة التركة", estate)
        field("in_debts", "ديون تُسدّد أولًا", debts)
        field("in_wasiyya", "وصية", wasiyya)
        B4.hr(c, a, 4, 4)
        B4.row(c, a, "حد الثلث", "", B4.text(c, W.money(third), 13f, B4.ink(c), bold = true))
        B4.row(c, a, "الوصية في الحد؟", "", B4.text(c,
            if (estate <= 0) "حدّد التركة" else if (wasiyyaOk) "نعم" else "لأ — تُردّ للثلث",
            13f, if (wasiyyaOk) B4.ok(c) else B4.bad(c), bold = true))
        B4.hr(c, a, 6, 6)
        B4.row(c, a, "الصافي للقسمة", "", B4.text(c, "\u200E" + W.money(net) + "\u00A0ج.م\u200E", 16f, B4.accentInk(c), bold = true))
        a.addView(B4.text(c, "الحساب: التركة ناقص الديون، والوصية بحد أقصى ثلث الصافي. الشاشة دي بتحسب الوعاء بس، وما بتفتيش في الأنصبة.", 10.5f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
        B4.footer(c, col, "حساب الوعاء القابل للتقسيم فقط")
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "المواريث", "85 · حساب التركة")
        col = c0; reload(); return sv
    }
}
