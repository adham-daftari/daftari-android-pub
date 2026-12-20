package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject

/**
 * SYS-49 — قارئ الشاشة.
 *
 * اللي كان: `contentDescription` في ١٧ ملف بالاختيار. اللي هنا: فحص فعلي لشجرة
 * العرض — بيمشي على كل عنصر ويقول: كام عنصر قابل للضغط، وكام واحد منهم **بلا اسم**
 * (مش نص ولا وصف)، وكام هدف لمس أصغر من ٤٤dp. القارئ (TalkBack) بيقرا الاسم؛
 * العنصر القابل للضغط بلا اسم بيبقى «زر» مجهول.
 *
 * الفحص بيشتغل على شجرة الشاشة نفسها لما تضغط «افحص» — مش جدول منسوخ.
 */
object SysBA11y {

    class Node(val cls: String, val text: String, val desc: String, val clickable: Boolean, val w: Int, val h: Int)

    fun walk(v: View, out: MutableList<Node>) {
        val txt = if (v is TextView && v.text != null) v.text.toString() else ""
        val desc = if (v.contentDescription == null) "" else v.contentDescription.toString()
        out.add(Node(v.javaClass.simpleName, txt, desc, v.isClickable, v.width, v.height))
        if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i), out)
    }

    /** (العناصر، القابلة للضغط، بلا اسم، أهداف صغيرة) — والمشاكل بالتسمية. */
    fun audit(root: View, minDp: Int, dp: (Int) -> Int): JSONObject {
        val all = ArrayList<Node>()
        walk(root, all)
        var clickable = 0
        var unnamed = 0
        var small = 0
        val unnamedList = JSONArray()
        val smallList = JSONArray()
        val minPx = dp(minDp)
        for (n in all) {
            if (!n.clickable) continue
            clickable++
            val name = if (n.text.isNotBlank()) n.text else n.desc
            if (name.isBlank()) {
                unnamed++
                if (unnamedList.length() < 12) unnamedList.put(n.cls)
            }
            if (n.w > 0 && n.h > 0 && (n.w < minPx || n.h < minPx)) {
                small++
                if (smallList.length() < 12) {
                    val label = if (name.isBlank()) n.cls else name
                    smallList.put(label + " — " + n.w + "×" + n.h + " px")
                }
            }
        }
        val o = JSONObject()
        o.put("total", all.size)
        o.put("clickable", clickable)
        o.put("unnamed", unnamed)
        o.put("small", small)
        o.put("unnamedList", unnamedList)
        o.put("smallList", smallList)
        o.put("minDp", minDp)
        return o
    }
}

class Sys49 : Fragment() {

    private lateinit var col: LinearLayout
    private var root: View? = null
    private var report: JSONObject? = null

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val r = report

        SB.banner(
            c, col,
            when {
                r == null -> "اضغط «افحص الشاشة دي» — الفحص بيمشي على شجرة العرض الحقيقية."
                r.optInt("unnamed", 0) == 0 && r.optInt("small", 0) == 0 -> "الشاشة دي سليمة: كل عنصر قابل للضغط له اسم، وكل هدف لمس 44dp أو أكبر."
                else -> "في " + SB.n(c, (r.optInt("unnamed", 0) + r.optInt("small", 0)).toLong()) + " ملاحظة على الشاشة دي"
            },
            if (r == null) B4.muted(c, B4.Pal.NEW) else if (r.optInt("unnamed", 0) == 0 && r.optInt("small", 0) == 0) B4.ok(c) else B4.bad(c)
        )

        val s = S.section(c, col, "الفحص", "شجرة العرض الحالية", "◎")
        SB.action(c, s, "افحص الشاشة دي", true) {
            val v = root
            if (v == null) { reload() } else {
                v.post {
                    report = SysBA11y.audit(v, 44) { B4.dp(c, it) }
                    reload()
                }
            }
        }

        if (r != null) {
            val t = S.section(c, col, "النتيجة", "من الفحص اللي عملته دلوقتي", "▤")
            SB.kv(c, t, "عناصر في الشجرة", SB.n(c, r.optInt("total", 0).toLong()))
            SB.kv(c, t, "عناصر قابلة للضغط", SB.n(c, r.optInt("clickable", 0).toLong()))
            SB.kv(c, t, "منها بلا اسم", SB.n(c, r.optInt("unnamed", 0).toLong()), if (r.optInt("unnamed", 0) > 0) B4.bad(c) else B4.ok(c))
            SB.kv(c, t, "أهداف أصغر من 44dp", SB.n(c, r.optInt("small", 0).toLong()), if (r.optInt("small", 0) > 0) B4.bad(c) else B4.ok(c))
            val un = r.optJSONArray("unnamedList")
            if (un != null && un.length() > 0) {
                val card = S.section(c, col, "عناصر بلا اسم", "القارئ بيقول «زر» ومش بيعرف وظيفته", "⚠")
                for (i in 0 until un.length()) {
                    card.addView(B4.text(c, "• " + un.optString(i, ""), 11f, B4.bad(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
                }
            }
            val sm = r.optJSONArray("smallList")
            if (sm != null && sm.length() > 0) {
                val card = S.section(c, col, "أهداف لمس صغيرة", "أقل من 44×44dp — صعب على الإصبع", "⚠")
                for (i in 0 until sm.length()) {
                    card.addView(B4.text(c, "• " + sm.optString(i, ""), 11f, B4.bad(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
                }
                S.note(c, card, "دي مقاسات فعلية بالبكسل. التصحيح: زيادة الحشو أو أقل ارتفاع 44dp للعنصر القابل للضغط.")
            }
        }

        val g = S.section(c, col, "القاعدة", "اللي القارئ محتاجه", "☰")
        S.note(c, g, "1. كل عنصر قابل للضغط لازم له نص أو contentDescription — وإلا القارئ بيقول «زر» بس.")
        S.note(c, g, "2. هدف اللمس 44×44dp على الأقل.")
        S.note(c, g, "3. الصور الزخرفية تتشال من شجرة الإتاحة (importantForAccessibility=no) بدل وصف فاضي.")
        S.note(c, g, "4. العنوان بيتقرا كعنوان (accessibilityHeading) عشان التنقل بيه يبقى سريع.")
        B4.footer(c, col, "فحص حقيقي لشجرة العرض — مش جدول منسوخ")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "قارئ الشاشة", "فحص الأسماء وأهداف اللمس")
        col = c0; root = sv; reload(); return sv
    }
}
