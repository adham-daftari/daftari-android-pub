package com.daftari.app.quran

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.library.LibScreenFragment
import com.daftari.app.library.Tafsir3
import com.daftari.app.prayer.AdhanStore
import com.google.android.material.bottomsheet.BottomSheetDialog
import org.json.JSONObject
import java.io.File
import java.net.URL

/** ورقة الآية: استماع (قارئ أو ملف شيخ)، تفسير، علامة مراجعة. */
object AyahSheet {
    private val ui = Handler(Looper.getMainLooper())

    /**
     * تفسير الميسر لآية، أو null لو غير متاح.
     * 2026-12-13: كان بيقرا `mu/mu_SSS.json` (نسخة QUL، سلسلة حقوق غير مؤكدة)، والنسخة دي خرجت من الحزمة.
     * بقى بيقرا `tafsir3/muyassar.json` — نفس النص من نسخة QuranEnc المتحقَّقة (٦٢٣٦/٦٢٣٦) اللي ليها مدخل في السجل.
     */
    fun muyassar(ctx: Context, sura: Int, ayah: Int): String? = try {
        Tafsir3.entry(ctx, "muyassar", sura, ayah)?.takeIf { !it.isMissing }?.paragraphs?.joinToString("\n\n")
    } catch (e: Throwable) { null }

    private fun timingOf(ctx: Context, r: Reciter, sura: Int): List<AyahTime> {
        val f = File(ctx.filesDir, "quran_timing/${r.id}_$sura.json")
        val txt = if (f.exists()) f.readText() else {
            if (!com.daftari.app.build.sys.SysBOffline.allowed(ctx)) return emptyList()
            val t = URL("https://mp3quran.net/api/v3/ayat_timing?surah=$sura&read=${r.id}").readText()
            AyahTiming.parse(t); f.parentFile?.mkdirs(); f.writeText(t); t
        }
        return AyahTiming.parse(txt)
    }

