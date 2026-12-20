package com.daftari.app.build.sys

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.SeekBar
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import java.io.File

/**
 * ITM-0158 — مدير صوتيات مركزي.
 *
 * اللي كان: `ReminderSound` للتنبيه و`PlayerService` للقرآن — كل واحد بيعمل
 * `MediaPlayer` بنفسه، فمفيش مكان واحد بيتحكم في المستوى ولا في القص ولا في
 * الترخيص.
 *
 * اللي هنا: **مشغّل واحد** لكل التطبيق ([SysBPlay]). بيقرأ من جدول التراخيص
 * ([SysBAudio.admit]) قبل أي تشغيل، بيشغّل من ملفات المستخدم المحلية أو من
 * الأصول، وبيعالج **مقطع القص** (بداية/نهاية) و**المستوى**.
 */
object SysBPlay {

    const val KEY_VOL = "sysb_audio_vol"

    private var player: MediaPlayer? = null
    private var handler: Handler? = null
    private var token: Runnable? = null

    var current: String = ""
        private set
    var lastReason: String = ""
        private set

    fun volume(c: Context): Int = try { S.prefs(c).getInt(KEY_VOL, 70) } catch (e: Throwable) { 70 }
    fun setVolume(c: Context, v: Int) { try { S.prefs(c).putInt(KEY_VOL, v.coerceIn(0, 100)) } catch (e: Throwable) { } }

    /** ملف المستخدم الأول، وبعده الأصل. */
    fun resolve(c: Context, name: String): File? {
        val local = File(SB.sub(c, "audio"), name)
        if (local.exists() && local.length() > 0L) return local
        return null
    }

    fun inAssets(c: Context, name: String): Boolean = try {
        c.assets.open("audio/" + name).close(); true
    } catch (e: Throwable) { false }

    fun isPlaying(): Boolean = try { player?.isPlaying == true } catch (e: Throwable) { false }

    fun stop() {
        token?.let { t -> handler?.removeCallbacks(t) }
        token = null
        try { player?.stop() } catch (e: Throwable) { }
        try { player?.release() } catch (e: Throwable) { }
        player = null
        current = ""
        SysBAudio.release()
    }

    /**
     * يشغّل ملف بعد بوابة الترخيص. بيرجّع قرار البوابة عشان الشاشة تقوله.
     * `startMs`/`endMs`: ٠ معناها من الأول / لآخر الملف.
     */
    fun play(c: Context, name: String, startMs: Int, endMs: Int): SysBAudio.Decision {
        val d = SysBAudio.claim(c, name)
        lastReason = d.reason
        if (!d.allowed) { stop(); return d }
        stop()
        val local = resolve(c, name)
        val mp = MediaPlayer()
        try {
            if (local != null) mp.setDataSource(local.absolutePath)
            else if (inAssets(c, name)) {
                val afd = c.assets.openFd("audio/" + name)
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
            } else {
                mp.release()
                lastReason = "الملف مش موجود — لا محلي ولا في الأصول"
                return d
            }
            mp.setOnCompletionListener { stop() }
            mp.prepare()
            val v = volume(c) / 100f
            mp.setVolume(v, v)
            if (startMs > 0) mp.seekTo(startMs)
            mp.start()
            player = mp
            current = name
            if (endMs > startMs) {
                val h = Handler(Looper.getMainLooper())
                handler = h
                val r = Runnable { stop() }
                token = r
                h.postDelayed(r, (endMs - startMs).toLong())
            }
        } catch (e: Throwable) {
            try { mp.release() } catch (e2: Throwable) { }
            lastReason = "التشغيل فشل: " + (e.message ?: e.javaClass.simpleName)
        }
        return d
    }

    fun setLevel(c: Context, v: Int) {
        setVolume(c, v)
        val f = volume(c) / 100f
        try { player?.setVolume(f, f) } catch (e: Throwable) { }
    }

    fun counts(c: Context): Pair<Int, Int> {
        val all = SysBAudio.list(c)
        val ok = all.count { SysBAudio.decide(c, it.optString("file", "")).allowed }
        return ok to all.size
    }
}

