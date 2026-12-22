package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.quran.QuranDb

/**
 * ITM-0466 — ألغاز من مفردات القرآن.
 *
 * اللي اتعمل: ٣ ألعاب كلها بتتولّد من نص المصحف نفسه، مفيش كلمة ولا سؤال مكتوب من بره النص.
 *  ١) رتّب كلمات الآية.  ٢) لعبة الذاكرة: رقم الآية ↔ أول كلمتين.  ٣) الكلمة الأطول.
 *
 * اللي محتاج مصدر ومش اتعمل: الأسماء الحسنى، أحداث السيرة، مطابقة الاسم بمعناه، «من أنا»،
 * الكلمات المتقاطعة. الشاشة بتقول ده صريح بدل ما تخترع بيانات.
 */
class Quran46Games : Fragment() {
    private lateinit var col: LinearLayout
    private var sura = 1
    private var ayah = 1
    private val picked = mutableListOf<String>()
    private val memOpen = mutableListOf<Int>()
    private val memDone = mutableListOf<Int>()
    private var msg = ""

    private fun ayat(s: Int): List<Pair<Int, String>> = try { QuranDb.ayahs(requireContext(), s) } catch (e: Throwable) { emptyList() }

    private fun wordsOf(s: Int, a: Int): List<String> = QKit.words(ayat(s).firstOrNull { it.first == a }?.second ?: "")

    private fun scramble(l: List<String>, seed: Int): List<String> {
        val out = l.toMutableList()
        var x = (seed * 1103515245 + 12345) and 0x7fffffff
        for (i in out.indices.reversed()) {
            x = (x * 1103515245 + 12345) and 0x7fffffff
            val j = x % (i + 1)
            val t = out[i]; out[i] = out[j]; out[j] = t
        }
        return out
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val all = ayat(sura)
        if (all.isEmpty()) {
            val s = S.section(c, col, "الألغاز", "", "؟")
            S.note(c, s, "قاعدة المصحف مش موجودة، فمفيش ألغاز تتولّد. مفيش كلمة واحدة مكتوبة في الكود.")
            return
        }
        if (ayah > all.size) ayah = 1
        val w = wordsOf(sura, ayah)

        val s0 = S.section(c, col, "اللعبة", QKit.suraName(sura) + " · آية " + SA.d(c, ayah.toString()), "؟")
        if (msg.isNotBlank()) S.note(c, s0, msg)
        s0.addView(B4.button(c, "آية تانية", false) {
            ayah = if (ayah < all.size) ayah + 1 else 1
            picked.clear(); msg = ""; reload()
        })
        s0.addView(SA.chips(c, listOf("الفاتحة", "الإخلاص", "الكوثر", "العصر", "الكهف", "يس"), -1) { i ->
            sura = listOf(1, 112, 108, 103, 18, 36)[i]
            ayah = 1; picked.clear(); memOpen.clear(); memDone.clear(); msg = ""; reload()
        })

        val s1 = S.section(c, col, "1) رتّب كلمات الآية", "اضغط الكلمات بالترتيب", "≡")
        if (w.size < 2) {
            S.note(c, s1, "الآية كلمة واحدة — مش صالحة للعبة دي.")
        } else {
            S.kv(c, s1, "اللي جمعته", if (picked.isEmpty()) "لسه ما اخترتش كلمة" else picked.joinToString(" "))
            val r = B4.hrow(c)
            for (word in scramble(w, sura * 100 + ayah)) {
                val b = B4.button(c, word, false) {
                    picked.add(word)
                    if (picked.size >= w.size) {
                        msg = if (picked.joinToString(" ") == w.joinToString(" ")) "صح ✔" else "مش بالترتيب — جرّب تاني"
                    }
                    reload()
                }
                b.contentDescription = "كلمة: " + word
                r.addView(b)
            }
            s1.addView(r)
            s1.addView(B4.button(c, "امسح", false) { picked.clear(); msg = ""; reload() })
        }

        val s2 = S.section(c, col, "2) لعبة الذاكرة", "طابق رقم الآية بأول كلمتين", "▣")
        val pairs = all.take(4)
        if (pairs.size < 2) {
            S.note(c, s2, "السورة قصيرة أوي للعبة دي.")
        } else {
            S.kv(c, s2, "اتطابق", SA.d(c, memDone.size.toString()) + " من " + SA.d(c, pairs.size.toString()))
            val cards = ArrayList<Pair<Int, String>>()
            for ((n, t) in pairs) {
                cards.add(n to SA.d(c, n.toString()))
                cards.add(n to QKit.words(t).take(2).joinToString(" "))
            }
            val grid = B4.hrow(c)
            for ((n, label) in cards) {
                val done = memDone.contains(n)
                val open = memOpen.contains(n)
                val b = B4.button(c, if (done || open) label else "؟", done) {
                    if (done) return@button
                    if (memOpen.contains(n)) {
                        memOpen.remove(n)
                    } else {
                        memOpen.add(n)
                        if (memOpen.size == 2) {
                            if (memOpen[0] == memOpen[1]) { memDone.add(n); msg = "اتطابق ✔" } else msg = "مش متطابقين"
                            memOpen.clear()
                        }
                    }
                    reload()
                }
                b.contentDescription = if (done || open) "كارت مفتوح: " + label else "كارت مقفول"
                grid.addView(b)
            }
            s2.addView(grid)
            if (memDone.size == pairs.size) S.note(c, s2, "خلصت الأزواج كلها.")
        }

        val s3 = S.section(c, col, "3) الكلمة الأطول", "أطول كلمة في الآية بالحروف بلا تشكيل", "★")
        if (w.size < 2) {
            S.note(c, s3, "محتاجة آية فيها أكتر من كلمة.")
        } else {
            val longest = w.maxByOrNull { QKit.letters(it) } ?: ""
            val r = B4.hrow(c)
            for (word in w) {
                val b = B4.button(c, word, false) {
                    msg = if (word == longest) "صح ✔ — " + SA.d(c, QKit.letters(word).toString()) + " حرف" else "لأ — جرّب تاني"
                    reload()
                }
                b.contentDescription = "كلمة: " + word
                r.addView(b)
            }
            s3.addView(r)
        }

        val s4 = S.section(c, col, "ألعاب محتاجة مصدر", "مش معمولة — والسبب مكتوب", "!")
        SA.todo(c, s4, "متاهة الأسماء الحسنى — محتاجة قايمة الأسماء الحسنى بمصدرها المرخّص. مش هكتبها من الذاكرة.")
        SA.todo(c, s4, "رتّب أحداث السيرة — محتاجة جدول أحداث وتواريخ بمصدره.")
        SA.todo(c, s4, "طابق الاسم بمعناه — محتاج معاني بأسانيدها.")
        SA.todo(c, s4, "«من أنا» عن الأنبياء والصحابة — محتاج تلميحات مبنية على مصدر، مش تأليف.")
        SA.todo(c, s4, "الكلمات المتقاطعة من مفردات السيرة — محتاجة بنك كلمات بمصدره.")
        S.note(c, s4, "لما يجي أي مصدر منهم، اللعبة بتتضاف في نفس الشاشة.")

        B4.footer(c, col, "كل كلمة في الألعاب دي جاية من نص المصحف في القاعدة. مفيش كلمة ولا سؤال مكتوب من بره النص.")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val c = requireContext()
        val (sc, cc) = B4.screen(c, "ألغاز من مفردات القرآن", "ITM-0466 · 3 ألعاب من النص", "")
        col = cc
        reload()
        return sc
    }
}
