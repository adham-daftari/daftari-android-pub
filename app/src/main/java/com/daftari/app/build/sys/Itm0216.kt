package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0216 — مسودة وصية تبدأ بأسئلة مرشدة.
 *
 * الأداة بتسأل وبتنظّم وبتخزّن — **مفيش حكم شرعي ولا أنصبة مكتوبة من عندي**. البند نفسه
 * بيطلب تنبيه المستخدم لمراجعة جهة مختصة، والتنبيه ده على الشاشة وفي آخر المسودة.
 */
class Itm0216 : Fragment() {
    private lateinit var col: LinearLayout
    private val qs = listOf(
        "الثلث: إيه اللي عايز يوصي بيه في حدود ثلث التركة؟",
        "الوارثون: مين الموجودين فعلًا وقت الكتابة؟",
        "الديون: فيه ديون عليك أو لك؟ اكتبها بالتفصيل.",
        "الأمانات: فيه حاجة عندك لحد لازم ترجع؟",
        "الوصاية على الصغار: مين يتولى الأمر؟"
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "s216_will")
        val drafts = st.list()

        val s = S.section(c, col, "أسئلة قبل الكتابة", "الإجابة بتتبني عليها المسودة", "✎")
        qs.forEach { q -> S.note(c, s, "• " + q) }
        s.addView(B4.button(c, "ابدأ مسودة") {
            S.ask(c, "مسودة وصية", qs.map { it.take(18) to "" }) { v ->
                if (v.all { it.isBlank() }) { S.info(c, "فاضية", "مفيش إجابات — المسودة فاضية."); return@ask }
                val o = JSONObject()
                qs.forEachIndexed { idx, q -> o.put(q, v.getOrElse(idx) { "" }) }
                o.put("date", S.today().toString())
                st.add(o); reload()
            }
        })

        val list = S.section(c, col, "مسوداتي", SA.d(c, drafts.size.toString()), "▤")
        if (drafts.isEmpty()) S.empty(c, list, "مفيش مسودة لسه")
        drafts.reversed().forEach { o ->
            B4.row(c, list, "مسودة " + o.optString("date"), "", null)
            qs.forEach { q ->
                val a = o.optString(q)
                if (a.isNotBlank()) list.addView(B4.text(c, q.substringBefore(":"), 11.5f, B4.muted(c, B4.Pal.NEW)).apply {
                    setPadding(0, B4.dp(c, 4), 0, 0)
                })
                if (a.isNotBlank()) list.addView(B4.text(c, a, 12.5f, B4.ink(c, B4.Pal.NEW)))
            }
            val bar = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
            bar.addView(B4.button(c, "تعديل", true) {
                S.ask(c, "تعديل المسودة", qs.map { it.take(18) to o.optString(it) }) { v ->
                    st.update(o.optString("id")) { x -> qs.forEachIndexed { idx, q -> x.put(q, v.getOrElse(idx) { "" }) } }
                    reload()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            bar.addView(B4.button(c, "حذف", false) {
                S.confirm(c, "تحذف المسودة دي؟") { st.remove(o.optString("id")); reload() }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            list.addView(bar)
            B4.hr(c, list, 6, 0)
        }

        val w = S.section(c, col, "تنبيه", "لازم", "⚠")
        S.note(c, w, "المسودة دي ورقة تنظيم مش وصية معتمدة. الأنصبة وأحكام الوصية والثلث بترجع لجهة مختصة — اعرض المسودة على من تثق بعلمه قبل الاعتماد، ولا تعتمد على التطبيق في توزيع التركة.")
        S.note(c, w, "التطبيق ما بيحسبش أنصبة ولا بيحكم في صحة الوصية — ده شغل أهل العلم والقضاء.")
        B4.footer(c, col, "المسودات على جهازك بس")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مسودة وصية", "ITM-0216 · أسئلة مرشدة")
        col = c0; reload(); return sv
    }
}
