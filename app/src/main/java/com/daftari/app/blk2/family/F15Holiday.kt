package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2

/**
 * FAMILY-15 — برنامج الإجازة للناشئة: أنشطة بأيام ومدد، والمجموع محسوب.
 *
 * الحساب حقيقي: عدد الأيام المشغولة، وإجمالي الساعات من المدد اللي إنت بتدخلها.
 */
class F15Holiday : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        val items = store.list("holiday")
        val days = items.mapNotNull { it.split("|").getOrNull(1)?.takeIf { d -> d.isNotBlank() } }.toSet().size
        val hours = items.mapNotNull { it.split("|").getOrNull(2)?.toDoubleOrNull() }.sum()

        return Ledger.page(
            ctx, "برنامج الإجازة", "أنشطة الناشئة، بأيامها",
            store, "holiday",
            listOf("النشاط", "اليوم (مثال: 2026-12-23)", "المدة بالساعات (رقم)"),
            { n ->
                if (n == 0) "مفيش أنشطة مسجّلة"
                else com.daftari.app.U.digits("$n") + " نشاط · " + com.daftari.app.U.digits("$days") + " يوم · " + com.daftari.app.U.digits(String.format("%.1f", hours)) + " ساعة"
            },
            { p -> p.getOrNull(0) ?: "" },
            { p ->
                listOfNotNull(
                    p.getOrNull(1)?.takeIf { it.isNotBlank() },
                    p.getOrNull(2)?.takeIf { it.isNotBlank() }?.let { it + " ساعة" }
                ).joinToString(" · ")
            },
            "ضيف النشاط",
            { recreate() },
            numericFields = setOf(2),
            afterList = { col ->
                col.addView(B2.note(ctx, "الأنشطة بيكتبها الوالد/الوالدة. الوحدة بتحسب الأيام والساعات بس، ومفيش نشاط مقترح من عندها."))
            }
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
