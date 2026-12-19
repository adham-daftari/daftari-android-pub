package com.daftari.app.prayer

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import com.daftari.app.CrashGuard

/**
 * ITM-0202 — نمط اهتزاز مختلف لكل صلاة.
 *
 * قناة الإشعار بتحدد نمط واحد لكل قناة، ومش ممكن يختلف من إشعار لإشعار،
 * فالنمط المختلف لكل صلاة لازم يتبعت من الـVibrator مباشرة.
 *
 * النمط هنا علامة على الصلاة، مش محتوى شرعي: مجرد إيقاع. الأرقام بالمللي ثانية
 * وبتتبع شكل createWaveform: [سكون، اهتزاز، سكون، اهتزاز…]، و-1 معناه مرة واحدة.
 */
object AdhanHaptics {

    const val FAJR = "الفجر"
    const val DHUHR = "الظهر"
    const val ASR = "العصر"
    const val MAGHRIB = "المغرب"
    const val ISHA = "العشاء"

    /** المفتاح الداخلي للصلاة: عربي كما هو في PrayerEngine، وإنجليزي لو جاء من مكان تاني. */
    fun key(prayer: String): String {
        val p = prayer.trim().lowercase()
        return when {
            p.contains("فجر") || p.contains("fajr") -> "fajr"
            p.contains("ظهر") || p.contains("dhuhr") || p.contains("zuhr") -> "dhuhr"
            p.contains("عصر") || p.contains("asr") -> "asr"
            p.contains("مغرب") || p.contains("maghrib") -> "maghrib"
            p.contains("عشاء") || p.contains("isha") -> "isha"
            else -> "other"
        }
    }

    /**
     * إيقاع كل صلاة — خمسة إيقاعات مختلفة، كل واحد يتعرف من غير ما تبص للشاشة:
     * الفجر أطول وأثقل، الظهر مرتين، العصر تلاتة، المغرب قصير بعده طويل، العشاء واحد طويل.
     */
    fun pattern(prayer: String): LongArray = when (key(prayer)) {
        "fajr" -> longArrayOf(0, 700, 250, 700)
        "dhuhr" -> longArrayOf(0, 200, 140, 200)
        "asr" -> longArrayOf(0, 180, 120, 180, 120, 180)
        "maghrib" -> longArrayOf(0, 200, 140, 700)
        "isha" -> longArrayOf(0, 900)
        else -> longArrayOf(0, 400)
    }

    /** يهزّ الجهاز بنمط الصلاة. بيرجع false لو مفيش هزّاز أو حصل خطأ — من غير ما يوقع التطبيق. */
    fun vibrate(ctx: Context, prayer: String): Boolean = try {
        val v = ctx.getSystemService(Vibrator::class.java)
        if (v == null || !v.hasVibrator()) false
        else {
            val p = pattern(prayer)
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(p, -1))
            else @Suppress("DEPRECATION") v.vibrate(p, -1)
            true
        }
    } catch (e: Throwable) { CrashGuard.log(e); false }
}
