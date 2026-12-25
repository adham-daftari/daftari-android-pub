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

/**
 * PRAY-17 — التحكم في الأذان بالإيماءة: قلب الهاتف على وشه بيسكت الأذان.
 *
 * الحساب حقيقي: مستشعر التسارع، والوش لتحت = z ≤ -9.0 م/ث² لمدة 0.5 ثانية متصلة.
 * القراءة المعروضة جاية من المستشعر نفسه، مش رقم مكتوب.
 * مربوط بـ`AdhanPlayService`: الخدمة بتسجّل مستشعر التسارع طول ما الأذان شغال (لو
 * الميزة مفعّلة)، وبتبعت كل عيّنة لـ`FlipSilence.step` — والوش لتحت بيوقف الصوت،
 * ولما ترفع الموبايل الصوت بيرجع. الوحدة دي بتسجّل المستشعر وهي معروضة بس.
 */
class P17FlipSilence : Fragment() {

    private var manager: SensorManager? = null
    private var listener: SensorEventListener? = null
    private var live: ((Float) -> Unit)? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val sc = B2.screen(ctx, "قلب الهاتف يسكت الأذان", "إيماءة واحدة بدل ما تدوّر على الزرار")
        val col = sc.col

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.circle(ctx, GlyphKind.VIBRATE, 44).apply {
            layoutParams = LinearLayout.LayoutParams(B2.dp(ctx, 44), B2.dp(ctx, 44))
        })
        card.addView(B2.t(ctx, "قلب الهاتف على وشه = سكوت", 14f, B2.INK, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })
        card.addView(B2.t(ctx, "بيشتغل والأذان شغال بس. مش بيوقف التنبيه ولا بيأثر على المنبّه اللي بعده.", 11f, B2.MUTED).apply {
            setLineSpacing(0f, 1.45f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(card)

        col.addView(B2.section(ctx, "الإعداد", onDark = true))
        col.addView(B2.row(ctx, GlyphKind.TARGET, "الميزة مفعّلة", toggle = store.b("flip_on", true),
            onClick = {
                store.setB("flip_on", !store.b("flip_on", true))
                recreate()
            }))
        col.addView(B2.row(ctx, GlyphKind.CLOCK, "مدة الثبات المطلوبة", // `HOLD_MS` = 500 مللي ثانية — وحدة مطوّر، مش حاجة المستخدم يفهمها.
        // القيمة ثابتة (P17FlipSilence:120)، فبتتقال بكلام: نصف ثانية.
        value = "نصف ثانية"))

        col.addView(B2.section(ctx, "قراءة المستشعر الآن", onDark = true))
        val reading = B2.t(ctx, "مفيش قراءة", 12f, B2.INK).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        }
        col.addView(reading)
        live = { z ->
            val facingDown = z <= FlipSilence.FACE_DOWN_Z
            reading.text = "محور Z: " + com.daftari.app.U.digits(String.format("%.2f", z)) + " م/ث² · " +
                (if (facingDown) "الوش لتحت — الأذان هيسكت" else "الوضع عادي")
        }

        val has = try {
            (ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager).getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        } catch (e: Throwable) { false }
        col.addView(B2.note(ctx, if (has) "المستشعر موجود على الجهاز — القراءة تحت بتتحدث مع كل حركة."
        else "الجهاز ده مفيهوش مستشعر تسارع، فالميزة مش هتشتغل عليه."))
        return sc.root
    }

    override fun onResume() {
        super.onResume()
        // ٢٤ ديسمبر ٢٠٢٦ — وضع اللقطات: مستشعر التسارع بيسلّم عيّنة مع كل حركة، والنافذة
        // ما بتهدأش أبدًا. مش بنسجّله في وضع التصوير؛ الشاشة بتترسم من غير قراءة حيّة.
        if (com.daftari.app.ui.design.ShotMode.on(activity)) {
            android.util.Log.i("DAFTARI_SHOT", "P17FlipSilence no_tick=true — المستشعر مش مسجّل")
            return
        }
        try {
            val sm = requireContext().getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val s = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
            manager = sm
            val l = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
                    val z = event.values[2]
                    FlipSilence.onSample(z, android.os.SystemClock.elapsedRealtime())
                    live?.invoke(z)
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            listener = l
            sm.registerListener(l, s, SensorManager.SENSOR_DELAY_UI)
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
}

/** منطق الإيماءة: عتبة ومدة، والحالة محسوبة من عيّنات المستشعر الحقيقية. */
object FlipSilence {
    const val FACE_DOWN_Z = -9.0f
    const val HOLD_MS = 500L

    /** قرار من `step`: مفيش تغيير، أو وقّف الصوت، أو رجّعه. */
    const val NONE = 0
    const val PAUSE = 1
    const val RESUME = 2

    private var since = 0L
    @Volatile private var silenced = false

    fun onSample(z: Float, nowMs: Long) {
        if (z <= FACE_DOWN_Z) {
            if (since == 0L) since = nowMs
            if (nowMs - since >= HOLD_MS) silenced = true
        } else {
            since = 0L
            silenced = false
        }
    }

    fun shouldSilence(): Boolean = silenced

    /** تصفير الحالة — بيتنادى مع بداية كل أذان ونهايته. */
    fun reset() {
        since = 0L
        silenced = false
    }

    /**
     * قرار الخدمة من عيّنة واحدة: `PAUSE` لما الوش يفضل لتحت المدة المطلوبة،
     * `RESUME` لما الموبايل يرجع يتعدل والصوت كان موقوف، وغير كده `NONE`.
     * البارامتر `paused` هو اللي بيمنع تكرار الأوامر مع كل عيّنة.
     */
    fun step(z: Float, nowMs: Long, paused: Boolean): Int {
        onSample(z, nowMs)
        return when {
            silenced && !paused -> PAUSE
            !silenced && paused -> RESUME
            else -> NONE
        }
    }
}
