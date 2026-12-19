package com.daftari.app.blk2.family

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment

/**
 * FAMILY-21 — أسئلة أطفالي الكبيرة: سؤال الطفل، سنّه، وجوابك اللي بتراجعه بعدين.
 *
 * دفتر بس: مفيش أجوبة جاهزة ولا فتاوى. الجواب بيكتبه الوالد، والوحدة بتسجّله وبتعلّم اللي لسه
 * من غير جواب.
 */
class F21Questions : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = FStore(ctx)
        val items = store.list("questions")
        val open = items.count { (it.split("|").getOrNull(2) ?: "").isBlank() }
        return Ledger.page(
            ctx, "أسئلة أطفالي الكبيرة", "السؤال، والجواب اللي كتبته",
            store, "questions",
            listOf("السؤال", "السن", "جوابي (سيبه فاضي لو لسه)"),
            { n -> (if (n == 0) "مفيش أسئلة مسجّلة" else com.daftari.app.ArCount.count(n.toLong(), "سؤال واحد", "سؤالان", "أسئلة", "سؤالًا", com.daftari.app.U.arabicMode)) + (if (open > 0) " · " + open + " من غير جواب" else "") },
            { p -> p.getOrNull(0) ?: "" },
            { p ->
                val age = p.getOrNull(1) ?: ""
                val answer = p.getOrNull(2) ?: ""
                listOfNotNull(
                    age.takeIf { it.isNotBlank() }?.let { "سن " + it },
                    if (answer.isBlank()) "من غير جواب" else "الجواب مسجّل"
                ).joinToString(" · ")
            },
            "احفظ السؤال",
            { recreate() },
            numericFields = setOf(1)
        )
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
