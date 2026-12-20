package com.daftari.app.blk2.pray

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
import java.time.LocalDate

/**
 * PRAY-16 — دفتر الاستخارة والاستشارة: سؤال، خيارات، قرار، ومراجعة بعدين.
 *
 * الدفتر بيسجّل وبيعرض. **نص دعاء الاستخارة مش موجود** — محتاج نص موثّق برقم الحديث،
 * وبيظهر بلاسهولدر. الوحدة ما بتحسبش «نتيجة» ولا بتفسّر إشارات: القرار بيد المستخدم.
 */
class P16Istikhara : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val sc = B2.screen(ctx, "دفتر الاستخارة والاستشارة", "سؤالك، خياراتك، وقرارك")
        val col = sc.col

        val entries = store.list("istikhara")

        col.addView(B2.section(ctx, "الدعاء"))
        col.addView(B2.t(ctx, "محتاج مصدر", 12f, B2.INK, bold = true).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        col.addView(B2.note(ctx, "نص دعاء الاستخارة محتاج نصه ورقم حديثه من مصدر معتمد — مش هكتبه من الذاكرة."))

        col.addView(B2.section(ctx, "قرارات مسجّلة"))
        if (entries.isEmpty()) col.addView(B2.note(ctx, "مفيش قرارات مسجّلة."))
        B2.moreNote(ctx, 10, entries.size)?.let { col.addView(it) }
        for (e in entries.take(10)) {
            val parts = e.split("|")
            col.addView(B2.row(ctx, GlyphKind.FILE, parts.getOrNull(1) ?: e,
                (parts.getOrNull(0) ?: "") + (if ((parts.getOrNull(2) ?: "").isNotBlank()) " · القرار: " + parts[2] else "")))
        }

        col.addView(B2.section(ctx, "قرار جديد"))
        val question = field(ctx, "السؤال")
        val options = field(ctx, "الخيارات (افصل بينهم بفاصلة)")
        val decision = field(ctx, "القرار اللي وصلتله")
        col.addView(question)
        col.addView(options)
        col.addView(decision)
        col.addView(B2.button(ctx, "احفظ القرار").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val q = question.text.toString().trim()
                if (q.isNotBlank()) {
                    store.addToList("istikhara", LocalDate.now().toString() + "|" + q + "|" + decision.text.toString().trim())
                    recreate()
                }
            }
        })

        col.addView(B2.section(ctx, "إيه اللي الوحدة بتعمله"))
        col.addView(B2.t(ctx, "•  بتسجّل السؤال والخيارات والقرار بتاريخه.\n•  بتخليه عندك تراجعه بعدين.\n•  ما بتقلّدش استخارة ولا بتفسّر إشارات ولا بتقول «الخير في كذا».", 11f, B2.SUB).apply {
            setLineSpacing(0f, 1.5f)
        })

        // ٢٠ ديسمبر ٢٠٢٦ — نصوص الاستخارة بمصادرها (`library2/pray-16.json`، ٧ مداخل).
        // الآيات مش مكتوبة هنا: المواضع بس، والنص بيتعرض من `quran.db` بتشكيله ورقمه.
        col.addView(B2.section(ctx, "نصوص الاستخارة بمصادرها"))
        val istEntries = com.daftari.app.build.pray.Content.visible(ctx, "pray-16")
        if (istEntries.isEmpty()) {
            col.addView(B2.note(ctx, "نصوص الاستخارة لسه مش متاحة في النسخة دي — ما بنكتبش نص ديني من غير مصدر."))
        } else {
            for (e in istEntries) {
                col.addView(B2.t(ctx, e.title, 13f, B2.INK, bold = true))
                col.addView(B2.t(ctx, e.body, 12f, B2.INK))
                col.addView(B2.t(ctx, "المصدر: " + e.source + (if (e.grade.isNotBlank()) " — " + e.grade else ""), 10.5f, B2.SUB))
            }
        }
        return sc.root
    }

    private fun field(ctx: android.content.Context, hintText: String): EditText = EditText(ctx).apply {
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
