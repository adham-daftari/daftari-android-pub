package com.daftari.app.build.sys

import android.content.Context
import androidx.fragment.app.Fragment

/**
 * بوابة «وضع الضيف» الحقيقية (١٦ ديسمبر ٢٠٢٦).
 *
 * السبيك: «يفتح له المصحف والأذكار والقبلة والمواقيت فقط… ولا يخرج منه إلا برمزك».
 * قبل كده المفاتيح `s139_on` · `s139_hash` · `s139_tries` كانت بتتحفظ ومفيش أي حد
 * بيقراها، فالقفل كان وعد من غير بوابة. البوابة دي بتقراها في نقطة العبور الوحيدة
 * `MainActivity.show()` — كل شاشة في التطبيق بتعدّي من هناك.
 *
 * التصميم: قايمة سماح صريحة بأسماء الكلاسات الكاملة (مش بحث بالنص) — البوابة اللي
 * بتسرّب أسوأ من مفيش بوابة. أي شاشة مش في القايمة بتطلب الرمز.
 */
object GuestGate {

    const val MAX_TRIES = 5

    /** الشاشات المسموحة في وضع الضيف: مصحف · أذكار · قبلة · مواقيت (+ الرئيسية وشاشة الإدارة). */
    private val ALLOWED = setOf(
        "com.daftari.app.quran.MushafFragment",
        "com.daftari.app.library.AdhkarBabScreen",
        "com.daftari.app.library.Adhkar2Screen",
        "com.daftari.app.build.blk4.B4Adhkar",
        "com.daftari.app.tools.QiblaScreen",
        "com.daftari.app.prayer.PrayerFragment",
        "com.daftari.app.prayer.PrayerPlusFragment",
        "com.daftari.app.ui.home.MoslayHomeFragment",
        "com.daftari.app.build.sys.Sys139"
    )

    private fun sp(c: Context) = c.getSharedPreferences("daftari_sys", Context.MODE_PRIVATE)

    fun isOn(c: Context): Boolean = try { sp(c).getBoolean("s139_on", false) } catch (e: Throwable) { false }

    fun tries(c: Context): Int = try { sp(c).getInt("s139_tries", 0) } catch (e: Throwable) { 0 }

    fun hash(s: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    fun matches(c: Context, code: String): Boolean {
        val saved = try { sp(c).getString("s139_hash", "") ?: "" } catch (e: Throwable) { "" }
        return saved.isNotBlank() && saved == hash(code)
    }

    fun allowed(f: Fragment): Boolean = ALLOWED.contains(f.javaClass.name)

    /** مرحلة التهدئة: كل ٥ محاولات فاشلة بترفع المرحلة، والمرحلة بتحدد مدة القفل. */
    fun stage(c: Context): Int = try { sp(c).getInt("s139_stage", 0) } catch (e: Throwable) { 0 }

    /** مدة التهدئة بالمللي حسب المرحلة: ٣٠ ثانية → ٥ دقايق → ساعة (وسقف عند ساعة). */
    private fun lockMs(stage: Int): Long = when (stage) {
        0, 1 -> 30_000L
        2 -> 300_000L
        else -> 3_600_000L
    }

    fun lockUntil(c: Context): Long = try { sp(c).getLong("s139_lock_until", 0L) } catch (e: Throwable) { 0L }

    /** الباقي من التهدئة بالمللي (صفر = مش مقفول). */
    fun lockedFor(c: Context): Long = (lockUntil(c) - System.currentTimeMillis()).coerceAtLeast(0L)

    /**
     * محاولة فاشلة: العداد بيزيد، ولما يوصل ٥ بيقفل بتهدئة محفوظة في الـprefs —
     * فإعادة تشغيل التطبيق مش بترجّع المحاولات (الثغرة اللي كانت: إعادة التشغيل كانت
     * بترجّع الخمس محاولات، فالقفل مالوش معنى).
     * بترجّع (العداد الحالي، وقت فك القفل).
     */
    fun recordFail(c: Context): Pair<Int, Long> {
        val n = tries(c) + 1
        if (n < MAX_TRIES) {
            try { sp(c).edit().putInt("s139_tries", n).apply() } catch (e: Throwable) { }
            return n to 0L
        }
        val st = (stage(c) + 1).coerceAtMost(3)
        val until = System.currentTimeMillis() + lockMs(st)
        try {
            sp(c).edit().putInt("s139_tries", 0).putInt("s139_stage", st).putLong("s139_lock_until", until).apply()
        } catch (e: Throwable) { }
        return MAX_TRIES to until
    }

    fun unlock(c: Context) {
        try {
            sp(c).edit().putBoolean("s139_on", false).putInt("s139_tries", 0)
                .putInt("s139_stage", 0).putLong("s139_lock_until", 0L).apply()
        } catch (e: Throwable) { }
    }
}
