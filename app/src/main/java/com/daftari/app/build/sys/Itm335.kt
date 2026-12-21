package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.time.LocalDate

/**
 * ITM-0335 — شاشة الخلوة: تدوين ١٠ دقايق يوميًا بسؤال ثابت، ومراجعة شهرية.
 *
 * اللي كان: `KanzScreen` فيه مؤقّت ٦٠٠ ثانية وبيع سجّل الجلسة لوحده، والنصف
 * التاني («ومراجعة شهرية») مش موجود — صفر ذكر لكلمة «شهر» في الملف.
 *
 * اللي هنا: السؤالين الثابتين (ماذا شكرت اليوم؟ · ماذا أصلح غدًا؟) بيتحفظوا لكل
 * يوم، والمراجعة الشهرية بتتحسب من **داتا الخلوة الحقيقية** — مفاتيح
 * `kanz_sec_<تاريخ>_<قسم>` اللي KanzScreen بيكتبها في نفس مخزن الأدوات.
 */
object SysBSolitude {

    const val STORE = "s335"
    const val Q1 = "ماذا شكرت اليوم؟"
    const val Q2 = "ماذا أصلح غدًا؟"

    fun get(c: Context, d: String): JSONObject? =
        S.store(c, STORE).list().firstOrNull { it.optString("d", "") == d }

    fun save(c: Context, d: String, thanks: String, fix: String) {
        val list = S.store(c, STORE).list()
        var found = false
        for (i in list.indices) {
            if (list[i].optString("d", "") == d) {
                list[i].put("thanks", thanks)
                list[i].put("fix", fix)
                list[i].put("at", System.currentTimeMillis())
                found = true
            }
        }
        if (!found) {
            val o = JSONObject()
            o.put("d", d)
            o.put("thanks", thanks)
            o.put("fix", fix)
            o.put("at", System.currentTimeMillis())
            list.add(o)
        }
        S.store(c, STORE).save(list)
    }

    /** جلسات الخلوة من مخزن KanzScreen: مفتاح «kanz_sec_<التاريخ>_<القسم>». */
    fun sessionsByDate(c: Context): Map<String, Int> {
        val out = HashMap<String, Int>()
        try {
            val all = com.daftari.app.tools.T.sp(c).all
            for ((k, _) in all) {
                if (!k.startsWith("kanz_sec_")) continue
                val parts = k.split("_")
                if (parts.size < 4) continue
                val d = parts[2]
                if (d.length != 10) continue
                out.put(d, (out[d] ?: 0) + 1)
            }
        } catch (e: Throwable) { }
        return out
    }

    /** (أيام مكتوبة، أيام فيها جلسة، إجمالي الجلسات، أطول تتابع) للشهر الحالي. */
    fun month(c: Context, year: Int, month: Int): IntArray {
        val sessions = sessionsByDate(c)
        var written = 0
        var withSession = 0
        var total = 0
        var streak = 0
        var best = 0
        val days = LocalDate.of(year, month, 1).lengthOfMonth()
        for (d in 1..days) {
            val date = LocalDate.of(year, month, d).toString()
            val hasEntry = get(c, date) != null
            val s = sessions[date] ?: 0
            if (hasEntry) written++
            if (s > 0) withSession++
            total += s
            if (hasEntry || s > 0) { streak++; if (streak > best) best = streak } else streak = 0
        }
        return intArrayOf(written, withSession, total, best)
    }
}

