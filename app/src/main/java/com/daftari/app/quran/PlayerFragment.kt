package com.daftari.app.quran

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import com.daftari.app.R
import com.daftari.app.build.quran.Qa482
import com.daftari.app.build.quran.Qa482Timing
import java.io.File
import java.net.URL

/** مشغّل التلاوة: قارئ، مدى آيات، تكرار، سرعة، ومتابعة الآية الجارية لو توفر التوقيت. */
class PlayerFragment : Fragment() {
    companion object {
        fun new(sura: Int) = PlayerFragment().apply { arguments = Bundle().apply { putInt("sura", sura) } }
    }
    private val h = Handler(Looper.getMainLooper())
    private var sura = 1
    private var timing: List<AyahTime> = emptyList()
    private var timingNote = ""
    private var ayahs: List<Pair<Int, String>> = emptyList()
    private lateinit var tvStatus: TextView
    private lateinit var tvAyah: TextView
    private val speeds = floatArrayOf(0.75f, 1f, 1.25f, 1.5f)
    private val repeats = intArrayOf(1, 3, 5, 10, 0)
    private lateinit var spReciter: Spinner
    private lateinit var spFrom: Spinner
    private lateinit var spTo: Spinner
    private lateinit var spRep: Spinner
    private lateinit var spSpeed: Spinner
    private var reciters: List<Reciter> = emptyList()
    private var alive = true

