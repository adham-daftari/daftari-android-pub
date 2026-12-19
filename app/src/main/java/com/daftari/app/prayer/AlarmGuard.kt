package com.daftari.app.prayer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.daftari.app.CrashGuard
import com.daftari.app.data.Prefs

/**
 * مكان واحد لجدولة أي منبّه في التطبيق.
 *
 * المشكلة اللي الملف ده اتولد عشانها: على أندرويد ١٤+ (والأجهزة اللي بيشيل المصنّع فيها الصلاحية)
 * `SCHEDULE_EXACT_ALARM` مش بتتمنح تلقائيًا، و`setExactAndAllowWhileIdle` بترمي `SecurityException`.
 * كان فيه ٩ مواضع جدولة، ٦ منهم بيلقطوا الاستثناء في `catch` فاضي — **فالمنبّه بيتلغي في صمت
 * والمستخدم فاكر إن الأذان متظبط**.
 *
 * الحل هنا:
 * - `USE_EXACT_ALARM` في المانيفست (اتضافت) بتخلي الصلاحية ممنوحة على ٣٣+ من غير تدخّل.
 * - لو مش ممنوحة لأي سبب، بنستخدم `setAndAllowWhileIdle` **التقريبي** بدل ما نلغي.
 *   دقة ±١٥ دقيقة أحسن من صفر.
 * - الحالة بتتسجّل في `Prefs.exactAlarmBlocked` عشان الشاشة تقول للمستخدم.
 */
object AlarmGuard {

    /** الصلاحية ممنوحة؟ على أقل من ٣١ مفيش صلاحية أصلًا والجدولة الدقيقة مسموحة. */
    fun canExact(ctx: Context): Boolean = try {
        if (Build.VERSION.SDK_INT >= 31) {
            ctx.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
        } else true
    } catch (e: Throwable) { true }

    /**
     * بتحط المنبّه بالظبط لو مسموح، وإلا تقريبي. بترجّع true لو المنبّه اتحط بأي دقة.
     * `label` للسجل بس.
     */
    fun set(ctx: Context, am: AlarmManager?, at: Long, pi: PendingIntent, label: String): Boolean {
        if (am == null) return false
        val exact = canExact(ctx)
        try {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            mark(ctx, exact)
            try { Prefs(ctx).alarmHardFail = false } catch (e: Throwable) { CrashGuard.log(e) }
            if (!exact) Log.w("AlarmGuard", "منبّه تقريبي (الصلاحية مقفولة): $label")
            return true
        } catch (e: SecurityException) {
            // الصلاحية اتسحبت بين الفحص والنداء (أو المصنّع بيرفض). التقريبي آخر خط.
            Log.w("AlarmGuard", "الجدولة الدقيقة فشلت لـ$label: ${e.message}")
            return try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                mark(ctx, false)
                true
            } catch (x: Throwable) {
                CrashGuard.log(x)
                mark(ctx, false)
                // الاتنين فشلوا: المنبّه مش موجود خالص. المستخدم لازم يعرف، مش يتسجل في اللوج بس.
                markHardFail(ctx, label)
                false
            }
        } catch (e: Throwable) {
            CrashGuard.log(e)
            mark(ctx, false)
            markHardFail(ctx, label)
            return false
        }
    }

    private fun markHardFail(ctx: Context, label: String) {
        try {
            Log.w("AlarmGuard", "المنبّه ما اتسجّلش خالص: $label")
            Prefs(ctx).alarmHardFail = true
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** الشاشة تسأل: في منبّه فشل فشل كامل؟ بيتشال أول جدولة ناجحة. */
    fun hardFailed(ctx: Context): Boolean = try { Prefs(ctx).alarmHardFail } catch (e: Throwable) { false }

    fun clearHardFail(ctx: Context) { try { Prefs(ctx).alarmHardFail = false } catch (e: Throwable) { CrashGuard.log(e) } }

    private fun mark(ctx: Context, exact: Boolean) {
        try { Prefs(ctx).exactAlarmBlocked = !exact } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** الشاشة تسأل: أعرض الكارت؟ بيرجّع false لو الصلاحية بقت ممنوحة فعلًا. */
    fun blocked(ctx: Context): Boolean = try { !canExact(ctx) } catch (e: Throwable) { false }

    /** شاشة النظام اللي بتسمح بالمنبّهات الدقيقة، أو إعدادات التطبيق على الأجهزة الأقدم. */
    fun requestIntent(ctx: Context): Intent? = try {
        if (Build.VERSION.SDK_INT >= 31)
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName))
        else null
    } catch (e: Throwable) { null }
}
