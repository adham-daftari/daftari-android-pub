package com.daftari.app.build.pray

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import java.time.LocalDate

/**
 * ITM-0319 — مكتبة الأطفال والناشئة (الجزء القابل للتنفيذ).
 *
 * **اللي بيشتغل فعلًا:**
 *  ١. **برنامج 30 يومًا لتعليم الصلاة** — ٣٠ مهمة يومية، كل واحدة **فعل داخل التطبيق**
 *     (افتح مدرّب الطهارة · عدّ ركعاتك · اقرأ سورة · راجع أذكارك…) برابط حقيقي للشاشة
 *     الموجودة، مع تتبّع إنجاز وسلسلة أيام.
 *  ٢. **تلوين بأشكال هندسية** — لوحة تلوين مرسومة بـCanvas (٦ أشكال: دايرة · مربع · مثلث ·
 *     نجمة · سداسي · هلال)، بتختار شكل وتلوّنه من لوحة ألوان. مفيش صور محمّلة ولا إنترنت.
 *
 * **اللي مش هنا وليه:** قصص موثّقة (محتاجة مصدر)، وأناشيد بترخيص (محتاجة ملف صوتي مرخّص).
 * الشاشتين دول محتاجين محتوى، ومكتوب عليهم صريح.
 */
class PrayKids : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: Context

    private data class Task(val day: Int, val text: String, val link: String)

    /** ٣٠ مهمة: فعل في التطبيق أو خطوة عملية. مفيش نص شرعي هنا — هذه خطوات تعليمية. */
    private val plan = listOf(
        Task(1, "اتفرّج على خطوات الوضوء في مدرّب الطهارة", "P08Wudu"),
        Task(2, "اتوضّى وانت بتحكي الخطوات بصوتك", ""),
        Task(3, "اعرف مواقيت الصلاة الخمسة من شاشة المواقيت", "PrayerFragment"),
        Task(4, "عدّ ركعات صلاة واحدة بالعدّاد", ""),
        Task(5, "اسمع الأذان وردّد وراه", "AdhanSettingsFragment"),
        Task(6, "اتعلّم إيه اللي بيتقال بعد السلام من الأذكار", "AdhkarFragment"),
        Task(7, "صلِّ ركعتين مع الكبير في البيت", ""),
        Task(8, "اقرأ سورة قصيرة من المصحف", "QuranFragment"),
        Task(9, "اسمع نفس السورة من مشغّل التلاوة", "PlayerFragment"),
        Task(10, "احفظ آية واحدة وسمّعها للي أكبر منك", "TasmeeScreen"),
        Task(11, "اتعلّم معنى كلمة من المصحف", "QuranFragment"),
        Task(12, "اقرأ صفحة من المصحف بصوت مسموع", "MushafFragment"),
        Task(13, "اسأل: ليه بنصلي؟ واكتب الإجابة بكلامك", "JournalScreen"),
        Task(14, "اسمع قصة نبي من مكتبة القصص", "Lib:qisas_list"),
        Task(15, "اتعلّم دعاء واحد وردّده 3 مرات", "AdhkarFragment"),
        Task(16, "قول «شكرًا» لحد ساعدك اليوم", ""),
        Task(17, "ساعد في البيت من غير ما حد يطلب", ""),
        Task(18, "اتعلّم آداب المسجد قبل ما تروح", "Lib:adab"),
        Task(19, "صلِّ في المسجد مع الجماعة لو قدرت", ""),
        Task(20, "اقرأ حديث قصير من المكتبة", "Lib:hd_secs"),
        Task(21, "اسأل سؤال كبير واكتبه في المفكرة", "JournalScreen"),
        Task(22, "اتعلّم أذكار الصباح واقراها", "AdhkarFragment"),
        Task(23, "اتعلّم أذكار المساء واقراها", "AdhkarFragment"),
        Task(24, "اعمل سبحة 33 تسبيحة", "SabhaFragment"),
        Task(25, "اتعلّم إيه معنى الصدقة، وتصدّق بحاجة صغيرة", ""),
        Task(26, "زار جدك أو جدتك أو اتصل بيهم", ""),
        Task(27, "صلّي الضحى لو قدرت، وسجّلها", "RakatScreen"),
        Task(28, "اقرا سورة وسمّعها للي أكبر منك", "TasmeeScreen"),
        Task(29, "اكتب 3 حاجات إنت شاكر ربنا عليها", "JournalScreen"),
        Task(30, "راجع كل اللي اتعلمته في الشهر مع أهلك", "")
    )

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "مكتبة الأطفال", "برنامج 30 يومًا وتلوين بالأشكال")
        col = sc.col
        build()
        return sc.root
    }

    private fun done(day: Int): Boolean = PK.rows(ctx0, "kids").any { it.optInt("day", -1) == day }

    private fun toggle(day: Int) {
        val rows = PK.rows(ctx0, "kids")
        val ex = rows.firstOrNull { it.optInt("day", -1) == day }
        if (ex == null) PK.addRow(ctx0, "kids", org.json.JSONObject().put("day", day).put("d", LocalDate.now().toString()))
        else PK.dropRow(ctx0, "kids", ex.optString("id"))
        build()
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "مكتبة الأطفال", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "برنامج 30 يومًا وتلوين بالأشكال", 11f, B2.SUB, center = true))

        val doneCount = plan.count { done(it.day) }
        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.t(ctx, PK.n(ctx, doneCount) + " من " + PK.n(ctx, plan.size) + " يوم", 20f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.progress(ctx, doneCount.toFloat() / plan.size.toFloat(), 6))

        col.addView(B2.section(ctx, "برنامج 30 يومًا", onDark = true))
        for (t in plan) {
            val on = done(t.day)
            val row = B2.row(ctx, GlyphKind.CHECK, "يوم " + PK.n(ctx, t.day) + " · " + t.text,
                if (t.link.isBlank()) "" else "افتح الشاشة",
                chip = if (on) "✓" else "", chipDark = on)
            row.setOnClickListener {
                if (t.link.isNotBlank()) {
                    val f = com.daftari.app.ui.doors.Routes.open(t.link)
                    if (f != null) {
                        try { com.daftari.app.tools.T.push(this, f) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                    } else Toast.makeText(ctx, "هذه الشاشة غير متاحة في النسخة الحالية", Toast.LENGTH_SHORT).show()
                } else toggle(t.day)
            }
            row.setOnLongClickListener { toggle(t.day); true }
            col.addView(row)
        }
        col.addView(B2.note(ctx, "ضغطة على المهمة بتفتح الشاشة المرتبطة، والضغطة الطويلة بتعلّمها كـ«اتعملت». الشاشة اللي غير موجودة بتقول كده بدل ما تفشل بصمت."))

        col.addView(B2.section(ctx, "تلوين بالأشكال"))
        val cCard = B2.card(ctx, 8, 8, 16)
        col.addView(cCard)
        cCard.addView(GeoColoring(ctx), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 220)))

        col.addView(B2.section(ctx, "اللي محتاج محتوى"))
        val mCard = B2.card(ctx, 12, 12, 14)
        col.addView(mCard)
        mCard.addView(B2.t(ctx, "قصص موثّقة وأناشيد", 13f, B2.GOLD_INK, bold = true))
        mCard.addView(B2.t(ctx, "القصص محتاجة مصدرًا (سند/كتاب)، والأناشيد محتاجة ملف صوتي بترخيص. ما كتبتش قصصًا من عندي ولا حمّلت صوتًا.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })
    }
}

