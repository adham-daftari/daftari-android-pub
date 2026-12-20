package com.daftari.app.build.sys

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import androidx.transition.ChangeBounds
import androidx.transition.TransitionManager
import com.daftari.app.build.blk4.B4

/**
 * SYS-124 — انتقالات البوابة بعناصر مشتركة.
 *
 * اللي كان: `setTransition(FADE)` — تلاشي بس، فالعنصر بيختفي وبيظهر تاني في مكان
 * تاني. اللي هنا: `ChangeBounds` حقيقي بيمسك نفس العنصر وينقله من مكانه لمكانه
 * الجديد (حجم + موضع) في مدة واحدة — وده أساس «العنصر المشترك».
 *
 * الشاشة بتجرّبه قدامك: بطاقة بتكبر وبتصغر بنفس العنصر. المدة من `SysBMotion`
 * عشان «تقليل الحركة» توقفها.
 */
object SysBTransitions {

    /** غلاف واحد: أي تغيير في التخطيط جواه بيتحرك بدل ما يقفز. */
    fun shared(root: ViewGroup, block: () -> Unit) {
        try {
            val t = ChangeBounds()
            t.duration = SysBMotion.dur(root.context, 240).toLong()
            TransitionManager.beginDelayedTransition(root, t)
        } catch (e: Throwable) { }
        block()
    }
}

class Sys124 : Fragment() {

    private lateinit var col: LinearLayout
    private var big = false

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        SB.banner(c, col, "نفس العنصر بيتنقل ويتغيّر حجمه — مش عنصر بيختفي وعنصر بيظهر", B4.blue(c, B4.Pal.NEW))

        val s = S.section(c, col, "تجربة", "اضغط البطاقة", "▦")
        val stage = FrameLayout(c).apply {
            layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 240))
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 16)
        }
        val card = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = B4.rounded(c, B4.goldFill(c), 14)
            setPadding(B4.dp(c, 12), B4.dp(c, 10), B4.dp(c, 12), B4.dp(c, 10))
            isClickable = true
        }
        card.addView(B4.text(c, "بطاقة الباب", 13f, B4.ink(c, B4.Pal.NEW), bold = true))
        val sub = B4.text(c, if (big) "كبيرة — اضغط ترجع" else "صغيرة — اضغط تكبر", 10.5f, B4.ink(c, B4.Pal.NEW))
        card.addView(sub)
        fun place(b: Boolean) {
            card.layoutParams = FrameLayout.LayoutParams(
                if (b) -1 else B4.dp(c, 150),
                if (b) B4.dp(c, 180) else B4.dp(c, 64)
            ).apply {
                gravity = if (b) Gravity.CENTER else Gravity.TOP or Gravity.START
                setMargins(B4.dp(c, 12), B4.dp(c, 12), B4.dp(c, 12), B4.dp(c, 12))
            }
        }
        place(big)
        card.setOnClickListener {
            SysBTransitions.shared(stage) {
                big = !big
                place(big)
                sub.text = if (big) "كبيرة — اضغط ترجع" else "صغيرة — اضغط تكبر"
            }
        }
        stage.addView(card)
        s.addView(stage)
        S.note(c, s, "الحركة بتستخدم ChangeBounds: بيقيس حدود العنصر قبل وبعد وبيحرّك بينهم. المدة = " + SB.n(c, SysBMotion.dur(c, 240).toLong()) + " ms من درجة الحركة.")

        val api = S.section(c, col, "الاستخدام", "سطر واحد", "⌘")
        S.note(c, api, "SysBTransitions.shared(container) { …غيّر التخطيط… } — أي تغيير جوه البلوك بيتحرك بحدود مشتركة بدل ما يقفز.")
        S.note(c, api, "الانتقال بين شاشتين (مش جوّه شاشة) محتاج ربط في نقطة التنقل، وهي مش في الشاشة دي. الانتقال ده لسه مش موصول.")

        val r = S.section(c, col, "ليه العنصر المشترك مهم", "الفرق اللي المستخدم بيحسّه", "◧")
        S.note(c, r, "التلاشي بيقول «شاشة جديدة». العنصر المشترك بيقول «نفس الحاجة، اتوسّعت». التاني هو اللي بيمنع الإحساس إن التطبيق بيرمي الشاشة ويفتح غيرها.")
        B4.footer(c, col, "ChangeBounds حقيقي — والمدة من درجة الحركة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "انتقال بعنصر مشترك", "ChangeBounds · نفس العنصر بيتنقل")
        col = c0; reload(); return sv
    }
}
