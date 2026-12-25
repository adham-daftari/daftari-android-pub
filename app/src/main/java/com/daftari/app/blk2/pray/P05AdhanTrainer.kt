package com.daftari.app.blk2.pray

import android.os.Bundle
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * PRAY-05 — مدرّس الأذان والإقامة.
 *
 * بتشتغل على الوقت بس: وقت الأذان الحقيقي من `PrayerEngine`، وتأخير الإقامة اللي المستخدم بيحدده،
 * وعدّاد يقيس المدة اللي خدتها.
 *
 * مفيش نص أذان ولا إقامة مكتوب هنا: النصوص محتاجة مصدر معتمد، وبتظهر بلاسهولدر واضح.
 */
class P05AdhanTrainer : Fragment() {

    private var startedAt = 0L
    private var timer: ((Long) -> Unit)? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val prefs = Prefs(ctx)
        val sc = B2.screen(ctx, "مدرّس الأذان والإقامة", "الوقت والتأخير، من غير نص")
        val col = sc.col

        val next = try { PrayerEngine.nextPrayer(prefs) } catch (e: Throwable) { null }
        // توقيت العرض يتبع مدينة الصلاة مش توقيت الجهاز — نفس علّة `zoneOf`.
        val fmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone(PrayerEngine.zoneOf(prefs)) }
        val prayerName = next?.first ?: "—"
        val prayerTime: Date? = next?.second
        val iqamaDelay = store.i("iqama_" + prayerName, 15)
        val iqamaAt = if (prayerTime != null) Date(prayerTime.time + iqamaDelay * 60000L) else null

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, prayerName, 15f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx,
            if (prayerTime != null && iqamaAt != null)
                "أذان " + fmt.format(prayerTime) + " · إقامة " + fmt.format(iqamaAt) + " (+" + iqamaDelay + " دقيقة)"
            else "وقت الصلاة الجاي مش متاح — لازم موقع وطريقة حساب متسجلين.",
            11f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(card)

        col.addView(B2.section(ctx, "تأخير الإقامة", onDark = true))
        for (m in listOf(5, 10, 15, 20)) {
            col.addView(B2.row(ctx, GlyphKind.CLOCK, com.daftari.app.U.digits(m.toString()) + " دقيقة بعد الأذان", if (m == iqamaDelay) "المختار" else null, chevron = true,
                onClick = {
                    store.setI("iqama_" + prayerName, m)
                    recreate()
                }))
        }

        col.addView(B2.section(ctx, "قيس نفسك", onDark = true))
        val readout = B2.t(ctx, "اضغط «ابدأ» واقرأ، وبعدها «وقف»", 12f, B2.INK).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
        }
        col.addView(readout)
        timer = { ms -> readout.text = "المدة: " + com.daftari.app.U.digits(String.format("%.1f", ms / 1000f)) + " ثانية" }

        val buttons = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        }
        val start = B2.button(ctx, "ابدأ")
        val stop = B2.button(ctx, "وقف", primary = false)
        start.setOnClickListener { startedAt = SystemClock.elapsedRealtime() }
        stop.setOnClickListener {
            if (startedAt > 0L) {
                timer?.invoke(SystemClock.elapsedRealtime() - startedAt)
                startedAt = 0L
            }
        }
        buttons.addView(start, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        buttons.addView(stop, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = B2.dp(ctx, 8)
        })
        col.addView(buttons)

        // ٢٠ ديسمبر ٢٠٢٦ — النص الموثّق وصل (`library2/pray-05.json`، ١٨ مدخل بمصادرها)،
        // فالشاشة بقت بتقراه بدل رسالة «محتاج مصدر معتمد». وكل مدخل بيتعرض **بمصدره**،
        // ودرجته لو موجودة — قاعدة «مفيش نص ديني بلا مصدر» متطبّقة في العرض نفسه.
        col.addView(B2.section(ctx, "نص الأذان والإقامة بمصادره", onDark = true))
        val adhanEntries = com.daftari.app.build.pray.Content.visible(ctx, "pray-05")
        if (adhanEntries.isEmpty()) {
            col.addView(B2.t(ctx, "محتاج مصدر معتمد", 12f, B2.INK, bold = true).apply {
                background = B2.round(ctx, B2.CARD_IN, 8)
                setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            col.addView(B2.note(ctx, "الوحدة ما بتعرضش نص الأذان ولا الإقامة: مفيش في الشجرة نص موثّق بمرجعه، والقاعدة إن مفيش نص ديني يتكتب من غير مصدر."))
        } else {
            for (e in adhanEntries) {
                col.addView(B2.t(ctx, e.title, 13f, B2.INK, bold = true))
                col.addView(B2.t(ctx, e.body, 12f, B2.INK))
                col.addView(B2.t(ctx, "المصدر: " + e.source + (if (e.grade.isNotBlank()) " — " + e.grade else ""), 10.5f, B2.SUB))
            }
        }
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
