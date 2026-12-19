package com.daftari.app.ui.design

import android.content.Context
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import java.time.LocalDate
import java.util.Calendar

/**
 * تبديل الوضع الليلي بالوقت (١٦ ديسمبر ٢٠٢٦).
 *
 * القواعد:
 * - **اختيار المستخدم الصريح يفوز دايمًا**: `Prefs.themeMode` = 1 نهاري · 2 ليلي → مفيش جدول.
 * - **حسب النظام (0)**: المرحلة بتتحدد من **الشروق** (بداية النهار) و**المغرب** (بداية الليل)
 *   من [PrayerEngine]، ولو المواقيت مش متاحة (مفيش موقع) بنرجع لساعة الحائط ٠٦:٠٠/١٨:٠٠.
 * - **مرحلتين بس** (نهار/ليل) — الباليت فيها باليتتين مش ٨.
 * - **التلاشي ٣٠ دقيقة** حول كل حد، وعلى **خلفية الصفحة بس** ([windowBackground]).
 */
object NightMode {

    /** مدة التلاشي حول نقطة التبديل. */
    const val FADE_MS = 30L * 60L * 1000L

    /** ألوان الخلفية من الموارد: نهاري cream · ليلي #12100E. */
    private const val DAY_BG = 0xFFFAF7F1.toInt()
    private const val NIGHT_BG = 0xFF12100E.toInt()

    /** هل المستخدم مختار وضع صريح؟ (1 نهاري · 2 ليلي · 0 حسب النظام) */
    fun explicitMode(ctx: Context): Int = try { Prefs(ctx).themeMode.coerceIn(0, 2) } catch (e: Throwable) { 0 }

    /** حدود النهار بالمللي: (الشروق، المغرب) — مع fallback لو مفيش مواقيت. */
    fun bounds(ctx: Context, nowMs: Long): Pair<Long, Long> {
        val day = try {
            val p = Prefs(ctx)
            val d = LocalDate.now()
            val t = PrayerEngine.timesFor(p, d)
            val rise = t["الشروق"]?.time
            val maghrib = t["المغرب"]?.time
            if (rise != null && maghrib != null && rise > 0 && maghrib > rise) rise to maghrib else null
        } catch (e: Throwable) { null }
        if (day != null) return day
        val c = Calendar.getInstance().apply { timeInMillis = nowMs }
        val midnight = c.clone() as Calendar
        midnight.set(Calendar.HOUR_OF_DAY, 0); midnight.set(Calendar.MINUTE, 0)
        midnight.set(Calendar.SECOND, 0); midnight.set(Calendar.MILLISECOND, 0)
        val base = midnight.timeInMillis
        return (base + 6 * 3600_000L) to (base + 18 * 3600_000L)
    }

    /**
     * نسبة الليل ٠٫٠ (نهار كامل) → ١٫٠ (ليل كامل)، بتلاشي ٣٠ دقيقة حول الحدين.
     * الاختيار الصريح بيرجّع ٠ أو ١ على طول.
     */
    fun fraction(ctx: Context, nowMs: Long): Float {
        when (explicitMode(ctx)) {
            1 -> return 0f
            2 -> return 1f
        }
        val (rise, maghrib) = bounds(ctx, nowMs)
        // الشروق: الليل→النهار · المغرب: النهار→الليل
        if (nowMs >= maghrib - FADE_MS / 2 && nowMs <= maghrib + FADE_MS / 2) {
            return ((nowMs - (maghrib - FADE_MS / 2)).toFloat() / FADE_MS).coerceIn(0f, 1f)
        }
        if (nowMs >= rise - FADE_MS / 2 && nowMs <= rise + FADE_MS / 2) {
            return 1f - ((nowMs - (rise - FADE_MS / 2)).toFloat() / FADE_MS).coerceIn(0f, 1f)
        }
        val isDay = nowMs in rise..maghrib
        return if (isDay) 0f else 1f
    }

    /** لون خلفية الصفحة للحظة دي (تلاشي خطي بين لون النهار والليل). */
    fun windowBackground(ctx: Context, nowMs: Long): Int {
        val f = fraction(ctx, nowMs)
        if (f <= 0f) return DAY_BG
        if (f >= 1f) return NIGHT_BG
        // قناة قناة: نفس النسبة على الأحمر والأخضر والأزرق
        fun mix(shift: Int): Int {
            val d = (DAY_BG shr shift) and 0xFF; val n = (NIGHT_BG shr shift) and 0xFF
            return (d + ((n - d) * f)).toInt().coerceIn(0, 255)
        }
        return android.graphics.Color.argb(255, mix(16), mix(8), mix(0))
    }
}
