package com.daftari.app.prayer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.blk2.pray.FlipSilence
import com.daftari.app.blk2.pray.PStore
import com.daftari.app.data.Prefs

/** يشغّل ملف الأذان الذي اختاره المستخدم، مع زر إيقاف. يعمل كخدمة أمامية ليكتمل التشغيل. */
class AdhanPlayService : Service() {
    companion object {
        const val CH = "adhan_play"
        const val ACT_PLAY = "PLAY"; const val ACT_STOP = "STOP"
        fun play(ctx: android.content.Context, path: String, title: String) {
            val i = Intent(ctx, AdhanPlayService::class.java).setAction(ACT_PLAY).putExtra("path", path).putExtra("title", title)
            androidx.core.content.ContextCompat.startForegroundService(ctx, i)
        }
        fun stop(ctx: android.content.Context) { try { ctx.startService(Intent(ctx, AdhanPlayService::class.java).setAction(ACT_STOP)) } catch (e: Throwable) { CrashGuard.log(e) } }

        /**
         * هل الصوت شغال دلوقتي؟ ده مصدر الحقيقة لحالة «في الأذان» على الرئيسية:
         * الحالة بتتبع اللي بيحصل مش الساعة. تتحول false عند الإنهاء والخطأ والإيقاف.
         */
        @Volatile private var playing = false
        fun isPlaying(): Boolean = playing
    }
    private var mp: MediaPlayer? = null
    private var sensorMgr: SensorManager? = null
    private var sensorL: SensorEventListener? = null

