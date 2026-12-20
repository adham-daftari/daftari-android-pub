package com.daftari.app.build.sys

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0232 — مولّد أنماط هندسية إسلامية خوارزمي.
 *
 * النمط بيتولّد بالكود: شبكة نجوم ثمانية من تماثل ودوران، والمستخدم بيتحكم في التماثل
 * والتلوين والتعقيد. زخرفة هندسية بحتة — مفيش كائن حي ولا صورة.
 */
class Itm0232 : Fragment() {
    private lateinit var col: LinearLayout

    private class Pattern(c: android.content.Context, private val sym: Int, private val depth: Int, private val gold: Boolean) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onMeasure(w: Int, h: Int) { setMeasuredDimension(w, B4.dp(context, 220)) }
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            p.style = Paint.Style.FILL; p.color = B4.cream(context, B4.Pal.NEW)
            canvas.drawRect(0f, 0f, w, h, p)
            val cx = w / 2f; val cy = h / 2f
            val r = minOf(w, h) * 0.44f
            val n = sym.coerceIn(4, 16)
            for (ring in 0 until depth.coerceIn(1, 4)) {
                val rr = r * (1f - ring * 0.22f)
                for (i in 0 until n) {
                    val a0 = Math.toRadians(360.0 / n * i + ring * (360.0 / n / 2))
                    val a1 = Math.toRadians(360.0 / n * (i + 1) + ring * (360.0 / n / 2))
                    val path = Path()
                    path.moveTo(cx, cy)
                    path.lineTo(cx + (Math.cos(a0) * rr).toFloat(), cy + (Math.sin(a0) * rr).toFloat())
                    path.lineTo(cx + (Math.cos((a0 + a1) / 2) * rr * 0.55f).toFloat(),
                        cy + (Math.sin((a0 + a1) / 2) * rr * 0.55f).toFloat())
                    path.lineTo(cx + (Math.cos(a1) * rr).toFloat(), cy + (Math.sin(a1) * rr).toFloat())
                    path.close()
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = B4.dp(context, 1).toFloat()
                    p.color = if (gold) B4.gold(context) else B4.blue(context, B4.Pal.NEW)
                    canvas.drawPath(path, p)
                }
            }
            p.style = Paint.Style.FILL
            p.color = if (gold) B4.blue(context, B4.Pal.NEW) else B4.gold(context)
            canvas.drawCircle(cx, cy, B4.dp(context, 6).toFloat(), p)
        }
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val sym = SA.i(c, "s232_sym", 8)
        val depth = SA.i(c, "s232_depth", 2)
        val gold = SA.b(c, "s232_gold", true)

        val s = S.section(c, col, "النمط", "توليد خوارزمي", "◈")
        s.addView(Pattern(c, sym, depth, gold))
        s.addView(SA.slider(c, "التماثل (عدد الأضلاع)", 4, 16, sym) { v -> SA.setI(c, "s232_sym", v) })
        s.addView(SA.slider(c, "التعقيد (عدد الحلقات)", 1, 4, depth) { v -> SA.setI(c, "s232_depth", v) })
        B4.row(c, s, "ذهبي على كريمي", "بدّل بين لوحتين", B4.toggle(c, gold)).also {
            s.getChildAt(s.childCount - 1).setOnClickListener { SA.setB(c, "s232_gold", !gold); reload() }
        }
        S.kv(c, s, "عدد الأضلاع", SA.d(c, (sym * depth).toString()), bold = true)
        S.kv(c, s, "الألوان", if (gold) "ذهبي · كحلي · كريمي" else "كحلي · ذهبي · كريمي", bold = true)

        val n = S.section(c, col, "قواعد التوليد", "من السبيك", "◉")
        S.note(c, n, "التماثل والتلوين والتعقيد تحت إيدك. كل نمط بيتحسب من الأرقام دي، مفيش صورة محفوظة ولا رسمة جاهزة.")
        S.note(c, n, "زخرفة هندسية بحتة: نجوم ومضلعات وخطوط — بلا كائن حي، زي ما القواعد الصارمة بتطلب.")
        B4.footer(c, col, "غيّر الأرقام وشوف النمط بيتغيّر فورًا")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مولّد الأنماط", "ITM-0232 · تماثل وتلوين وتعقيد")
        col = c0; reload(); return sv
    }
}