/**
 * لوحة تلوين هندسية: ٦ أشكال، تضغط على شكل تختاره، وتضغط لون تلوّنه.
 * الرسم كله Canvas — مفيش صور ولا أصول خارجية، فمافيش حقوق نشر.
 */
class GeoColoring(ctx: Context) : View(ctx) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = B2.dp(context, 2).toFloat(); color = B2.CARD_EDGE }
    private val path = Path()
    private val colors = intArrayOf(0xFFC9A227.toInt(), 0xFF0A1224.toInt(), 0xFFC9A227.toInt(), 0xFF6E5F3A.toInt(),
        0xFFC08A3E.toInt(), 0xFF6E5F3A.toInt(), 0xFF1B2A4A.toInt(), 0xFFE8DFC8.toInt())
    private val shapeColor = IntArray(6) { 0xFFF2EDE3.toInt() }
    private var selected = 0
    private var color = 0

    private fun centers(w: Float, h: Float): Array<FloatArray> = arrayOf(
        floatArrayOf(w * 0.2f, h * 0.3f), floatArrayOf(w * 0.5f, h * 0.3f), floatArrayOf(w * 0.8f, h * 0.3f),
        floatArrayOf(w * 0.2f, h * 0.72f), floatArrayOf(w * 0.5f, h * 0.72f), floatArrayOf(w * 0.8f, h * 0.72f)
    )

    private fun radius(w: Float, h: Float): Float = Math.min(w, h) * 0.13f

    private fun hit(x: Float, y: Float): Int {
        val cs = centers(width.toFloat(), height.toFloat())
        val r = radius(width.toFloat(), height.toFloat())
        for (i in cs.indices) {
            val dx = x - cs[i][0]
            val dy = y - cs[i][1]
            if (dx * dx + dy * dy <= r * r * 1.3f) return i
        }
        return -1
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action != MotionEvent.ACTION_DOWN) return true
        val w = width.toFloat()
        val h = height.toFloat()
        // شريط الألوان تحت
        if (e.y > h * 0.9f) {
            val bw = w / colors.size
            val idx = (e.x / bw).toInt().coerceIn(0, colors.size - 1)
            color = idx
            shapeColor[selected] = colors[idx]
            invalidate()
            return true
        }
        val i = hit(e.x, e.y)
        if (i >= 0) {
            selected = i
            shapeColor[i] = colors[color]
            invalidate()
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawColor(Color.TRANSPARENT)
        val cs = centers(w, h)
        val r = radius(w, h)
        for (i in cs.indices) {
            val cx = cs[i][0]
            val cy = cs[i][1]
            fill.color = shapeColor[i]
            path.reset()
            when (i) {
                0 -> canvas.drawCircle(cx, cy, r, fill)
                1 -> canvas.drawRect(cx - r, cy - r, cx + r, cy + r, fill)
                2 -> {
                    path.moveTo(cx, cy - r); path.lineTo(cx + r, cy + r); path.lineTo(cx - r, cy + r); path.close()
                    canvas.drawPath(path, fill)
                }
                3 -> {
                    val n = 10
                    for (k in 0 until n) {
                        val rr = if (k % 2 == 0) r else r * 0.45f
                        val a = k * 2 * Math.PI / n - Math.PI / 2
                        val x = cx + (rr * Math.cos(a)).toFloat()
                        val y = cy + (rr * Math.sin(a)).toFloat()
                        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close(); canvas.drawPath(path, fill)
                }
                4 -> {
                    for (k in 0 until 6) {
                        val a = k * Math.PI / 3 - Math.PI / 2
                        val x = cx + (r * Math.cos(a)).toFloat()
                        val y = cy + (r * Math.sin(a)).toFloat()
                        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close(); canvas.drawPath(path, fill)
                }
                else -> {
                    path.addCircle(cx, cy, r, Path.Direction.CW)
                    path.addCircle(cx + r * 0.55f, cy - r * 0.25f, r * 0.85f, Path.Direction.CCW)
                    canvas.drawPath(path, fill)
                }
            }
            if (i == selected) {
                stroke.color = B2.GOLD
                canvas.drawCircle(cx, cy, r * 1.18f, stroke)
            }
        }
        // شريط الألوان
        val bw = w / colors.size
        for (i in colors.indices) {
            fill.color = colors[i]
            canvas.drawRect(i * bw, h * 0.92f, (i + 1) * bw - B2.dp(context, 2), h, fill)
        }
    }
}
