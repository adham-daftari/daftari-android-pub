package com.daftari.app.build.sys

import android.animation.ValueAnimator
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0598 — الحركة: انتقالات ٢٠٠–٣٠٠ مللي بمنحنى واحد، وانتقال عنصر مشترك.
 *
 * اللي كان: انتقالات في `ToolBase` و`Ui`، بس المدد والمنحنيات مش موحّدة ولا مفروضة.
 * اللي هنا: [SysBEase] — المدد والمنحنى في مكان واحد، وكل حركة في الشاشة دي بتقرا منه.
 * وبيحترم `Prefs.reduceMotion`: لو المستخدم قافل الحركة، المدة بتصفر.
 */
object SysBEase {

    const val ENTER = 260
    const val EXIT = 200
    const val SHARED = 300

    /** منحنى واحد للتطبيق: خروج سريع ثم هدوء. */
    fun curve() = DecelerateInterpolator(1.6f)

    fun duration(c: Context, base: Int): Int {
        val reduce = try { S.prefs(c).reduceMotion } catch (e: Throwable) { false }
        return if (reduce) 0 else base
    }

    fun anim(c: Context, from: Float, to: Float, base: Int, onUpdate: (Float) -> Unit): ValueAnimator {
        val d = duration(c, base)
        val a = ValueAnimator.ofFloat(from, to)
        a.duration = d.toLong()
        a.interpolator = curve()
        a.addUpdateListener { onUpdate(it.animatedValue as Float) }
        a.start()
        return a
    }

    val spec: List<List<String>> = listOf(
        listOf("دخول شاشة", "260 مللي", "Decelerate 1.6"),
        listOf("خروج", "200 مللي", "Decelerate 1.6"),
        listOf("عنصر مشترك", "300 مللي", "Decelerate 1.6"),
        listOf("تقليل الحركة", "صفر", "الحركة بتتشال، الحالة بتتغيّر فورًا")
    )
}

class Itm598 : Fragment() {

    private lateinit var col: LinearLayout
    private var offset = 0f
    private var note = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (note.isNotBlank()) SB.banner(c, col, note, B4.ok(c))

        val reduce = try { S.prefs(c).reduceMotion } catch (e: Throwable) { false }
        SB.banner(c, col, if (reduce) "تقليل الحركة: مفعّل — المدد بتصفر" else "تقليل الحركة: مقفول — المدد 200–300", if (reduce) B4.gold(c) else B4.ok(c))

        val s = S.section(c, col, "المواصفات", "من الكود", "◷")
        B4.tableHead(c, s, listOf("الحركة", "المدة", "المنحنى"))
        for (r in SysBEase.spec) B4.tableRow(c, s, r)

        val d = S.section(c, col, "جرّب", "بطاقة بتتحرك", "▤")
        val card = B4.card(c, d, false)
        card.addView(B4.text(c, "البطاقة دي بتتحرك بالمنحنى الموحّد", 13f, B4.ink(c, B4.Pal.NEW)))
        card.translationX = offset
        SB.action(c, d, "حرّك", true) {
            SysBEase.anim(c, 0f, B4.dp(c, 40).toFloat(), SysBEase.ENTER) { v -> card.translationX = v }
            note = "المدة: " + SB.n(c, SysBEase.duration(c, SysBEase.ENTER).toLong()) + " مللي"
            reload()
        }

        val t = S.section(c, col, "الحد", "بصراحة", "⚑")
        S.note(c, t, "الشاشة دي بتفرض المواصفات على حركاتها هي. فرضها على انتقالات الشاشات الموجودة لسه ما اتعملش — ومش هعدّلها من غير ما أقرا سطور الانتقالات.")
        S.note(c, t, "المنحنى واحد: DecelerateInterpolator(1.6). لو كل شاشة اختارت منحنى، الإحساس يبقى متقطّع.")
        B4.footer(c, col, "200 · 260 · 300 · منحنى واحد")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الحركة والانتقالات", "مدد موحّدة ومنحنى واحد")
        col = c0; reload(); return sv
    }
}
