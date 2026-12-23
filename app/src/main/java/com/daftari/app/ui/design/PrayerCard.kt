package com.daftari.app.ui.design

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
import com.daftari.app.R
import com.daftari.app.tools.T
import com.daftari.app.U

/**
 * كارت المواقيت على شكل المرجع البصري (ملحق «المصلي»): خلفية أخضر غامق، دايرة تقدّم
 * فيها «٢/٥ صلوات اليوم»، وتحتها صف لكل صلاة فيه علامة الصح + الاسم + الوقت + أيقونة صوت.
 * كل القيم من حساب التطبيق نفسه (PrayerEngine)؛ مفيش رقم مكتوب بالإيد.
 */
object PrayerCard {

    /** kind: "prayer" لصلوات فيها علامة حالة، "sunrise" للشروق (مش صلاة، بلا علامة)، "extra" لسطور منتصف الليل والثلث الأخير */
    data class Row(val name: String, val time: String, val done: Boolean, val kind: String = "prayer")

    /** الكارت مع مقبض لتحديث الصفوف بعد ما تيجي حالة الصلوات من قاعدة البيانات. */
    class Holder(val view: View, private val rowsBox: LinearLayout, private val ring: Ring, private val total: Int, private val onRow: ((String) -> Unit)? = null) {
        fun update(rows: List<Row>, done: Int) {
            rowsBox.removeAllViews()
            for (r in rows) rowsBox.addView(rowViewOf(rowsBox.context, r, onRow))
            ring.setProgress(done, total)
        }
    }

    fun build(ctx: Context, title: String, sub: String, rows: List<Row>, done: Int, total: Int, onRow: ((String) -> Unit)? = null): Holder {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = ctx.resources.getDrawable(R.drawable.bg_prayer_card, null)
            elevation = T.dp(ctx, 8).toFloat()
            setPadding(T.dp(ctx, Sp.x5), T.dp(ctx, Sp.x5), T.dp(ctx, Sp.x5), T.dp(ctx, Sp.x4))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        card.addView(TextView(ctx).apply {
            text = title; textSize = Ty.h1; setTypeface(typeface, Typeface.BOLD)
            setTextColor(ctx.resources.getColor(R.color.masjid_on, null))
        })
        card.addView(TextView(ctx).apply {
            text = sub; textSize = Ty.caption
            setTextColor(ctx.resources.getColor(R.color.masjid_time, null))
            setPadding(0, T.dp(ctx, Sp.x1), 0, T.dp(ctx, Sp.x3))
        })
        val ring = Ring(ctx).apply {
            setProgress(done, total)
            layoutParams = LinearLayout.LayoutParams(T.dp(ctx, 152), T.dp(ctx, 152)).apply {
                gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = T.dp(ctx, Sp.x3)
            }
        }
        card.addView(ring)
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        for (r in rows) box.addView(rowViewOf(ctx, r, onRow))
        card.addView(box)
        return Holder(card, box, ring, total, onRow)
    }

