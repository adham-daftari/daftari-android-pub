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

/**
 * ٢٠ ديسمبر ٢٠٢٦ — رسم صفحة مصحف بخط الصفحة نفسه (QPC V2).
 *
 * ليه: المحرك النصي (drawText لكل كلمة) ما بيوصلش لصفحة مطبوع — التشكيل بيتزح، السجدة
 * مش موجودة، ورقم الآية بيطلع جنب الوردة. هنا كل كلمة رمز واحد (`code_v2`) من خط
 * صفحتها، والسطر كله سلسلة رموز واحدة بمقاس واحد، والتمديد أفقياً بنسبة
 * `inner_w / line_w` (بلا سقف) عشان كل سطر يقف على الإطارين.
 *
 * **الحساب على الجهاز مش على الديسكتوب:** `Paint.measureText` في أندرويد بيقرّب
 * العروض بطريقته، فكل رقم بيتطبع في اللوج (`QPC_LINE`) والهارنس بيقارنه.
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
        val v = QpcPageView(ctx, page)
        return ScrollView(ctx).apply {
            addView(v)
            setBackgroundColor(Color.rgb(253, 250, 240))
        }
    }
}

/** صفحة واحدة: خط الصفحة + رموز أسطرها، والقياس كله على الجهاز. */
class QpcPageView(ctx: Context, private val page: Int) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 30, 50) }
    private var lines: List<String> = emptyList()
    private var size = 0f
    private val pad = (24 * resources.displayMetrics.density).toInt()
    private var logged = false

    init {
        try {
            paint.typeface = Typeface.createFromAsset(ctx.assets, "qpc/p" + page + ".ttf")
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        try {
            val txt = ctx.assets.open("qpc/p" + page + ".json").bufferedReader().use { it.readText() }
            val o = JSONObject(txt)
            val arr = o.optJSONArray("lines") ?: org.json.JSONArray()
            val out = ArrayList<String>(arr.length())
            for (k in 0 until arr.length()) out.add(arr.optJSONObject(k)?.optString("codes") ?: "")
            lines = out
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** أوسع مقاس يجعل أوسع سطر = العرض الداخلي (بحث ثنائي على مقاس الخط). */
    private fun fitSize(inner: Int): Float {
        if (lines.isEmpty() || inner <= 0) return 0f
        var lo = 8f; var hi = 200f
        repeat(26) {
            val mid = (lo + hi) / 2f
            paint.textSize = mid
            var m = 0f
            for (l in lines) { val w = paint.measureText(l); if (w > m) m = w }
            if (m < inner) lo = mid else hi = mid
        }
        return (lo + hi) / 2f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (lines.isEmpty()) return
        val inner = width - 2 * pad
        if (inner <= 0) return
        size = fitSize(inner)
        paint.textSize = size
        val n = lines.size
        val lineH = if (n > 0) (height - 2 * pad) / n else height
        var maxScale = 0f
        var over = 0
        for ((i, s) in lines.withIndex()) {
            val w = paint.measureText(s)
            if (w <= 0f) continue
            val sx = inner / w
            if (sx > maxScale) maxScale = sx
            if ((sx - 1f) * w > 1f) over++
            val baseline = pad + i * lineH + lineH * 0.78f
            canvas.save()
            // RTL: نقطة الأصل على اليمين، والشد الأفقي حوالين نفس النقطة.
            canvas.translate((width - pad).toFloat(), baseline)
            canvas.scale(sx, 1f)
            canvas.drawText(s, -w, 0f, paint)
            canvas.restore()
            if (!logged) android.util.Log.e("QPC_LINE", "page=" + page + " line=" + (i + 1) +
                " line_w=" + Math.round(w) + " inner=" + inner + " scale_x=" + String.format("%.4f", sx))
        }
        if (!logged) {
            logged = true
            android.util.Log.e("QPC_PAGE", "page=" + page + " lines=" + n + " size=" + String.format("%.2f", size) +
                " inner=" + inner + " max_scale_x=" + String.format("%.4f", maxScale) + " lines_over_1px=" + over)
        }
    }
}
