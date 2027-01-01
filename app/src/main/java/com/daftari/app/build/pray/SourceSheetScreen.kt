package com.daftari.app.build.pray

import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ورقة مصدر النص — الدائرة اللي بتفتح «من أين جاء النص، وكيف اتحقق».
 *
 * **من المواصفة** (قرار المالك، ١٠ ديسمبر ٢٠٢٦): نص الكتاب والفتوى بيفضل زي ما هو، **بلا
 * لينكات ولا أسطر مصدر جواه**، وبدالها **دايرة صغيرة فيها «؟»** تفتح مصدره وكيف اتحقق.
 *
 * **القاعدة اللي بتحمي الشاشة:** الدايرة ما بتظهرش إلا على نص عنده `source` أو `grade`
 * فعلًا. النص اللي مصدره فاضي ما بيتحطلوش دايرة، لأن «مصدر: غير معروف» أسوأ من مفيش مصدر.
 *
 * **مفيش اختراع:** الشاشة بتعرض الحقول اللي جاية مع النص نفسه، ولو حقل فاضي بتقول إنه فاضي،
 * ما بتملاهوش.
 */
class SourceSheetScreen : Fragment() {

    private lateinit var col: LinearLayout

    private fun arg(k: String): String = arguments?.getString(k).orEmpty()

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()

        val title = arg(K_TITLE)
        val source = arg(K_SOURCE)
        val grade = arg(K_GRADE)
        // ١ يناير ٢٠٢٧ — `kind` من البيانات: «fiqh» · «athar» · «hadith» · «ayah». الورقة كانت
        // بتطلب «درجة الحديث» من أي نص، والنقل الفقهي مالهاش درجة حديث أصلًا — فكانت بتعلّم
        // النص ناقص وهو سليم. النوع بيغيّر سطر واحد بس، ومفيش حقل جديد في البيانات.
        val kind = arg(K_KIND)
        val verified = arguments?.getBoolean(K_VERIFIED, false) ?: false
        val tags = arguments?.getStringArrayList(K_TAGS).orEmpty()

        val head = B4.card(c, col, goldBorder = true)
        B4.cardHead(c, head, "مصدر النص", "من أين جاء، وكيف اتحقق", "؟")
        if (title.isNotBlank()) head.addView(B4.text(c, title, 14f, B4.ink(c), bold = true))

