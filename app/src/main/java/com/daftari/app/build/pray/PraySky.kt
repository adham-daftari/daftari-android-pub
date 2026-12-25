package com.daftari.app.build.pray

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.data.Prefs
import java.time.LocalDate

/**
 * ITM-0148 — خلفية حيّة بتتغير بحسب الوقت.
 *
 * **اللي بيعمله:** بيقسم اليوم لتمن فترات من مواقيت الصلاة المحسوبة نفسها (فجر · شروق · ضحى ·
 * ظهر · عصر · مغرب · عشاء · ليل)، ولكل فترة تدرّج لوني هادي وزخرفة هندسية بتلف ببطء.
 * **مفيش صورة ولا فيديو ولا إنترنت:** الرسم كله بـCanvas.
 *
 * الحركة بتحترم إعداد «تقليل الحركة» (`Prefs.reduceMotion`): لو شغّال، الزخرفة ثابتة.
 * والألوان مش مأخوذة من مزاج: كل فترة لها لونها المعلن في [Sky.periodOf].
 */
object Sky {
    /** فترات اليوم بترتيبها، وكل فترة ليها بداية منطقية من المواقيت. */
    val PERIODS = listOf("فجر", "شروق", "ضحى", "ظهر", "عصر", "مغرب", "عشاء", "ليل")

    /**
     * الفترة الحالية من دقيقة اليوم + مواقيت اليوم (دقايق).
     * الحدود: الفجر → الشروق → الشروق+٩٠د (الضحى) → الظهر → العصر → المغرب → العشاء → ليل.
     */
    fun periodOf(nowMin: Int, fajr: Int, sunrise: Int, dhuhr: Int, asr: Int, maghrib: Int, isha: Int): String = when {
        nowMin < fajr -> "ليل"
        nowMin < sunrise -> "فجر"
        nowMin < sunrise + 90 -> "شروق"
        nowMin < dhuhr -> "ضحى"
        nowMin < asr -> "ظهر"
        nowMin < maghrib -> "عصر"
        nowMin < isha -> "مغرب"
        else -> "عشاء"
    }

    /** الفترة الحالية من إعدادات الجهاز نفسها — تستخدمها الشاشات اللي عايزة الخلفية بسطر واحد. */
    fun periodNow(ctx: Context): String {
        val prefs = Prefs(ctx)
        val today = LocalDate.now()
        val t = com.daftari.app.prayer.PrayerEngine.timesFor(prefs, today)
        // محرك المواقيت بقى ما بيرجّعش أوقات مخترعة: لو ناقص وقت، مفيش فترة — نرجّع فراغًا
        // بدل ما نحسب 00:00 ونرسم «فجر» في نص الليل.
        if (t.size < 6) return ""
        fun m(p: String): Int = t[p]?.let {
            PK.minutes(ctx, com.daftari.app.prayer.PrayerEngine.dateWithOffset(prefs, p, it).time)
        } ?: 0
        // المفاتيح من المصدر: PK.FIVE = PrayerEngine.FIVE، وPK.SHURUQ = PrayerEngine.PRAYERS[1]
        return periodOf(com.daftari.app.U.nowMinutes(),
            m(PK.FIVE[0]), m(PK.SHURUQ), m(PK.FIVE[1]), m(PK.FIVE[2]), m(PK.FIVE[3]), m(PK.FIVE[4]))
    }

    /** ألوان الفترة: (أعلى التدرّج، أسفله، لون الزخرفة). */
    fun colors(period: String): Triple<Int, Int, Int> = when (period) {
        "ليل" -> Triple(0xFF0A1224.toInt(), 0xFF1B2A4A.toInt(), 0xFF3A4E78.toInt())
        "فجر" -> Triple(0xFF1B2A4A.toInt(), 0xFF6B5B7B.toInt(), 0xFF9C86A8.toInt())
        "شروق" -> Triple(0xFF7A4B4B.toInt(), 0xFFC98B5A.toInt(), 0xFFE7B87A.toInt())
        "ضحى" -> Triple(0xFF9FB6C2.toInt(), 0xFFE8DFC8.toInt(), 0xFFC9A227.toInt())
        "ظهر" -> Triple(0xFFCFE3EA.toInt(), 0xFFF6EFDC.toInt(), 0xFFC9A227.toInt())
        "عصر" -> Triple(0xFFE3C9A0.toInt(), 0xFFF1DFC0.toInt(), 0xFFC08A3E.toInt())
        "مغرب" -> Triple(0xFF8A4A3A.toInt(), 0xFFC97B52.toInt(), 0xFFE0A46A.toInt())
        else -> Triple(0xFF16203A.toInt(), 0xFF2A3A5E.toInt(), 0xFF4A5F8C.toInt())
    }
}

