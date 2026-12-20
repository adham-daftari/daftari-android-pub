package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0217 — خطة سداد ديون بمراتب يحددها المستخدم.
 *
 * المستخدم بيرتّب الديون بنفسه (مرتبة ١ تتدفع الأول)، والأداة بتحسب ترتيب السداد
 * بالمبلغ الشهري اللي بيدخله — حساب، مش فتوى.
 */
class Itm0217 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "s217_debts")
        val debts = st.list().sortedBy { it.optInt("rank", 99) }
        val monthly = SA.i(c, "s217_monthly", 0)
        val total = debts.sumOf { it.optDouble("amount", 0.0) }

        val s = S.section(c, col, "الخطة", "بالمبلغ الشهري اللي تحدده", "▤")
        s.addView(SA.slider(c, "المبلغ الشهري", 0, 5000, monthly) { v -> SA.setI(c, "s217_monthly", v) })
        S.kv(c, s, "إجمالي الديون", S.fmt(c, "%.2f", total), bold = true, color = B4.bad(c))
        S.kv(c, s, "المبلغ الشهري", S.fmt(c, "%.2f", monthly.toDouble()), bold = true, color = B4.gold(c))
        val months = if (monthly > 0) Math.ceil(total / monthly).toInt() else -1
        S.kv(c, s, "عدد الشهور", if (months < 0) "حدد مبلغ شهري" else SA.d(c, months.toString()) + " شهر", bold = true)
        S.kv(c, s, "تاريخ التخلص (تقديري)", if (months < 0) "—" else java.time.LocalDate.now().plusMonths(months.toLong()).toString(), bold = true)

        val add = S.section(c, col, "الديون", "المرتبة 1 تتدفع الأول", "＋")
        if (debts.isEmpty()) S.empty(c, add, "مفيش ديون مسجّلة")
        var left = monthly.toDouble()
        debts.forEachIndexed { idx, o ->
            val amount = o.optDouble("amount", 0.0)
            val pay = left.coerceAtMost(amount)
            left -= pay
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
            row.addView(B4.text(c, SA.d(c, (idx + 1).toString()) + ". " + o.optString("name"), 13f, B4.ink(c, B4.Pal.NEW), bold = true),
                LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.goldPill(c, S.fmt(c, "%.0f", amount)))
            add.addView(row)
            S.kv(c, add, "الدفعة الشهرية", if (pay <= 0.0) "لسه — بعد اللي قبله" else S.fmt(c, "%.2f", pay), bold = true,
                color = if (pay > 0) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
            val bar = B4.hrow(c).apply { setPadding(0, 0, 0, B4.dp(c, 6)) }
            bar.addView(B4.button(c, "▲ أعلى", false) {
                val l = st.list().sortedBy { it.optInt("rank", 99) }
                val i = l.indexOfFirst { it.optString("id") == o.optString("id") }
                if (i > 0) {
                    val a = l[i]; val b = l[i - 1]
                    st.update(a.optString("id")) { x -> x.put("rank", i - 1) }
                    st.update(b.optString("id")) { x -> x.put("rank", i) }
                    reload()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            bar.addView(B4.button(c, "حذف", false) {
                S.confirm(c, "تحذف الدين ده؟") { st.remove(o.optString("id")); reload() }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            add.addView(bar)
            B4.hr(c, add, 0, 0)
        }
        add.addView(B4.button(c, "أضف دين") {
            S.ask(c, "دين جديد", listOf("الاسم" to "", "المبلغ" to ""), setOf(1)) { v ->
                val amount = S.num(v.getOrElse(1) { "0" })
                if (amount <= 0.0) { S.info(c, "المبلغ", "اكتب مبلغ أكبر من صفر."); return@ask }
                val o = JSONObject()
                o.put("name", v.getOrElse(0) { "" }.ifBlank { "دين" })
                o.put("amount", amount)
                o.put("rank", st.list().size)
                st.add(o); reload()
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } })

        S.note(c, add, "الترتيب إنت اللي بتحدده — الأداة بتحسب المتبقي والشهور وبس. مفيش أي حكم شرعي على أولوية السداد.")
        B4.footer(c, col, "الأرقام من اللي كتبته — مفيش ربط بحسابات")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "خطة سداد الديون", "ITM-0217 · مرتبة بتحديدك")
        col = c0; reload(); return sv
    }
}
