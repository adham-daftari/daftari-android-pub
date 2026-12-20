package com.daftari.app.quran

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.ScrollView
import androidx.fragment.app.Fragment
import org.json.JSONObject
import kotlin.random.Random

/**
 * ٢٠ ديسمبر ٢٠٢٦ — رسم صفحة مصحف بخط الصفحة نفسه (QPC V2).
 *
 * ليه: المحرك النصي (drawText لكل كلمة) ما بيوصلش لصفحة مطبوع — التشكيل بيتزح، السجدة
 * مش موجودة، ورقم الآية بيطلع جنب الوردة. هنا كل كلمة رمز واحد (`code_v2`) من خط
 * صفحتها، والسطر كله سلسلة رموز واحدة بمقاس واحد، والتمديد أفقياً بنسبة
 * `inner_w / line_w` (بلا سقف) عشان كل سطر يقف على الإطارين.
 *
 * **جدول مواضع الكلمات** بيتحسب **وقت الرسم نفسه** (مش بعده): كل كلمة لها `x0`/`x1`
 * بعد الشد، فنفس الأرقام اللي اترسمت هي اللي بتتحاكم في اللمس والتظليل.
 *
 * **القاعدة بالنوع مش بالعرض** (٢٠٢٦/١٢/٢٠): اللي بيتوسّط هو عنوان السورة والبسملة بس،
 * ونوعهم جاي من البيانات (`t` = `surah_name`/`basmala`). أي سطر فيه كلام قرآن بيتشد
 * للمقاس الكامل مهما كان قصير — زي المطبوع. مفيش «قصير أوي فبيتوسّط»: لو سطر قرآن طلع
 * قصير ده عيب بيانات بيتصلّح في المصدر، مش يتخفي بقاعدة عرض.
 */
class QpcPageScreen : Fragment() {
    companion object {
        fun make(page: Int) = QpcPageScreen().apply {
            arguments = Bundle().apply { putInt("page", page) }
        }
    }

    override fun onCreateView(i: android.view.LayoutInflater, c: android.view.ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val page = arguments?.getInt("page") ?: 3
        return ScrollView(ctx).apply {
            addView(QpcPageView(ctx, page))
            setBackgroundColor(Color.rgb(253, 250, 240))
        }
    }
}

/** رمز على السطر: الرموز نفسها ونوعها من البيانات (`word`/`end`/`surah_name`/`basmala`). */
data class QpcTok(val c: String, val t: String)

/** كلمة على الصفحة: سطرها وترتيبها وحدودها بعد الشد. */
data class QpcWord(val line: Int, val index: Int, val x0: Float, val x1: Float, val y0: Float, val y1: Float)

