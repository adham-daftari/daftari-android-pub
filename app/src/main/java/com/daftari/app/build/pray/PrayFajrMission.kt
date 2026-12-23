package com.daftari.app.build.pray

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * ITM-0129 — منبّه فجر لا يُسكَت إلا بفعل حقيقي.
 *
 * **اللي بيشتغل فعلًا هنا:** شاشة المهمة نفسها بثلاث مهام حقيقية:
 *  ١. **مسح رمز QR** — الشاشة بتولّد الرمز اللي تطبعه وتحطه عند مكان الوضوء (ZXing محليًا)،
 *     والتحقّق بكاميرا الجهاز وفك الرمز على الجهاز. مفيش إنترنت ولا رفع صورة.
 *  ٢. **مشي خطوات** — عدّاد خطوات بحساس التسارع (تقريبي، بلا أي إذن إضافي)، بيتصفّر
 *     لما تبدأ وبيوصل للهدف اللي تختاره.
 *  ٣. **كتابة الذكر** — ذكر من حزمة الأذكار المعتمدة بمصدره، لازم تكتبه كامل (المقارنة
 *     بعد شيل التشكيل والمسافات).
 *  والمهمة اللي تخلص بتفتح «تم» وبتوديك لإعدادات الأذان لاختيار الصوت المتدرّج.
 *
 * **اللي مش في نطاقي، ومكتوب صريح:** الإسكات نفسه — إن المنبّه ما يتقفلش إلا من الشاشة دي —
 * محتاج شاشة فوق القفل (Activity) مسجّلة في المانيفست وربط في `AdhanReceiver`،
 * ودي ملفات حد تاني ما لمستهاش. الشاشة دي بقت جاهزة عشان تتربط بضغطة في المسار.
 */
class PrayFajrMission : Fragment(), SensorEventListener {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: Context
    private var passed = false
    private var steps = 0
    private var stepTarget = 20
    private var lastStepAt = 0L
    private var prevMag = 0f
    private var armed = false
    private var dhikrText = ""
    private var dhikrSource = ""

