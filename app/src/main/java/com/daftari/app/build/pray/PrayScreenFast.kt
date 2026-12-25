package com.daftari.app.build.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import java.time.LocalDate

/**
 * PRAY-11 — صيام الشاشة.
 *
 * **قرار صاحب التطبيق (١٨ ديسمبر ٢٠٢٦):** النسخة اللي **بلا أي إذن**. زر «بدأت صيام الشاشة»
 * وزر «وقّفت»، وعدّاد دقايق وأيام وسلسلة زي شاشة صيام اليوم. النسخة اللي بتقيس الاستخدام
 * فعليًا (`PACKAGE_USAGE_STATS`) **مؤجَّلة** — الإذن ده المستخدم بيديه من إعدادات النظام،
 * ومش على المسار الحرج.
 *
 * **اللي الشاشة ما بتعملهوش — وده مقصود:** مش بتقيس استخدامك للشاشة، ومش بتقرا أي إحصائية
 * من النظام، ومفيش فيها أي قراءة خارج التطبيق. العدّ بإقرار المستخدم: هو اللي بيبدأ وهو
 * اللي بيوقّف. الجلسة اللي بتعدّي نص الليل بتتحسب على **يوم بدايتها**.
 *
 * **مفيش حكم شرعي هنا:** دي عدّاد شخصي، مش عبادة. الصيام الشرعي له شاشته («صيام اليوم»).
 *
 * **المخزن:** مفاتيح `PK` بادئتها `sf_`، وكل مفتاح له كاتب وقارئ في الملف ده:
 * `sf_on` (شغّال؟) · `sf_start` (وقت البداية) · `sf_log` (الجلسات المكتملة).
 */
