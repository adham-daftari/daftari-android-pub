package com.daftari.app.build.quran

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

/** الدفعة ٤: QURAN-39 · مرآة المخارج بالكاميرا الأمامية */

/**
 * مصدر المرآة. الكاميرا الأمامية محتاجة CameraX + إذن CAMERA في المانيفست (ملف مشترك، مش من نطاقي)،
 * فالتنفيذ الحالي بيقول صريح إنها مش مربوطة، والواجهة جاهزة للربط بعد الدمج.
 */
interface MirrorSource {
    val available: Boolean
    /** يحطّ المعاينة في الحاوية اللي بتتسلّمه، وبيبعت نداء جاهزية لما تبدأ */
    fun attach(host: FrameLayout, onReady: () -> Unit)
}

object NoCameraMirror : MirrorSource {
    override val available = false
    override fun attach(host: FrameLayout, onReady: () -> Unit) { }
}

class Quran39 : Fragment() {
    private lateinit var col: LinearLayout
    private var startedAt = 0L

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = Q.store(c, "q39"); val all = st.list()
        val totalMin = all.sumOf { Q.num(it.optString("seconds")) } / 60.0

        val s = Q.section(c, col, "المرآة", if (NoCameraMirror.available) "الكاميرا جاهزة" else "مش متاحة في النسخة دي", "◉")
s.addView(B4.text(c, if (NoCameraMirror.available) "الكاميرا جاهزة." else "المرآة مش متاحة في النسخة دي. الجلسات بتتسجّل بإيدك من الأزرار تحت.", 12f, B4.muted(c, B4.Pal.NEW)).apply {
            setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8))
        })

        val timer = B4.text(c, "جاهز", 12f, B4.gold(c), bold = true)
        s.addView(timer)
        val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        B4.addW(acts, B4.button(c, "ابدأ جلسة") {
            startedAt = System.currentTimeMillis()
            timer.text = "شغّالة… اضغط «أوقف وسجّل»"
        }, 1f, 0)
        B4.addW(acts, B4.button(c, "أوقف وسجّل", filled = false) {
            if (startedAt == 0L) {
                Q.info(requireContext(), "مفيش جلسة", "اضغط «ابدأ جلسة» الأول.")
            } else {
                val secs = ((System.currentTimeMillis() - startedAt) / 1000).toInt()
                startedAt = 0L
                Q.ask(requireContext(), "سجّل الجلسة (" + com.daftari.app.U.digits("$secs") + " ثانية)", listOf("المنطقة/الحرف" to "", "ملاحظة" to "")) { v ->
                    st.add(JSONObject().put("zone", v[0]).put("note", v[1]).put("seconds", secs.toString())
                        .put("date", LocalDate.now().toString())); reload()
                }
            }
        }, 1f, 8)
        s.addView(acts)

        val sum = Q.section(c, col, "الجلسات", "متابعة التدريب", "▦")
        Q.kv(c, sum, "عدد الجلسات", com.daftari.app.U.digits(all.size.toString()), bold = true)
        Q.kv(c, sum, "إجمالي الوقت", Q.fmt(c, "%.1f", totalMin) + " دقيقة", bold = true)
        Q.kv(c, sum, "متوسط الجلسة", if (all.isEmpty()) "—" else Q.fmt(c, "%.0f", all.sumOf { Q.num(it.optString("seconds")) } / 60.0 / all.size) + " دقيقة")
        Q.note(c, sum, "الشاشة بتسجّل وقت التدريب والملاحظات. مفيش تحليل صوت ولا تقييم نطق آلي — التطبيق ممنوع فيه تحليل صوت.")

        if (all.isNotEmpty()) {
            val l = Q.section(c, col, "السجل", "الأحدث الأول", "▤")
            all.sortedByDescending { it.optString("date") }.take(20).forEach { o ->
                B4.hr(c, l, 4, 4)
                val h = B4.hrow(c)
                h.addView(B4.text(c, o.optString("zone"), 13f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
                h.addView(B4.text(c, (Q.num(o.optString("seconds")) / 60.0).let { Q.fmt(c, "%.1f", it) } + " د · " + o.optString("date"),
                    10.5f, B4.muted(c, B4.Pal.NEW)))
                l.addView(h)
                if (o.optString("note").isNotBlank()) l.addView(B4.text(c, o.optString("note"), 11f, B4.muted(c, B4.Pal.NEW)))
                h.setOnLongClickListener {
                    Q.confirm(requireContext(), "تحذف الجلسة؟") { st.remove(o.optString("id")); reload() }; true
                }
            }
        }
        B4.footer(c, col, "مرآة للتدريب — مفيش تسجيل ولا تحليل صوت")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, c0) = B4.screen(c, "مرآة المخارج", "كاميرا أمامية للتدريب")
        col = c0; reload(); return sv
    }
}
