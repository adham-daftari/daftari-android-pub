package com.daftari.app.build.pray

import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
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
import java.time.LocalDate

/**
 * ITM-0503 — دفتر رصد شخصي للفجر والشفق.
 *
 * بتسجّل وقت ما شفته بعينك (فجر أو انتهاء شفق)، مع درجة صفاء السماء وملاحظة، والشاشة
 * بتقارنه بالوقت المحسوب بنفس الزاوية اللي تختارها، وبتعرض الفرق بالدقايق على رسم بياني.
 *
 * **مهم:** الرصد هنا رصد شخصي لمكان واحد (إحداثيات المكان المختار في التطبيق). الفرق
 * اللي بتشوفه هو فرق بين حساب فلكي وملاحظة بالعين — مش حكم شرعي، ومش تصحيح تلقائي
 * لمواقيت الأذان.
 */
class PrayDawnLog : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "دفتر رصد الفجر", "اللي شفته بعينك، مقابل المحسوب")
        col = sc.col
        build()
        return sc.root
    }

    private fun computed(date: LocalDate, kind: String, angle: Double): Int? {
        val prefs = Prefs(ctx0)
        val tz = com.daftari.app.prayer.PrayerEngine.zoneOf(prefs).rules.getOffset(java.time.Instant.now()).totalSeconds / 3600.0
        return Sun.crossing(prefs.lat, prefs.lon, tz, date.dayOfYear, angle, kind == "fajr")
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "دفتر رصد الفجر", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "اللي شفته بعينك، مقابل المحسوب", 11f, B2.SUB, center = true))
        col.addView(B2.t(ctx, B2.dateLine(ctx), 11f, B2.SUB, center = true))

        // الزاوية بتتخزّن بأعشار الدرجة (١٨٠ = ١٨° · ١٩٥ = ١٩٫٥°) فمافيش تقريب ولا تحويل مكتوب بالإيد.
        val angleTenths = PK.i(ctx, "obs_angle_t", 180)
        val angle = -angleTenths / 10.0
        val rows = PK.rows(ctx, "obs").sortedByDescending { it.optString("d") }

        val aCard = B2.card(ctx, 12, 10, 14)
        col.addView(aCard)
        val aRow = B2.row(ctx, GlyphKind.TARGET, "زاوية المقارنة", "الفرق بيتحسب بالنسبة للزاوية دي",
            value = angleLabel(angleTenths))
        aRow.setOnClickListener {
            val opts = intArrayOf(180, 195, 175, 150, 120)
            val labels = opts.map { angleLabel(it) }.toTypedArray()
            AlertDialog.Builder(ctx).setTitle("زاوية المقارنة").setItems(labels) { _, w ->
                PK.setI(ctx, "obs_angle_t", opts[w])
                build()
            }.show()
        }
        aCard.addView(aRow)

        // الرسم البياني للفروق
        val diffs = ArrayList<Float>()
        val labels = ArrayList<String>()
        for (r in rows.take(12).reversed()) {
            val d = try { LocalDate.parse(r.optString("d")) } catch (e: Throwable) { continue }
            val c = computed(d, r.optString("kind", "fajr"), angle) ?: continue
            diffs.add((r.optInt("at", 0) - c).toFloat())
            labels.add(PK.n(ctx, d.dayOfMonth))
        }
        if (diffs.isNotEmpty()) {
            val chart = B2.card(ctx, 12, 10, 14)
            col.addView(chart)
            chart.addView(B2.t(ctx, "الفرق بالدقايق (الرصد − المحسوب)", 12f, B2.INK, bold = true))
            chart.addView(DiffChart(ctx, diffs.toFloatArray()), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 110)).apply {
                topMargin = B2.dp(ctx, 8)
            })
            chart.addView(B2.t(ctx, "فوق الخط = رصدت متأخر عن المحسوب · تحته = رصدت قبل المحسوب · المدى " +
                PK.n(ctx, Math.round(diffs.minOrNull() ?: 0f).toInt()) + " لـ " + PK.n(ctx, Math.round(diffs.maxOrNull() ?: 0f).toInt()) + " دقيقة", 10.5f, B2.MUTED))
        }

        col.addView(B2.section(ctx, "الرصدات", PK.n(ctx, rows.size)))
        if (rows.isEmpty()) {
            val e = B2.card(ctx, 12, 14, 14)
            col.addView(e)
            e.addView(B2.t(ctx, "مفيش رصد مسجّل", 13f, B2.INK, bold = true, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            e.addView(B2.t(ctx, "سجّل أول رصد: الوقت اللي شفت فيه الفجر، ودرجة صفاء السما.", 11f, B2.MUTED, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        }
        for (r in rows.take(20)) {
            val d = try { LocalDate.parse(r.optString("d")) } catch (e: Throwable) { LocalDate.now() }
            val c = computed(d, r.optString("kind", "fajr"), angle)
            val at = r.optInt("at", 0)
            val diff = if (c == null) null else at - c
            val card = B2.card(ctx, 12, 10, 13)
            col.addView(card)
            val head = PK.hrow(ctx)
            head.addView(B2.t(ctx, if (r.optString("kind") == "fajr") "فجر" else "انتهاء الشفق", 14f, B2.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(B2.chipView(ctx, U.gregorian(d, Prefs(ctx).arabicDigits), false))
            card.addView(head)
            card.addView(B2.t(ctx, "الرصد: " + hm(at) + "  ·  المحسوب: " + (if (c == null) "—" else hm(c)) +
                (if (diff == null) "" else "  ·  الفرق " + PK.n(ctx, diff) + " دقيقة"), 11.5f, B2.MUTED).apply {
                setPadding(0, B2.dp(ctx, 4), 0, 0)
            })
            card.addView(B2.t(ctx, "صفاء السما: " + PK.n(ctx, r.optInt("clarity", 3)) + " / " + PK.n(ctx, 5) +
                (if (r.optString("note").isBlank()) "" else "  ·  " + r.optString("note")), 11f, B2.INK))
            card.setOnLongClickListener {
                AlertDialog.Builder(ctx).setMessage("تحذف رصد " + d + "؟")
                    .setPositiveButton("احذف") { _, _ -> PK.dropRow(ctx, "obs", r.optString("id")); build() }
                    .setNegativeButton("رجوع", null).show()
                true
            }
        }

        col.addView(B2.button(ctx, "سجّل رصد") { ask() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })

        col.addView(B2.note(ctx, "الدفتر بيسجّل ملاحظتك على مكانك الحالي. الفرق مش تصحيح تلقائي لمواقيت الأذان — لو لقيت فرق ثابت تقدر تظبّط فروق الأذان من إعدادات المواقيت بنفسك."))
    }

    private fun ask() {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val time = EditText(ctx).apply { hint = "الوقت 24 ساعة مثل 05:12"; textSize = 15f }
        val clarity = EditText(ctx).apply { hint = "صفاء السما 1-5"; textSize = 15f }
        val note = EditText(ctx).apply { hint = "ملاحظة (اختياري)"; textSize = 15f }
        box.addView(time); box.addView(clarity); box.addView(note)
        AlertDialog.Builder(ctx).setTitle("رصد جديد").setView(box)
            .setPositiveButton("فجر") { _, _ -> save(time.text.toString(), clarity.text.toString(), note.text.toString(), "fajr") }
            .setNeutralButton("انتهاء الشفق") { _, _ -> save(time.text.toString(), clarity.text.toString(), note.text.toString(), "shafaq") }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun save(time: String, clarity: String, note: String, kind: String) {
        val ctx = ctx0
        val t = com.daftari.app.U.latin(time.trim())
        val parts = t.split(":", "٫", ".")
        val h = parts.getOrNull(0)?.toIntOrNull()
        val m = parts.getOrNull(1)?.toIntOrNull()
        if (parts.size != 2 || h == null || m == null || h !in 0..23 || m !in 0..59) {
            Toast.makeText(ctx, "الوقت بصيغة 24 ساعة (مثال 05:12)", Toast.LENGTH_LONG).show()
            return
        }
        val cl = (com.daftari.app.U.parseInt(clarity) ?: 3).coerceIn(1, 5)
        PK.addRow(ctx, "obs", org.json.JSONObject()
            .put("d", LocalDate.now().toString())
            .put("kind", kind)
            .put("at", h * 60 + m)
            .put("clarity", cl)
            .put("note", note.trim()))
        Toast.makeText(ctx, "اتسجّل الرصد", Toast.LENGTH_SHORT).show()
        build()
    }

    private fun hm(mins: Int): String {
        val m = ((mins % 1440) + 1440) % 1440
        return PK.ns(ctx0, String.format(java.util.Locale.ROOT, "%02d:%02d", m / 60, m % 60))
    }

    private fun angleLabel(tenths: Int): String {
        val whole = tenths / 10
        val frac = tenths % 10
        return if (frac == 0) PK.n(ctx0, whole) + "°"
        else PK.n(ctx0, whole) + "٫" + PK.n(ctx0, frac) + "°"
    }
}

/** أعمدة الفروق بالدقايق، والخط الأفقي هو الصفر. */
class DiffChart(ctx: Context, private val vals: FloatArray) : View(ctx) {
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val zero = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = B2.dp(context, 1).toFloat() }

    override fun onDraw(canvas: Canvas) {
        if (vals.isEmpty()) return
        val w = width.toFloat()
        val h = height.toFloat()
        var maxAbs = 1f
        for (v in vals) maxAbs = Math.max(maxAbs, Math.abs(v))
        val mid = h / 2f
        zero.color = 0x66C9A227
        canvas.drawLine(0f, mid, w, mid, zero)
        val bw = w / (vals.size * 1.6f)
        vals.forEachIndexed { i, v ->
            val x = (i + 0.3f) * (w / vals.size)
            val len = (v / maxAbs) * (mid - B2.dp(context, 4))
            bar.color = if (v >= 0) B2.GOLD else 0xFF9B2C2C.toInt()
            if (v >= 0) canvas.drawRect(x, mid - len, x + bw, mid, bar)
            else canvas.drawRect(x, mid, x + bw, mid - len, bar)
        }
    }
}
