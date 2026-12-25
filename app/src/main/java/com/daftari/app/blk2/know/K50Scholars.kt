package com.daftari.app.blk2.know

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import org.json.JSONArray

/**
 * KNOW-50 — موسوعة العلماء (١٢ حقلًا لكل عالم).
 *
 * **الحقول بيانات مش كود:** أسماء الحقول الـ١٢ بتتقرا من المخزن (`scholar_fields`) ومفيش اسم
 * مكتوب هنا. لو الحقول لسه ما وصلتش من سجل المشروع، الشاشة بتقول كده وبتسمح بإضافتها.
 * كل عالم بيتسجل بحقوله، والحقل الفاضي بيبان «—» مش بقيمة مخترعة.
 */
class K50Scholars : Fragment() {

    /** الحقول المقترحة — مش من سجل المشروع، والمراجع يأكدها أو يعدّلها من الشاشة. */
    private val proposed = listOf(
        "الاسم", "الكنية", "النسب", "الميلاد", "الوفاة", "الطبقة",
        "البلد", "الشيوخ", "التلاميذ", "المؤلفات", "المصدر", "ملاحظات"
    )

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = KStore(ctx)
        val sc = B2.screen(ctx, "موسوعة العلماء", "12 حقلًا لكل عالم")
        val col = sc.col

        val stored = fieldNames(store)
        val fields = if (stored.isEmpty()) proposed else stored
        val isProposed = stored.isEmpty()
        val people = store.list("scholars")

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, com.daftari.app.U.digits(fields.size.toString()) + " / " + com.daftari.app.U.digits("12"), 22f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx, com.daftari.app.ArCount.count(people.size.toLong(), "عالم واحد مسجّل", "عالمان مسجّلان", "علماء مسجّلون", "عالمًا مسجّلًا", com.daftari.app.U.arabicMode) + " · " +
            (if (isProposed) "حقول مقترحة" else "الحقول محفوظة"), 11f, B2.MUTED, center = true))
        card.addView(B2.progress(ctx, fields.size.toFloat() / 12f, 5))
        col.addView(card)

        col.addView(B2.section(ctx, "الحقول", onDark = true))
        if (fields.isEmpty()) {
            col.addView(B2.t(ctx, "حقول مقترحة", 12f, B2.INK, bold = true).apply {
                background = B2.round(ctx, B2.CARD_IN, 8)
                setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            col.addView(B2.note(ctx, "الـ12 حقل دول مقترحين ومش موجودين في سجل المشروع. المراجع يأكدهم أو يعدّلهم — أول تعديل بيثبّت القايمة."))
        }
        for (f in fields) {
            col.addView(B2.row(ctx, GlyphKind.LINES, f, chevron = false))
        }

        col.addView(B2.section(ctx, "ضيف حقل"))
        val fieldInput = input(ctx, "اسم الحقل")
        col.addView(fieldInput)
        col.addView(B2.button(ctx, "ضيف الحقل").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val name = fieldInput.text.toString().trim()
                if (name.isNotBlank() && fields.size < 12 && !fields.contains(name)) {
                    store.saveList("scholar_fields", fields + name)
                    recreate()
                }
            }
        })

        col.addView(B2.section(ctx, "العلماء"))
        if (people.isEmpty()) col.addView(B2.note(ctx, "مفيش علماء مسجّلين. التسجيل بيتم بعد ما الحقول تتحدد."))
        B2.moreNote(ctx, 10, people.size)?.let { col.addView(it) }
        for (person in people.take(10)) {
            val values = person.split("|")
            val title = values.firstOrNull()?.ifBlank { "بدون اسم" } ?: "بدون اسم"
            col.addView(B2.row(ctx, GlyphKind.USER, title,
                fields.take(3).mapIndexed { index, f -> f + ": " + (values.getOrNull(index)?.ifBlank { "—" } ?: "—") }.joinToString(" · ")))
        }

        col.addView(B2.section(ctx, "سجّل عالم"))
        if (fields.isEmpty()) {
            col.addView(B2.note(ctx, "الحقول الأول — الخانات بتتبني منها."))
        } else {
            val inputs = ArrayList<EditText>()
            for (f in fields) {
                val e = input(ctx, f)
                inputs.add(e)
                col.addView(e)
            }
            col.addView(B2.button(ctx, "احفظ العالم").apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 8)
                }
                setOnClickListener {
                    val values = inputs.map { it.text.toString().trim() }
                    if (values.any { it.isNotBlank() }) {
                        store.addToList("scholars", values.joinToString("|"))
                        recreate()
                    }
                }
            })
        }
        col.addView(B2.note(ctx, "كل حقل فاضي بيظهر «—». الوحدة ما بتملاش ولا حقل بمعلومة من عندها، والمصدر لازم يكون جوّه الحقول اللي المراجع بيحددها."))
        return sc.root
    }

    /** أسماء الحقول من المخزن (JSON array)، بحد أقصى ١٢. */
    private fun fieldNames(store: KStore): List<String> {
        val raw = store.s("scholar_fields", "")
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.take(12)
        } catch (e: Throwable) { emptyList() }
    }

    private fun input(ctx: android.content.Context, hintText: String): EditText = EditText(ctx).apply {
        hint = hintText
        textSize = 12f
        setTextColor(B2.INK)
        background = B2.round(ctx, B2.CARD_IN, 8)
        setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
        gravity = Gravity.END
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = B2.dp(ctx, 6)
        }
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
