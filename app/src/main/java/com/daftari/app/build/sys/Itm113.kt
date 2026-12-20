package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0113 — سياسة الصوتيات وحقوق النشر (إلزامية، وتسبق أي ميزة صوتية).
 *
 * **السياسة تلات حالات، مش منع مطلق (قرار صاحب التطبيق، ١٧ ديسمبر ٢٠٢٦):**
 *   · سجل فيه قيد يمنع → ممنوع.
 *   · سجل بترخيص مفتوح → بيتشغّل.
 *   · مفيش سجل → بيتشغّل **وبيتسجل تحذير** باسم الملف ووقته.
 * السبب: سياسته المسجّلة «المرخّص أولًا، ولو مفيش، أصوات الشيوخ من يوتيوب مع اسم
 * المصدر». بوابة بتمنع الغياب بتقفل الصوت كله لما الجدول يبقى فاضي — تكسر المنتج
 * بدل ما تحميه. الاخفاء هو المشكلة، مش الغياب.
 *
 * البوابة ([SysBAudio.admit]) بتتنادى من مواضع التشغيل — الباتش في مؤجَّل.
 */
class Itm113 : Fragment() {

    private lateinit var col: LinearLayout

    private val rules = listOf(
        "1. مفيش ميزة صوتية جديدة قبل ما يبقى فيه سجل ترخيص للملفات اللي بتشغلها.",
        "2. السجل: الملف · العنوان · الشيخ أو المؤذن · المصدر · نوع الترخيص · رابط الإذن أو الشروط · تاريخ الإضافة.",
        "3. سجل فيه قيد يمنع → الملف ممنوع. ترخيص مفتوح → بيتشغّل. مفيش سجل → بيتشغّل وبيتسجل تحذير.",
        "4. الملفات اللي بيضيفها المستخدم بنفسه بتتسجّل باسمه ومصدره، مش باسم التطبيق.",
        "5. أي ملف من مصدر خارجي بيتسجّل بتاريخ النزول ورابط الشرط اللي كان ساعتها."
    )

    private val samples = listOf(
        "CC BY 4.0" to true,
        "إذن توزيع من الناشر" to true,
        "ممنوع الاستخدام التجاري" to true,
        "All rights reserved" to true,
        "CC BY 4.0" to false,
        "" to true
    )

    private val features = listOf(
        "بث التلاوة" to "quran/PlayerService.kt",
        "الأذان" to "prayer/AdhanPlayService.kt",
        "نغمة التذكير" to "prayer/ReminderSound.kt"
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val n = SysBAudio.counts(c)
        val total = n.optInt("total", 0)
        val complete = n.optInt("complete", 0)
        val warns = SysBAudio.warnings(c)

        SB.banner(
            c, col,
            if (total == 0) "الجدول فاضي — كل ملف صوتي بيتشغّل دلوقتي وبيتسجل تحذير، لحد ما يتسجل."
            else "سجلات كاملة: " + SB.n(c, complete.toLong()) + " من " + SB.n(c, total.toLong()),
            if (total > 0 && complete == total) B4.ok(c) else B4.gold(c)
        )

        val p = S.section(c, col, "السياسة", "القواعد الخمس", "⚖")
        rules.forEach { r ->
            p.addView(B4.text(c, r, 12f, B4.ink(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4)) })
        }

        val rule = S.section(c, col, "القاعدة على أمثلة", "بلا كتابة في الجدول", "▤")
        B4.tableHead(c, rule, listOf("الترخيص", "السجل", "القرار"))
        samples.forEach { pair ->
            val d = SysBAudio.ruleOf(pair.first, pair.second)
            B4.tableRow(c, rule, listOf(if (pair.first.isBlank()) "(فاضي)" else pair.first, if (pair.second) "كامل" else "ناقص", d.label()))
        }
        S.note(c, rule, "المطابقة على كلمات منع صريحة بس (ممنوع · بدون إذن · all rights reserved …) — ضيّقة عن قصد، لأن المنع الغلط بيسكّت حاجة حلال.")

        val st = S.section(c, col, "حالة السجلات", "من جدول التراخيص", "▦")
        SB.kv(c, st, "سجلات", SB.n(c, total.toLong()))
        SB.kv(c, st, "كاملة", SB.n(c, complete.toLong()), B4.ok(c))
        SB.kv(c, st, "ناقصة", SB.n(c, (total - complete).toLong()), if (total > complete) B4.gold(c) else B4.ok(c))

        val g = S.section(c, col, "البوابة", "الملف غير المسجّل بيتشغّل مع تحذير", "⛔")
        SB.action(c, g, "اختبر ملف مش مسجّل", true) {
            val d = SysBAudio.decide(c, "sample-not-licensed.mp3")
            S.info(c, d.label(), d.reason)
        }
        SB.action(c, g, "اختبر ملف من الجدول", false) {
            val first = SysBAudio.list(c).firstOrNull()
            if (first == null) S.info(c, "مفيش سجل", "الجدول فاضي — يعني تحذير وليس منع.")
            else {
                val d = SysBAudio.decide(c, first.optString("file", ""))
                S.info(c, d.label(), d.reason)
            }
        }

        val w = S.section(c, col, "آخر التحذيرات", "كل تشغيل بلا سجل بيتسجل هنا", "⚠")
        if (warns.isEmpty()) S.empty(c, w, "مفيش تحذير مسجّل.")
        else {
            warns.take(10).forEach { o ->
                w.addView(B4.text(c, SB.stamp(o.optLong("at", 0L)) + " · " + o.optString("file", ""), 11.5f, B4.ink(c, B4.Pal.NEW), bold = true))
                w.addView(B4.text(c, o.optString("reason", ""), 11f, B4.muted(c, B4.Pal.NEW)))
            }
            SB.action(c, w, "امسح التحذيرات", false) { SysBAudio.clearWarnings(c); reload() }
        }

        val f = S.section(c, col, "الميزات الصوتية الموجودة", "كل واحدة محتاجة تسأل البوابة قبل التشغيل", "☊")
        features.forEach { pair ->
            SB.kv(c, f, pair.first, pair.second, B4.muted(c, B4.Pal.NEW))
        }
        S.note(c, f, "الملفات دي ملك غيري — مش بعدّلها. البوابة موصولة في مواضع التشغيل التسعة.")
        B4.footer(c, col, "السياسة قبل الميزة — والقرار تلات حالات")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "سياسة الصوتيات", "قواعد إلزامية تسبق أي ميزة صوتية")
        col = c0; reload(); return sv
    }
}
