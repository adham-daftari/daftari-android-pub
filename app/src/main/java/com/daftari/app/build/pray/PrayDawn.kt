package com.daftari.app.build.pray

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.data.Prefs
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/**
 * حساب فلكي بحت لموضع الشمس — بلا أي حكم شرعي.
 *
 * المعادلات هي معادلات NOAA التقريبية المعروفة (زاوية الساعة + الميل + معادلة الزمن)،
 * ومخرجاتها **زاوية الشمس عن الأفق**، مش «وقت الفجر الشرعي». الشاشة بتعرض زوايا الشفق
 * (١٨° · ١٩٫٥° · ١٧٫٥° · ١٥° · ١٢°) والمستخدم/المصدر هو اللي بيحدد أي زاوية بتوافق
 * طريقة الحساب المعتمدة. مفيش زاوية «صح» مكتوبة هنا من عندنا.
 */
object Sun {
    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)

    /** ميل الشمس (درجات) ومعادلة الزمن (دقايق) — تقريب NOAA. */
    fun declEq(doy: Int, hour: Double): Pair<Double, Double> {
        val g = 2.0 * Math.PI / 365.0 * (doy - 1 + (hour - 12.0) / 24.0)
        val eq = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
        val decl = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) +
            0.000907 * sin(2 * g) - 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        return deg(decl) to eq
    }

    /** ارتفاع الشمس بالدرجات عند دقيقة محلية معيّنة. */
    fun altitude(lat: Double, lon: Double, tzHours: Double, doy: Int, minuteOfDay: Int): Double {
        val de = declEq(doy, minuteOfDay / 60.0)
        val solar = minuteOfDay + de.second + 4.0 * lon - 60.0 * tzHours
        val ha = (solar - 720.0) / 4.0
        val sinAlt = sin(rad(lat)) * sin(rad(de.first)) + cos(rad(lat)) * cos(rad(de.first)) * cos(rad(ha))
        return deg(asin(sinAlt.coerceIn(-1.0, 1.0)))
    }

    /** أول دقيقة الشمس تعبر فيها زاوية معيّنة صباحًا، أو آخر دقيقة تعبرها مساءً. */
    fun crossing(lat: Double, lon: Double, tzHours: Double, doy: Int, angle: Double, morning: Boolean): Int? {
        var prev = altitude(lat, lon, tzHours, doy, 0)
        for (m in 1..1440) {
            val cur = altitude(lat, lon, tzHours, doy, m % 1440)
            if (morning && prev < angle && cur >= angle) return m
            if (!morning && prev >= angle && cur < angle) return m - 1
            prev = cur
        }
        return null
    }

    /** أعلى ارتفاع للشمس في اليوم (عند الزوال) — تقريب كافٍ للعرض. */
    fun noonAltitude(lat: Double, doy: Int): Double = 90.0 - abs(lat - declEq(doy, 12.0).first)
}

/** منحنى ارتفاع الشمس على مدار اليوم، بعلامات على زوايا الشفق. */
class SkyCurve(ctx: Context, private val lat: Double, private val lon: Double, private val tz: Double, private val doy: Int) : View(ctx) {
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = B2.dp(context, 2).toFloat() }
    private val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = B2.dp(context, 1).toFloat() }
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val top = -30.0
        val bottom = 90.0
        fun yOf(alt: Double) = (h * (bottom - alt) / (bottom - top)).toFloat()

        mark.color = 0x33C9A227
        for (a in intArrayOf(-18, -12, 0)) canvas.drawLine(0f, yOf(a.toDouble()), w, yOf(a.toDouble()), mark)

        line.color = B2.GOLD
        path.reset()
        for (x in 0..w.toInt()) {
            val m = (x * 1440 / Math.max(1, w.toInt())).coerceIn(0, 1439)
            val alt = Sun.altitude(lat, lon, tz, doy, m)
            if (x == 0) path.moveTo(x.toFloat(), yOf(alt)) else path.lineTo(x.toFloat(), yOf(alt))
        }
        canvas.drawPath(path, line)

        mark.color = 0xFFC9A227.toInt()
        val fajr = Sun.crossing(lat, lon, tz, doy, -18.0, true)
        if (fajr != null) canvas.drawLine(w * fajr / 1440f, 0f, w * fajr / 1440f, h, mark)
    }
}

/**
 * ITM-0502 — مرصد الفجر والشفق.
 *
 * بيعرض ارتفاع الشمس على مدار اليوم، ووقت عبورها لزوايا الشفق المعروفة، محسوبة من
 * إحداثيات المكان المختار في التطبيق نفسه (نفس اللي الأذان بيستخدمها) — يعني تقدر تشوف
 * الفرق بين الزوايا في مكانك وتاريخك، وتعرف ليه الطرق بتختلف.
 *
 * **مفيش فتوى هنا:** الجدول بيقول «زاوية كذا = وقت كذا». أي زاوية هي «فجر» دي مسألة
 * طريقة حساب معتمدة، والشاشة بتحيلك على طريقة الحساب اللي في إعداداتك.
 */
