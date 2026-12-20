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
 * ITM-0490 — مستويات تدريجية، وإحصاء للمواضع الضعيفة يعاد عرضها بالتكرار المتباعد (SM-2).
 *
 * اللي كان: `HifzFragment` بيسجّل الأخطاء بس. اللي هنا: كل موضع (سورة:آية) ليه
 * **مستوى** (٠..٤) و**جدولة SM-2** بنفس المعادلة اللي في ITM-0387. المواضع
 * الضعيفة = اللي معامل سهولتها نزل أو أخفقت — وبتتعرض تاني في موعدها.
 */
object SysBHifz {

    const val STORE = "s490"

    val levelNames: List<String> = listOf("جديد", "ثابت مرة", "ثابت مرتين", "قوي", "متقن")

    fun all(c: Context): MutableList<JSONObject> = S.store(c, STORE).list()

    fun add(c: Context, sura: String, aya: Int) {
        val o = JSONObject()
        o.put("sura", sura)
        o.put("aya", aya)
        o.put("level", 0)
        o.put("ease", 2.5)
        o.put("interval", 0)
        o.put("reps", 0)
        o.put("lapses", 0)
        o.put("due", 0L)
        S.store(c, STORE).add(o)
    }

    /** مراجعة موضع: نفس SM-2 بالحرف. q من ٠ لـ٥. */
    fun review(c: Context, id: String, q: Int) {
        val now = System.currentTimeMillis()
        S.store(c, STORE).update(id) { o ->
            val card = SysBSm2.Card(
                id,
                o.optString("sura", ""),
                o.optInt("aya", 0).toString(),
                o.optDouble("ease", 2.5),
                o.optInt("interval", 0),
                o.optInt("reps", 0),
                o.optLong("due", 0L),
                o.optInt("lapses", 0)
            )
            SysBSm2.review(card, q, now)
            o.put("ease", card.ease)
            o.put("interval", card.interval)
            o.put("reps", card.reps)
            o.put("lapses", card.lapses)
            o.put("due", card.due)
            var level = o.optInt("level", 0)
            if (q < 3) level = (level - 1).coerceAtLeast(0) else if (q >= 4) level = (level + 1).coerceAtMost(4)
            o.put("level", level)
        }
    }

    fun remove(c: Context, id: String) { S.store(c, STORE).remove(id) }

    /** (مستحق الآن، ضعيف، متقن) */
    fun counts(c: Context): IntArray {
        val now = System.currentTimeMillis()
        var due = 0
        var weak = 0
        var strong = 0
        for (o in all(c)) {
            if (o.optLong("due", 0L) <= now) due++
            if (o.optDouble("ease", 2.5) < 2.1 || o.optInt("lapses", 0) > 0) weak++
            if (o.optInt("level", 0) >= 3) strong++
        }
        return intArrayOf(due, weak, strong)
    }
}

class Itm490 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = SysBHifz.all(c)
        val n = SysBHifz.counts(c)
        val now = System.currentTimeMillis()

        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val line = "مستحق: " + SB.n(c, n[0].toLong()) + " · ضعيف: " + SB.n(c, n[1].toLong()) + " · متقن: " + SB.n(c, n[2].toLong())
        SB.banner(c, col, line, if (n[1] == 0) B4.ok(c) else B4.gold(c))

        val s = S.section(c, col, "إضافة موضع", "سورة:آية", "＋")
        SB.action(c, s, "أضف موضع", true) {
            S.ask(c, "موضع", listOf("السورة" to "", "رقم الآية" to ""), setOf(1)) { v ->
                if (v.size >= 2 && v[0].isNotBlank()) {
                    SysBHifz.add(c, v[0], S.num(v[1]).toInt())
                    reload()
                }
            }
        }

        val weak = all.filter { it.optDouble("ease", 2.5) < 2.1 || it.optInt("lapses", 0) > 0 }
        val w = S.section(c, col, "المواضع الضعيفة", "الأقل سهولة الأول", "⚠")
        if (weak.isEmpty()) S.empty(c, w, "مفيش مواضع ضعيفة — كلها سهولتها فوق 2.1.")
        weak.sortedBy { it.optDouble("ease", 2.5) }.take(10).forEach { o ->
            val sura = o.optString("sura", "")
            val aya = SB.n(c, o.optInt("aya", 0).toLong())
            SB.kv(c, w, sura + " : " + aya, "EF " + SB.f(c, "%.2f", o.optDouble("ease", 2.5)) + " · إخفاق " + SB.n(c, o.optInt("lapses", 0).toLong()), B4.bad(c))
        }

        val d = S.section(c, col, "المستحق الآن", "راجعه بـSM-2", "◉")
        val due = all.filter { it.optLong("due", 0L) <= now }
        if (due.isEmpty()) S.empty(c, d, "مفيش موضع مستحق دلوقتي.")
        due.take(8).forEach { o ->
            B4.hr(c, d, 6, 4)
            d.addView(B4.text(c, o.optString("sura", "") + " : " + SB.n(c, o.optInt("aya", 0).toLong()), 13f, B4.ink(c, B4.Pal.NEW), bold = true))
            SB.kv(c, d, "المستوى", SysBHifz.levelNames[o.optInt("level", 0).coerceIn(0, 4)])
            val row = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) } }
            listOf("أعد" to 2, "صعب" to 3, "جيد" to 4, "متقن" to 5).forEach { pair ->
                row.addView(B4.button(c, pair.first, false) {
                    SysBHifz.review(c, o.optString("id", ""), pair.second)
                    note = "اتسجلت مراجعة: " + o.optString("sura", "")
                    reload()
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
            }
            d.addView(row)
        }

        val l = S.section(c, col, "الكل", "المستوى والجدولة", "▤")
        if (all.isEmpty()) S.empty(c, l, "مفيش مواضع.")
        all.forEach { o ->
            val lvl = SysBHifz.levelNames[o.optInt("level", 0).coerceIn(0, 4)]
            val isDue = o.optLong("due", 0L) <= now
            SB.kv(c, l, o.optString("sura", "") + " : " + SB.n(c, o.optInt("aya", 0).toLong()), lvl + " · " + (if (isDue) "مستحق" else "بعد " + SB.n(c, ((o.optLong("due", 0L) - now) / 86400000L).toLong()) + " يوم"), if (isDue) B4.gold(c) else B4.muted(c, B4.Pal.NEW))  // counts-ok: مستوى ثم حالة — الرقم لوحده والكلمة في النص اللي بعده
            SB.action(c, l, "حذف", false) { SysBHifz.remove(c, o.optString("id", "")); reload() }
        }

        val r = S.section(c, col, "القاعدة", "نفس الخوارزمية", "⌘")
        S.note(c, r, "الجدولة بـSM-2 نفسها اللي في المراجعة المتباعدة (ITM-0387): نفس معامل السهولة ونفس الفواصل 1/6/×EF. المستوى بيتنزل مع الإعادة وبيطلع مع «جيد» و«متقن».")
        B4.footer(c, col, "مستويات + ضعيف + SM-2")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الحفظ: المستويات والضعيف", "مستويات تدريجية + إعادة بالتكرار المتباعد")
        col = c0; reload(); return sv
    }
}
