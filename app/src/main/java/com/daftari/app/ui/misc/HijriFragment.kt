package com.daftari.app.ui.misc

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.databinding.FragmentHijriBinding
import java.time.LocalDate
import com.daftari.app.ui.design.Depth

class HijriFragment : Fragment() {
    private var _b: FragmentHijriBinding? = null
    private val b get() = _b!!
    // التحويل بقى في U.hijriFields (نفس تقويم أم القرى ونفس تصحيح الهلال)،
    // فالشاشة ما تختلفش عن باقي التطبيق.
    private fun hijriFields(d: LocalDate): Triple<Int, Int, Int> = U.hijriFields(d)
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentHijriBinding.inflate(i, c, false); return b.root
    }
    override fun onViewCreated(v: View, s: Bundle?) {
        // طبقة العمق (١٧ ديسمبر ٢٠٢٦): إطار محفور حوالين الشاشة + كروت بتدرّج وحدّ ذهبي.
        Depth.attachFrame(v)
        Depth.deepenCards(v)
        val prefs = Prefs(requireContext())
        val ar = prefs.arabicDigits
        val today = LocalDate.now()
        b.tvHijriToday.text = "اليوم: " + U.hijri(today, ar) + "\nالموافق: " + U.gregorian(today, ar)
        // نفس المناسبات الثابتة زي ما هي، بس الشهور بقت ١..١٢ بدل ٠..١١
        // عشان تتفق مع U.hijriFields. الترتيب والعدد ما اتغيّرش.
        val occasions = listOf(
            Triple(1, 1, "رأس السنة الهجرية"), Triple(1, 9, "يوم تاسوعاء"), Triple(1, 10, "يوم عاشوراء"),
            Triple(3, 12, "المولد النبوي الشريف"), Triple(7, 27, "ليلة الإسراء والمعراج"),
            Triple(8, 15, "ليلة النصف من شعبان"), Triple(9, 1, "بداية رمضان"), Triple(9, 27, "ليلة القدر (المرجحة)"),
            Triple(10, 1, "عيد الفطر"), Triple(12, 9, "يوم عرفة"), Triple(12, 10, "عيد الأضحى")
        )
        // **مفيش سقف ستة مناسبات.** كان `found < 6 && guard < 400`، فالسادسة بتقفل القايمة في سكوت
        // والباقي بيتشال من غير ما حد يعرف. دلوقتي كل اللي جوه سنة (٤٠٠ يوم) بيتعرض.
        //
        // **الحساب على thread تاني:** ٤٠٠ نداء لـ`U.hijriFields` (تقويم ICU) كان بيتنفّذ على
        // الـmain thread جوّه `onViewCreated` قبل أول رسم، فالفتح بيتلج. المنطق زي ما هو بالحرف،
        // بس بيتنفّذ بعيد عن الـmain وبيرجع يرسم على الـmain.
        b.tvOccasions.text = "…"
        val root = b.root
        Thread {
            val sb = StringBuilder()
            var d = today
            var guard = 0
            while (guard < 400) {
                val (_, hm, hd) = hijriFields(d)
                val oc = occasions.find { it.first == hm && it.second == hd }
                if (oc != null && d >= today) {
                    sb.append("• ").append(oc.third).append(" - ").append(U.gregorian(d, ar)).append("\n")
                }
                d = d.plusDays(1); guard++
            }
            // **التاريخ يفضل، والسند بيبان.** المناسبات دي تواريخ متعارف عليها، وبعضها محل خلاف في
            // تحديده — والسطر ده بيفرق بين «التطبيق بيفتيك» و«التطبيق بينقل المتعارف عليه».
            val text = if (sb.isEmpty()) "لا توجد مناسبات قريبة."
                else sb.toString().trim() + "\n\nالمناسبات دي تواريخ متعارف عليها، وبعضها محل خلاف في تحديده — راجع مصادرك."
            root.post {
                if (isAdded && view != null) b.tvOccasions.text = text
            }
        }.start()
        renderMine()
    }

    /**
     * ITM-0212: مناسبات المستخدم — إضافة ومسح، فوق المناسبات الثابتة اللي فوق.
     * بتترسم برمجيًا تحت الجذر، فمفيش تغيير في ملف الـlayout المشترك.
     */
    private fun renderMine() {
        val ctx = requireContext()
        val ar = Prefs(ctx).arabicDigits
        // ١٥ ديسمبر ٢٠٢٦: الجذر هو `NestedScrollView` نفسه، وإضافة طفل تاني له مباشرةً
        // بترمي `IllegalStateException` (ScrollView بياخد طفل واحد بس) — يعني الشاشة كانت
        // بتقع أول ما يكون للمستخدم مناسبة شخصية. الإضافة بقت على الـLinearLayout جوه.
        val root = b.root as? android.view.ViewGroup ?: return
        val host = (root.getChildAt(0) as? android.view.ViewGroup) ?: root
        (root.findViewWithTag<android.view.View>("occ_box"))?.let { root.removeView(it) }
        val box = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            tag = "occ_box"
            setPadding(0, (16 * resources.displayMetrics.density).toInt(), 0, 0)
        }
        box.addView(android.widget.TextView(ctx).apply {
            text = "مناسباتي"
            textSize = 18f
            setTextColor(resources.getColor(R.color.ink, null))
        })
        val mine = com.daftari.app.data.Occasions.list(ctx)
        if (mine.isEmpty()) {
            box.addView(android.widget.TextView(ctx).apply {
                text = "مفيش مناسبات شخصية. ضيف ميلاد أو ذكرى بتاريخها الهجري وبتتكرر كل سنة."
                textSize = 13f
                setTextColor(resources.getColor(R.color.ink, null))
            })
        }
        for (o in mine) {
            val next = com.daftari.app.data.Occasions.nextDate(o)
            val row = android.widget.LinearLayout(ctx).apply { orientation = android.widget.LinearLayout.HORIZONTAL }
            row.addView(android.widget.TextView(ctx).apply {
                text = o.name + " · " + U.digits(o.hDay.toString(), ar) + "/" + U.digits(o.hMonth.toString(), ar) +
                    " هـ" + (next?.let { " — " + U.gregorian(it, ar) } ?: " — مش متكررة")
                textSize = 14f
                setTextColor(resources.getColor(R.color.ink, null))
                layoutParams = android.widget.LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(android.widget.TextView(ctx).apply {
                text = "امسح"
                textSize = 13f
                setTextColor(resources.getColor(R.color.accent, null))
                isClickable = true
                setPadding((12 * resources.displayMetrics.density).toInt(), 0, 0, 0)
                setOnClickListener {
                    com.daftari.app.data.Occasions.remove(ctx, o.id)
                    renderMine()
                }
            })
            box.addView(row)
        }
        box.addView(android.widget.TextView(ctx).apply {
            text = "أضف مناسبة"
            textSize = 15f
            setTextColor(resources.getColor(R.color.accent, null))
            isClickable = true
            setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
            setOnClickListener { addDialog() }
        })
        host.addView(box)
    }

    private fun addDialog() {
        val ctx = requireContext()
        val d = resources.displayMetrics.density
        val col = android.widget.LinearLayout(ctx).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding((16 * d).toInt(), (8 * d).toInt(), (16 * d).toInt(), 0) }
        fun field(hint: String, numeric: Boolean) = android.widget.EditText(ctx).apply {
            this.hint = hint
            inputType = if (numeric) android.text.InputType.TYPE_CLASS_NUMBER else android.text.InputType.TYPE_CLASS_TEXT
        }
        val name = field("اسم المناسبة", false)
        val day = field("اليوم الهجري (" + com.daftari.app.U.digits("1") + "–" + com.daftari.app.U.digits("30") + ")", true)
        val month = field("الشهر الهجري (" + com.daftari.app.U.digits("1") + "–" + com.daftari.app.U.digits("12") + ")", true)
        col.addView(name); col.addView(day); col.addView(month)
        com.daftari.app.ui.design.Dlg.build(ctx)
            .setTitle("مناسبة جديدة")
            .setView(col)
            .setPositiveButton("أضف") { _, _ ->
                val ok = com.daftari.app.data.Occasions.add(
                    ctx, name.text.toString(),
                    day.text.toString().toIntOrNull() ?: 0,
                    month.text.toString().toIntOrNull() ?: 0
                )
                if (ok == null) android.widget.Toast.makeText(ctx, "اكتب الاسم، ويوم 1–30 وشهر 1–12", android.widget.Toast.LENGTH_LONG).show()
                renderMine()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }
    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
