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
 * ITM-0545 — نظام الإضافات (Plugin SDK) — **بيانات فقط، بلا كود**.
 *
 * القرار المتّخذ: التطبيق **ما بيحمّلش ولا بينفّذ كود** من إضافة. الإضافة = حزمة بيانات
 * (JSON) بمانيفست: معرّف · اسم · إصدار · نوع · صلاحيات · ترخيص · توقيع.
 * أي إضافة نوعها `code`، أو بلا ترخيص، أو بلا توقيع = **مرفوضة** والسبب مكتوب.
 */
class Sys545 : Fragment() {
    private lateinit var col: LinearLayout
    private var msg = ""

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importPlugin(uri)
    }

    private fun rejectReason(o: JSONObject): String {
        val type = o.optString("type")
        if (type == "code") return "نوع «code» مرفوض — التطبيق ما بينفّذش كود إضافات."
        if (type != "content") return "النوع لازم يكون «content»."
        if (o.optString("id").isBlank()) return "مفيش معرّف."
        if (o.optString("version").isBlank()) return "مفيش إصدار."
        if (o.optString("licence").isBlank()) return "مفيش ترخيص."
        if (o.optString("signature").isBlank()) return "مفيش توقيع."
        return ""
    }

    private fun importPlugin(uri: android.net.Uri) {
        val c = requireContext()
        try {
            val text = c.contentResolver.openInputStream(uri)?.use { it.bufferedReader(Charsets.UTF_8).readText() } ?: ""
            val o = JSONObject(text)
            val why = rejectReason(o)
            val rec = JSONObject()
            rec.put("name", o.optString("name").ifBlank { o.optString("id") })
            rec.put("type", o.optString("type"))
            rec.put("reason", why)
            rec.put("accepted", why.isBlank())
            S.store(c, "s545").add(rec)
            msg = if (why.isBlank()) "مقبولة كبيانات: " + rec.optString("name") else "مرفوضة: " + why
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            msg = "الملف مش JSON صالح."
        }
        reload()
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val list = S.store(c, "s545").list()
        var ok = 0
        for (o in list) if (o.optBoolean("accepted", false)) ok++
        val s = S.section(c, col, "نظام الإضافات", "بيانات فقط · بلا تنفيذ كود", "◈")
        S.kv(c, s, "إضافات مستوردة", S2.n(list.size), bold = true)
        S.kv(c, s, "مقبولة (بيانات)", S2.n(ok), bold = true, color = if (ok > 0) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        if (msg.isNotBlank()) S.kv(c, s, "آخر محاولة", msg, bold = true)
        S.note(c, s, "مافيش تحميل ولا تنفيذ كود. الإضافة ملف JSON بيتقرا ويتعرض — عشان ما نفتحش سطح هجوم في تطبيق ديني.")

        val spec = B4.card(c, col)
        B4.cardHead(c, spec, "شكل المانيفست", "المطلوب بالحرف", "◇")
        B4.tableHead(c, spec, listOf("الحقل", "إلزامي", "الشرط"))
        B4.tableRow(c, spec, listOf("id", "نعم", "معرّف فريد"))
        B4.tableRow(c, spec, listOf("name", "لا", "اسم معروض"))
        B4.tableRow(c, spec, listOf("version", "نعم", "إصدار نصي"))
        B4.tableRow(c, spec, listOf("type", "نعم", "content فقط"))
        B4.tableRow(c, spec, listOf("licence", "نعم", "نوع الترخيص"))
        B4.tableRow(c, spec, listOf("signature", "نعم", "توقيع الناشر"))
        B4.tableRow(c, spec, listOf("permissions", "لا", "قايمة أسماء مقروءة بس"))

        val imp = B4.card(c, col)
        B4.cardHead(c, imp, "استيراد", "ملف JSON", "◇")
        imp.addView(B4.button(c, "اختار ملف إضافة") {
            try { picker.launch(arrayOf("application/json", "text/plain", "*/*")) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, LinearLayout.LayoutParams(-1, -2))

        val installed = B4.card(c, col)
        B4.cardHead(c, installed, "المستورد", "الحالة والسبب", "◇")
        if (list.isEmpty()) S.empty(c, installed, "مفيش إضافات")
        for (o in list) {
            S.kv(c, installed, o.optString("name"),
                if (o.optBoolean("accepted", false)) "مقبولة (بيانات)" else "مرفوضة: " + o.optString("reason"),
                bold = true, color = if (o.optBoolean("accepted", false)) B4.ok(c) else B4.bad(c))
        }

        B4.footer(c, col, "بلا تحميل كود · بلا تنفيذ")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "نظام الإضافات", "ITM-0545 · بيانات فقط")
        col = c0
        reload()
        return sv
    }
}