class QpcPageView(ctx: Context, private val page: Int) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 30, 50) }
    private var lines: List<List<QpcTok>> = emptyList()
    private val words = ArrayList<QpcWord>()
    private var size = 0f
    private val pad = (24 * resources.displayMetrics.density).toInt()
    private var logged = false

    init {
        try { paint.typeface = Typeface.createFromAsset(ctx.assets, "qpc/p" + page + ".ttf") }
        catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        try {
            val o = JSONObject(ctx.assets.open("qpc/p" + page + ".json").bufferedReader().use { it.readText() })
            val arr = o.optJSONArray("lines") ?: org.json.JSONArray()
            val out = ArrayList<List<QpcTok>>(arr.length())
            for (k in 0 until arr.length()) {
                val wa = arr.optJSONObject(k)?.optJSONArray("words") ?: org.json.JSONArray()
                val l = ArrayList<QpcTok>(wa.length())
                for (j in 0 until wa.length()) {
                    val e = wa.opt(j)
                    val tok = if (e is JSONObject) QpcTok(e.optString("c"), e.optString("t", "word"))
                              else QpcTok(e?.toString() ?: "", "word")
                    if (tok.c.isNotEmpty()) l.add(tok)
                }
                out.add(l)
            }
            lines = out
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** ارتفاع السطر من مقاييس الخط نفسه — مفيش رقم مكتوب بالإيد. */
    private fun lineHeight(): Float {
        val fm = paint.fontMetrics
        return fm.descent - fm.ascent
    }

    /**
     * ٢٠٢٦/١٢/٢٠ — `QpcPageView` جوه `ScrollView`، و`ScrollView` بيقيس الابن بارتفاع
     * UNSPECIFIED، فـ `View` الافتراضي بيرجّع ارتفاع ٠ → `lineH` سالب → الصفحة بتترسم
     * فاضية. الارتفاع هنا من البيانات: عدد السطور × ارتفاع السطر من الخط + الهوامش.
     */
    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = if (MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED) 1080 else MeasureSpec.getSize(wSpec)
        val inner = (w - 2 * pad).toFloat()
        val s = if (inner > 0f && lines.isNotEmpty()) fitSize(inner) else 0f
        paint.textSize = s
        val h = if (s > 0f && lines.isNotEmpty()) (2 * pad + lines.size * lineHeight()).toInt() else 2 * pad
        setMeasuredDimension(w, h)
    }

    private fun fitSize(inner: Float): Float {
        if (lines.isEmpty() || inner <= 0f) return 0f
        var lo = 8f; var hi = 200f
        repeat(26) {
            val mid = (lo + hi) / 2f
            paint.textSize = mid
            var m = 0f
            for (l in lines) { val w = paint.measureText(l.joinToString("") { it.c }); if (w > m) m = w }
            if (m < inner) lo = mid else hi = mid
        }
        return (lo + hi) / 2f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (lines.isEmpty()) return
        val inner = (width - 2 * pad).toFloat()
        if (inner <= 0f) return
        size = fitSize(inner)
        paint.textSize = size
        val n = lines.size
        val lineH = if (n > 0) lineHeight() else 0f
        words.clear()
        var maxScale = 0f; var over = 0; var minScale = 9f; var head = 0; var qOver = 0
        for ((i, ws) in lines.withIndex()) {
            if (ws.isEmpty()) continue
            val lineStr = ws.joinToString("") { it.c }
            val w = paint.measureText(lineStr)
            if (w <= 0f) continue
            // النوع من البيانات: عنوان سورة أو بسملة → توسيط. أي كلام تاني → شد كامل.
            val isHeader = ws.all { it.t == "surah_name" || it.t == "basmala" || it.t == "header" }
            val sx = if (isHeader) 1f else inner / w
            if (isHeader) head++ else {
                if (sx > maxScale) maxScale = sx
                if (sx < minScale) minScale = sx
                if ((sx - 1f) * w > 1f) over++
                if (sx > 1.06f) qOver++
            }
            val baseline = pad + i * lineH - paint.fontMetrics.ascent
            val y0 = pad + i * lineH
            val y1 = y0 + lineH
            val startX = if (isHeader) (width - w) / 2f else (width - pad) - w * sx
            canvas.save()
            canvas.translate(startX, baseline)
            canvas.scale(sx, 1f)
            canvas.drawText(lineStr, 0f, 0f, paint)
            canvas.restore()
            var cursor = w
            for ((j, word) in ws.withIndex()) {
                val ww = paint.measureText(word.c)
                val x0 = startX + (cursor - ww) * sx
                val x1 = startX + cursor * sx
                words.add(QpcWord(i, j, x0, x1, y0, y1))
                cursor -= ww
                if (!logged) android.util.Log.e("QPC_WORD", "page=" + page + " line=" + (i + 1) +
                    " word=" + (j + 1) + " x0=" + Math.round(x0) + " x1=" + Math.round(x1) +
                    " y0=" + Math.round(y0) + " y1=" + Math.round(y1))
            }
            if (!logged) android.util.Log.e("QPC_LINE", "page=" + page + " line=" + (i + 1) +
                " line_w=" + Math.round(w) + " inner=" + inner + " scale_x=" + String.format("%.4f", sx))
        }
        if (!logged) {
            logged = true
            android.util.Log.e("QPC_PAGE", "page=" + page + " lines=" + n + " size=" + String.format("%.2f", size) +
                " inner=" + inner + " max_scale_x=" + String.format("%.4f", maxScale) +
                " min_scale_x=" + String.format("%.4f", minScale) +
                " spread=" + String.format("%.4f", maxScale - minScale) +
                " lines_over_1px=" + over + " header_lines=" + head + " quran_lines_over_106=" + qOver +
                " words=" + words.size)
            tapTest()
        }
    }

    /** الكلمة اللي تحت نقطة، أو null. */
    fun wordAt(x: Float, y: Float): QpcWord? =
        words.firstOrNull { x >= it.x0 && x <= it.x1 && y >= it.y0 && y <= it.y1 }

    /**
     * ١٠ لمسات في مواضع عشوائية **جوه** حدود كلمات معروفة، والتحقق إن `wordAt` بترجّع
     * نفس الكلمة اللي النقطة اتاخدت منها. ١٠/١٠ = الجدول مطابق للرسم.
     */
    private fun tapTest() {
        if (words.isEmpty()) return
        val rnd = Random(20261220)
        var ok = 0
        repeat(10) { k ->
            val w = words[rnd.nextInt(words.size)]
            val x = w.x0 + (w.x1 - w.x0) * (0.2f + 0.6f * rnd.nextFloat())
            val y = w.y0 + (w.y1 - w.y0) * (0.3f + 0.4f * rnd.nextFloat())
            val got = wordAt(x, y)
            val same = got != null && got.line == w.line && got.index == w.index
            if (same) ok++
            android.util.Log.e("QPC_TAP", "i=" + (k + 1) + " x=" + Math.round(x) + " y=" + Math.round(y) +
                " expect=line" + (w.line + 1) + "/w" + (w.index + 1) +
                " got=" + (got?.let { "line" + (it.line + 1) + "/w" + (it.index + 1) } ?: "none") +
                " ok=" + (if (same) 1 else 0))
        }
        android.util.Log.e("QPC_TAPS_OK", ok.toString() + "/10")
    }
}