    fun show(ctx: Context, sura: Int, ayah: Int, onMarkChanged: () -> Unit = {}) {
        try { build(ctx, sura, ayah, onMarkChanged) } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun build(ctx: Context, sura: Int, ayah: Int, onMarkChanged: () -> Unit) {
        val prefs = Prefs(ctx)
        val res = ctx.resources
        val dlg = BottomSheetDialog(ctx)
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 24, 40, 40); background = res.getDrawable(R.drawable.bg_sheet, null) }
        fun tv(t: String, size: Float, color: Int, bold: Boolean = false, center: Boolean = false) = TextView(ctx).apply {
            text = t; textSize = size; setTextColor(color); if (center) gravity = Gravity.CENTER
            if (bold) try { typeface = res.getFont(R.font.amiri_bold) } catch (e: Throwable) {}
        }
        val ink = res.getColor(R.color.ink, null); val accent = res.getColor(R.color.accent, null); val gold = res.getColor(R.color.gold, null); val muted = res.getColor(R.color.muted, null)
        fun chip(label: String, f: () -> Unit) = TextView(ctx).apply {
            text = label; textSize = 14f; setTextColor(accent); setPadding(30, 16, 30, 16); background = res.getDrawable(R.drawable.bg_chip, null)
            isClickable = true; setOnClickListener { try { f() } catch (e: Throwable) { CrashGuard.log(e) } }
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = 14; topMargin = 10 }
        }
        fun label(t: String) = tv(t, 13f, 0xFFFAF7F1.toInt(), true).apply { setPadding(0, 22, 0, 4) }
        val bar = View(ctx).apply { setBackgroundColor(gold); layoutParams = LinearLayout.LayoutParams(90, 6).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = 16 } }
        col.addView(bar)
        col.addView(tv("سورة " + QuranDb.SURA_NAMES[sura - 1] + " • الآية " + U.digits("$ayah"), 18f, accent, true, true))
        val text = QuranDb.ayahs(ctx, sura).firstOrNull { it.first == ayah }?.second ?: ""
        col.addView(tv(text, 22f, ink, false, true).apply { setLineSpacing(0f, 1.6f); setPadding(0, 14, 0, 6)
            try { typeface = res.getFont(R.font.amiri) } catch (e: Throwable) {} })
        // QURAN-03: اقتباس الآية من هنا مباشرة — نفس مخزن شاشة «الاقتباسات».
        // الموضع (سورة/آية) بيتحفظ مع النص، فالمقتبس ما يضلّش صاحبه.
        if (text.isNotBlank()) {
            val qrow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_HORIZONTAL }
            qrow.addView(chip("❝ اقتبس") {
                com.daftari.app.build.quran.Q3Quote.save(ctx, text, sura, ayah, "")
                android.widget.Toast.makeText(ctx, "اتحفظ في الاقتباسات", android.widget.Toast.LENGTH_SHORT).show()
            })
            col.addView(qrow)
        }

        // ---- الاستماع
        col.addView(label("استمع إلى الآية"))
        val reciters = Reciters.all(ctx)
        val sheikhs = AdhanStore.userSheikhs(ctx)
        val names = reciters.map { it.label } + sheikhs.map { "ملفك: " + it.name + " (يُشغَّل الملف كاملًا)" }
        val sp = Spinner(ctx).apply { adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, names) }
        col.addView(sp)
        val status = tv("", 12f, muted)
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(chip("▶ شغّل") {
            val idx = sp.selectedItemPosition
            if (idx < 0) return@chip
            if (idx >= reciters.size) {
                val sh = sheikhs[idx - reciters.size]
                if (!File(sh.path).exists()) { status.text = "ملف هذا الشيخ لم يعد موجودًا"; return@chip }
                ctx.startService(Intent(ctx, PlayerService::class.java).apply { action = "PLAY"; putExtra("url", sh.path); putExtra("title", sh.name)
                    putExtra("speed", 1f); putExtra("startMs", 0); putExtra("endMs", -1); putExtra("repeat", 1) })
                status.text = "يُشغَّل ملف الشيخ كاملًا، لأنه لا يوجد توقيت للآيات في ملفك"; return@chip
            }
            val r = reciters[idx]
            status.text = "جاري تحضير الآية…"
            Thread {
                var msg = ""
                try {
                    val tm = timingOf(ctx, r, sura)
                    val rg = AyahTiming.range(tm, ayah, ayah)
                    if (rg == null) msg = "لا يتوفر توقيت لهذه الآية عند هذا القارئ"
                    else {
                        val local = File(ctx.filesDir, "quran_audio/${r.dirName}/" + String.format(java.util.Locale.ROOT, "%03d", sura) + ".mp3")
                        val url = if (local.exists()) local.absolutePath else r.url(sura)
                        ui.post { ctx.startService(Intent(ctx, PlayerService::class.java).apply { action = "PLAY"; putExtra("url", url)
                            putExtra("title", "سورة " + QuranDb.SURA_NAMES[sura - 1] + " آية " + com.daftari.app.U.digits("$ayah") + " - " + r.name)
                            putExtra("speed", 1f); putExtra("startMs", rg.first); putExtra("endMs", rg.second); putExtra("repeat", 1) }) }
                        msg = "يُشغَّل الآن"
                    }
                } catch (e: Throwable) { msg = "يحتاج اتصالًا بالإنترنت أول مرة لجلب توقيت الآية." }
                ui.post { status.text = msg }
            }.start()
        })
        row.addView(chip("■ إيقاف") { ctx.startService(Intent(ctx, PlayerService::class.java).apply { action = "STOP" }); status.text = "" })
        col.addView(row); col.addView(status)

        // ---- التفسير
        col.addView(label("التفسير"))
        val tafsirText = tv(muyassar(ctx, sura, ayah) ?: "لا يتوفر نص التفسير الميسر لهذه الآية", 15f, ink).apply { setLineSpacing(0f, 1.5f)
            try { typeface = res.getFont(R.font.amiri) } catch (e: Throwable) {} }
        val tafsirTitle = tv("التفسير الميسر (مجمع الملك فهد، عبر QuranEnc)", 12f, muted)
        val trow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        trow.addView(chip("الميسر") { tafsirTitle.text = "التفسير الميسر (مجمع الملك فهد، عبر QuranEnc)"; tafsirText.text = muyassar(ctx, sura, ayah) ?: "لا يتوفر نص التفسير الميسر لهذه الآية" })
        trow.addView(chip("ابن كثير (للسورة كاملة)") {
            val act = ctx as? AppCompatActivity ?: return@chip
            act.supportFragmentManager.beginTransaction().replace(R.id.container, LibScreenFragment.make("tafsir_sura", sura)).addToBackStack(null).commit(); dlg.dismiss()
        })
        col.addView(trow); col.addView(tafsirTitle)
        val sv = ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); addView(tafsirText); layoutParams = LinearLayout.LayoutParams(-1, (220 * ctx.resources.displayMetrics.density).toInt()) }
        col.addView(sv)

        // ---- العلامة
        col.addView(label("علامة مراجعة"))
        val mark = chip("") {}
        fun refresh() { mark.text = if (AyahMarks.has(ctx, sura, ayah)) "إزالة علامة المراجعة" else "علّم هذه الآية للمراجعة" }
        refresh()
        mark.setOnClickListener { AyahMarks.toggle(ctx, sura, ayah); refresh(); onMarkChanged() }
        col.addView(mark)
        dlg.setContentView(ScrollView(ctx).apply { addView(col) })
        dlg.show()
        try { dlg.behavior.skipCollapsed = true; dlg.behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }
}
