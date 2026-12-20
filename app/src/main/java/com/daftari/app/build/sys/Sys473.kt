package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.build.pray.Content
import org.json.JSONArray
import org.json.JSONObject

/**
 * ITM-0473 — حقائب المناسبات (Playbooks).
 *
 * الحقيبة = قايمة خطوات لليوم الكبير. **الخطوات بيكتبها المستخدم** (زي زواج أو مولود أو سفر)،
 * والقوالب الجاهزة بتنزل من `library2/playbooks.json` بمصدرها — مفيش خطوة شرعية مخترعة.
 * الحقيبة الواحدة بتتعلّم فيها اللي خلص، وبتتصدّر نص يتشارك.
 */
class Sys473 : Fragment() {
    private lateinit var col: LinearLayout

    private val builtin = listOf("زواج", "مولود", "سفر", "رمضان", "حج وعمرة", "عقيقة", "عمل جديد")

    private fun items(o: JSONObject): JSONArray = try { JSONArray(o.optString("items", "[]")) } catch (e: Throwable) { JSONArray() }

    private fun saveItems(id: String, a: JSONArray) {
        S.store(requireContext(), "s473").update(id) { it.put("items", a.toString()) }
    }

    private fun addBag(name: String) {
        val o = JSONObject()
        o.put("name", name)
        o.put("items", "[]")
        S.store(requireContext(), "s473").add(o)
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val bags = S.store(c, "s473").list()
        val s = S.section(c, col, "حقائب المناسبات", "خطوات بيكتبها صاحب المناسبة", "◈")
        S.kv(c, s, "حقائبك", S2.n(bags.size), bold = true)
        S2.guardRow(c, s, "قوالب معتمدة", Content.audit(c, "playbooks"))
        S.note(c, s, "القوالب الجاهزة (لو نزلت) بمصدرها. حقيبتك أنت بخطواتك — التطبيق ما بيفتيش.")

        val tpl = S2.partial(c, "playbooks")
        if (tpl.isNotEmpty()) {
            val t = B4.card(c, col)
            B4.cardHead(c, t, "قوالب جاهزة", "من الملف بمصدره", "◇")
            // ١٩ ديسمبر ٢٠٢٦ — القايمة مرقّمة، والقارئ ممكن يفهمها تسلسل مناسك.
            // الخطوات دي اللي ورد في السنة عن المناسبة، والترتيب تحريري.
            S.note(c, t, "الخطوات دي اللي ورد في السنة عن المناسبة — مش ترتيب مناسك.")
            for (e in tpl) S2.entryBadged(c, t, e)
        }

        for (o in bags) {
            val id = o.optString("id")
            val arr = items(o)
            val card = B4.card(c, col)
            B4.cardHead(c, card, o.optString("name"), S2.n(arr.length()) + " خطوة", "◆")
            if (arr.length() == 0) S.empty(c, card, "مفيش خطوات بعد")
            for (i in 0 until arr.length()) {
                val it = arr.optJSONObject(i) ?: continue
                val done = it.optBoolean("done", false)
                val row = B4.hrow(c)
                row.addView(B4.text(c, (if (done) "✓ " else "· ") + it.optString("t"), 12.5f,
                    if (done) B4.ok(c) else B4.ink(c, B4.Pal.NEW)), LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(B4.button(c, if (done) "رجّع" else "خلصت", filled = false) {
                    val a = items(o)
                    val obj = a.optJSONObject(i) ?: return@button
                    obj.put("done", !done)
                    saveItems(id, a)
                    reload()
                }, LinearLayout.LayoutParams(-2, -2))
                card.addView(row)
                B4.hr(c, card, 2, 2)
            }
            card.addView(B4.button(c, "أضف خطوة") {
                S.ask(requireContext(), "خطوة جديدة", listOf("الخطوة" to "")) { v ->
                    if (v[0].isNotBlank()) {
                        val a = items(o)
                        val obj = JSONObject()
                        obj.put("t", v[0])
                        obj.put("done", false)
                        a.put(obj)
                        saveItems(id, a)
                        reload()
                    }
                }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
            card.addView(B4.button(c, "صدّر الحقيبة نصًا", filled = false) {
                val sb = StringBuilder()
                sb.append("حقيبة ").append(o.optString("name")).append("\n")
                for (i in 0 until arr.length()) {
                    val it = arr.optJSONObject(i) ?: continue
                    sb.append(if (it.optBoolean("done", false)) "✓ " else "· ").append(it.optString("t")).append("\n")
                }
                try {
                    val in2 = android.content.Intent(android.content.Intent.ACTION_SEND)
                    in2.type = "text/plain"
                    in2.putExtra(android.content.Intent.EXTRA_TEXT, sb.toString())
                    startActivity(android.content.Intent.createChooser(in2, "مشاركة الحقيبة"))
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
            card.addView(B4.button(c, "امسح الحقيبة", filled = false) {
                S.store(requireContext(), "s473").remove(id); reload()
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
        }

        val add = B4.card(c, col)
        B4.cardHead(c, add, "حقيبة جديدة", "من مناسبة جاهزة أو باسم", "◇")
        val row = B4.hrow(c)
        for (b in builtin) {
            val chip = B4.chip(c, b, false)
            chip.isClickable = true
            chip.setOnClickListener { addBag(b); reload() }
            row.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 4) })
        }
        add.addView(row)
        add.addView(B4.button(c, "حقيبة باسم تاني") {
            S.ask(requireContext(), "اسم المناسبة", listOf("الاسم" to "")) { v ->
                if (v[0].isNotBlank()) { addBag(v[0]); reload() }
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        B4.footer(c, col, "حقيبة محلية · خطواتك أنت")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "حقائب المناسبات", "ITM-0473 · قوائم خطوات")
        col = c0
        reload()
        return sv
    }
}
