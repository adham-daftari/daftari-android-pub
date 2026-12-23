package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/** FAMILY-27 — سجل الهدايا: إجمالي القيم محسوب من الأرقام اللي إنت بتدخلها. */
class F27Gifts : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        val items = store.list("gifts")
        val total = items.mapNotNull { it.split("|").getOrNull(2)?.toDoubleOrNull() }.sum()
        return Ledger.page(
            ctx, "سجل الهدايا", "اللي أخدته واللي إديته",
            store, "gifts",
            listOf("الشخص", "المناسبة", "القيمة (رقم)", "التاريخ (مثال: 2026-12-23)"),
            { n ->
                val sum = if (total > 0) " · إجمالي " + com.daftari.app.U.digits(String.format(java.util.Locale.ROOT, "%.0f", total)) else ""
                (if (n == 0) "مفيش هدايا مسجّلة" else com.daftari.app.ArCount.count(n.toLong(), "هدية واحدة", "هديتان", "هدايا", "هدية", com.daftari.app.U.arabicMode)) + sum
            },
            { p -> p.getOrNull(0) ?: "" },
            { p ->
                listOfNotNull(
                    p.getOrNull(1)?.takeIf { it.isNotBlank() },
                    p.getOrNull(2)?.takeIf { it.isNotBlank() }?.let { "قيمة " + it },
                    p.getOrNull(3)?.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
            },
            "احفظ الهدية",
            { recreate() },
            numericFields = setOf(2)
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
