package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * ITM-0395 — سلاسل الأيام الرحيمة.
 *
 * السلسلة بتتحمّل **أيام سماح** بيحددها المستخدم: لو غاب في حدود المسموح، السلسلة ما بتتكسرش.
 * **مفيش رسائل تأنيب** في الشاشة: كل النصوص تشجيع وشكر، واللي فات مش بيتمسح.
 * الحساب محلي بالكامل من تواريخ محفوظة على الجهاز.
 */
class Sys395 : Fragment() {
    private lateinit var col: LinearLayout

    private fun daysOf(o: JSONObject): MutableSet<String> {
        val set = HashSet<String>()
        try {
            val a = JSONArray(o.optString("days", "[]"))
            for (i in 0 until a.length()) set.add(a.optString(i))
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        return set
    }

    private fun saveDays(id: String, set: Set<String>) {
        val a = JSONArray()
        for (d in set) a.put(d)
        S.store(requireContext(), "s395").update(id) { it.put("days", a.toString()) }
    }

    /** طول السلسلة الحالية: النهارده مش غياب لو لسه ما اتسجّلش، والغياب المسموح ما بيكسرش. */
    private fun current(set: Set<String>, grace: Int): Int {
        var len = 0
        var miss = 0
        var d = LocalDate.now()
        for (i in 0..3650) {
            if (set.contains(d.toString())) {
                len++
                miss = 0
            } else if (i > 0) {
                miss++
                if (miss > grace) break
            }
            d = d.minusDays(1)
        }
        return len
    }

    /** أطول سلسلة في السجل — بنفس السماح. */
    private fun longest(set: Set<String>, grace: Int): Int {
        if (set.isEmpty()) return 0
        val ds = ArrayList<LocalDate>()
        for (s in set) try { ds.add(LocalDate.parse(s)) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        ds.sort()
        if (ds.isEmpty()) return 0
        var best = 1
        var run = 1
        for (i in 1 until ds.size) {
            val gap = java.time.temporal.ChronoUnit.DAYS.between(ds[i - 1], ds[i]).toLong()
            if (gap <= grace + 1L) run++ else run = 1
            if (run > best) best = run
        }
        return best
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val all = S.store(c, "s395").list()
        val s = S.section(c, col, "سلاسل الأيام الرحيمة", "سماح بيحدده المستخدم · بلا تأنيب", "◈")
        S.kv(c, s, "عدد سلاسلك", S2.n(all.size), bold = true)
        S.note(c, s, "السلسلة ما بتتكسرش لو غبت في حدود أيام السماح اللي انت كتبتها. الشاشة ما بتلومش حد — بتشكر وتكمّل.")

        if (all.isEmpty()) {
            val e = B4.card(c, col)
            B4.cardHead(c, e, "ابدأ سلسلة", "اسم + أيام سماح", "◇")
            S.empty(c, e, "مفيش سلاسل بعد")
        }

        for (o in all) {
            val id = o.optString("id")
            val name = o.optString("name")
            val grace = o.optInt("grace", 1)
            val set = daysOf(o)
            val card = B4.card(c, col)
            B4.cardHead(c, card, name, "سماح " + S2.n(grace) + " يوم", "◆")
            S.kv(c, card, "السلسلة الحالية", S2.n(current(set, grace)) + " يوم", bold = true, color = B4.emeraldInk(c))
            S.kv(c, card, "أطول سلسلة", S2.n(longest(set, grace)) + " يوم", bold = true)
            S.kv(c, card, "إجمالي الأيام المسجّلة", S2.n(set.size) + " يوم")
            val today = LocalDate.now().toString()
            val done = set.contains(today)
            card.addView(B4.button(c, if (done) "مسجّل النهارده ✓" else "سجّل النهارده") {
                val now = daysOf(o)
                if (now.contains(today)) now.remove(today) else now.add(today)
                saveDays(id, now)
                reload()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
            val row = B4.hrow(c)
            row.addView(B4.button(c, "أيام السماح", filled = false) {
                S.ask(requireContext(), "أيام السماح", listOf("عدد الأيام" to grace.toString()), setOf(0)) { v ->
                    S.store(requireContext(), "s395").update(id) { it.put("grace", S.num(v[0]).toInt()) }
                    reload()
                }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.button(c, "مسح السلسلة", filled = false) {
                S.store(requireContext(), "s395").remove(id); reload()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
            if (current(set, grace) >= 3) S.note(c, card, "شكرًا إنك كمّلت — " + S2.n(current(set, grace)) + " يوم على نفس الطريق.")
        }

        col.addView(B4.button(c, "سلسلة جديدة") {
            S.ask(requireContext(), "سلسلة جديدة", listOf("الاسم" to "", "أيام السماح" to "1"), setOf(1)) { v ->
                if (v[0].isNotBlank()) {
                    val o = JSONObject()
                    o.put("name", v[0])
                    o.put("grace", S.num(v[1]).toInt())
                    o.put("days", "[]")
                    S.store(requireContext(), "s395").add(o)
                    reload()
                }
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) })

        B4.footer(c, col, "حساب محلي · مفيش مقارنة بأحد ولا رسائل لوم")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "السلاسل الرحيمة", "ITM-0395 · سماح بلا تأنيب")
        col = c0
        reload()
        return sv
    }
}
