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
 * ITM-0484 — تصدير واستيراد ملفات التوقيت، مربوطة بسجل الترخيص.
 *
 * القاعدة: ملف توقيت بلا سجل ترخيص مكتمل ما بيتفعّلش. الترخيص = المصدر + النوع + صاحب الحق.
 * الملف بيتحفظ، بس بيقفل لحد ما التلاتة يكتملوا.
 */
class Sys484 : Fragment() {
    private lateinit var col: LinearLayout
    private var msg = ""

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importFile(uri)
    }

    private fun licenceOk(o: JSONObject): Boolean {
        val l = o.optJSONObject("licence") ?: return false
        return l.optString("source").isNotBlank() && l.optString("type").isNotBlank() && l.optString("holder").isNotBlank()
    }

    private fun importFile(uri: android.net.Uri) {
        val c = requireContext()
        try {
            val text = c.contentResolver.openInputStream(uri)?.use { it.bufferedReader(Charsets.UTF_8).readText() } ?: ""
            val o = JSONObject(text)
            val name = if (o.optString("key").isNotBlank()) o.optString("key") else o.optString("name")
            if (name.isBlank() || o.optJSONArray("words") == null) msg = "الملف مش ملف توقيت صالح (لازم key وwords)."
            else {
                val rec = JSONObject()
                rec.put("name", name)
                rec.put("body", text)
                rec.put("licence", o.optJSONObject("licence") ?: JSONObject())
                S.store(c, "s484").add(rec)
                msg = if (licenceOk(rec)) "اتضاف ومفعّل: " + name else "اتضاف بس مقفول: سجل الترخيص ناقص."
            }
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            msg = "الملف مش JSON صالح."
        }
        reload()
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val files = S.store(c, "s484").list()
        var active = 0
        for (o in files) if (licenceOk(o)) active++
        val s = S.section(c, col, "ملفات التوقيت", "ترخيص مكتمل = تفعيل", "◈")
        S.kv(c, s, "ملفات", S2.n(files.size), bold = true)
        S.kv(c, s, "مفعّلة", S2.n(active) + " من " + S2.n(files.size), bold = true,
            color = if (active > 0) B4.ok(c) else B4.bad(c))
        if (msg.isNotBlank()) S.kv(c, s, "آخر محاولة", msg, bold = true)
        S.note(c, s, "الملف اللي مالوش سجل ترخيص كامل (المصدر · النوع · صاحب الحق) بيتحفظ ومقفول — مش بيتفعّل.")

        val imp = B4.card(c, col)
        B4.cardHead(c, imp, "استيراد ملف توقيت", "JSON من جهازك", "◇")
        imp.addView(B4.button(c, "اختار ملف") {
            try { picker.launch(arrayOf("application/json", "text/plain", "*/*")) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, LinearLayout.LayoutParams(-1, -2))

        for (o in files) {
            val ok = licenceOk(o)
            val l = o.optJSONObject("licence") ?: JSONObject()
            val card = B4.card(c, col)
            B4.cardHead(c, card, o.optString("name"), if (ok) "مفعّل" else "مقفول — ترخيص ناقص", "◆")
            S.kv(c, card, "المصدر", if (l.optString("source").isBlank()) "قيد المراجعة" else l.optString("source"), bold = true)
            S.kv(c, card, "نوع الترخيص", if (l.optString("type").isBlank()) "قيد المراجعة" else l.optString("type"), bold = true)
            S.kv(c, card, "صاحب الحق", if (l.optString("holder").isBlank()) "قيد المراجعة" else l.optString("holder"), bold = true)
            if (!ok) card.addView(B4.button(c, "كمّل سجل الترخيص") {
                S.ask(requireContext(), "سجل الترخيص",
                    listOf("المصدر" to l.optString("source"), "النوع" to l.optString("type"), "صاحب الحق" to l.optString("holder"))) { v ->
                    S.store(requireContext(), "s484").update(o.optString("id")) {
                        val nl = JSONObject()
                        nl.put("source", v[0]); nl.put("type", v[1]); nl.put("holder", v[2])
                        it.put("licence", nl)
                    }
                    reload()
                }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) })
            card.addView(B4.button(c, "شارك الملف", filled = false) {
                try {
                    val i = android.content.Intent(android.content.Intent.ACTION_SEND)
                    i.type = "text/plain"
                    i.putExtra(android.content.Intent.EXTRA_TEXT, o.optString("body"))
                    startActivity(android.content.Intent.createChooser(i, "مشاركة"))
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
        }

        B4.footer(c, col, "بوابة الترخيص: تلات حقول لازم تكتمل")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "ملفات التوقيت", "ITM-0484 · ترخيص وتفعيل")
        col = c0
        reload()
        return sv
    }
}
