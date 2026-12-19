package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/** FAMILY-24 — ميثاق الأسرة الرقمي: بنود الميثاق واتفاقاتها، بيكتبها أهل البيت. */
class F24Charter : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        return Ledger.page(
            ctx, "ميثاق الأسرة", "بنود البيت، مكتوبة بأيديكم",
            store, "charter",
            listOf("البند", "الاتفاق عليه (اختياري)"),
            { n -> if (n == 0) "مفيش بنود في الميثاق" else com.daftari.app.ArCount.count(n.toLong(), "بند", "بندين", "بنود", "بندًا") },
            { p -> p.getOrNull(0) ?: "" },
            { p -> (p.getOrNull(1) ?: "").let { if (it.isBlank()) "" else "الاتفاق: " + it } },
            "ضيف البند",
            { recreate() }
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
