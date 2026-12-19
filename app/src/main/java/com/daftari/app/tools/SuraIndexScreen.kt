package com.daftari.app.tools

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.quran.MushafFragment
import com.daftari.app.quran.QuranDb
import com.daftari.app.ui.design.Sys
import java.time.LocalDate

/**
 * فهرس السور (تصميم ٢٩) على نظام الشكل المعتمد.
 *
 * كل رقم على الشاشة بيتحسب من بيانات المصحف المضمّنة:
 * عدد السور من `SURA_NAMES`، وعدد الآيات من `SURA_AYAH_COUNTS`، ورقم الصفحة من فهرس Tanzil.
 * مفيش رقم مكتوب بالإيد — «١١٤ سورة · ٦٢٣٦ آية» مقروءين من الملف.
 *
 * **ناقص عن التصميم:** شرائح «مكية · ٨٦» و«مدنية · ٢٨» — بيانات المصحف المضمّنة مفيهاش
 * نوع السورة (مكية/مدنية)، فمش هرسم رقم مش موجود في الداتا. الشريحة الوحيدة المعروضة
 * «الكل · ١١٤» وهي محسوبة. لو الداتا اتضاف لها النوع، الشرائح ترجع.
 */
class SuraIndexScreen : ToolScreen() {
    override val screenTitle = "فهرس السور"

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        val prefs = Prefs(ctx)
        val ar = prefs.arabicDigits

        // الخلفية الكحلية والحشو زي كل الشاشات على النظام.
        // `col.removeAllViews()` بتشيل عنوان `ToolScreen` الأساسي والزخرفة بتاعته،
        // لأن الشاشة دي ليها هيدر التصميم بتاعها (عنوان + سطر أرقام + تاريخ).
        col.removeAllViews()
        Sys.paintScreen(col)
        (col.parent as? android.view.View)?.let { Sys.paintScreen(it) }
        col.setPadding(Sys.dp(ctx, 15), Sys.dp(ctx, 6), Sys.dp(ctx, 15), Sys.dp(ctx, 20))

        val totalAyahs = QuranDb.SURA_AYAH_COUNTS.sum()
        col.addView(
            Sys.header(
                ctx, "فهرس السور",
                U.digits("${QuranDb.SURA_NAMES.size}", ar) + " سورة · " + U.digits("$totalAyahs", ar) + " آية"
            )
        )
        col.addView(Sys.text(ctx, headerDate(prefs), 9.5f, Sys.SUB, gravity = Gravity.CENTER).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Sys.dp(ctx, 3) }
        })

        val pages: List<Int> = try {
            val starts = MushafFragment.loadStarts(ctx)
            (1..114).map { s ->
                val idx = starts.indexOfFirst { it.first == s }
                if (idx >= 0) idx + 1 else 1
            }
        } catch (e: Throwable) { CrashGuard.log(e); List(114) { 1 } }

        // شريحة واحدة: «الكل · ١١٤» — محسوبة، مش مكتوبة.
        val chips = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Sys.dp(ctx, 4) }
        }
        chips.addView(Sys.pill(ctx, "الكل · " + U.digits("${QuranDb.SURA_NAMES.size}", ar), true))
        col.addView(chips)

        val list = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = Sys.dp(ctx, 10) }
        }
        col.addView(Sys.searchField(ctx, "ابحث باسم السورة أو رقمها") { q -> fill(ctx, list, q, pages, prefs, ar) })
        col.addView(list)
        fill(ctx, list, "", pages, prefs, ar)
    }

    /** اسم اليوم + الهجري + المدينة — نفس صيغة كل الشاشات. */
    private fun headerDate(prefs: Prefs): String {
        val ar = prefs.arabicDigits
        val today = LocalDate.now()
        val h = try { U.hijri(today, ar) } catch (e: Throwable) { "" }
        val days = arrayOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")
        val dayName = try { days[today.dayOfWeek.value - 1] } catch (e: Throwable) { "" }
        val city = prefs.cityName.ifBlank { "" }
        val head = if (dayName.isBlank()) h else "$dayName $h"
        return if (city.isBlank()) head else "$head · $city"
    }

    private fun fill(
        ctx: Context,
        list: LinearLayout,
        q: String,
        pages: List<Int>,
        prefs: Prefs,
        ar: Boolean
    ) {
        list.removeAllViews()
        val rows = ArrayList<android.view.View>(114)
        val query = q.trim()
        for (s in 1..114) {
            val name = QuranDb.SURA_NAMES[s - 1]
            val numText = U.digits("$s", ar)
            if (query.isNotEmpty() && !com.daftari.app.library.SearchText.matches(name, query) && numText != query && "$s" != query) continue
            rows.add(
                Sys.creamRow(
                    ctx,
                    badge = numText,
                    title = name,
                    sub = U.digits("${QuranDb.SURA_AYAH_COUNTS[s - 1]}", ar) + " آية · ص " +
                        U.digits("${pages[s - 1]}", ar)
                ) {
                    try {
                        parentFragmentManager.beginTransaction()
                            .replace(com.daftari.app.R.id.container, MushafFragment.new(pages[s - 1]))
                            .addToBackStack("unit").commit()
                    } catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, "تعذّر فتح المصحف.") }
                }
            )
        }
        if (rows.isEmpty()) {
            list.addView(Sys.text(ctx, "مفيش سورة بالاسم ده.", 12f, Sys.SUB, gravity = Gravity.CENTER).apply {
                setPadding(0, Sys.dp(ctx, 16), 0, Sys.dp(ctx, 16))
            })
            return
        }
        list.addView(Sys.cardOfRows(ctx, rows))
    }
}
