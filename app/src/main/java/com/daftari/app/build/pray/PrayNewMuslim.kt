package com.daftari.app.build.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.ui.doors.Routes
import java.time.LocalDate

/**
 * ITM-0285 — دليل المسلم الجديد: خطوات متدرجة لأول 40 يومًا.
 *
 * **اللي اتعمل:** برنامج 40 يومًا بخمس مراحل (الطهارة · الصلاة · القرآن · الأخلاق · الأسئلة
 * الشائعة)، وكل يوم ليه **فعل داخل التطبيق** بيربط بشاشة موجودة (مدرّب الطهارة · المواقيت ·
 * المصحف · الأذكار · المفكرة)، مع تتبّع إنجاز. ومحتوى كل يوم بيتقرا من
 * `library2/new-muslim.json` بمصدره.
 *
 * **اللي مش هنا:** نصوص الدروس والأسئلة الشائعة — محتاجة مصدرًا، والشاشة بتقول كده وبتشتغل
 * بالمراحل والأفعال لحد ما المحتوى يوصل.
 */
class PrayNewMuslim : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    private data class Day(val n: Int, val action: String, val link: String)

    private val phases = listOf(
        "الطهارة" to 1..8,
        "الصلاة" to 9..18,
        "القرآن" to 19..27,
        "الأخلاق" to 28..34,
        "الأسئلة الشائعة" to 35..40
    )

    private val plan: List<Day> = (1..40).map { n ->
        val (action, link) = when {
            n <= 8 -> "اتعلّم خطوة طهارة في مدرّب الطهارة" to "P08Wudu"
            n <= 18 -> "اتعلّم صلاة واحدة ووقتها من المواقيت" to "PrayerFragment"
            n <= 27 -> "اقرا صفحة من المصحف" to "MushafFragment"
            n <= 34 -> "اقرا أذكار اليوم" to "AdhkarFragment"
            else -> "اكتب سؤالك في المفكرة وراجعه مع أهل العلم" to "JournalScreen"
        }
        Day(n, action, link)
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "دليل المسلم الجديد", "40 يومًا بخطوات متدرجة")
        col = sc.col
        build()
        return sc.root
    }

    private fun done(n: Int): Boolean = PK.rows(ctx0, "nm40").any { it.optInt("n", -1) == n }

    private fun toggle(n: Int) {
        val ex = PK.rows(ctx0, "nm40").firstOrNull { it.optInt("n", -1) == n }
        if (ex == null) PK.addRow(ctx0, "nm40", org.json.JSONObject().put("n", n).put("d", LocalDate.now().toString()))
        else PK.dropRow(ctx0, "nm40", ex.optString("id"))
        build()
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "دليل المسلم الجديد", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "40 يومًا بخطوات متدرجة", 11f, B2.SUB, center = true))

        val d = plan.count { done(it.n) }
        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.statRow(ctx, "أيام خلّصتها", PK.n(ctx, d) + " من 40", big = true))
        card.addView(B2.progress(ctx, d / 40f, 6))
        card.addView(B2.t(ctx, "اليوم المقترح دلوقتي: " + PK.n(ctx, (d + 1).coerceAtMost(40)), 12f, B2.INK, bold = true).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })

        Content.countRow(ctx, col, Content.audit(ctx, "new-muslim"), "دروس الدليل")

        for ((phase, range) in phases) {
            val doneIn = range.count { done(it) }
            col.addView(B2.section(ctx, phase, PK.n(ctx, doneIn) + " / " + PK.n(ctx, range.last - range.first + 1)))
            for (day in plan.filter { it.n in range }) {
                val on = done(day.n)
                val row = B2.row(ctx, GlyphKind.CHECK, "يوم " + PK.n(ctx, day.n) + " · " + day.action,
                    if (on) "خلّصته" else "", chip = if (on) "✓" else "", chipDark = on)
                row.setOnClickListener {
                    val f = Routes.open(day.link)
                    if (f != null) try { com.daftari.app.tools.T.push(this, f) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                }
                row.setOnLongClickListener { toggle(day.n); true }
                col.addView(row)
            }
        }

        // ٢٠ ديسمبر ٢٠٢٦ — كان بينادي Content.empty بلا شرط، فبطاقة «المحتوى محتاج مصدر»
        // بتظهر دايمًا حتى لو الملف مليان. التلاتة التانية (PrayFiqhBab · PrayRulings · PraySeerah)
        // محروسين بـif على القايمة الفاضية — ده بقى بنفس الحارس.
        if (Content.visible(ctx, "new-muslim").isEmpty()) {
            Content.empty(ctx, col, "دروس البرنامج (40 يومًا)", "new-muslim")
        }
        col.addView(B2.note(ctx, "ضغطة بتفتح الشاشة المرتبطة بالفعل، وضغطة طويلة بتعلّم اليوم كـ«خلّصته». المحتوى المكتوب لكل يوم بينزل في ملف المسلم الجديد بمصدره."))
    }
}
