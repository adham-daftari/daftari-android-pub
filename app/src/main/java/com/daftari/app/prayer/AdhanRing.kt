package com.daftari.app.prayer

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import com.daftari.app.CrashGuard
import com.daftari.app.DaftariApp
import com.daftari.app.data.Prefs

/**
 * ١٩ ديسمبر ٢٠٢٦ — سياسة صوت الأذان (قرار صاحبه، وعكس القرار اللي قبله).
 *
 * الأذان **بيحترم الصامت وعدم الإزعاج**: الشاشة الكاملة بتظهر والإشعار بيتسجّل،
 * لكن **الصوت مابيشتغلش** لو الموبايل مكتوم/اهتزاز أو على DND.
 * السبب: واحد في اجتماع أو جنبه حد نايم — الأذان اللي بيرنّ عليه مش رحمة، مشكلة.
 *
 * اللي عايز السلوك القديم بيفتح الإعداد «الأذان يرن حتى لو الموبايل مكتوم» بنفسه
 * (افتراضي: مقفول). طلب صلاحية عدم الإزعاج بيتفتح **وقت ما يفتح الإعداد**، مش في الاستقبال.
 *
 * القرار في دالة نقية واحدة (`mayRing`) عشان يتختبر بلا جهاز ولا نظام.
 */
object AdhanRing {

    /** مفتاح الإعداد. افتراضي false — يعني الأذان يحترم الصامت. */
    const val KEY = "adhan_ring_silent"

    fun bypassOn(p: Prefs): Boolean = try { p.getB(KEY, false) } catch (e: Throwable) { false }
    fun setBypass(ctx: Context, on: Boolean) { try { Prefs(ctx).putB(KEY, on) } catch (e: Throwable) { CrashGuard.log(e) } }

    /**
     * هل يرنّ الأذان دلوقتي؟
     * @param ringer AudioManager.RINGER_MODE_SILENT / VIBRATE / NORMAL
     * @param filter NotificationManager.INTERRUPTION_FILTER_ALL / PRIORITY / ALARMS / NONE
     * @param bypass إعداد المستخدم: يرن رغم الكتم
     */
    fun mayRing(ringer: Int, filter: Int, bypass: Boolean): Boolean {
        if (bypass) return true
        if (ringer != AudioManager.RINGER_MODE_NORMAL) return false
        return filter == NotificationManager.INTERRUPTION_FILTER_ALL
    }

    fun ringerOf(ctx: Context): Int = try {
        (ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager).ringerMode
    } catch (e: Throwable) { CrashGuard.log(e); AudioManager.RINGER_MODE_NORMAL }

    fun filterOf(ctx: Context): Int = try {
        ctx.getSystemService(NotificationManager::class.java).currentInterruptionFilter
    } catch (e: Throwable) { CrashGuard.log(e); NotificationManager.INTERRUPTION_FILTER_ALL }

    fun mayRingNow(ctx: Context): Boolean = mayRing(ringerOf(ctx), filterOf(ctx), bypassOn(Prefs(ctx)))

    /**
     * سبب الصمت بكلام ينفع يتسجل أو يتعرض. سلسلة فاضية = مفيش مانع.
     * ١٩ ديسمبر ٢٠٢٦: بيجمع **كل** الأسباب مش أولها بس — الصامت وDND ممكن يكونوا
     * الاتنين قافلين، وسطر القرار في اللوج لازم يوريهم الاتنين.
     */
    fun reason(ctx: Context): String = reasonFor(ringerOf(ctx), filterOf(ctx), bypassOn(Prefs(ctx)))

    /**
     * نفس الحكم بس بقيم محقونة — ده اللي بيتختبر في اختبار الوحدة،
     * لأن رنّر الإيموليتور مش بيتغيّر بأمر الشل فحالة «الصامت» مش قابلة للقياس عليه.
     */
    fun reasonFor(ringer: Int, filter: Int, bypass: Boolean): String {
        if (bypass) return ""
        val parts = ArrayList<String>()
        if (ringer != AudioManager.RINGER_MODE_NORMAL) parts.add("الموبايل مكتوم أو على الاهتزاز")
        if (filter != NotificationManager.INTERRUPTION_FILTER_ALL) parts.add("وضع عدم الإزعاج مفعّل")
        return parts.joinToString(" + ")
    }

    /** صلاحية عدم الإزعاج ممنوحة؟ (طلبها بيتفتح من الإعداد بس) */
    fun hasPolicyAccess(ctx: Context): Boolean = try {
        ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
    } catch (e: Throwable) { false }

    /**
     * قنوات الأذان: تفعيل/إلغاء تجاوز عدم الإزعاج. بتتنادى وقت تغيير الإعداد فقط،
     * وبتحتاج صلاحية عدم الإزعاج — من غيرها بترجع false بهدوء وما بتغيّرش حاجة.
     */
    /**
     * مزامنة القنوات مع إعداد الـoverride. ١٩ ديسمبر ٢٠٢٦: كانت بتتنادى من شاشة
     * الإعداد بس، فلو الإعداد اتغيّر من مكان تاني (أو الـprefs اتكتبت مباشرة)
     * القنوات بتفضل على حالها. دلوقتي مسار الاستقبال بيناديها بنفسه.
     */
    fun syncChannels(ctx: Context): Boolean = applyChannels(ctx, bypassOn(Prefs(ctx)))

    fun applyChannels(ctx: Context, bypass: Boolean): Boolean = try {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (bypass && !nm.isNotificationPolicyAccessGranted) false else {
            for (id in listOf(DaftariApp.CH_FULL, DaftariApp.CH_SHORT, DaftariApp.CH_VIBRATE, DaftariApp.CH_VIBRATE_PATTERN)) {
                val ch = nm.getNotificationChannel(id) ?: continue
                ch.setBypassDnd(bypass)
                nm.createNotificationChannel(ch)
            }
            true
        }
    } catch (e: Throwable) { CrashGuard.log(e); false }
}