/** الخلفية نفسها: تدرّج + نجمة ثمانية بتلف ببطء. */
class LivingSkyView(ctx: Context, private val period: String, private val animate: Boolean) : View(ctx) {
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()
    private var startedAt = 0L

    override fun onDraw(canvas: Canvas) {
        if (startedAt == 0L) startedAt = System.currentTimeMillis()
        val c = Sky.colors(period)
        bg.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), c.first, c.second, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bg)

        val cx = width / 2f
        val cy = height / 2f
        val r = Math.min(width, height) * 0.36f
        val turn = if (animate) ((System.currentTimeMillis() - startedAt) % 120000L) / 120000.0 * 2 * Math.PI else 0.0
        line.color = c.third
        line.strokeWidth = B2.dp(context, 1).toFloat()
        for (ring in 0..1) {
            path.reset()
            val rr = if (ring == 0) r else r * 0.62f
            val n = 16
            for (i in 0 until n) {
                val rad = if (i % 2 == 0) rr else rr * 0.78f
                val a = i * 2 * Math.PI / n + turn * (if (ring == 0) 1 else -1)
                val x = cx + (rad * Math.cos(a)).toFloat()
                val y = cy + (rad * Math.sin(a)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            canvas.drawPath(path, line)
        }
        if (animate) postInvalidateOnAnimation()
    }
}

/**
 * شاشة الخلفية الحيّة: بتعرض الفترة الحالية بالخلفية بتاعتها، وبتقول كل فترة إمتى بتبدأ.
 * الشاشة دي هي «المكوّن» اللي الشاشة الرئيسية المفروض تستخدمه — الاستخدام في الرئيسية
 * محتاج تعديل في `MoslayHomeFragment` (باتش في `مؤجَّل`).
 */
class PraySky : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        val sc = B2.screen(ctx, "الخلفية الحيّة", "لون اليوم بيتغيّر مع مواقيتك")
        val col = sc.col
        val today = LocalDate.now()
        val t = com.daftari.app.prayer.PrayerEngine.timesFor(prefs, today)
        if (t.size < 6) {
            val note = B2.card(ctx, 12, 12, 14)
            col.addView(note)
            note.addView(B2.t(ctx, "تعذّر حساب مواقيت النهارده في الموقع ده", 13f, B2.GOLD_INK, bold = true))
            note.addView(B2.t(ctx, "الخلفية الحيّة محتاجة المواقيت الستة. مفيش رسم بمواقيت ناقصة.", 11f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })
            return sc.root
        }
        fun min(p: String): Int = t[p]?.let { PK.minutes(ctx, com.daftari.app.prayer.PrayerEngine.dateWithOffset(prefs, p, it).time) } ?: 0
        val fajr = min(PK.FIVE[0]); val sunrise = min(PK.SHURUQ); val dhuhr = min(PK.FIVE[1])
        val asr = min(PK.FIVE[2]); val maghrib = min(PK.FIVE[3]); val isha = min(PK.FIVE[4])
        val now = com.daftari.app.U.nowMinutes()
        val period = Sky.periodOf(now, fajr, sunrise, dhuhr, asr, maghrib, isha)

        val card = B2.card(ctx, 8, 8, 16)
        col.addView(card)
        card.addView(LivingSkyView(ctx, period, !prefs.reduceMotion), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 220)))
        card.addView(B2.t(ctx, "الفترة الحالية: " + period, 15f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setPadding(0, B2.dp(ctx, 8), 0, 0)
        })
        card.addView(B2.t(ctx, if (prefs.reduceMotion) "الحركة متوقفة لأن «تقليل الحركة» شغّال في إعداداتك" else "الزخرفة بتلف دورة كاملة كل دقيقتين — حركة بطيئة", 10.5f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })

        col.addView(B2.section(ctx, "فترات اليوم", onDark = true))
        val pCard = B2.card(ctx, 12, 10, 14)
        col.addView(pCard)
        val starts = listOf("ليل" to 0, "فجر" to fajr, "شروق" to sunrise, "ضحى" to (sunrise + 90),
            "ظهر" to dhuhr, "عصر" to asr, "مغرب" to maghrib, "عشاء" to isha)
        for ((name, startMin) in starts) {
            val on = name == period
            pCard.addView(B2.row(ctx, null, name, hm(startMin), chip = if (on) "الآن" else "", chipDark = on,
                titleColor = if (on) B2.INK else B2.MUTED))
        }
        pCard.addView(B2.t(ctx, "الفترات محسوبة من مواقيت الصلاة على جهازك (" + com.daftari.app.prayer.PrayerEngine.cityLabel(prefs) + "). مفيش وقت مكتوب في الكود.", 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })
        return sc.root
    }

    private fun hm(mins: Int): String {
        val m = ((mins % 1440) + 1440) % 1440
        return PK.ns(requireContext(), String.format(java.util.Locale.ROOT, "%02d:%02d", m / 60, m % 60))
    }
}
