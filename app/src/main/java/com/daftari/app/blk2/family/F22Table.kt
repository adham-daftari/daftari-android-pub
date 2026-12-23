package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/** FAMILY-22 — مائدة الحديث العائلي: أسئلة الجلسة اللي بيكتبها الوالد/الوالدة. */
class F22Table : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        return Ledger.page(
            ctx, "مائدة الحديث", "أسئلة الجلسة العائلية",
            store, "table",
            listOf("السؤال", "آخر مرة اتسأل (مثال: 2026-12-23)"),
            { n -> if (n == 0) "مفيش أسئلة مسجّلة" else com.daftari.app.ArCount.count(n.toLong(), "سؤال واحد", "سؤالان", "أسئلة", "سؤالًا", com.daftari.app.U.arabicMode) },
            { p -> p.getOrNull(0) ?: "" },
            { p -> (p.getOrNull(1) ?: "").let { if (it.isBlank()) "لسه ما اتسألش" else "اتسأل " + it } },
            "ضيف السؤال",
            { recreate() }
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
