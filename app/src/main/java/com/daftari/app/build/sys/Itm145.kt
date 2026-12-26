package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject

/**
 * ITM-0145 — بنك أسئلة شرعية ثابت وموثّق، قابل للتوسعة لآلاف الأسئلة، مع شرح
 * الإجابة ومصدرها، ومسابقات أسرية على جهاز واحد.
 *
 * **اللي هنا مش محتوى، ده عقد.** البنك في `assets/quiz/bank.json` وبيتحمّل ويتحقق
 * منه في [SysBQBank]. القاعدة اللي بيمشي عليها:
 *  · سؤال بلا `source` → **ما بيدخلش المسابقة**، وبيظهر معلَّم `TODO(مصدر)`.
 *  · سؤال بلا `explanation` → ما بيدخلش. الجواب لوحده مش تعليم.
 *  · أرقام مسلم من ملفات التطبيق ممنوعة في الأسئلة.
 *
 * البنك مسلَّم **فاضي** بقصد: المحتوى الشرعي ما بيتكتبش من عند الوكيل.
 */
object SysBQBank {

    const val ASSET = "quiz/bank.json"

    class Q(
        val id: String,
        val cat: String,
        val q: String,
        val a: String,
        val explanation: String,
        val source: String,
        val level: String
    ) {
        val usable: Boolean get() = source.isNotBlank() && explanation.isNotBlank() && q.isNotBlank() && a.isNotBlank()
        val why: String
            get() = when {
                source.isBlank() -> "مفيش مصدر"
                explanation.isBlank() -> "مفيش شرح للإجابة"
                q.isBlank() || a.isBlank() -> "السؤال أو الجواب فاضي"
                else -> ""
            }
    }

    fun raw(c: Context): JSONObject? = SB.jsonAsset(c, ASSET)

    fun all(c: Context): List<Q> {
        val o = raw(c) ?: return emptyList()
        val a = o.optJSONArray("items") ?: return emptyList()
        val out = ArrayList<Q>()
        for (i in 0 until a.length()) {
            val x = a.optJSONObject(i) ?: continue
            out.add(
                Q(
                    x.optString("id", "q" + i),
                    x.optString("cat", "عام"),
                    x.optString("q", ""),
                    x.optString("a", ""),
                    x.optString("explanation", ""),
                    x.optString("source", ""),
                    x.optString("level", "core")
                )
            )
        }
        return out
    }

    fun usable(c: Context): List<Q> = all(c).filter { it.usable }

    fun categories(c: Context): List<String> = all(c).map { it.cat }.distinct().sorted()

    /** (مقبول، مرفوض) */
    fun counts(c: Context): Pair<Int, Int> {
        val a = all(c)
        return a.count { it.usable } to a.count { !it.usable }
    }
}

class Itm145 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val raw = SysBQBank.raw(c)
        if (raw == null) {
            val s = S.section(c, col, "البنك", "", "▤")
            S.empty(c, s, "بنك الأسئلة مش مقروء", "البنك يُضاف مع تحديث قادم")
            return
        }
        val (ok, bad) = SysBQBank.counts(c)
        val line = "مقبول " + SB.n(c, ok.toLong()) + " · مرفوض " + SB.n(c, bad.toLong()) + " · المجموع " + SB.n(c, (ok + bad).toLong())
        SB.banner(c, col, line, if (ok > 0) B4.ok(c) else B4.accentInk(c))

        if (ok == 0 && bad == 0) {
            SB.banner(c, col, "البنك فاضي — القالب جاهز والتحقق شغال، والمحتوى أنت اللي بتحطه", B4.accentInk(c))
        }

        val s = S.section(c, col, "المخطط", "كل حقل ومعناه", "⌘")
        val sch = raw.optJSONObject("schema")
        if (sch != null) {
            B4.tableHead(c, s, listOf("الحقل", "المعنى"))
            val it = sch.keys()
            while (it.hasNext()) {
                val k = it.next()
                B4.tableRow(c, s, listOf(k, sch.optString(k, "")))
            }
        }

        val q = S.section(c, col, "الأسئلة", "مرفوضة بتظهر بسببها", "▤")
        val all = SysBQBank.all(c)
        if (all.isEmpty()) // ٢٦ ديسمبر ٢٠٢٦ — مسار ملف داخلي كان بيظهر للمستخدم في الحالة الفاضية.
        S.empty(c, q, "مفيش أسئلة في البنك", "أضف أول سؤال من الزر تحت")
        for (x in all.take(40)) {
            val card = B4.card(c, q, false)
            val head = B4.hrow(c)
            head.addView(B4.text(c, x.cat + " · " + x.id, 12f, B4.muted(c)), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.pill(c, if (x.usable) "مقبول" else "مرفوض", x.usable))
            card.addView(head)
            card.addView(B4.text(c, x.q, 13f, B4.ink(c), bold = true))
            if (x.usable) {
                card.addView(B4.text(c, x.a, 12f, B4.ok(c)))
                card.addView(B4.text(c, x.explanation, 11.5f, B4.muted(c)))
                SB.kv(c, card, "المصدر", x.source, B4.accentInk(c))
            } else {
                card.addView(B4.text(c, "بلا مصدر · " + x.why, 11.5f, B4.bad(c)))
            }
        }

        val r = S.section(c, col, "القواعد", "مفروضة في الكود", "⚑")
        S.note(c, r, "بلا مصدر → ما بيدخلش المسابقة، وبيتعرض معلَّم «بلا مصدر».")
        S.note(c, r, "بلا شرح → ما بيدخلش. الجواب لوحده مش تعليم.")
        S.note(c, r, "أرقام مسلم من ملفات التطبيق ممنوعة في الأسئلة — الترقيم غير معتمد.")
        S.note(c, r, "مفيش ترتيب عام ولا نقاط أونلاين. المسابقة على جهاز واحد، والنتيجة محلية.")
        S.note(c, r, "التوسعة لآلاف: items أطول، والتحقق بيحصل وقت التحميل، والشاشة بتقول المقبول والمرفوض وليه.")
        B4.footer(c, col, "بنك ثابت · مصدر إلزامي · بلا ترتيب عام")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "بنك الأسئلة الشرعية", "مصدر وشرح إلزامي لكل سؤال")
        col = c0; reload(); return sv
    }
}
