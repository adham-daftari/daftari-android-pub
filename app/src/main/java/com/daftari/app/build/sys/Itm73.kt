package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0073 — التعلّم والاختبارات كمنظومة.
 *
 * اللي كان: `QuizScreen` و`CardsScreen` شاشتين متفرقتين. اللي هنا: **مسار تعلّم**
 * — موضوع ← دروس ← تقدّم، وبعدها اختبار على الدروس اللي خلصت.
 *
 * **المحتوى مش من عندي:** الدرس بيتضاف بمعرّف مصدره. أي درس من غير مصدر بيتعلّم
 * `TODO(مصدر)` وبيتحسب «غير جاهز للاختبار» — الفراغ أهون من الاختراع.
 */
object SysBLearn {

    const val STORE = "s73"

    /** مواضيع المسار — أسماء أقسام، مش أحكام. */
    val topics: List<String> = listOf("الطهارة", "الصلاة", "الزكاة", "الصيام", "الحج", "الأخلاق", "السيرة", "التجويد")

    fun lessons(c: Context): MutableList<JSONObject> = S.store(c, STORE).list()

    fun add(c: Context, topic: String, title: String, source: String) {
        val o = JSONObject()
        o.put("topic", topic)
        o.put("title", title)
        o.put("source", source)
        o.put("done", false)
        o.put("at", System.currentTimeMillis())
        S.store(c, STORE).add(o)
    }

    fun toggle(c: Context, id: String) {
        S.store(c, STORE).update(id) { o -> o.put("done", !o.optBoolean("done", false)) }
    }

    fun remove(c: Context, id: String) { S.store(c, STORE).remove(id) }

    fun hasSource(o: JSONObject): Boolean = o.optString("source", "").isNotBlank()

    /** (خلصت، المجموع) للموضوع. */
    fun progress(c: Context, topic: String): IntArray {
        var done = 0
        var total = 0
        for (o in lessons(c)) if (o.optString("topic", "") == topic) { total++; if (o.optBoolean("done", false)) done++ }
        return intArrayOf(done, total)
    }
}

class Itm73 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = SysBLearn.lessons(c)
        val done = all.count { it.optBoolean("done", false) }
        val noSource = all.count { !SysBLearn.hasSource(it) }

        val line = SB.n(c, done.toLong()) + " درس خلص من " + SB.n(c, all.size.toLong()) + " · " + SB.n(c, noSource.toLong()) + " بلا مصدر"
        SB.banner(c, col, line, if (noSource > 0) B4.gold(c) else B4.ok(c))

        val s = S.section(c, col, "المسار", "كل موضوع وتقدّمه", "▦")
        SysBLearn.topics.forEach { t ->
            val p = SysBLearn.progress(c, t)
            B4.hr(c, s, 4, 3)
            val row = B4.hrow(c)
            row.addView(B4.text(c, t, 12.5f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            val frac = if (p[1] == 0) "—" else SB.n(c, p[0].toLong()) + "/" + SB.n(c, p[1].toLong())
            row.addView(B4.text(c, frac, 11.5f, B4.muted(c, B4.Pal.NEW)))
            s.addView(row)
            if (p[1] > 0) s.addView(B4.bar(c, p[0].toFloat() / p[1].toFloat(), 5))
        }

        val add = S.section(c, col, "درس جديد", "المصدر إلزامي", "＋")
        SB.action(c, add, "أضف درس", true) {
            S.ask(c, "درس", listOf("الموضوع" to SysBLearn.topics[0], "عنوان الدرس" to "", "المصدر (كتاب:صفحة / رابط)" to "")) { v ->
                if (v.size >= 2 && v[1].isNotBlank()) {
                    SysBLearn.add(c, v[0], v[1], if (v.size > 2) v[2] else "")
                    reload()
                }
            }
        }

        val list = S.section(c, col, "الدروس", "الحالة والمصدر", "▤")
        if (all.isEmpty()) S.empty(c, list, "مفيش دروس. ضيف أول درس.")
        all.forEach { o ->
            val isDone = o.optBoolean("done", false)
            val src = o.optString("source", "")
            B4.hr(c, list, 5, 4)
            val row = B4.hrow(c)
            row.addView(B4.text(c, o.optString("title", ""), 12.5f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.pill(c, if (isDone) "خلص" else "مفتوح", isDone))
            list.addView(row)
            list.addView(B4.text(c, o.optString("topic", "") + " · " + (if (src.isBlank()) "بلا مصدر" else src), 10.5f, if (src.isBlank()) B4.bad(c) else B4.muted(c, B4.Pal.NEW)))
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) } }
            acts.addView(B4.button(c, if (isDone) "رجّعه مفتوح" else "خلّصته", false) {
                SysBLearn.toggle(c, o.optString("id", "")); reload()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            acts.addView(B4.button(c, "حذف", false) {
                SysBLearn.remove(c, o.optString("id", "")); reload()
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            list.addView(acts)
        }

        val t = S.section(c, col, "الاختبار", "على الدروس اللي خلصت وبمصدر", "◉")
        val ready = all.filter { it.optBoolean("done", false) && SysBLearn.hasSource(it) }
        SB.kv(c, t, "دروس جاهزة للاختبار", SB.n(c, ready.size.toLong()), if (ready.isEmpty()) B4.muted(c, B4.Pal.NEW) else B4.ok(c))
        if (ready.isNotEmpty()) {
            val q = ready[(Math.random() * ready.size).toInt()]
            SB.action(c, t, "اسألني سؤال", false) {
                S.info(c, "اختبار", "اشرح: " + q.optString("title", "") + "\n\nالمصدر: " + q.optString("source", "") + "\n\n(الاختبار ذاتي: انت اللي تحكم.)")
            }
        } else {
            S.note(c, t, "مفيش درس جاهز — أي درس بلا مصدر ما بيدخلش الاختبار.")
        }
        B4.footer(c, col, "مسار ← دروس ← تقدّم ← اختبار")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "التعلّم والاختبارات", "مسار بدروس وتقدّم واختبار")
        col = c0; reload(); return sv
    }
}
