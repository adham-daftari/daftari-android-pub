package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject

/**
 * ITM-0263 — قاعدة ترخيص المحتوى (تحكم كل ما يلي).
 *
 * نفس فلسفة الصوت (قرار صاحب التطبيق): **قيد صريح يمنع · مفتوح يشغّل · مفيش سجل
 * يشغّل بتحذير**. القاعدة دي بتحكم أي حزمة محتوى تدخل التطبيق — نصوص أو أذكار أو
 * مكتبة — قبل ما تتعرض للمستخدم.
 *
 * الشاشة بتقرا حقوق الحزمة الموجودة فعلًا من ملفها (`source` و`rights_note`)،
 * فالحكم على بيانات حقيقية مش على نيّة.
 */
object SysBContentLicence {

    const val STORE = "s263"

    private val blockedWords = listOf("ممنوع", "بدون إذن", "غير مرخّص", "all rights reserved", "unlicensed")

    class V(val label: String, val reason: String)

    fun records(c: Context): MutableList<JSONObject> = S.store(c, STORE).list()

    fun add(c: Context, pack: String, source: String, licence: String, url: String) {
        val o = JSONObject()
        o.put("pack", pack)
        o.put("source", source)
        o.put("licence", licence)
        o.put("url", url)
        o.put("at", System.currentTimeMillis())
        S.store(c, STORE).add(o)
    }

    fun remove(c: Context, id: String) { S.store(c, STORE).remove(id) }

    fun missing(o: JSONObject): List<String> {
        val out = ArrayList<String>()
        for (k in listOf("pack", "source", "licence", "url")) if (o.optString(k, "").isBlank()) out.add(k)
        return out
    }

    private fun blocked(licence: String): Boolean {
        val l = licence.lowercase()
        for (w in blockedWords) if (l.contains(w)) return true
        return false
    }

    fun check(c: Context, pack: String): V {
        val rec = records(c).firstOrNull { it.optString("pack", "") == pack }
            ?: return V("مسموح بتحذير", "مفيش سجل ترخيص للحزمة — بتتعرض وبيتسجل تحذير")
        val licence = rec.optString("licence", "")
        if (blocked(licence)) return V("ممنوع", "الرخصة فيها قيد يمنع: " + licence)
        val miss = missing(rec)
        if (miss.isNotEmpty()) return V("مسموح بتحذير", "السجل ناقص: " + miss.joinToString(" · "))
        return V("مسموح", "مرخّص: " + licence + " — " + rec.optString("source", ""))
    }
}

class Itm263 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val recs = SysBContentLicence.records(c)
        val pack = SysBContent.meta(c, "pack")
        val v = SysBContentLicence.check(c, pack)

        val color = when (v.label) {
            "مسموح" -> B4.ok(c)
            "ممنوع" -> B4.bad(c)
            else -> B4.accentInk(c)
        }
        SB.banner(c, col, "حزمة " + (if (pack.isBlank()) "؟" else pack) + " → " + v.label, color)

        val r = S.section(c, col, "القاعدة", "تلات حالات — نفس منطق الصوت", "⚖")
        S.note(c, r, "1. سجل فيه قيد منع صريح → المحتوى ما يتعرضش.")
        S.note(c, r, "2. سجل برخصة مفتوحة كامل → بيتعرض.")
        S.note(c, r, "3. مفيش سجل أو سجل ناقص → بيتعرض، والتحذير بيتسجل — الإخفاء هو المشكلة مش الغياب.")
        S.note(c, r, "المطابقة على كلمات منع صريحة بس (ممنوع · بدون إذن · all rights reserved)، لأن المنع الغلط بيسكّت حاجة حلال.")

        val d = S.section(c, col, "حقوق الحزمة كما هي في ملفها", "مقروءة مش مكتوبة", "◈")
        val src = SysBContent.meta(c, "source")
        val rights = SysBContent.meta(c, "rights_note")
        val ver = SysBContent.meta(c, "version")
        SB.kv(c, d, "الحزمة", if (pack.isBlank()) "غير معروفة" else pack)
        SB.kv(c, d, "الإصدار", if (ver.isBlank()) "غير مكتوب" else ver)
        SB.kv(c, d, "المصدر", if (src.isBlank()) "غير مكتوب" else com.daftari.app.U.latinDigits(src))
        SB.kv(c, d, "الحقوق", if (rights.isBlank()) "غير مكتوبة" else com.daftari.app.U.latinDigits(rights))
        SB.kv(c, d, "الحكم", v.label + " — " + com.daftari.app.U.latinDigits(v.reason), color)

        val add = S.section(c, col, "سجل ترخيص للحزمة", "بيتحفظ على الجهاز", "＋")
        SB.action(c, add, "أضف سجل", true) {
            S.ask(c, "سجل ترخيص محتوى", listOf("اسم الحزمة" to pack, "المصدر" to src, "نوع الرخصة" to "", "رابط الشرط" to "")) { v2 ->
                if (v2.size >= 4 && v2[0].isNotBlank()) {
                    SysBContentLicence.add(c, v2[0], v2[1], v2[2], v2[3])
                    reload()
                }
            }
        }
        if (recs.isEmpty()) S.empty(c, add, "مفيش سجلات.")
        recs.forEach { o ->
            B4.hr(c, add, 5, 4)
            add.addView(B4.text(c, o.optString("pack", ""), 12.5f, B4.ink(c), bold = true))
            SB.kv(c, add, "الرخصة", o.optString("licence", ""))
            SB.kv(c, add, "المصدر", o.optString("source", ""))
            SB.kv(c, add, "الرابط", o.optString("url", ""))
            val miss = SysBContentLicence.missing(o)
            if (miss.isNotEmpty()) add.addView(B4.text(c, "ناقص: " + miss.joinToString(" · "), 11f, B4.accentInk(c)))
            SB.action(c, add, "حذف السجل", false) { SysBContentLicence.remove(c, o.optString("id", "")); reload() }
        }
        B4.footer(c, col, "قاعدة واحدة تحكم كل محتوى داخل")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "ترخيص المحتوى", "قاعدة واحدة تحكم كل حزمة")
        col = c0; reload(); return sv
    }
}