    private val shoot = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp == null) { Toast.makeText(requireContext(), "مفيش صورة", Toast.LENGTH_SHORT).show(); return@registerForActivityResult }
        val txt = decode(bmp)
        if (txt == null) Toast.makeText(requireContext(), "مفيش رمز واضح في الصورة — قرّب وقصّر المسافة", Toast.LENGTH_LONG).show()
        else if (txt.trim() == TOKEN) { passed = true; build() }
        else Toast.makeText(requireContext(), "الرمز مش رمز المنبّه ده", Toast.LENGTH_LONG).show()
    }
    private val cameraPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) shoot.launch(null) else Toast.makeText(requireContext(), "من غير إذن الكاميرا المسح مش هيشتغل", Toast.LENGTH_LONG).show()
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "منبّه الفجر بمهمة", "ما يتقفلش إلا بفعل حقيقي")
        col = sc.col
        pickDhikr()
        build()
        return sc.root
    }

    override fun onResume() {
        super.onResume()
        try {
            val sm = ctx0.getSystemService(SensorManager::class.java)
            sm?.registerListener(this, sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_GAME)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun onPause() {
        try { ctx0.getSystemService(SensorManager::class.java).unregisterListener(this) } catch (e: Throwable) {}
        super.onPause()
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (e.values.size < 3) return
        val mag = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2])
        val now = System.currentTimeMillis()
        // كشف خطوة بسيط: قمة في التسارع فوق ١٫٢g، وبفاصل ٢٥٠ مللي على الأقل.
        if (armed && mag > 12.5f && prevMag <= 12.5f && now - lastStepAt > 250) {
            lastStepAt = now
            steps++
            if (steps >= stepTarget && !passed) { passed = true; build() } else build()
        }
        if (mag > 9f) armed = true
        prevMag = mag
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    private fun pickDhikr() {
        try {
            val groups = com.daftari.app.library.Adhkar2.groups(ctx0)
            val cand = groups.asSequence().flatMap { it.entries.asSequence() }
                .filter { it.duaText.length in 12..70 }
                .firstOrNull()
            if (cand != null) {
                dhikrText = cand.duaText
                dhikrSource = cand.source
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun decode(bmp: android.graphics.Bitmap): String? = try {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val src = com.google.zxing.RGBLuminanceSource(w, h, px)
        val bmp2 = com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(src))
        com.google.zxing.MultiFormatReader().decode(bmp2).text
    } catch (e: Throwable) { null }

    private fun norm(s: String): String = s.replace(Regex("[\\u0617-\\u061A\\u064B-\\u0652\\u0670\\u0640\\s]"), "")

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "منبّه الفجر بمهمة", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "ما يتقفلش إلا بفعل حقيقي", 11f, B2.SUB, center = true))

        val state = B2.card(ctx, 12, 14, 14)
        col.addView(state)
        state.addView(B2.t(ctx, if (passed) "تمّت المهمة" else "المهمة لسه", 18f, if (passed) B2.INK else 0xFFC9A227.toInt(), bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        state.addView(B2.t(ctx, if (passed) "تقدر تسكّت المنبّه وتقوم." else "اختار مهمة من التلاتة ونفّذها.", 11.5f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })

        // ١ — QR
        col.addView(B2.section(ctx, "1 · مسح رمز QR"))
        val qCard = B2.card(ctx, 12, 10, 14)
        col.addView(qCard)
        qCard.addView(B2.t(ctx, "اطبع الرمز ده وحطه عند مكان الوضوء، وبعدين امسحه بالكاميرا.", 11.5f, B2.MUTED))
        try {
            val bmp = com.daftari.app.tools.Qr.make(TOKEN, 480)
            qCard.addView(ImageView(ctx).apply {
                setImageBitmap(bmp)
                contentDescription = "رمز QR لمهمة الفجر"
            }, LinearLayout.LayoutParams(B2.dp(ctx, 190), B2.dp(ctx, 190)).apply {
                gravity = android.view.Gravity.CENTER
                topMargin = B2.dp(ctx, 8)
            })
        } catch (e: Throwable) {
            CrashGuard.log(e)
            qCard.addView(B2.t(ctx, "تعذّر توليد الرمز على الجهاز", 11.5f, 0xFFC9A227.toInt()))
        }
        qCard.addView(B2.button(ctx, "امسح الرمز بالكاميرا") {
            cameraPerm.launch(android.Manifest.permission.CAMERA)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })

        // ٢ — خطوات
        col.addView(B2.section(ctx, "2 · امشي خطوات"))
        val sCard = B2.card(ctx, 12, 10, 14)
        col.addView(sCard)
        sCard.addView(B2.t(ctx, PK.n(ctx, steps) + " من " + PK.n(ctx, stepTarget) + " خطوة", 20f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        sCard.addView(B2.progress(ctx, steps.toFloat() / Math.max(1, stepTarget).toFloat(), 6))
        sCard.addView(B2.t(ctx, "العدّ بحساس التسارع — تقريبي، وما بيحتاجش أي إذن.", 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })
        val sRow = PK.hrow(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        }
        PK.addW(sRow, B2.button(ctx, "ابدأ العدّ من جديد", primary = false) {
            steps = 0; armed = false; build()
        }, 1f, 0)
        PK.addW(sRow, B2.button(ctx, "الهدف", primary = false) {
            val opts = intArrayOf(10, 20, 30, 50, 100)
            com.daftari.app.ui.design.Dlg.build(ctx).setTitle("هدف الخطوات")
                .setItems(opts.map { PK.n(ctx, it) + " خطوة" }.toTypedArray()) { _, w ->
                    stepTarget = opts[w]; steps = 0; build()
                }.show()
        }, 1f, 8)
        sCard.addView(sRow)

        // ٣ — كتابة الذكر
        col.addView(B2.section(ctx, "3 · اكتب الذكر"))
        val dCard = B2.card(ctx, 12, 10, 14)
        col.addView(dCard)
        if (dhikrText.isBlank()) {
            dCard.addView(B2.t(ctx, "حزمة الأذكار مش مقروءة — المهمة دي مش متاحة دلوقتي", 11.5f, 0xFFC9A227.toInt()))
        } else {
            dCard.addView(B2.t(ctx, dhikrText, 17f, B2.INK).apply { typeface = B2.meem(ctx); setLineSpacing(0f, 1.6f) })
            dCard.addView(B2.t(ctx, "المصدر: " + dhikrSource, 10.5f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })
            val input = EditText(ctx).apply {
                hint = "اكتب الذكر هنا"
                textSize = 15f
                gravity = android.view.Gravity.RIGHT
                background = B2.round(ctx, B2.CARD_IN, 10)
                setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 8)
                }
            }
            dCard.addView(input)
            dCard.addView(B2.button(ctx, "تحقّق") {
                if (norm(input.text.toString()) == norm(dhikrText)) { passed = true; build() }
                else Toast.makeText(ctx, "النص مش مطابق — اكتبه كامل", Toast.LENGTH_LONG).show()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 8)
                }
            })
        }

        // الصوت المتدرّج
        col.addView(B2.section(ctx, "الصوت المتدرّج"))
        val aCard = B2.card(ctx, 12, 10, 14)
        col.addView(aCard)
        aCard.addView(B2.t(ctx, "صوت الأذان بيتظبّط من إعدادات الأذان (اختيار الشيخ لكل صلاة) — الشاشة دي بتفتحلك المكان نفسه.", 11.5f, B2.MUTED))
        aCard.addView(B2.button(ctx, "إعدادات أصوات الأذان", primary = false) {
            try { com.daftari.app.tools.T.push(this, com.daftari.app.prayer.AdhanSettingsFragment()) } catch (e: Throwable) { CrashGuard.log(e) }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })

        col.addView(B2.note(ctx, "الإسكات نفسه (إن المنبّه ما يتقفلش إلا من هنا) محتاج ربط في مسار الأذان وشاشة فوق القفل في المانيفست — الشاشة دي جاهزة للربط، والربط مش في ملفاتي."))
    }

    companion object {
        /** حمولة الرمز المطبوع — ثابتة ومعلنة، مش سر. */
        const val TOKEN = "daftari://fajr-mission"
    }
}
