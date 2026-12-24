package com.daftari.app.build.dhikr

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * PRAY-21 — مواقيت جماعة مسجدي.
 *
 * **اللي بيعمله:** لكل مسجد يضيفه المستخدم (اسم + إحداثيات) بيكتب **مواقيت الإقامة بنفسه**
 * لكل صلاة، والشاشة بتعرض أذان اليوم من محرك المواقيت + إقامة المسجد + **عدّ تنازلي** للصلاة
 * الجاية. العدّ محسوب بـ`java.time` على توقيت الجهاز، فالتوقيت الصيفي والمناطق الزمنية
 * بيتحسبوا من المكتبة نفسها مش بحسبة يدوية.
 *
 * **اللي ما بيعملهوش دلوقتي — ومكتوب على الشاشة:** الأذان المجدول **لسه بيستخدم مواقيت
 * الحساب**، مش وقت الإقامة. الربط ده محتاج مسار في `AdhanScheduler` (ملف مش بتاعي)، والشاشة
 * بتقول الحقيقة بدل ما تدّعي إنه متوصّل.
 *
 * **الصلاحيات:** مفيش تتبع. الإحداثيات بتتاخد من موقعك وقت الإضافة (اختياري) أو بتتكتب.
 * **المخزن:** `DK` — `mosques`: `{id, name, lat, lon, iq_f, iq_d, iq_a, iq_m, iq_i}`.
 */
