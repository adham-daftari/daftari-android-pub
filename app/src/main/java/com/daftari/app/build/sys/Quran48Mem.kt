package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.review.HifzPages
import kotlin.random.Random

/**
 * ITM-0489 — تدريب على ذاكرة الصفحة.
 *
 * بيستخدم `HifzPages` الموجود في الشجرة (خريطة 604 صفحة من `assets/pages/quran_page_map.sqlite3`)
 * ونص الآية من `quran.db`. **لو الخريطة مش في الحزمة، الشاشة بتقول كده** وما بتخمّنش صفحة.
 */
class Quran48Mem : Fragment() {
    private lateinit var col: LinearLayout
    private var sura = 0
    private var ayah = 0
    private var asked = false
    private var correctPage = 0
    private var lastResult = ""

    private fun pick() {
        val c = requireContext()
        val r = Random(System.currentTimeMillis())
        // آية من نص المصحف (تجنّب أول سورة لأنها قصيرة جدًا للتدريب)
        sura = r.nextInt(2, 115)
        val count = com.daftari.app.quran.QuranDb.SURA_AYAH_COUNTS[sura - 1]
        ayah = r.nextInt(1, count + 1)
        lastResult = ""
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val pages = HifzPages(c)
        val s = S.section(c, col, "ذاكرة الصفحة", "الآية → رقم صفحتها", "◉")
        if (!pages.available || !QKit.available(c)) {
            S.empty(c, s, if (!QKit.available(c)) "قاعدة المصحف مش في الحزمة" else "خريطة الصفحات مش في الحزمة (assets/pages)")
            S.note(c, s, "التدريب محتاج خريطة الصفحات وقاعدة المصحف. مش هيخمّن رقم صفحة من غيرهم.")
            B4.footer(c, col, "الشاشة بتشتغل أول ما الملفين يتحطوا")
            return
        }
        if (sura == 0) { pick(); asked = false }
        val a = QKit.ayah(c, sura, ayah)
        val page = pages.pageOf(sura, ayah)
        if (a == null || page == null) { S.empty(c, s, "مش قادر أقرا الآية"); return }
        correctPage = page

        s.addView(B4.text(c, a.text, 19f, B4.ink(c, B4.Pal.NEW), amiri = true))
        s.addView(B4.text(c, QKit.suraName(sura) + ": " + SA.d(c, ayah.toString()), 12f, B4.muted(c, B4.Pal.NEW)).apply {
            setPadding(0, B4.dp(c, 6), 0, 0)
        })

        if (!asked) {
            s.addView(B4.text(c, "الآية دي في أي صفحة؟", 13.5f, B4.blue(c, B4.Pal.NEW), bold = true).apply { setPadding(0, B4.dp(c, 10), 0, 0) })
            val opts = LinkedHashSet<Int>()
            opts.add(correctPage)
            while (opts.size < 4) {
                val cand = (correctPage + Random.nextInt(-40, 41)).coerceIn(1, pages.pageCount)
                opts.add(cand)
            }
            val shuffled = opts.toList().shuffled(Random(System.currentTimeMillis()))
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, 0) }
            shuffled.forEach { p ->
                row.addView(B4.button(c, SA.d(c, p.toString()), false) {
                    asked = true
                    lastResult = if (p == correctPage) "صح — صفحة " + SA.d(c, p.toString())
                    else "لأ — الصح صفحة " + SA.d(c, correctPage.toString())
                    reload()
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 4) })
            }
            s.addView(row)
        } else {
            val ok = lastResult.startsWith("صح")
            s.addView(B4.text(c, lastResult, 14f, if (ok) B4.ok(c) else B4.bad(c), bold = true).apply {
                setPadding(0, B4.dp(c, 10), 0, 0)
            })
            s.addView(B4.text(c, "رقم الصفحة الصحيح: " + SA.d(c, correctPage.toString()) + " من " + SA.d(c, pages.pageCount.toString()),
                12f, B4.muted(c, B4.Pal.NEW)))
            s.addView(B4.button(c, "آية تانية", true) { pick(); asked = false; reload() }
                .apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } })
        }
        S.note(c, s, "الصفحة من خريطة المصحف الرسمية (604 صفحة)، والآية من قاعدة نص المصحف. مفيش رقم بيتحسب بالتخمين.")
        B4.footer(c, col, "التدريب على الذاكرة البصرية — مش اختبار حفظ نص")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "ذاكرة الصفحة", "ITM-0489 · آية ← صفحة")
        col = c0; reload(); return sv
    }
}
