package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray

/**
 * ITM-0429 — اختبار مستوى في البداية + شهادة إتمام.
 *
 * المستخدم بيعلّم الحروف اللي يعرفها، فالشاشة بتحدد من فين يبدأ (تخطّي المعروف)،
 * وبتصدر شهادة إتمام محفوظة على الجهاز. **كله بلا إنترنت**.
 */
class Sys429 : Fragment() {
    private lateinit var col: LinearLayout

    private fun known(): MutableSet<String> {
        val set = HashSet<String>()
        val raw = S.prefs(requireContext()).get("s429_known", "")
        if (raw.isNotBlank()) try {
            val a = JSONArray(raw)
            for (i in 0 until a.length()) set.add(a.optString(i))
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        return set
    }

    private fun save(set: Set<String>) {
        val a = JSONArray()
        for (s in set) a.put(s)
        S.prefs(requireContext()).put("s429_known", a.toString())
    }

    private fun startLevel(n: Int): Int = when {
        n >= 28 -> 9
        n >= 24 -> 8
        n >= 20 -> 7
        n >= 16 -> 6
        n >= 12 -> 5
        n >= 8 -> 4
        n >= 5 -> 3
        n >= 2 -> 2
        else -> 1
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val p = S.prefs(c)
        val set = known()
        val lvl = startLevel(set.size)
        val s = S.section(c, col, "اختبار المستوى", "علّم اللي تعرفه — ونبدأ من بعده", "◈")
        S.kv(c, s, "حروف تعرفها", S2.n(set.size) + " من " + S2.n(S2.LETTERS.size), bold = true)
        S.kv(c, s, "تبدأ من المستوى", S2.n(lvl), bold = true, color = B4.gold(c))
        S.kv(c, s, "الإنترنت", "مش مطلوب", bold = true)
        S.note(c, s, "التخطّي بيحترم اللي تعرفه فعلًا. الشهادة بتتحفظ على جهازك — مش شهادة معتمدة من جهة.")

        val grid = B4.card(c, col)
        B4.cardHead(c, grid, "الحروف", "اضغط الحرف اللي تعرفه", "◇")
        val row = B4.hrow(c)
        for (t in S2.LETTERS) {
            val on = set.contains(t.first)
            val cell = B4.text(c, t.first, 22f, if (on) B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)) else B4.ink(c, B4.Pal.NEW), bold = true)
            cell.gravity = android.view.Gravity.CENTER
            cell.background = if (on) B4.rounded(c, B4.ok(c), 10) else B4.rounded(c, B4.soft(c, B4.Pal.NEW), 10)
            cell.isClickable = true
            cell.setPadding(B4.dp(c, 6), B4.dp(c, 6), B4.dp(c, 6), B4.dp(c, 6))
            cell.setOnClickListener {
                val now = known()
                if (now.contains(t.first)) now.remove(t.first) else now.add(t.first)
                save(now)
                reload()
            }
            row.addView(cell, LinearLayout.LayoutParams(B4.dp(c, 34), B4.dp(c, 40)).apply { marginStart = B4.dp(c, 2) })
        }
        grid.addView(row)

        val cert = B4.card(c, col)
        B4.cardHead(c, cert, "شهادة الإتمام", "لكل مستوى تخلصه", "◇")
        val levelKey = "s429_cert_" + lvl
        val got = p.getBool(levelKey, false)
        S.kv(c, cert, "مستواك الحالي", "المستوى " + S2.n(lvl), bold = true)
        S.kv(c, cert, "الشهادة", if (got) "صادرة " + p.get("s429_cert_date", "") else "لسه", bold = true,
            color = if (got) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        if (!got) {
            cert.addView(B4.button(c, "أصدر شهادة المستوى " + S2.n(lvl)) {
                p.putBool(levelKey, true)
                p.put("s429_cert_date", java.time.LocalDate.now().toString())
                reload()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        } else {
            cert.addView(B4.text(c, "شهادة إتمام — المستوى " + S2.n(lvl) + " · مدرسة القراءة · " + p.get("s429_cert_date", ""),
                14f, B4.ink(c, B4.Pal.NEW), bold = true).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
            cert.addView(B4.button(c, "شارك الشهادة", filled = false) {
                try {
                    val i = android.content.Intent(android.content.Intent.ACTION_SEND)
                    i.type = "text/plain"
                    i.putExtra(android.content.Intent.EXTRA_TEXT, "شهادة إتمام المستوى " + S2.n(lvl) + " في مدرسة القراءة — " + p.get("s429_cert_date", ""))
                    startActivity(android.content.Intent.createChooser(i, "مشاركة"))
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        }

        B4.footer(c, col, "شهادة محلية · بلا إنترنت · بلا حساب")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "اختبار المستوى", "ITM-0429 · تخطّي وشهادة")
        col = c0
        reload()
        return sv
    }
}
