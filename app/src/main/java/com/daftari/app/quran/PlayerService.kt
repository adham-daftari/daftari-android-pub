package com.daftari.app.quran

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.MediaPlayer
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import com.daftari.app.CrashGuard
import com.daftari.app.MainActivity
import com.daftari.app.R

class PlayerService : Service() {
    companion object {
        var player: MediaPlayer? = null
        var currentTitle: String = ""
        var isPlaying = false
        var prepared = false
        var speed = 1f
        var error: String? = null
        var resumeKey: String? = null
        const val CH = "quran_playback"
        fun position(): Int = try { if (prepared) player?.currentPosition ?: 0 else 0 } catch (e: Throwable) { 0 }
    }
    private val h = Handler(Looper.getMainLooper())
    private var startMs = 0
    private var endMs = -1
    private var repeatLeft = 1      // عدد مرات التكرار المتبقية؛ -1 = بلا نهاية
    private var totalRepeat = 1
    private val tick = object : Runnable {
        override fun run() {
            try {
                val p = player
                if (p != null && prepared && isPlaying && endMs > 0 && p.currentPosition >= endMs) loopOrStop()
            } catch (e: Throwable) { CrashGuard.log(e) }
            h.postDelayed(this, 120)
        }
    }
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            when (intent?.action) {
                "PLAY" -> {
                    val url = intent.getStringExtra("url") ?: return START_NOT_STICKY
                    currentTitle = intent.getStringExtra("title") ?: "تلاوة"
                    speed = intent.getFloatExtra("speed", 1f)
                    resumeKey = intent.getStringExtra("resumeKey")
                    startMs = intent.getIntExtra("startMs", 0)
                    endMs = intent.getIntExtra("endMs", -1)
                    totalRepeat = intent.getIntExtra("repeat", 1)   // 0 = بلا نهاية
                    repeatLeft = if (totalRepeat == 0) -1 else totalRepeat
                    play(url)
                }
                "SPEED" -> { speed = intent.getFloatExtra("speed", 1f); applySpeed() }
                "PAUSE" -> { player?.pause(); isPlaying = false; saveResume(); showNotif() }
                "RESUME" -> { player?.start(); isPlaying = true; applySpeed(); showNotif() }
                "SEEK" -> player?.let { if (prepared) it.seekTo((it.currentPosition + intent.getIntExtra("delta", 0)).coerceIn(0, it.duration)) }
                "STOP" -> stopPlayback()
            }
        } catch (e: Throwable) {
            CrashGuard.log(e); error = "تعذّر التشغيل"; stopPlayback()
        }
        return START_STICKY
    }
    private fun applySpeed() {
        try { player?.let { if (prepared) it.playbackParams = it.playbackParams.setSpeed(speed) } } catch (e: Throwable) { CrashGuard.log(e) }
    }
    private fun loopOrStop() {
        val p = player ?: return
        if (repeatLeft == -1 || repeatLeft > 1) {
            if (repeatLeft > 1) repeatLeft--
            p.seekTo(startMs)
        } else stopPlayback()
    }
    private fun play(url: String) {
        error = null; prepared = false
        val gate = com.daftari.app.build.sys.SysBAudio.claimLicensed(this, url.substringAfterLast('/'))
        if (!gate.allowed) { error = gate.reason; stopPlayback(); return }
        try { player?.release() } catch (e: Throwable) {}
        player = MediaPlayer().apply {
            setAudioAttributes(android.media.AudioAttributes.Builder().setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
            setDataSource(url)
            setOnPreparedListener {
                prepared = true
                if (startMs > 0) it.seekTo(startMs)
                it.start(); PlayerService.isPlaying = true; applySpeed(); showNotif()
            }
            setOnCompletionListener { loopOrStopAtEnd() }
            setOnErrorListener { _, _, _ -> error = "تعذّر تشغيل التلاوة (تأكد من الاتصال بالإنترنت أو نزّل السورة)."; stopPlayback(); true }
            prepareAsync()
        }
        startForeground(1, buildNotif("جاري التحميل…"))
        h.removeCallbacks(tick); h.post(tick)
    }
    private fun loopOrStopAtEnd() {
        // نهاية الملف: لو في تكرار لنفس المدى نعيد، غير كده نوقف
        if (repeatLeft == -1 || repeatLeft > 1) loopOrStop() else stopPlayback()
    }
    private fun saveResume() {
        val k = resumeKey ?: return
        try { if (prepared) player?.let { com.daftari.app.podcast.PodcastStore.savePos(this, k, if (it.duration - it.currentPosition < 5000) 0 else it.currentPosition) } } catch (e: Throwable) {}
    }
    private fun stopPlayback() {
        saveResume()
        h.removeCallbacks(tick)
        try { player?.release() } catch (e: Throwable) {}
        player = null; isPlaying = false; prepared = false
        com.daftari.app.build.sys.SysBAudio.release()
        try { stopForeground(true) } catch (e: Throwable) {}
        stopSelf()
    }
    private fun actionPi(action: String, req: Int): PendingIntent =
        PendingIntent.getService(this, req, Intent(this, PlayerService::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun buildNotif(text: String): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH) == null)
            nm.createNotificationChannel(NotificationChannel(CH, "تلاوة القرآن", NotificationManager.IMPORTANCE_LOW))
        val openPi = PendingIntent.getActivity(this, 3, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CH)
            .setContentTitle(currentTitle).setContentText(text)
            .setSmallIcon(R.drawable.ic_quran).setContentIntent(openPi).setOngoing(isPlaying)
            .addAction(0, if (isPlaying) "إيقاف مؤقت" else "تشغيل", actionPi(if (isPlaying) "PAUSE" else "RESUME", 10))
            .addAction(0, "إيقاف", actionPi("STOP", 11)).build()
    }
    private fun showNotif() { startForeground(1, buildNotif(if (isPlaying) "يعمل الآن" else "متوقف مؤقتًا")) }
    override fun onDestroy() { saveResume(); h.removeCallbacks(tick); try { player?.release() } catch (e: Throwable) {}; player = null; isPlaying = false; prepared = false; super.onDestroy() }
}
