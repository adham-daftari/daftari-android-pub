package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/**
 * F06Marriage — دليل الزواج والأسرة.
 *
 * الهيكل بس: التصنيفات والبنود بيدخلها المراجع بأسمائها ومصادرها.
 * العدد المستهدف (12) من سجل المشروع، وكل بند لسه من غير مصدر بيظهر «محتاج مصدر».
 */
class F06Marriage : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        return Library.page(
            ctx, "دليل الزواج والأسرة", null,
            store, "f06marriage",
            12,
            "بندًا",
            { recreate() }
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
