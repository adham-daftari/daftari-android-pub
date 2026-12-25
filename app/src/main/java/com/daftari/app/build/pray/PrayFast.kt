package com.daftari.app.build.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.FastLog
import com.daftari.app.data.Prefs
import java.time.LocalDate

/**
 * شاشة الصيام — **مش PRAY-11**. PRAY-11 هو «صيام الشاشة» (`PrayScreenFast.kt`).
 * ٢٣ ديسمبر ٢٠٢٦ — كان مكتوب هنا «PRAY-11 — شاشة الصيام» وده تصادم مع رقم البند.
 *
 * **اللي بتعمله:** بتعرض إمساك اليوم (الفجر) وإفطار اليوم (المغرب) من محرك المواقيت نفسه،
 * والوقت الباقي على اللي جاي، وتسجّل صيام اليوم في نفس مخزن سجل الصيام المستخدم في التطبيق
 * (`FastLog`)، وبتعدّ سلسلة الأيام، وبتدير **عدّاد فوائت الصيام** (اللي بتزيده أيام العذر
 * المسجّلة في وضع المرض/السجل الخاص)، وبتعرض أقرب الأيام اللي ليها اسم في التقويم.
 *
 * **مفيش فضائل مكتوبة هنا:** أسماء الأيام من `FastPlan` (تواريخ فقط)، والفضائل مكانها مصدر.
 */
