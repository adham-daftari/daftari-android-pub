package com.daftari.app.blk2.pray

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/**
 * PRAY-07 — ليالي العشر الوترية وبرنامجها.
 *
 * **التاريخ حقيقي:** بيحسب تاريخ اليوم الهجري بـ`IslamicCalendar` ويطلع الليالي العشر الأخيرة
 * من الشهر وليالي الوتر منها.
 *
 * **البرنامج بتاعك إنت:** قائمة بنود بتكتبها بنفسك، والوحدة بتعدّ إنجازها. مفيش بند ديني مكتوب
 * من عندي، ومفيش عدد ركعات ولا صيغة ذكر — دول محتاجين مصدر.
 */
class P07TenNights : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val sc = B2.screen(ctx, "ليالي العشر الوترية", "الليالي، وبرنامجك إنت")
        val col = sc.col

        // **تقويم واحد في التطبيق.** `IslamicCalendar()` الافتراضي جدولي (arithmetic) وبيطلع
        // يوم قبل أم القرى — يعني الشاشة كانت بتقول ٥ رجب وأم القرى ٦ رجب. و`getActualMaximum`
        // كان بياخد طول الشهر من نفس التقويم الغلط، فمش اليوم اللي بيتزحزح بس: `lastTenStart`
        // وقايمة الليالي كلها كانت بتتحسب على طول شهر ممكن يكون مختلف.
        val today0 = LocalDate.now()
        val (_, hMonth, hDay) = com.daftari.app.U.hijriFields(today0)
        // طول الشهر من نفس المصدر: نعدّ أيام الشهر ده من أوله.
        var monthDays = 0
        var probe = today0.minusDays((hDay - 1).toLong())
        while (com.daftari.app.U.hijriFields(probe).second == hMonth && monthDays < 31) {
            monthDays++; probe = probe.plusDays(1)
        }
        val lastTenStart = monthDays - 9
        val inLastTen = hDay >= lastTenStart
        val oddNights = (lastTenStart..monthDays).filter { it % 2 == 1 }

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, "اليوم " + hDay + " من الشهر الهجري", 15f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx,
            (if (inLastTen) "إنت في العشر" else "العشر تبدأ من ليلة " + lastTenStart) +
                " · الشهر " + monthDays + " يوم · الليالي الوترية: " + oddNights.joinToString("، "),
            11f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(card)

        col.addView(B2.section(ctx, "برنامجي", onDark = true))
        val plan = store.list("ten_plan")
        if (plan.isEmpty()) col.addView(B2.note(ctx, "مفيش بنود. اكتب بند (مثال: مراجعة جزء) وهو بيتحفظ."))
        var done = 0
        for ((index, item) in plan.withIndex()) {
            val parts = item.split("|")
            val label = parts.getOrNull(0) ?: item
            val isDone = parts.getOrNull(1) == "1"
            if (isDone) done++
            col.addView(B2.row(ctx, if (isDone) GlyphKind.CHECK else GlyphKind.TARGET, label,
                if (isDone) "خلصته" else "لسه", chevron = false, onClick = {
                    val updated = plan.toMutableList()
                    updated[index] = label + "|" + (if (isDone) "0" else "1")
                    store.saveList("ten_plan", updated)
                    recreate()
                }))
        }
        if (plan.isNotEmpty()) col.addView(B2.progress(ctx, if (plan.isEmpty()) 0f else done.toFloat() / plan.size, 5))

        col.addView(B2.section(ctx, "بند جديد", onDark = true))
        val field = EditText(ctx).apply {
            hint = "بند من برنامجك"
            textSize = 12f
            setTextColor(B2.INK)
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
            gravity = Gravity.END
        }
        col.addView(field)
        col.addView(B2.button(ctx, "ضيف البند").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val t = field.text.toString().trim()
                if (t.isNotBlank()) {
                    store.addToList("ten_plan", t + "|0")
                    recreate()
                }
            }
        })

        col.addView(B2.section(ctx, "اللي محتاج مصدر", onDark = true))
        col.addView(B2.t(ctx, "محتاج مصدر", 12f, B2.INK, bold = true).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        col.addView(B2.note(ctx, "الوحدة ما بتقولش عدد ركعات الوتر ولا صيغة قنوت ولا فضل الليالي بأرقام — كل بند منهم محتاج حديثه ومرجعه. اللي بتعمله: تحسب الليالي، وتعدّ برنامجك."))
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
