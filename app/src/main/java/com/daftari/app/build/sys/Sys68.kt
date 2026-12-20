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
 * SYS-68 — التمييز بين النص الأصلي والشرح، وإظهار الطبعة والتحقيق، وبيان ما هو
 * ناقص أو قيد المراجعة.
 *
 * اللي كان: شاشة أذكار واحدة بتميّز ملاحظة/حكم/ثواب، والباقي لأ.
 * اللي هنا: تصنيف مقاطع الحزمة (دعاء · قرآن = **أصل** / ثواب · حكم · تعليم · سند =
 * **شرح**)، وعرض عيّنة حقيقية بمقاطعها، وحالة التحقق لكل مدخل
 * (`verified_against`) وحقوق الحزمة (`rights_note`).
 *
 * الشاشة مش بتضيف شرح من عندها: بتفصل اللي في الملف.
 */
class Sys68 : Fragment() {

    private lateinit var col: LinearLayout

    /** عيّنة حقيقية فيها أصل وشرح في نفس المدخل. */
    private fun sample(c: Context): JSONObject? {
        val o = SysBContent.raw(c) ?: return null
        val groups = o.optJSONArray("groups") ?: return null
        for (i in 0 until groups.length()) {
            val g = groups.optJSONObject(i) ?: continue
            val entries = g.optJSONArray("entries") ?: continue
            for (k in 0 until entries.length()) {
                val e = entries.optJSONObject(k) ?: continue
                val text = e.optString("text", "")
                val segs = e.optJSONArray("segments") ?: continue
                var orig = ""
                var comm = ""
                var commKind = ""
                for (j in 0 until segs.length()) {
                    val sg = segs.optJSONObject(j) ?: continue
                    val kind = sg.optString("kind", "")
                    val a = sg.optInt("start", 0).coerceIn(0, text.length)
                    val b = sg.optInt("end", 0).coerceIn(a, text.length)
                    if (b <= a) continue
                    val part = text.substring(a, b)
                    if (SysBContent.isOriginal(kind)) {
                        if (orig.isBlank()) orig = part
                    } else {
                        if (comm.isBlank()) { comm = part; commKind = kind }
                    }
                }
                if (orig.isNotBlank() && comm.isNotBlank()) {
                    val s = e.optJSONObject("source")
                    // تحذير المدقق الديني (١٧ ديسمبر ٢٠٢٦): أرقام «صحيح مسلم» في حزمة التطبيق
                    // مش بترقيم مسلم القياسي. فما بنعرضش رقم مسلم كمرجع — العيّنة بتاخد
                    // البخاري بس، ومسلم بيتعدّ في الشاشة من غير رقم لحد ما خريطة التصحيح توصل.
                    if (s != null && s.optString("book", "").contains("مسلم")) continue
                    val out = JSONObject()
                    out.put("id", e.optString("id", ""))
                    out.put("orig", orig)
                    out.put("comm", comm)
                    out.put("commKind", SysBContent.kindLabel(commKind))
                    out.put("book", if (s == null) "" else s.optString("book", ""))
                    out.put("bab", if (s == null) "" else s.optString("bab", ""))
                    out.put("number", if (s == null) 0 else s.optInt("number", 0))
                    return out
                }
            }
        }
        return null
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val items = SysBContent.items(c)

        if (items.isEmpty()) {
            SB.banner(c, col, "حزمة المحتوى مش موجودة — مفيش حاجة تتقري.", B4.muted(c, B4.Pal.NEW))
            return
        }

        val kindCount = HashMap<String, Int>()
        var verified = 0
        var unverified = 0
        for (it in items) {
            for (k in it.kinds) kindCount.put(k, (kindCount[k] ?: 0) + 1)
            if (it.verified.isBlank()) unverified++ else verified++
        }

        val total = SB.n(c, items.size.toLong())
        val unv = SB.n(c, unverified.toLong())
        SB.banner(
            c, col,
            "المدخلات: " + total + " · قيد المراجعة: " + unv,
            if (unverified == 0) B4.ok(c) else B4.bad(c)
        )

        val k = S.section(c, col, "الأصل والشرح", "تصنيف مقاطع الحزمة", "◧")
        val order = listOf("dua", "quran", "reward", "ruling", "instruction", "narrator")
        for (key in order) {
            val n = kindCount[key] ?: 0
            if (n <= 0) continue
            val label = SysBContent.kindLabel(key)
            SB.kv(c, k, label, SB.n(c, n.toLong()) + " مدخل", if (SysBContent.isOriginal(key)) B4.ok(c) else B4.gold(c))
        }
        S.note(c, k, "«أصل» = نص الدعاء أو الآية. «شرح» = ثواب أو حكم أو تعليم أو سند. الفصل ده اللي بيخلي القارئ يعرف ده كلام النبي صلى الله عليه وسلم ولا كلام شارح.")

        val sp = sample(c)
        val ex = S.section(c, col, "عيّنة من الحزمة", "أصل وشرح في مدخل واحد", "▦")
        if (sp == null) {
            S.empty(c, ex, "مفيش مدخل فيه أصل وشرح مع بعض.")
        } else {
            SB.kv(c, ex, "المعرّف", sp.optString("id", ""))
            ex.addView(B4.text(c, "الأصل:", 11f, B4.ok(c), bold = true).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
            ex.addView(B4.text(c, sp.optString("orig", ""), 13f, B4.ink(c, B4.Pal.NEW), amiri = true))
            ex.addView(B4.text(c, sp.optString("commKind", "") + ":", 11f, B4.gold(c), bold = true).apply { setPadding(0, B4.dp(c, 8), 0, 0) })
            ex.addView(B4.text(c, sp.optString("comm", ""), 12.5f, B4.muted(c, B4.Pal.NEW)))
            SB.kv(c, ex, "المصدر", sp.optString("book", "") + " · " + sp.optString("bab", "") + " · رقم " + SB.n(c, sp.optInt("number", 0).toLong()), B4.gold(c))
            S.note(c, ex, "المقاطع والحدود مقروءة من الملف نفسه (start/end) — الشاشة بتعرض التقسيم زي ما هو.")
        }

        val warn = S.section(c, col, "أرقام قيد التصحيح", "تحذير المدقق الديني", "⚠")
        S.note(c, warn, "حزمة الأذكار فيها مدخلان مصدرهما «صحيح مسلم»، وأرقامهما في الملف مش بترقيم مسلم القياسي. الشاشة دي مش بتعرض رقم مسلم كمرجع، والعيّنة فوق بتاخد من البخاري بس (البخاري في الملف سليم).")
        S.note(c, warn, "مفيش رقم مسلم مكتوب في كود الباب — الأرقام بتيجي من الحزمة. الخريطة بتتبني عند المدقق، ولما توصل بتتبدل مرة واحدة.")

        val ed = S.section(c, col, "الطبعة والتحقيق", "بيانات الحزمة", "⌘")
        SB.kv(c, ed, "الحزمة", SysBContent.meta(c, "pack"))
        SB.kv(c, ed, "الإصدار", SysBContent.meta(c, "version"))
        SB.kv(c, ed, "المصدر", SysBContent.meta(c, "source"))
        SB.kv(c, ed, "الحقوق", SysBContent.meta(c, "rights_note"))
        SB.kv(c, ed, "متحقق منها", SB.n(c, verified.toLong()) + " من " + total, if (unverified == 0) B4.ok(c) else B4.bad(c))
        SB.kv(c, ed, "قيد المراجعة", unv, if (unverified == 0) B4.ok(c) else B4.bad(c))
        S.note(c, ed, "«قيد المراجعة» معناها المدخل مش متحقق منه مقابل نسخة مطبوعة (verified_against فاضي) — وده بيبان، مش بيتخبّى.")
        B4.footer(c, col, "أصل · شرح · طبعة · حالة تحقق")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الأصل والشرح", "تمييز النص من الشرح · الطبعة · قيد المراجعة")
        col = c0; reload(); return sv
    }
}
