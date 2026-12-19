package com.daftari.app.tools

import android.content.Context
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.AppDb
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Ui
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

/**
 * وحدة «ورد المحاسبة» — محاسبة النفس: مراجعة يومية لما سجّلته أنت.
 * الشاشة بتسجّل وبتعرض بس، ومفيش أي نص شرعي أو حكم مكتوب من عند المساعد.
 * الأرقام اللي ليها مصدر في التطبيق (الصلوات، الورد، التسبيح، البطاقات، الصدقات) بتتقري من سجلك،
 * والباقي بتعلّمه بنفسك.
 */
class MuhasabaScreen : ToolScreen() {
    override val screenTitle = "المراجعة اليومية"
    private val key = "muhasaba"

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        val prefs = Prefs(ctx)
        val today = LocalDate.now()
        val st = T.Store(ctx, key)
        val rec = st.list().firstOrNull { it.optString("date") == today.toString() }

        col.addView(Ui.muted(ctx, "مراجعة يومية لنفسك: الأرقام تُقرأ من سجلك في التطبيق، والباقي تسجّله بنفسك. لا حكم شرعي هنا — الشاشة تسجّل وتعرض فقط."))

        // ١) بطاقة اليوم: اللي بيتحسب من السجل
        val card = Ui.card(ctx, true)
        card.addView(Ui.heading(ctx, "مراجعة " + U.gregorian(today, prefs.arabicDigits)))
        val auto = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        card.addView(auto)
        col.addView(card)

        // ٢) ملاحظات اليوم (يدوية)
        val notes = Ui.card(ctx)
        notes.addView(Ui.heading(ctx, "بالكلام"))
        val fields = listOf("أفضل ما فعلته اليوم" to "best", "ما أريد تجنّبه" to "avoid", "هدف بكرة" to "goal")
        for ((label, k) in fields) {
            notes.addView(Ui.body(ctx, label, 14f))
            notes.addView(Ui.muted(ctx, rec?.optString(k).takeUnless { it.isNullOrBlank() } ?: "لم يُكتب بعد"))
            notes.addView(Ui.buttonSecondary(ctx, "اكتب/عدّل") {
                form("تعديل", listOf(label)) { v ->
                    val cur = st.list().firstOrNull { it.optString("date") == today.toString() }
                    if (cur == null) st.add(JSONObject().put("date", today.toString()).put(k, v[0]))
                    else st.update(cur.optString("id")) { it.put(k, v[0]) }
                    draw()
                }
            })
            notes.addView(Ui.divider(ctx))
        }
        notes.addView(Ui.button(ctx, "مفكرة الدعاء") { open(com.daftari.app.tools.JournalScreen.make("dua")) })
        notes.addView(Ui.button(ctx, "أهدافي") { open(com.daftari.app.tools.JournalScreen.make("goal")) })
        col.addView(notes)

        // ٣) آخر ١٤ يوم
        val hist = Ui.card(ctx)
        hist.addView(Ui.heading(ctx, "آخر 14 يومًا"))
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        hist.addView(box)
        col.addView(hist)

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val rows = withContext(Dispatchers.IO) {
                    val out = ArrayList<Triple<String, Int, Int>>()
                    for (i in 0 until 14) {
                        val d = today.minusDays(i.toLong()); val s = d.toString()
                        val states = AppDb.get(ctx).dao().prayerStates(s)
                        val done = states.count { it.done }
                        val extra = T.actionCount(ctx, "wird", s) + T.actionCount(ctx, "tasbih", s) + T.actionCount(ctx, "cards", s) + T.actionCount(ctx, "qada", s) + T.actionCount(ctx, "adhkar", s)
                        out.add(Triple(s, done, extra))
                    }
                    out
                }
                if (!isAdded) return@launch
                auto.removeAllViews()
                val r0 = rows.firstOrNull()
                if (r0 != null) {
                    auto.addView(Ui.body(ctx, "صلوات مسجّلة: " + U.digits(r0.second.toString(), prefs.arabicDigits) + " من " + U.digits("${com.daftari.app.prayer.PrayerEngine.FIVE.size}", prefs.arabicDigits), 16f))
                    auto.addView(Ui.body(ctx, "أعمال مسجّلة (ورد، تسبيح، بطاقات، قضاء، أذكار): " + U.digits(r0.third.toString(), prefs.arabicDigits), 15f))
                }
                box.removeAllViews()
                for ((d, p, e) in rows) {
                    val row = TextView(ctx).apply {
                        text = U.gregorian(LocalDate.parse(d), prefs.arabicDigits) + "   —   صلوات " + U.digits(p.toString(), prefs.arabicDigits) + "   •   أعمال " + U.digits(e.toString(), prefs.arabicDigits)
                        textSize = 13.5f; setPadding(0, T.dp(ctx, 6), 0, T.dp(ctx, 6))
                        setTextColor(ctx.resources.getColor(com.daftari.app.R.color.ink, null))
                    }
                    box.addView(row)
                }
            } catch (e: Throwable) { CrashGuard.log(e); if (isAdded) box.addView(Ui.muted(ctx, "تعذّر قراءة سجلك الآن.")) }
        }
    }

    private fun open(f: androidx.fragment.app.Fragment) {
        try {
            parentFragmentManager.beginTransaction().replace(com.daftari.app.R.id.container, f).addToBackStack("unit").commit()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
}
