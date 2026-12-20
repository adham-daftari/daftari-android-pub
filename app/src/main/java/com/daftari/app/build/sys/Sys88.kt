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
 * SYS-88 — قائمة الأخطاء المتبقية.
 *
 * اللي كان: مفيش قايمة. اللي هنا: قايمة **حقيقية** مبنية على اللي اتأكد في الشجرة
 * (كل سطر فيه مصدره: بند أو ملف)، ومعاها اللي المستخدم بيضيفه بنفسه.
 *
 * القايمة مش وعد بالتصليح — دي سجل بما هو مفتوح، ومصدر كل سطر مكتوب جنبه عشان
 * ما يبقى كلامًا مرسلًا.
 */
object SysBIssues {

    const val STORE = "s88"

    class Issue(val title: String, val area: String, val severity: String, val source: String)

    /** مبنية على الشجرة — مش على الذاكرة. */
    val known: List<Issue> = listOf(
        Issue("النسخ الاحتياطي بيحفظ الإعدادات بس — مش المحتوى ولا قاعدة البيانات", "البيانات", "عالية", "SYS-37 · مكتوب على شاشة النسخ"),
        Issue("جدول تراخيص الصوتيات فاضي — كل تشغيل بيسجّل تحذير", "الصوت", "عالية", "ITM-0117 · SysBAudio"),
        Issue("6 لغات من 8 من غير ترجمة", "اللغة", "متوسطة", "ITM-0351 · قيد الترجمة"),
        Issue("ساعات الهدوء مش مطبّقة على الأذان نفسه", "الإشعارات", "متوسطة", "SYS-33 · P-3: الأذان مستثنى عن قصد"),
        Issue("درجة الحركة مش واصلة لكل الشاشات", "الحركة", "منخفضة", "SYS-31 · P-2 محتاج دمج"),
        Issue("مفيش اختبار على جهاز أندرويد حقيقي", "الجودة", "عالية", "شجرة 17 ديسمبر · كل اللقطات مرسومة من التطبيق"),
        Issue("SBOM موجود، والبناء القابل للتكرار مش متحقق", "البناء", "متوسطة", "SYS-96"),
        Issue("بنك أسئلة شرعية موثّق مش موجود", "المحتوى", "عالية", "ITM-0145 · محتاج مصادر، مش هخترع أسئلة")
    )

    fun list(c: Context): MutableList<JSONObject> = S.store(c, STORE).list()

    fun add(c: Context, title: String, area: String, severity: String) {
        val o = JSONObject()
        o.put("title", title)
        o.put("area", area)
        o.put("severity", severity)
        o.put("at", System.currentTimeMillis())
        o.put("closed", false)
        S.store(c, STORE).add(o)
    }

    fun setClosed(c: Context, id: String, closed: Boolean) {
        S.store(c, STORE).update(id) { o -> o.put("closed", closed) }
    }

    fun remove(c: Context, id: String) { S.store(c, STORE).remove(id) }
}

class Sys88 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val mine = SysBIssues.list(c)
        val open = mine.count { !it.optBoolean("closed", false) }
        val high = SysBIssues.known.count { it.severity == "عالية" }

        val knownLine = SB.n(c, SysBIssues.known.size.toLong()) + " معروف · " + SB.n(c, high.toLong()) + " منها عالية"
        val mineLine = SB.n(c, open.toLong()) + " مفتوح من اللي ضفته"
        SB.banner(c, col, knownLine + " · " + mineLine, if (high > 0) B4.bad(c) else B4.ok(c))

        val k = S.section(c, col, "أخطاء معروفة في الشجرة", "كل سطر بمصدره", "⚠")
        SysBIssues.known.forEach { i ->
            B4.hr(c, k, 5, 4)
            val head = B4.hrow(c)
            head.addView(B4.text(c, i.title, 12.5f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.pill(c, i.severity, i.severity == "عالية"))
            k.addView(head)
            k.addView(B4.text(c, i.area + " · " + i.source, 10.5f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
        }

        val m = S.section(c, col, "اللي ضفته بنفسك", "بيتحفظ على الجهاز", "＋")
        SB.action(c, m, "أضف خطأ", true) {
            S.ask(c, "خطأ جديد", listOf("الوصف" to "", "المجال" to "", "الخطورة (عالية · متوسطة · منخفضة)" to "متوسطة")) { v ->
                if (v.isNotEmpty() && v[0].isNotBlank()) {
                    SysBIssues.add(c, v[0], if (v.size > 1) v[1] else "", if (v.size > 2 && v[2].isNotBlank()) v[2] else "متوسطة")
                    reload()
                }
            }
        }
        if (mine.isEmpty()) S.empty(c, m, "مفيش حاجة مضافة.")
        mine.forEach { o ->
            val closed = o.optBoolean("closed", false)
            B4.hr(c, m, 5, 4)
            val head = B4.hrow(c)
            head.addView(B4.text(c, o.optString("title", ""), 12.5f, if (closed) B4.muted(c, B4.Pal.NEW) else B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B4.pill(c, if (closed) "مقفول" else "مفتوح", !closed))
            m.addView(head)
            m.addView(B4.text(c, o.optString("area", "") + " · " + o.optString("severity", "") + " · " + SB.stamp(o.optLong("at", 0L)), 10.5f, B4.muted(c, B4.Pal.NEW)))
            val acts = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) } }
            acts.addView(B4.button(c, if (closed) "أعد فتحه" else "اقفله", false) {
                SysBIssues.setClosed(c, o.optString("id", ""), !closed); reload()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            acts.addView(B4.button(c, "حذف", false) {
                SysBIssues.remove(c, o.optString("id", "")); reload()
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 6) })
            m.addView(acts)
        }

        val r = S.section(c, col, "القاعدة", "ليه القايمة دي مش عيب", "⚑")
        S.note(c, r, "القايمة المكتوبة أصدق من «مفيش أخطاء». كل سطر هنا متأكد منه في الشجرة، ومصدره مكتوب — مش تقدير.")
        B4.footer(c, col, "المعروف + اللي ضفته — بمصدر كل سطر")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الأخطاء المتبقية", "قايمة مفتوحة بمصادرها")
        col = c0; reload(); return sv
    }
}
