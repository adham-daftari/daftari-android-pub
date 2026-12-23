package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * FAMILY-26 — رسائل لأبنائي تظهر في مناسبة محددة.
 *
 * الوحدة بتسجّل الرسالة والمناسبة وتاريخها، وبتقول **فاضل كام يوم** من تاريخ الجهاز.
 * التسليم نفسه (إشعار في اليوم المحدد) محتاج جدولة في الخلفية — بره نطاق الوحدة، ومكتوب في الشاشة.
 */
class F26Scheduled : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        val today = LocalDate.now()
        return Ledger.page(
            ctx, "رسائل بموعد", "رسالة لكل ابن، في يومها",
            store, "letters",
            listOf("الابن/البنت", "المناسبة", "التاريخ (مثال: 2026-12-23)", "نص الرسالة"),
            { n ->
                val next = store.list("letters").mapNotNull { it.split("|").getOrNull(2) }.sorted().firstOrNull { it >= today.toString() }
                val soon = if (next != null) " · أقرب موعد " + next else ""
                (if (n == 0) "مفيش رسائل مسجّلة" else com.daftari.app.ArCount.count(n.toLong(), "رسالة واحدة", "رسالتان", "رسائل", "رسالة", com.daftari.app.U.arabicMode)) + soon
            },
            { p -> p.getOrNull(0) ?: "" },
            { p ->
                val date = p.getOrNull(2) ?: ""
                val left = if (date.isBlank()) "" else try {
                    val d = ChronoUnit.DAYS.between(today, LocalDate.parse(date))
                    when {
                        d > 0 -> "باقي " + com.daftari.app.ArCount.count(d, "يوم", "يومين", "أيام", "يومًا")
                        d == 0L -> "النهارده"
                        else -> "فات " + com.daftari.app.ArCount.count(-d, "يوم", "يومين", "أيام", "يومًا")
                    }
                } catch (e: Throwable) { "" }
                listOfNotNull(p.getOrNull(1)?.takeIf { it.isNotBlank() }, date.takeIf { it.isNotBlank() }, left)
                    .joinToString(" · ")
            },
            "احفظ الرسالة",
            { recreate() }
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
