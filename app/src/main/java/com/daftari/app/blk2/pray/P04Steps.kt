package com.daftari.app.blk2.pray

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import com.daftari.app.data.Prefs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * PRAY-04 — خطواتي إلى المسجد: عدّاد خطوات حقيقي + المسافة للمسجد.
 *
 * المصدر: `TYPE_STEP_COUNTER` (عدّاد الجهاز التراكمي) — بناخد أول قراءة كخط أساس ونعرض الفرق.
 * المسافة haversine من `Prefs`، والخطوات المطلوبة = المسافة ÷ طول الخطوة.
 */
class P04Steps : Fragment() {

    private var baseline = -1f
    private var live: ((Int) -> Unit)? = null
    private var manager: SensorManager? = null
    private var listener: SensorEventListener? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val prefs = Prefs(ctx)
        val sc = B2.screen(ctx, "خطواتي إلى المسجد", "كم خطوة باقية للمسجد")
        val col = sc.col

        val stride = store.i("stride_cm", 75) / 100.0
        val hasMosque = store.s("mosque_lat").isNotBlank()
        val distance = if (hasMosque && prefs.locationSet) {
            haversineMeters(prefs.lat, prefs.lon,
                store.s("mosque_lat").toDoubleOrNull() ?: 0.0,
                store.s("mosque_lon").toDoubleOrNull() ?: 0.0)
        } else -1.0
        val needSteps = if (distance > 0) (distance / stride).roundToInt() else -1

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, if (needSteps > 0) com.daftari.app.U.digits(needSteps.toString()) else "—", 26f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "خطوة تقريبًا للمسجد", 11f, B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "الحساب", onDark = true))
        col.addView(B2.statRow(ctx, "المسافة", if (distance > 0) com.daftari.app.U.digits(String.format("%.0f", distance)) + " متر" else "—"))
        col.addView(B2.statRow(ctx, "طول الخطوة", com.daftari.app.U.digits(store.i("stride_cm", 75).toString()) + " سم"))
        col.addView(B2.statRow(ctx, "الخطوات المطلوبة", if (needSteps > 0) com.daftari.app.U.digits(needSteps.toString()) else "—"))
        if (distance < 0) col.addView(B2.note(ctx,
            if (!hasMosque) "مفيش مسجد محفوظ — احفظ موقع مسجدك تحت."
            else "موقعك مش متسجل، فالمسافة مش معروفة. حدّد موقعك من شاشة المواقيت."))

        // موضع المسجد بقى بيتحفظ من هنا. قبل كده كان بيتكتب من شاشة «الصمت في المسجد» بس،
        // ولما اتشالت بقت الشاشة دي مستحيلة تشتغل — بتوري «—» للأبد.
        col.addView(B2.section(ctx, "مسجدك", onDark = true))
        col.addView(B2.row(ctx, GlyphKind.TARGET, "احفظ موقعي الحالي كمسجد",
            sub = if (hasMosque) "محفوظ" else "لسه مش محفوظ", chevron = true,
            onClick = {
                if (!prefs.locationSet) {
                    com.daftari.app.tools.T.toast(ctx, "حدّد موقعك الأول من شاشة المواقيت.")
                } else {
                    store.set("mosque_lat", prefs.lat.toString())
                    store.set("mosque_lon", prefs.lon.toString())
                    com.daftari.app.tools.T.toast(ctx, "اتحفظ موقع المسجد.")
                    recreate()
                }
            }))

        col.addView(B2.section(ctx, "عدّاد الجهاز الآن", onDark = true))
        val counter = B2.t(ctx, "بيقرا…", 12f, B2.INK).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
        }
        col.addView(counter)
        live = { steps ->
            counter.text = "خطوات من أول ما فتحت الشاشة: " + steps + " · " +
                (if (needSteps > 0) "فاضل " + (needSteps - steps).coerceAtLeast(0) + " خطوة" else "المسافة مش معروفة")
        }

        col.addView(B2.section(ctx, "طول الخطوة"))
        for (cm in listOf(65, 75, 85)) {
            col.addView(B2.row(ctx, GlyphKind.FONT, com.daftari.app.U.digits(cm.toString()) + " سم", if (cm == store.i("stride_cm", 75)) "المختار" else null, chevron = true,
                onClick = {
                    store.setI("stride_cm", cm)
                    recreate()
                }))
        }
        col.addView(B2.note(ctx, "العدّاد بيعدّ من أول ما الشاشة تتفتح — مش سجل دائم. لو الجهاز مفيهوش عدّاد خطوات، الرقم بيفضل فاضي."))
        return sc.root
    }

    override fun onResume() {
        super.onResume()
        try {
            val sm = requireContext().getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val s = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
            manager = sm
            val l = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
                    val total = event.values[0]
                    if (baseline < 0f) baseline = total
                    live?.invoke((total - baseline).toInt())
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            listener = l
            sm.registerListener(l, s, SensorManager.SENSOR_DELAY_NORMAL)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    override fun onPause() {
        super.onPause()
        try { listener?.let { manager?.unregisterListener(it) } } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        listener = null
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
