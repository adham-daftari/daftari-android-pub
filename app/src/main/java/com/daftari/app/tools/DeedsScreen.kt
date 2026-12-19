package com.daftari.app.tools

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.AppDb
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Ui
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * وحدة «الطاعات المنجزة» + «الأجر بالنشر».
 * الجدول من بيانات المستخدم المحفوظة على الجهاز فقط (صلوات، ورد، تسبيح، بطاقات، صدقات، سبحة)،
 * والمشاركة نص على واتساب بلا سيرفر. مفيش أي نص شرعي مكتوب من عندنا في الشاشة دي.
 */
class DeedsScreen : ToolScreen() {
    override val screenTitle = "الطاعات المنجزة"

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        val prefs = Prefs(ctx)
        col.addView(Ui.muted(ctx, "كل هذه الأرقام من تسجيلك أنت على الجهاز. لا تقديرات ولا أرقام من عندنا."))

        // كارت المشاركة: نص بسيط بلا أي اقتباس شرعي
        val share = Ui.card(ctx, true)
        share.addView(Ui.heading(ctx, "الأجر بالنشر"))
        share.addView(Ui.body(ctx, "ادعُ صديقًا ليستعمل التطبيق: المشاركة بتبعت نصًا بسيطًا على واتساب، ومفيش أي سيرفر ولا حساب.", 14f))
        share.addView(Ui.buttonSecondary(ctx, "ادعُ صديقًا") {
            try {
                val txt = "جرّب تطبيق دفتري: مواقيت الصلاة والقرآن والأذكار، كل شيء على جهازك، بلا إعلانات ولا تتبع."
                val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, txt)
                startActivity(Intent.createChooser(i, "شارك على واتساب أو أي تطبيق"))
            } catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, "تعذّر فتح المشاركة.") }
        })
        col.addView(share)

        // الجدول
        val table = Ui.card(ctx)
        table.addView(Ui.heading(ctx, "الطاعات المنجزة"))
        val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, T.dp(ctx, 6), 0, T.dp(ctx, 6)) }
        head.addView(cell(ctx, "", 1f, bold = true))
        for (h in listOf("اليوم", "أمس", "الكل")) head.addView(cell(ctx, h, 0.55f, bold = true, center = true))
        table.addView(head)
        table.addView(Ui.divider(ctx))

        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        table.addView(body)
        col.addView(table)

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val today = LocalDate.now()
                val yest = today.minusDays(1)
                val tS = today.toString(); val yS = yest.toString()
                val states = withContext(Dispatchers.IO) { AppDb.get(ctx).dao().prayerStates(tS) }
                val statesY = withContext(Dispatchers.IO) { AppDb.get(ctx).dao().prayerStates(yS) }
                val allPrayers = withContext(Dispatchers.IO) { AppDb.get(ctx).dao().allDays().size }
                val led = T.Store(ctx, "ledger").list()
                val sadaqaAll = led.count { it.optString("type") == "sadaqa" }
                fun act(k: String, d: String) = T.actionCount(ctx, k, d)
                fun total(k: String, from: LocalDate): Int = (0 until 60).sumOf { act(k, from.minusDays(it.toLong()).toString()) }
                val rows = listOf(
                    Triple("صلوات مسجّلة", states.count { it.done }, statesY.count { it.done }) to allPrayers,
                    Triple("ورد قرآن", act("wird", tS), act("wird", yS)) to total("wird", today),
                    Triple("تسبيح", act("tasbih", tS), act("tasbih", yS)) to total("tasbih", today),
                    Triple("بطاقات حفظ", act("cards", tS), act("cards", yS)) to total("cards", today),
                    Triple("قضاء", act("qada", tS), act("qada", yS)) to total("qada", today),
                    Triple("صدقات مسجّلة", led.count { it.optString("type") == "sadaqa" && it.optString("date") == tS },
                        led.count { it.optString("type") == "sadaqa" && it.optString("date") == yS }) to sadaqaAll
                )
                if (!isAdded) return@launch
                body.removeAllViews()
                for ((t, all) in rows) {
                    val r = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, T.dp(ctx, 7), 0, T.dp(ctx, 7)) }
                    r.addView(cell(ctx, t.first, 1f))
                    r.addView(cell(ctx, U.digits("${t.second}", prefs.arabicDigits), 0.55f, center = true))
                    r.addView(cell(ctx, U.digits("${t.third}", prefs.arabicDigits), 0.55f, center = true))
                    r.addView(cell(ctx, U.digits("$all", prefs.arabicDigits), 0.55f, center = true))
                    body.addView(r)
                    body.addView(Ui.divider(ctx))
                }
                body.addView(Ui.muted(ctx, "«الكل» يجمع آخر 60 يومًا من سجلّك المحلي. سبحة اليوم: " + com.daftari.app.ArCount.count(prefs.sabhaCount.toLong(), "تسبيحة واحدة", "تسبيحتان", "تسبيحات", "تسبيحة") + " في الإجمالي."))
            } catch (e: Throwable) { CrashGuard.log(e); if (isAdded) body.addView(Ui.muted(ctx, "تعذّر قراءة سجلّك الآن.")) }
        }
    }

    private fun cell(ctx: Context, s: String, w: Float, bold: Boolean = false, center: Boolean = false): TextView = TextView(ctx).apply {
        text = s
        textSize = 13.5f
        if (bold) setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD))
        setTextColor(ctx.resources.getColor(if (bold) R.color.ink else R.color.ink, null))
        gravity = if (center) Gravity.CENTER else Gravity.START or Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, -2, w)
    }
}
