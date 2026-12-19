package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0249 — الاستدامة والمساهمة.
 *
 * الشاشة بتقول الحقيقة عن التطبيق من ملفات البناء نفسها (مفيش مكتبات تحليلات في
 * الاعتماديات، والبيانات محلية)، وبتورّي طرق مساهمة **بلا أي دفع ولا تبرع داخل التطبيق**.
 */
class Itm0249 : Fragment() {
    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val s = S.section(c, col, "استدامة التطبيق", "ليه بيفضل شغال", "◉")
        S.kv(c, s, "البيانات", "على جهازك — مفيش حساب ولا خادم", bold = true)
        S.kv(c, s, "التحليلات", "مفيش مكتبة تحليلات في اعتماديات البناء", bold = true, color = B4.ok(c))
        S.kv(c, s, "الإنترنت", "محتاج للتنزيل والتحديث بس، والباقي شغال أوفلاين", bold = true)
        S.kv(c, s, "الإعلانات", "مفيش إعلانات ولا شراء داخل التطبيق", bold = true)
        S.note(c, s, "الكلام ده مطابق لملفات البناء في الشجرة (مفيش Firebase ولا Crashlytics ولا أي SDK تحليلات). لو اتضافت مكتبة بعدين، السطر ده لازم يتغيّر معاها.")

        val w = S.section(c, col, "طرق المساهمة", "بلا فلوس", "＋")
        listOf(
            "صحّح خطأ في نص أو مصدر — من شاشة «التصحيحات»",
            "راجع محتوى في تخصصك — من شاشة «سجل المراجعين»",
            "ترجم واجهة أو نصًا — ملف الترجمة هو المصدر",
            "صمّم زخرفة هندسية — بلا صور ولا كائنات حية",
            "بلّغ عن عطل — من شاشة «سجل الأعطال»"
        ).forEach { S.kv(c, w, it.substringBefore(" —"), it.substringAfter(" — ")) }
        S.note(c, w, "مفيش زر تبرع ولا اشتراك. التطبيق مجاني بالكامل، والمساهمة شغل مش فلوس.")

        val d = S.section(c, col, "الاستدامة", "توفير بلا وعود", "▤")
        S.kv(c, d, "الحجم", "البناء بيشيل ملفات المحتوى اللي بتحتاجها بس")
        S.kv(c, d, "البطارية", "الاستيقاظ بتوقيت الصلوات، وشاشة «ميزانية البطارية» بتوريك التقدير")
        S.kv(c, d, "التخزين", "مركز التنزيلات بيوريك المساحة قبل أي تنزيل")
        S.note(c, d, "أرقام الحجم والاستهلاك الفعلية بتتقاس على جهاز حقيقي، مش من الشاشة.")
        B4.footer(c, col, "المساهمة شغل: تصحيح ومراجعة وترجمة وتصميم")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الاستدامة والمساهمة", "ITM-0249 · بلا تبرعات")
        col = c0; reload(); return sv
    }
}
