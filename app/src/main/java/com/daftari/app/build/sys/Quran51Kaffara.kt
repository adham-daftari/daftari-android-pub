package com.daftari.app.build.sys

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ITM-0515 — قيم الكفارات.
 *
 * المستخدم بيدخل بنفسه قيمة إطعام المسكين وقيمة الصاع في بلده وعملته، والتطبيق بيحفظهم،
 * ويحسب الإجمالي، ويسجّل اللي أخرجه في سجل.
 *
 * مقدار الصاع مش مكتوب من الذاكرة: الشرح تحت منقول من فتوى منشورة لدار الإفتاء المصرية
 * برقمها وتاريخها ورابطها. والتطبيق مش بيفتي ومش بيختار مذهب.
 */
class Quran51Kaffara : Fragment() {
    private lateinit var col: LinearLayout

    private fun countries(): JSONArray = try { JSONArray(SA.s(requireContext(), "kf.countries", "[]")) } catch (e: Throwable) { JSONArray() }
    private fun setCountries(a: JSONArray) = SA.setS(requireContext(), "kf.countries", a.toString())
    private fun log(): JSONArray = try { JSONArray(SA.s(requireContext(), "kf.log", "[]")) } catch (e: Throwable) { JSONArray() }
    private fun setLog(a: JSONArray) = SA.setS(requireContext(), "kf.log", a.toString())

    private fun curIndex(a: JSONArray): Int {
        for (i in 0 until a.length()) if (a.getJSONObject(i).optBoolean("current", false)) return i
        return if (a.length() > 0) 0 else -1
    }

    private fun money(s: String): String = SA.d(requireContext(), s)

    private fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun logText(): String {
        val a = log()
        val sb = StringBuilder()
        sb.append("سجل الكفارات — ").append(today()).append("\n")
        for (i in 0 until a.length()) {
            val e = a.getJSONObject(i)
            sb.append("• ").append(e.optString("date")).append(" · ").append(e.optString("kind"))
            sb.append(" · ").append(money(e.optString("amount"))).append(" ").append(e.optString("currency"))
            val n = e.optString("note", "")
            if (n.isNotBlank()) sb.append(" · ").append(n)
            sb.append("\n")
        }
        return sb.toString()
    }

    private fun share(text: String) {
        try {
            val i = Intent(Intent.ACTION_SEND)
            i.type = "text/plain"
            i.putExtra(Intent.EXTRA_TEXT, text)
            requireActivity().startActivity(Intent.createChooser(i, "مشاركة السجل"))
        } catch (e: Throwable) { S.note(requireContext(), col, "المشاركة مش متاحة.") }
    }

