package com.daftari.app.blk2.know

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/**
 * K32References — مكتبة المراجع والقواميس.
 *
 * الهيكل بس: البنود بيدخلها المراجع بنصوصها ومصادرها. أي بند من غير مصدر بيظهر «محتاج مصدر».
 */
class K32References : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = KStore(ctx)
        return Catalog.page(
            ctx, "K32References", null,
            store, "k32references",
            0,
            "مرجع مسجّل",
            listOf("اسم المرجع", "المؤلف", "الطبعة أو السنة", "الرابط أو المرجع"),
            { p -> p.getOrNull(0) ?: "" },
            { p ->
                val rest = p.drop(1).filter { it.isNotBlank() }
                if (rest.isEmpty()) "محتاج مصدر" else rest.joinToString(" · ")
            },
            { recreate() }
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
