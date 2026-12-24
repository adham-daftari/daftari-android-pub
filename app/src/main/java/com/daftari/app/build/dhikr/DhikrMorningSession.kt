package com.daftari.app.build.dhikr

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.quran.PlayerService
import com.daftari.app.quran.QuranDb
import com.daftari.app.quran.Reciters
import java.util.Locale

/**
 * DHIKR-16 — جلسة الصباح بلا صوت آلي.
 *
 * **اللي بيعمله:** تبني جلسة واحدة من تلاوات بشرية (سورة + قارئ من اللي في التطبيق)،
 * وتشغّلها **قايمة متصلة**: السورة اللي بعدها بتبدأ لوحدها، والتشغيل بيفضل على شاشة القفل
 * بنفس إشعار المشغل (`PlayerService`).
 *
 * **المدة:** بتتقرا من الملف المحلي لو السورة متحمّلة (`MediaPlayer.duration`). اللي مش متحمّل
 * بيعرض «—» والسطر بيقول إن مدته تُحسب بعد التحميل — **مفيش مدة تقديرية مخترعة**، والمجموع
 * بيجمع المعروف بس ويقول كام عنصر لسه.
 *
 * **اللي ما بيعملهوش دلوقتي:** مهام اليوم مش داخلة الجلسة — مخزن المهام مالوش واجهة مقروءة
 * من هنا (`TasksFragment` شاشة، مش مخزن). البند مكتمل في التلاوات، وناقص فيه ربط المهام.
 *
 * **المحتوى:** السور والقُرّاء من التطبيق نفسه (`QuranDb` · `Reciters`)، ومفيش نص مكتوب هنا.
 * **المخزن:** `DK` — `morning`: `[{sura, rid}]` بالترتيب.
 */