    private fun copy(text: String) {
        try {
            val cm = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("kaffarat", text))
            S.note(requireContext(), col, "اتنسخ للحافظة.")
        } catch (e: Throwable) { S.note(requireContext(), col, "النسخ مش متاح.") }
    }

    private fun trim(v: Double): String {
        if (v == Math.floor(v) && !v.isInfinite()) return v.toLong().toString()
        return String.format(Locale.US, "%.2f", v)
    }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val s0 = S.section(c, col, "مقدار الصاع — من مصدر منشور", "دار الإفتاء المصرية · فتوى 11208 · 26 يوليو 2007 · د. علي جمعة", "⚖")
        S.kv(c, s0, "الصاع", "مكيال أهل المدينة، يسع أربعة أمداد", true)
        S.kv(c, s0, "المُد عند الحنفية", "رطلان عراقيان = 812.5 جم")
        S.kv(c, s0, "المَنّ", "260 درهمًا × 3.125 جم = 812.5 جم")
        S.kv(c, s0, "الأمداد الأربعة", "4 × 812.5 = 3.25 كجم")
        S.kv(c, s0, "الصاع وزنًا (الحنفية)", "3.25 كجم", true)
        S.kv(c, s0, "نصف صاع بُرًّا", "1.625 كجم")
        S.note(c, s0, "المصدر: https://www.dar-alifta.org/ar/fatwa/details/11208/ — والنسخة الإنجليزية بنفس الحساب: https://www.dar-alifta.org/en/fatwa/details/706/ — تاريخ الاطّلاع: 2026-12-17.")
        S.note(c, s0, "التقدير بالوزن بيختلف بالمذهب ونوع الحب وطريقة الكيل، وفيه تقديرات منشورة تانية. عشان كده التطبيق مش بيحسب الصاع — انت اللي بتدخل القيمة المعمول بها عندك.")
        S.note(c, s0, "الآية اللي فيها خصال الكفارة (المائدة: 89) بتُقرأ من قاعدة المصحف في شاشة المصحف، مش مكتوبة هنا.")
        S.note(c, s0, "حكم إخراج القيمة نقدًا مسألة خلافية بين المذاهب. التطبيق بيسجّل اللي أخرجته ولا يفتي.")

        val s1 = S.section(c, col, "قيم بلدي", "انت اللي بتدخلها وتتحفظ", "✎")
        val cs = countries()
        val ci = curIndex(cs)
        if (cs.length() == 0) {
            S.note(c, s1, "مفيش قيم محفوظة. ضيف بلدك وقيمة إطعام مسكين واحد.")
        } else {
            for (i in 0 until cs.length()) {
                val e = cs.getJSONObject(i)
                val r = B4.hrow(c)
                r.addView(B4.pill(c, e.optString("country"), i == ci))
                r.addView(B4.text(c, money(e.optString("meal")) + " " + e.optString("currency"), 13f, B4.ink(c, B4.Pal.NEW), true))
                if (i != ci) r.addView(B4.button(c, "خليه الحالي", false) {
                    for (j in 0 until cs.length()) cs.getJSONObject(j).put("current", j == i)
                    setCountries(cs); reload()
                })
                r.addView(B4.button(c, "حذف", false) { cs.remove(i); setCountries(cs); reload() })
                s1.addView(r)
                val saa = e.optString("saa", "")
                if (saa.isNotBlank()) S.kv(c, s1, "قيمة الصاع عند " + e.optString("country"), money(saa) + " " + e.optString("currency"))
            }
        }
        s1.addView(B4.button(c, "ضيف بلد وقيمه", true) {
            S.ask(c, "قيم البلد", listOf(
                "البلد" to "",
                "العملة (جنيه/ريال/درهم…)" to "",
                "قيمة إطعام مسكين واحد" to "",
                "قيمة الصاع (اختياري)" to ""
            )) { v ->
                val o = JSONObject()
                o.put("country", v.getOrElse(0) { "" }.trim())
                o.put("currency", v.getOrElse(1) { "" }.trim())
                o.put("meal", v.getOrElse(2) { "" }.trim())
                o.put("saa", v.getOrElse(3) { "" }.trim())
                o.put("current", cs.length() == 0)
                if (o.optString("country").isBlank() || o.optString("meal").isBlank()) {
                    S.note(c, col, "البلد وقيمة الإطعام مطلوبين.")
                } else {
                    cs.put(o); setCountries(cs); reload()
                }
            }
        })

        val s2 = S.section(c, col, "حساب الإطعام", "عدد المساكين × قيمة إطعام واحد", "×")
        val cs2 = countries()
        val k = curIndex(cs2)
        if (k < 0) {
            S.note(c, s2, "ضيف قيمة بلدك الأول.")
        } else {
            val e = cs2.getJSONObject(k)
            val meal = S.num(e.optString("meal"))
            val count = SA.i(c, "kf.count", 10)
            val total = meal * count
            S.kv(c, s2, "البلد", e.optString("country"), true)
            S.kv(c, s2, "قيمة إطعام مسكين", money(e.optString("meal")) + " " + e.optString("currency"))
            S.kv(c, s2, "عدد المساكين", SA.d(c, count.toString()))
            S.kv(c, s2, "الإجمالي", money(trim(total)) + " " + e.optString("currency"), true, B4.ok(c))
            s2.addView(SA.chips(c, listOf("10 مساكين", "30 مسكين", "60 مسكين"), if (count == 10) 0 else if (count == 30) 1 else if (count == 60) 2 else -1) { i ->
                SA.setI(c, "kf.count", listOf(10, 30, 60)[i]); reload()
            })
            s2.addView(B4.button(c, "عدد تاني", false) {
                S.ask(c, "عدد المساكين", listOf("العدد" to count.toString()), setOf(0)) { v ->
                    val n = S.num(v.getOrElse(0) { "10" }).toInt()
                    if (n > 0) { SA.setI(c, "kf.count", n); reload() }
                }
            })
            s2.addView(B4.button(c, "سجّل إخراج", true) {
                S.ask(c, "تسجيل إخراج", listOf(
                    "النوع (يمين/صيام/ظهار…)" to "يمين",
                    "المبلغ اللي أخرجته" to trim(total),
                    "ملاحظة (اختياري)" to ""
                )) { v ->
                    val lg = log()
                    val o = JSONObject()
                    o.put("date", today())
                    o.put("kind", v.getOrElse(0) { "يمين" }.trim())
                    o.put("amount", v.getOrElse(1) { trim(total) }.trim())
                    o.put("currency", e.optString("currency"))
                    o.put("note", v.getOrElse(2) { "" }.trim())
                    lg.put(o); setLog(lg); reload()
                }
            })
        }

        val s3 = S.section(c, col, "سجل الكفارات", "اللي أخرجته فعلاً", "≡")
        val lg = log()
        if (lg.length() == 0) {
            S.note(c, s3, "السجل فاضي.")
        } else {
            for (i in lg.length() - 1 downTo 0) {
                val e = lg.getJSONObject(i)
                val r = B4.hrow(c)
                r.addView(B4.text(c, e.optString("date") + " · " + e.optString("kind"), 12.5f, B4.ink(c, B4.Pal.NEW), true))
                r.addView(B4.text(c, money(e.optString("amount")) + " " + e.optString("currency"), 12.5f, B4.muted(c, B4.Pal.NEW)))
                r.addView(B4.button(c, "حذف", false) { lg.remove(i); setLog(lg); reload() })
                s3.addView(r)
                val n = e.optString("note", "")
                if (n.isNotBlank()) S.kv(c, s3, "ملاحظة", n)
            }
            val rr = B4.hrow(c)
            rr.addView(B4.button(c, "انسخ السجل", false) { copy(logText()) })
            rr.addView(B4.button(c, "شارك السجل", false) { share(logText()) })
            s3.addView(rr)
        }

        B4.footer(c, col, "القيم والسجل محفوظين على الجهاز بس. التطبيق مش بيفتي ومش بيحوّل عملات ومش بيحدد مذهب.")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val c = requireContext()
        val (sc, cc) = B4.screen(c, "قيم الكفارات", "ITM-0515 · قيم من عندك ومصدر للصاع", "")
        col = cc
        reload()
        return sc
    }
}
