package com.daftari.app.blk2.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * PRAY-10 — تذكير سنن الفطرة والسواك.
 *
 * **المنطق حقيقي:** كل بند ليه فترة تكرار بالأيام، والوحدة بتحسب آخر مرة وآخر مرة جاية من
 * التواريخ اللي إنت سجّلتها، وبتقول فاضل كام يوم.
 *
 * **قائمة السنن نفسها مش مكتوبة** (عدد، ترتيب، أحكام) — محتاجة مصدر. المستخدم بيدخل بنوده.
 */
class P10Fitra : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val sc = B2.screen(ctx, "سنن الفطرة والسواك", "تذكير باللي إنت محدده")
        val col = sc.col

        val items = store.list("fitra")
        val today = LocalDate.now()

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, com.daftari.app.ArCount.count(items.size.toLong(), "بند واحد متسجّل", "بندان متسجّلان", "بنود متسجّلة", "بندًا متسجّلًا", com.daftari.app.U.arabicMode), 15f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, "الفترات بتتحسب من تاريخ آخر مرة سجّلتها", 11f, B2.MUTED, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "البنود"))
        if (items.isEmpty()) col.addView(B2.note(ctx, "مفيش بنود — ضيف بند وفترته بالأيام من الشاشة دي (الضيف هيتبني في الدفعة الجاية لو حبيت)."))
        for ((index, item) in items.withIndex()) {
            val parts = item.split("|")
            val label = parts.getOrNull(0) ?: item
            val every = parts.getOrNull(1)?.toIntOrNull() ?: 7
            val last = parts.getOrNull(2) ?: ""
            val due = dueText(last, every, today)
            col.addView(B2.row(ctx, GlyphKind.REFRESH, label, "كل " + every + " يوم", value = due, chevron = true, onClick = {
                val updated = items.toMutableList()
                updated[index] = label + "|" + every + "|" + today.toString()
                store.saveList("fitra", updated)
                recreate()
            }))
        }

        col.addView(B2.section(ctx, "القائمة المعتمدة", onDark = true))
        col.addView(B2.t(ctx, "محتاج مصدر", 12f, B2.INK, bold = true).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        // الحلقة المقفولة: الكاتب الوحيد كان `saveList` جوّه ضغط على صف موجود — يعني أول بند
        // مستحيل يتعمل للأبد. الضيف من هنا هو الطريق اللي كان ناقص.
        col.addView(B2.section(ctx, "ضيف بند"))
        val nameField = field(ctx, "اسم البند")
        val everyField = field(ctx, "كل كام يوم")
        col.addView(nameField)
        col.addView(everyField)
        col.addView(B2.button(ctx, "احفظ البند").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val n = nameField.text.toString().trim()
                val every = com.daftari.app.U.parseInt(everyField.text.toString())
                when {
                    n.isBlank() -> android.widget.Toast.makeText(ctx, "اكتب اسم البند الأول.", android.widget.Toast.LENGTH_SHORT).show()
                    every == null || every <= 0 -> android.widget.Toast.makeText(ctx, "اكتب عدد أيام صحيح أكبر من صفر.", android.widget.Toast.LENGTH_SHORT).show()
                    items.any { it.split("|").getOrNull(0) == n } -> android.widget.Toast.makeText(ctx, "البند ده متسجّل قبل كده.", android.widget.Toast.LENGTH_SHORT).show()
                    else -> {
                        store.addToList("fitra", n + "|" + every + "|")
                        recreate()
                    }
                }
            }
        })
        col.addView(B2.note(ctx, "بتدخل البند وفترته، وأول مرة بتسجّله بتضغط على البند نفسه."))
        col.addView(B2.note(ctx, "عدد سنن الفطرة وأحكام السواك وتفاصيلها مش مكتوبة هنا — محتاجة أحاديثها ومراجعها. الوحدة بتذكّر بالبنود اللي إنت بتدخلها، ومفيش بند ديني جاهز."))
        return sc.root
    }

    private fun field(ctx: android.content.Context, hintText: String): android.widget.EditText =
        android.widget.EditText(ctx).apply {
            hint = hintText
            textSize = 12f
            setTextColor(B2.INK)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 6)
            }
        }

    /** فاضل كام يوم على البند، أو متأخر بكام — من تاريخ آخر مرة والفترة. */
    private fun dueText(last: String, every: Int, today: LocalDate): String {
        if (last.isBlank()) return "لسه مسجلتهاش"
        return try {
            val lastDate = LocalDate.parse(last)
            val next = lastDate.plusDays(every.toLong())
            val days = ChronoUnit.DAYS.between(today, next)
            when {
                days > 0 -> "باقي " + com.daftari.app.ArCount.count(days, "يوم", "يومين", "أيام", "يومًا")
                days == 0L -> "النهارده"
                else -> "فات " + com.daftari.app.ArCount.count(-days, "يوم", "يومين", "أيام", "يومًا")
            }
        } catch (e: Throwable) { "—" }
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
