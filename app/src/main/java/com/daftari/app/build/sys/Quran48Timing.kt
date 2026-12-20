package com.daftari.app.build.sys

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.quran.QuranDb
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ITM-0482 — محرر توقيت التلاوة.
 *
 * بيشتغل على ملف صوتي عند المستخدم أو مرخّص له. أثناء الاستماع بيضغط زر عند بداية كل آية
 * (وكلمة كلمة لو حب) فيتسجل الموضع بالمللي ثانية، وبعدها يعدّل بالتقديم والتأخير بأجزاء من الثانية.
 * الخرج ملف JSON محلي في مجلد التطبيق + نسخ للحافظة + مشاركة كنص.
 *
 * مش بيفتح أي ملف لوحده: المسار بيتكتب أو بيتلصق، لأن اختيار ملف من النظام محتاج
 * `startActivityForResult` على الـFragment الحقيقي (مش متاح في بيئة الفحص).
 */
class Quran48Timing : Fragment() {
    private lateinit var col: LinearLayout
    private var sura = 1
    private var player: MediaPlayer? = null
    private var audio = ""
    private var reciter = ""
    private var licensed = false
    private var lastAyah = 0
    private val starts = LinkedHashMap<Int, Long>()
    private val words = LinkedHashMap<Int, MutableList<Long>>()

