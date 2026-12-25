package com.daftari.app.library

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.StateView
import com.daftari.app.ui.design.Ui
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** بحث واحد في المصحف والكتب والأذكار. النتائج تربط بـsrc_key، والعدّ قاطع عند 100. */
class SearchAllScreen : Fragment() {

    private lateinit var col: LinearLayout
    private lateinit var input: EditText
    private lateinit var results: LinearLayout

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(24))
        }
        col.addView(Ui.title(ctx, "البحث"))
        input = EditText(ctx).apply {
            hint = "اكتب كلمة أو جزءًا من آية أو حديث"
            textSize = 16f
            setSingleLine(true)
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        col.addView(input)
        col.addView(Ui.button(ctx, "ابحث") { run() })
        results = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        col.addView(results)
        // حالة الفراغ الأولى: قبل كده الشاشة كانت بتفتح عنوان وحقل وزرار وفراغ.
        // النص من نفس صيغة التلميح اللي فوق — مفيش وعد بحاجة مش موجودة.
        results.addView(Ui.muted(ctx, "اكتب كلمة أو جزءًا من آية أو حديث، وحرفين على الأقل، وبعدها اضغط «ابحث»."))
        // ٢٥ ديسمبر ٢٠٢٦ — **قياس البحث من غير كتابة على الشاشة.**
        // `adb shell input text` مش بيكتب عربي، فقياس «الصلاة = الصلاه» على الجهاز كان
        // مستحيل من غير طريقة تمرير الاستعلام. `q` بييجي من `--es search_q` في MainActivity
        // (DEBUG بس، زي `screen_debug`). من غير `q` الشاشة زي ما هي بالظبط.
        val preset = arguments?.getString("q")?.trim().orEmpty()
        if (preset.length >= 2) {
            input.setText(preset)
            input.setSelection(input.text?.length ?: 0)
            run()
        }
        return ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); addView(col) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun run() {
        val ctx = requireContext()
        val prefs = Prefs(ctx)
        val q = input.text?.toString()?.trim().orEmpty()
        results.removeAllViews()
        if (q.length < 2) { results.addView(Ui.muted(ctx, "اكتب حرفين على الأقل.")); return }
        results.addView(Ui.muted(ctx, "جارٍ البحث…"))
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) { SearchAll.search(ctx, q) }
            if (!isAdded) return@launch
            results.removeAllViews()
            // الفهرس مش متاح ≠ مفيش نتائج. الأول سبب صريح وزرار إعادة،
            // والتاني بس هو اللي يتقال فيه «لا توجد نتائج».
            if (res is SearchAll.Result.Failed) {
                StateView.show(
                    ctx, results, StateView.Kind.ERROR,
                    title = "البحث مش جاهز",
                    body = res.reason,
                    action = "حاول تاني" to { run() }
                )
                return@launch
            }
            val ok = res as SearchAll.Result.Ok
            val hits = ok.hits
            val more = ok.more
            results.addView(Ui.muted(ctx, if (more) "أكثر من 100 نتيجة — ضيّق البحث" else "النتائج: " + U.digits("${hits.size}")))
            if (SearchAll.reportsNoResults(ok)) { results.addView(Ui.muted(ctx, "لا توجد نتائج.")); return@launch }
            for (h in hits) {
                val card = Ui.card(ctx)
                // الهيد من المفتاح الطبيعي: كتاب الكتاب البابي والرقم. المفتاح الخام مكان بيظهرش.
                val head = SearchAll.headLine(h) { U.digits(it) }
                card.addView(Ui.muted(ctx, head))
                card.addView(TextView(ctx).apply {
                    text = h.text.take(400) + if (h.text.length > 400) "…" else ""
                    textSize = 14f
                    setLineSpacing(0f, 1.4f)
                    gravity = Gravity.RIGHT
                    setTextColor(resources.getColor(R.color.ink, null))
                })
                results.addView(card)
            }
        }
    }
}
