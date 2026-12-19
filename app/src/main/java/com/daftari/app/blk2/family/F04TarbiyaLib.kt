package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/**
 * F04TarbiyaLib — مكتبة التربية الإسلامية.
 *
 * الهيكل بس: التصنيفات والبنود بيدخلها المراجع بأسمائها ومصادرها.
 * العدد المستهدف (0) من سجل المشروع، وكل بند لسه من غير مصدر بيظهر «محتاج مصدر».
 */
class F04TarbiyaLib : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        return Library.page(
            ctx, "مكتبة التربية الإسلامية", null,
            store, "f04tarbiyalib",
            0,
            "بند",
            { recreate() }
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
