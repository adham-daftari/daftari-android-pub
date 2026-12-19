package com.daftari.app.build.sys

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0175 — مُنشئ الخطبة والكلمة.
 *
 * أداة تحرير: المستخدم بيكتب، والأداة بتنظّم وبتعدّ وبتنسخ وبتصدّر. **مفيش نص خطبة جاهز
 * من عندنا** — النص الديني لازم ييجي من صاحبه أو من مصدر موثّق.
 */
class Itm0175 : Fragment() {
    private lateinit var col: LinearLayout
    private val fields = listOf("العنوان", "الافتتاح", "المقدمة", "المحتوى", "الخاتمة")

    private fun words(s: String): Int = s.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "s175_drafts")
        val drafts = st.list()

        val s = S.section(c, col, "مسودة جديدة", "الأقسام الخمسة", "✎")
        s.addView(B4.button(c, "اكتب خطبة جديدة") {
            S.ask(c, "عناصر الخطبة", fields.map { it to "" }) { v ->
                if (v.all { it.isBlank() }) { S.info(c, "فاضية", "مفيش حاجة تتكتب — المسودة فاضية."); return@ask }
                val o = JSONObject()
                fields.forEachIndexed { idx, f -> o.put(f, v.getOrElse(idx) { "" }) }
                o.put("date", S.today().toString())
                st.add(o); reload()
            }
        })

        val list = S.section(c, col, "مسوداتي", SA.d(c, drafts.size.toString()) + " مسودة", "▤")
        if (drafts.isEmpty()) S.empty(c, list, "مفيش مسودة لسه")
        drafts.reversed().forEach { o ->
            val title = o.optString("العنوان").ifBlank { "بلا عنوان" }
            val body = fields.drop(1).joinToString(" ") { o.optString(it) }
            B4.row(c, list, title, SA.d(c, words(body).toString()) + " كلمة · " + o.optString("date"), null)
            val bar = B4.hrow(c).apply { setPadding(0, 0, 0, B4.dp(c, 6)) }
            fun b(label: String, filled: Boolean, act: () -> Unit) =
                bar.addView(B4.button(c, label, filled) { act() }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            b("نسخ", false) {
                val txt = fields.joinToString("\n\n") { f -> if (o.optString(f).isBlank()) "" else f + ":\n" + o.optString(f) }
                try {
                    val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(title, txt))
                    S.info(c, "تم النسخ", "نص الخطبة كامل في الحافظة.")
                } catch (e: Throwable) { S.info(c, "مش قادر", "الحافظة مش متاحة على الجهاز ده.") }
            }
            b("تعديل", true) {
                S.ask(c, "تعديل: " + title, fields.map { it to o.optString(it) }) { v ->
                    st.update(o.optString("id")) { x -> fields.forEachIndexed { idx, f -> x.put(f, v.getOrElse(idx) { "" }) } }
                    reload()
                }
            }
            b("حذف", false) { S.confirm(c, "تحذف المسودة دي؟") { st.remove(o.optString("id")); reload() } }
            list.addView(bar)
            B4.hr(c, list, 0, 0)
        }

        val t = S.section(c, col, "قبل ما تطلع المنبر", "حاجات الأداة ما تقدرش تحكم فيها", "◉")
        S.note(c, t, "الأداة بتنظّم وبتعدّ الكلمات وبس. مراجعة النص ومدته وأحكام الخطبة مسؤولية الخطيب، ومفيش نص جاهز مكتوب من التطبيق.")
        B4.footer(c, col, "المسودات على جهازك — مفيش رفع لأي مكان")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "منشئ الخطبة", "ITM-0175 · اكتب واعدّد وانسخ")
        col = c0; reload(); return sv
    }
}