class PrayMosqueIqama : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    /** مفاتيح الصلوات الخمس ومفتاح الإقامة المقابل لكل واحدة. */
    private val iqKeys = listOf(
        "الفجر" to "iq_f", "الظهر" to "iq_d", "العصر" to "iq_a", "المغرب" to "iq_m", "العشاء" to "iq_i"
    )

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "مواقيت جماعة مسجدي", "إقامة مسجدك والعدّ التنازلي")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        val prefs = Prefs(ctx)
        col.addView(B2.t(ctx, "مواقيت جماعة مسجدي", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "إقامة مسجدك والعدّ التنازلي", 11f, B2.SUB, center = true))

        val mosques = DK.rows(ctx, "mosques")
        if (mosques.isEmpty()) {
            val e = B2.card(ctx, 12, 14, 14)
            col.addView(e)
            e.addView(B2.t(ctx, "مفيش مسجد مضاف", 13f, B2.INK, bold = true, center = true))
            e.addView(B2.t(ctx, "ضيف مسجدك واكتب مواقيت إقامته، والشاشة تحسب العدّ التنازلي.", 11f, B2.MUTED, center = true))
        }

        val zone = ZoneId.systemDefault()
        val now = java.time.ZonedDateTime.now(zone)

        for (m in mosques) {
            val card = B2.card(ctx, 12, 12, 14)
            col.addView(card)
            card.addView(B2.t(ctx, m.optString("name"), 16f, B2.INK, bold = true))

            val la = m.optString("lat").toDoubleOrNull()
            val lo = m.optString("lon").toDoubleOrNull()
            if (la == null || lo == null) {
                card.addView(B2.t(ctx, "مفيش إحداثيات محفوظة — احذف المسجد وضيفه تاني بموقعه.", 11f, B2.MUTED))
            } else {
                val times = try {
                    PrayerEngine.timesFor(la, lo, prefs.method, prefs.madhhab, LocalDate.now(zone), zone)
                } catch (e: Throwable) { emptyMap<String, java.util.Date>() }

                for ((prayer, key) in iqKeys) {
                    val adhan = times[prayer]
                    val iq = m.optString(key)
                    val line = if (adhan == null) prayer + " — مواقيت الحساب مش متاحة"
                    else prayer + " · أذان " + clock(adhan.time, zone) + (if (iq.isBlank()) " · إقامة غير مكتوبة" else " · إقامة " + iq)
                    card.addView(B2.statRow(ctx, line, ""))
                }

                // العدّ التنازلي: أقرب إقامة مكتوبة لسه مجتش النهاردة، وإلا فجر بكرة.
                val next = nextIqama(m, now, zone)
                if (next == null) {
                    card.addView(B2.t(ctx, "اكتب وقت إقامة واحد على الأقل عشان العدّ يشتغل.", 11f, B2.MUTED))
                } else {
                    val (prayer, at) = next
                    val mins = java.time.Duration.between(now, at).toMinutes().coerceAtLeast(0L)
                    card.addView(B2.statRow(ctx, "الجاية: " + prayer + " " + clock(at.toInstant().toEpochMilli(), zone),
                        "باقي " + dur(ctx, mins)))
                }
                card.addView(B2.t(ctx, "الأذان المجدول لسه على مواقيت الحساب — ربطه بإقامة المسجد محتاج مسار في الجدولة.", 10f, B2.MUTED))
            }

            card.setOnLongClickListener {
                AlertDialog.Builder(ctx).setMessage("تحذف «" + m.optString("name") + "»؟")
                    .setPositiveButton("احذف") { _, _ -> DK.dropRow(ctx, "mosques", m.optString("id")); build() }
                    .setNegativeButton("رجوع", null).show()
                true
            }
        }

        col.addView(B2.button(ctx, "ضيف مسجد") { addMosque() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })
        col.addView(B2.note(ctx, "العدّ التنازلي بيتحسب بـjava.time على توقيت الجهاز، فالتوقيت الصيفي والمناطق الزمنية من المكتبة نفسها. اضغط طويل على مسجد لحذفه."))
    }

    /** أقرب إقامة مكتوبة بعد «الآن». لو مفيش، فجر بكرة بنفس وقت الإقامة. */
    private fun nextIqama(m: org.json.JSONObject, now: java.time.ZonedDateTime, zone: ZoneId): Pair<String, java.time.ZonedDateTime>? {
        val written = iqKeys.mapNotNull { (prayer, key) ->
            val raw = m.optString(key).trim()
            if (raw.isBlank()) return@mapNotNull null
            val t = parseHm(raw) ?: return@mapNotNull null
            prayer to t
        }
        if (written.isEmpty()) return null
        for ((prayer, t) in written) {
            val at = now.toLocalDate().atTime(t).atZone(zone)
            if (at.isAfter(now)) return prayer to at
        }
        // كل إقامات النهاردة عدّت — الجاية فجر بكرة.
        val fajr = written.first()
        return fajr.first to now.toLocalDate().plusDays(1).atTime(fajr.second).atZone(zone)
    }

    /** "05:30" أو "٥:٣٠" — الأرقام اللاتينية مطلوبة، والقبول للأرقام الهندية هنا تسامح مش قاعدة. */
    private fun parseHm(raw: String): LocalTime? = try {
        val latin = U.latin(raw).replace("٫", ":").replace(".", ":").trim()
        val parts = latin.split(":")
        if (parts.size != 2) null
        else {
            val h = parts[0].toIntOrNull()
            val mi = parts[1].toIntOrNull()
            if (h == null || mi == null || h !in 0..23 || mi !in 0..59) null else LocalTime.of(h, mi)
        }
    } catch (e: Throwable) { null }

    private fun clock(ms: Long, z: ZoneId): String = try {
        val t = java.time.Instant.ofEpochMilli(ms).atZone(z).toLocalTime()
        U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", t.hour, t.minute))
    } catch (e: Throwable) { "—" }

    private fun dur(ctx: android.content.Context, mins: Long): String {
        val h = mins / 60
        val r = mins % 60
        return when {
            h <= 0L -> U.digits(r.toString()) + " دقيقة"
            r == 0L -> U.digits(h.toString()) + " ساعة"
            else -> U.digits(h.toString()) + " س " + U.digits(r.toString()) + " د"
        }
    }

    private fun addMosque() {
        val ctx = ctx0
        val prefs = Prefs(ctx)
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val name = EditText(ctx).apply { hint = "اسم المسجد"; textSize = 15f }
        val iq = EditText(ctx).apply { hint = "الإقامات: فجر,ظهر,عصر,مغرب,عشاء — مثل 05:00,13:15,,,18:10"; textSize = 13f }
        box.addView(name)
        box.addView(iq)
        AlertDialog.Builder(ctx).setTitle("مسجد جديد").setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val n = name.text.toString().trim()
                if (n.isBlank()) { Toast.makeText(ctx, "اكتب اسم المسجد", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                if (!prefs.locationSet) { Toast.makeText(ctx, "حدّد موقعك من شاشة المواقيت الأول", Toast.LENGTH_LONG).show(); return@setPositiveButton }
                val parts = U.latin(iq.text.toString()).split(",")
                val o = org.json.JSONObject()
                    .put("name", n)
                    .put("lat", prefs.lat.toString())
                    .put("lon", prefs.lon.toString())
                for ((idx, key) in iqKeys.map { it.second }.withIndex()) {
                    val v = parts.getOrNull(idx)?.trim() ?: ""
                    o.put(key, if (parseHm(v) != null) v else "")
                }
                DK.addRow(ctx, "mosques", o)
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
