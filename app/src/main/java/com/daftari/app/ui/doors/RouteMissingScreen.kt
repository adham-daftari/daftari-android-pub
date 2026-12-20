package com.daftari.app.ui.doors

import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R

/**
 * ٢٠ ديسمبر ٢٠٢٦ — «القسم مش موجود».
 *
 * ليه: مسار أو اسم باب مش معروف كان بيرسم **صفحة فاضية بلا أي رسالة**. المستخدم
 * اللي يوصل هناك (رابط قديم، اسم باب اتغيّر، خطاف فحص باسم غلط) بيشوف شاشة بيضا
 * ويستنتج إن التطبيق باظ. الشاشة دي بتقول اللي حصل وبتدّي طريق رجوع.
 *
 * الحكم من شجرة uiautomator: العنوان نص ظاهر (`text="..."`)، ومفيش اعتماد على
 * لقطة شاشة لوحدها.
 */
class RouteMissingScreen : Fragment() {

    companion object {
        private const val ARG_DETAIL = "detail"
        private const val ARG_BACK_TO = "back_to"

        /** النص اللي بيتقال لما الباب/المسار مش موجود. ثابت عشان الفحص يلاقيه بالحرف. */
        const val TITLE = "مش لاقيين القسم ده"
        const val BACK_LABEL = "رجوع"

        fun make(
            detail: String = "يمكن الاسم اتغيّر أو الرابط قديم. ارجع واختار من الفهرس.",
            backTo: String = "AdhkarFragment",
        ): RouteMissingScreen = RouteMissingScreen().apply {
            arguments = Bundle().apply {
                putString(ARG_DETAIL, detail)
                putString(ARG_BACK_TO, backTo)
            }
        }

        /**
         * نفس الواجهة كـ`View` — عشان الشاشات اللي بتتفتح بمسار (زي باب الأذكار)
         * ترسمها من غير ما تعمل Fragment جوه Fragment.
         */
        fun build(ctx: Context, detail: String, onBack: () -> Unit): View {
            fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
            val col = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(28), dp(24), dp(28), dp(96))
                setBackgroundColor(ctx.resources.getColor(R.color.paper, null))
            }
            col.addView(TextView(ctx).apply {
                text = TITLE
                textSize = 18f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ctx.resources.getColor(R.color.heading, null))
                gravity = Gravity.CENTER
            })
            col.addView(TextView(ctx).apply {
                text = detail
                textSize = 13f
                setLineSpacing(0f, 1.5f)
                setTextColor(ctx.resources.getColor(R.color.muted, null))
                gravity = Gravity.CENTER
                setPadding(0, dp(10), 0, dp(20))
            })
            col.addView(TextView(ctx).apply {
                text = BACK_LABEL
                textSize = 15f
                contentDescription = BACK_LABEL
                setTextColor(ctx.resources.getColor(R.color.gold_text, null))
                gravity = Gravity.CENTER
                isClickable = true
                // ٢٠ ديسمبر ٢٠٢٦: «رجوع» كانت نص عادي بنفس لون العنوان — تبان كلام مش زر.
                // حدود دائرية رفيعة بتخليها تتدّي على إنها زر من غير زخرفة.
                // وبعد ما شُفتها في اللقطة: الحبّة لازم تكون على قد الكلمة في النص،
                // مش شريط بعرض الشاشة (LinearLayout بيمدّد الأبناء لعرضه افتراضيًا).
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { gravity = Gravity.CENTER_HORIZONTAL }
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(22).toFloat()
                    setStroke(dp(1), ctx.resources.getColor(R.color.gold_text, null))
                    setColor(ctx.resources.getColor(R.color.paper, null))
                }
                setPadding(dp(28), dp(12), dp(28), dp(12))
                setOnClickListener {
                    try {
                        onBack()
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }
            })
            // RED-TEST مؤقت: رقم هندي في سطر عرض — لازم حارس الأرقام يمسكه ويفشل البناء.
            col.addView(TextView(ctx).apply {
                text = "اختبار الحارس ١"
            })
            return col
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /** رجوع: لو فيه مسار ورا، ارجع. لو الشاشة دي هي الأولى (اتفتحت بمسار)، افتح الفهرس. */
    private fun back() {
        val fm = parentFragmentManager
        if (fm.backStackEntryCount > 0) { fm.popBackStack(); return }
        val backTo = arguments?.getString(ARG_BACK_TO) ?: "AdhkarFragment"
        val f = Routes.open(backTo)
        if (f != null) {
            fm.beginTransaction().replace(R.id.container, f).commitAllowingStateLoss()
        } else {
            activity?.onBackPressedDispatcher?.onBackPressed()
        }
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val detail = arguments?.getString(ARG_DETAIL)
            ?: "يمكن الاسم اتغيّر أو الرابط قديم. ارجع واختار من الفهرس."
        return build(requireContext(), detail) { back() }
    }
}