class Itm335 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""
    private var thanks = ""
    private var fix = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val today = LocalDate.now()
        val d = today.toString()
        val existing = SysBSolitude.get(c, d)
        if (existing != null) {
            if (thanks.isBlank()) thanks = existing.optString("thanks", "")
            if (fix.isBlank()) fix = existing.optString("fix", "")
        }

        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val m = SysBSolitude.month(c, today.year, today.monthValue)
        val line = "الشهر ده: " + SB.n(c, m[0].toLong()) + " يوم مكتوب · " + SB.n(c, m[2].toLong()) + " جلسة"
        SB.banner(c, col, line, B4.blue(c, B4.Pal.NEW))

        val s = S.section(c, col, "تدوين اليوم", d + " · 10 دقايق", "◉")
        s.addView(B4.text(c, SysBSolitude.Q1, 13f, B4.ink(c, B4.Pal.NEW), bold = true))
        val e1 = EditText(c).apply {
            hint = "اكتب اللي شاكر عليه النهارده"; setText(thanks); textSize = 13f; minLines = 2
            setPadding(B4.dp(c, 10), B4.dp(c, 10), B4.dp(c, 10), B4.dp(c, 10))
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 12)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) }
        }
        s.addView(e1)
        s.addView(B4.text(c, SysBSolitude.Q2, 13f, B4.ink(c, B4.Pal.NEW), bold = true).apply { setPadding(0, B4.dp(c, 10), 0, 0) })
        val e2 = EditText(c).apply {
            hint = "اكتب اللي عايز تصلّحه"; setText(fix); textSize = 13f; minLines = 2
            setPadding(B4.dp(c, 10), B4.dp(c, 10), B4.dp(c, 10), B4.dp(c, 10))
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 12)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) }
        }
        s.addView(e2)
        SB.action(c, s, "احفظ تدوين اليوم", true) {
            thanks = e1.text.toString().trim()
            fix = e2.text.toString().trim()
            if (thanks.isBlank() && fix.isBlank()) note = "مفيش كلام — مش هيتحفظ فاضي"
            else {
                SysBSolitude.save(c, d, thanks, fix)
                note = "اتحفظ تدوين " + d
            }
            reload()
        }
        S.note(c, s, "المؤقّت 600 ثانية وتسجيل الجلسة موجودين في شاشة الخلوة (KanzScreen) — الشاشة دي بتضيف السؤالين والمراجعة الشهرية على نفس المخزن.")

        val revSub = today.year.toString() + " · شهر " + SB.n(c, today.monthValue.toLong())
        val rev = S.section(c, col, "المراجعة الشهرية", revSub, "▦")
        SB.kv(c, rev, "أيام مكتوبة", SB.n(c, m[0].toLong()) + " من " + SB.n(c, today.lengthOfMonth().toLong()), B4.gold(c))
        SB.kv(c, rev, "أيام فيها جلسة خلوة", SB.n(c, m[1].toLong()))
        SB.kv(c, rev, "إجمالي الجلسات", SB.n(c, m[2].toLong()))
        SB.kv(c, rev, "أطول تتابع", SB.n(c, m[3].toLong()) + " يوم")
        S.note(c, rev, "جلسات الخلوة مقروءة من مفاتيح `kanz_sec_<التاريخ>_<القسم>` اللي شاشة الخلوة بتكتبها — مش عدّاد منفصل.")

        val h = S.section(c, col, "آخر الأيام", "تدوينك", "▤")
        val list = S.store(c, SysBSolitude.STORE).list().sortedByDescending { it.optString("d", "") }.take(10)
        if (list.isEmpty()) S.empty(c, h, "مفيش تدوين لسه.")
        list.forEach { o ->
            B4.hr(c, h, 5, 4)
            h.addView(B4.text(c, o.optString("d", ""), 12f, B4.ink(c, B4.Pal.NEW), bold = true))
            if (o.optString("thanks", "").isNotBlank()) h.addView(B4.text(c, "شكرت: " + o.optString("thanks", ""), 11.5f, B4.muted(c, B4.Pal.NEW)))
            if (o.optString("fix", "").isNotBlank()) h.addView(B4.text(c, "أصلح: " + o.optString("fix", ""), 11.5f, B4.muted(c, B4.Pal.NEW)))
        }
        B4.footer(c, col, "تدوين يومي + مراجعة شهرية من داتا حقيقية")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الخلوة", "تدوين 10 دقايق + مراجعة شهرية")
        col = c0; reload(); return sv
    }
}