class PrayScreenFast : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "صيام الشاشة", "تقلّل الشاشة وتحسبها بنفسك")
        col = sc.col
        build()
        return sc.root
    }

    /** إجمالي دقايق يوم معيّن من الجلسات المكتملة. */
    private fun minutesOf(day: LocalDate): Int =
        PK.rows(ctx0, "sf_log").filter { it.optString("d") == day.toString() }
            .sumOf { it.optInt("m", 0) }

    /** الأيام اللي فيها جلسة مكتملة واحدة على الأقل — مجموعة تواريخ، مش عدّاد متغيّر. */
    private fun daysWithSession(): Set<String> =
        PK.rows(ctx0, "sf_log").filter { it.optInt("m", 0) > 0 }.map { it.optString("d") }.toSet()

    /** عدد الأيام المتصلة. اليوم اللي لسه ما خلصش ما بيكسرش السلسلة. */
    private fun streak(): Int {
        val days = daysWithSession()
        var n = 0
        var d = LocalDate.now()
        if (d.toString() !in days) d = d.minusDays(1)
        while (d.toString() in days && n < 400) { n++; d = d.minusDays(1) }
        return n
    }

    private fun startSession() {
        PK.setB(ctx0, "sf_on", true)
        PK.set(ctx0, "sf_start", System.currentTimeMillis().toString())
        build()
    }

    private fun stopSession() {
        val start = PK.s(ctx0, "sf_start").toLongOrNull() ?: 0L
        val end = System.currentTimeMillis()
        val mins = if (start > 0) ((end - start) / 60_000L).toInt() else 0
        if (start > 0 && mins > 0) {
            val day = java.time.Instant.ofEpochMilli(start)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate()
            PK.addRow(ctx0, "sf_log", org.json.JSONObject()
                .put("d", day.toString())
                .put("s", start)
                .put("e", end)
                .put("m", mins))
        }
        PK.setB(ctx0, "sf_on", false)
        PK.set(ctx0, "sf_start", "")
        build()
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        val running = PK.b(ctx, "sf_on", false)
        val startMs = PK.s(ctx, "sf_start").toLongOrNull() ?: 0L
        val today = LocalDate.now()

        col.addView(B2.t(ctx, "صيام الشاشة", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "تقلّل الشاشة وتحسبها بنفسك", 11f, B2.SUB, center = true))
        col.addView(B2.t(ctx, B2.dateLine(ctx), 11f, B2.SUB, center = true))

        // ── الحالة دلوقتي
        val card = B2.card(ctx, 12, 14, 14)
        col.addView(card)
        if (running && startMs > 0) {
            val mins = ((System.currentTimeMillis() - startMs) / 60_000L).coerceAtLeast(0L)
            card.addView(B2.t(ctx, "الصيام شغال", 13f, B2.INK, bold = true))
            card.addView(B2.t(ctx, "من " + PK.time(ctx, startMs), 26f, B2.INK, bold = true, center = true))
            card.addView(B2.t(ctx, "لغاية دلوقتي " + PK.n(ctx, mins.toInt()) + " دقيقة", 11.5f, B2.MUTED, center = true))
            card.addView(B2.button(ctx, "وقّفت الصيام") { stopSession() })
        } else {
            card.addView(B2.t(ctx, "مفيش صيام شغال", 13f, B2.INK, bold = true))
            card.addView(B2.t(ctx, "دوس لما تبدأ تسيب الشاشة. العدّ بإقرارك إنت — التطبيق مش بيقيس استخدامك.",
                11.5f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })
            card.addView(B2.button(ctx, "بدأت صيام الشاشة") { startSession() })
        }

        // ── النهاردة
        val tMin = minutesOf(today)
        col.addView(B2.section(ctx, "النهاردة", onDark = true))
        val sum = B2.card(ctx, 12, 10, 13)
        col.addView(sum)
        sum.addView(B2.statRow(ctx, "دقايق صيام الشاشة", PK.n(ctx, tMin), big = true))
        sum.addView(B2.statRow(ctx, "أيام متصلة", PK.n(ctx, streak())))
        if (tMin == 0 && !running) sum.addView(B2.t(ctx, "لسه مفيش جلسة مكتملة النهاردة.", 11f, B2.MUTED))

        // ── آخر ٧ أيام
        col.addView(B2.section(ctx, "آخر 7 أيام", onDark = true))
        val week = B2.card(ctx, 12, 10, 13)
        col.addView(week)
        for (off in 0..6) {
            val d = today.minusDays(off.toLong())
            val m = minutesOf(d)
            val label = when (off) {
                0 -> "النهارده"
                1 -> "أمس"
                else -> d.toString()
            }
            week.addView(B2.row(ctx, GlyphKind.CLOCK, label,
                if (m > 0) PK.n(ctx, m) + " دقيقة" else "مفيش",
                chip = if (m > 0) "✓" else "", chipDark = m > 0))
        }

        // ── سجل الجلسات
        val log = PK.rows(ctx, "sf_log").sortedByDescending { it.optString("d") }.take(10)
        col.addView(B2.section(ctx, "آخر الجلسات"))
        val lCard = B2.card(ctx, 12, 10, 13)
        col.addView(lCard)
        if (log.isEmpty()) {
            lCard.addView(B2.t(ctx, "مفيش جلسة مكتملة بعد", 13f, B2.INK, bold = true, center = true))
            lCard.addView(B2.t(ctx, "أول ما تبدأ وتوقّف جلسة، بتظهر هنا بتاريخها ودقايقها.", 11f, B2.MUTED, center = true))
        } else {
            for (r in log) {
                lCard.addView(B2.row(ctx, GlyphKind.CHECK, r.optString("d"),
                    PK.n(ctx, r.optInt("m", 0)) + " دقيقة · من " + PK.time(ctx, r.optLong("s", 0L))))
            }
        }

        col.addView(B2.note(ctx, "الشاشة دي عدّاد شخصي: مش بتقيس استخدامك، ومفيش فيها أي إذن أو قراءة من النظام. الصيام الشرعي له شاشته التانية («صيام اليوم»)، والعدّاد ده مالوش علاقة بيه."))
    }
}
