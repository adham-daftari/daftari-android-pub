package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date

/**
 * ITM-0079 — البرنامج اليومي (قلب التطبيق).
 *
 * اللي كان: `DayFragment` و`TasksFragment` منفصلين. اللي هنا: **يوم واحد** في خط
 * زمني واحد — المواقيت (محسوبة بالمحرك الحقيقي) + بنود البرنامج اللي بتضيفها،
 * مرتّبين بالساعة، والبند الجاي متحدد.
 *
 * المواقيت بتتاخد من `PrayerEngine.timesFor(prefs, today)` — نفس اللي شاشة المواقيت
 * بتعرضه، مش حساب موازي.
 */
object SysBProgram {

    const val STORE = "s79"

    fun items(c: Context): MutableList<JSONObject> {
        val today = LocalDate.now().toString()
        val out = ArrayList<JSONObject>()
        for (o in S.store(c, STORE).list()) if (o.optString("d", "") == today) out.add(o)
        return out
    }

    fun add(c: Context, title: String, at: String) {
        val o = JSONObject()
        o.put("title", title)
        o.put("at", at)
        o.put("d", LocalDate.now().toString())
        o.put("done", false)
        S.store(c, STORE).add(o)
    }

    fun toggle(c: Context, id: String) {
        S.store(c, STORE).update(id) { o -> o.put("done", !o.optBoolean("done", false)) }
    }

    fun remove(c: Context, id: String) { S.store(c, STORE).remove(id) }

    /** المواقيت النهاردة: (الاسم، "HH:mm"، بالدقايق من نص الليل). */
    fun prayers(c: Context): List<Triple<String, String, Int>> {
        val out = ArrayList<Triple<String, String, Int>>()
        try {
            val t = com.daftari.app.prayer.PrayerEngine.timesFor(com.daftari.app.data.Prefs(c), LocalDate.now())
            for (n in com.daftari.app.prayer.PrayerEngine.PRAYERS) {
                val d: Date = t[n] ?: continue
                val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(d.time), ZoneId.systemDefault())
                val hhmm = String.format(java.util.Locale.US, "%02d:%02d", dt.hour, dt.minute)
                out.add(Triple(n, hhmm, dt.hour * 60 + dt.minute))
            }
        } catch (e: Throwable) { }
        return out
    }

    fun nowMinutes(): Int {
        val n = LocalDateTime.now()
        return n.hour * 60 + n.minute
    }
}

class Itm79 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val now = SysBProgram.nowMinutes()
        val prayers = SysBProgram.prayers(c)
        val items = SysBProgram.items(c)

        val next = prayers.firstOrNull { it.third > now }
        val line = if (next == null) "خلصت مواقيت اليوم" else "الجاي: " + next.first + " " + next.second
        SB.banner(c, col, line, B4.blue(c, B4.Pal.NEW))

        val s = S.section(c, col, "الخط الزمني", "مواقيت + بنودك بالساعة", "▦")
        val rows = ArrayList<Triple<String, String, Int>>()
        for (p in prayers) rows.add(Triple(p.first, p.second, p.third))
        for (o in items) {
            val at = o.optString("at", "12:00")
            val parts = at.split(":")
            val mins = (parts[0].toIntOrNull() ?: 12) * 60 + (if (parts.size > 1) parts[1].toIntOrNull() ?: 0 else 0)
            rows.add(Triple(o.optString("title", ""), at, mins))
        }
        rows.sortBy { it.third }
        if (rows.isEmpty()) S.empty(c, s, "مفيش بنود ولا مواقيت محسوبة.")
        for (r in rows) {
            B4.hr(c, s, 4, 4)
            val row = B4.hrow(c)
            val isNext = next != null && r.first == next.first
            row.addView(B4.text(c, r.second, 12.5f, if (r.third <= now) B4.muted(c, B4.Pal.NEW) else B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(B4.dp(c, 52), -2))
            row.addView(B4.text(c, r.first, 12.5f, if (isNext) B4.gold(c) else B4.ink(c, B4.Pal.NEW), bold = isNext), LinearLayout.LayoutParams(0, -2, 1f))
            if (isNext) row.addView(B4.pill(c, "الجاي", true))
            if (r.third <= now) row.addView(B4.pill(c, "فات", false))
            s.addView(row)
        }
        S.note(c, s, "المواقيت محسوبة بمحرك المواقيت بنفس إعدادات الشاشة، والبنود من دفترك. الترتيب بالساعة مش بالإضافة.")

        val add = S.section(c, col, "بند جديد", "النهاردة بس", "＋")
        SB.action(c, add, "أضف بند", true) {
            S.ask(c, "بند في البرنامج", listOf("البند" to "", "الساعة (HH:mm)" to "09:00")) { v ->
                if (v.isNotEmpty() && v[0].isNotBlank()) {
                    SysBProgram.add(c, v[0], if (v.size > 1 && v[1].isNotBlank()) v[1] else "09:00")
                    reload()
                }
            }
        }
        val done = items.count { it.optBoolean("done", false) }
        val sub = SB.n(c, done.toLong()) + " خلصوا من " + SB.n(c, items.size.toLong())
        SB.kv(c, add, "بنودك النهاردة", sub, if (items.isNotEmpty() && done == items.size) B4.ok(c) else B4.gold(c))
        items.forEach { o ->
            val isDone = o.optBoolean("done", false)
            B4.row(c, add, o.optString("title", ""), o.optString("at", ""), B4.toggle(c, isDone))
            add.getChildAt(add.childCount - 1).setOnClickListener {
                SysBProgram.toggle(c, o.optString("id", "")); reload()
            }
        }
        B4.footer(c, col, "يوم واحد · خط زمني واحد")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "البرنامج اليومي", "المواقيت وبنودك في خط واحد")
        col = c0; reload(); return sv
    }
}
