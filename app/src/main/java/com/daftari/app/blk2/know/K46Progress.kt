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
import org.json.JSONObject
import java.security.MessageDigest

/**
 * KNOW-46 — مزامنة التقدم.
 *
 * بيسجّل تقدم القراءة، وبيبني حزمة JSON ببصمة SHA-256، ويقارنها بآخر حزمة محفوظة.
 * مفيش سيرفر ولا حساب: الرفع لمجلد App Data محتاج ربط — بره نطاق الوحدة، والوحدة ما بتدّعيش مزامنة.
 */
class K46Progress : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = KStore(ctx)
        val sc = B2.screen(ctx, "مزامنة التقدم", "تقدمك، وحزمته")
        val col = sc.col

        val items = store.list("progress")
        val snapshot = store.s("progress_snapshot", "")
        val current = bundle(items)
        val same = snapshot.isNotBlank() && snapshot == current

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, com.daftari.app.ArCount.count(items.size.toLong(), "كتاب واحد متسجّل", "كتابان متسجّلان", "كتب متسجّلة", "كتابًا متسجّلًا", com.daftari.app.U.arabicMode), 16f, B2.INK, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx,
            when {
                snapshot.isBlank() -> "لسه مفيش حزمة محفوظة"
                same -> "الحزمة مطابقة لآخر حزمة — مفيش تغيير"
                else -> "فيه تغيير عن آخر حزمة"
            }, 11f, if (same) B2.MUTED else B2.NAVY, center = true))
        col.addView(card)

        col.addView(B2.section(ctx, "التقدم", onDark = true))
        if (items.isEmpty()) col.addView(B2.note(ctx, "مفيش تقدم مسجّل — ضيف كتاب ونسبته تحت."))
        B2.moreNote(ctx, 12, items.size)?.let { col.addView(it) }
        for (item in items.take(12)) {
            val p = item.split("|")
            col.addView(B2.row(ctx, GlyphKind.BOOK, p.getOrNull(0) ?: item,
                if ((p.getOrNull(2) ?: "").isNotBlank()) "صفحة " + p[2] else "",
                value = (p.getOrNull(1) ?: "0") + "٪"))
        }

        col.addView(B2.section(ctx, "ضيف/حدّث تقدم", onDark = true))
        val book = field(ctx, "اسم الكتاب")
        val pct = field(ctx, "النسبة ٪")
        val page = field(ctx, "الصفحة (اختياري)")
        col.addView(book)
        col.addView(pct)
        col.addView(page)
        col.addView(B2.button(ctx, "احفظ التقدم").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                val b = book.text.toString().trim()
                if (b.isNotBlank()) {
                    store.addToList("progress", b + "|" + pct.text.toString().trim().ifBlank { "0" } + "|" + page.text.toString().trim())
                    recreate()
                }
            }
        })

        col.addView(B2.section(ctx, "الحزمة", onDark = true))
        col.addView(B2.t(ctx, "بصمة الحزمة الحالية: " + sha(current).take(16) + "…", 10.5f, B2.MUTED).apply {
            background = B2.round(ctx, B2.CARD_IN, 8)
            setPadding(B2.dp(ctx, 10), B2.dp(ctx, 8), B2.dp(ctx, 10), B2.dp(ctx, 8))
        })
        col.addView(B2.button(ctx, "احفظ الحزمة الحالية", primary = false).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                store.set("progress_snapshot", current)
                recreate()
            }
        })
        col.addView(B2.note(ctx, "الحزمة بتتحفظ على الجهاز. الرفع لمجلد App Data في حساب جوجل محتاج تسجيل دخول وربط — بره نطاق الوحدة."))
        return sc.root
    }

    /** الحزمة: JSON مضغوط من التقدم — نفس المدخلات = نفس الحزمة. */
    private fun bundle(items: List<String>): String {
        val root = JSONObject()
        try {
            for (item in items) {
                val p = item.split("|")
                val o = JSONObject()
                o.put("pct", p.getOrNull(1) ?: "0")
                o.put("page", p.getOrNull(2) ?: "")
                root.put(p.getOrNull(0) ?: "", o)
            }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        return root.toString()
    }

    private fun sha(text: String): String = try {
        val md = MessageDigest.getInstance("SHA-256")
        md.digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { String.format("%02x", it) }
    } catch (e: Throwable) { "" }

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
