package com.daftari.app.build.sys

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.quran.QuranDb
import org.json.JSONObject

/**
 * ITM-0531 — جداول برايل العربي للقرآن.
 *
 * **الحالة: جزئي.** التطبيق **مش بيحوّل حروف بنفسه**. مفيش جدول برايل مرخّص في الشجرة،
 * ومش هخترع تحويل حروف.
 *
 * اللي بتعمله الشاشة: بتاخد جدول انت اللي بتجيبه (JSON: حرف ← خلايا برايل)، بتتحقق من شكله،
 * بتحسب تغطيته على حروف الآية، وبتحوّل بيه. من غير جدول مفيش تحويل خالص.
 */
class Quran53Braille : Fragment() {
    private lateinit var col: LinearLayout
    private var sura = 1
    private var ayah = 1

    private fun table(): JSONObject? = try {
        val raw = SA.s(requireContext(), "br.table", "")
        if (raw.isBlank()) null else JSONObject(raw)
    } catch (e: Throwable) { null }

    private fun text(s: Int, a: Int): String = try {
        QuranDb.ayahs(requireContext(), s).firstOrNull { it.first == a }?.second ?: ""
    } catch (e: Throwable) { "" }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val t = table()

        val s0 = S.section(c, col, "الحالة", if (t == null) "جزئي — مفيش جدول مرخّص" else "فيه جدول محفوظ", "⠿")
        if (t == null) {
            S.note(c, s0, "التطبيق مش بيحوّل حروف عربي لبرايل من نفسه. التحويل محتاج جدول برايل عربي بمصدر مرخّص (زي World Braille Usage)، والجدول ده مش موجود في الشجرة.")
            S.note(c, s0, "عشان كده البند مسجّل «جزئي»: الشاشة موجودة، والتحويل نفسه مستني الجدول.")
        } else {
            S.kv(c, s0, "عدد المدخلات", SA.d(c, t.length().toString()), true)
        }

        val s1 = S.section(c, col, "اللي الجدول لازم يغطيه", "", "≡")
        S.kv(c, s1, "الحروف", "28 حرف عربي")
        S.kv(c, s1, "الحركات", "فتحة، ضمة، كسرة، سكون، شدة، تنوين")
        S.kv(c, s1, "علامات", "الهمزات والألف المقصورة والتاء المربوطة")
        S.kv(c, s1, "الأرقام والوقف", "الأرقام وعلامات الوقف المستخدمة في المصحف")
        S.note(c, s1, "لو الجدول مش مغطي حرف موجود في الآية، الشاشة بتقول كام حرف مش مغطى — ومش بتخمّن بديل.")

        val s2 = S.section(c, col, "الجدول", "JSON: {\"ا\":\"⠁\", …}", "⇩")
        s2.addView(B4.button(c, "الصق جدول مرخّص", true) {
            S.ask(c, "جدول برايل", listOf("JSON" to (t?.toString() ?: ""))) { v ->
                val raw = v.getOrElse(0) { "" }.trim()
                try {
                    val o = JSONObject(raw)
                    if (o.length() == 0) { S.note(c, col, "الجدول فاضي."); return@ask }
                    SA.setS(c, "br.table", o.toString())
                    S.note(c, col, "اتحفظ: " + SA.d(c, o.length().toString()) + " مدخل. المسؤولية إن الجدول مرخّص لك.")
                    reload()
                } catch (e: Throwable) {
                    S.note(c, col, "مش JSON صالح: " + (e.message ?: "خطأ").take(70))
                }
            }
        })
        if (t != null) s2.addView(B4.button(c, "امسح الجدول", false) { SA.setS(c, "br.table", ""); reload() })

        val s3 = S.section(c, col, "جرّب على آية", QKit.suraName(sura) + " · آية " + SA.d(c, ayah.toString()), "⠁")
        s3.addView(SA.chips(c, listOf("الفاتحة", "الإخلاص", "الكوثر"), -1) { i -> sura = listOf(1, 112, 108)[i]; ayah = 1; reload() })
        s3.addView(B4.button(c, "آية تانية", false) {
            val n = try { QuranDb.ayahCount(c, sura) } catch (e: Throwable) { 1 }
            ayah = if (ayah < n) ayah + 1 else 1; reload()
        })
        val raw = text(sura, ayah)
        if (raw.isBlank()) {
            S.note(c, s3, "الآية مش موجودة في القاعدة.")
        } else if (t == null) {
            S.note(c, s3, "مفيش جدول، فمفيش تحويل. النص الأصلي: " + raw.take(60) + "…")
        } else {
            val sb = StringBuilder(); var missing = 0
            for (ch in raw) {
                if (ch == ' ') { sb.append(' '); continue }
                val cell = t.optString(ch.toString(), "")
                if (cell.isBlank()) { missing++; sb.append('·') } else sb.append(cell)
            }
            S.kv(c, s3, "التحويل", sb.toString()) // digits-ok: خلايا برايل من الجدول مش أرقام — تحويل الأرقام فيها يفسد الخلايا
            S.kv(c, s3, "حروف مش مغطاة", SA.d(c, missing.toString()), true, if (missing > 0) B4.bad(c) else B4.ok(c))
        }

        B4.footer(c, col, "من غير جدول مرخّص مفيش تحويل. التطبيق مش بيخترع خلايا برايل ولا بيدّعي إنه بيعرف الجدول العربي.")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val c = requireContext()
        val (sc, cc) = B4.screen(c, "جداول برايل العربي", "ITM-0531 · جزئي: مستني جدول مرخّص", "")
        col = cc
        reload()
        return sc
    }
}
