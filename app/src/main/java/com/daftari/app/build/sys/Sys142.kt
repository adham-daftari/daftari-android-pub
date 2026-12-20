package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-142 — إقلاع أسرع بملفات Baseline Profiles.
 *
 * الملف نفسه بيتولّد وقت البناء (مش من الشاشة)، فالشاشة بتتحقق من وجوده في حزمة التطبيق
 * فعلًا وبتقول النتيجة بصراحة — «موجود» أو «غائب» — بدل ما تدّعي إن الإقلاع اتحسّن.
 */
class Sys142 : Fragment() {
    private lateinit var col: LinearLayout

    private fun has(c: Context, path: String): Boolean = try {
        val s = c.assets.open(path); s.close(); true
    } catch (e: Throwable) { false }

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val prof = has(c, "dexopt/baseline.prof")
        val profm = has(c, "dexopt/baseline.profm")

        val s = S.section(c, col, "ملف Baseline Profile", "جوه حزمة التطبيق", "◈")
        S.kv(c, s, "baseline.prof", if (prof) "موجود" else "غائب", bold = true,
            color = if (prof) B4.ok(c) else B4.bad(c))
        S.kv(c, s, "baseline.profm", if (profm) "موجود" else "غائب", bold = true,
            color = if (profm) B4.ok(c) else B4.muted(c, B4.Pal.NEW))
        S.kv(c, s, "الحكم", if (prof) "التطبيق شايل ملف تعريف" else "مفيش ملف تعريف في الحزمة دي",
            bold = true, color = if (prof) B4.ok(c) else B4.bad(c))
        s.addView(B4.button(c, "افحص تاني", filled = false) { reload() }
            .apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } })

        val w = S.section(c, col, "إيه اللي بيعمله", "شرح بلا وعود", "◉")
        S.note(c, w, "ملف التعريف بيقول لنظام أندرويد أي أكواد تتترجم مسبقًا وقت التثبيت، فالشاشات الأولى بتفتح من غير ترجمة وقت التشغيل. المكسب بيقيسه الباني على جهاز حقيقي.")
        S.note(c, w, "الملف بيتولّد من البناء (وحدة macrobenchmark + إعداد البناء)، ومش حاجة الشاشة تقدر تولّدها. الشاشة بتتحقق من وجوده في الحزمة وخلاص.")
        S.kv(c, w, "الفحص", "قراءة الأصل من الحزمة (assets/dexopt)")

        val n = S.section(c, col, "لو الملف غايب", "اللي محتاج يتعمل في البناء", "▤")
        S.kv(c, n, "الخطوة", "إضافة مكوّل baselineprofile وإعداد البناء")
        S.kv(c, n, "المكان", "وحدة البناء (مش شاشة)")
        S.note(c, n, "الشاشة دي بتتحقق وتقول الحقيقة. توليد الملف نفسه شغل البناء.")
        B4.footer(c, col, "تحقق حقيقي من محتوى الحزمة — مفيش تقدير")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "إقلاع أسرع", "SYS-142 · ملفات Baseline Profiles")
        col = c0; reload(); return sv
    }
}
