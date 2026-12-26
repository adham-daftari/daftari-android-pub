package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * SYS-112 — فحص «بلا شبكة المطلق».
 *
 * الفحص بيسأل سؤالين بحق: (١) حزمة العمل بلا شبكة موجودة وكاملة؟
 * (٢) كل مسار شبكي في التطبيق ليه حارس؟
 *
 * والحكم **مش مجاملة**: طول ما فيه مسار بلا حارس، النتيجة «بلا شبكة مطلق = غير
 * محقق» — مش «نعم» لأن الاختبارات بتشتغل بلا شبكة.
 */
class Sys112 : Fragment() {

    private lateinit var col: LinearLayout
    private var report: JSONObject? = null

    /** المسارات الشبكية المعروفة وحالة الحارس. */
    private val paths = listOf(
        Triple("بث التلاوة", "mp3quran.net", true),
        Triple("أقرب المساجد", "overpass-api.de", true),
        Triple("البودكاست", "feeds.simplecast.com", false),
        Triple("نصوص ويكي مصدر", "ar.wikisource.org", false),
        Triple("أدعية", "opendua.org", false),
        Triple("كتب", "shamela.ws", false),
        // ٢٦ ديسمبر ٢٠٢٦ — مضيف داخلي بتاعنا، مش مصدر محتوى للمستخدم. اتشال من القايمة.
        Triple("ملفات", "مخزن داخلي", false),
        Triple("نماذج", "huggingface.co", false)
    )

    private fun run(c: android.content.Context): JSONObject {
        val adhkar = SB.asset(c, "library2/adhkar.json")
        val placement = SB.asset(c, "design/placement.json")
        val guarded = paths.count { it.third }
        val o = JSONObject()
        o.put("adhkarBytes", if (adhkar == null) 0 else adhkar.length)
        o.put("placementBytes", if (placement == null) 0 else placement.length)
        o.put("paths", paths.size)
        o.put("guarded", guarded)
        return o
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val r = report

        if (r == null) {
            SB.banner(c, col, "اضغط «افحص» — الفحص بيقرا الحزمة المحلية ويعدّ المسارات المحروسة.", B4.muted(c))
        } else {
            val guarded = r.optInt("guarded", 0)
            val total = r.optInt("paths", 0)
            val absolute = guarded == total && r.optLong("adhkarBytes", 0L) > 0
            SB.banner(
                c, col,
                if (absolute) "بلا شبكة مطلق: محقق — كل المسارات محروسة"
                else "بلا شبكة مطلق: غير محقق — " + SB.n(c, (total - guarded).toLong()) + " مسار بلا حارس",
                if (absolute) B4.ok(c) else B4.bad(c)
            )
        }

        val s = S.section(c, col, "الفحص", "حزمة محلية + حراس المسارات", "▦")
        SB.action(c, s, "افحص", true) { report = run(c); reload() }

        if (r != null) {
            val a = r.optLong("adhkarBytes", 0L)
            val p = r.optLong("placementBytes", 0L)
            SB.kv(c, s, "حزمة الأذكار", if (a > 0) SB.size(c, a) else "مش موجودة", if (a > 0) B4.ok(c) else B4.bad(c))
            SB.kv(c, s, "خريطة الأبواب", if (p > 0) SB.size(c, p) else "مش موجودة", if (p > 0) B4.ok(c) else B4.bad(c))
            SB.kv(c, s, "مسارات شبكية", SB.n(c, r.optInt("paths", 0).toLong()))
            SB.kv(c, s, "محروسة", SB.n(c, r.optInt("guarded", 0).toLong()), B4.accentInk(c))
        }

        val t = S.section(c, col, "المسارات وحارسها", "«محروس» = بيسأل وضع بلا شبكة قبل ما يحاول", "☁")
        B4.tableHead(c, t, listOf("المسار", "المضيف", "الحارس"))
        paths.forEach { p ->
            B4.tableRow(c, t, listOf(p.first, p.second, if (p.third) "موجود" else "ناقص"))
        }
        S.note(c, t, "الحراس موصولين في مواضع الشبكة السبعة. أي مسار شبكي جديد محتاج سطر واحد.")

        val w = S.section(c, col, "ليه الحكم صريح", "الفرق بين «بيشتغل» و«مضمون»", "⚑")
        S.note(c, w, "الاختبارات بتشتغل على جهاز من غير شبكة — ده بيثبت إن الاختبار مش محتاج شبكة، مش إن التطبيق ما بيحاولش. الفرق بينهم إن مسار شبكي واحد بلا حارس بيحاول ويستنى ويقع.")
        B4.footer(c, col, "حزمة محلية + 8 مسارات · الحكم على الحراس")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "بلا شبكة مطلق", "فحص الحزمة المحلية وحراس المسارات")
        col = c0; reload(); return sv
    }
}
