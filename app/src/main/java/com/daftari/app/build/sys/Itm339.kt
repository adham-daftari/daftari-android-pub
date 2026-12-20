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
 * ITM-0339 — تتبع نية وإخلاص: سؤال يومي خاص قصير عن النية قبل العمل.
 *
 * **بلا نقاط عامة ولا ترتيب بين الناس** — مفيش عدّاد إنجاز ولا مقارنة. السجل
 * بيخص صاحبه، وبيتحفظ على الجهاز بس.
 *
 * السؤال بيدور بترتيب ثابت من قايمة قصيرة (مش عشوائي عشان ما يتكررش في نفس
 * الأسبوع)، والجواب بيومه.
 */
object SysBIntention {

    const val STORE = "s339"

    val questions: List<String> = listOf(
        "نويت اليوم إيه؟ اكتب نيتك في سطر.",
        "قبل ما تبدأ، لمين بتعمله؟",
        "لو محدش شافك، هتعمله؟ ليه؟",
        "إيه أكتر حاجة بتفسد نيتك؟",
        "إيه اللي عملته النهاردة وانت مش متأكد من نيتك فيه؟",
        "لو النتيجة ما جاتش، هتكمل؟ ليه؟"
    )

    fun questionFor(d: LocalDate): String = questions[Math.floorMod(d.toEpochDay().toInt(), questions.size)]

    fun keyOf(d: LocalDate): String = d.toString()

    fun get(c: Context, d: String): JSONObject? =
        S.store(c, STORE).list().firstOrNull { it.optString("d", "") == d }

    fun save(c: Context, d: String, answer: String) {
        val list = S.store(c, STORE).list()
        var found = false
        for (i in list.indices) {
            if (list[i].optString("d", "") == d) {
                list[i].put("a", answer)
                list[i].put("at", System.currentTimeMillis())
                found = true
            }
        }
        if (!found) {
            val o = JSONObject()
            o.put("d", d)
            o.put("a", answer)
            o.put("q", questionFor(LocalDate.parse(d)))
            o.put("at", System.currentTimeMillis())
            list.add(o)
        }
        S.store(c, STORE).save(list)
    }

    fun days(c: Context): Int = S.store(c, STORE).list().count { it.optString("a", "").isNotBlank() }

    fun recent(c: Context, n: Int): List<JSONObject> =
        S.store(c, STORE).list().sortedByDescending { it.optString("d", "") }.take(n)
}

class Itm339 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""
    private var draft = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val today = LocalDate.now()
        val d = SysBIntention.keyOf(today)
        val existing = SysBIntention.get(c, d)
        if (existing != null && draft.isBlank()) draft = existing.optString("a", "")

        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        SB.banner(c, col, "سؤال النهاردة — خاص بيك، بلا نقاط ولا ترتيب", B4.blue(c, B4.Pal.NEW))

        val todayText = today.toString()
        val s = S.section(c, col, "سؤال اليوم", todayText, "◉")
        s.addView(B4.text(c, SysBIntention.questionFor(today), 14f, B4.ink(c, B4.Pal.NEW), bold = true))
        val ed = EditText(c).apply {
            hint = "اكتب نيتك…"
            setText(draft)
            textSize = 14f
            minLines = 2
            setPadding(B4.dp(c, 10), B4.dp(c, 10), B4.dp(c, 10), B4.dp(c, 10))
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 12)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        }
        s.addView(ed)
        SB.action(c, s, "احفظ نية اليوم", true) {
            draft = ed.text.toString().trim()
            if (draft.isBlank()) {
                note = "مفيش كلام — مش هيتحفظ فاضي"
            } else {
                SysBIntention.save(c, d, draft)
                note = "اتحفظت نية " + d
            }
            reload()
        }
        SB.kv(c, s, "أيام مكتوبة", SB.n(c, SysBIntention.days(c).toLong()))
        if (existing != null) SB.kv(c, s, "آخر حفظ", SB.stamp(existing.optLong("at", 0L)))

        val h = S.section(c, col, "آخر الأيام", "سؤالك وجوابك", "▤")
        val rec = SysBIntention.recent(c, 14)
        if (rec.isEmpty()) S.empty(c, h, "مفيش أيام محفوظة لسه.")
        rec.forEach { o ->
            B4.hr(c, h, 5, 4)
            h.addView(B4.text(c, o.optString("d", ""), 12f, B4.ink(c, B4.Pal.NEW), bold = true))
            val q = o.optString("q", "")
            if (q.isNotBlank()) h.addView(B4.text(c, q, 10.5f, B4.muted(c, B4.Pal.NEW)))
            h.addView(B4.text(c, o.optString("a", ""), 12f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 3), 0, 0) })
        }

        val r = S.section(c, col, "القاعدة", "ليه مفيش نقاط", "⚑")
        S.note(c, r, "النية عمل قلبي. أي عدّاد أو ترتيب بيحوّلها لمقارنة مع الناس، وده عكس الغرض. السجل بيخص صاحبه، وبيتحفظ على الجهاز، ومفيش مشاركة ولا ترتيب عام.")
        B4.footer(c, col, "سؤال يومي · جواب خاص · بلا نقاط")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "تتبع النية", "سؤال يومي خاص — بلا نقاط ولا ترتيب")
        col = c0; reload(); return sv
    }
}
