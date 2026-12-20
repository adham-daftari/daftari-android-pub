package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0238 — مصليات المطارات والمحطات من بيانات مجتمعية قابلة للتصحيح.
 *
 * القايمة بتبدأ فاضية عن قصد: مفيش مصلّى مكتوب من عندي. المستخدم بيضيف اللي يعرفه،
 * وأي حد يقدر يصحّح أو يعلّم إن المكان اتغيّر — فالقايمة مجتمعية ومصدرها المستخدمون.
 */
class Itm0238 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "s238_musallas")
        val all = st.list()

        val s = S.section(c, col, "مصليات المطارات والمحطات", SA.d(c, all.size.toString()) + " مكان مسجّل", "⌖")
        S.note(c, s, "القايمة دي بتتبني من المستخدمين. مفيش مكان مكتوب من عند التطبيق، وكل إدخال بيقول مين صحّحه آخر مرة.")
        s.addView(B4.button(c, "أضف مكان") {
            S.ask(c, "مكان جديد", listOf("المطار أو المحطة" to "", "المكان جوه المبنى" to "", "ملاحظة (اختياري)" to "")) { v ->
                val place = v.getOrElse(0) { "" }.trim()
                if (place.isBlank()) { S.info(c, "ناقص", "اكتب اسم المطار أو المحطة."); return@ask }
                val o = JSONObject()
                o.put("place", place)
                o.put("where", v.getOrElse(1) { "" })
                o.put("note", v.getOrElse(2) { "" })
                o.put("by", "إضافة مستخدم")
                o.put("date", S.today().toString())
                st.add(o); reload()
            }
        })

        val list = S.section(c, col, "الأماكن", "دوس «صحّح» لو المعلومات اتغيّرت", "▤")
        if (all.isEmpty()) S.empty(c, list, "مفيش مكان مسجّل لسه — أضف أول واحد")
        all.forEach { o ->
            B4.row(c, list, o.optString("place"), o.optString("where"), null)
            val note = o.optString("note")
            if (note.isNotBlank()) list.addView(B4.text(c, note, 11.5f, B4.muted(c, B4.Pal.NEW)))
            list.addView(B4.text(c, "آخر تصحيح: " + o.optString("by") + " · " + o.optString("date"), 10.5f, B4.gold(c)))
            val bar = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
            bar.addView(B4.button(c, "صحّح", false) {
                S.ask(c, "تصحيح: " + o.optString("place"),
                    listOf("المكان جوه المبنى" to o.optString("where"), "ملاحظة" to o.optString("note"))) { v ->
                    st.update(o.optString("id")) { x ->
                        x.put("where", v.getOrElse(0) { "" })
                        x.put("note", v.getOrElse(1) { "" })
                        x.put("by", "تصحيح مستخدم")
                        x.put("date", S.today().toString())
                    }
                    reload()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            bar.addView(B4.button(c, "حذف", false) {
                S.confirm(c, "تحذف المكان ده؟") { st.remove(o.optString("id")); reload() }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            list.addView(bar)
            B4.hr(c, list, 0, 0)
        }
        S.note(c, list, "البيانات محلية على جهازك. المشاركة بين المستخدمين محتاجة خادم أو ملف تصدير — مش في الدفعة دي.")
        B4.footer(c, col, "مفيش مكان مكتوب من عند التطبيق — كله من المستخدمين")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مصليات المطارات", "ITM-0238 · قابلة للتصحيح")
        col = c0; reload(); return sv
    }
}