    private val poll = object : Runnable {
        override fun run() {
            if (!alive) return
            try { updateLive() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            h.postDelayed(this, 300)
        }
    }

    private fun lbl(t: String) = TextView(requireContext()).apply { text = t; textSize = 13f; setTextColor(resources.getColor(R.color.muted, null)); setPadding(0, 18, 0, 4) }
    private fun spinner(items: List<String>) = Spinner(requireContext()).apply {
        adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, items)
    }
    private fun btn(t: String, onClick: () -> Unit) = com.google.android.material.button.MaterialButton(requireContext()).apply {
        text = t
        // ٢٦ ديسمبر ٢٠٢٦ — الزرار ده كان أبيض على ذهبي (٢٫٤٢:١). النص كحلي على نفس الذهبي
        // = ٧٫٧:١. اللون من التوكن، مش قيمة محلية.
        setTextColor(resources.getColor(com.daftari.app.R.color.ink, null))
        setOnClickListener { try { onClick() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); toast("تعذّر تنفيذ الأمر") } }
    }
    private fun toast(t: String) = Toast.makeText(requireContext(), t, Toast.LENGTH_SHORT).show()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        sura = arguments?.getInt("sura") ?: 1
        val ctx = requireContext()
        reciters = Reciters.all(ctx)
        ayahs = try { QuranDb.ayahs(ctx, sura) } catch (e: Throwable) { emptyList() }
        val n = QuranDb.SURA_AYAH_COUNTS[sura - 1]
        val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(36, 28, 36, 28) }
        root.addView(TextView(ctx).apply { text = "سورة " + QuranDb.SURA_NAMES[sura - 1]; textSize = 22f; typeface = Typeface.DEFAULT_BOLD; setTextColor(resources.getColor(R.color.heading, null)) })
        if (reciters.isEmpty()) {
            root.addView(TextView(ctx).apply { text = "تعذّر تحميل قائمة القراء."; setTextColor(resources.getColor(R.color.ink, null)) })
            return ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); addView(root) }
        }
        root.addView(lbl("القارئ"))
        spReciter = spinner(reciters.map { it.label }); root.addView(spReciter)
        val nums = (1..n).map { it.toString() }
        root.addView(lbl("من آية"))
        spFrom = spinner(nums); root.addView(spFrom)
        root.addView(lbl("إلى آية"))
        spTo = spinner(nums); spTo.setSelection(n - 1); root.addView(spTo)
        root.addView(lbl("التكرار"))
        spRep = spinner(repeats.map { if (it == 0) "بلا نهاية" else "$it مرة" }); root.addView(spRep)
        root.addView(lbl("السرعة"))
        spSpeed = spinner(speeds.map { "×$it" }); spSpeed.setSelection(1); root.addView(spSpeed)
        tvStatus = TextView(ctx).apply { textSize = 12f; setTextColor(resources.getColor(R.color.muted, null)); setPadding(0, 16, 0, 4) }
        root.addView(tvStatus)
        tvAyah = TextView(ctx).apply { textSize = 24f; typeface = resources.getFont(R.font.amiri); setTextColor(resources.getColor(R.color.ink, null)); setPadding(0, 8, 0, 8); setLineSpacing(0f, 1.5f) }
        root.addView(tvAyah)
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        // ١٥ ديسمبر ٢٠٢٦: كانوا أربعة، و«تشغيل» و«استئناف» بيعملوا نفس الحاجة من ناحية
        // المستخدم. بقوا تلاتة: تشغيل بيكمّل لو فيه جلسة شغالة، وإيقاف مؤقت، وإيقاف.
        row.addView(btn("تشغيل") { if (started) cmd("RESUME") else start() })
        row.addView(btn("إيقاف مؤقت") { cmd("PAUSE") })
        row.addView(btn("إيقاف") { cmd("STOP"); started = false })
        root.addView(HorizontalScrollView(ctx).apply { addView(row) })
        root.addView(btn("تحميل السورة للاستماع بدون إنترنت") { download() })
        root.addView(TextView(ctx).apply {
            text = "المصدر: تلاوات وتوقيت الآيات من mp3quran.net. تكرار الآيات وتتبّعها يحتاجان بيانات التوقيت (تُحمَّل من الإنترنت مرة واحدة وتُحفظ). القراء المعلَّمون بـ«صوت فقط» برواية غير حفص: النص المعروض في التطبيق بحفص."
            textSize = 11f; setTextColor(resources.getColor(R.color.muted, null)); setPadding(0, 18, 0, 0)
        })
        spReciter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { loadTiming() }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        spSpeed.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (PlayerService.player != null) cmd("SPEED", speeds[pos])
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        // ٢٤ ديسمبر ٢٠٢٦ — وضع اللقطات: poll كل ٣٠٠ مللي معناه نافذة مش ساكنة أبدًا،
        // فالـdump بيفشل والشاشة ما بتتصورش. الشاشة بتتبني كاملة قبل السطر ده.
        if (com.daftari.app.ui.design.ShotMode.on(activity)) {
            android.util.Log.i("DAFTARI_SHOT", "PlayerFragment no_tick=true — الـpoll متوقف")
        } else {
            h.post(poll)
        }
        return ScrollView(ctx).apply { addView(root) }
    }

    private fun cur() = reciters[spReciter.selectedItemPosition.coerceIn(0, reciters.size - 1)]
    private fun cmd(a: String, speed: Float? = null) {
        requireContext().startService(Intent(requireContext(), PlayerService::class.java).apply {
            action = a; if (speed != null) putExtra("speed", speed)
        })
    }
    private fun timingFile(r: Reciter) = File(requireContext().filesDir, "quran_timing/${r.id}_$sura.json")

    private fun loadTiming() {
        val r = cur()
        timing = emptyList(); timingNote = "جاري تحميل توقيت الآيات…"
        val f = timingFile(r)
        Thread {
            var list: List<AyahTime> = emptyList(); var note = ""
            try {
                val txt = if (f.exists()) f.readText() else {
                    if (!com.daftari.app.build.sys.SysBOffline.allowed(requireContext())) throw java.io.IOException("offline")
                    val t = URL("https://mp3quran.net/api/v3/ayat_timing?surah=$sura&read=${r.id}").readText()
                    AyahTiming.parse(t) // تحقق قبل الحفظ
                    f.parentFile?.mkdirs(); f.writeText(t); t
                }
                list = AyahTiming.parse(txt)
                if (list.isEmpty()) note = "لا يتوفر توقيت آيات لهذا القارئ؛ سيُشغَّل ملف السورة كاملًا."
            } catch (e: Throwable) { note = "تعذّر الحصول على توقيت الآيات (يحتاج اتصالًا بالإنترنت أول مرة)؛ سيُشغَّل ملف السورة كاملًا." }
            h.post { if (alive && isAdded) { timing = list; timingNote = note; updateLive() } }
        }.start()
    }

    private var started = false

    private fun start() {
        val r = cur()
        var from = spFrom.selectedItemPosition + 1; var to = spTo.selectedItemPosition + 1
        if (from > to) { toast("آية البداية بعد آية النهاية"); return }
        val local = File(requireContext().filesDir, "quran_audio/${r.dirName}/" + String.format(java.util.Locale.ROOT, "%03d", sura) + ".mp3")
        val url = if (local.exists()) local.absolutePath else r.url(sura)
        var startMs = 0; var endMs = -1
        // ٢٠٢٦/١٢/٢٠ (ITM-0482) — توقيت المستخدم **قبل** توقيت mp3quran: العلامات اللي
        // ضبطها في محرر التوقيت بتتحوّل مدد لكل آية، والمدى بيتاخد منها.
        // الحساب في `Qa482Timing.spans` (نقي ومتست)؛ الشاشة بتنفّذ بس.
        val fileName = String.format(java.util.Locale.ROOT, "%03d", sura) + ".mp3"
        val marks = try { Qa482.marksOf(requireContext(), fileName) } catch (e: Throwable) { emptyList() }
        val spans = if (marks.size >= 2) {
            try {
                val total = AyahTiming.range(timing, 1, QuranDb.SURA_AYAH_COUNTS[sura - 1])?.second ?: 0
                Qa482Timing.spans(marks, total)
            } catch (e: Throwable) { emptyList() }
        } else emptyList()
        val whole = from == 1 && to == QuranDb.SURA_AYAH_COUNTS[sura - 1]
        val sp0 = spans.firstOrNull { it.aya == from }
        if (sp0 != null) {
            startMs = sp0.fromMs
            endMs = spans.firstOrNull { it.aya == to }?.toMs ?: -1
        } else if (!whole) {
            val rg = AyahTiming.range(timing, from, to)
            if (rg == null) { toast("تحديد مدى الآيات غير متاح لهذا القارئ الآن؛ سيُشغَّل ملف السورة كاملًا"); }
            else { startMs = rg.first; endMs = rg.second }
        } else if (repeats[spRep.selectedItemPosition] != 1 && timing.isNotEmpty()) {
            AyahTiming.range(timing, 1, to)?.let { startMs = it.first; endMs = it.second }
        }
        requireContext().startService(Intent(requireContext(), PlayerService::class.java).apply {
            action = "PLAY"; putExtra("url", url); putExtra("title", "سورة " + QuranDb.SURA_NAMES[sura - 1] + " - " + r.name)
            putExtra("speed", speeds[spSpeed.selectedItemPosition]); putExtra("startMs", startMs); putExtra("endMs", endMs)
            putExtra("repeat", repeats[spRep.selectedItemPosition])
        })
        // الجلسة بقت شغالة — «تشغيل» بعد كده بيكمّل بدل ما يبدأ من الأول.
        started = true
    }

    private fun download() {
        val r = cur()
        if (!com.daftari.app.build.sys.SysBOffline.allowed(requireContext())) { toast("وضع «بلا شبكة» مفعّل — التحميل مش هيبدأ."); return }
        toast("جاري التحميل في الخلفية…")
        val dir = File(requireContext().filesDir, "quran_audio/${r.dirName}"); dir.mkdirs()
        val out = File(dir, String.format(java.util.Locale.ROOT, "%03d", sura) + ".mp3")
        Thread {
            val tmp = File(dir, out.name + ".part")
            val ok = try { URL(r.url(sura)).openStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }; tmp.renameTo(out) } catch (e: Throwable) { tmp.delete(); false }
            h.post { if (alive && isAdded) toast(if (ok) "تم التحميل" else "فشل التحميل، تأكد من الإنترنت") }
        }.start()
    }

    private fun updateLive() {
        if (reciters.isEmpty()) return
        val err = PlayerService.error
        val state = when { err != null -> err; PlayerService.isPlaying -> "يعمل الآن"; PlayerService.player != null -> "متوقف مؤقتًا"; else -> "جاهز" }
        tvStatus.text = state + (if (timingNote.isNotEmpty()) "\n" + timingNote else "")
        if (PlayerService.isPlaying && timing.isNotEmpty()) {
            val a = AyahTiming.ayahAt(timing, PlayerService.position())
            val t = ayahs.firstOrNull { it.first == a }?.second
            // رقم الآية جوّه ﴿﴾ عربي-هندي دايمًا (قرار ٦:٤٧م)
            if (t != null) tvAyah.text = t + " ﴿" + com.daftari.app.U.ayahNum(a) + "﴾"
        }
    }
    override fun onDestroyView() { alive = false; h.removeCallbacksAndMessages(null); super.onDestroyView() }
}
