package com.daftari.app.ui.misc

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.databinding.FragmentZakatBinding
import com.daftari.app.zakat.Zakat
import com.daftari.app.zakat.ZakatReview
import java.util.Locale
import com.daftari.app.ui.design.Depth

/**
 * حاسبة الزكاة (١٦ ديسمبر ٢٠٢٦).
 *
 * قبل كده: `amt * 0.025` على أي مبلغ — يعني بتقول لواحد مالكش نصاب إن عليه زكاة.
 * دلوقتي: المحرك [Zakat] بيشترط النصاب **والحول** ويخصم الديون، والتقريب لأسفل.
 * التطبيق ميسعّرش: المستخدم بيدخل قيمة النصاب بنفسه (أو سعر جرام الفضة × ٥٩٥).
 * الحالات اللي التطبيق مايفتيش فيها — نصوصها من [ZakatReview] حرفيًا من مدقق المحتوى.
 */
class ZakatFragment : Fragment() {
    private var _b: FragmentZakatBinding? = null
    private val b get() = _b!!
    private var etDebts: EditText? = null
    private var etNisab: EditText? = null
    private var cbHawl: CheckBox? = null

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentZakatBinding.inflate(i, c, false); return b.root
    }

    private fun field(hint: String): EditText = EditText(requireContext()).apply {
        this.hint = hint
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        textSize = 15f
        setPadding(28, 18, 28, 18)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 18 }
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        // طبقة العمق (١٧ ديسمبر ٢٠٢٦): إطار محفور حوالين الشاشة + كروت بتدرّج وحدّ ذهبي.
        Depth.attachFrame(v)
        Depth.deepenCards(v)
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        val col = b.etZakatAmount.parent as? LinearLayout ?: return
        val at = col.indexOfChild(b.btnZakatCalc).coerceAtLeast(0)

        val debts = field("الديون اللي عليك (بالجنيه) — بتتخصم")
        val nisab = field("قيمة النصاب (بالجنيه) — أو سعر جرام الفضة × 595")
        val hawl = CheckBox(ctx).apply {
            text = "مرّ الحول الهجري على بلوغ النصاب"
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 }
        }
        col.addView(debts, at); col.addView(nisab, at + 1); col.addView(hawl, at + 2)
        etDebts = debts; etNisab = nisab; cbHawl = hawl

        // الحالات الستة اللي التطبيق مايفتيش فيها — نص مدقق المحتوى بالحرف.
        val review = TextView(ctx).apply {
            textSize = 12.5f
            setPadding(0, 24, 0, 0)
            text = listOf(
                ZakatReview.CROPS, ZakatReview.LIVESTOCK, ZakatReview.MIXED,
                ZakatReview.SHARES, ZakatReview.FITR, ZakatReview.DISPUTE
            ).joinToString("\n\n")
        }
        col.addView(review)

        // ٣١ ديسمبر ٢٠٢٦ — **صف المصدر إلزامي** (قاعدة الوالد: أي شاشة بتحسب حكم شرعي
        // تقول بمصدره). المقدار ربع العُشر، والنصاب ٥٩٥ جم فضة / ٨٥ جم ذهب — والرقمين
        // مكتوبين بمصدرهم مش سايبين في الشاشة. بيظهر مع أول حساب.
        val source = TextView(ctx).apply {
            textSize = 11.5f
            setPadding(0, 18, 0, 0)
            visibility = View.GONE
        }
        col.addView(source, col.indexOfChild(b.btnZakatCalc) + 4)

        b.btnZakatCalc.setOnClickListener {
            val wealth = b.etZakatAmount.text.toString().toDoubleOrNull() ?: 0.0
            val d = debts.text.toString().toDoubleOrNull() ?: 0.0
            val n = nisab.text.toString().toDoubleOrNull() ?: 0.0
            val r = Zakat.compute(wealth, d, n, hawl.isChecked)
            // ٣١ ديسمبر ٢٠٢٦ — **المبلغ يظهر دايمًا لما يكون في مال** — «مفيش زكاة» لوحدها
            // كانت بتسيب المستخدم من غير رقم. الشرط بيتكتب جنب الرقم مش مكانه.
            val preview = String.format(Locale.ROOT, "%.2f", (wealth - d).coerceAtLeast(0.0) * 0.025)
            b.tvZakatResult.text = when (r.status) {
                Zakat.Status.DUE -> "الزكاة المستحقة (2.5%): " + U.digits(
                    String.format(Locale.ROOT, "%.2f", r.due)) + " جنيه"
                Zakat.Status.BELOW_NISAB -> "المال بعد الديون أقل من النصاب — مفيش زكاة · لو بلغ النصاب: " +
                    U.digits(preview) + " جنيه (2.5%)"
                Zakat.Status.NO_HAWL -> "بلغ النصاب، والحول لسه ما مرّش — مفيش زكاة دلوقتي · لو مرّ الحول: " +
                    U.digits(preview) + " جنيه (2.5%)"
                Zakat.Status.NO_WEALTH -> "مفيش مال صافي بعد الديون — مفيش زكاة"
            }
            source.text = "المصدر: المقدار ربع العُشر 2.5% (إجماع الفقهاء) · النصاب 595 جم فضة أو 85 جم ذهب · " +
                "والنصاب اللي حسبت عليه: " + U.digits(String.format(Locale.ROOT, "%.0f", n)) + " جنيه"
            source.visibility = View.VISIBLE
        }
    }

    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
