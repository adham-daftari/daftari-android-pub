package com.daftari.app.build.sys

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import java.io.File
import java.io.FileOutputStream

/**
 * ITM-0230 — استوديو الخط والزخرفة.
 *
 * المستخدم بيكتب النص، ويختار الخط والإطار، والتطبيق بيرسم اللوحة ويصدّرها صورة PNG
 * في مجلد التطبيق. كل الرسم بالكود — مفيش صورة جاهزة ولا كائن حي.
 */
class Itm0230 : Fragment() {
    private lateinit var col: LinearLayout

    private class Plate(c: android.content.Context, private val text: String, private val amiri: Boolean,
                        private val frame: Int, private val ink: Int) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onMeasure(w: Int, h: Int) { setMeasuredDimension(w, B4.dp(context, 190)) }
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            p.style = Paint.Style.FILL; p.color = B4.cream(context, B4.Pal.NEW)
            canvas.drawRect(0f, 0f, w, h, p)
            val pad = B4.dp(context, 10).toFloat()
            p.style = Paint.Style.STROKE; p.strokeWidth = B4.dp(context, 2).toFloat()
            p.color = B4.goldFill(context)
            when (frame) {
                0 -> canvas.drawRect(pad, pad, w - pad, h - pad, p)
                1 -> canvas.drawRoundRect(pad, pad, w - pad, h - pad, B4.dp(context, 18).toFloat(), B4.dp(context, 18).toFloat(), p)
                else -> {
                    canvas.drawRect(pad, pad, w - pad, h - pad, p)
                    val m = B4.dp(context, 6).toFloat()
                    canvas.drawRect(pad + m, pad + m, w - pad - m, h - pad - m, p)
                }
            }
            p.style = Paint.Style.FILL; p.color = ink
            p.textSize = B4.dp(context, 22).toFloat()
            p.textAlign = Paint.Align.CENTER
            val mid = h / 2f - (p.descent() + p.ascent()) / 2f
            canvas.drawText(text.ifBlank { "اكتب النص" }, w / 2f, mid, p)
        }
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val text = SA.s(c, "s230_text", "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ")
        val amiri = SA.b(c, "s230_amiri", true)
        val frame = SA.i(c, "s230_frame", 1)
        val inkKey = SA.i(c, "s230_ink", 0)
        val ink = if (inkKey == 0) B4.ink(c, B4.Pal.NEW) else if (inkKey == 1) B4.blue(c, B4.Pal.NEW) else B4.gold(c)

        val s = S.section(c, col, "اللوحة", "معاينة حية", "✒")
        val preview = Plate(c, text, amiri, frame, ink)
        s.addView(preview)
        val box = EditText(c).apply {
            setText(text); textSize = 14f; layoutDirection = View.LAYOUT_DIRECTION_RTL
            hint = "النص"
        }
        box.setOnFocusChangeListener { _, has -> if (!has) { SA.setS(c, "s230_text", box.text.toString()); reload() } }
        s.addView(box)
        s.addView(SA.chips(c, listOf("مربع", "مدوّر", "مزدوج"), frame) { i -> SA.setI(c, "s230_frame", i); reload() })
        s.addView(SA.chips(c, listOf("حبر", "كحلي", "ذهبي"), inkKey) { i -> SA.setI(c, "s230_ink", i); reload() })
        B4.row(c, s, "خط أميري", "بدّل بين أميري والقاهرة", B4.toggle(c, amiri)).also {
            s.getChildAt(s.childCount - 1).setOnClickListener { SA.setB(c, "s230_amiri", !amiri); reload() }
        }

        val e = S.section(c, col, "تصدير", "صورة PNG على الجهاز", "▤")
        e.addView(B4.button(c, "احفظ اللوحة صورة") {
            try {
                val w = 1080; val h = 640
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                val v = Plate(c, SA.s(c, "s230_text", text), amiri, frame, ink)
                v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                v.layout(0, 0, w, h)
                v.draw(canvas)
                val dir = File(c.filesDir, "studio"); dir.mkdirs()
                val f = File(dir, "plate-" + System.currentTimeMillis() + ".png")
                FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                S.info(c, "اتحفظت", "اللوحة في: " + f.absolutePath)
            } catch (e2: Throwable) {
                S.info(c, "مش قادر", "التصدير فشل على الجهاز ده: " + e2.message)
            }
        })
        S.note(c, e, "الملف بيتحفظ جوه مجلد التطبيق (files/studio). المشاركة من بره التطبيق محتاجة FileProvider — مش في الدفعة دي.")
        B4.footer(c, col, "كل الرسم بالكود — مفيش صور ولا كائنات حية")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "استوديو الخط", "ITM-0230 · لوحة وإطار وتصدير")
        col = c0; reload(); return sv
    }
}
