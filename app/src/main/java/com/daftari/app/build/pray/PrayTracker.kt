package com.daftari.app.build.pray

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import java.time.LocalDate

/**
 * ITM-0020 — تتبّع الصلوات الخمس والسنن والقضاء.
 *
 * **اللي الشاشة بتعمله فعلًا:** بتسجّل لكل صلاة في اليوم حالتها من ساعة الجهاز ونافذة الصلاة
 * المحسوبة: `في وقتها` (اتسجّلت جوّه النافذة) · `متأخرة` (اتسجّلت بعد خروج الوقت) ·
 * `فائتة` (خرج الوقت وما اتسجّلتش). وبتسجّل السنن الرواتب والضحى والوتر وقيام الليل،
 * وبتعدّ الفوائت وتوزّعها على خطة قضاء بعدد يومي يختاره المستخدم.
 *
 * **اللي ما بتعملهوش، ومكتوب عليها:** مفيش حكم شرعي هنا ولا فتوى في القضاء؛ الدفتر بيسجّل
 * اللي إنت بتحطه، والعدّاد بيعدّ. اليوم الموقوف (مرض/عذر/وضع خاص) بيتخطّى وما بيتحسبش فائتة.
 */
class PrayTracker : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context
    private var day: LocalDate = LocalDate.now()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        ctx0 = ctx
        val sc = B2.screen(ctx, "تتبّع الصلوات", "في وقتها · متأخرة · فائتة · والسنن والقضاء")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        val prefs = Prefs(ctx)
        val log = PK.rows(ctx, "log")
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "تتبّع الصلوات", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "في وقتها · متأخرة · فائتة · والسنن والقضاء", 11f, B2.SUB, center = true))
        col.addView(B2.t(ctx, B2.dateLine(ctx), 11f, B2.SUB, center = true))

        // مبدّل اليوم: النهارده / أمس / من ٢ لـ٧ أيام ورا
        val days = PK.hrow(ctx).apply { setPadding(0, B2.dp(ctx, 8), 0, 0) }
        listOf(0 to "النهارده", 1 to "أمس", 2 to "قبل يومين", 3 to "قبل 3 أيام").forEach { (off, label) ->
            val d = LocalDate.now().minusDays(off.toLong())
            val on = d == day
            days.addView(B2.chipView(ctx, label, on).apply {
                isClickable = true
                setOnClickListener { day = d; build() }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B2.dp(ctx, 4) })
        }
        col.addView(days)

        val counts = mapOf("time" to 0, "late" to 0, "missed" to 0, "open" to 0, "paused" to 0)
        val tally = counts.toMutableMap()
        val card = B2.card(ctx, 12, 12, 14)
        col.addView(B2.section(ctx, U.gregorian(day, false) + " · " + U.hijri(day, false)))
        col.addView(card)
        for (p in PK.FIVE) {
            val st = PK.statusOf(ctx, p, day, log)
            tally[st] = (tally[st] ?: 0) + 1
            val w = PK.window(ctx, p, day)
            val range = if (w == null) "" else PK.time(ctx, w.first) + " — " + PK.time(ctx, w.second)
            val (label, tint) = when (st) {
                "time" -> "في وقتها" to B2.GOLD
                "late" -> "متأخرة" to 0xFFB8860B.toInt()
                "missed" -> "فائتة" to 0xFFC9A227.toInt()
                "paused" -> "يوم موقوف" to B2.MUTED
                else -> "وقتها لسه مفتوح" to B2.MUTED
            }
            val row = B2.row(ctx, GlyphKind.CLOCK, p, range, chip = label, chipDark = st == "time",
                // ٢٥ ديسمبر ٢٠٢٦ — كان `0xFFC9A227` (٢٫١٥:١ على الورق). الذهبي ده لون
                // خلفية وحدود مش نص: النص الذهبي على الكريمي غير مقروء.
                titleColor = if (st == "missed") B2.GOLD_INK else B2.INK)
            row.setOnClickListener {
                if (st == "paused") return@setOnClickListener
                val existing = log.firstOrNull { it.optString("d") == day.toString() && it.optString("p") == p }
                if (existing != null) {
                    AlertDialog.Builder(ctx).setTitle(p)
                        .setMessage("مسجّلة " + PK.time(ctx, existing.optLong("t", 0L)) + ". تحذف التسجيل؟")
                        .setPositiveButton("احذف") { _, _ ->
                            PK.dropRow(ctx, "log", existing.optString("id")); build()
                        }
                        .setNegativeButton("رجوع", null).show()
                } else {
                    PK.addRow(ctx, "log", org.json.JSONObject().put("d", day.toString()).put("p", p).put("t", System.currentTimeMillis()))
                    build()
                }
            }
            card.addView(row)
            PK.hr(ctx, card, 2, 2)
        }
        card.addView(B2.t(ctx, "ضغطة على الصلاة بتسجّلها بوقت دلوقتي · ضغطة تانية بتشيل التسجيل", 10.5f, B2.MUTED))

        val sum = B2.card(ctx, 12, 10, 13)
        col.addView(sum)
        sum.addView(B2.statRow(ctx, "في وقتها", PK.n(ctx, tally["time"] ?: 0), big = true))
        sum.addView(B2.statRow(ctx, "متأخرة", PK.n(ctx, tally["late"] ?: 0)))
        sum.addView(B2.statRow(ctx, "فائتة", PK.n(ctx, tally["missed"] ?: 0)))
        if ((tally["open"] ?: 0) > 0) sum.addView(B2.statRow(ctx, "لسه مفتوحة", PK.n(ctx, tally["open"] ?: 0)))
        if ((tally["paused"] ?: 0) > 0) sum.addView(B2.statRow(ctx, "موقوفة بعذر", PK.n(ctx, tally["paused"] ?: 0)))

        // السنن الرواتب + الضحى + الوتر + قيام الليل
        col.addView(B2.section(ctx, "السنن والنوافل", U.hijri(day, false)))
        val sunan = PK.rows(ctx, "sunan")
        val sCard = B2.card(ctx, 12, 8, 14)
        col.addView(sCard)
        val all = PK.SUNAN.map { it.first } + listOf("الضحى", "الوتر", "قيام الليل")
        for (k in all) {
            val on = sunan.any { it.optString("d") == day.toString() && it.optString("k") == k }
            val row = B2.row(ctx, GlyphKind.STAR, k, if (on) "مسجّلة" else "", chip = if (on) "✓" else "", chipDark = on)
            row.setOnClickListener {
                if (on) {
                    val r = sunan.firstOrNull { it.optString("d") == day.toString() && it.optString("k") == k }
                    if (r != null) PK.dropRow(ctx, "sunan", r.optString("id"))
                } else {
                    PK.addRow(ctx, "sunan", org.json.JSONObject().put("d", day.toString()).put("k", k))
                }
                build()
            }
            sCard.addView(row)
            PK.hr(ctx, sCard, 2, 2)
        }
        sCard.addView(B2.t(ctx, "الرواتب بتتسجّل باسم الصلاة اللي بعدها — من غير ما الشاشة تفتي في عددها", 10.5f, B2.MUTED))

        // سجل القضاء + خطة القضاء
        col.addView(B2.section(ctx, "سجل القضاء وخطة القضاء"))
        var total = 0
        for (p in PK.FIVE) total += PK.i(ctx, "qada_" + p)
        val qCard = B2.card(ctx, 12, 12, 14)
        col.addView(qCard)
        qCard.addView(B2.t(ctx, PK.n(ctx, total), 30f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        qCard.addView(B2.t(ctx, "إجمالي الفوائت المسجّلة", 11f, B2.MUTED, center = true))
        for (p in PK.FIVE) {
            val v = PK.i(ctx, "qada_" + p)
            val r = PK.hrow(ctx).apply { setPadding(0, B2.dp(ctx, 6), 0, B2.dp(ctx, 6)) }
            r.addView(B2.t(ctx, p, 13f, B2.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            val minus = B2.t(ctx, "−", 16f, B2.INK, bold = true, center = true).apply {
                contentDescription = "إنقاص فائتة " + p
                background = B2.round(ctx, B2.CARD_IN, 9)
                layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 26), B2.dp(ctx, 26))
                isClickable = true
                setOnClickListener { PK.setI(ctx, "qada_" + p, (PK.i(ctx, "qada_" + p) - 1).coerceAtLeast(0)); build() }
            }
            val num = B2.t(ctx, PK.n(ctx, v), 14f, B2.INK, bold = true, center = true)
            val plus = B2.t(ctx, "+", 16f, B2.TITLE, bold = true, center = true).apply {
                contentDescription = "إضافة فائتة " + p
                background = B2.round(ctx, B2.NAVY, 9, 1, B2.GOLD)
                layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 26), B2.dp(ctx, 26))
                isClickable = true
                setOnClickListener { PK.setI(ctx, "qada_" + p, PK.i(ctx, "qada_" + p) + 1); build() }
            }
            r.addView(minus)
            r.addView(num, LinearLayout.LayoutParams(B2.dp(ctx, 40), -2))
            r.addView(plus)
            qCard.addView(r)
        }
        val perDay = PK.i(ctx, "plan_perday", 0)
        val planDays = if (perDay > 0) (total + perDay - 1) / perDay else 0
        PK.hr(ctx, qCard, 6, 6)
        val planRow = B2.row(ctx, GlyphKind.TARGET, "خطة القضاء",
            if (perDay <= 0) "اختار عدد الفوائت في اليوم" else "بالسرعة دي تخلص في " + PK.n(ctx, planDays) + " يوم",
            value = PK.n(ctx, perDay) + " / يوم")
        planRow.setOnClickListener {
            val options = arrayOf("بدون خطة", "1 في اليوم", "2 في اليوم", "3 في اليوم", "5 في اليوم")
            val vals = intArrayOf(0, 1, 2, 3, 5)
            AlertDialog.Builder(ctx).setTitle("خطة القضاء").setItems(options) { _, which ->
                PK.setI(ctx, "plan_perday", vals[which]); build()
            }.show()
        }
        qCard.addView(planRow)

        // ملخص آخر 7 أيام
        col.addView(B2.section(ctx, "آخر 7 أيام"))
        val week = B2.card(ctx, 12, 10, 13)
        col.addView(week)
        for (off in 6 downTo 0) {
            val d = LocalDate.now().minusDays(off.toLong())
            var done = 0
            for (p in PK.FIVE) if (PK.statusOf(ctx, p, d, log) == "time" || PK.statusOf(ctx, p, d, log) == "late") done++
            week.addView(B2.statRow(ctx, U.weekday(d) + " " + PK.n(ctx, d.dayOfMonth), "⁦" + PK.n(ctx, done) + " / " + PK.n(ctx, 5) + "⁩"))
        }

        col.addView(B2.note(ctx, "الدفتر بيسجّل اللي إنت بتحطه. مفيش حساب تلقائي للفوائت ولا كفارة ولا حكم — اللي بتحسبه الشاشة هو الوقت من محرك الأذان نفسه."))
        if (PK.rows(ctx, "pausedays").isNotEmpty()) {
            col.addView(B2.note(ctx, "فيه أيام موقوفة مسجّلة (" + PK.n(ctx, PK.rows(ctx, "pausedays").size) + ") — الأيام دي ما بتتحسبش فائتة."))
        }
    }
}
