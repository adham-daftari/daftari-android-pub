package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import com.daftari.app.quran.QuranDb

/**
 * ITM-0462 — لوحات إحصاء القرآن.
 *
 * كل اللوحات محسوبة من `quran.db`: أكثر الكلمات تكرارًا، ومواضع ذكر الأنبياء بالبحث
 * في النص المخزّن. **اللي مفيش له بيانات في القاعدة بيتقال عليه TODO(مصدر)** — زي
 * توزيع المكي والمدني وخريطة الأسماء الحسنى (محتاجين جدول مصدره).
 */
class Quran46Dash : Fragment() {
    private lateinit var col: LinearLayout

    private val prophets = listOf("آدم", "نوح", "هود", "صالح", "إبراهيم", "لوط", "إسماعيل", "إسحاق",
        "يعقوب", "يوسف", "أيوب", "شعيب", "موسى", "هارون", "داود", "سليمان", "يونس", "زكريا", "يحيى",
        "عيسى", "إلياس", "اليسع", "ذو الكفل", "محمد")

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (!QKit.available(c)) {
            val s = S.section(c, col, "لوحات الإحصاء", "قاعدة المصحف مش في الحزمة", "▤")
            S.empty(c, s, "كل لوحة هنا بتتحسب من قاعدة نص المصحف — مفيش لوحة محفوظة.")
            B4.footer(c, col, "أول ما القاعدة تتحط، اللوحات هتظهر")
            return
        }

        val words = QKit.allWords(c)
        val freq = HashMap<String, Int>()
        words.forEach { w -> freq[w] = (freq[w] ?: 0) + 1 }

        val s = S.section(c, col, "أكثر 15 كلمة", "بعد تجريد التشكيل", "▦")
        freq.entries.sortedByDescending { it.value }.take(15).forEach { (w, n) ->
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4)) }
            row.addView(B4.text(c, w, 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.goldPill(c, SA.d(c, n.toString())))
            s.addView(row)
        }
        S.note(c, s, "العدّ على الكلمات زي ما هي في النص بعد تجريد التشكيل — مش على الجذور. لو عايز الجذور، ده محتاج جدول جذور مرخّص.")

        val p = S.section(c, col, "ذكر الأنبياء", "عدد المواضع بالبحث في النص", "◉")
        val counts = prophets.map { name ->
            val n = try { QuranDb.search(c, QuranDb.normalize(name)).size } catch (e: Throwable) { 0 }
            name to n
        }.sortedByDescending { it.second }
        val max = counts.maxOfOrNull { it.second } ?: 1
        counts.forEach { (name, n) ->
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4)) }
            row.addView(B4.text(c, name, 13f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.goldPill(c, SA.d(c, n.toString())))
            p.addView(row)
            p.addView(B4.bar(c, n.toFloat() / max.coerceAtLeast(1), 3).apply {
                layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 3)).apply { bottomMargin = B4.dp(c, 3) }
            })
        }
        S.note(c, p, "العدد ده «مواضع فيها الاسم» من بحث النص، ومش بالضرورة عدد مرات الذكر بالمعنى — الاسم ممكن يجي في آية واحدة أكتر من مرة. البحث بيرجع 60 نتيجة كحد أقصى، فالأرقام الكبيرة قد تكون مقطوعة.")

        val t = S.section(c, col, "لوحات محتاجة مصدر", "مش هخترع أرقام", "⚠")
        S.kv(c, t, "توزيع المكي والمدني", "لسه محتاج جدول بمصدره")
        S.kv(c, t, "خريطة ورود الأسماء الحسنى", "لسه محتاجة قايمة الأسماء بمصدرها")
        S.kv(c, t, "توزيع الجذور", "لسه محتاج جدول جذور مرخّص")
        S.kv(c, t, "عدد حروف كل سورة", "متاح في «إحصاءات القرآن» (محسوب من القاعدة)")
        B4.footer(c, col, "اللي بيتحسب من القاعدة معروض، واللي محتاج جدول مصدره مسجّل")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "لوحات القرآن", "ITM-0462 · تكرار وأسماء")
        col = c0; reload(); return sv
    }
}
