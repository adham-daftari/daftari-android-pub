package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0505 — تصدير السجل CSV.
 *
 * بيصدّر السجلات اللي الشاشات دي بتكتبها فعلًا: السلاسل · السبق والمنزل · حقائب المناسبات ·
 * ملفات التوقيت. الملف بيتكتب في المكان اللي تختاره أنت (CreateDocument)، ومفيش إرسال تلقائي.
 */
class Sys505 : Fragment() {
    private lateinit var col: LinearLayout
    private var source = "s395"
    private var lastMsg = ""

    private val sources = listOf(
        "s395" to "السلاسل الرحيمة",
        "s438" to "السبق والمنزل",
        "s473" to "حقائب المناسبات",
        "s481" to "ملفات التوقيت"
    )

    private val saver = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) write(uri)
    }

    private fun rows(): Pair<String, List<List<String>>> {
        val c = requireContext()
        return when (source) {
            "s438" -> "date,sabq,sabqi,manzil" to S.store(c, "s438").list().map {
                listOf(it.optString("d"), it.optInt("sabq", 0).toString(), it.optInt("sabqi", 0).toString(), it.optInt("manzil", 0).toString())
            }
            "s473" -> "bag,step,done" to S.store(c, "s473").list().flatMap { b ->
                val out = ArrayList<List<String>>()
                try {
                    val a = org.json.JSONArray(b.optString("items", "[]"))
                    for (i in 0 until a.length()) {
                        val o = a.optJSONObject(i) ?: continue
                        out.add(listOf(b.optString("name"), o.optString("t"), if (o.optBoolean("done", false)) "1" else "0"))
                    }
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                out
            }
            "s481" -> "passage,word,start_ms,end_ms" to S.store(c, "s481").list().flatMap { f ->
                val out = ArrayList<List<String>>()
                try {
                    val a = org.json.JSONArray(f.optString("words", "[]"))
                    for (i in 0 until a.length()) {
                        val o = a.optJSONObject(i) ?: continue
                        out.add(listOf(f.optString("key"), o.optString("t"), o.optInt("s", 0).toString(), o.optInt("e", 0).toString()))
                    }
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                out
            }
            else -> "streak,grace,days_logged" to S.store(c, "s395").list().map { o: JSONObject ->
                val n = try { org.json.JSONArray(o.optString("days", "[]")).length() } catch (e: Throwable) { 0 }
                listOf(o.optString("name"), o.optInt("grace", 0).toString(), n.toString())
            }
        }
    }

    private fun write(uri: android.net.Uri) {
        val c = requireContext()
        try {
            val (head, body) = rows()
            val sb = StringBuilder()
            sb.append(head).append("\n")
            for (r in body) sb.append(r.joinToString(",")).append("\n")
            c.contentResolver.openOutputStream(uri)?.use { out -> out.write(sb.toString().toByteArray(Charsets.UTF_8)) }
            lastMsg = "اتكتب " + S2.n(body.size) + " سطر."
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            lastMsg = "الكتابة فشلت."
        }
        reload()
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val (head, body) = rows()
        val s = S.section(c, col, "تصدير السجل CSV", "من الجهاز لملف تختاره أنت", "◈")
        S.kv(c, s, "السجل", sources.first { it.first == source }.second, bold = true)
        S.kv(c, s, "عدد الأسطر", S2.n(body.size), bold = true)
        S.kv(c, s, "الملفات", if (lastMsg.isBlank()) "لا شيء" else lastMsg, bold = true)
        S.note(c, s, "الملف بيتكتب في المكان اللي تختاره. مفيش إرسال تلقائي ولا سحابة.")

        col.addView(S2.chips(c, sources.map { it.second }, sources.indexOfFirst { it.first == source }) { i ->
            source = sources[i].first; reload()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        val prev = B4.card(c, col)
        B4.cardHead(c, prev, "معاينة", head, "◇")
        if (body.isEmpty()) S.empty(c, prev, "مفيش أسطر في السجل ده")
        for (r in body.take(6)) S.kv(c, prev, r.firstOrNull() ?: "", r.drop(1).joinToString(" · "))

        col.addView(B4.button(c, "صدّر ملف CSV") {
            try { saver.launch("daftari-" + source + ".csv") } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        B4.footer(c, col, "CSV محلي · بلا إرسال")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "تصدير CSV", "ITM-0505 · سجل إلى ملف")
        col = c0
        reload()
        return sv
    }
}
