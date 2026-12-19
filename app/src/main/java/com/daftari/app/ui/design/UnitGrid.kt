package com.daftari.app.ui.design

import com.daftari.app.ui.design.AppColors
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.R
import com.daftari.app.tools.T

/**
 * شبكة الوحدات في الرئيسية على نمط المرجع البصري: كروت مدوّرة بخلفية ورق،
 * أيقونة خطية مرسومة بالمسارات (مفيش صور ولا ذوات أرواح)، واسم الوحدة تحتها.
 * كل وحدة بتفتح شاشتها الحقيقية؛ مفيش زر بلا وظيفة.
 */
object UnitGrid {

    data class Unit(val title: String, val icon: String, val open: () -> Fragment)

    fun build(ctx: Context, units: List<Unit>, columns: Int = 3, onOpen: (Fragment) -> kotlin.Unit): View {
        val wrap = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        // آخر صف فيه وحدة واحدة بس (زي «المزيد»): تتفرش بعرض الصف كله، مش تسيب خانتين فاضيين جنبها.
        val orphan = units.size > columns && units.size % columns == 1
        val grid = if (orphan) units.dropLast(1) else units
        var row: LinearLayout? = null
        grid.forEachIndexed { i, u ->
            if (i % columns == 0) {
                row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                }
                wrap.addView(row)
            }
            row?.addView(cell(ctx, u, onOpen), LinearLayout.LayoutParams(0, -2, 1f).apply {
                val m = T.dp(ctx, 4); setMargins(m, m, m, m)
            })
        }
        // خلايا ناقصة في آخر صف: مساحات فاضية تحفظ الشبكة
        val rem = grid.size % columns
        if (rem != 0) for (i in rem until columns) row?.addView(View(ctx), LinearLayout.LayoutParams(0, -2, 1f))
        if (orphan) wrap.addView(wideCell(ctx, units.last(), onOpen), LinearLayout.LayoutParams(-1, -2).apply {
            val m = T.dp(ctx, 4); setMargins(m, m, m, m)
        })
        return wrap
    }

    /** كارت بعرض الصف: أيقونة واسم جنب بعض. بيتستخدم للوحدة اللي تبقى لوحدها في آخر صف. */
    private fun wideCell(ctx: Context, u: Unit, onOpen: (Fragment) -> kotlin.Unit): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        background = ctx.resources.getDrawable(com.daftari.app.R.drawable.bg_unit_card, null)
        elevation = T.dp(ctx, 5).toFloat()
        setPadding(T.dp(ctx, Sp.x3), T.dp(ctx, Sp.x3), T.dp(ctx, Sp.x3), T.dp(ctx, Sp.x3))
        addView(Icon(ctx).apply {
            use(u.icon)
            layoutParams = LinearLayout.LayoutParams(T.dp(ctx, 30), T.dp(ctx, 30))
        })
        addView(TextView(ctx).apply {
            text = u.title; textSize = Ty.body
            setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD))
            setTextColor(ctx.resources.getColor(R.color.ink, null))
            setPaddingRelative(T.dp(ctx, 10), 0, 0, 0)
        })
        isClickable = true; isFocusable = true
        contentDescription = u.title
        setOnClickListener { try { onOpen(u.open()) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
    }

    /** ألوان دواير الأيقونات: نفس منطق المرجع (دايرة باستيل + أيقونة غامقة جواها) */
    private val tints = intArrayOf(AppColors.c_e1f3fd, AppColors.c_fff1dc, AppColors.c_e6f6ec, AppColors.c_f1e9fb, AppColors.c_dff6f7, AppColors.c_fff7da)

    private fun circle(ctx: Context, color: Int): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(color)
        }

    /** كارت بيدّي إحساس عمق: تدرّج خفيف من فوق لتحت + حد داخلي فاتح + ظل مرفوع */
    private fun cardBg(ctx: Context): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(AppColors.c_ffffff, AppColors.c_f6fafd)).apply {
            cornerRadius = T.dp(ctx, 18).toFloat()
            setStroke(T.dp(ctx, 1), AppColors.c_e3eef7)
        }

    /** دايرة بتدرّج: لمعة فوق وظل تحت، عشان تبان مجسّمة مش مسطّحة */
    private fun orb(ctx: Context, base: Int): android.graphics.drawable.GradientDrawable {
        val r = android.graphics.Color.red(base); val g = android.graphics.Color.green(base); val b = android.graphics.Color.blue(base)
        fun mix(c: Int, with: Int, f: Float) = (c + ((with - c) * f)).toInt().coerceIn(0,255)
        val light = android.graphics.Color.rgb(mix(r,255,0.55f), mix(g,255,0.55f), mix(b,255,0.55f))
        val dark = android.graphics.Color.rgb(mix(r,0,0.10f), mix(g,0,0.10f), mix(b,0,0.10f))
        return android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(light, base, dark)).apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            gradientType = android.graphics.drawable.GradientDrawable.LINEAR_GRADIENT
        }
    }

    private fun cell(ctx: Context, u: Unit, onOpen: (Fragment) -> kotlin.Unit): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        background = ctx.resources.getDrawable(com.daftari.app.R.drawable.bg_unit_card, null)
        elevation = T.dp(ctx, 6).toFloat()
        setPadding(0, T.dp(ctx, Sp.x4), 0, T.dp(ctx, Sp.x3))
        addView(android.widget.FrameLayout(ctx).apply {
            background = orb(ctx, tints[Math.abs(u.title.hashCode()) % tints.size])
            elevation = T.dp(ctx, 2).toFloat()
            addView(Icon(ctx).apply {
                use(u.icon)
                layoutParams = android.widget.FrameLayout.LayoutParams(T.dp(ctx, 24), T.dp(ctx, 24), Gravity.CENTER)
            }, android.widget.FrameLayout.LayoutParams(T.dp(ctx, 24), T.dp(ctx, 24), Gravity.CENTER))
            layoutParams = LinearLayout.LayoutParams(T.dp(ctx, 64), T.dp(ctx, 64))
        })
        addView(TextView(ctx).apply {
            text = u.title; textSize = Ty.caption
            setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD))
            setTextColor(ctx.resources.getColor(R.color.ink, null))
            gravity = Gravity.CENTER
            setPadding(T.dp(ctx, Sp.x1), T.dp(ctx, Sp.x2), T.dp(ctx, Sp.x1), 0)
        })
        setOnClickListener { try { onOpen(u.open()) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
    }

    /** أيقونة خطية هندسية بحسب نوع الوحدة. */
    class Icon(c: Context) : View(c) {
        private var kindValue: String = "quran"
        fun use(k: String) { kindValue = k; invalidate() }
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.4f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            color = c.resources.getColor(R.color.masjid_deep, null)
        }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL; color = c.resources.getColor(R.color.masjid_mid, null)
        }
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val l = w * 0.14f; val r = w * 0.86f; val t = h * 0.14f; val b = h * 0.86f
            val path = Path()
            when (kindValue) {
                "quran" -> {  // كتاب مفتوح
                    path.moveTo(l, t + h * 0.10f); path.lineTo(w * 0.50f, t + h * 0.04f); path.lineTo(r, t + h * 0.10f)
                    path.lineTo(r, b); path.lineTo(w * 0.50f, b - h * 0.06f); path.lineTo(l, b); path.close()
                    canvas.drawPath(path, p)
                    canvas.drawLine(w * 0.50f, t + h * 0.04f, w * 0.50f, b - h * 0.06f, p)
                }
                "fatwa" -> {  // فتاوى: صفحة بسطرين ودايرة توثيق
                    path.addRoundRect(l, t, r, b, w * 0.06f, w * 0.06f, Path.Direction.CW)
                    canvas.drawPath(path, p)
                    canvas.drawLine(l + w * 0.14f, t + h * 0.30f, r - w * 0.14f, t + h * 0.30f, p)
                    canvas.drawLine(l + w * 0.14f, t + h * 0.48f, r - w * 0.30f, t + h * 0.48f, p)
                    canvas.drawCircle(w * 0.62f, b - h * 0.20f, w * 0.10f, p)
                    canvas.drawCircle(w * 0.62f, b - h * 0.20f, w * 0.02f, dot)
                }
                "beads" -> {  // أذكار: بطاقة وسطرين ونقطة عدّ
                    path.addRoundRect(l, t + h * 0.06f, r, b - h * 0.06f, w * 0.10f, w * 0.10f, Path.Direction.CW)
                    canvas.drawPath(path, p)
                    canvas.drawLine(l + w * 0.16f, t + h * 0.34f, r - w * 0.16f, t + h * 0.34f, p)
                    canvas.drawLine(l + w * 0.16f, t + h * 0.56f, r - w * 0.30f, t + h * 0.56f, p)
                    canvas.drawCircle(r - w * 0.20f, b - h * 0.24f, w * 0.06f, dot)
                }
                "sabha" -> {  // سبحة: دايرة ونقاط
                    canvas.drawCircle(w / 2f, h / 2f, w * 0.30f, p)
                    for (a in 0 until 8) {
                        val rad = Math.toRadians(a * 45.0)
                        canvas.drawCircle((w / 2f + Math.cos(rad).toFloat() * w * 0.30f), (h / 2f + Math.sin(rad).toFloat() * w * 0.30f), w * 0.045f, dot)
                    }
                }
                "qibla" -> {  // بوصلة: دايرة وإبرة
                    canvas.drawCircle(w / 2f, h / 2f, w * 0.34f, p)
                    path.moveTo(w / 2f, t + h * 0.10f); path.lineTo(w / 2f + w * 0.09f, h / 2f); path.lineTo(w / 2f, b - h * 0.10f); path.lineTo(w / 2f - w * 0.09f, h / 2f); path.close()
                    canvas.drawPath(path, p)
                }
                "library" -> {  // رف كتب
                    canvas.drawRect(RectF(l, t + h * 0.06f, w * 0.34f, b), p)
                    canvas.drawRect(RectF(w * 0.38f, t, w * 0.62f, b), p)
                    canvas.drawRect(RectF(w * 0.66f, t + h * 0.06f, r, b), p)
                }
                "day" -> {  // دفتر: صفحة وسطر
                    canvas.drawRoundRect(RectF(l + w * 0.06f, t, r - w * 0.02f, b), 4f, 4f, p)
                    canvas.drawLine(w * 0.36f, t + h * 0.28f, r - w * 0.10f, t + h * 0.28f, p)
                    canvas.drawLine(w * 0.36f, t + h * 0.50f, r - w * 0.10f, t + h * 0.50f, p)
                    canvas.drawLine(w * 0.36f, t + h * 0.72f, w * 0.66f, t + h * 0.72f, p)
                }
                "travel" -> {  // حقيبة سفر
                    canvas.drawRoundRect(RectF(l, t + h * 0.24f, r, b), 5f, 5f, p)
                    path.moveTo(w * 0.36f, t + h * 0.24f); path.lineTo(w * 0.36f, t + h * 0.10f); path.lineTo(w * 0.64f, t + h * 0.10f); path.lineTo(w * 0.64f, t + h * 0.24f)
                    canvas.drawPath(path, p)
                }
                "dua" -> {  // أمواج دعاء
                    for (i in 0 until 3) {
                        val rr = w * (0.18f + i * 0.12f)
                        canvas.drawArc(RectF(w / 2f - rr, h * 0.62f - rr, w / 2f + rr, h * 0.62f + rr), 200f, 140f, false, p)
                    }
                }
                "kanz" -> {  // صندوق كنز بقفل
                    path.addRoundRect(l, t + h * 0.34f, r, b - h * 0.06f, w * 0.08f, w * 0.08f, Path.Direction.CW)
                    canvas.drawPath(path, p)
                    path.reset()
                    path.moveTo(l, t + h * 0.34f); path.quadTo(w / 2f, t - h * 0.04f, r, t + h * 0.34f)
                    canvas.drawPath(path, p)
                    canvas.drawLine(l, t + h * 0.50f, r, t + h * 0.50f, p)
                    canvas.drawCircle(w / 2f, t + h * 0.64f, w * 0.055f, dot)
                }
                "bell" -> {  // جرس تنبيه
                    path.moveTo(w * 0.22f, b - h * 0.22f)
                    path.quadTo(w * 0.30f, b - h * 0.30f, w * 0.30f, h * 0.48f)
                    path.quadTo(w * 0.30f, t + h * 0.14f, w * 0.50f, t + h * 0.14f)
                    path.quadTo(w * 0.70f, t + h * 0.14f, w * 0.70f, h * 0.48f)
                    path.quadTo(w * 0.70f, b - h * 0.30f, w * 0.78f, b - h * 0.22f)
                    path.close()
                    canvas.drawPath(path, p)
                    canvas.drawLine(w * 0.22f, b - h * 0.22f, w * 0.78f, b - h * 0.22f, p)
                    canvas.drawCircle(w * 0.50f, b - h * 0.08f, w * 0.05f, dot)
                }
                "muhasaba" -> {  // ورقة مراجعة وعليها علامة صح
                    path.addRoundRect(l, t + h * 0.04f, r, b - h * 0.04f, w * 0.10f, w * 0.10f, Path.Direction.CW)
                    canvas.drawPath(path, p)
                    canvas.drawLine(l + w * 0.18f, t + h * 0.30f, r - w * 0.18f, t + h * 0.30f, p)
                    canvas.drawLine(l + w * 0.18f, t + h * 0.50f, r - w * 0.34f, t + h * 0.50f, p)
                    path.moveTo(l + w * 0.30f, b - h * 0.26f); path.lineTo(l + w * 0.44f, b - h * 0.14f); path.lineTo(l + w * 0.70f, b - h * 0.44f)
                    canvas.drawPath(path, p)
                }
                "hifz" -> {  // علامة حفظ
                    path.moveTo(l + w * 0.08f, t); path.lineTo(r - w * 0.08f, t); path.lineTo(r - w * 0.08f, b); path.lineTo(w / 2f, b - h * 0.18f); path.lineTo(l + w * 0.08f, b); path.close()
                    canvas.drawPath(path, p)
                }
                "khatma" -> {  // ختمة: أجزاء دايرة
                    for (i in 0 until 6) canvas.drawArc(RectF(l, t, r, b), i * 60f + 4f, 48f, false, p)
                }
                "community" -> {  // مجتمع: دواير
                    canvas.drawCircle(w * 0.36f, h * 0.40f, w * 0.14f, p)
                    canvas.drawCircle(w * 0.64f, h * 0.40f, w * 0.14f, p)
                    canvas.drawArc(RectF(w * 0.20f, h * 0.46f, w * 0.52f, h * 0.86f), 180f, 180f, false, p)
                    canvas.drawArc(RectF(w * 0.48f, h * 0.46f, w * 0.80f, h * 0.86f), 180f, 180f, false, p)
                }
                "course" -> {  // دورة التجويد: كتاب مفتوح بخط
                    canvas.drawLine(w * 0.18f, h * 0.30f, w * 0.48f, h * 0.38f, p)
                    canvas.drawLine(w * 0.82f, h * 0.30f, w * 0.52f, h * 0.38f, p)
                    canvas.drawLine(w * 0.48f, h * 0.38f, w * 0.52f, h * 0.38f, p)
                    canvas.drawLine(w * 0.20f, h * 0.30f, w * 0.20f, h * 0.72f, p)
                    canvas.drawLine(w * 0.80f, h * 0.30f, w * 0.80f, h * 0.72f, p)
                    canvas.drawLine(w * 0.20f, h * 0.72f, w * 0.48f, h * 0.80f, p)
                    canvas.drawLine(w * 0.80f, h * 0.72f, w * 0.52f, h * 0.80f, p)
                    canvas.drawLine(w * 0.48f, h * 0.38f, w * 0.48f, h * 0.80f, p)
                    canvas.drawLine(w * 0.52f, h * 0.38f, w * 0.52f, h * 0.80f, p)
                }
                "podcast" -> {  // بودكاست: ميكروفون
                    val rr = android.graphics.RectF(w * 0.40f, h * 0.20f, w * 0.60f, h * 0.56f)
                    canvas.drawRoundRect(rr, w * 0.10f, w * 0.10f, p)
                    canvas.drawArc(android.graphics.RectF(w * 0.30f, h * 0.34f, w * 0.70f, h * 0.66f), 0f, 180f, false, p)
                    canvas.drawLine(w * 0.50f, h * 0.66f, w * 0.50f, h * 0.80f, p)
                    canvas.drawLine(w * 0.38f, h * 0.82f, w * 0.62f, h * 0.82f, p)
                }
                "settings" -> {  // ترس الإعدادات
                    canvas.drawCircle(w / 2f, h / 2f, w * 0.26f, p)
                    canvas.drawCircle(w / 2f, h / 2f, w * 0.10f, p)
                    for (i in 0 until 8) {
                        val a = Math.toRadians((i * 45).toDouble())
                        val cx = w / 2f; val cy = h / 2f
                        val r1 = w * 0.30f; val r2 = w * 0.44f
                        canvas.drawLine(
                            (cx + r1 * Math.cos(a)).toFloat(), (cy + r1 * Math.sin(a)).toFloat(),
                            (cx + r2 * Math.cos(a)).toFloat(), (cy + r2 * Math.sin(a)).toFloat(), p)
                    }
                }
                "stats" -> {  // أعمدة
                    canvas.drawLine(l, b, r, b, p)
                    canvas.drawRect(RectF(l + w * 0.06f, h * 0.50f, l + w * 0.20f, b - h * 0.02f), p)
                    canvas.drawRect(RectF(l + w * 0.28f, h * 0.30f, l + w * 0.42f, b - h * 0.02f), p)
                    canvas.drawRect(RectF(l + w * 0.50f, h * 0.14f, l + w * 0.64f, b - h * 0.02f), p)
                }
                else -> {  // المزيد: ثلاث نقاط
                    canvas.drawCircle(w * 0.28f, h / 2f, w * 0.075f, dot)
                    canvas.drawCircle(w * 0.50f, h / 2f, w * 0.075f, dot)
                    canvas.drawCircle(w * 0.72f, h / 2f, w * 0.075f, dot)
                }
            }
        }
    }
}
