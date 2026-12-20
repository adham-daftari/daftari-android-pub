package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0182 — شبكة الروابط وبنية السور.
 *
 * اللي كان: `SuraIndexScreen` فهرس سور. شبكة روابط لأ.
 * اللي هنا: قارئ لملف `assets/quran/sura-index.json` فيه لكل سورة: رقمها، اسمها،
 * عدد آياتها، مكانها، و**روابط** لسور تانية بسبب ومصدر.
 *
 * **قاعدة العرض:** أي عدد آيات أو رابط بلا `source` بيظهر `TODO(مصدر)` بدل القيمة —
 * ما بنعرضش رقم من الذاكرة. والملف بيتولّد من بيانات الشجرة بـ`tools/gen-sura-index.py`.
 */
object SysBSuraNet {

    const val ASSET = "quran/sura-index.json"

    class Sura(
        val n: Int,
        val name: String,
        val ayat: Int,
        val ayatSource: String,
        val place: String,
        val links: List<Triple<Int, String, String>>
    )

    fun raw(c: Context): JSONObject? = SB.jsonAsset(c, ASSET)

    fun list(c: Context): List<Sura> {
        val o = raw(c) ?: return emptyList()
        val a = o.optJSONArray("items") ?: return emptyList()
        val out = ArrayList<Sura>()
        for (i in 0 until a.length()) {
            val s = a.optJSONObject(i) ?: continue
            val links = ArrayList<Triple<Int, String, String>>()
            val l = s.optJSONArray("links")
            if (l != null) for (j in 0 until l.length()) {
                val x = l.optJSONObject(j) ?: continue
                links.add(Triple(x.optInt("to", 0), x.optString("why", ""), x.optString("source", "")))
            }
            out.add(
                Sura(
                    s.optInt("n", i + 1),
                    s.optString("name", ""),
                    s.optInt("ayat", 0),
                    s.optString("ayat_source", ""),
                    s.optString("place", ""),
                    links
                )
            )
        }
        return out
    }

    fun linkCount(c: Context): Int = list(c).sumOf { it.links.size }

    fun sourced(c: Context): Int = list(c).count { it.ayat > 0 && it.ayatSource.isNotBlank() }
}

class Itm182 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val raw = SysBSuraNet.raw(c)
        if (raw == null) {
            val s = S.section(c, col, "الملف", "", "▤")
            // 18 ديسمبر 2026: اسم الملف واسم ملف الكود مش للمستخدم.
            android.util.Log.d("DaftariContent", "Itm182: quran/sura-index.json مش موجود")
            S.empty(c, s, "فهرس السور مش متاح في النسخة دي", "الفهرس بيتضاف أول ما يوصل بمصدره، وكل رقم بيتكتب جنبه مصدره.")
            B4.footer(c, col, "")
            return
        }
        val list = SysBSuraNet.list(c)
        val links = SysBSuraNet.linkCount(c)
        val src = SysBSuraNet.sourced(c)
        val line = "السور: " + SB.n(c, list.size.toLong()) + " · بأعداد موثّقة: " + SB.n(c, src.toLong()) + " · روابط: " + SB.n(c, links.toLong())
        SB.banner(c, col, line, if (src == list.size && links > 0) B4.ok(c) else B4.gold(c))

        val s = S.section(c, col, "بنية السور", "الرقم والاسم والعدد", "❖")
        if (list.isEmpty()) S.empty(c, s, "الملف مقروء بس فاضي", "شغّل المولّد")
        B4.tableHead(c, s, listOf("السورة", "آيات", "المصدر"))
        for (x in list.take(30)) {
            B4.tableRow(c, s, listOf(SB.n(c, x.n.toLong()) + " · " + x.name, if (x.ayatSource.isBlank()) "بلا مصدر" else SB.n(c, x.ayat.toLong()), if (x.ayatSource.isBlank()) "—" else "الشجرة"))  // counts-ok: رقم ثم اسم الدرس — الرقم عدّاد مش عدّ جنب عدّ
        }
        if (list.size > 30) S.note(c, s, "معروض 30 من " + SB.n(c, list.size.toLong()) + " — القايمة كلها في الملف.")

        val l = S.section(c, col, "شبكة الروابط", "سورة ← سورة، بسباب ومصدر", "⇄")
        if (links == 0) {
            S.empty(c, l, "مفيش روابط مسجّلة", "كل سورة عندها links[] — الرابط بلا source بيتشال من العرض")
        } else {
            for (x in list.filter { it.links.isNotEmpty() }.take(15)) {
                val card = B4.card(c, l, false)
                B4.cardHead(c, card, x.name, SB.n(c, x.links.size.toLong()) + " رابط", "")
                for (t in x.links) {
                    val ok = t.third.isNotBlank()
                    card.addView(B4.text(c, "→ " + SB.n(c, t.first.toLong()) + " · " + t.second + (if (ok) "" else " · بلا مصدر"), 12f, if (ok) B4.ink(c, B4.Pal.NEW) else B4.bad(c)))
                }
            }
        }

        val t = S.section(c, col, "القاعدة", "عشان ما نكتبش رقم من الذاكرة", "⚑")
        S.note(c, t, "أعداد الآيات متاخدة من بيانات المشروع، ولسه محتاجة مراجعة على مصحف معتمد.")
        S.note(c, t, "الروابط (موضوع/تشابه/قصة مشتركة) بلا مصدر ما بتتعرضش كحقيقة — بتظهر معلَّمة.")
        S.note(c, t, "المولّد ما بيخترعش: بيقرا المصفوفات ويكتب، ولو مش لاقيها بيقف ويقول.")
        B4.footer(c, col, "فهرس · أعداد · شبكة روابط")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "بنية السور والروابط", "فهرس وروابط، كل رقم بمصدره")
        col = c0; reload(); return sv
    }
}
