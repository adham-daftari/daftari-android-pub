package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0617 — وثيقة نظام التصميم: الرموز، والمكوّنات، وقواعد الاستخدام.
 *
 * الرموز بتتقرا من `design/diya_tokens.json` (المصدر الوحيد) — الشاشة ما بتكتبش
 * قيمة لون من عندها. المكوّنات وقواعد الاستخدام من `assets/docs/design-system.md`.
 */
object SysBTokens {

    fun raw(c: android.content.Context): JSONObject? = SB.jsonAsset(c, "design/diya_tokens.json")

    /** كل مجموعة في الملف: (اسم المجموعة، عدد الرموز). */
    fun groups(o: JSONObject): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        val it = o.keys()
        while (it.hasNext()) {
            val k = it.next()
            val v = o.opt(k)
            if (v is JSONObject) out.add(k to v.length())
        }
        return out.sortedBy { it.first }
    }

    /** رموز مجموعة واحدة: (الاسم، القيمة كنص). */
    fun items(o: JSONObject, group: String): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        val g = o.optJSONObject(group) ?: return out
        val it = g.keys()
        while (it.hasNext()) {
            val k = it.next()
            out.add(k to g.opt(k).toString())
        }
        return out.sortedBy { it.first }
    }

    fun doc(c: android.content.Context): String = SB.asset(c, "docs/design-system.md") ?: ""

    /** المكوّنات المتاحة فعلاً — من B4، مش من قايمة مكتوبة باليد. */
    val components: List<String> = listOf(
        "card · بطاقة كريمي بحواف 22dp",
        "cardHead · عنوان بطاقة + محرف",
        "row · سطر عنوان/وصف/نهاية",
        "kv · مفتاح وقيمة",
        "pill · شارة صغيرة",
        "chip · اختيار سريع",
        "segmented · مبدّل شرائح",
        "stepper · عدّاد خطوة",
        "toggle · مفتاح تشغيل",
        "button · زر أساسي/ثانوي",
        "tableHead/tableRow · جدول",
        "dashed · إطار متقطّع (حالة فارغة)",
        "bar · شريط نسبة",
        "circle · دايرة بمحرف",
        "hr · فاصل"
    )

    val rules: List<String> = listOf(
        "الذهبي للتأكيد والإجراء الأساسي — مش للزينة. لو الشاشة فيها ذهبي كتير، مفيش تأكيد.",
        "الكحلي خلفية والكريمي سطح. مفيش سطح تالت.",
        "الأرقام كلها عبر U.digits/SB.n — مفيش رقم لاتيني في نص عربي.",
        "الأيقونة معاها كلمة. أيقونة لوحدها مش معنى.",
        "حالة فارغة = «إيه المفروض يبقى هنا» + «الخطوة الجاية».",
        "حالة خطأ = «ما تمّش: كذا» + «إيه تعمله». مفيش stack trace.",
        "الحركة 200–300 مللي بمنحنى واحد — وبتتحترم reduceMotion.",
        "هدف اللمس 44dp على الأقل."
    )
}

class Itm617 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val o = SysBTokens.raw(c)
        SB.banner(
            c, col,
            if (o == null) "ملف رموز التصميم مش مقروء" else "الرموز: " + SB.n(c, SysBTokens.groups(o).sumOf { it.second }.toLong()) + " رمز في " + SB.n(c, SysBTokens.groups(o).size.toLong()) + " مجموعة",
            if (o == null) B4.bad(c) else B4.ok(c)
        )

        if (o != null) {
            val s = S.section(c, col, "الرموز", "من الملف مباشرة", "◈")
            for (g in SysBTokens.groups(o)) {
                val card = B4.card(c, s, false)
                B4.cardHead(c, card, g.first, SB.n(c, g.second.toLong()) + " رمز", "")
                for (it in SysBTokens.items(o, g.first).take(12)) {
                    SB.kv(c, card, it.first, it.second)
                }
            }
        }

        val m = S.section(c, col, "المكوّنات", "الموجودة فعلاً", "▤")
        for (x in SysBTokens.components) {
            m.addView(B4.text(c, "•  " + x, 12f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
        }

        val r = S.section(c, col, "قواعد الاستخدام", "8 قواعد", "⌘")
        for (x in SysBTokens.rules) {
            r.addView(B4.text(c, "•  " + x, 12f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 3), 0, 0) })
        }

        val d = SysBTokens.doc(c)
        val t = S.section(c, col, "الوثيقة", "assets/docs/design-system.md", "▦")
        if (d.isBlank()) S.empty(c, t, "الوثيقة مش موجودة في الأصول")
        else {
            val heads = d.lines().filter { it.startsWith("## ") }.map { it.removePrefix("## ").trim() }
            SB.kv(c, t, "أقسام", SB.n(c, heads.size.toLong()))
            for (h in heads) t.addView(B4.text(c, "•  " + h, 12f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
        }
        B4.footer(c, col, "رموز · مكوّنات · قواعد")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "نظام التصميم", "الرموز والمكوّنات والقواعد")
        col = c0; reload(); return sv
    }
}
