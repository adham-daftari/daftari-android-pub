package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0428 — درس نطق: حرف بخط كبير، ثم اختيار من متعدد.
 *
 * **الصوت:** مش موجود، ومكتوب مكانه TODO(تحقق) — التسجيل محتاج ملفات مرخّصة أو بإذن
 * أصحابها. الشاشة ما بتشغّلش صوتًا مخترعًا.
 * التمرين بيتولّد من جدول الحروف في [S2.LETTERS] نفسه، فمفيش نسخة تانية من الأسماء.
 */
class Sys428 : Fragment() {
    private lateinit var col: LinearLayout
    private var idx = 0
    private var ask = 0
    private var feedback = ""

    private fun nextQuestion() {
        ask = (ask + 7) % S2.LETTERS.size
        feedback = ""
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val p = S.prefs(c)
        val score = p.getInt("s428_score", 0)
        val tries = p.getInt("s428_tries", 0)
        val letter = S2.LETTERS[idx % S2.LETTERS.size]
        val s = S.section(c, col, "درس نطق", "حرف كبير · ثم اختيار من متعدد", "◈")
        S.kv(c, s, "نتيجتك", S2.n(score) + " من " + S2.n(tries), bold = true)
        S.kv(c, s, "الصوت", "لسه محتاج تسجيل مرخّص", color = B4.bad(c), bold = true)
        S.note(c, s, "مفيش تشغيل صوت لحد ما يجي تسجيل بإذنه. اللي شغال: شكل الحرف واسمه والتمرين.")

        val card = B4.card(c, col)
        B4.cardHead(c, card, "الحرف", "اضغط «حرف تاني» للتنقّل", "◇")
        val big = B4.text(c, letter.first, 96f, B4.ink(c, B4.Pal.NEW), bold = true)
        big.gravity = android.view.Gravity.CENTER
        card.addView(big, LinearLayout.LayoutParams(-1, -2))
        val nm = B4.text(c, letter.second, 20f, B4.muted(c, B4.Pal.NEW), bold = true)
        nm.gravity = android.view.Gravity.CENTER
        card.addView(nm, LinearLayout.LayoutParams(-1, -2))
        card.addView(B4.text(c, if (letter.third) "حرف شمسي" else "حرف قمري", 13f, B4.gold(c)).apply {
            gravity = android.view.Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, -2))
        card.addView(B4.button(c, "اسمع الحرف") {
            S.info(requireContext(), "الصوت مش متاح", "التسجيل محتاج مصدر مرخّص. مفيش صوت مخترع في التطبيق.")
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })
        card.addView(B4.button(c, "حرف تاني", filled = false) {
            idx = (idx + 1) % S2.LETTERS.size
            nextQuestion()
            reload()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        val q = B4.card(c, col)
        val target = S2.LETTERS[ask]
        B4.cardHead(c, q, "أي حرف اسمه «" + target.second + "»؟", "اختيار من متعدد", "◇")
        val opts = ArrayList<Int>()
        opts.add(ask)
        var k = ask
        while (opts.size < 4) {
            k = (k + 5) % S2.LETTERS.size
            if (!opts.contains(k)) opts.add(k)
        }
        val row = B4.hrow(c)
        for (o in opts) {
            val opt = S2.LETTERS[o]
            row.addView(B4.button(c, opt.first, filled = false) {
                val t2 = p.getInt("s428_tries", 0) + 1
                p.putInt("s428_tries", t2)
                if (o == ask) {
                    p.putInt("s428_score", p.getInt("s428_score", 0) + 1)
                    feedback = "صح ✓"
                } else feedback = "الصح: " + target.first + " — " + target.second
                nextQuestion()
                reload()
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        q.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        if (feedback.isNotBlank()) S.kv(c, q, "النتيجة", feedback, bold = true,
            color = if (feedback.startsWith("صح")) B4.ok(c) else B4.bad(c))

        B4.footer(c, col, "تمرين مولّد من جدول الحروف · بلا إنترنت")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "درس نطق", "ITM-0428 · حرف واختبار")
        col = c0
        reload()
        return sv
    }
}
