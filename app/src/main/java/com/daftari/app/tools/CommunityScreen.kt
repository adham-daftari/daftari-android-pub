package com.daftari.app.tools

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.content.Intent
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Ui
import org.json.JSONObject

/**
 * وحدة «المجتمع» — مشاركة على واتساب فقط، بلا سيرفر وبلا حساب.
 * اللي بيتبعت نصّك أنت. مفيش أي نص شرعي مكتوب من عندنا هنا.
 */
class CommunityScreen : ToolScreen() {
    override val screenTitle = "المجتمع"
    private val key = "community_notes"
    private var listBox: LinearLayout? = null

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        val prefs = Prefs(ctx)
        col.addView(Ui.muted(ctx, "المشاركة هنا نص عبر واتساب: تكتب الذكر أو الدعاء الذي تريده، ويرسله التطبيق نصًا. لا خادم ولا مجموعة داخل التطبيق، ولا يقرأ ما تكتبه غير من ترسله إليه."))

        val write = Ui.card(ctx)
        write.addView(Ui.heading(ctx, "اكتب شيئًا وأرسله"))
        val input = EditText(ctx).apply {
            hint = "ذكر أو دعاء أو خاطرة"
            textSize = 15f
            setPadding(T.dp(ctx, 12), T.dp(ctx, 10), T.dp(ctx, 12), T.dp(ctx, 10))
        }
        write.addView(input)
        write.addView(Ui.buttonSecondary(ctx, "احفظه عندي") {
            val t = input.text.toString().trim()
            if (t.isEmpty()) { T.toast(ctx, "اكتب شيئًا أولًا."); return@buttonSecondary }
            T.Store(ctx, key).add(JSONObject().put("text", t).put("date", T.today()))
            input.setText("")
            T.toast(ctx, "اتحفظ على جهازك.")
            listBox?.let { fillList(ctx, it) }
        })
        write.addView(Ui.buttonSecondary(ctx, "شارك على واتساب") {
            val t = input.text.toString().trim()
            if (t.isEmpty()) { T.toast(ctx, "اكتب شيئًا أولًا."); return@buttonSecondary }
            share(ctx, t)
        })
        col.addView(write)

        val saved = Ui.card(ctx)
        saved.addView(Ui.heading(ctx, "المحفوظ عندي"))
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        saved.addView(box)
        listBox = box
        fillList(ctx, box)
        col.addView(saved)
    }

    private fun fillList(ctx: Context, box: LinearLayout) {
        box.removeAllViews()
        val items = T.Store(ctx, key).list()
        if (items.isEmpty()) box.addView(Ui.muted(ctx, "لا شيء محفوظ بعد."))
        ((box.parent as? LinearLayout)?.getChildAt(0) as? android.widget.TextView)?.setTextColor(
            if (items.isEmpty()) ctx.getColor(com.daftari.app.R.color.heading)
            else ctx.getColor(com.daftari.app.R.color.scoped_ink_on_surface)
        )
        for (o in items.reversed().take(30)) {
            val t = o.optString("text")
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(0, T.dp(ctx, 8), 0, T.dp(ctx, 8)) }
            row.addView(Ui.body(ctx, t, 15f).apply { setTextColor(ctx.getColor(com.daftari.app.R.color.scoped_ink_on_surface)) })
            // **`Ui.buttonSecondary` بتحط `LayoutParams(-1, -2)` — عرض الصف كله.**
            // ففي `LinearLayout.HORIZONTAL` الزر الأول بياخد العرض كله والتاني بيتزح **بره الكارت**.
            // يعني «احذف» **مش موجود على الشاشة خالص** — المستخدم يقدر يحفظ ومش يقدر يحذف،
            // ويستنتج إن التطبيق مالوش حذف. الحل: وزن متساوي للاتنين.
            val actions = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            fun half(v: android.view.View) = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = T.dp(ctx, 4); marginEnd = T.dp(ctx, 4) }
            actions.addView(ScopedPalette.savedAction(Ui.buttonSecondary(ctx, "شارك") { share(ctx, t) }), half(actions))
            actions.addView(ScopedPalette.savedAction(Ui.buttonSecondary(ctx, "احذف") {
                T.Store(ctx, key).remove(o.optString("id"))
                fillList(ctx, box)
            }), half(actions))
            row.addView(actions)
            box.addView(row)
            box.addView(Ui.divider(ctx))
        }
    }

    private fun share(ctx: Context, text: String) {
        try {
            val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            startActivity(Intent.createChooser(i, "شارك على واتساب"))
        } catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, "تعذّر فتح المشاركة.") }
    }
}
