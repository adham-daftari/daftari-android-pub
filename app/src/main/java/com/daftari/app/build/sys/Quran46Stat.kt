package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0461 — إحصاءات القرآن واللغة.
 *
 * كل رقم هنا محسوب من `quran.db` وقت فتح الشاشة. مفيش رقم مكتوب بإيد.
 */
class Quran46Stat : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (!QKit.available(c)) {
            val s = S.section(c, col, "إحصاءات القرآن", "قاعدة المصحف مش في الحزمة", "▤")
            S.empty(c, s, "قاعدة نص المصحف مش موجودة في الحزمة دي — الإحصاء بيتحسب منها، مش من قايمة محفوظة.")
            B4.footer(c, col, "أول ما القاعدة تتحط، الأرقام هتظهر")
            return
        }
        val ayat = QKit.all(c)
        var words = 0; var letters = 0
        val perSura = IntArray(115)
        ayat.forEach { words += QKit.words(it.text).size; letters += QKit.letters(it.text); perSura[it.sura]++ }
        val longest = (1..114).maxByOrNull { perSura[it] } ?: 1
        val shortest = (1..114).filter { perSura[it] > 0 }.minByOrNull { perSura[it] } ?: 1

        val s = S.section(c, col, "أرقام المصحف", "محسوبة من القاعدة", "▤")
        S.kv(c, s, "السور", SA.d(c, "114"), bold = true)
        S.kv(c, s, "الآيات", SA.d(c, ayat.size.toString()), bold = true, color = B4.emeraldInk(c))
        S.kv(c, s, "الكلمات", SA.d(c, words.toString()), bold = true, color = B4.emeraldInk(c))
        S.kv(c, s, "الحروف (بلا تشكيل)", SA.d(c, letters.toString()), bold = true)
        S.kv(c, s, "متوسط الكلمات في الآية", S.fmt(c, "%.1f", if (ayat.isEmpty()) 0.0 else words.toDouble() / ayat.size), bold = true)
        S.kv(c, s, "متوسط الحروف في الكلمة", S.fmt(c, "%.2f", if (words == 0) 0.0 else letters.toDouble() / words), bold = true)

        val e = S.section(c, col, "أطول وأقصر", "بالآيات", "◉")
        S.kv(c, e, "أطول سورة", QKit.suraName(longest) + " · " + SA.d(c, perSura[longest].toString()) + " آية", bold = true)
        S.kv(c, e, "أقصر سورة", QKit.suraName(shortest) + " · " + SA.d(c, perSura[shortest].toString()) + " آية", bold = true)

        val t = S.section(c, col, "أكبر 8 سور", "بعدد الآيات", "▦")
        (1..114).sortedByDescending { perSura[it] }.take(8).forEach { n ->
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 5), 0, B4.dp(c, 5)) }
            row.addView(B4.text(c, QKit.suraName(n), 13f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.goldPill(c, SA.d(c, perSura[n].toString())))
            t.addView(row)
            t.addView(B4.bar(c, perSura[n].toFloat() / perSura[longest].coerceAtLeast(1), 4).apply {
                layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 4)).apply { bottomMargin = B4.dp(c, 4) }
            })
        }
        S.note(c, t, "العدّ على النص المخزّن في قاعدة نص المصحف بعد تجريد التشكيل — علامات الوقف مش بتتحسب حروفًا.")
        B4.footer(c, col, "كل الأرقام من القاعدة — مفيش إحصاء مكتوب بإيد")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "إحصاءات القرآن", "ITM-0461 · أرقام من القاعدة")
        col = c0; reload(); return sv
    }
}
