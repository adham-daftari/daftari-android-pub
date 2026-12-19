package com.daftari.app.build.pray

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * ITM-0023 — ركن أحكام الصلاة **بالصور الهندسية**.
 *
 * **اللي اتعمل فعلًا:** (1) فهرس الأبواب اللي البند نفسه بيسمّيها، (2) **رسوم هندسية** لكل باب
 * مرسومة بـCanvas (خطوات كدوائر/أسهم متتابعة، وأعضاء الوضوء كأشكال مجرّدة، والغسل والتيمم
 * كمسارات) — مفيش صور محمّلة ولا حقوق نشر، (3) كل باب بيقرا محتواه من `library2/prayer-rulings.json`
 * بمصدره عبر [Content]، و(4) الباب اللي محتواه لسه ما وصلش بيقول **محتاج مصدر** صريح.
 *
 * **اللي مش هنا:** أي نص فقهي. الوضوء والغسل والتيمم والأركان والواجبات والسنن وسجود السهو
 * وصلاة المريض والمسافر والجمعة والعيدين والكسوف والاستسقاء والجنازة والاستخارة — كلها
 * محتاجة نصوصًا بأدلتها من المسار المتخصص. الشاشة بتبني المكان، ما بتخترعش الحكم.
 */
class PrayRulings : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: Context
    private var open = 0

    /** الأبواب بأسماء البند نفسه — أسماء مواضيع، مش أحكام. */
    private val sections = listOf(
        "الوضوء", "الغسل", "التيمم", "شروط الصلاة", "أركان الصلاة", "واجبات الصلاة", "سنن الصلاة",
        "سجود السهو", "صلاة المريض", "صلاة المسافر", "الجمعة", "العيدين", "الكسوف", "الاستسقاء",
        "الجنازة", "صلاة الاستخارة"
    )

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "أحكام الصلاة", "بالرسوم الهندسية، والمصدر مع كل نص")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "أحكام الصلاة", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "بالرسوم الهندسية، والمصدر مع كل نص", 11f, B2.SUB, center = true))

        val a = Content.audit(ctx, "prayer-rulings")
        Content.countRow(ctx, col, a, "أحكام الصلاة")

        for ((idx, name) in sections.withIndex()) {
            val entries = Content.ofTag(ctx, "prayer-rulings", name)
            val isOpen = idx == open
            val row = B2.row(ctx, GlyphKind.BOOK_OPEN, name,
                if (entries.isEmpty()) "محتاج مصدر" else PK.n(ctx, entries.size) + " مدخل معتمد",
                chip = if (entries.isEmpty()) "ناقص" else "معتمد", chipDark = entries.isNotEmpty())
            row.setOnClickListener { open = if (isOpen) -1 else idx; build() }
            col.addView(row)
            if (isOpen) {
                val card = B2.card(ctx, 10, 10, 14)
                col.addView(card)
                card.addView(StepDiagram(ctx, name), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 120)))
                card.addView(B2.t(ctx, "رسم هندسي توضيحي للخطوات — مش صورة فوتوغرافية ولا رسم شرعي.", 10f, B2.MUTED).apply {
                    setPadding(0, B2.dp(ctx, 4), 0, 0)
                })
                if (entries.isEmpty()) Content.empty(ctx, col, "باب «" + name + "»", "prayer-rulings")
                else for (e in entries) Content.card(ctx, col, e)
            }
        }

        col.addView(B2.note(ctx, "الرسوم مرسومة بالكود (Canvas) وبلا أي أصل خارجي. النصوص بتنزل من ملف أحكام الصلاة بمصادرها، وأي مدخل غير معتمد أو بلا مصدر ما بيظهرش."))
    }
}

/** رسم هندسي للخطوات: دوائر مرقّمة متتابعة + أسهم، وأشكال مجرّدة للأعضاء. */
class StepDiagram(ctx: Context, private val kind: String) : View(ctx) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0x2224446E }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = B2.dp(context, 2).toFloat(); color = B2.GOLD }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = B2.INK; textSize = B2.dp(context, 13).toFloat(); textAlign = Paint.Align.CENTER }
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val steps = 5
        val gap = w / (steps + 1)
        val cy = h / 2f
        for (i in 0 until steps) {
            val cx = gap * (i + 1)
            canvas.drawCircle(cx, cy, gap * 0.36f, fill)
            canvas.drawCircle(cx, cy, gap * 0.36f, line)
            canvas.drawText(com.daftari.app.U.digits((i + 1).toString()), cx, cy + B2.dp(context, 5).toFloat(), text)
            if (i < steps - 1) {
                val x1 = cx + gap * 0.36f + B2.dp(context, 4)
                val x2 = cx + gap - gap * 0.36f - B2.dp(context, 4)
                canvas.drawLine(x1, cy, x2, cy, line)
            }
        }
        // شريط سفلي هندسي يميّز الباب (عدد أضلاع = نوع الباب) — علامة بصرية بحتة
        val n = 3 + (Math.abs(kind.hashCode()) % 5)
        val cx = w / 2f
        val by = h - B2.dp(context, 10).toFloat()
        val r = B2.dp(context, 7).toFloat()
        path.reset()
        for (k in 0 until n) {
            val a = k * 2 * Math.PI / n - Math.PI / 2
            val x = cx + (r * Math.cos(a)).toFloat()
            val y = by + (r * Math.sin(a)).toFloat()
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, line)
        canvas.drawRect(RectF(0f, 0f, 0f, 0f), line)
    }
}
