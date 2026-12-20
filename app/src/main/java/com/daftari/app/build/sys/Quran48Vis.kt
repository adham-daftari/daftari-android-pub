package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.review.HifzPages

/**
 * ITM-0488 — الحفظ البصري لمواضع الصفحة.
 *
 * لكل آية في السورة: رقم صفحتها من خريطة المصحف، وموضعها على الصفحة (فوق/وسط/تحت)
 * محسوب من ترتيب آيات السورة على الصفحة نفسها. الخريطة من `HifzPages` (604 صفحة).
 */
class Quran48Vis : Fragment() {
    private lateinit var col: LinearLayout
    private var sura = 1

    private fun pos(frac: Double): String = when {
        frac < 0.34 -> "أعلى الصفحة"
        frac < 0.67 -> "وسط الصفحة"
        else -> "أسفل الصفحة"
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val pages = HifzPages(c)

        val s = S.section(c, col, "اختار السورة", "", "▦")
        val list = (1..114).map { QKit.suraName(it) }
        // شرائح مختصرة: 12 سورة شائعة + التنقل بالرقم
        s.addView(SA.chips(c, listOf("الفاتحة", "البقرة", "الكهف", "يس", "الرحمن", "الملك", "الواقعة", "المزمل"),
            -1) { i ->
            sura = listOf(1, 2, 18, 36, 55, 67, 56, 73)[i]; reload()
        })
        s.addView(B4.button(c, "السورة رقم " + SA.d(c, sura.toString()) + " — " + QKit.suraName(sura)) {
            S.ask(c, "رقم السورة", listOf("من 1 إلى 114" to sura.toString()), setOf(0)) { v ->
                val n = S.num(v.getOrElse(0) { "1" }).toInt()
                if (n in 1..114) { sura = n; reload() } else S.info(c, "غلط", "الرقم من 1 إلى 114.")
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } })

        if (!pages.available) {
            val w = S.section(c, col, "مواضع الصفحات", "الخريطة مش في الحزمة", "▤")
            S.empty(c, w, "خريطة صفحات المصحف مش موجودة — مش هخمّن رقم صفحة.")
            B4.footer(c, col, "أول ما الخريطة تتحط، المواضع هتظهر")
            return
        }
        val ayat = QKit.ofSura(c, sura)
        if (ayat.isEmpty()) {
            val w = S.section(c, col, "مواضع الصفحات", "قاعدة المصحف مش في الحزمة", "▤")
            S.empty(c, w, "قاعدة نص المصحف مش موجودة — نص الآية لازم ييجي منها.")
            return
        }
        val byPage = ayat.groupBy { pages.pageOf(sura, it.ayah) ?: 0 }
        val g = S.section(c, col, QKit.suraName(sura), SA.d(c, ayat.size.toString()) + " آية · " +
            SA.d(c, byPage.keys.count { it > 0 }.toString()) + " صفحة", "◉")
        ayat.take(40).forEach { a ->
            val page = pages.pageOf(sura, a.ayah) ?: 0
            val onPage = byPage[page] ?: listOf(a)
            val idx = onPage.indexOfFirst { it.ayah == a.ayah }
            val frac = if (onPage.size <= 1) 0.5 else idx.toDouble() / (onPage.size - 1)
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 5), 0, B4.dp(c, 5)) }
            row.addView(B4.text(c, SA.d(c, a.ayah.toString()), 12f, B4.muted(c, B4.Pal.NEW), bold = true),
                LinearLayout.LayoutParams(B4.dp(c, 30), -2))
            row.addView(B4.text(c, pos(frac), 11.5f, B4.ink(c, B4.Pal.NEW)), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.goldPill(c, "ص " + SA.d(c, page.toString())))
            g.addView(row)
            g.addView(B4.bar(c, frac.toFloat().coerceIn(0f, 1f), 3).apply {
                layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 3)).apply { bottomMargin = B4.dp(c, 3) }
            })
        }
        if (ayat.size > 40) S.note(c, g, "معروض أول " + SA.d(c, "40") + " آية من " + SA.d(c, ayat.size.toString()) + " — الباقي بنفس الطريقة.")
        S.note(c, g, "الموضع محسوب من ترتيب آيات السورة على الصفحة. الصفحة اللي فيها آخر سورة وبداية سورة تانية بيبان فيها موضع نسبي، مش مطلق.")
        B4.footer(c, col, "الصفحات من خريطة المصحف الرسمية — مفيش رقم محسوب بالتخمين")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مواضع الصفحات", "ITM-0488 · الحفظ البصري")
        col = c0; reload(); return sv
    }
}
