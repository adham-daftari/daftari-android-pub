package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0334 — حاسبة الوقت الضائع والنافع.
 *
 * المستخدم بيدخل دقايق كل نشاط، والشاشة بتحسب اليوم والأسبوع والسنة، وبتقارنها
 * بدقايق العبادة اللي هو نفسه كتبها. **مفيش أحكام ومفيش نصائح** — أرقام وبس.
 * كل الأرقام من إدخال المستخدم، ومفيش رقم افتراضي بيتقدّم كأنه حقيقة عن حياته.
 */
class Sys334 : Fragment() {
    private lateinit var col: LinearLayout

    private fun seed() {
        val c = requireContext()
        val st = S.store(c, "s334")
        if (st.list().isEmpty()) {
            for (p in listOf("سوشيال ميديا" to 60, "يوتيوب" to 45, "ألعاب" to 30, "تنقل" to 40, "انتظار" to 20)) {
                val o = JSONObject(); o.put("name", p.first); o.put("mins", p.second); st.add(o)
            }
        }
        val ib = S.store(c, "s334_ib")
        if (ib.list().isEmpty()) {
            for (n in listOf("صلوات", "قرآن", "ذكر")) {
                val o = JSONObject(); o.put("name", n); o.put("mins", 0); ib.add(o)
            }
        }
    }

    private fun total(key: String): Int {
        var t = 0
        for (o in S.store(requireContext(), key).list()) t += o.optInt("mins", 0)
        return t
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val wasted = S.store(c, "s334").list()
        val ibada = S.store(c, "s334_ib").list()
        val dayW = total("s334")
        val dayI = total("s334_ib")

        val s = S.section(c, col, "الوقت الضائع والنافع", "أرقام من إدخالك — بلا أحكام", "◈")
        S.kv(c, s, "وقت مسجّل في اليوم", if (dayW == 0) "لا شيء" else S.fmt(c, "%.0f", dayW.toDouble()) + " دقيقة", bold = true)
        S.kv(c, s, "وقت عبادة مسجّل", if (dayI == 0) "لا شيء" else S.fmt(c, "%.0f", dayI.toDouble()) + " دقيقة", bold = true)
        if (dayW > 0) {
            S.kv(c, s, "في الأسبوع", S.fmt(c, "%.0f", (dayW * 7).toDouble()) + " دقيقة", bold = true)
            S.kv(c, s, "في السنة", S.fmt(c, "%.0f", (dayW.toLong() * 365L).toDouble()) + " دقيقة")
        }
        if (dayI > 0) S.kv(c, s, "نسبة العبادة من المسجّل", S.pct(c, dayI * 100.0 / (dayI + dayW).coerceAtLeast(1)))
        S.note(c, s, "الحساب من اللي كتبته أنت. الشاشة ما بتقولش «كتير» ولا «قليل» — القرار ليك.")

        val maxW = wasted.maxOfOrNull { it.optInt("mins", 0) }?.coerceAtLeast(1) ?: 1
        for (o in wasted) {
            val mins = o.optInt("mins", 0)
            S2.barRow(c, col, o.optString("name"), S.fmt(c, "%.0f", mins.toDouble()) + " د",
                mins.toFloat() / maxW.toFloat())
        }

        val edit = B4.card(c, col)
        B4.cardHead(c, edit, "نشاطاتك", "اضغط على أي نشاط تعدّل دقايقه", "◇")
        for (o in wasted) {
            val row = B4.hrow(c)
            row.addView(B4.text(c, o.optString("name") + " · " + S.fmt(c, "%.0f", o.optInt("mins", 0).toDouble()) + " د", 12.5f, B4.ink(c, B4.Pal.NEW)),
                LinearLayout.LayoutParams(0, -2, 1f))
            val b = B4.button(c, "تعديل", filled = false) {
                val id = o.optString("id")
                S.ask(requireContext(), o.optString("name"), listOf("دقايق في اليوم" to o.optInt("mins", 0).toString()), setOf(0)) { v ->
                    S.store(requireContext(), "s334").update(id) { it.put("mins", S.num(v[0]).toInt()) }
                    reload()
                }
            }
            row.addView(b, LinearLayout.LayoutParams(-2, -2))
            edit.addView(row)
            B4.hr(c, edit, 3, 3)
        }
        edit.addView(B4.button(c, "أضف نشاط") {
            S.ask(requireContext(), "نشاط جديد", listOf("الاسم" to "", "دقايق في اليوم" to ""), setOf(1)) { v ->
                if (v[0].isNotBlank()) {
                    val o = JSONObject(); o.put("name", v[0]); o.put("mins", S.num(v[1]).toInt())
                    S.store(requireContext(), "s334").add(o); reload()
                }
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        val ib = B4.card(c, col)
        B4.cardHead(c, ib, "وقت العبادة", "إنت اللي بتكتبه — مش رقم من عندي", "◇")
        for (o in ibada) {
            val row = B4.hrow(c)
            row.addView(B4.text(c, o.optString("name") + " · " + S.fmt(c, "%.0f", o.optInt("mins", 0).toDouble()) + " د", 12.5f, B4.ink(c, B4.Pal.NEW)),
                LinearLayout.LayoutParams(0, -2, 1f))
            val b = B4.button(c, "تعديل", filled = false) {
                val id = o.optString("id")
                S.ask(requireContext(), o.optString("name"), listOf("دقايق في اليوم" to o.optInt("mins", 0).toString()), setOf(0)) { v ->
                    S.store(requireContext(), "s334_ib").update(id) { it.put("mins", S.num(v[0]).toInt()) }
                    reload()
                }
            }
            row.addView(b, LinearLayout.LayoutParams(-2, -2))
            ib.addView(row)
            B4.hr(c, ib, 3, 3)
        }
        S.note(c, ib, "سايبها صفر لحد ما تكتبها بنفسك — «لا شيء» أصدق من رقم مخترع.")

        B4.footer(c, col, "حساب محلي · مفيش إرسال ولا مقارنة بأحد")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حاسبة الوقت", "ITM-0334 · ضائع ونافع")
        col = c0
        seed()
        reload()
        return sv
    }
}