    /** الصوت موقوف بإيماءة القلب دلوقتي؟ (بيتحوّل مع كل عيّنة مستشعر) */
    internal var flipPaused = false
        private set

    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            if (intent?.action == ACT_STOP) { release(); stopForeground(true); stopSelf(); return START_NOT_STICKY }
            val path = intent?.getStringExtra("path") ?: run { stopSelf(); return START_NOT_STICKY }
            val title = intent.getStringExtra("title") ?: "الأذان"
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH, "تشغيل الأذان", NotificationManager.IMPORTANCE_LOW))
            val stopPi = PendingIntent.getService(this, 9, Intent(this, AdhanPlayService::class.java).setAction(ACT_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n: Notification = NotificationCompat.Builder(this, CH).setSmallIcon(R.drawable.ic_prayer).setContentTitle(title)
                .setContentText("يُشغَّل الأذان").addAction(0, "إيقاف", stopPi).setOngoing(true).build()
            startForeground(4401, n)
            release()
            val gate = com.daftari.app.build.sys.SysBAudio.claim(this, java.io.File(path).name)
            if (!gate.allowed) {
                // ٢٠٢٦/١٢/٢٠ — لوج الصوت الحقيقي. قبل كده مفيش ولا سطر بيثبت إن المشغّل اشتغل:
                // `AdhanReceiver` كان بيطبع `play ok=true` بمجرد ما `startForegroundService` ترجع،
                // والخدمة ممكن بعدها ترفض أو تفشل. الرقم ده كان بيقيس قبول الطلب مش الصوت.
                android.util.Log.i("ADHAN_PLAY", "path=" + java.io.File(path).name + " state=failed reason=gate:" + gate.reason)
                CrashGuard.log(IllegalStateException("adhan blocked: " + gate.reason)); release(); stopForeground(true); stopSelf(); return START_NOT_STICKY
            }
            val vol = Prefs(this).adhanVolume / 100f
            mp = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(path); setVolume(vol, vol)
                setOnCompletionListener { release(); stopForeground(true); stopSelf() }
                setOnErrorListener { _, _, _ -> release(); stopForeground(true); stopSelf(); true }
                prepare()
                // ١٩ ديسمبر ٢٠٢٦ — المدة الحقيقية للملف، عشان شاشة الأذان تعرف تقفل امتى
                // من غير ما تخمّن. كانت مش بتتبعت في المسار الحقيقي خالص.
                try { Prefs(this@AdhanPlayService).lastAdhanDurMs = duration.toLong() } catch (x: Throwable) { CrashGuard.log(x) }
                start()
            }
            android.util.Log.i("ADHAN_PLAY", "path=" + java.io.File(path).name + " state=started dur=" + (mp?.duration ?: -1))
            playing = true
            // PRAY-23 — دليل إن الصوت اشتغل فعلًا، مش إن الطلب اتبعت.
            try { AdhanGuard.markPlayed(this, title) } catch (e: Throwable) { CrashGuard.log(e) }
            startMs = SystemClock.elapsedRealtime()
            // PRAY-17: إيماءة قلب الهاتف بتسكت الأذان — المستشعر مسجّل طول ما الصوت شغال بس.
            startFlipWatch()
        } catch (e: Throwable) {
            android.util.Log.i("ADHAN_PLAY", "state=failed reason=" + e.javaClass.simpleName + ":" + (e.message ?: ""))
            CrashGuard.log(e); release(); try { stopForeground(true) } catch (x: Throwable) {}; stopSelf()
        }
        return START_NOT_STICKY
    }

    /** الميزة مفعّلة من شاشة «قلب الهاتف يسكت الأذان» (المفتاح `flip_on`، الافتراضي مفعّل). */
    internal fun flipWatchAllowed(): Boolean = try { PStore(this).b("flip_on", true) } catch (e: Throwable) { false }

    /**
     * يسجّل مستشعر التسارع. بيرجع true لو المستشعر اتسجل فعلًا (الميزة مفعّلة والجهاز فيه
     * مستشعر)، وfalse غير كده — فالنداء مش بيدّعي إن حاجة اشتغلت وهي ما اشتغلتش.
     */
    internal fun startFlipWatch(): Boolean {
        if (!flipWatchAllowed()) return false
        if (sensorL != null) return true
        return try {
            val sm = getSystemService(android.content.Context.SENSOR_SERVICE) as? SensorManager ?: return false
            val s = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return false
            FlipSilence.reset()
            val l = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
                    onFlipSample(event.values[2], SystemClock.elapsedRealtime())
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sm.registerListener(l, s, SensorManager.SENSOR_DELAY_UI)
            sensorMgr = sm
            sensorL = l
            true
        } catch (e: Throwable) { CrashGuard.log(e); false }
    }

    internal fun stopFlipWatch() {
        try { sensorL?.let { sensorMgr?.unregisterListener(it) } } catch (e: Throwable) {}
        sensorL = null
        sensorMgr = null
        flipPaused = false
        try { FlipSilence.reset() } catch (e: Throwable) {}
    }

    /** عيّنة واحدة من المستشعر: بتحوّلها لقرار وقف أو رجوع الصوت. */
    internal fun onFlipSample(z: Float, nowMs: Long): Int {
        val d = FlipSilence.step(z, nowMs, flipPaused)
        when (d) {
            FlipSilence.PAUSE -> { flipPaused = true; try { mp?.pause() } catch (x: Throwable) {} }
            FlipSilence.RESUME -> { flipPaused = false; try { mp?.start() } catch (x: Throwable) {} }
        }
        return d
    }

    /**
     * ٢٠ ديسمبر ٢٠٢٦ — الثواني اللي الصوت رنّ فيها **بالرقم**، مش «التراك كان active».
     * `played_ms` = من `start()` لحد `release()` بالساعة الأحادية، و`pos_ms` = موضع
     * المشغّل نفسه وقت الإيقاف. الاتنين في اللوج عشان الهارنس يقراهم بدل ما يستنتج.
     */
    private var startMs = 0L
    private fun release() {
        val played = if (startMs > 0L) SystemClock.elapsedRealtime() - startMs else -1L
        val pos = try { mp?.currentPosition?.toLong() ?: -1L } catch (e: Throwable) { -1L }
        if (startMs > 0L) android.util.Log.i("DAFTARI_ADHAN", "played_ms=" + played + " pos_ms=" + pos)
        startMs = 0L
        stopFlipWatch(); try { mp?.release() } catch (e: Throwable) {}; mp = null; playing = false; com.daftari.app.build.sys.SysBAudio.release()
    }
    override fun onDestroy() { release(); super.onDestroy() }
}
