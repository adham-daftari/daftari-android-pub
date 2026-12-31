package com.daftari.app.tools

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.ui.design.Ui
import com.daftari.app.ui.misc.CompassView
import java.time.LocalDate
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * وحدة «القبلة» بالشكل الجديد: إطار مزخرف حول البوصلة، قراءة الدرجات والإحداثيات،
 * وأوقات الصلوات الستة حولها. الزاوية محسوبة من الشمال الحقيقي لموقع المستخدم المحفوظ.
 * الشاشة دي عرض حسابي فقط؛ مفيش أي حكم شرعي.
 */
class QiblaScreen : ToolScreen(), SensorEventListener {
    // ٢٨ ديسمبر ٢٠٢٦ — شاشة أسترلاب بتصميمها، مستثناة من قالب MoslayUi.
    override val moslayShell: Boolean = false
    override val screenTitle = "القبلة"

    private var compass: CompassView? = null
    private var angleTv: TextView? = null
    private var coordsTv: TextView? = null
    private var distTv: TextView? = null
    private var sm: SensorManager? = null
    private var rot: Sensor? = null
    private var bearing = 0.0

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        val prefs = Prefs(ctx)
        askLocationOnce()

        // ١) البوصلة داخل إطار مزخرف
        val frame = Frame(ctx)
        compass = CompassView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(T.dp(ctx, 240), T.dp(ctx, 240)).apply { gravity = Gravity.CENTER_HORIZONTAL }
        }
        frame.addView(compass)
        col.addView(frame, LinearLayout.LayoutParams(-1, -2).apply { topMargin = T.dp(ctx, 6) })

        // ٢) قراءة الزاوية والإحداثيات
        val card = Ui.card(ctx, true)
        card.gravity = Gravity.CENTER_HORIZONTAL
        angleTv = Ui.heading(ctx, "—").apply { gravity = Gravity.CENTER; textSize = 24f }
        coordsTv = Ui.muted(ctx, "—").apply { gravity = Gravity.CENTER }
        distTv = Ui.muted(ctx, "—").apply { gravity = Gravity.CENTER }
        card.addView(angleTv)
        card.addView(distTv)
        card.addView(coordsTv)
        col.addView(card)

        // ٣) مواقيت اليوم حول/تحت البوصلة
        val times = Ui.card(ctx)
        times.addView(Ui.heading(ctx, "مواقيت اليوم · " + PrayerEngine.cityLabel(prefs)))
        try {
            val t = PrayerEngine.timesFor(prefs, LocalDate.now())
            for (k in com.daftari.app.tools.TimersScreen.ORDER) {
                val d = t[k] ?: continue
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, T.dp(ctx, 6), 0, T.dp(ctx, 6))
                }
                row.addView(Ui.body(ctx, k, 14f), LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(Ui.muted(ctx, PrayerEngine.fmt(prefs, k, d)))
                times.addView(row)
            }
        } catch (e: Throwable) { CrashGuard.log(e); times.addView(Ui.muted(ctx, "تعذّر حساب المواقيت الآن.")) }
        col.addView(times)

        // ٤) الحساب
        // ٣١ ديسمبر ٢٠٢٦ — **«—» للأبد كانت فشل صامت.** لقطة `bc63f94` ورّت الشاشة بتقول
        // «—» مكان الدرجة، والسبب إن البلوك ده كله جوّه `try` ورميه بيتكتب في `CrashGuard`
        // بس — فالمستخدم يشوف شرطة ومش عارف ليه. القاعدة: الشاشة تقول السبب.
        // (أ) الإحداثيات مش متاحة ⇒ سطر صريح يدلّه على المكان اللي يحدد فيه مدينته.
        // (ب) الحساب رمى ⇒ سطر خطأ ظاهر.
        // (ج) الحساب نجح ⇒ الدرجة زي ما هي.
        if (!prefs.locationSet) {
            angleTv?.text = "حدد مدينتك الأول — القبلة بتتحسب من موقعك"
            coordsTv?.text = "مفيش إحداثيات محفوظة"
            distTv?.visibility = android.view.View.GONE
        }
        try {
            val brg = QiblaMath.bearing(prefs.lat, prefs.lon)
            bearing = brg
            compass?.qiblaAngle = brg.toFloat()
            compass?.invalidate()
            angleTv?.text = "القبلة على " + iso("${brg.toInt()}") + "°"
            coordsTv?.text = "موقعك: " + iso(String.format(java.util.Locale.ROOT, "%.2f", Math.abs(prefs.lat))) + "° " + (if (prefs.lat >= 0) "ش" else "ج") +
                " · " + iso(String.format(java.util.Locale.ROOT, "%.2f", Math.abs(prefs.lon))) + "° " + (if (prefs.lon >= 0) "ق" else "غ") +
                " · " + PrayerEngine.cityLabel(prefs)
            val km = QiblaMath.distanceKm(prefs.lat, prefs.lon)
            distTv?.text = "المسافة إلى الكعبة: " + iso(String.format(java.util.Locale.ROOT, "%,.0f", km)) + " كم"
        } catch (e: Throwable) {
            CrashGuard.log(e)
            // ٣١ ديسمبر ٢٠٢٦ — الخطأ يبان على الشاشة، مش في اللوج بس.
            angleTv?.text = "تعذّر حساب القبلة الآن"
            coordsTv?.text = ""
            try { col.addView(com.daftari.app.ui.design.ScreenState.error(ctx, "مش قادر أحسب القبلة", e) { render(ctx, col) }) } catch (_: Throwable) {}
        }
        updateDeclination(ctx)

        sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        rot = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        col.addView(Ui.muted(ctx, if (rot == null) "المستشعر غير متوفر على الجهاز: استخدم الزاوية مع بوصلة خارجية." else "لفّ التليفون حتى يشير السهم الذهبي لأعلى."))

        accuracyTv = Ui.muted(ctx, "").also { it.visibility = View.GONE; col.addView(it) }

        // «asked_location» كان بيتسأل مرة واحدة في العمر: رفض واحد معناه إن القبلة تتحسب من
        // القاهرة للأبد، ومفيش طريق للتصحيح من الشاشة. الزرار ده بيسدّ الباب ده.
        col.addView(Ui.button(ctx, "حدّد موقعي دلوقتي") {
            try {
                val prefs2 = Prefs(ctx)
                if (com.daftari.app.data.DeviceLocation.granted(ctx)) {
                    com.daftari.app.data.DeviceLocation.applyFix(ctx, prefs2)
                    updateDeclination(ctx); draw()
                } else {
                    requestPermissions(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION), 21)
                }
            } catch (e: Throwable) { CrashGuard.log(e) }
        })
    }

    /** نسأل إذن الموقع مرة واحدة؛ لو اتسمح بنقرأ موقع الجهاز ونحدّث المحفوظ، وإلا نكمل بالقاهرة. */
    private fun askLocationOnce() {
        try {
            val ctx = requireContext()
            val prefs = Prefs(ctx)
            if (com.daftari.app.data.DeviceLocation.granted(ctx)) {
                com.daftari.app.data.DeviceLocation.applyFix(ctx, prefs)
                return
            }
            if (prefs.getB("asked_location", false)) return
            prefs.putB("asked_location", true)
            requestPermissions(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION), 21)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != 21) return
        try {
            if (com.daftari.app.data.DeviceLocation.granted(requireContext())) {
                com.daftari.app.data.DeviceLocation.applyFix(requireContext(), Prefs(requireContext()))
            }
            draw()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** المسافة بالكيلومتر على سطح كروي (هافرساين). */
    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0088
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2)
        val dp = p2 - p1; val dl = Math.toRadians(lon2 - lon1)
        val a = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
        return r * 2 * atan2(Math.sqrt(a), Math.sqrt(1 - a))
    }

    /** أرقام معزولة عشان ما تتقلبش داخل النص العربي. */
    private fun iso(s: String): String = "\u2066" + U.digits(s) + "\u2069"

    override fun onResume() { super.onResume(); rot?.let { sm?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) } }
    override fun onPause() { super.onPause(); sm?.unregisterListener(this) }
    override fun onDestroyView() { try { sm?.unregisterListener(this) } catch (e: Throwable) { CrashGuard.log(e) }; super.onDestroyView() }

    /**
     * الميل المغناطيسي في مكان المستخدم.
     *
     * `SensorManager.getOrientation` بيرجّع الـazimuth **بالنسبة للشمال المغناطيسي**،
     * و`QiblaMath.bearing` بيحسب **بالنسبة للشمال الحقيقي**. الفرق بينهم هو الميل المغناطيسي:
     * القاهرة +٤° · الرياض +٣° · سياتل +١٥° · ساو باولو −٢٠° · كيب تاون −٢٤°.
     * من غير السطر ده السهم بيشاور على اتجاه تاني في بلاد كتير.
     */
    private var accuracyTv: TextView? = null
    private var declination = 0f
    private fun updateDeclination(ctx: Context) {
        try {
            val p = Prefs(ctx)
            declination = android.hardware.GeomagneticField(
                p.lat.toFloat(), p.lon.toFloat(), 0f, System.currentTimeMillis()
            ).declination
        } catch (e: Throwable) { declination = 0f; CrashGuard.log(e) }
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (e.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            val r = FloatArray(9); SensorManager.getRotationMatrixFromVector(r, e.values)
            val o = FloatArray(3); SensorManager.getOrientation(r, o)
            var az = Math.toDegrees(o[0].toDouble()).toFloat(); if (az < 0) az += 360
            // المغناطيسي + الميل = الحقيقي، وده اللي السهم بيتحسب منه.
            az = (az + declination + 360f) % 360f
            compass?.heading = az
            compass?.invalidate()
        }
    }

    /**
     * دقة البوصلة كانت بتتجاهل تمامًا: المستخدم بياخد الرقم كأنه مضبوط وهو مش كده.
     * دلوقتي الحالة بتتقال على الشاشة.
     */
    private fun noteAccuracy(a: Int) {
        try {
            val msg = when (a) {
                SensorManager.SENSOR_STATUS_ACCURACY_HIGH, SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> ""
                SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "دقة البوصلة ضعيفة — حرّك التليفون في الهوا على شكل 8 لمعايرتها."
                else -> "البوصلة محتاجة معايرة — حرّك التليفون في الهوا على شكل 8."
            }
            accuracyTv?.let { tv -> tv.text = msg; tv.visibility = if (msg.isBlank()) View.GONE else View.VISIBLE }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) { if (s?.type == Sensor.TYPE_ROTATION_VECTOR) noteAccuracy(a) }

    /** إطار مزخرف: حلقات ونجوم هندسية حول البوصلة (مسارات فقط، بلا صور). */
    class Frame(c: Context) : LinearLayout(c) {
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.6f
            color = c.resources.getColor(R.color.gold, null)
        }
        private val faint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1f
            color = c.resources.getColor(R.color.line, null)
        }
        init {
            orientation = VERTICAL
            setPadding(T.dp(c, 10), T.dp(c, 10), T.dp(c, 10), T.dp(c, 10))
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f; val cy = height / 2f
            val r = Math.min(width, height) / 2f - 6f
            canvas.drawCircle(cx, cy, r, ring)
            canvas.drawCircle(cx, cy, r * 0.92f, faint)
            // ١٢ علامة اتجاه
            for (i in 0 until 12) {
                val a = Math.toRadians(i * 30.0)
                val x1 = cx + Math.cos(a).toFloat() * r * 0.92f
                val y1 = cy + Math.sin(a).toFloat() * r * 0.92f
                val x2 = cx + Math.cos(a).toFloat() * r * (if (i % 3 == 0) 0.84f else 0.88f)
                val y2 = cy + Math.sin(a).toFloat() * r * (if (i % 3 == 0) 0.84f else 0.88f)
                canvas.drawLine(x1, y1, x2, y2, if (i % 3 == 0) ring else faint)
            }
        }
    }
}
