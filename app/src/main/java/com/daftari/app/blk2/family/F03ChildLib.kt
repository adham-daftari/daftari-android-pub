package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/**
 * F03ChildLib — مكتبة الطفل والناشئة.
 *
 * الهيكل بس: التصنيفات والبنود بيدخلها المراجع بأسمائها ومصادرها.
 * العدد المستهدف (15) من سجل المشروع، وكل بند لسه من غير مصدر بيظهر «محتاج مصدر».
 */
class F03ChildLib : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        return Library.page(
            ctx, "مكتبة الطفل والناشئة", null,
            store, "f03childlib",
            15,
            "موضوعًا",
            { recreate() }
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
