package com.daftari.app.build.sys

import android.media.MediaDescription
import android.media.MediaPlayer
import android.media.browse.MediaBrowser
import android.media.session.MediaSession
import android.os.Bundle
import android.service.media.MediaBrowserService

/**
 * ITM-0197 — خدمة الوسائط اللي Android Auto بيقرا منها.
 *
 * إطار أندرويد بس (`android.service.media.MediaBrowserService`) — مفيش اعتماد جديد.
 * الشجرة اللي بتطلع للسيارة = الملفات اللي سجل التراخيص سمح بها (`SysBAudio.allowedFiles`)،
 * والتشغيل بيعدّي على `SysBAudio.admit` قبل ما `MediaPlayer` يبدأ. مفيش شبكة، ومفيش إشعار.
 *
 * لازم تتعلن في المانيفست (الإعلان مرفق مع التسليم)، والحالة بتتفحص من الشاشة نفسها.
 */
class SysCarMediaService : MediaBrowserService() {

    private var session: MediaSession? = null
    private var player: MediaPlayer? = null
    private var current = ""

    override fun onCreate() {
        super.onCreate()
        val s = MediaSession(this, "daftari_car")
        s.setCallback(object : MediaSession.Callback() {
            override fun onPlay() {
                if (current.isNotBlank()) play(current)
            }

            override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                if (!mediaId.isNullOrBlank()) {
                    current = mediaId
                    play(mediaId)
                }
            }

            override fun onPause() {
                try {
                    player?.pause()
                } catch (e: Throwable) {
                    com.daftari.app.CrashGuard.log(e)
                }
            }

            override fun onStop() {
                stopPlayer()
            }
        })
        s.isActive = true
        session = s
        sessionToken = s.sessionToken
    }

    override fun onDestroy() {
        stopPlayer()
        try {
            session?.release()
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
        }
        session = null
        super.onDestroy()
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): MediaBrowserService.BrowserRoot? =
        MediaBrowserService.BrowserRoot(SysCarMedia.ROOT, null)

    override fun onLoadChildren(
        parentId: String,
        result: MediaBrowserService.Result<MutableList<MediaBrowser.MediaItem>>
    ) {
        val out = ArrayList<MediaBrowser.MediaItem>()
        if (parentId == SysCarMedia.ROOT) {
            SysCarMedia.playable(this).forEach { name ->
                val desc = MediaDescription.Builder()
                    .setMediaId(name)
                    .setTitle(name)
                    .setSubtitle("صوت مسجّل بترخيص مكتمل")
                    .build()
                out.add(MediaBrowser.MediaItem(desc, MediaBrowser.MediaItem.FLAG_PLAYABLE))
            }
        }
        result.sendResult(out)
    }

    /** بوابة الترخيص قبل التشغيل — نفس اللي كل شاشة صوت بتعمله. */
    private fun play(name: String) {
        val gate = SysBAudio.admit(this, name)
        if (!gate.allowed) {
            stopPlayer()
            return
        }
        val f = SysCarMedia.fileOf(this, name) ?: return
        stopPlayer()
        try {
            player = MediaPlayer().apply {
                setDataSource(f.absolutePath)
                prepare()
                start()
            }
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            stopPlayer()
        }
    }

    private fun stopPlayer() {
        try {
            player?.stop()
        } catch (e: Throwable) {
        }
        try {
            player?.release()
        } catch (e: Throwable) {
        }
        player = null
        try {
            SysBAudio.release()
        } catch (e: Throwable) {
        }
    }
}
