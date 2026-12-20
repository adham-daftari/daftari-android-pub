package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject

/**
 * ITM-0243 — لكل مادة حالة: مسودة · قيد المراجعة · معتمدة، مع اسم المراجع وتاريخه
 * وملاحظاته وسجل تغييرات.
 *
 * اللي كان: `CoverageScreen` فيه حالة لكل **ملف** مادة (معتمدة/قيد المراجعة).
 * اللي هنا: سجل لكل مادة: الحالة الحالية، مين راجعها وإمتى وبإيه ملاحظة،
 * وكل تغيير بيتسجل في سجل ما بيتمسحش. «معتمدة» بلا اسم مراجع مش معتمدة.
 */
object SysBStatus {

    const val STORE = "s243"

    val STATES: List<String> = listOf("مسودة", "قيد المراجعة", "معتمدة")

    fun list(c: Context): MutableList<JSONObject> = S.store(c, STORE).list()

    fun add(c: Context, name: String): JSONObject {
        val o = JSONObject()
        o.put("name", name)
        o.put("state", STATES[0])
        o.put("reviewer", "")
        o.put("at", System.currentTimeMillis())
        o.put("notes", "")
        o.put("log", JSONArray())
        return S.store(c, STORE).add(o)
    }

    fun setState(c: Context, id: String, state: String, reviewer: String, note: String) {
        S.store(c, STORE).update(id) { o ->
            val from = o.optString("state", "")
            val now = System.currentTimeMillis()
            o.put("state", state)
            o.put("reviewer", reviewer)
            o.put("at", now)
            o.put("notes", note)
            val log = o.optJSONArray("log") ?: JSONArray()
            val e = JSONObject()
            e.put("at", now)
            e.put("from", from)
            e.put("to", state)
            e.put("by", reviewer)
            e.put("note", note)
            log.put(e)
            o.put("log", log)
        }
    }

    fun remove(c: Context, id: String) { S.store(c, STORE).remove(id) }

    /** معتمدة بلا مراجع = مش معتمدة فعلًا. */
    fun reallyApproved(o: JSONObject): Boolean =
        o.optString("state", "") == "معتمدة" && o.optString("reviewer", "").isNotBlank()

    fun counts(c: Context): JSONObject {
        val all = list(c)
        val out = JSONObject()
        for (s in STATES) {
            var n = 0
            for (o in all) if (o.optString("state", "") == s) n++
            out.put(s, n)
        }
        var real = 0
        for (o in all) if (reallyApproved(o)) real++
        out.put("approvedReal", real)
        out.put("total", all.size)
        return out
    }
}

class Itm243 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = SysBStatus.list(c)
        val n = SysBStatus.counts(c)

        SB.banner(
            c, col,
            if (all.isEmpty()) "مفيش مادة مسجّلة. ضيف مادة عشان تبدأ تتابع حالتها."
            else "معتمدة فعلًا (باسم مراجع): " + SB.n(c, n.optInt("approvedReal", 0).toLong()) + " من " + SB.n(c, all.size.toLong()),
            if (all.isEmpty()) B4.muted(c, B4.Pal.NEW) else B4.ok(c)
        )

        val s = S.section(c, col, "إضافة مادة", "بتبدأ «مسودة»", "＋")
        SB.action(c, s, "مادة جديدة", true) {
            S.ask(c, "مادة جديدة", listOf("اسم المادة" to "")) { v ->
                if (v.isNotEmpty() && v[0].isNotBlank()) { SysBStatus.add(c, v[0]); reload() }
            }
        }
        val st = S.section(c, col, "الحالات", "عدد كل حالة", "▤")
        SysBStatus.STATES.forEach { name ->
            SB.kv(c, st, name, SB.n(c, n.optInt(name, 0).toLong()))
        }

        all.forEach { o ->
            val card = S.section(c, col, o.optString("name", "مادة"), o.optString("state", ""), "◈")
            val state = o.optString("state", "")
            card.addView(B4.pill(c, state, state == "معتمدة" && SysBStatus.reallyApproved(o)))
            SB.kv(c, card, "المراجع", if (o.optString("reviewer", "").isBlank()) "مفيش" else o.optString("reviewer", ""))
            SB.kv(c, card, "التاريخ", SB.stamp(o.optLong("at", 0L)))
            SB.kv(c, card, "ملاحظات", if (o.optString("notes", "").isBlank()) "مفيش" else o.optString("notes", ""))
            if (state == "معتمدة" && !SysBStatus.reallyApproved(o)) {
                card.addView(B4.text(c, "«معتمدة» بلا اسم مراجع مش اعتماد.", 11f, B4.bad(c)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
            }
            val log = o.optJSONArray("log")
            if (log != null && log.length() > 0) {
                val h = S.section(c, col, "سجل التغييرات — " + o.optString("name", ""), SB.n(c, log.length().toLong()) + " تغيير", "☰")
                for (i in log.length() - 1 downTo 0) {
                    val e = log.optJSONObject(i) ?: continue
                    h.addView(B4.text(c, SB.stamp(e.optLong("at", 0L)) + " · " + e.optString("from", "") + " ← " + e.optString("to", ""), 11.5f, B4.ink(c, B4.Pal.NEW), bold = true))
                    h.addView(B4.text(c, (if (e.optString("by", "").isBlank()) "بدون اسم" else e.optString("by", "")) + (if (e.optString("note", "").isBlank()) "" else " — " + e.optString("note", "")), 11f, B4.muted(c, B4.Pal.NEW)))
                }
            }
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
            acts.addView(B4.button(c, "تغيير الحالة", false) {
                S.ask(
                    c, "تغيير حالة: " + o.optString("name", ""),
                    listOf("الحالة (مسودة · قيد المراجعة · معتمدة)" to state, "اسم المراجع" to o.optString("reviewer", ""), "ملاحظات" to o.optString("notes", ""))
                ) { v ->
                    if (v.size < 3) return@ask
                    val target = v[0].trim()
                    if (!SysBStatus.STATES.contains(target)) {
                        S.info(c, "حالة غير معروفة", "اكتب واحدة من: " + SysBStatus.STATES.joinToString(" · "))
                    } else if (target == "معتمدة" && v[1].isBlank()) {
                        S.info(c, "محتاج مراجع", "«معتمدة» لازم يكون معاها اسم اللي راجعها.")
                    } else {
                        SysBStatus.setState(c, o.optString("id", ""), target, v[1].trim(), v[2].trim())
                        reload()
                    }
                }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            acts.addView(B4.button(c, "حذف", false) {
                S.confirm(c, "تحذف المادة وسجلها؟") { SysBStatus.remove(c, o.optString("id", "")); reload() }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            card.addView(acts)
        }

        val note = S.section(c, col, "ليه الحالة مش كلمة", "القاعدة", "⚑")
        S.note(c, note, "الحالة بلا مراجع وتاريخ وملاحظة = ادعاء. السجل بيثبت مين غيّر وإمتى، وبيتكمل ما بيتمسحش — عشان لو حاجة رجعت «مسودة» بعد ما كانت معتمدة، ده يبان.")
        B4.footer(c, col, "مسودة · مراجعة · اعتماد — بمين وإمتى")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حالة المواد", "مسودة · قيد المراجعة · معتمدة")
        col = c0; reload(); return sv
    }
}