        val s1 = B4.card(c, col)
        B4.cardHead(c, s1, "المصدر", "الكتاب والباب والرقم", "▤")
        if (source.isNotBlank()) {
            s1.addView(B4.text(c, source, 13.5f, B4.ink(c)).apply { setLineSpacing(0f, 1.5f) })
        } else {
            s1.addView(B4.text(c, "الحقل فاضي: النص ده مش متسجّل له مصدر.", 12.5f, B4.bad(c), bold = true))
        }
        if (grade.isNotBlank()) {
            s1.addView(B4.text(c, "الدرجة: " + grade, 12.5f, B4.ink(c)).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
        }
        if (kind == "fiqh") {
            s1.addView(B4.text(c, "نقل فقهي — مش حديث: مفيش درجة حديث على النقل، والمصدر هو الكتاب والباب والرقم.", 11.5f, B4.muted(c)).apply {
                setPadding(0, B4.dp(c, 6), 0, 0)
            })
        }

        val s2 = B4.card(c, col)
        B4.cardHead(c, s2, "الاعتماد", "بيظهر في الشاشات ولا لأ", "◎")
        if (verified) {
            s2.addView(B4.text(c, "النص معتمد.", 13.5f, B4.ok(c), bold = true))
            s2.addView(B4.text(c, "الشاشات بتعرض النصوص المعتمدة اللي مصدرها مش فاضي بس.", 11.5f, B4.muted(c)).apply {
                setPadding(0, B4.dp(c, 4), 0, 0)
            })
        } else {
            s2.addView(B4.text(c, "النص غير معتمد.", 13.5f, B4.bad(c), bold = true))
            s2.addView(B4.text(c, "الحارس بيرمي أي مدخل غير معتمد قبل العرض، فالنص ده ما بيوصلش للشاشات أصلًا.", 11.5f, B4.muted(c)).apply {
                setPadding(0, B4.dp(c, 4), 0, 0)
            })
        }

        if (tags.isNotEmpty()) {
            val s3 = B4.card(c, col)
            B4.cardHead(c, s3, "التصنيفات", "من بيانات النص", "◈")
            val row = B4.hrow(c)
            for (t in tags.take(8)) row.addView(B4.pill(c, t, false))
            s3.addView(row)
        }

        val s4 = B4.card(c, col)
        B4.cardHead(c, s4, "إيه اللي مش متحقق", "بصراحة", "⚑")
        val missing = ArrayList<String>()
        if (source.isBlank()) missing.add("المصدر (كتاب/باب/رقم)")
        // النقل الفقهي والأثر مالهمش درجة حديث — طلبها منهم بيعلّم نص سليم إنه ناقص.
        if (grade.isBlank() && kind != "fiqh" && kind != "athar") missing.add("درجة الحديث")
        if (!verified) missing.add("الاعتماد")
        if (missing.isEmpty()) {
            s4.addView(B4.text(c, "المصدر والدرجة والاعتماد موجودين.", 12.5f, B4.ok(c), bold = true))
        } else {
            s4.addView(B4.text(c, "ناقص: " + missing.joinToString(" · "), 12.5f, B4.bad(c), bold = true))
            s4.addView(B4.text(c, "الشاشة ما بتملاش الناقص من عندها. الحقل الفاضي بيفضل فاضي لحد ما مصدره يوصل.", 11.5f, B4.muted(c)).apply {
                setPadding(0, B4.dp(c, 4), 0, 0)
            })
        }

        val s5 = B4.card(c, col)
        s5.addView(B4.text(c, "المصادر العامة للتطبيق كلها في «عن النصوص».", 11.5f, B4.muted(c)))
        val btn = B4.button(c, "افتح «عن النصوص»", false) {
            val act = activity ?: return@button
            val f = try { com.daftari.app.ui.doors.Routes.open("TextsScreen") } catch (e: Throwable) { null }
            if (f != null) {
                try {
                    parentFragmentManager.beginTransaction().replace(com.daftari.app.R.id.container, f)
                        .addToBackStack("texts").commitAllowingStateLoss()
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }
        }
        s5.addView(btn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        B4.footer(c, col, "ورقة مصدر · بتعرض اللي في البيانات، مش أكتر")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مصدر النص", "من أين جاء، وكيف اتحقق")
        col = c0
        reload()
        return sv
    }

    companion object {
        const val K_TITLE = "t"
        const val K_SOURCE = "src"
        const val K_GRADE = "grade"
        const val K_KIND = "kind"
        const val K_VERIFIED = "ver"
        const val K_TAGS = "tags"

        /** هل النص ده يستاهل دايرة مصدر؟ **لأ** لو مصدره ودرجته فاضيين. */
        fun hasSource(source: String, grade: String): Boolean =
            source.isNotBlank() || grade.isNotBlank()

        fun of(e: ContentEntry): SourceSheetScreen = SourceSheetScreen().apply {
            arguments = Bundle().apply {
                putString(K_TITLE, e.title)
                putString(K_SOURCE, e.source)
                putString(K_GRADE, e.grade)
                putString(K_KIND, e.kind)
                putBoolean(K_VERIFIED, e.verified)
                putStringArrayList(K_TAGS, ArrayList(e.tags))
            }
        }

        /** الدايرة نفسها: «؟» صغيرة، بتفتح الورقة. */
        fun dot(c: Context, e: ContentEntry, onClick: () -> Unit): TextView =
            B4.text(c, "؟", 13f, B4.accentInk(c), bold = true).apply {
                gravity = Gravity.CENTER
                background = B4.rounded(c, B4.navy(c), 11, B4.accentInk(c), 1)
                isClickable = true
                setOnClickListener { onClick() }
            }
    }
}
