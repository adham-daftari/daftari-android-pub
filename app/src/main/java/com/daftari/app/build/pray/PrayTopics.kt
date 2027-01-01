package com.daftari.app.build.pray

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * ITM-0183 — الشبكة الموضوعية.
 *
 * **اللي اتعمل:** عارض شبكة تفاعلي: بتختار موضوع، فبيترسم عقدة مركزية وحواليها عُقد المواد
 * المتصلة بيها بخطوط، وتضغط على أي عقدة تشوف نصها **ومصدرها**. البيانات من
 * `library2/topics.json` (اللي بيبنيه الفهرس الموضوعي الموثّق بتاعك).
 *
 * **قبل ما الفهرس يوصل:** الشاشة بتشتغل على **بيانات حقيقية موجودة** — أبواب حزمة الأذكار
 * (134 بابًا و303 مدخل بمصادرها) — كعرض حي للشبكة، ومكتوب على الشاشة إن هذه بيانات الأذكار
 * مؤقتًا لحد ما فهرس الآيات يوصل. مفيش ولا آية مكتوبة في الكود.
 */
class PrayTopics : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: Context
    private var topic = ""
    private var picked = -1
    private var nodes: List<Pair<String, String>> = emptyList()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "الشبكة الموضوعية", "اختار موضوع وشوف المرتبط بيه")
        col = sc.col
        build()
        return sc.root
    }

    private fun topics(): List<String> {
        val fromFile = Content.visible(ctx0, "topics").flatMap { it.tags }.distinct()
        if (fromFile.isNotEmpty()) return fromFile
        return try {
            com.daftari.app.library.Adhkar2.groups(ctx0).map { it.titleClean.ifBlank { it.name } }.distinct()
        } catch (e: Throwable) { emptyList() }
    }

    private fun nodesOf(t: String): List<Pair<String, String>> {
        val fromFile = Content.ofTag(ctx0, "topics", t)
        if (fromFile.isNotEmpty()) return fromFile.map { com.daftari.app.U.clipAtWord(it.body, 70) to it.source }
        return try {
            com.daftari.app.library.Adhkar2.groups(ctx0)
                .firstOrNull { it.titleClean.ifBlank { it.name } == t }
                ?.entries?.map { com.daftari.app.U.clipAtWord(it.duaText.ifBlank { it.displayText }, 70) to it.source }
                ?: emptyList()
        } catch (e: Throwable) { emptyList() }
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "الشبكة الموضوعية", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "اختار موضوع وشوف المرتبط بيه", 11f, B2.SUB, center = true))

        val ts = topics()
        val hasIndex = Content.visible(ctx, "topics").isNotEmpty()
        val card = B2.card(ctx, 12, 10, 14)
        col.addView(card)
        card.addView(B2.t(ctx,
            if (hasIndex) PK.n(ctx, ts.size) + " مواضيع · " + PK.n(ctx, Content.visible(ctx, "topics").size) + " مدخل"
            else "الفهرس الموضوعي لسه ما وصلش — الشبكة بتعرض أبواب الأذكار مؤقتًا (" + PK.n(ctx, ts.size) + " باب)",
            12f, if (hasIndex) B2.INK else 0xFFC9A227.toInt(), bold = true))
        // ٢٠ ديسمبر ٢٠٢٦ — السطر ده كان **نص مواصفة داخلي ظاهر للمستخدم** («المطلوب: فهرس
        // موضوعي موثّق… لحد ما يوصل…»). ده كلام للباني مش للمستخدم، واتشال.
        // وسطر «العرض مؤقت من أبواب الأذكار» بيتقال بس لما الفهرس غير موجود فعلًا.
        if (!hasIndex) {
            card.addView(B2.t(ctx, "الشبكة بتعرض أبواب الأذكار لحد ما الفهرس الموضوعي يوصل.", 10.5f, B2.SUB).apply {
                setPadding(0, B2.dp(ctx, 4), 0, 0)
            })
        }

        if (ts.isEmpty()) {
            Content.empty(ctx, col, "الفهرس الموضوعي", "topics")
            return
        }
        if (topic.isBlank()) topic = ts.first()

        col.addView(B2.section(ctx, "الموضوعات", PK.n(ctx, ts.size), onDark = true))
        var row: LinearLayout? = null
        for ((i, t) in ts.withIndex()) {
            if (i % 3 == 0) {
                row = PK.hrow(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = B2.dp(ctx, 3)
                    }
                }
                col.addView(row)
            }
            row!!.addView(B2.chipView(ctx, com.daftari.app.U.clipAtWord(t, 18), t == topic).apply {
                isClickable = true
                setOnClickListener { topic = t; picked = -1; build() }
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B2.dp(ctx, 3) })
        }

        nodes = nodesOf(topic)
        // ٢٠ ديسمبر ٢٠٢٦ — «3 عقدة» عربي غلط (جمع ٣–١٠ مجرور: عُقَد). بقت «٣ عُقد».
        col.addView(B2.section(ctx, "شبكة «" + topic + "»", PK.n(ctx, nodes.size) + " عُقد"))
        val g = B2.card(ctx, 8, 8, 16)
        col.addView(g)
        g.addView(TopicGraph(ctx, nodes.size, picked, topic) { idx -> picked = idx; build() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, B2.dp(ctx, 220)))

        if (nodes.isEmpty()) {
            col.addView(B2.note(ctx, "مفيش عُقد للموضوع ده."))
        } else if (picked in nodes.indices) {
            val n = nodes[picked]
            val c = B2.card(ctx, 12, 12, 14)
            col.addView(c)
            c.addView(B2.t(ctx, n.first, 16f, B2.INK).apply { typeface = B2.meem(ctx); setLineSpacing(0f, 1.6f) })
            c.addView(B2.t(ctx, "المصدر: " + (n.second.ifBlank { "بلا مصدر" }), 10.5f, B2.MUTED).apply {
                setPadding(0, B2.dp(ctx, 6), 0, 0)
            })
        } else {
            col.addView(B2.note(ctx, "اضغط على أي عقدة في الشبكة تشوف نصها ومصدرها."))
        }
    }
}

