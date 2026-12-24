package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.pray.Content
import org.json.JSONObject

/**
 * ITM-0438 — ربط جدول السَّبَق والسَّبَقي والمَنزل بتسجيل ما أتممته.
 *
 * **الاصطلاحات** (سبق · سبقي · منزل) بتتحمّل من `library2/manzil.json` بمصدرها —
 * مش هشرحها من ذاكرتي. التسجيل نفسه شغال: كل يوم تسجّل الثلاثة، وبيتحفظ على الجهاز،
 * والشاشة بتفتح شاشة الحفظ الموجودة في التطبيق.
 */
class Sys438 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "السَّبَق والسَّبَقي والمَنزل", "اصطلاحات بمصدرها + تسجيل يومي", "◈")
        // ٢٤ ديسمبر ٢٠٢٦ — العدّاد بعد الرسم: فرق `col.childCount` هو اللي المستخدم شايفه.
        val defs = S2.partial(c, "manzil")
        val before = col.childCount
        if (defs.isEmpty()) S2.empty(c, col, "تعريفات الاصطلاحات", "manzil")
        else for (e in defs) S2.entryBadged(c, col, e)
        // M من الملف بالحارس نفسه (`Content.audit`)، وN من الشجرة — والمصدر المعلَن للشاشة
        // هو `Content.audit`، فالحارس بيفضل شايفه.
        S2.drawnRow(c, s, "اصطلاحات على الشاشة", col.childCount - before, Content.audit(c, "manzil").total)

        val today = java.time.LocalDate.now().toString()
        val rows = S.store(c, "s438").list()
        val mine = rows.firstOrNull { it.optString("d") == today }

        val card = B4.card(c, col)
        B4.cardHead(c, card, "تسجيل اليوم", today, "◇")
        S.kv(c, card, "السَّبَق", if (mine == null) "لا شيء" else S2.n(mine.optInt("sabq", 0)), bold = true)
        S.kv(c, card, "السَّبَقي", if (mine == null) "لا شيء" else S2.n(mine.optInt("sabqi", 0)), bold = true)
        S.kv(c, card, "المَنزل", if (mine == null) "لا شيء" else S2.n(mine.optInt("manzil", 0)), bold = true)
        card.addView(B4.button(c, "سجّل أرقام اليوم") {
            S.ask(requireContext(), "أرقام اليوم",
                listOf("السَّبَق" to (mine?.optInt("sabq", 0)?.toString() ?: ""),
                    "السَّبَقي" to (mine?.optInt("sabqi", 0)?.toString() ?: ""),
                    "المَنزل" to (mine?.optInt("manzil", 0)?.toString() ?: "")), setOf(0, 1, 2)) { v ->
                val st = S.store(requireContext(), "s438")
                val id = mine?.optString("id") ?: ""
                if (id.isBlank()) {
                    val o = JSONObject()
                    o.put("d", today)
                    o.put("sabq", S.num(v[0]).toInt())
                    o.put("sabqi", S.num(v[1]).toInt())
                    o.put("manzil", S.num(v[2]).toInt())
                    st.add(o)
                } else st.update(id) {
                    it.put("sabq", S.num(v[0]).toInt())
                    it.put("sabqi", S.num(v[1]).toInt())
                    it.put("manzil", S.num(v[2]).toInt())
                }
                reload()
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        val hist = B4.card(c, col)
        B4.cardHead(c, hist, "السجل", "آخر ما سجّلت", "◇")
        if (rows.isEmpty()) S.empty(c, hist, "مفيش تسجيل بعد")
        for (o in rows.reversed().take(14)) {
            S.kv(c, hist, o.optString("d"),
                // ٢١ ديسمبر ٢٠٢٦ — كان «٣ · ١ · ٢»: تلات أرقام عريانة، مفيش حاجة تقول
                // أي رقم لأي مرحلة. الكلمة جنب كل رقم بتشيل اللبس في RTL.
                "سبق " + S2.n(o.optInt("sabq", 0)) + " · سبقي " + S2.n(o.optInt("sabqi", 0)) + " · منزلة " + S2.n(o.optInt("manzil", 0)))
        }

        col.addView(B4.button(c, "افتح شاشة الحفظ والمراجعة") {
            val f = com.daftari.app.ui.doors.Routes.open("HifzFragment")
            if (f == null) S.info(requireContext(), "مش متاح", "الشاشة مش مربوطة في Routes.")
            else S2.go(f)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) })

        B4.footer(c, col, "تسجيل محلي · الاصطلاحات من ملف بمصدره")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "السبق والمنزل", "ITM-0438 · ربط بالحفظ")
        col = c0
        reload()
        return sv
    }
}
