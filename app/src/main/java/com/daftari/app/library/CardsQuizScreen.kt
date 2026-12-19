package com.daftari.app.library

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.tools.CardsScreen
import com.daftari.app.ui.design.Ui
import com.daftari.app.ui.design.Depth
import com.daftari.app.ui.design.DesignTokens

/**
 * اختبار عشوائي من بطاقات المتون (KNOW-76).
 *
 * بياخد بطاقات `CardsScreen` الموجودة نفسها (مصدر واحد، مش قائمة تانية)، ويختار منها
 * عشوائيًا بلا تكرار. **الحكم الآلي واحد بس: مطابقة تامة بعد التطبيع.** أي اختلاف بيرجع
 * «راجع بنفسك» مع عرض الجواب — إحنا مش بنصحّح نص شرعي آليًا.
 */
class CardsQuizScreen : Fragment() {

    private lateinit var col: LinearLayout
    private var session: List<CardsQuiz.Item> = emptyList()
    private var at = 0
    private var matched = 0
    private var reviewed = 0
    private var checked = false

    companion object {
        /** خطّاف للاختبار: مصدر بطاقات بديل. */
        @JvmStatic
        var cardsOverride: ((Context) -> List<CardsQuiz.QuizCard>)? = null
        const val COUNT = CardsQuiz.DEFAULT_COUNT
    }

    private fun cards(ctx: Context): List<CardsQuiz.QuizCard> =
        try {
            cardsOverride?.invoke(ctx) ?: cardsForQuiz(CardsScreen().load(ctx))
        } catch (e: Throwable) { CrashGuard.log(e); emptyList() }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        col = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(24))
        }
        draw()
        return ScrollView(requireContext()).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt())
            // صفحة الشاشة = لون النافذة نفسه (`themes.xml: windowBackground=@color/c_bg`)،
            // مكتوب هنا صريحًا عشان طبقة ضوء الصفحة تحتاج خلفية تقعد عليها. نفس البكسل.
            setBackgroundColor(DesignTokens.BG)
            // ضوء الصفحة والفينييت (١٨ ديسمبر ٢٠٢٦): طبقة على الجذر تحت كل العناصر.
            Depth.pageLight(this)
            addView(col)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun start(ctx: Context) {
        session = CardsQuiz.pick(cards(ctx), COUNT)
        at = 0; matched = 0; reviewed = 0; checked = false
        draw()
    }

    private fun draw() {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        col.removeAllViews()
        col.addView(Ui.title(ctx, "اختبار من البطاقات"))
        col.addView(Ui.muted(ctx, "الأسئلة من بطاقات المتون الموجودة في التطبيق، عشوائية وبلا تكرار. الحكم الآلي على المطابقة التامة بس — غير كده بتقارن بنفسك."))

        if (session.isEmpty()) {
            val pool = cards(ctx)
            if (pool.isEmpty()) {
                col.addView(Ui.muted(ctx, "مفيش بطاقات متاحة للاختبار دلوقتي."))
                return
            }
            col.addView(Ui.button(ctx, "ابدأ اختبار (${U.digits("${minOf(COUNT, pool.size)}", prefs.arabicDigits)})") { start(ctx) })
            return
        }

        if (at >= session.size) { result(ctx); return }

        val item = session[at]
        col.addView(Ui.muted(ctx, "سؤال " + U.digits("${at + 1}", prefs.arabicDigits) + " من " + U.digits("${session.size}", prefs.arabicDigits)))
        val q = Ui.card(ctx)
        q.addView(Ui.body(ctx, item.asked, 16f))
        col.addView(q)

        if (!checked) {
            val input = EditText(ctx).apply { hint = "اكتب جوابك، أو سيب فاضي وقارن بنفسك" }
            col.addView(input)
            col.addView(Ui.button(ctx, "تحقق") {
                val v = CardsQuiz.grade(input.text.toString(), item.answer)
                if (v == CardsQuiz.Verdict.MATCH) matched++ else reviewed++
                checked = true
                draw()
            })
            col.addView(Ui.buttonSecondary(ctx, "شوف الجواب") { reviewed++; checked = true; draw() })
            return
        }

        val a = Ui.card(ctx)
        a.addView(Ui.muted(ctx, "الجواب"))
        a.addView(Ui.body(ctx, item.answer, 15f))
        col.addView(a)
        col.addView(Ui.button(ctx, if (at + 1 >= session.size) "النتيجة" else "السؤال اللي بعده") {
            at++; checked = false; draw()
        })
    }

    private fun result(ctx: Context) {
        val prefs = Prefs(ctx)
        val card = Ui.card(ctx)
        card.addView(Ui.heading(ctx, "خلصت"))
        card.addView(Ui.body(ctx, "مطابق: " + U.digits("$matched", prefs.arabicDigits) + " · محتاج مراجعة: " + U.digits("$reviewed", prefs.arabicDigits), 15f))
        col.addView(card)
        col.addView(Ui.button(ctx, "اختبار جديد") { start(ctx) })
    }
}
