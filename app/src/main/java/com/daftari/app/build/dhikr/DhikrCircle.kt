package com.daftari.app.build.dhikr

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * ITM-0526 — حلقة الذكر القريبة بلا إنترنت.
 *
 * **اللي بيشتغل فعلًا:** حلقة على الجهاز الواحد: تضيف أسماء المشاركين، والدور بيلف عليهم
 * (كل واحد بياخد عدّة)، والعدّ بيتحسب لكل واحد وللحلقة كلها، وكل ده **بلا إنترنت ولا شبكة**.
 *
 * **اللي مش هنا بصراحة:** «القريبة» بمعنى مزامنة بين أجهزة على نفس الشبكة. دي محتاجة
 * مكتبة اتصال قريب (Nearby Connections أو BLE) وأذونات في المانيفست — مفيش ولا واحدة منهم
 * في المشروع، والباتش مكتوب في `مؤجَّل` كـTODO(تحقق) لأنه محتاج قرار إضافة مكتبة.
 * الحلقة على جهاز واحد بتشتغل النهاردة، وبتحل الاستخدام الواقعي (التليفون بيلف بين الناس).
 */
class DhikrCircle : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "حلقة الذكر", "دور بيلف على المشاركين، بلا إنترنت")
        col = sc.col
        build()
        return sc.root
    }

    private fun members() = DK.rows(ctx0, "circle")
    private fun counts(): org.json.JSONObject {
        val raw = DK.s(ctx0, "circle_counts", "{}")
        return try { org.json.JSONObject(raw) } catch (e: Throwable) { org.json.JSONObject() }
    }
    private fun saveCounts(o: org.json.JSONObject) { DK.set(ctx0, "circle_counts", o.toString()) }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "حلقة الذكر", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "دور بيلف على المشاركين، بلا إنترنت", 11f, B2.SUB, center = true))

        val ms = members()
        val c = counts()
        var total = 0
        for (m in ms) total += c.optInt(m.optString("id"), 0)
        val turn = DK.i(ctx, "circle_turn", 0)

        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.statRow(ctx, "مجموع الحلقة", DK.n(ctx, total), big = true))
        card.addView(B2.statRow(ctx, "عدد المشاركين", DK.n(ctx, ms.size)))
        if (ms.isNotEmpty()) {
            val cur = ms[turn % ms.size]
            card.addView(B2.t(ctx, "الدور على: " + cur.optString("n"), 15f, B2.INK, bold = true, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setPadding(0, B2.dp(ctx, 6), 0, 0)
            })
        }

        if (ms.isNotEmpty()) {
            val row = DK.hrow(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = B2.dp(ctx, 10)
                }
            }
            DK.addW(row, B2.button(ctx, "عدّة للدور الحالي", primary = true) {
                val cur = ms[turn % ms.size]
                val id = cur.optString("id")
                val cc = counts()
                cc.put(id, cc.optInt(id, 0) + 1)
                saveCounts(cc)
                DK.setI(ctx, "circle_turn", (turn + 1) % ms.size)
                build()
            }, 1.4f, 0)
            DK.addW(row, B2.button(ctx, "صفّر", primary = false) {
                saveCounts(org.json.JSONObject())
                DK.setI(ctx, "circle_turn", 0)
                build()
            }, 0.7f, 8)
            col.addView(row)
        }

        col.addView(B2.section(ctx, "المشاركون", DK.n(ctx, ms.size), onDark = true))
        if (ms.isEmpty()) {
            val e = B2.card(ctx, 12, 14, 14)
            col.addView(e)
            e.addView(B2.t(ctx, "مفيش مشاركين", 13f, B2.INK, bold = true, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            e.addView(B2.t(ctx, "ضيف اسمين أو أكتر وابدأوا الحلقة.", 11f, B2.MUTED, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        }
        for ((idx, m) in ms.withIndex()) {
            val id = m.optString("id")
            val row = B2.row(ctx, GlyphKind.USER, m.optString("n"),
                if (idx == turn % Math.max(1, ms.size)) "الدور عليه دلوقتي" else "",
                value = DK.n(ctx, c.optInt(id, 0)))
            row.setOnLongClickListener {
                DK.dropRow(ctx, "circle", id)
                val cc = counts()
                cc.remove(id)
                saveCounts(cc)
                build()
                true
            }
            col.addView(row)
        }
        col.addView(B2.button(ctx, "ضيف مشارك") { ask() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })

        col.addView(B2.section(ctx, "اللي مش هنا", onDark = true))
        val nCard = B2.card(ctx, 12, 12, 14)
        col.addView(nCard)
        nCard.addView(B2.t(ctx, "مزامنة بين أجهزة: محتاجة مكتبة", 13f, B2.GOLD_INK, bold = true))
        nCard.addView(B2.t(ctx, "الحلقة على جهاز واحد شغالة. الحلقة «القريبة» بين أجهزة على نفس المكان لسه ما اتعملتش — محتاجة مكتبة اتصال قريب، وإضافتها قرار مش مني.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })

        col.addView(B2.note(ctx, "كل حاجة على الجهاز: مفيش شبكة ولا حساب. الأسماء اللي بتكتبها بتفضل في مخزن الباب ده."))
    }

    private fun ask() {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val f = EditText(ctx).apply { hint = "اسم المشارك"; textSize = 15f }
        box.addView(f)
        AlertDialog.Builder(ctx).setTitle("مشارك").setView(box)
            .setPositiveButton("ضيف") { _, _ ->
                val v = f.text.toString().trim()
                if (v.isBlank()) { Toast.makeText(ctx, "اكتب اسمًا", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                DK.addRow(ctx, "circle", org.json.JSONObject().put("n", v))
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
