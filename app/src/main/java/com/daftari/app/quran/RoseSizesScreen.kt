package com.daftari.app.quran

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment

/**
 * ٢١ ديسمبر ٢٠٢٦ — **شاشة مقارنة مقاسات الرقم جوّا الوردة.**
 *
 * ليه: كل مقاس كان بياخد رفعة وجولة لقطات كاملة عشان نعرف بيلمس القوس ولا لأ.
 * الشاشة دي بترسم **نفس الوردة بنفس الكود** (`MushafLineView` نفسه، مش رسم مقلّد)
 * بأربع مقاسات في شاشة واحدة، فالحكم يتاخد من لقطة واحدة.
 *
 * النص **مش قرآن**: كلمات عادية + علامة الآية `U+06DD` برقم من خانة ورقم من خانتين.
 * مفيش أي نص قرآني مكتوب هنا — قاعدة المشروع: النص القرآني من مخزنه بس.
 *
 * المسار: `--es route RoseSizes`.
 */
class RoseSizesScreen : Fragment() {

    private data class Row(val label: String, val scale: Float)

    // ٢١ ديسمبر ٢٠٢٦ — **اللابل = المقاس المقاس، مش التقدير.** كان مكتوب ١٥/١٨/٢١/٢٤
    // والقياس على اللقطة طلّع ١٣/١٦/١٩/٢٢ (خط الشاشة ٤٤px). لابل بيقول رقم غلط أسوأ
    // من مفيش لابل، فالأرقام دي بقت من القياس نفسه على نفس الشاشة.
    // ٢١ ديسمبر ٢٠٢٦ — **أرقام لاتينية.** دي شاشة قياس داخلية (مسح الأرقام الهندية لازم
    // يطلع صفر)، والقاعدة في المشروع إن الأرقام الظاهرة تمرّ على `U.digits`. اللابل هنا
    // قيمة قياس، مش نص للمستخدم.
    // ٢١ ديسمبر ٢٠٢٦ — اللابل بقى نسبة الرقم للدايرة الداخلية، مش مقاس خط.
    // السبب: المشكلة اللي المستخدم شافها إن الرقم بيغرق في الوردة، والمقياس الصح هو
    // نسبة الحبر للدايرة الداخلية (كانت ١٠٫٧٪ والهدف ٥٥-٦٠٪). digitScale بقى مضاعِف
    // على الهدف ٥٧٫٥٪، فالأربع صفوف دي بتقارن ٥٠ · ٥٥ · ٥٧٫٥ · ٦٠٪ على نفس الوردة.
    private val rows = listOf(
        Row("50%", 0.870f),
        Row("55%", 0.957f),
        Row("57.5%", 1.000f),
        Row("60%", 1.043f)
    )

    override fun onCreateView(i: android.view.LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((10 * dp).toInt(), (10 * dp).toInt(), (10 * dp).toInt(), (10 * dp).toInt())
            setBackgroundColor(Color.parseColor("#F6F1E4"))
        }
        val face = try { resources.getFont(com.daftari.app.R.font.digitalkhatt_madina) } catch (e: Throwable) { null }
        for (r in rows) {
            val head = TextView(ctx).apply {
                text = "الرقم " + r.label + "  ·  scale=" + r.scale
                textSize = 13f
                setTextColor(Color.parseColor("#6B5B3E"))
                gravity = Gravity.RIGHT
                setPadding(0, (10 * dp).toInt(), 0, (2 * dp).toInt())
            }
            col.addView(head)
            val line = MushafLineView(ctx)
            line.digitScale = r.scale
            // كلمات عادية، والعلامة `U+06DD` بعد الكلمة ووراها الرقم — نفس شكل المخزن.
            line.setLine(
                listOf("كلمةٌ", "أُخرى\u06DD٨", "ثالثة\u06DD١٤", "رابعة"),
                sizePx = 44f, face = face, color = Color.parseColor("#1E2430")
            )
            col.addView(line, LinearLayout.LayoutParams(-1, line.lineHeight.toInt().coerceAtLeast(1)))
            val rule = View(ctx).apply { setBackgroundColor(Color.parseColor("#D8CDB4")) }
            col.addView(rule, LinearLayout.LayoutParams(-1, 1))
        }
        return ScrollView(ctx).apply { addView(col) }
    }
}
