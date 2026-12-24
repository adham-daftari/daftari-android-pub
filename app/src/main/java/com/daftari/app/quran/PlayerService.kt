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
        /** DHIKR-16 — تشغيل قايمة متصلة (جلسة الصباح): السورة اللي بعدها بتبدأ لوحدها. */
        const val ACT_PLAY_QUEUE = "PLAY_QUEUE"
        const val EXTRA_URLS = "urls"
        const val EXTRA_TITLES = "titles"
        fun position(): Int = try { if (prepared) player?.currentPosition ?: 0 else 0 } catch (e: Throwable) { 0 }
        /**
         * DHIKR-16 — تشغيل قايمة. نفس الخدمة ونفس الإشعار، فالتشغيل بيفضل على شاشة القفل
         * ويكمّل للسورة اللي بعدها. الأسماء متوازية مع الروابط، وأي عدم تطابق بيتقصّر على الأقصر.
         */
        fun playQueue(ctx: android.content.Context, urls: List<String>, titles: List<String>) {
            val i = Intent(ctx, PlayerService::class.java).setAction(ACT_PLAY_QUEUE)
                .putExtra(EXTRA_URLS, urls.toTypedArray())
                .putExtra(EXTRA_TITLES, titles.toTypedArray())
            androidx.core.content.ContextCompat.startForegroundService(ctx, i)
        }
    }
    private val h = Handler(Looper.getMainLooper())
    private var startMs = 0
    private var endMs = -1
    private var repeatLeft = 1      // عدد مرات التكرار المتبقية؛ -1 = بلا نهاية
    private var totalRepeat = 1
    /** DHIKR-16 — قايمة التشغيل المتصل: (رابط، عنوان). فاضية = تشغيل مفرد عادي. */
    private var queue: List<Pair<String, String>> = emptyList()
    private var qIndex = 0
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
                ACT_PLAY_QUEUE -> {
                    val urls = intent.getStringArrayExtra(EXTRA_URLS)?.toList() ?: emptyList()
                    val titles = intent.getStringArrayExtra(EXTRA_TITLES)?.toList() ?: emptyList()
                    queue = urls.mapIndexed { i, u -> u to (titles.getOrNull(i) ?: "تلاوة") }
                    qIndex = 0
                    val first = queue.firstOrNull()
                    if (first == null) { stopPlayback() } else {
                        currentTitle = queueTitle(first.second)
                        startMs = 0; endMs = -1; totalRepeat = 1; repeatLeft = 1
                        play(first.first)
                    }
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
        if (repeatLeft == -1 || repeatLeft > 1) { loopOrStop(); return }
        // DHIKR-16 — قايمة متصلة: العنصر اللي بعده بدل الوقوف.
        if (qIndex + 1 < queue.size) {
            qIndex++
            val next = queue[qIndex]
            currentTitle = queueTitle(next.second)
            startMs = 0; endMs = -1; totalRepeat = 1; repeatLeft = 1
            play(next.first)
            return
        }
        queue = emptyList(); qIndex = 0
        stopPlayback()
    }

    /** عنوان الإشعار في وضع القايمة: اسم السورة + موضعه — الرقم من U.digits (لاتيني). */
    private fun queueTitle(title: String): String =
        if (queue.size <= 1) title else title + " · " + com.daftari.app.U.digits((qIndex + 1).toString()) + " من " + com.daftari.app.U.digits(queue.size.toString())
    private fun saveResume() {
        val k = resumeKey ?: return
        try { if (prepared) player?.let { com.daftari.app.podcast.PodcastStore.savePos(this, k, if (it.duration - it.currentPosition < 5000) 0 else it.currentPosition) } } catch (e: Throwable) {}
    }
    private fun stopPlayback() {
        saveResume()
        h.removeCallbacks(tick)
        try { player?.release() } catch (e: Throwable) {}
        player = null; isPlaying = false; prepared = false
        queue = emptyList(); qIndex = 0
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
