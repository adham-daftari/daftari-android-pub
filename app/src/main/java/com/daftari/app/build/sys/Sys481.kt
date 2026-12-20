package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject

/**
 * ITM-0481 — محرر توقيت التلاوة.
 *
 * المستخدم بيحدد مقطعًا (سورة:آية) وكلماته، ويدخل بداية ونهاية كل كلمة بالمللي ثانية.
 * المحرر بيتحقق: البداية قبل النهاية، والكلمات متتابعة مش متداخلة.
 * مفيش توقيت جاهز من عندي — الملف بيتعبّى من عند صاحب الملف الصوتي.
 */
class Sys481 : Fragment() {
    private lateinit var col: LinearLayout
    private var key = ""
    private var words = ArrayList<String>()
    private var starts = ArrayList<Int>()
    private var ends = ArrayList<Int>()

    private fun load(o: JSONObject) {
        key = o.optString("key")
        words = ArrayList()
        starts = ArrayList()
        ends = ArrayList()
        try {
            val a = JSONArray(o.optString("words", "[]"))
            for (i in 0 until a.length()) {
                val w = a.optJSONObject(i) ?: continue
                words.add(w.optString("t"))
                starts.add(w.optInt("s", 0))
                ends.add(w.optInt("e", 0))
            }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    private fun save(id: String) {
        val a = JSONArray()
        for (i in words.indices) {
            val o = JSONObject()
            o.put("t", words[i]); o.put("s", starts[i]); o.put("e", ends[i])
            a.put(o)
        }
        S.store(requireContext(), "s481").update(id) { it.put("key", key); it.put("words", a.toString()) }
    }

    private fun problems(): List<String> {
        val out = ArrayList<String>()
        for (i in words.indices) {
            if (ends[i] <= starts[i]) out.add("الكلمة " + S2.n(i + 1) + ": النهاية لازم تكون بعد البداية.")
            if (i > 0 && starts[i] < ends[i - 1]) out.add("الكلمة " + S2.n(i + 1) + ": بتدخل على اللي قبلها.")
        }
        return out
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val files = S.store(c, "s481").list()
        val s = S.section(c, col, "محرر توقيت التلاوة", "بداية ونهاية كل كلمة", "◈")
        S.kv(c, s, "ملفات التوقيت", S2.n(files.size), bold = true)
        S.note(c, s, "التوقيت بيتكتب من صاحب الملف الصوتي. التطبيق ما بيخترعش توقيتًا.")

        for (o in files) {
            val id = o.optString("id")
            load(o)
            val card = B4.card(c, col)
            B4.cardHead(c, card, o.optString("key"), S2.n(words.size) + " كلمة", "◆")
            for (i in words.indices) {
                val row = B4.hrow(c)
                row.addView(B4.text(c, words[i] + "  " + S2.n(starts[i]) + "→" + S2.n(ends[i]) + " م.ث", 12.5f, B4.ink(c, B4.Pal.NEW)),
                    LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(B4.button(c, "عدّل", filled = false) {
                    S.ask(requireContext(), words[i],
                        listOf("البداية (م.ث)" to starts[i].toString(), "النهاية (م.ث)" to ends[i].toString()), setOf(0, 1)) { v ->
                        starts[i] = S.num(v[0]).toInt()
                        ends[i] = S.num(v[1]).toInt()
                        save(id)
                        reload()
                    }
                }, LinearLayout.LayoutParams(-2, -2))
                card.addView(row)
                B4.hr(c, card, 2, 2)
            }
            val bad = problems()
            if (bad.isEmpty()) S.kv(c, card, "التحقق", "التوقيت سليم", bold = true, color = B4.ok(c))
            else for (b in bad) S.kv(c, card, "مشكلة", b, bold = true, color = B4.bad(c))
            card.addView(B4.button(c, "صدّر JSON", filled = false) {
                val a = JSONArray()
                for (i in words.indices) {
                    val w = JSONObject(); w.put("t", words[i]); w.put("s", starts[i]); w.put("e", ends[i]); a.put(w)
                }
                try {
                    val i = android.content.Intent(android.content.Intent.ACTION_SEND)
                    i.type = "text/plain"
                    i.putExtra(android.content.Intent.EXTRA_TEXT, "{\"key\":\"" + o.optString("key") + "\",\"words\":" + a.toString() + "}")
                    startActivity(android.content.Intent.createChooser(i, "مشاركة التوقيت"))
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
        }

        col.addView(B4.button(c, "ملف توقيت جديد") {
            S.ask(requireContext(), "مقطع جديد", listOf("سورة:آية" to "", "الكلمات (مسافة بينهم)" to "")) { v ->
                if (v[0].isNotBlank() && v[1].isNotBlank()) {
                    val o = JSONObject()
                    o.put("key", v[0])
                    val a = JSONArray()
                    for (w in v[1].split(" ")) {
                        if (w.isBlank()) continue
                        val it = JSONObject(); it.put("t", w); it.put("s", 0); it.put("e", 0); a.put(it)
                    }
                    o.put("words", a.toString())
                    S.store(requireContext(), "s481").add(o)
                    reload()
                }
            }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) })

        B4.footer(c, col, "توقيت من صاحب الملف · بلا اختراع")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "محرر التوقيت", "ITM-0481 · بداية ونهاية")
        col = c0
        reload()
        return sv
    }
}