    fun rowViewOf(ctx: Context, r: Row, onRow: ((String) -> Unit)? = null): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        setPadding(0, T.dp(ctx, Sp.x3), 0, T.dp(ctx, Sp.x3))
        // قرار المستخدم ١٥ ديسمبر ٢٠٢٦: الصف بيسجّل الصلاة عند الدوس. الشروق والسطور الإضافية
        // (منتصف الليل/الثلث الأخير) مش صلوات، فمش بتتسجّل.
        if (onRow != null && r.kind == "prayer") {
            isClickable = true
            setOnClickListener { onRow(r.name) }
        }
        if (r.kind == "prayer") addView(CheckDot(ctx).apply {
            isDone = r.done
            layoutParams = LinearLayout.LayoutParams(T.dp(ctx, 22), T.dp(ctx, 22)).apply { marginEnd = T.dp(ctx, 10) }
        }) else addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(T.dp(ctx, 22), T.dp(ctx, 22)).apply { marginEnd = T.dp(ctx, 10) }
        })
        addView(TextView(ctx).apply {
            text = r.name; textSize = if (r.kind == "prayer") Ty.h2 else Ty.body
            setTypeface(Typeface.create(Typeface.DEFAULT, if (r.kind == "prayer") Typeface.BOLD else Typeface.NORMAL))
            setTextColor(ctx.resources.getColor(if (r.kind == "prayer") R.color.masjid_on else R.color.masjid_mid_text, null))
            setPaddingRelative(T.dp(ctx, Sp.x2), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        addView(TextView(ctx).apply {
            text = r.time; textSize = if (r.kind == "prayer") Ty.h2 else Ty.body
            setTypeface(Typeface.create(Typeface.DEFAULT, if (r.kind == "prayer") Typeface.BOLD else Typeface.NORMAL))
            setTextColor(ctx.resources.getColor(if (r.kind == "prayer") R.color.masjid_time else R.color.masjid_mid_text, null))
        })
        addView(Speaker(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(T.dp(ctx, 24), T.dp(ctx, 24)).apply { marginStart = T.dp(ctx, 10) }
        })
    }

    /** دايرة التقدّم: قوس أخضر فاتح على مسار غامق، وفي النص «٢/٥» و«صلوات اليوم». */
    class Ring(c: Context) : View(c) {
        private var done = 0; private var total = 5
        private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 11f; strokeCap = Paint.Cap.ROUND
            color = c.resources.getColor(R.color.masjid_track, null)
        }
        private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 11f; strokeCap = Paint.Cap.ROUND
            color = c.resources.getColor(R.color.masjid_light, null)
        }
        private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; textSize = Ty.display; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            color = c.resources.getColor(R.color.masjid_on, null)
        }
        private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; textSize = Ty.caption
            color = c.resources.getColor(R.color.masjid_mid_text, null)
        }
        private val box = RectF()
        fun setProgress(d: Int, t: Int) { done = d.coerceIn(0, t); total = t.coerceAtLeast(1); invalidate() }
        override fun onDraw(canvas: Canvas) {
            val pad = track.strokeWidth / 2f + 2f
            box.set(pad, pad, width - pad, height - pad)
            canvas.drawArc(box, 0f, 360f, false, track)
            // القوس بيظهر دائمًا: عند الصفر بنرسم قوسًا صغيرًا عشان يبان إن فيه تقدّم مش دايرة فاضية
            val sweep = if (done == 0) 12f else (360f * done / total).coerceAtLeast(12f)
            canvas.drawArc(box, -90f, sweep, false, arc)
            val cx = width / 2f
            // ٢٣ ديسمبر ٢٠٢٦ — **كان بيرسم «0/5» وبان على الشاشة «5 / 0».** الشرطة المايلة
            // محايدة اتجاهيًا، والكانفاس بيرسم في سياق RTL، فالبيدي بيعكس الترتيب — والمستخدم
            // قراها «صليت خمسة». الرقم الديني لازم يتقرا صح، فالصيغة بقت «0 من 5».
            canvas.drawText(U.digits("$done من $total"), cx, height / 2f + 4f, big)
            canvas.drawText("صلوات اليوم", cx, height / 2f + 26f, small)
        }
    }

    /** علامة الحالة: دايرة بحد أخضر فاتح، وعلامة صح خضراء واضحة لما الصلاة تكون مسجّلة. */
    class CheckDot(c: Context) : View(c) {
        var isDone = false
            set(v) { field = v; invalidate() }
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.4f
            color = c.resources.getColor(R.color.masjid_light, null)
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL; color = c.resources.getColor(R.color.masjid_light, null)
        }
        private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.8f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            color = c.resources.getColor(R.color.masjid_deep, null)
        }
        override fun onDraw(canvas: Canvas) {
            val r = Math.min(width, height) / 2f - stroke.strokeWidth
            val cx = width / 2f; val cy = height / 2f
            if (isDone) {
                canvas.drawCircle(cx, cy, r, fill)
                val p = Path()
                p.moveTo(cx - r * 0.45f, cy + r * 0.05f)
                p.lineTo(cx - r * 0.10f, cy + r * 0.40f)
                p.lineTo(cx + r * 0.50f, cy - r * 0.35f)
                canvas.drawPath(p, tick)
            } else {
                canvas.drawCircle(cx, cy, r, stroke)
            }
        }
    }

    /** أيقونة صوت مرسومة (مسار بسيط، بلا صور). */
    class Speaker(c: Context) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2.6f
            color = c.resources.getColor(R.color.masjid_time, null)
        }
        private val body = Path()
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat(); val cx = w * 0.30f; val cy = h / 2f
            body.reset()
            body.moveTo(cx - w * 0.10f, cy - h * 0.10f)
            body.lineTo(cx, cy - h * 0.10f)
            body.lineTo(cx + w * 0.16f, cy - h * 0.24f)
            body.lineTo(cx + w * 0.16f, cy + h * 0.24f)
            body.lineTo(cx, cy + h * 0.10f)
            body.lineTo(cx - w * 0.10f, cy + h * 0.10f)
            body.close()
            canvas.drawPath(body, p)
            canvas.drawArc(RectF(cx + w * 0.16f, cy - h * 0.20f, cx + w * 0.46f, cy + h * 0.20f), -60f, 120f, false, p)
        }
    }
}