    // ---------- حالة ----------
    private fun state(): JSONObject {
        val o = JSONObject()
        o.put("v", 1)
        o.put("sura", sura)
        o.put("reciter", reciter)
        o.put("audio", audio)
        o.put("created", SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).format(Date()))
        val a = JSONArray()
        for ((n, ms) in starts) {
            val e = JSONObject()
            e.put("n", n)
            e.put("start", ms)
            val w = JSONArray()
            for (m in words[n] ?: mutableListOf<Long>()) w.put(m)
            if (w.length() > 0) e.put("words", w)
            a.put(e)
        }
        o.put("ayahs", a)
        return o
    }

    private fun save() {
        SA.setS(requireContext(), "qt.state", state().toString())
        SA.setS(requireContext(), "qt.audio", audio)
        SA.setS(requireContext(), "qt.reciter", reciter)
        SA.setI(requireContext(), "qt.sura", sura)
        SA.setB(requireContext(), "qt.licensed", licensed)
    }

    private fun load() {
        val c = requireContext()
        audio = SA.s(c, "qt.audio", "")
        reciter = SA.s(c, "qt.reciter", "")
        sura = SA.i(c, "qt.sura", 1)
        licensed = SA.b(c, "qt.licensed", false)
        starts.clear(); words.clear()
        val raw = SA.s(c, "qt.state", "")
        if (raw.isBlank()) return
        try {
            val o = JSONObject(raw)
            val a = o.optJSONArray("ayahs") ?: JSONArray()
            for (i in 0 until a.length()) {
                val e = a.getJSONObject(i)
                val n = e.getInt("n")
                starts[n] = e.getLong("start")
                val w = e.optJSONArray("words")
                if (w != null && w.length() > 0) {
                    val l = mutableListOf<Long>()
                    for (j in 0 until w.length()) l.add(w.getLong(j))
                    words[n] = l
                }
            }
            lastAyah = starts.keys.maxOrNull() ?: 0
        } catch (e: Throwable) { starts.clear(); words.clear() }
    }

    // ---------- أدوات ----------
    private fun mmss(ms: Long): String {
        val m = ms / 60000
        val s = (ms % 60000) / 1000
        val f = ms % 1000
        return String.format(Locale.US, "%02d:%02d.%03d", m, s, f)
    }

    private fun pos(): Long = try { player?.currentPosition?.toLong() ?: 0L } catch (e: Throwable) { 0L }

    private fun ayahCount(): Int = try { QuranDb.ayahCount(requireContext(), sura) } catch (e: Throwable) { 0 }

    private fun ayahWords(n: Int): Int = try {
        val t = QuranDb.ayahs(requireContext(), sura).firstOrNull { it.first == n }?.second ?: ""
        QKit.words(t).size
    } catch (e: Throwable) { 0 }

    private fun stopPlayer() {
        try { player?.stop(); player?.release() } catch (e: Throwable) { }
        player = null
        com.daftari.app.build.sys.SysBAudio.release()
    }

    private fun startPlayer() {
        val c = requireContext()
        if (audio.isBlank()) { S.note(c, col, "اكتب مسار الملف الصوتي الأول."); return }
        stopPlayer()
        val gate = com.daftari.app.build.sys.SysBAudio.claim(c, audio)
        if (!gate.allowed) { S.note(c, col, gate.reason); return }
        try {
            val mp = MediaPlayer()
            mp.setDataSource(audio)
            mp.prepare()
            mp.start()
            player = mp
        } catch (e: Throwable) {
            player = null
            S.note(c, col, "ما قدرتش أفتح الملف: " + (e.message ?: e.javaClass.simpleName) + " — اتأكد من المسار ومن صلاحية القراءة.")
        }
        reload()
    }

    private fun mark() {
        val c = requireContext()
        if (player == null) { S.note(c, col, "شغّل الملف الأول، وبعدين سجّل بداية الآية."); return }
        val total = ayahCount()
        if (total <= 0) { S.note(c, col, "قاعدة المصحف مش موجودة، فمش عارف عدد آيات السورة."); return }
        val next = (1..total).firstOrNull { !starts.containsKey(it) } ?: 0
        if (next == 0) { S.note(c, col, "كل آيات السورة مسجّلة. عدّل بالمواضع أو اختار سورة تانية."); return }
        starts[next] = pos()
        lastAyah = next
        save(); reload()
    }

    private fun markWord() {
        val c = requireContext()
        if (lastAyah == 0) { S.note(c, col, "سجّل بداية آية الأول."); return }
        val need = ayahWords(lastAyah)
        val have = words[lastAyah]?.size ?: 0
        if (need in 1..have) { S.note(c, col, "آية " + SA.d(c, lastAyah.toString()) + " كلماتها مسجّلة كلها."); return }
        words.getOrPut(lastAyah) { mutableListOf() }.add(pos())
        save(); reload()
    }

    private fun nudge(deltaMs: Long) {
        val c = requireContext()
        if (lastAyah == 0 || !starts.containsKey(lastAyah)) { S.note(c, col, "مفيش آية محددة أعدّلها."); return }
        val v = (starts[lastAyah] ?: 0L) + deltaMs
        starts[lastAyah] = if (v < 0) 0 else v
        save(); reload()
    }

    private fun exportJson(): String = state().toString(2)

    private fun writeFile(): File? = try {
        val dir = File(requireContext().filesDir, "timing")
        if (!dir.exists()) dir.mkdirs()
        val f = File(dir, "sura" + sura + "-timing.json")
        f.writeText(exportJson(), Charsets.UTF_8)
        f
    } catch (e: Throwable) { null }

    private fun share(text: String) {
        try {
            val i = Intent(Intent.ACTION_SEND)
            i.type = "text/plain"
            i.putExtra(Intent.EXTRA_TEXT, text)
            requireActivity().startActivity(Intent.createChooser(i, "مشاركة ملف التوقيت"))
        } catch (e: Throwable) { S.note(requireContext(), col, "المشاركة مش متاحة على الجهاز.") }
    }

    private fun copy(text: String) {
        try {
            val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("quran-timing", text))
            S.note(requireContext(), col, "اتنسخ للحافظة.")
        } catch (e: Throwable) { S.note(requireContext(), col, "النسخ مش متاح.") }
    }

    private fun importJson(raw: String) {
        val c = requireContext()
        try {
            val o = JSONObject(raw)
            sura = o.optInt("sura", sura)
            reciter = o.optString("reciter", reciter)
            audio = o.optString("audio", audio)
            starts.clear(); words.clear()
            val a = o.optJSONArray("ayahs") ?: JSONArray()
            for (i in 0 until a.length()) {
                val e = a.getJSONObject(i)
                starts[e.getInt("n")] = e.getLong("start")
                val w = e.optJSONArray("words")
                if (w != null && w.length() > 0) {
                    val l = mutableListOf<Long>()
                    for (j in 0 until w.length()) l.add(w.getLong(j))
                    words[e.getInt("n")] = l
                }
            }
            lastAyah = starts.keys.maxOrNull() ?: 0
            save(); reload()
            S.note(c, col, "اتحمّل: " + SA.d(c, starts.size.toString()) + " آية.")
        } catch (e: Throwable) {
            S.note(c, col, "ملف التوقيت مش مفهوم: " + (e.message ?: "خطأ").take(80))
        }
    }

    // ---------- الشاشة ----------
    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val total = ayahCount()
        val marked = starts.size

        val s0 = S.section(c, col, "ملف التلاوة", "ملف عندك أو مرخّص لك — التطبيق مش بينزّل تلاوات", "♪")
        S.kv(c, s0, "السورة", SA.d(c, sura.toString()) + " — " + QKit.suraName(sura), true)
        S.kv(c, s0, "القارئ", if (reciter.isBlank()) "—" else reciter)
        S.kv(c, s0, "الملف", if (audio.isBlank()) "— مش محدد —" else audio)
        s0.addView(B4.button(c, "اختار السورة والقارئ والملف", false) {
            S.ask(c, "بيانات التلاوة", listOf(
                "رقم السورة (1-114)" to sura.toString(),
                "اسم القارئ" to reciter,
                "مسار الملف الصوتي" to audio
            ), setOf(0)) { v ->
                val n = S.num(v.getOrElse(0) { "1" }).toInt()
                sura = if (n in 1..114) n else sura
                reciter = v.getOrElse(1) { "" }.trim()
                audio = v.getOrElse(2) { "" }.trim()
                save(); reload()
            }
        })
        if (total > 0) S.kv(c, s0, "آيات السورة", SA.d(c, total.toString()))
        s0.addView(B4.button(c, if (licensed) "✔ أقرّ إن الملف عندي ومرخّص" else "أقرّ إن الملف عندي ومرخّص", licensed) {
            licensed = !licensed; save(); reload()
        })
        if (!licensed) S.note(c, s0, "مفيش تصدير قبل الإقرار ده. التطبيق مش بيتحقق من الترخيص — المسؤولية على المستخدم.")

        val s1 = S.section(c, col, "المشغّل والتسجيل", "اضغط عند بداية كل آية", "●")
        val row = B4.hrow(c)
        row.addView(B4.button(c, "▶ شغّل", true) { startPlayer() })
        row.addView(B4.button(c, "■ وقّف", false) { stopPlayer(); reload() })
        s1.addView(row)
        S.kv(c, s1, "الموضع الحالي", if (player == null) "—" else mmss(pos()), true)
        S.kv(c, s1, "المسجّل", SA.d(c, marked.toString()) + " من " + SA.d(c, total.toString()) + " آية")
        s1.addView(B4.button(c, "سجّل بداية الآية", true) { mark() })
        s1.addView(B4.button(c, "سجّل كلمة (اختياري)", false) { markWord() })
        if (lastAyah > 0) {
            val need = ayahWords(lastAyah)
            S.kv(c, s1, "كلمات الآية " + SA.d(c, lastAyah.toString()),
                SA.d(c, (words[lastAyah]?.size ?: 0).toString()) + " من " + SA.d(c, need.toString()))
        }
        s1.addView(SA.chips(c, listOf("−500", "−100", "−10", "+10", "+100", "+500"), -1) { i ->
            nudge(listOf(-500L, -100L, -10L, 10L, 100L, 500L)[i])
        })
        s1.addView(B4.button(c, "تراجع عن آخر آية", false) {
            if (lastAyah > 0) { starts.remove(lastAyah); words.remove(lastAyah); lastAyah = starts.keys.maxOrNull() ?: 0; save(); reload() }
        })

        val s2 = S.section(c, col, "المواضع المسجّلة", "", "≡")
        if (starts.isEmpty()) {
            S.note(c, s2, "لسه مفيش مواضع.")
        } else {
            for ((n, ms) in starts) {
                val r = B4.hrow(c)
                r.addView(B4.text(c, "آية " + SA.d(c, n.toString()) + " · " + mmss(ms), 13f, B4.ink(c, B4.Pal.NEW), true))
                r.addView(B4.button(c, "عدّل", false) {
                    S.ask(c, "توقيت الآية " + SA.d(c, n.toString()), listOf("البداية بالمللي ثانية" to ms.toString()), setOf(0)) { v ->
                        starts[n] = S.num(v.getOrElse(0) { ms.toString() }).toLong(); lastAyah = n; save(); reload()
                    }
                })
                r.addView(B4.button(c, "احذف", false) { starts.remove(n); words.remove(n); save(); reload() })
                s2.addView(r)
            }
        }

        val s3 = S.section(c, col, "ملف JSON", "محلي على الجهاز", "⇩")
        s3.addView(B4.button(c, "اكتب الملف", true) {
            if (!licensed) { S.note(c, col, "لازم الإقرار بالترخيص الأول."); return@button }
            val f = writeFile()
            if (f == null) S.note(c, col, "ما قدرتش أكتب الملف.") else S.note(c, col, "اتكتب: " + f.absolutePath)
            reload()
        })
        s3.addView(B4.button(c, "انسخ JSON", false) {
            if (!licensed) { S.note(c, col, "لازم الإقرار بالترخيص الأول."); return@button }
            copy(exportJson())
        })
        s3.addView(B4.button(c, "شارك JSON", false) {
            if (!licensed) { S.note(c, col, "لازم الإقرار بالترخيص الأول."); return@button }
            share(exportJson())
        })
        s3.addView(B4.button(c, "الصق JSON لتحميله", false) {
            S.ask(c, "تحميل توقيت", listOf("JSON" to "")) { v -> importJson(v.getOrElse(0) { "" }) }
        })
        val dir = File(c.filesDir, "timing")
        val files = dir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() } ?: listOf()
        if (files.isEmpty()) S.note(c, s3, "مفيش ملفات محفوظة.") else for (f in files.take(5))
            S.kv(c, s3, f.name, SA.d(c, (f.length() / 1024).toString()) + " كيلوبايت")

        B4.footer(c, col, "التوقيت اللي بتسجّله بيتحفظ على الجهاز بس. الصيغة: {\"v\":1,\"sura\":..,\"ayahs\":[{\"n\":..,\"start\":..,\"words\":[..]}]} — المللي ثانية من أول الملف.")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val c = requireContext()
        val (sc, cc) = B4.screen(c, "محرر توقيت التلاوة", "ITM-0482 · ملف عندك أو مرخّص", "")
        col = cc
        load()
        reload()
        return sc
    }
}