class PrayFast : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "صيام اليوم", "إمساك وإفطار وسجل وقضاء")
        col = sc.col
        build()
        return sc.root
    }

    private fun streak(): Int {
        var n = 0
        var d = LocalDate.now()
        for (i in 0 until 400) {
            if (FastLog.has(ctx0, d.toString())) n++ else break
            d = d.minusDays(1)
        }
        return n
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        val prefs = Prefs(ctx)
        col.addView(B2.t(ctx, "صيام اليوم", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "إمساك وإفطار وسجل وقضاء", 11f, B2.SUB, center = true))
        col.addView(B2.t(ctx, B2.dateLine(ctx), 11f, B2.SUB, center = true))

        val today = LocalDate.now()
        val t = com.daftari.app.prayer.PrayerEngine.timesFor(prefs, today)
        val fajr = t[PK.FIVE[0]]
        val maghrib = t[PK.FIVE[3]]
        val nowMs = System.currentTimeMillis()

        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        if (fajr != null && maghrib != null) {
            val fajrMs = com.daftari.app.prayer.PrayerEngine.dateWithOffset(prefs, PK.FIVE[0], fajr).time
            val maghribMs = com.daftari.app.prayer.PrayerEngine.dateWithOffset(prefs, PK.FIVE[3], maghrib).time
            card.addView(B2.statRow(ctx, "الإمساك (الفجر)", com.daftari.app.prayer.PrayerEngine.fmt(prefs, PK.FIVE[0], fajr), big = true))
            card.addView(B2.statRow(ctx, "الإفطار (المغرب)", com.daftari.app.prayer.PrayerEngine.fmt(prefs, PK.FIVE[3], maghrib), big = true))
            val nextMs = if (nowMs < fajrMs) fajrMs else if (nowMs < maghribMs) maghribMs else fajrMs
            val label = if (nowMs < fajrMs) "باقي على الإمساك" else if (nowMs < maghribMs) "باقي على الإفطار" else "النهارده خلص"
            card.addView(B2.t(ctx, label + " · " + PK.dur(ctx, ((nextMs - nowMs) / 60000L).toInt()), 13f, B2.INK, bold = true, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setPadding(0, B2.dp(ctx, 6), 0, 0)
            })
            card.addView(B2.t(ctx, "الأوقات من محرك الأذان نفسه: " + com.daftari.app.prayer.PrayerEngine.cityLabel(prefs), 10.5f, B2.MUTED, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        } else {
            card.addView(B2.t(ctx, "تعذّر حساب أوقات اليوم — راجع إعدادات المدينة", 12f, B2.GOLD_INK))
        }

        col.addView(B2.section(ctx, "سجل اليوم", onDark = true))
        val logged = FastLog.has(ctx, today.toString())
        val lCard = B2.card(ctx, 12, 10, 14)
        col.addView(lCard)
        val row = B2.row(ctx, GlyphKind.CHECK, "صمت النهارده",
            if (logged) "مسجّل — اضغط للتراجع" else "اضغط لتسجيل صيام اليوم",
            chip = if (logged) "✓" else "", chipDark = logged)
        row.setOnClickListener {
            FastLog.toggle(ctx, today.toString())
            build()
        }
        lCard.addView(row)
        PK.hr(ctx, lCard, 6, 4)
        lCard.addView(B2.statRow(ctx, "سلسلة الأيام", PK.n(ctx, streak()) + " يوم", big = true))

        col.addView(B2.section(ctx, "فوائت الصيام", onDark = true))
        val qCard = B2.card(ctx, 12, 10, 14)
        col.addView(qCard)
        val q = prefs.qadaFasts
        val qRow = PK.hrow(ctx).apply { setPadding(0, B2.dp(ctx, 4), 0, B2.dp(ctx, 4)) }
        qRow.addView(B2.t(ctx, "أيام صيام عليّ", 13f, B2.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        val minus = B2.t(ctx, "−", 16f, B2.INK, bold = true, center = true).apply {
            contentDescription = "إنقاص فائت يوم"
            background = B2.round(ctx, B2.CARD_IN, 9)
            layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 28), B2.dp(ctx, 28))
            isClickable = true
            setOnClickListener { prefs.qadaFasts = (q - 1).coerceAtLeast(0); build() }
        }
        val plus = B2.t(ctx, "+", 16f, B2.TITLE, bold = true, center = true).apply {
            contentDescription = "إضافة فائت يوم"
            background = B2.round(ctx, B2.NAVY, 9, 1, B2.GOLD)
            layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 28), B2.dp(ctx, 28))
            isClickable = true
            setOnClickListener { prefs.qadaFasts = q + 1; build() }
        }
        qRow.addView(minus)
        qRow.addView(B2.t(ctx, PK.n(ctx, q), 16f, B2.INK, bold = true, center = true), LinearLayout.LayoutParams(B2.dp(ctx, 46), -2))
        qRow.addView(plus)
        qCard.addView(qRow)
        qCard.addView(B2.t(ctx, "العدّاد بيزيد تلقائيًا بأيام العذر المسجّلة في «وضع المرض» و«السجل».", 10.5f, B2.MUTED))

        col.addView(B2.section(ctx, "أقرب أيام ليها اسم في التقويم", onDark = true))
        val dCard = B2.card(ctx, 12, 8, 14)
        col.addView(dCard)
        var shown = 0
        var d = today
        while (shown < 5 && d.isBefore(today.plusDays(70))) {
            val day = com.daftari.app.tools.FastPlan.labels(d, com.daftari.app.tools.Hijri.fields(d))
            if (day.labels.isNotEmpty() || day.banned) {
                dCard.addView(B2.row(ctx, GlyphKind.MOON, U.gregorian(d, false),
                    if (day.banned) "لا يُصام" else day.labels.joinToString("، "),
                    chip = if (day.banned) "ممنوع" else "", chipDark = false))
                shown++
            }
            d = d.plusDays(1)
        }
        if (shown == 0) dCard.addView(B2.t(ctx, "مفيش أيام مسمّاة في السبعين يوم الجايين", 11.5f, B2.MUTED))
        dCard.addView(B2.t(ctx, "التواريخ محسوبة بالتقويم الهجري، وقد تختلف بالرؤية بيوم. مفيش فضائل مكتوبة هنا.", 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })

        col.addView(B2.note(ctx, "السجل بيحفظ الأيام اللي إنت سجّلتها بس. الشاشة ما بتحكمش على صحة الصيام ولا بتفتي في القضاء."))
    }
}
