package com.daftari.app.build.pray

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import java.time.LocalDate

/**
 * ITM-0137 — عدّاد ركعات ذكي.
 *
 * بيعدّ بالحساس القريب (proximity) لما تحط إيدك على الهاتف، بفاصل ١٫٥ ثانية عشان ما يتعدّش
 * مرتين لمسة واحدة، وكل ركعة باهتزاز. **التوجل محفوظ** (`Prefs.rakatProximity`) فما بيتصفّرش
 * لما تسيب الشاشة، والجهاز اللي بلا حساس بياخد **وضع اللمس** بزرار كبير — مش توست وبس.
 * والسجل بيتكتب باسم الصلاة ونوعها (فرض/سنة) وعدد الركعات، والعدد المستهدف بيتحفظ.
 *
 * اللي ما بتعملهوش: ما بتقولش لك إنت في أي ركعة من غير ما تحط إيدك، وما بتحكمش على صحة صلاتك.
 */
class PrayRakatSmart : Fragment(), SensorEventListener {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: Context
    private var count = 0
    private var lastTouchAt = 0L
    private var sensor: Sensor? = null
    private var near = false
    private var target = 2
    private var prayer = "الفجر"
    private var sunnah = false

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sm = ctx0.getSystemService(SensorManager::class.java)
        sensor = sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        val prefs = Prefs(ctx0)
        target = prefs.rakatTarget
        val sc = B2.screen(ctx0, "عدّاد الركعات", "لمسة على الهاتف = ركعة، والعدّ محفوظ")
        col = sc.col
        build()
        return sc.root
    }

    override fun onResume() {
        super.onResume()
        val sm = ctx0.getSystemService(SensorManager::class.java)
        if (sensor != null) try {
            sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    override fun onPause() {
        try { ctx0.getSystemService(SensorManager::class.java).unregisterListener(this) } catch (e: Throwable) {}
        super.onPause()
    }

    override fun onSensorChanged(e: SensorEvent) {
        val v = e.values.firstOrNull() ?: return
        val isNear = v < (sensor?.maximumRange ?: 5f)
        if (isNear && !near) bump()
        near = isNear
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    private fun bump() {
        val now = System.currentTimeMillis()
        if (now - lastTouchAt < 1500) return
        lastTouchAt = now
        count++
        try {
            val v = ctx0.getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        build()
    }

    private fun build() {
        val ctx = ctx0
        val prefs = Prefs(ctx)
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "عدّاد الركعات", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "لمسة على الهاتف = ركعة، والعدّ محفوظ", 11f, B2.SUB, center = true))

        val card = B2.card(ctx, 12, 14, 14)
        col.addView(card)
        card.addView(B2.t(ctx, PK.n(ctx, count), 54f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "ركعة · المستهدف " + PK.n(ctx, target), 12f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.progress(ctx, if (target > 0) count.toFloat() / target.toFloat() else 0f, 6))

        val hrow = PK.hrow(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        }
        PK.addW(hrow, B2.button(ctx, "+ ركعة", primary = true) { bump() }, 1f, 0)
        PK.addW(hrow, B2.button(ctx, "تصفير", primary = false) { count = 0; build() }, 1f, 8)
        card.addView(hrow)

        col.addView(B2.section(ctx, "إعداد الركعة", onDark = true))
        val sCard = B2.card(ctx, 12, 8, 14)
        col.addView(sCard)
        val toggleRow = B2.row(ctx, GlyphKind.VIBRATE, "العدّ بالحساس",
            if (sensor == null) "جهازك بلا حساس قريب — وضع اللمس شغّال" else "حط إيدك على الهاتف عند كل ركعة",
            toggle = prefs.rakatProximity)
        toggleRow.setOnClickListener {
            prefs.rakatProximity = !prefs.rakatProximity
            build()
        }
        sCard.addView(toggleRow)
        PK.hr(ctx, sCard, 2, 2)
        val pRow = B2.row(ctx, GlyphKind.CLOCK, "الصلاة", "", value = prayer)
        pRow.setOnClickListener {
            val items = PK.FIVE.toTypedArray()
            com.daftari.app.ui.design.Dlg.build(ctx).setTitle("الصلاة").setItems(items) { _, w ->
                prayer = items[w]; build()
            }.show()
        }
        sCard.addView(pRow)
        PK.hr(ctx, sCard, 2, 2)
        val typeRow = B2.row(ctx, GlyphKind.STAR, "النوع", "", value = if (sunnah) "سنة" else "فرض")
        typeRow.setOnClickListener { sunnah = !sunnah; build() }
        sCard.addView(typeRow)
        PK.hr(ctx, sCard, 2, 2)
        val tRow = B2.row(ctx, GlyphKind.TARGET, "المستهدف", "عدد الركعات في الصلاة", value = PK.n(ctx, target))
        tRow.setOnClickListener {
            val opts = intArrayOf(2, 3, 4, 5, 8, 11, 13)
            com.daftari.app.ui.design.Dlg.build(ctx).setTitle("المستهدف")
                .setItems(opts.map { PK.n(ctx, it) + " ركعة" }.toTypedArray()) { _, w ->
                    target = opts[w]; prefs.rakatTarget = target; build()
                }.show()
        }
        sCard.addView(tRow)

        col.addView(B2.button(ctx, "احفظ الركعات في السجل") {
            if (count <= 0) {
                Toast.makeText(ctx, "مفيش ركعات معدودة", Toast.LENGTH_SHORT).show()
            } else {
                PK.addRow(ctx, "rakat", org.json.JSONObject()
                    .put("d", LocalDate.now().toString())
                    .put("p", prayer)
                    .put("sunnah", sunnah)
                    .put("n", count))
                Toast.makeText(ctx, "اتسجّلت " + PK.n(ctx, count) + " ركعة (" + prayer + ")", Toast.LENGTH_SHORT).show()
                count = 0
                build()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })

        col.addView(B2.section(ctx, "آخر التسجيلات"))
        val lCard = B2.card(ctx, 12, 8, 14)
        col.addView(lCard)
        val rows = PK.rows(ctx, "rakat").takeLast(8).reversed()
        if (rows.isEmpty()) lCard.addView(B2.t(ctx, "مفيش تسجيل بعد", 11.5f, B2.MUTED))
        for (r in rows) {
            lCard.addView(B2.statRow(ctx, r.optString("d") + " · " + r.optString("p") + (if (r.optBoolean("sunnah")) " (سنة)" else ""),
                PK.n(ctx, r.optInt("n", 0)) + " ركعة"))
        }

        col.addView(B2.note(ctx, "الحساس بيتقرأ بس والشاشة مفتوحة، والفاصل 1.5 ثانية بين العدّتين. مفيش تسجيل في الخلفية ولا إذن إضافي."))
    }
}
