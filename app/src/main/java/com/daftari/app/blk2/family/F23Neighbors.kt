package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** FAMILY-23 — دفتر الجيران: «من كام يوم» محسوب من تاريخ آخر تواصل. */
class F23Neighbors : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        val today = LocalDate.now()
        return Ledger.page(
            ctx, "دفتر الجيران", "مين جنبك، وآخر مرة سلمت عليه",
            store, "neighbors",
            listOf("الاسم", "الجهة (يمين / شمال / مقابل)", "آخر تواصل (مثال: 2026-12-23)", "ملاحظة"),
            { n -> if (n == 0) "مفيش جيران مسجّلين" else com.daftari.app.ArCount.count(n.toLong(), "جار واحد مسجّل", "جاران مسجّلان", "جيران مسجّلون", "جارًا مسجّلًا", com.daftari.app.U.arabicMode) },
            { p -> p.getOrNull(0) ?: "" },
            { p ->
                val last = p.getOrNull(2) ?: ""
                val ago = if (last.isBlank()) "" else try {
                    val d = ChronoUnit.DAYS.between(LocalDate.parse(last), today)
                    if (d <= 0) "النهارده" else "من " + com.daftari.app.ArCount.count(d, "يوم", "يومين", "أيام", "يومًا")
                } catch (e: Throwable) { "" }
                listOfNotNull(p.getOrNull(1)?.takeIf { it.isNotBlank() }, ago, p.getOrNull(3)?.takeIf { it.isNotBlank() })
                    .joinToString(" · ")
            },
            "احفظ الجار",
            { recreate() }
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