/** شبكة نجوم: عقدة مركزية وحواليها عُقد المواد، وخطوط بينهم. الضغط بيختار عقدة. */
class TopicGraph(ctx: Context, private val count: Int, private val selected: Int, private val centerLabel: String, private val onPick: (Int) -> Unit) : View(ctx) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = B2.dp(context, 1).toFloat() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = B2.INK; textSize = B2.dp(context, 10).toFloat(); textAlign = Paint.Align.CENTER }
    private val centerText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = B2.TITLE; textSize = B2.dp(context, 11).toFloat(); textAlign = Paint.Align.CENTER }

    private fun radiusFor(i: Int): Float = Math.min(width, height) * if (i == 0) 0.16f else 0.075f

    private fun pos(i: Int): Pair<Float, Float> {
        val cx = width / 2f
        val cy = height / 2f
        if (i == 0) return cx to cy
        val r = Math.min(width, height) * 0.38f
        val n = Math.max(1, count - 1)
        val a = (i - 1) * 2 * Math.PI / n - Math.PI / 2
        return (cx + (r * Math.cos(a)).toFloat()) to (cy + (r * Math.sin(a)).toFloat())
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action != MotionEvent.ACTION_DOWN) return true
        var best = -1
        var bestD = Float.MAX_VALUE
        for (i in 0 until count) {
            val (x, y) = pos(i)
            val d = Math.hypot((e.x - x).toDouble(), (e.y - y).toDouble()).toFloat()
            if (d < bestD) { bestD = d; best = i }
        }
        if (best >= 0 && bestD < B2.dp(context, 34)) onPick(if (best == 0) -1 else best)
        return true
    }

    override fun onDraw(canvas: Canvas) {
        if (count <= 0) return
        val c = pos(0)
        line.color = B2.CARD_EDGE
        for (i in 1 until count) {
            val p = pos(i)
            canvas.drawLine(c.first, c.second, p.first, p.second, line)
        }
        fill.color = B2.NAVY
        canvas.drawCircle(c.first, c.second, radiusFor(0), fill)
        canvas.drawText(com.daftari.app.U.clipAtWord(centerLabel, 12), c.first, c.second + B2.dp(context, 4).toFloat(), centerText)
        for (i in 1 until count) {
            val p = pos(i)
            fill.color = if (i == selected) B2.GOLD else B2.CARD_IN
            canvas.drawCircle(p.first, p.second, radiusFor(i), fill)
            line.color = B2.GOLD
            canvas.drawCircle(p.first, p.second, radiusFor(i), line)
            canvas.drawText(com.daftari.app.U.digits(i.toString()), p.first, p.second + B2.dp(context, 4).toFloat(), text)
        }
    }
}
