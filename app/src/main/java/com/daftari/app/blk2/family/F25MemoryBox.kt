package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2

/** FAMILY-25 — صندوق ذكريات العائلة: ذكرى بعنوانها وتاريخها. التصدير PDF محتاج ربط بـPdfExporter. */
class F25MemoryBox : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        return Ledger.page(
            ctx, "صندوق الذكريات", "ذكريات البيت، محفوظة",
            store, "memory_box",
            listOf("العنوان", "التاريخ (مثال: 2026-12-23)", "الذكرى"),
            { n -> if (n == 0) "الصندوق فاضي" else com.daftari.app.ArCount.count(n.toLong(), "ذكرى واحدة في الصندوق", "ذكرَيان في الصندوق", "ذكريات في الصندوق", "ذكرى في الصندوق", com.daftari.app.U.arabicMode) },
            { p -> p.getOrNull(0) ?: "" },
            { p ->
                listOfNotNull(
                    p.getOrNull(1)?.takeIf { it.isNotBlank() },
                    p.getOrNull(2)?.takeIf { it.isNotBlank() }?.let { com.daftari.app.U.clipAtWord(it, 40) }
                ).joinToString(" · ")
            },
            "ضيف الذكرى",
            { recreate() },
            afterList = { _ -> }
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
