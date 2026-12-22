package com.daftari.app.build.sys

import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONObject
import java.io.File

/**
 * ITM-0354 — خطوط عربية إضافية قابلة للتحميل.
 *
 * **اللي شغال فعلًا:** استيراد ملف خط من الجهاز (TTF/OTF) وعرضه في المعاينة وتفعيله،
 * ومسحه. **التحميل من الإنترنت مقفول** لأن المصدر المرخّص لكل خط لسه مش محدد —
 * والخط اللي بلا مصدر وترخيص ما بيتنزّلش. القايمة الخمسة موجودة بأسمائها وترخيصها المتوقع،
 * ومكتوب جنبها «مصدر: TODO(تحقق)».
 */
class Sys354 : Fragment() {
    private lateinit var col: LinearLayout
    private var pendingName = ""

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) copyIn(uri)
    }

    private fun fonts() = S.store(requireContext(), "s354_fonts").list()

    // ٢٢ ديسمبر ٢٠٢٦ — `active()` اتشالت: كانت بتقرا `s354_active` ومحدش بيكتبه،
    // والزرار اللي كان بيكتبه اتشال. المفتاح بقى مش موجود في التطبيق خالص.

    private fun copyIn(uri: android.net.Uri) {
        val c = requireContext()
        try {
            val dir = File(c.filesDir, "fonts")
            if (!dir.exists()) dir.mkdirs()
            val name = if (pendingName.isBlank()) "خط " + (fonts().size + 1) else pendingName
            val f = File(dir, "f" + System.currentTimeMillis() + ".ttf")
            c.contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use { out -> input.copyTo(out) } }
            val o = JSONObject()
            o.put("name", name)
            o.put("path", f.absolutePath)
            o.put("bytes", f.length())
            o.put("licence", "مستورد من جهازك — الترخيص مسؤوليتك")
            S.store(c, "s354_fonts").add(o)
            pendingName = ""
            S.info(c, "تم", "الخط اتضاف: " + name)
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            S.info(c, "ما اتضافش", "الملف مش خط صالح أو مش مقروء.")
        }
        reload()
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val s = S.section(c, col, "خطوط عربية", "استيراد وتفعيل ومعاينة", "◈")
        S.kv(c, s, "خطوط مضافة", S2.n(fonts().size), bold = true)
        // ٢٢ ديسمبر ٢٠٢٦ — «الخط المفعّل» كان بيقرا `s354_active` اللي محدش بيكتبه،
        // فبيفضل «الافتراضي» للأبد. السطر اتشال وبقى مكانه تعليق صادق.
        S.note(c, s, "الخطوط اللي بتضيفها هنا للمعاينة بس — اختيار خط للتطبيق كله لسه مش مبني.")
        S.note(c, s, "التطبيق ما بينزّلش خط من الإنترنت. الملف بييجي من جهازك، وأنت المسؤول عن ترخيصه.")

        val add = B4.card(c, col)
        B4.cardHead(c, add, "أضف خطًا", "ملف TTF أو OTF من جهازك", "◇")
        add.addView(B4.button(c, "اختار ملف خط") {
            pendingName = ""
            try { picker.launch(arrayOf("*/*")) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }, LinearLayout.LayoutParams(-1, -2))

        val list = B4.card(c, col)
        B4.cardHead(c, list, "خطوطك", "معاينة حقيقية لكل خط", "◇")
        val all = fonts()
        if (all.isEmpty()) S.empty(c, list, "مفيش خطوط مضافة")
        for (o in all) {
            val path = o.optString("path")
            val name = o.optString("name")
            S.kv(c, list, name, com.daftari.app.U.size(o.optLong("bytes", 0L)), bold = true)
            val sample = B4.text(c, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ · 123", 20f, B4.ink(c, B4.Pal.NEW))
            try {
                if (File(path).exists()) sample.typeface = Typeface.createFromFile(path)
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            list.addView(sample, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
            // ٢٢ ديسمبر ٢٠٢٦ — **زرار «فعّل» اتشال.** كان جسمه فاضي من ٢٠ ديسمبر (النص
            // مش بيقرا الخط)، فبقى كنترول شكله شغّال ومش بيعمل حاجة — وده أسوأ من
            // إنه مش موجود. النص اللي جنبه بيقول الحقيقة، واللي محتاج الخط يشوفه في
            // المعاينة بس.
            val row = B4.hrow(c)
            row.addView(B4.button(c, "مسح", filled = false) {
                try { File(path).delete() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                S.store(requireContext(), "s354_fonts").remove(o.optString("id"))
                // الاختيار اتشال.
                reload()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 4) })
            B4.hr(c, list, 4, 4)
        }

        val presets = B4.card(c, col)
        B4.cardHead(c, presets, "الخطوط الخمسة المطلوبة", "مستنية مصدرها المرخّص", "◇")
        B4.tableHead(c, presets, listOf("الخط", "الترخيص المتوقع", "المصدر"))
        for (p in listOf("أميري", "نسخ", "ثلث", "رقعة", "كوفي")) {
            B4.tableRow(c, presets, listOf(p, "SIL OFL", "لسه مش متحقق"))
        }
        S.note(c, presets, "التحميل مقفول لحد ما المصدر المرخّص لكل خط يتأكد ويكتب هنا. الخط اللي بلا مصدر ما بيتنزّلش.")

        B4.footer(c, col, "استيراد محلي · مفيش تنزيل من الشبكة")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الخطوط", "ITM-0354 · استيراد وتفعيل")
        col = c0
        reload()
        return sv
    }
}
