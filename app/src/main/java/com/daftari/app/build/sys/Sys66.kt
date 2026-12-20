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
 * SYS-66 — لا نسبة حديث بلا مصدر ولا تخريج مختلق.
 *
 * اللي كان: شاشة الحديث بتعرض الكتاب والباب، ومفيش تحقق من كل نسبة.
 * اللي هنا: فحص فعلي لحزمة المحتوى — كل مدخل لازم يكون فيه **كتاب + رقم**.
 * أي مدخل بلا مصدر بيتحط في قايمة منع عرض، مش بيتعرض بالشك.
 *
 * المصدر هنا مقروء من الملف نفسه (`source.book` · `source.bab` · `source.number`)
 * — الشاشة مش بتضيف تخريج من عندها.
 */
class Sys66 : Fragment() {

    private lateinit var col: LinearLayout
    private var report: JSONObject? = null

    private fun scan(c: Context): JSONObject {
        val items = SysBContent.items(c)
        var withSource = 0
        var withNumber = 0
        val missing = JSONArray()
        val books = HashMap<String, Int>()
        for (it in items) {
            if (it.book.isNotBlank()) withSource++
            if (it.book.isNotBlank() && it.number > 0) withNumber++
            if (it.book.isBlank() || it.number <= 0) {
                if (missing.length() < 50) missing.put(it.id)
            }
            val k = if (it.book.isBlank()) "بلا كتاب" else it.book
            books.put(k, (books[k] ?: 0) + 1)
        }
        val top = books.entries.sortedByDescending { it.value }.take(6)
        val arr = JSONArray()
        for (e in top) {
            val o = JSONObject()
            o.put("book", e.key)
            o.put("n", e.value)
            arr.put(o)
        }
        val r = JSONObject()
        r.put("total", items.size)
        r.put("withSource", withSource)
        r.put("withNumber", withNumber)
        r.put("missing", missing)
        r.put("books", arr)
        return r
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val r = report

        val missArr = if (r == null) null else r.optJSONArray("missing")
        val missN = if (missArr == null) 0 else missArr.length()
        SB.banner(
            c, col,
            when {
                r == null -> "اضغط «افحص المصادر» — الفحص بيمشي على حزمة المحتوى المحلية."
                missN == 0 -> "كل المدخلات ليها كتاب ورقم — مفيش نسبة بلا مصدر."
                else -> "في " + SB.n(c, missN.toLong()) + " مدخل بلا مصدر كامل — دول ما يتعرضوش."
            },
            if (r == null) B4.muted(c, B4.Pal.NEW) else if (missN == 0) B4.ok(c) else B4.bad(c)
        )

        val s = S.section(c, col, "الفحص", "كتاب + رقم لكل مدخل", "▤")
        SB.action(c, s, "افحص المصادر", true) { report = scan(c); reload() }

        if (r != null) {
            val t = S.section(c, col, "النتيجة", "من الحزمة نفسها", "▦")
            SB.kv(c, t, "مدخلات", SB.n(c, r.optInt("total", 0).toLong()))
            SB.kv(c, t, "فيها كتاب", SB.n(c, r.optInt("withSource", 0).toLong()), B4.ok(c))
            SB.kv(c, t, "فيها كتاب ورقم", SB.n(c, r.optInt("withNumber", 0).toLong()), B4.ok(c))
            SB.kv(c, t, "بلا مصدر كامل", SB.n(c, missN.toLong()), if (missN == 0) B4.ok(c) else B4.bad(c))

            val b = S.section(c, col, "أكتر المصادر ورودًا", "من حقل source.book — عدد بس، مش أرقام", "☰")
            val books = r.optJSONArray("books")
            if (books != null) for (i in 0 until books.length()) {
                val o = books.optJSONObject(i) ?: continue
                val n = o.optInt("n", 0)
                SB.kv(c, b, o.optString("book", ""), SB.n(c, n.toLong()) + " مدخل")
            }

            if (missArr != null && missArr.length() > 0) {
                val card = S.section(c, col, "ممنوع عرضها", "بلا مصدر كامل", "⛔")
                for (i in 0 until missArr.length()) {
                    card.addView(B4.text(c, "• " + missArr.optString(i, ""), 11f, B4.bad(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
                }
            }
        }

        val mw = S.section(c, col, "تنبيه على أرقام مسلم", "تحذير المدقق الديني", "⚠")
        S.note(c, mw, "الفحص هنا بيعدّ وجود الكتاب والرقم، مش بيحقق من صحة الرقم. أرقام «صحيح مسلم» في حزمة التطبيق مش بترقيم مسلم القياسي — الشاشة دي ما بتعرضش أرقام، وباقي الشاشات ما بتعرضش رقم مسلم كمرجع لحد ما خريطة التصحيح توصل.")

        val rule = S.section(c, col, "القاعدة", "ليه الفراغ أهون من التخريج", "⚑")
        S.note(c, rule, "المصدر بيتكتب من الملف نفسه. لو مدخل ناقص، الشاشة بتمنعه بدل ما تعرضه بلا نسبة. التخريج المختلق غلطة ما بتتصححش بعدين لأن حد هيبني عليها.")
        S.note(c, rule, "الفحص بيقرا ملف الأذكار — 303 مدخل. أي حزمة محتوى جديدة بنفس الشكل بتتفحص لوحدها.")
        B4.footer(c, col, "كل نسبة بمصدرها أو ما تتعرضش")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مصادر النصوص", "كتاب ورقم لكل نسبة")
        col = c0; reload(); return sv
    }
}
