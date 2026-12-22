package com.daftari.app.tasmee

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.ui.design.Ui

/**
 * ٢٢ ديسمبر ٢٠٢٦ — **الشاشة بقت صادقة، والوعد الكذاب اتشال.**
 *
 * الشاشة القديمة كانت بتقول «سمّع من المصحف، والتطبيق يسمعك ويعلّم الكلمات اللي فيها شك»،
 * وبتفتح `TilawaEngine` وهو **WebView** بيطلب `https://tilawa.local/page.html`
 * من `assets/tilawa/…`. والمجلد ده **مش موجود في أي ريبو** (لا التطبيق ولا المحتوى)،
 * ومفيش سكربت بناء بيولّده — يعني الصفحة ٤٠٤ والموتور بيحمّل صفحة فاضية.
 * يعني الشاشة كانت بتوعد بحاجة مستحيلة، والمستخدم كان هيقعد يتكلّم ومفيش حاجة بتحصل.
 *
 * وقرار صاحب المشروع (٢٢ ديسمبر ٤:١٨م):
 *  · v27 (المحاذاة) **مؤجّل بعد ٢٧**.
 *  · «شاشة التلاوة في ٢٧ لازم تقول بصراحة إن الموتور لسه مش جاهز — وممنوع أي نص أو
 *    واجهة توحي إنها بتسمع أو بتتابع. الـWebView اللي بيحمّل صفحة ٤٠٤ يتشال.»
 *  · «الـWebView مش المسار. الموتور native Kotlin، مش صفحة ويب.»
 *
 * فالشاشة دي **مش بتطلب ميكروفون، ومش بتركّب محرك، ومفيهاش زرار بيدوس على الفاضي**.
 * بتقول الحقيقة وبس. و`TilawaEngine` سايبه في الشجرة لحد ما الموتور الـnative يتكتب،
 * بس مش متركّب على أي شاشة.
 *
 * المسار `TilawaFragment` لسه مسجّل في `Routes.kt` لأن حارس تغطية المسارات
 * (`tools/verify/check_route_coverage.py`) بيمسك المسارات المسجّلة اللي مفيهاش شاشة —
 * والشاشة موجودة، بس صادقة.
 */
class TilawaScreen : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val (sv, col) = Ui.page(ctx)

        col.addView(Ui.title(ctx, "التسميع بالصوت"))
        col.addView(Ui.star(ctx))

        col.addView(Ui.muted(ctx, "الموتور لسه مش جاهز في النسخة دي."))
        col.addView(Ui.body(ctx, "مفيش سماع ولا متابعة دلوقتي. المحرك الصوتي بيتكتب من جديد بالكوتلن، وأول ما يبقى جاهز ومقيس هيتفتح هنا."))
        col.addView(Ui.body(ctx, "المتوقع منه لما يجهز: يحدّد موضع التلاوة (سورة:آية) وحالة القفل، من غير أي حكم على التجويد ولا رقم دقة يتعرض."))

        return sv
    }
}
