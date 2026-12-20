package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.data.Prefs
import com.daftari.app.quran.QuranDb
import com.daftari.app.quran.SuraReaderFragment
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ITM-0580 — «تابع من حيث توقفت» + اختصارات مثبتة.
 *
 * الموضع الأخير والاختصارات محفوظين على الجهاز. الفتح بيروح لـ`SuraReaderFragment.new(sura, ayah)`
 * اللي موجودة أصلًا في الشجرة.
 *
 * **مهم:** قارئ السورة نفسه لسه مش بيسجّل الموضع لوحده. عشان الصف يبقى حقيقي لازم سطر واحد
 * في `SuraReaderFragment` ينادي `Quran58Resume.mark(...)` — السطر في `مؤجَّل` بعلامة `TODO(تحقق)`.
 */
class Quran58Resume : Fragment() {
    private lateinit var col: LinearLayout

    companion object {
        /** تنادى من قارئ السورة عند كل انتقال آية. */
        fun mark(c: android.content.Context, sura: Int, ayah: Int) {
            Prefs(c).lastReadSura = sura
            Prefs(c).lastReadAyah = ayah
            SA.setI(c, "qr.last.sura", sura)
            SA.setI(c, "qr.last.ayah", ayah)
            SA.setS(c, "qr.last.when", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()))
        }
    }

    private fun pins(): JSONArray = try { JSONArray(SA.s(requireContext(), "qr.pins", "[]")) } catch (e: Throwable) { JSONArray() }
    private fun setPins(a: JSONArray) = SA.setS(requireContext(), "qr.pins", a.toString())

    private fun open(sura: Int, ayah: Int) {
        try { SA.push(this, SuraReaderFragment.new(sura, ayah)) }
        catch (e: Throwable) { S.note(requireContext(), col, "ما قدرتش أفتح القارئ: " + (e.message ?: "خطأ")) }
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        // المصدر الأول: اللي قارئ السورة نفسه بيحفظه (Prefs.lastReadSura/lastReadAyah)،
        // وأي موضع بيحدده المستخدم هنا بيغلب عليه.
        val sura = SA.i(c, "qr.last.sura", Prefs(c).lastReadSura)
        val ayah = SA.i(c, "qr.last.ayah", Prefs(c).lastReadAyah)
        val whenAt = SA.s(c, "qr.last.when", "")

        val s0 = S.section(c, col, "تابع من حيث توقفت", "آخر موضع قراءة محفوظ", "▶")
        if (sura in 1..114 && ayah > 0) {
            S.kv(c, s0, "السورة", SA.d(c, sura.toString()) + " — " + QKit.suraName(sura), true)
            S.kv(c, s0, "الآية", SA.d(c, ayah.toString()))
            if (whenAt.isNotBlank()) S.kv(c, s0, "آخر تحديث", SA.d(c, whenAt))
            s0.addView(B4.button(c, "افتح القارئ هنا", true) { open(sura, ayah) })
        } else {
            S.note(c, s0, "مفيش موضع محفوظ لسه. حدده تحت، أو اقرأ في المصحف بعد ما يتفعّل تسجيل الموضع.")
        }
        s0.addView(B4.button(c, "حدد موضعك يدويًا", false) {
            S.ask(c, "الموضع", listOf("السورة (رقم)" to "1", "الآية (رقم)" to "1"), setOf(0, 1)) { v ->
                val s = S.num(v.getOrElse(0) { "0" }).toInt()
                val a = S.num(v.getOrElse(1) { "0" }).toInt()
                if (s !in 1..114 || a <= 0) { S.note(c, col, "سورة 1–114 وآية أكبر من صفر."); return@ask }
                val total = try { QuranDb.ayahCount(c, s) } catch (e: Throwable) { 0 }
                if (total > 0 && a > total) { S.note(c, col, "السورة دي آياتها " + SA.d(c, total.toString()) + "."); return@ask }
                mark(c, s, a); reload()
            }
        })

        val ps = pins()
        val s1 = S.section(c, col, "اختصارات مثبتة", SA.d(c, ps.length().toString()) + " اختصار — انت اللي بتحدده", "★")
        if (ps.length() == 0) S.note(c, s1, "مفيش اختصارات. ضيف موضع بتحبه بالاسم اللي تحبه.")
        for (i in 0 until ps.length()) {
            val o = ps.getJSONObject(i)
            val r = B4.hrow(c)
            r.addView(B4.text(c, o.optString("label"), 13f, B4.ink(c, B4.Pal.NEW), true))
            r.addView(B4.text(c, QKit.suraName(o.optInt("sura", 1)) + " " + SA.d(c, o.optInt("ayah", 1).toString()), 12.5f, B4.muted(c, B4.Pal.NEW)))
            r.addView(B4.button(c, "افتح", false) { open(o.optInt("sura", 1), o.optInt("ayah", 1)) })
            if (i > 0) r.addView(B4.button(c, "↑", false) {
                val moved = ps.getJSONObject(i); ps.remove(i); ps.put(moved); setPins(ps); reload()
            })
            r.addView(B4.button(c, "حذف", false) { ps.remove(i); setPins(ps); reload() })
            s1.addView(r)
        }
        s1.addView(B4.button(c, "ثبّت موضع", true) {
            S.ask(c, "اختصار جديد", listOf(
                "الاسم اللي يظهر" to "",
                "السورة (رقم)" to "1",
                "الآية (رقم)" to "1"
            ), setOf(1, 2)) { v ->
                val label = v.getOrElse(0) { "" }.trim()
                val s = S.num(v.getOrElse(1) { "0" }).toInt()
                val a = S.num(v.getOrElse(2) { "0" }).toInt()
                if (label.isBlank() || s !in 1..114 || a <= 0) { S.note(c, col, "لازم اسم وسورة 1–114 وآية أكبر من صفر."); return@ask }
                val o = JSONObject(); o.put("label", label); o.put("sura", s); o.put("ayah", a)
                ps.put(o); setPins(ps); reload()
            }
        })

        B4.footer(c, col, "الصفوف دي بتفتح قارئ السورة على الآية المحددة. الموضع بيتسجّل تلقائيًا من المصحف.")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val c = requireContext()
        val (sc, cc) = B4.screen(c, "تابع من حيث توقفت", "ITM-0580 · موضعك واختصاراتك", "")
        col = cc
        reload()
        return sc
    }
}
