package com.daftari.app.build.sys

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0493 — قلب الصفحات بأزرار الصوت أو بمثبّت بلوتوث أو بلمسة.
 *
 * **اللي شغال:** الشاشة بتاخد أزرار الصوت (عالي/واطي) وهي في المقدمة، واللمس على نص
 * الشاشة بيقلب. **مثبّتات البلوتوث** أغلبها بتبعت نفس مفاتيح أزرار الصوت، فبتشتغل من غير
 * كود خاص — وده مكتوب صريح بدل ما أدّعي دعم أجهزة مش متجربة.
 */
class Sys493 : Fragment() {
    private lateinit var col: LinearLayout
    private var page = 1
    private var lastAction = ""

    private fun turn(delta: Int) {
        page = (page + delta).coerceAtLeast(1)
        lastAction = if (delta > 0) "الصفحة اللي بعدها" else "الصفحة اللي قبلها"
        reload()
    }

    private fun reload() {
        val c = requireContext()
        col.removeAllViews()
        val p = S.prefs(c)
        val volOn = p.getBool("s493_vol", true)
        val tapOn = p.getBool("s493_tap", true)

        val s = S.section(c, col, "قلب الصفحات", "أزرار الصوت · بلوتوث · لمسة", "◈")
        S.kv(c, s, "الصفحة الحالية", S2.n(page), bold = true)
        S.kv(c, s, "آخر حركة", if (lastAction.isBlank()) "لا شيء" else lastAction, bold = true)
        S.note(c, s, "أزرار الصوت شغالة والشاشة في المقدمة. مثبّت البلوتوث بيبعت غالبًا نفس المفاتيح — جرّبه، ولو ما اشتغلش يبقى بيبعت مفاتيح تانية.")

        val opts = B4.card(c, col)
        B4.cardHead(c, opts, "الاختيارات", "اللي يريحك", "◇")
        S2.toggleRow(c, opts, "أزرار الصوت", "عالي = بعدها · واطي = قبلها", volOn) {
            p.putBool("s493_vol", it); reload()
        }
        S2.toggleRow(c, opts, "اللمس", "لمسة على الشاشة = بعدها", tapOn) {
            p.putBool("s493_tap", it); reload()
        }

        val test = B4.card(c, col)
        B4.cardHead(c, test, "جرّب", "لمسة أو زر صوت", "◆")
        val zone = B4.text(c, "صفحة " + S2.n(page) + "\n\n(المس هنا للقلب)", 22f, B4.ink(c, B4.Pal.NEW), bold = true)
        zone.gravity = android.view.Gravity.CENTER
        zone.setPadding(0, B4.dp(c, 30), 0, B4.dp(c, 30))
        zone.background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 14)
        zone.isClickable = true
        zone.isFocusableInTouchMode = true
        zone.setOnClickListener { if (tapOn) turn(1) }
        zone.setOnKeyListener { _, code, ev ->
            if (ev.action == KeyEvent.ACTION_DOWN && volOn && (code == KeyEvent.KEYCODE_VOLUME_DOWN || code == KeyEvent.KEYCODE_VOLUME_UP)) {
                turn(if (code == KeyEvent.KEYCODE_VOLUME_DOWN) 1 else -1)
                true
            } else false
        }
        test.addView(zone, LinearLayout.LayoutParams(-1, -2))
        zone.requestFocus()

        val row = B4.hrow(c)
        row.addView(B4.button(c, "اللي قبلها", filled = false) { turn(-1) }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(B4.button(c, "اللي بعدها") { turn(1) }, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        B4.footer(c, col, "مفاتيح الصوت + لمس · بلا مكتبة زيادة")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "قلب الصفحات", "ITM-0493 · صوت ولمس")
        col = c0
        reload()
        return sv
    }
}
