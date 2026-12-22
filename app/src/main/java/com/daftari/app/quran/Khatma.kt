package com.daftari.app.quran

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.daftari.app.CrashGuard
import com.daftari.app.MainActivity
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs

/**
 * ختمة عند فتح القفل: عند كل فتح للقفل يظهر إشعار بالآية التالية بالترتيب (الفاتحة ... الناس)،
 * ثم التالية عند الفتح التالي، حتى تكتمل الختمة ثم تبدأ التي بعدها. التقدم محفوظ ويبقى بعد إعادة التشغيل.
 */
object Khatma {
    const val CH_AYAH = "khatma_ayah"; const val CH_SVC = "khatma_svc"
    const val NID_AYAH = 5501; const val NID_SVC = 5502
    const val TOTAL = 6236

    /** الموضع التالي بعد (s,a)؛ والثاني true لو كانت (s,a) آخر آية في المصحف */
    fun after(s: Int, a: Int): Pair<Pair<Int, Int>, Boolean> {
        val n = QuranDb.SURA_AYAH_COUNTS[s - 1]
        return when {
            a < n -> (s to a + 1) to false
            s < com.daftari.app.quran.QuranDb.SURA_NAMES.size -> (s + 1 to 1) to false
            else -> (1 to 1) to true
        }
    }
    fun indexOf(s: Int, a: Int): Int { var i = 0; for (k in 0 until s - 1) i += QuranDb.SURA_AYAH_COUNTS[k]; return i + a }  // عدد الآيات حتى هذه الآية شاملةً

    /** يُظهر آية الدور الحالي ويقدّم المؤشر. يرجع الموضع الذي عُرض. */
    @Synchronized fun onUnlock(ctx: Context, advance: Boolean = true): Pair<Int, Int> {
        val p = Prefs(ctx)
        var s = p.khatmaSura.coerceIn(1, 114); var a = p.khatmaAyah
        if (a < 1 || a > QuranDb.SURA_AYAH_COUNTS[s - 1]) a = 1
        val text = QuranDb.ayahs(ctx, s).firstOrNull { it.first == a }?.second ?: ""
        val shown = p.khatmaCard && AyahCard.showOverlay(ctx, s, a, text, p.khatmaCount + 1)
        if (!shown) postAyah(ctx, s, a, text, p)
        if (advance) {
            val (nx, done) = after(s, a)
            p.khatmaSura = nx.first; p.khatmaAyah = nx.second; p.khatmaShown = p.khatmaShown + 1
            if (done) p.khatmaCount = p.khatmaCount + 1
        }
        return s to a
    }

    private fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_AYAH, "آية الختمة عند فتح القفل", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null); enableVibration(false); description = "آية جديدة بالترتيب كل مرة تفتح فيها القفل" })
        nm.createNotificationChannel(NotificationChannel(CH_SVC, "تشغيل ورد الختمة", NotificationManager.IMPORTANCE_MIN).apply {
            setSound(null, null); description = "إشعار صغير دائم يُبقي خدمة الختمة تعمل" })
    }

    private fun postAyah(ctx: Context, s: Int, a: Int, text: String, p: Prefs) {
        channels(ctx)
        val idx = indexOf(s, a)
        val pi = PendingIntent.getActivity(ctx, 55, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = "سورة " + QuranDb.SURA_NAMES[s - 1] + " ﴿" + U.ayahNum(a) + "﴾"   // قرار ٦:٤٧م
        val sub = "الختمة " + U.digits("${p.khatmaCount + 1}") + " • " + U.digits("$idx") + " من " + U.digits("$TOTAL")
        val ci = Intent(ctx, AyahCardActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("s", s).putExtra("a", a).putExtra("t", text).putExtra("c", p.khatmaCount + 1)
        val fsi = PendingIntent.getActivity(ctx, 57, ci, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(ctx, CH_AYAH).setSmallIcon(R.drawable.ic_quran).setContentTitle(title)
            .setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text).setSummaryText(sub)).setSubText(sub)
            .setProgress(TOTAL, idx, false).setAutoCancel(true).setContentIntent(pi).setCategory(NotificationCompat.CATEGORY_REMINDER).setPriority(NotificationCompat.PRIORITY_HIGH)
        if (p.khatmaCard) b.setFullScreenIntent(fsi, true)
        try { com.daftari.app.tools.NotifActions.add(ctx, b, NID_AYAH, title, text, "wird", "قرأت وردي", CH_AYAH) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        val n: Notification = b.build()
        ctx.getSystemService(NotificationManager::class.java).notify(NID_AYAH, n)
    }

    fun start(ctx: Context): Boolean = try {
        channels(ctx); ContextCompat.startForegroundService(ctx, Intent(ctx, KhatmaService::class.java)); true
    } catch (e: Throwable) { CrashGuard.log(e); false }
    fun stop(ctx: Context) { try { ctx.stopService(Intent(ctx, KhatmaService::class.java)) } catch (e: Throwable) { CrashGuard.log(e) } }
    /** يعيد تشغيل الخدمة لو كان الورد مفعّلًا (بعد الإقلاع أو فتح التطبيق) */
    fun ensure(ctx: Context) { if (Prefs(ctx).khatmaOn) start(ctx) }
}

class KhatmaService : Service() {
    private var last = 0L
    private val rcv = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            try {
                if (i.action != Intent.ACTION_USER_PRESENT) return
                val now = System.currentTimeMillis(); if (now - last < 1500) return; last = now
                if (Prefs(c).khatmaOn) Khatma.onUnlock(c)
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
    }
    override fun onBind(i: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate()
        try { registerReceiver(rcv, IntentFilter(Intent.ACTION_USER_PRESENT)) } catch (e: Throwable) { CrashGuard.log(e) }
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(Khatma.CH_SVC, "تشغيل ورد الختمة", NotificationManager.IMPORTANCE_MIN).apply { setSound(null, null) })
            val pi = PendingIntent.getActivity(this, 56, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(this, Khatma.CH_SVC).setSmallIcon(R.drawable.ic_quran).setContentTitle("ورد الختمة مفعّل")
                .setContentText("تظهر آية جديدة كل مرة تفتح فيها القفل").setOngoing(true).setPriority(NotificationCompat.PRIORITY_MIN).setContentIntent(pi).build()
            startForeground(Khatma.NID_SVC, n)
        } catch (e: Throwable) { CrashGuard.log(e) }
        return START_STICKY
    }
    override fun onDestroy() { try { unregisterReceiver(rcv) } catch (e: Throwable) {}; super.onDestroy() }
}