class Itm158 : Fragment() {

    private lateinit var col: LinearLayout
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val cnt = SysBPlay.counts(c)
        val line = "مسموح " + SB.n(c, cnt.first.toLong()) + " من " + SB.n(c, cnt.second.toLong()) + " ملف في جدول التراخيص"
        SB.banner(c, col, line, if (cnt.second == 0) B4.gold(c) else B4.ok(c))

        val s = S.section(c, col, "المستوى", "واحد لكل التطبيق", "♪")
        val vol = SysBPlay.volume(c)
        val sk = SeekBar(c).apply {
            max = 100
            progress = vol
            layoutParams = LinearLayout.LayoutParams(-1, -2)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) SysBPlay.setLevel(c, p) }
                override fun onStartTrackingTouch(sb: SeekBar?) { }
                override fun onStopTrackingTouch(sb: SeekBar?) { note = "المستوى: " + SB.n(c, SysBPlay.volume(c).toLong()); reload() }
            })
        }
        s.addView(sk)
        SB.kv(c, s, "المستوى الحالي", SB.n(c, SysBPlay.volume(c).toLong()) + " من 100")
        SB.kv(c, s, "اللي شغال دلوقتي", if (SysBPlay.isPlaying()) SysBPlay.current else "مفيش", if (SysBPlay.isPlaying()) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        SB.action(c, s, "وقّف كل حاجة", false) { SysBPlay.stop(); note = "اتوقف"; reload() }

        val q = S.section(c, col, "الملفات", "الترخيص قبل التشغيل", "▤")
        val files = SysBAudio.list(c)
        if (files.isEmpty()) {
            S.empty(c, q, "مفيش ملفات مسجّلة. حط ملفاتك في files/sysb/audio وسجّل ترخيصها في شاشة «ترخيص الصوت».")
        } else {
            for (o in files) {
                val name = o.optString("file", "")
                if (name.isBlank()) continue
                val d = SysBAudio.decide(c, name)
                val card = B4.card(c, q, false)
                val head = B4.hrow(c)
                head.addView(B4.text(c, name, 13f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
                head.addView(B4.pill(c, if (d.allowed) "مسموح" else "ممنوع", d.allowed))
                card.addView(head)
                card.addView(B4.text(c, d.reason, 11f, B4.muted(c, B4.Pal.NEW)))
                val local = SysBPlay.resolve(c, name)
                val where = if (local != null) "ملف المستخدم المحلي" else if (SysBPlay.inAssets(c, name)) "الأصول" else "الملف مش موجود"
                SB.kv(c, card, "المكان", where, if (local != null || SysBPlay.inAssets(c, name)) B4.ok(c) else B4.bad(c))
                SB.action(c, card, if (d.allowed) "شغّل" else "ممنوع — شوف السبب", d.allowed) {
                    val r = SysBPlay.play(c, name, 0, 0)
                    note = if (SysBPlay.isPlaying()) "بيشغّل: " + name else r.reason
                    reload()
                }
            }
        }

        val t = S.section(c, col, "القص والمستوى", "إيه اللي المدير بيعمله", "✂")
        S.note(c, t, "القص: بداية ونهاية بالمللي ثانية. البداية بـseekTo والنهاية بـHandler بيوقف في الميعاد — مش بقص الملف ولا بكتابة ملف جديد.")
        S.note(c, t, "المستوى: 0..100 محفوظ في Prefs، وبيتطبق على المشغّل الشغال فورًا.")
        S.note(c, t, "بوابة الترخيص: كل تشغيل بيعدي على SysBAudio.admit. الممنوع ما بيشغّلش أصلًا، وغير المسجَّل بيشغّل ويسجّل تحذير.")
        B4.footer(c, col, "مشغّل واحد · بوابة ترخيص · قص · مستوى")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مدير الصوتيات", "مشغّل مركزي يقرأ جدول التراخيص")
        col = c0; reload(); return sv
    }
}
