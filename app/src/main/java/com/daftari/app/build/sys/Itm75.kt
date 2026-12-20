package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0075 — مسابقات ثقافية محلية من **بنك أسئلة ثابت**، ووضع تحدٍّ مع الأصدقاء
 * على **جهاز واحد**.
 *
 * اللي كان: `QuizGen.make` بيولّد أسئلة وقت التشغيل بـ`Random` من أسماء السور —
 * يعني السؤال مش ثابت، ومش موثّق، والاسم بيوعد أكتر من الكود.
 *
 * اللي هنا: الأسئلة من البنك الثابت ([SysBQBank]) — نفس الأسئلة كل مرة، كل واحد
 * بمصدره. التحدّي على جهاز واحد: لاعبين بالتبادل، والنتيجة محلية وبلا ترتيب عام.
 * الأسئلة بلا مصدر **ما بتدخلش** المسابقة.
 */
object SysBQuiz {

    class Turn(val player: Int, val q: SysBQBank.Q, val answered: Boolean)

    fun questions(c: Context, cat: String?): List<SysBQBank.Q> {
        val all = SysBQBank.usable(c)
        return if (cat == null) all else all.filter { it.cat == cat }
    }

    /** نتيجة بلا ترتيب عام: عدد لكل لاعب بس. */
    fun score(turns: List<Turn>, players: Int): List<Int> {
        val out = IntArray(players)
        for (t in turns) if (t.answered) out[t.player] = out[t.player] + 1
        return out.toList()
    }
}

class Itm75 : Fragment() {

    private lateinit var col: LinearLayout
    private var cat: String? = null
    private var idx = 0
    private var player = 0
    private var turns = ArrayList<SysBQuiz.Turn>()
    private var revealed = false

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val qs = SysBQuiz.questions(c, cat)
        val (ok, bad) = SysBQBank.counts(c)
        val line = "أسئلة صالحة: " + SB.n(c, ok.toLong()) + (if (bad > 0) " · مرفوضة (بلا مصدر): " + SB.n(c, bad.toLong()) else "")
        SB.banner(c, col, line, if (ok > 0) B4.ok(c) else B4.gold(c))

        val s = S.section(c, col, "التصنيف", "اختار", "◈")
        val cats = listOf("الكل") + SysBQBank.categories(c)
        val sel = if (cat == null) 0 else cats.indexOf(cat).coerceAtLeast(0)
        s.addView(S.seg(c, cats, sel) { i ->
            cat = if (i == 0) null else cats[i]
            idx = 0; turns = ArrayList(); player = 0; revealed = false
            reload()
        })

        val g = S.section(c, col, "التحدّي", "لاعبين على جهاز واحد", "⚔")
        if (qs.isEmpty()) {
            S.empty(c, g, "مفيش أسئلة صالحة في التصنيف ده", "البنك يُضاف مع تحديث قادم — والسؤال بلا مصدر ما بيدخلش")
            B4.footer(c, col, "")
            return
        }
        if (idx >= qs.size) {
            val sc = SysBQuiz.score(turns, 2)
            SB.banner(c, g, "خلصت · لاعب 1: " + SB.n(c, sc[0].toLong()) + " · لاعب 2: " + SB.n(c, sc[1].toLong()), B4.ok(c))
            S.note(c, g, "النتيجة محلية على الجهاز ده. مفيش ترتيب عام ولا مقارنة مع حد — قرار مكتوب.")
            SB.action(c, g, "من الأول", true) { idx = 0; turns = ArrayList(); player = 0; revealed = false; reload() }
            B4.footer(c, col, "")
            return
        }

        val q = qs[idx]
        SB.kv(c, g, "الدور", "لاعب " + SB.n(c, (player + 1).toLong()) + " · سؤال " + SB.n(c, (idx + 1).toLong()) + " من " + SB.n(c, qs.size.toLong()))
        val card = B4.card(c, g, true)
        card.addView(B4.text(c, q.q, 15f, B4.ink(c, B4.Pal.NEW), bold = true))
        if (!revealed) {
            SB.action(c, card, "اعرض الجواب", true) { revealed = true; reload() }
            SB.action(c, card, "مش عارف", false) {
                turns.add(SysBQuiz.Turn(player, q, false))
                idx++; player = 1 - player; revealed = false; reload()
            }
        } else {
            card.addView(B4.text(c, q.a, 14f, B4.ok(c), bold = true))
            card.addView(B4.text(c, q.explanation, 12f, B4.ink(c, B4.Pal.NEW)))
            SB.kv(c, card, "المصدر", q.source, B4.gold(c))
            SB.action(c, card, "عرفها", true) {
                turns.add(SysBQuiz.Turn(player, q, true))
                idx++; player = 1 - player; revealed = false; reload()
            }
        }

        val t = S.section(c, col, "اللي اتغيّر", "بصراحة", "⚑")
        S.note(c, t, "الأسئلة بقت **ثابتة** من البنك بدل التوليد بـRandom. نفس السؤال بنفس المصدر كل مرة.")
        S.note(c, t, "كل جواب معروض جنبه مصدره — مش جواب بلا سند.")
        S.note(c, t, "مفيش أسئلة من عندي: البنك فاضي لحد ما تحط محتوى موثّق. اللي بلا مصدر بيظهر مرفوض في شاشة البنك.")
        B4.footer(c, col, "بنك ثابت · مصدر · لاعبين على جهاز")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "المسابقات الثقافية", "أسئلة ثابتة بمصادرها")
        col = c0; reload(); return sv
    }
}
