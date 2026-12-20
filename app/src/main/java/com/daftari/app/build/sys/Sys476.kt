package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject

/**
 * ITM-0476 — قالب حقيبة: إضافة مناسبات جديدة من ملف JSON.
 *
 * المستخدم بيستورد ملف من جهازه بالشكل ده:
 * ```json
 * { "name": "مناسبة", "source": "مصدر القالب (اختياري)",
 *   "items": [ { "t": "الخطوة" }, { "t": "خطوة تانية" } ] }
 * ```
 * الشاشة بتتحقق من الشكل قبل الحفظ، وبترفض أي ملف ناقص بدل ما تحفظه ناقص.
 * وتقدر تصدّر قالب فاضي جاهز للتعبئة.
 */
class Sys476 : Fragment() {
    private lateinit var col: LinearLayout
    private var lastMsg = ""

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importFile(uri)
    }

    private fun importFile(uri: android.net.Uri) {
        val c = requireContext()
        try {
            val text = c.contentResolver.openInputStream(uri)?.use { it.bufferedReader(Charsets.UTF_8).readText() } ?: ""
            val o = JSONObject(text)
            val name = o.optString("name").trim()
            val arr = o.optJSONArray("items")
            if (name.isBlank() || arr == null || arr.length() == 0) {
                lastMsg = "الملف ناقص: لازم name وitems فيها خطوة واحدة على الأقل."
            } else {
                val bag = JSONObject()
                bag.put("name", name)
                val items = JSONArray()
                for (i in 0 until arr.length()) {
                    val it = arr.optJSONObject(i) ?: continue
                    val t = it.optString("t").trim()
                    if (t.isBlank()) continue
                    val obj = JSONObject()
                    obj.put("t", t)
                    obj.put("done", false)
                    items.put(obj)
                }
                bag.put("items", items.toString())
                bag.put("source", o.optString("source"))
                S.store(c, "s473").add(bag)
                lastMsg = "اتضافت حقيبة «" + name + "» بـ" + S2.n(items.length()) + " خطوة."
            }
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            lastMsg = "الملف مش JSON صالح."
        }
        reload()
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "قالب حقيبة JSON", "استيراد من ملف · تصدير قالب", "◈")
        S.kv(c, s, "شكل الملف", "name + items[{t}]", bold = true)
        S.kv(c, s, "آخر محاولة", if (lastMsg.isBlank()) "لا شيء" else lastMsg, bold = true,
            color = if (lastMsg.startsWith("اتضافت")) B4.ok(c) else B4.muted(c, B4.Pal.NEW))

        val imp = B4.card(c, col)
        B4.cardHead(c, imp, "استيراد", "ملف JSON من جهازك", "◇")
        imp.addView(B4.button(c, "اختار ملف القالب") {
            try { picker.launch(arrayOf("application/json", "text/plain", "*/*")) }
            catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, LinearLayout.LayoutParams(-1, -2))
        S.note(c, imp, "الملف بيتحقق قبل الحفظ. خطوة فاضية بتتشال، وملف بلا خطوات بيترفض.")

        val exp = B4.card(c, col)
        B4.cardHead(c, exp, "قالب فاضي", "انسخه واملأه", "◇")
        val tpl = "{\n  \"name\": \"اسم المناسبة\",\n  \"source\": \"مصدر القالب (اختياري)\",\n  \"items\": [\n    { \"t\": \"الخطوة الأولى\" },\n    { \"t\": \"الخطوة التانية\" }\n  ]\n}"
        exp.addView(B4.text(c, tpl, 11.5f, B4.ink(c, B4.Pal.NEW)))
        exp.addView(B4.button(c, "شارك القالب", filled = false) {
            try {
                val i = android.content.Intent(android.content.Intent.ACTION_SEND)
                i.type = "text/plain"
                i.putExtra(android.content.Intent.EXTRA_TEXT, tpl)
                startActivity(android.content.Intent.createChooser(i, "مشاركة القالب"))
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })

        col.addView(B4.button(c, "افتح الحقائب") { S2.go(Sys473()) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) })

        B4.footer(c, col, "استيراد محلي · تحقق قبل الحفظ")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "قالب حقيبة", "ITM-0476 · استيراد JSON")
        col = c0
        reload()
        return sv
    }
}
