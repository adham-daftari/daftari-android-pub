package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0251 — دليل المساهمة للمراجعين الشرعيين والمترجمين والمصممين، ورخصة الكود.
 *
 * الشاشة بتوصف المسارات الخمسة اللي المستخدم بيقدر يساهم بيها من جوه التطبيق، وشروط
 * كل مسار. **نوع الرخصة قرار المالك** — مكتوب `TODO(تحقق)` ومش مخترع.
 */
class Itm0251 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val s = S.section(c, col, "دليل المساهمة", "خمس مسارات", "▤")
        val roles = listOf(
            "المراجع الشرعي" to "يراجع النص ودرجته ومصدره، ويرفض أي بند بلا مصدر. بيوصل من شاشة «سجل المراجعين».",
            "المترجم" to "يترجم الواجهة والنصوص إلى لغة تانية. ملف الترجمة هو المصدر الوحيد — مفيش ترجمة مكتوبة جوه الكود.",
            "المصمم" to "زخارف هندسية وقوالب بلا صور ذوات أرواح. القواعد الصارمة بتمنع أي كائن حي.",
            "المطوّر" to "شاشات جديدة في `build/<باب>/` + سطر مسار + فحص في `tools/verify` للمحركات النقية.",
            "المستخدم" to "تصحيح خطأ أو الإبلاغ عن عطل — من «التصحيحات» و«سجل الأعطال»."
        )
        roles.forEach { (role, desc) ->
            S.kv(c, s, role, "", bold = true, color = B4.gold(c))
            s.addView(B4.text(c, desc, 12f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, 0, 0, B4.dp(c, 6)) })
            B4.hr(c, s, 0, 0)
        }

        val r = S.section(c, col, "قواعد المراجعة", "لازم قبل أي مساهمة", "◉")
        S.note(c, r, "أي نص ديني لازم ييجي بمصدره (كتاب · باب · رقم) ودرجته. لو المصدر مش متأكد منه، البند يتساب «بلا مصدر» — الفراغ أهون من الاختراع.")
        S.note(c, r, "مفيش محتوى مولّد بالذكاء الاصطناعي جوه التطبيق، ومفيش تحليل صوتي. القواعد دي من صاحب التطبيق ومش قابلة للنقاش.")

        val l = S.section(c, col, "الرخصة", "قرار المالك", "⚖")
        S.kv(c, l, "رخصة الكود", "لسه مش محددة", bold = true, color = B4.bad(c))
        S.kv(c, l, "رخصة المحتوى", "كل مصدر بمصدره وترخيصه في شاشة «تراخيص المصادر»", bold = true)
        S.note(c, l, "مش هكتب «MIT» ولا «GPL» من عندي: نوع الرخصة قرار صاحب التطبيق، وغلطها بيلزمه قانونيًا. لما يتحدد، الشاشة دي هي مكانها.")
        B4.footer(c, col, "المساهمة بتراجع قبل الدمج — مش بتتنشر على طول")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "دليل المساهمة", "ITM-0251 · مراجعة وترجمة وتصميم")
        col = c0; reload(); return sv
    }
}
