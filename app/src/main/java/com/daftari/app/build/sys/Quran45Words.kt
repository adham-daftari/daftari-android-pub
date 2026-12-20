package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0456 — سجل «كلماتي الجديدة» اللي بيتحوّل لبطاقات مراجعة.
 *
 * الكلمة بتتسجل بمرجعها (سورة:آية) من `quran.db`، والبطاقة بتتعرض بالنص القرآني زي ما هو
 * من القاعدة. المراجعة بخوارزمية ثابتة: البطاقة اللي غلطت فيها بترجع أقرب.
 */
class Quran45Words : Fragment() {
    private lateinit var col: LinearLayout
    private var review = false

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val st = S.store(c, "q45_words")
        val all = st.list()

        if (review) { showReview(c, st); return }

        val s = S.section(c, col, "كلماتي", SA.d(c, all.size.toString()) + " كلمة", "✎")
        s.addView(B4.button(c, "أضف كلمة من المصحف") {
            S.ask(c, "كلمة جديدة", listOf("السورة (رقم)" to "", "رقم الآية" to "", "الكلمة" to ""), setOf(0, 1)) { v ->
                val sura = S.num(v.getOrElse(0) { "0" }).toInt()
                val num = S.num(v.getOrElse(1) { "0" }).toInt()
                val word = v.getOrElse(2) { "" }.trim()
                if (sura !in 1..114 || num <= 0 || word.isBlank()) {
                    S.info(c, "ناقص", "لازم سورة من 1 إلى 114، ورقم آية، والكلمة.")
                    return@ask
                }
                val a = QKit.ayah(c, sura, num)
                if (a == null) {
                    S.info(c, "مش موجودة", "مش قادر أقرا الآية من قاعدة نص المصحف — راجع الرقم أو القاعدة.")
                    return@ask
                }
                val o = JSONObject()
                o.put("word", word); o.put("sura", sura); o.put("ayah", num)
                o.put("text", a.text)
                o.put("box", 0); o.put("due", 0)
                st.add(o); reload()
            }
        })
        if (all.isNotEmpty()) s.addView(B4.button(c, "ابدأ المراجعة", filled = false) { review = true; reload() }
            .apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } })

        val list = S.section(c, col, "السجل", "كل كلمة بمرجعها", "▤")
        if (all.isEmpty()) S.empty(c, list, "مفيش كلمات مسجّلة — أضف أول كلمة من آية")
        all.reversed().forEach { o ->
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
            row.addView(B4.text(c, o.optString("word"), 15f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.goldPill(c, QKit.suraName(o.optInt("sura", 1)) + ": " + SA.d(c, o.optInt("ayah", 1).toString())))
            list.addView(row)
            list.addView(B4.text(c, o.optString("text"), 14f, B4.ink(c, B4.Pal.NEW), amiri = true))
            val bar = B4.hrow(c).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 6)) }
            bar.addView(B4.text(c, "مراجعات: " + SA.d(c, o.optInt("box", 0).toString()), 11f, B4.muted(c, B4.Pal.NEW)),
                LinearLayout.LayoutParams(0, -2, 1f))
            bar.addView(B4.text(c, "✕", 13f, B4.bad(c)).apply {
                setPadding(B4.dp(c, 8), 0, B4.dp(c, 8), 0); isClickable = true
                setOnClickListener { S.confirm(c, "تحذف الكلمة من السجل؟") { st.remove(o.optString("id")); reload() } }
            })
            list.addView(bar)
            B4.hr(c, list, 0, 0)
        }
        S.note(c, list, "نص الآية معروض من قاعدة نص المصحف بتشكيله — الكلمة اللي بتكتبها هي المفتاح، والنص هو الشاهد.")
        B4.footer(c, col, "المراجعة بخوارزمية ثابتة: اللي تغلط فيه يرجع أقرب")
    }

    private fun showReview(c: android.content.Context, st: S.Store) {
        val all = st.list()
        val s = S.section(c, col, "مراجعة", "بطاقة واحدة في المرة", "◉")
        if (all.isEmpty()) { S.empty(c, s, "مفيش كلمات"); review = false; return }
        val card = all.minByOrNull { it.optInt("due", 0) } ?: all[0]
        s.addView(B4.text(c, card.optString("text"), 17f, B4.ink(c, B4.Pal.NEW), amiri = true))
        s.addView(B4.text(c, "الكلمة: " + card.optString("word") + " · " + QKit.suraName(card.optInt("sura", 1)) +
            ": " + SA.d(c, card.optInt("ayah", 1).toString()), 12f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
        val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 10), 0, 0) }
        row.addView(B4.button(c, "افتكرتها", true) {
            st.update(card.optString("id")) { x ->
                x.put("box", x.optInt("box", 0) + 1)
                x.put("due", (x.optInt("due", 0) + 1) * 2)
            }
            reload()
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(B4.button(c, "نسيتها", false) {
            st.update(card.optString("id")) { x -> x.put("due", 0) }
            reload()
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
        s.addView(row)
        s.addView(B4.button(c, "خروج من المراجعة", false) { review = false; reload() }
            .apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } })
        S.note(c, s, "الخوارزمية: اللي افتكرتها بيتباعد موعدها (×2)، واللي نسيتها بترجع فورًا. مفيش ترتيب عشوائي.")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "كلماتي الجديدة", "ITM-0456 · سجل وبطاقات")
        col = c0; reload(); return sv
    }
}
