package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.ui.doors.Routes
import org.json.JSONObject

/**
 * ITM-0588 — أربعة اختصارات يخصّصها المستخدم.
 *
 * المستخدم بيختار ٤ شاشات من معرّفات `Routes` الحقيقية (مش أسماء مكتوبة بالإيد)،
 * والاختصارات بتتحفظ على الجهاز وبتفتح الشاشة فعليًا.
 */
class Sys588 : Fragment() {
    private lateinit var col: LinearLayout
    private var picking = -1

    private fun slots(): MutableList<String> {
        val out = ArrayList<String>()
        for (i in 0 until 4) out.add(S.prefs(requireContext()).get("s588_" + i, ""))
        return out
    }

    private fun setSlot(i: Int, id: String) {
        S.prefs(requireContext()).put("s588_" + i, id)
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val cur = slots()
        val s = S.section(c, col, "اختصاراتي", "4 اختصارات · شاشات حقيقية", "◈")
        S.kv(c, s, "معرّفات متاحة", S2.n(Routes.labels.size), bold = true)
        S.kv(c, s, "مختار", S2.n(cur.count { it.isNotBlank() }) + " من 4", bold = true)
        S.note(c, s, "الاختصار بيفتح الشاشة اللي اخترتها. لو الشاشة مش موجودة، بيقول «مش متاح» بدل ما يفشل بصمت.")

        for (i in 0 until 4) {
            val id = cur[i]
            val card = B4.card(c, col)
            B4.cardHead(c, card, "اختصار " + S2.n(i + 1), if (id.isBlank()) "فاضي" else Routes.label(id), "◆")
            val row = B4.hrow(c)
            row.addView(B4.button(c, "اختار شاشة") {
                picking = i
                reload()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.button(c, if (id.isBlank()) "افتح (فاضي)" else "افتح") {
                if (id.isNotBlank()) {
                    val f = Routes.open(id)
                    if (f == null) S.info(requireContext(), "مش متاح", "الشاشة مش موجودة في Routes.")
                    else S2.go(f)
                }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(row)
            if (id.isNotBlank()) card.addView(B4.button(c, "فضّي الاختصار", filled = false) {
                setSlot(i, ""); reload()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
        }

        if (picking >= 0) {
            val pick = B4.card(c, col)
            B4.cardHead(c, pick, "اختار للاختصار " + S2.n(picking + 1), "من شاشات التطبيق", "◇")
            val ids = Routes.labels.keys.toList().sorted()
            for (grp in ids.chunked(12)) {
                val row = B4.hrow(c)
                for (id in grp) {
                    val t = B4.chip(c, Routes.label(id), false)
                    t.isClickable = true
                    t.setOnClickListener {
                        setSlot(picking, id)
                        picking = -1
                        reload()
                    }
                    row.addView(t, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 3) })
                }
                pick.addView(row)
                B4.hr(c, pick, 2, 2)
            }
            pick.addView(B4.button(c, "إلغاء", filled = false) { picking = -1; reload() },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
        }

        B4.footer(c, col, "اختصارات محلية · من Routes نفسها")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "اختصاراتي", "ITM-0588 · أربعة اختصارات")
        col = c0
        reload()
        return sv
    }
}
