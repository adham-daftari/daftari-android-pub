package com.daftari.app.tools

import android.content.Context
import android.widget.LinearLayout
import com.daftari.app.U
import com.daftari.app.ui.design.Ui
import org.json.JSONObject
import java.time.LocalDate

/**
 * ٢٨ ديسمبر ٢٠٢٦ — **الشاشة اتفصلت من `Screens1.kt`.** كانت متقفولة في ملف واحد مع
 * خمس شاشات عادية (`InheritScreen` · `LedgerScreen` · `QadaScreen` · `CardsScreen` ·
 * `QuizScreen`)، وده كان بيخلّي شاشتين من مجموعتين مختلفتين يعدّلوا نفس الملف في التوزيع
 * على أربع كتّاب. الصيام شاشة أسترلاب ليها تصميمها، فبتتعدّل لوحدها.
 */
class FastScreen : ToolScreen() {
    // ٢٨ ديسمبر ٢٠٢٦ — شاشة أسترلاب بتصميمها، مستثناة من قالب MoslayUi.
    override val moslayShell: Boolean = false
    override val screenTitle = "صيام التطوع والأيام الفاضلة"
    override fun render(ctx: Context, col: LinearLayout) {
        val ar = false
        val today = LocalDate.now()
        col.addView(Ui.muted(ctx, "تواريخ الأيام المعروفة محسوبة بالتقويم الهجري (أم القرى)، وقد يختلف يوم الرؤية الفعلي بيوم. لا نكتب فضائل من عندنا. ما لا يُصام (العيدان وأيام التشريق) نشير إليه بلا اقتراح."))
        val c = Ui.card(ctx, true); c.addView(Ui.heading(ctx, "الأيام الفاضلة القادمة"))
        for ((name, f) in listOf<Pair<String, (Pair<Int, Int>) -> Boolean>>(
            "بداية رمضان" to { h -> h.first == 8 && h.second == 1 }, "أول عشر ذي الحجة" to { h -> h.first == 11 && h.second == 1 },
            "يوم عرفة" to { h -> h.first == 11 && h.second == 9 }, "يوم عاشوراء" to { h -> h.first == 0 && h.second == 10 },
            // ٢٠ ديسمبر ٢٠٢٦ — ١٣ ذي الحجة من أيام التشريق (صيامها محرّم)، فمش «أول الأيام البيض».
            "أول الأيام البيض (13)" to { h -> com.daftari.app.prayer.FastDays.isWhiteDay(h.first, 13) })) {
            var d = today; var n = 0
            while (n < 400 && !f(Hijri.fields(d))) { d = d.plusDays(1); n++ }
            if (n < 400) c.addView(Ui.body(ctx, name + ": " + (if (n == 0) "اليوم" else if (n == 1) "غدًا" else "بعد $n يومًا") + "  (" + U.gregorian(d, ar) + ")", 14f))
        }
        col.addView(c)
        val log = T.Store(ctx, "fastlog")
        val done = com.daftari.app.data.FastLog.days(ctx)
        col.addView(Ui.card(ctx).also { s -> s.addView(Ui.heading(ctx, "سجلي")); s.addView(Ui.body(ctx, "أيام سجّلتُ صيامها: " + done.size + "   •   آخر 30 يومًا: " + done.count { runCatching { LocalDate.parse(it).isAfter(today.minusDays(31)) }.getOrDefault(false) }, 14f)) })
        col.addView(Ui.heading(ctx, "الأيام القادمة (اضغط على اليوم لتسجيل صيامه)"))
        for (i in 0 until 45) {
            val d = today.plusDays(i.toLong()); val day = FastPlan.labels(d, Hijri.fields(d))
            if (day.labels.isEmpty() && !day.banned) continue
            val iso = d.toString(); val on = iso in done
            val sub = if (day.banned) "لا يُصام هذا اليوم" else day.labels.joinToString("، ") + (if (on) "  ✓ سجّلتُ صيامه" else "")
            col.addView(lineRow(ctx, U.gregorian(d, ar) + "  •  " + U.hijri(d, ar), sub, if (day.banned) null else {
                { if (on) log.save(log.list().filter { it.optString("d") != iso }) else { log.add(JSONObject().put("d", iso)); T.logAction(ctx, "fast") }; draw() } }))
        }
    }
}
