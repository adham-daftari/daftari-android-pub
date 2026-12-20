package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.ui.doors.Routes

/**
 * ITM-0546 — واجهة برمجية موثّقة للمطورين.
 *
 * **التوثيق ده هو الـAPI الحقيقي:** نقاط الامتداد الموجودة فعلًا (معرّفات الشاشات في
 * `Routes` + مخططات ملفات المحتوى في `assets/library2/`). **البيئة المعزولة = مفيش كود:**
 * الإضافة بيانات بس، فمفيش حاجة تتنفّذ تقدر توصل لحاجة.
 */
class Sys546 : Fragment() {
    private lateinit var col: LinearLayout

    private val schemas = listOf(
        "shubuhat" to "شبهة · رد · مصدر · موضوع",
        "akhlaq" to "خلق · نص (آية/حديث/قصة) · مصدر",
        "qna" to "سؤال · جواب · مصدر · موضوع",
        "reference" to "فهرس · مدخل · تعريف · مصدر",
        "atheism" to "دعوى · ملخص · مصدر",
        "letters" to "حرف · أشكاله · مصدر",
        "manzil" to "اصطلاح · تعريف · مصدر",
        "roots" to "جذر · وزن · معنى · مصدر",
        "narrators" to "راوٍ · سند · مصدر",
        "playbooks" to "مناسبة · خطوات · مصدر",
        "masarif" to "مصرف · تعريف · مصدر"
    )

    private fun spec(): String {
        val sb = StringBuilder()
        sb.append("دفتري — توثيق نقاط الامتداد\n\n")
        sb.append("1) حزم المحتوى (بيانات فقط):\n")
        for (s in schemas) sb.append(" - library2/").append(s.first).append(".json — ").append(s.second).append("\n")
        sb.append("\n2) الحارس: أي مدخل بلا verified أو بلا source بيظهر معلَّم «غير موثّق».\n")
        sb.append("3) معرّفات الشاشات: ").append(Routes.labels.size).append(" معرّف في Routes — الإضافة تقدر تشير لشاشة موجودة، مش تضيف كود.\n")
        sb.append("4) مفيش تنفيذ كود: مفيش تحميل dex/JS، ومفيش وصول لملفات التطبيق.\n")
        return sb.toString()
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "API للمطورين", "نقاط امتداد موثّقة · بيانات فقط", "◈")
        S.kv(c, s, "معرّفات شاشات", S2.n(Routes.labels.size), bold = true)
        S.kv(c, s, "حزم محتوى موثّقة", S2.n(schemas.size), bold = true)
        S.kv(c, s, "تنفيذ كود", "ممنوع — مفيش dex ولا JS", bold = true, color = B4.bad(c))
        S.note(c, s, "«بيئة معزولة» هنا معناها: مفيش كود يتنفّذ. الإضافة بيانات تُقرأ وتُعرض، فمفيش سطح هجوم جديد.")

        val t = B4.card(c, col)
        B4.cardHead(c, t, "حزم المحتوى", "الاسم · الشكل", "◇")
        B4.tableHead(c, t, listOf("الملف", "الشكل"))
        for (sc in schemas) B4.tableRow(c, t, listOf(sc.first, sc.second))

        val r = B4.card(c, col)
        B4.cardHead(c, r, "قواعد إلزامية", "لأي إضافة", "◇")
        r.addView(B4.text(c, "· النوع content فقط — أي code مرفوض.", 12.5f, B4.ink(c, B4.Pal.NEW)))
        r.addView(B4.text(c, "· كل مدخل لازم مصدر، وإلا بيظهر معلَّم «غير موثّق».", 12.5f, B4.ink(c, B4.Pal.NEW)))
        r.addView(B4.text(c, "· مفيش وصول لبيانات المستخدم من الإضافة.", 12.5f, B4.ink(c, B4.Pal.NEW)))
        r.addView(B4.text(c, "· مفيش تحميل ملفات خارجية ولا شبكة من داخل الإضافة.", 12.5f, B4.ink(c, B4.Pal.NEW)))

        col.addView(B4.button(c, "شارك التوثيق") {
            try {
                val i = android.content.Intent(android.content.Intent.ACTION_SEND)
                i.type = "text/plain"
                i.putExtra(android.content.Intent.EXTRA_TEXT, spec())
                startActivity(android.content.Intent.createChooser(i, "مشاركة التوثيق"))
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        col.addView(B4.button(c, "افتح نظام الإضافات", filled = false) { S2.go(Sys545()) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })

        B4.footer(c, col, "API = بيانات موثّقة · بلا تنفيذ كود")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "API للمطورين", "ITM-0546 · توثيق نقاط الامتداد")
        col = c0
        reload()
        return sv
    }
}
