package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0117 — جدول تراخيص لكل ملف صوتي، وأي ملف بلا سجل مكتمل لا يُشغَّل.
 *
 * الجدول: ملف · عنوان · شيخ أو مؤذن · مصدر · نوع الترخيص · رابط الإذن · تاريخ الإضافة.
 * السجل الناقص بيبان ناقص بأسماء الحقول الناقصة، والبوابة بترفضه.
 */
class Itm117 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = SysBAudio.list(c)
        val complete = all.count { SysBAudio.complete(it) }

        SB.banner(
            c, col,
            if (all.isEmpty()) "الجدول فاضي — ضيف سجل قبل ما أي ملف صوتي يتشغّل."
            else "سجلات: " + SB.n(c, all.size.toLong()) + " · كاملة: " + SB.n(c, complete.toLong()),
            if (all.isNotEmpty() && complete == all.size) B4.ok(c) else B4.bad(c)
        )

        val s = S.section(c, col, "إضافة سجل", "كل الحقول مطلوبة — الناقص بيقفل الملف", "＋")
        SB.action(c, s, "سجل ترخيص جديد", true) {
            S.ask(
                c, "سجل ترخيص صوتي",
                listOf(
                    "اسم الملف (مثال: adhan_makkah.mp3)" to "",
                    "العنوان" to "",
                    "الشيخ أو المؤذن" to "",
                    "المصدر (جهة/رابط)" to "",
                    "نوع الترخيص" to "",
                    "رابط الإذن أو الشروط" to ""
                )
            ) { v ->
                if (v.size < 6 || v[0].isBlank()) {
                    S.info(c, "ناقص", "اسم الملف مطلوب على الأقل.")
                } else {
                    val o = JSONObject()
                    o.put("file", v[0])
                    o.put("title", v[1])
                    o.put("reciter", v[2])
                    o.put("source", v[3])
                    o.put("licence", v[4])
                    o.put("url", v[5])
                    SysBAudio.add(c, o)
                    reload()
                }
            }
        }

        val list = S.section(c, col, "الجدول", "كل ملف وحالته", "▤")
        if (all.isEmpty()) S.empty(c, list, "مفيش سجل. أي ملف صوتي ممنوع يتشغّل لحد ما يتسجل.")
        all.forEach { o ->
            val ok = SysBAudio.complete(o)
            B4.hr(c, list, 6, 4)
            val head = B4.hrow(c)
            head.addView(B4.text(c, o.optString("title", o.optString("file", "")), 13f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.pill(c, if (ok) "مكتمل" else "ناقص", ok))
            list.addView(head)
            SB.kv(c, list, "الملف", o.optString("file", ""))
            SB.kv(c, list, "الشيخ/المؤذن", o.optString("reciter", ""))
            SB.kv(c, list, "المصدر", o.optString("source", ""))
            SB.kv(c, list, "الترخيص", o.optString("licence", ""))
            SB.kv(c, list, "رابط الشرط", o.optString("url", ""))
            SB.kv(c, list, "تاريخ الإضافة", o.optString("added", ""))
            val miss = SysBAudio.missing(o)
            if (miss.isNotEmpty()) {
                list.addView(B4.text(c, "ناقص: " + miss.joinToString(" · "), 11f, B4.bad(c)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
            }
            val gate = SysBAudio.decide(c, o.optString("file", ""))
            val gateColor = when (gate.verdict) {
                SysBAudio.Verdict.ALLOW -> B4.ok(c)
                SysBAudio.Verdict.WARN -> B4.gold(c)
                else -> B4.bad(c)
            }
            SB.kv(c, list, "البوابة", gate.label(), gateColor)
            SB.kv(c, list, "السبب", gate.reason)
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
            acts.addView(B4.button(c, "حذف السجل", false) {
                S.confirm(c, "تحذف السجل؟ الملف هيتقفل.") {
                    SysBAudio.remove(c, o.optString("id", "")); reload()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            list.addView(acts)
        }

        val rule = S.section(c, col, "اللي بيحكم", "البوابة", "⛔")
        S.note(c, rule, "الفحص بيرجّع تلات حالات: ممنوع (سجل بقيد) · مسموح بتحذير (مفيش سجل أو سجل ناقص — والتحذير بيتسجل) · مسموح (ترخيص مفتوح). كل موضع تشغيل بيسأله قبل ما يشغّل.")
        B4.footer(c, col, "كل ملف صوتي بسجل — أو ممنوع")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "تراخيص الصوتيات", "جدول لكل ملف — والناقص ما يتشغّلش")
        col = c0; reload(); return sv
    }
}