class PrayDawn : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        val sc = B2.screen(ctx, "مرصد الفجر والشفق", "زوايا الشمس في مكانك، بالأرقام")
        val col = sc.col
        val today = LocalDate.now()
        val doy = today.dayOfYear
        val tz = com.daftari.app.prayer.PrayerEngine.zoneOf(prefs).rules.getOffset(java.time.Instant.now()).totalSeconds / 3600.0

        val card = B2.card(ctx, 12, 10, 14)
        col.addView(card)
        card.addView(B2.t(ctx, "ارتفاع الشمس النهارده", 13f, B2.INK, bold = true))
        card.addView(B2.t(ctx, prefs.cityName + " · " + String.format(java.util.Locale.ROOT, "%.4f", prefs.lat) + " , " + String.format(java.util.Locale.ROOT, "%.4f", prefs.lon), 11f, B2.MUTED))
        card.addView(SkyCurve(ctx, prefs.lat, prefs.lon, tz, doy), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 130)).apply {
            topMargin = B2.dp(ctx, 8)
        })
        card.addView(B2.t(ctx, "الخطوط الرقيقة = 18° و12° تحت الأفق والصفر · أعلى نقطة = الزوال · الخط الأحمر = عبور 18° صباحًا", 10.5f, B2.MUTED))
        card.addView(B2.t(ctx, "زوال اليوم: ارتفاع " + PK.n(ctx, Math.round(Sun.noonAltitude(prefs.lat, doy)).toInt()) + "°", 11.5f, B2.INK).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })

        col.addView(B2.section(ctx, "عبور زوايا الشفق", onDark = true))
        val tCard = B2.card(ctx, 12, 10, 14)
        col.addView(tCard)
        PK.tableHead(ctx, tCard, listOf("الزاوية", "صباحًا", "مساءً", "المدة"))
        for (angle in doubleArrayOf(-18.0, -19.5, -17.5, -15.0, -12.0, -0.833)) {
            val am = Sun.crossing(prefs.lat, prefs.lon, tz, doy, angle, true)
            val pm = Sun.crossing(prefs.lat, prefs.lon, tz, doy, angle, false)
            val label = if (angle == -0.833) "الأفق (شروق/غروب)" else PK.n(ctx, Math.round(-angle).toInt()) + "° تحت الأفق"
            val amS = if (am == null) "—" else hm(am)
            val pmS = if (pm == null) "—" else hm(pm)
            val span = if (am != null && pm != null) PK.dur(ctx, pm - am) else "—"
            PK.tableRow(ctx, tCard, listOf(label, amS, pmS, span))
        }
        tCard.addView(B2.t(ctx, "الزوايا دي حساب فلكي. أي واحدة توافق «الفجر» بيرجع لطريقة الحساب المعتمدة، مش للشاشة.", 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })

        col.addView(B2.section(ctx, "طريقة الأذان عندك"))
        val mCard = B2.card(ctx, 12, 10, 14)
        col.addView(mCard)
        val t = com.daftari.app.prayer.PrayerEngine.timesFor(prefs, today)
        for (p in listOf(PK.FIVE[0], PK.SHURUQ, PK.FIVE[3], PK.FIVE[4])) {
            val d = t[p] ?: continue
            mCard.addView(B2.statRow(ctx, p + " (طريقة الأذان)", com.daftari.app.prayer.PrayerEngine.fmt(prefs, p, d)))
        }
        mCard.addView(B2.t(ctx, "الطريقة: " + com.daftari.app.prayer.PrayerEngine.methodLabel(prefs.method), 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })

        val nav = PK.hrow(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        }
        PK.addW(nav, B2.button(ctx, "دفتر الرصد") {
            try { com.daftari.app.tools.T.push(this, PrayDawnLog()) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, 1f, 0)
        PK.addW(nav, B2.button(ctx, "المواقيت", primary = false) {
            try { com.daftari.app.tools.T.push(this, com.daftari.app.prayer.PrayerFragment()) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, 1f, 8)
        col.addView(nav)

        col.addView(B2.note(ctx, "الحساب تقريب NOAA: زاوية الساعة + ميل الشمس + معادلة الزمن، بدقة دقيقة واحدة تقريبًا. مش بديل عن رؤية الهلال ولا عن طريقة حساب معتمدة."))
        return sc.root
    }

    private fun hm(mins: Int): String {
        val m = ((mins % 1440) + 1440) % 1440
        return PK.ns(requireContext(), String.format(java.util.Locale.ROOT, "%02d:%02d", m / 60, m % 60))
    }
}
