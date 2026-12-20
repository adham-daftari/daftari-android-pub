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
 * ITM-0387 — المراجعة المتباعدة: خوارزمية SM-2 **مكتوبة صراحة** وموثقة، مع جدولة
 * يومية وأعداد محددة للمراجعة.
 *
 * اللي كان: `SrsCardEntity` موجود وخوارزمية SM-2 في كود ميت. اللي هنا: التنفيذ
 * مكتوب بالمعادلة المنشورة، وكل خطوة بتظهر بعد المراجعة (الفاصل الجديد، معامل
 * السهولة، عدد التكرارات).
 *
 * المعادلة (SM-2):
 *   EF′ = EF + (0.1 − (5 − q) × (0.08 + (5 − q) × 0.02))   و  EF ≥ 1.3
 *   q < 3 → إعادة: التكرارات = ٠ · الفاصل = ١ يوم · EF − ٠٫٢
 *   q ≥ 3 → التكرار ١ → يوم · ٢ → ٦ أيام · بعد كده → الفاصل السابق × EF
 */
object SysBSm2 {

    const val STORE = "s387"
    const val MIN_EF = 1.3

    class Card(
        val id: String,
        val front: String,
        val back: String,
        var ease: Double,
        var interval: Int,
        var reps: Int,
        var due: Long,
        var lapses: Int
    )

    fun toJson(card: Card): JSONObject {
        val o = JSONObject()
        o.put("id", card.id)
        o.put("front", card.front)
        o.put("back", card.back)
        o.put("ease", card.ease)
        o.put("interval", card.interval)
        o.put("reps", card.reps)
        o.put("due", card.due)
        o.put("lapses", card.lapses)
        return o
    }

    fun fromJson(o: JSONObject): Card = Card(
        o.optString("id", ""),
        o.optString("front", ""),
        o.optString("back", ""),
        o.optDouble("ease", 2.5),
        o.optInt("interval", 0),
        o.optInt("reps", 0),
        o.optLong("due", 0L),
        o.optInt("lapses", 0)
    )

    /** مراجعة واحدة. q من ٠ لـ٥. */
    fun review(card: Card, q: Int, now: Long) {
        val quality = q.coerceIn(0, 5)
        if (quality < 3) {
            card.reps = 0
            card.interval = 1
            card.lapses = card.lapses + 1
            card.ease = (card.ease - 0.2).coerceAtLeast(MIN_EF)
        } else {
            card.reps = card.reps + 1
            val diff = (5 - quality).toDouble()
            card.ease = (card.ease + (0.1 - diff * (0.08 + diff * 0.02))).coerceAtLeast(MIN_EF)
            card.interval = when (card.reps) {
                1 -> 1
                2 -> 6
                else -> Math.round(card.interval * card.ease).toInt().coerceAtLeast(1)
            }
        }
        card.due = now + card.interval.toLong() * 86400000L
    }

    fun all(c: Context): MutableList<Card> {
        val out = ArrayList<Card>()
        for (o in S.store(c, STORE).list()) out.add(fromJson(o))
        return out
    }

    fun save(c: Context, card: Card) {
        val list = S.store(c, STORE).list()
        var found = false
        for (i in list.indices) if (list[i].optString("id", "") == card.id) { list[i] = toJson(card); found = true }
        if (!found) list.add(toJson(card))
        S.store(c, STORE).save(list)
    }

    fun add(c: Context, front: String, back: String): Card {
        val card = Card("c" + System.currentTimeMillis(), front, back, 2.5, 0, 0, 0L, 0)
        save(c, card)
        return card
    }
}

class Itm387 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val now = System.currentTimeMillis()
        val all = SysBSm2.all(c)
        val due = all.filter { it.due <= now }

        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val head = SB.n(c, due.size.toLong()) + " مستحق دلوقتي من " + SB.n(c, all.size.toLong())
        SB.banner(c, col, head, if (due.isEmpty()) B4.ok(c) else B4.blue(c, B4.Pal.NEW))

        val s = S.section(c, col, "بطاقة جديدة", "الوجه والظهر", "＋")
        SB.action(c, s, "أضف بطاقة", true) {
            S.ask(c, "بطاقة", listOf("الوجه (السؤال)" to "", "الظهر (الجواب)" to "")) { v ->
                if (v.size >= 2 && v[0].isNotBlank()) {
                    SysBSm2.add(c, v[0], v[1])
                    note = "اتضافت بطاقة — مستحقة الآن"
                    reload()
                }
            }
        }

        val q = S.section(c, col, "المراجعة", "أربع أزرار = أربع قيم لـq", "◉")
        val card = due.firstOrNull()
        if (card == null) {
            S.empty(c, q, if (all.isEmpty()) "مفيش بطاقات. ضيف واحدة." else "مفيش بطاقة مستحقة دلوقتي.")
        } else {
            q.addView(B4.text(c, card.front, 15f, B4.ink(c, B4.Pal.NEW), bold = true))
            q.addView(B4.text(c, card.back, 12.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
            SB.kv(c, q, "الفاصل الحالي", SB.n(c, card.interval.toLong()) + " يوم")
            SB.kv(c, q, "معامل السهولة", SB.f(c, "%.2f", card.ease))
            SB.kv(c, q, "التكرارات", SB.n(c, card.reps.toLong()))
            SB.kv(c, q, "الإخفاقات", SB.n(c, card.lapses.toLong()))
            val row = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
            listOf("أعد" to 2, "صعب" to 3, "جيد" to 4, "سهل" to 5).forEach { pair ->
                row.addView(B4.button(c, pair.first, false) {
                    SysBSm2.review(card, pair.second, System.currentTimeMillis())
                    SysBSm2.save(c, card)
                    note = "q = " + SB.n(c, pair.second.toLong()) + " ← الفاصل " + SB.n(c, card.interval.toLong()) + " يوم · EF " + SB.f(c, "%.2f", card.ease)
                    reload()
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
            }
            q.addView(row)
        }

        val f = S.section(c, col, "المعادلة", "مكتوبة صراحة في الكود", "⌘")
        S.note(c, f, "EF′ = EF + (0.1 − (5 − q) × (0.08 + (5 − q) × 0.02))، وبحد أدنى 1.3.")
        S.note(c, f, "q < 3: التكرارات = 0 · الفاصل = 1 يوم · EF − 0.2. q ≥ 3: التكرار 1 → يوم · 2 → 6 أيام · بعد كده الفاصل × EF.")
        S.note(c, f, "تنفيذ SM-2 المنشورة، مش تعديل. الأرقام في الشاشة من نفس الدالة اللي الكود بيستخدمها.")

        val l = S.section(c, col, "البطاقات", "الحالة لكل واحدة", "▤")
        if (all.isEmpty()) S.empty(c, l, "مفيش بطاقات.")
        all.forEach { b ->
            val isDue = b.due <= now
            val left = if (isDue) "مستحقة" else "بعد " + SB.n(c, ((b.due - now) / 86400000L).toLong()) + " يوم"
            SB.kv(c, l, b.front, left, if (isDue) B4.gold(c) else B4.muted(c, B4.Pal.NEW))
        }
        B4.footer(c, col, "SM-2 صريحة · أعداد مستحقة بالتاريخ")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "المراجعة المتباعدة", "SM-2 مكتوبة صراحة · جدولة يومية")
        col = c0; reload(); return sv
    }
}