class DhikrMorningSession : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "جلسة الصباح", "تلاوات متصلة تكمّل على شاشة القفل")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "جلسة الصباح", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "تلاوات متصلة تكمّل على شاشة القفل", 11f, B2.SUB, center = true))

        val reciters = Reciters.all(ctx)
        val items = DK.rows(ctx, "morning")

        if (items.isEmpty()) {
            val e = B2.card(ctx, 12, 14, 14)
            col.addView(e)
            e.addView(B2.t(ctx, "الجلسة فاضية", 13f, B2.INK, bold = true, center = true))
            e.addView(B2.t(ctx, "ضيف سورة وقارئها، والجلسة تشتغل ورا بعضها.", 11f, B2.MUTED, center = true))
        }

        var knownMs = 0L
        var unknown = 0

        for ((idx, it) in items.withIndex()) {
            val sura = it.optInt("sura", 0)
            val rid = it.optInt("rid", -1)   // Reciter.id عدا صحيح، مش نص
            val reciter = reciters.firstOrNull { r -> r.id == rid }
            val card = B2.card(ctx, 12, 10, 13)
            col.addView(card)
            card.addView(B2.t(ctx, U.digits((idx + 1).toString()) + ". " + (QuranDb.SURA_NAMES.getOrNull(sura - 1) ?: "—"), 15f, B2.INK, bold = true))
            card.addView(B2.t(ctx, reciter?.label ?: "القارئ مش موجود في النسخة", 11f, B2.MUTED))
            val d = if (reciter == null) null else durationOf(ctx, reciter.dirName, sura)
            if (d == null) {
                unknown++
                card.addView(B2.t(ctx, "المدة تُحسب بعد التحميل", 10.5f, B2.MUTED))
            } else {
                knownMs += d
                card.addView(B2.t(ctx, "المدة " + mmss(d), 10.5f, B2.MUTED))
            }
            card.setOnLongClickListener {
                AlertDialog.Builder(ctx).setMessage("تحذف السورة من الجلسة؟")
                    .setPositiveButton("احذف") { _, _ -> DK.dropRow(ctx, "morning", it.optString("id")); build() }
                    .setNegativeButton("رجوع", null).show()
                true
            }
        }

        if (items.isNotEmpty()) {
            col.addView(B2.section(ctx, "المجموع"))
            val total = B2.card(ctx, 12, 10, 13)
            col.addView(total)
            total.addView(B2.statRow(ctx, "المدة المعروفة", if (knownMs > 0) mmss(knownMs) else "—", big = true))
            total.addView(B2.t(ctx,
                if (unknown == 0) "كل عناصر الجلسة مدتها معروفة (من ملفاتها المحلية)."
                else "فيه " + DK.n(ctx, unknown) + " عنصر لسه مش متحمّل، فمدته مش داخلة المجموع.",
                10.5f, B2.MUTED))
        }

        // مهام اليوم — قراءة من مخزن المهام نفسه (`TodoStore`)، مفيش نسخة تانية من المهام هنا.
        val openTasks = try {
            com.daftari.app.data.TodoStore.filter(com.daftari.app.data.TodoStore.all(ctx), "day", java.time.LocalDate.now())
                .filter { !it.done }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); emptyList<com.daftari.app.data.Todo>() }
        col.addView(B2.section(ctx, "مهام اليوم", DK.n(ctx, openTasks.size)))
        val tCard = B2.card(ctx, 12, 10, 13)
        col.addView(tCard)
        if (openTasks.isEmpty()) {
            tCard.addView(B2.t(ctx, "مفيش مهام مفتوحة النهاردة", 12f, B2.INK, bold = true))
            tCard.addView(B2.t(ctx, "المهام بتيجي من شاشة المهام؛ اللي تضيفه هناك يظهر هنا.", 10.5f, B2.MUTED))
        } else {
            for (t2 in openTasks.take(6)) {
                val time = if (t2.dueMin < 0) "" else U.digits(String.format(Locale.ROOT, "%02d:%02d", t2.dueMin / 60, t2.dueMin % 60)) + " · "
                tCard.addView(B2.row(ctx, GlyphKind.CHECK, t2.title, time + "من مهام اليوم"))
            }
            if (openTasks.size > 6) tCard.addView(B2.t(ctx, "و" + DK.n(ctx, openTasks.size - 6) + " مهام تانية في شاشة المهام", 10f, B2.MUTED))
        }

        col.addView(B2.button(ctx, "ضيف تلاوة") { addItem(reciters) }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })

        if (items.isNotEmpty()) {
            col.addView(B2.button(ctx, "شغّل الجلسة", primary = false) { play(items, reciters) }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 6)
                }
            })
        }

        col.addView(B2.note(ctx, "التشغيل قايمة متصلة في مشغل التطبيق: السورة اللي بعدها بتبدأ لوحدها، والتحكم بيفضل في إشعار المشغل على شاشة القفل. التلاوات من قُرّاء التطبيق، ومفيش صوت آلي."))
        col.addView(B2.note(ctx, "مهام اليوم معروضة للقراءة من مخزن المهام نفسه — الشاشة دي مش بتعدّل فيها. والتلاوات بتشتغل ورا بعضها من غير صوت آلي."))
    }

    private fun addItem(reciters: List<com.daftari.app.quran.Reciter>) {
        val ctx = ctx0
        val names = QuranDb.SURA_NAMES.toTypedArray()
        AlertDialog.Builder(ctx).setTitle("اختار السورة")
            .setItems(names) { _, s ->
                val sura = s + 1
                if (reciters.isEmpty()) { Toast.makeText(ctx, "مفيش قُرّاء في النسخة", Toast.LENGTH_SHORT).show(); return@setItems }
                AlertDialog.Builder(ctx).setTitle("القارئ")
                    .setItems(reciters.map { it.label }.toTypedArray()) { _, r ->
                        DK.addRow(ctx, "morning", org.json.JSONObject().put("sura", sura).put("rid", reciters[r].id))
                        build()
                    }
                    .setNegativeButton("إلغاء", null).show()
            }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun play(items: List<org.json.JSONObject>, reciters: List<com.daftari.app.quran.Reciter>) {
        val ctx = ctx0
        val urls = ArrayList<String>()
        val titles = ArrayList<String>()
        for (it in items) {
            val sura = it.optInt("sura", 0)
            val reciter = reciters.firstOrNull { r -> r.id == it.optInt("rid", -1) } ?: continue
            if (sura !in 1..QuranDb.SURA_NAMES.size) continue
            urls.add(reciter.url(sura))
            titles.add("سورة " + QuranDb.SURA_NAMES[sura - 1] + " - " + reciter.label)
        }
        if (urls.isEmpty()) { Toast.makeText(ctx, "مفيش عناصر صالحة في الجلسة", Toast.LENGTH_SHORT).show(); return }
        try {
            PlayerService.playQueue(ctx, urls, titles)
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            Toast.makeText(ctx, "تعذّر بدء التشغيل", Toast.LENGTH_SHORT).show()
        }
    }

    /** مدة السورة من ملفها المحلي لو موجود. null = مش متحمّلة، فمفيش مدة تُقال. */
    private fun durationOf(ctx: android.content.Context, dirName: String, sura: Int): Long? {
        return try {
            val f = java.io.File(ctx.filesDir, "quran_audio/" + dirName + "/" + String.format(Locale.ROOT, "%03d", sura) + ".mp3")
            if (!f.exists()) null else {
                val mp = android.media.MediaPlayer()
                try {
                    mp.setDataSource(f.absolutePath); mp.prepare()
                    val d = mp.duration.toLong()
                    if (d > 0) d else null
                } finally { try { mp.release() } catch (e: Throwable) {} }
            }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null }
    }

    private fun mmss(ms: Long): String {
        val total = ms / 1000
        return U.digits(String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60))
    }
}
