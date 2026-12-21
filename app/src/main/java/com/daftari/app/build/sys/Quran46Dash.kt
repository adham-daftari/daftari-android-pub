package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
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

    /**
     * ٢١ ديسمبر ٢٠٢٦ — **٢٥ ثانية شاشة فاضية، مقيسة.**
     * الجولة صوّرت الشاشة عند ٧ ثواني: كحلي فاضي بلا شجرة UI، و`uiautomator dump` فشل.
     * عند ٢٥ ثانية: `texts=41` وصفر `FATAL` في اللوج — يعني بطء مش كراش.
     * السبب: `QKit.allWords` بيعدّ **كل كلمات المصحف** + ٢٤ `QuranDb.search`، وكلهم كانوا
     * جوّه `onCreateView` على الـUI thread.
     * بقى: سطر «بيتحسب…» بيقول بيحسب إيه بيظهر فورًا، والحساب على ثريد لوحده، والرسم
     * بيرجع للـUI بعد ما يخلص.
     */
    private fun start() {
        val c = requireContext()
        if (!QKit.available(c)) {
            val s = S.section(c, col, "لوحات الإحصاء", "قاعدة المصحف مش في الحزمة", "▤")
            S.empty(c, s, "كل لوحة هنا بتتحسب من قاعدة نص المصحف — مفيش لوحة محفوظة.")
            B4.footer(c, col, "أول ما القاعدة تتحط، اللوحات هتظهر")
            return
        }
        val loading = B4.text(c, "بيتحسب… بيعدّ كلمات المصحف كلها من القاعدة، وبيدوّر على أسماء الأنبياء ٢٤ اسم. أول فتح ممكن ياخد ثواني — مفيش حاجة محتاجة منك.",
            12f, B4.muted(c, B4.Pal.NEW)).apply { setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 8)) }
        col.addView(loading)
        Thread({
            val words = try { QKit.allWords(c) } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
            val freq = HashMap<String, Int>()
            words.forEach { w -> freq[w] = (freq[w] ?: 0) + 1 }
            val counts = prophets.map { name ->
                val n = try { QuranDb.search(c, QuranDb.normalize(name)).size } catch (e: Throwable) { 0 }
                name to n
            }.sortedByDescending { it.second }
            col.post {
                try {
                    loading.visibility = View.GONE
                    drawFreq(c, freq)
                    drawProphets(c, counts)
                    drawTodo(c)
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
        }, "quran46-dash").start()
    }

    private fun drawFreq(c: android.content.Context, freq: HashMap<String, Int>) {
        val s = S.section(c, col, "أكثر 15 كلمة", "بعد تجريد التشكيل", "▦")
        freq.entries.sortedByDescending { it.value }.take(15).forEach { (w, n) ->
            val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4)) }
            row.addView(B4.text(c, w, 14f, B4.ink(c, B4.Pal.NEW), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.goldPill(c, SA.d(c, n.toString())))
            s.addView(row)
        }
        S.note(c, s, "العدّ على الكلمات زي ما هي في النص بعد تجريد التشكيل — مش على الجذور. لو عايز الجذور، ده محتاج جدول جذور مرخّص.")
    }

    private fun drawProphets(c: android.content.Context, counts: List<Pair<String, Int>>) {
        val p = S.section(c, col, "ذكر الأنبياء", "عدد المواضع بالبحث في النص", "◉")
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
    }

    private fun drawTodo(c: android.content.Context) {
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
        col = c0; start(); return sv
    }
}
