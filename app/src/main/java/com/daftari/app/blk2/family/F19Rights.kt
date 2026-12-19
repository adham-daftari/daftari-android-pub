package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2

/**
 * FAMILY-19 — دفتر الحقوق والواجبات الأسرية.
 *
 * الهيكل جاهز، والمحتوى لأ: كل حق/واجب لازم ييجي بنصه ومصدره. اللي المستخدم بيدخله
 * هو التزامات بيته هو، وكل بند من غير مصدر بيظهر «محتاج مصدر».
 */
class F19Rights : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        return Ledger.page(
            ctx, "الحقوق والواجبات", "حقوق البيت وواجباته",
            store, "rights",
            listOf("البند", "النوع (حق / واجب)", "المصدر (لو فيه)"),
            { n -> if (n == 0) "مفيش بنود مسجّلة" else com.daftari.app.ArCount.count(n.toLong(), "بند", "بندين", "بنود", "بندًا") },
            { p -> p.getOrNull(0) ?: "" },
            { p ->
                val kind = p.getOrNull(1) ?: ""
                val src = p.getOrNull(2) ?: ""
                listOfNotNull(kind.takeIf { it.isNotBlank() }, if (src.isBlank()) "محتاج مصدر" else "المصدر: " + src)
                    .joinToString(" · ")
            },
            "ضيف البند",
            { recreate() },
            afterList = { col ->
                col.addView(B2.note(ctx, "الوحدة ما بتفتيش في الحقوق والواجبات: البنود اللي فيها حكم شرعي لازم تيجي بمصدرها من المراجع. اللي من غير مصدر بيظهر «محتاج مصدر»."))
            }
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
