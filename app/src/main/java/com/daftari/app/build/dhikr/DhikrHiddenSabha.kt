package com.daftari.app.build.dhikr

import android.app.Dialog
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * DHIKR-12 — السبحة الخفية بأزرار الصوت والشاشة المعتمة.
 *
 * **اللي بيشتغل فعلًا:** شاشة معتمة (Dialog مليان الشاشة بخلفية داكنة) بتعدّ بأزرار الصوت
 * (عالي/واطي) من غير ما تفتح الشاشة على حد، باهتزاز لكل عدّة، وهدف تختاره، وضغطة طويلة
 * على الرقم بتقفل. العدّ محفوظ بين الفتحات.
 *
 * **ليه Dialog مش Activity:** أزرار الصوت بتروح للـActivity، والـDialog بيقدر يستهلكها
 * بـ`setOnKeyListener` ويرجّع true فيمنع تغيير صوت النظام. كده الإضافة كلها في ملف واحد
 * من غير مانيفست ولا Activity جديدة.
 *
 * **اللي ما بتعملهوش:** ما بتحفظش عدّاد منفصل لكل ذكر — العدّاد واحد (زي السبحة العادية).
 */
class DhikrHiddenSabha : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "السبحة الخفية", "أزرار الصوت بتعدّ والشاشة معتمة")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "السبحة الخفية", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "أزرار الصوت بتعدّ والشاشة معتمة", 11f, B2.SUB, center = true))

        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.statRow(ctx, "العدّ المحفوظ", DK.n(ctx, DK.i(ctx, "hsabha_n", 0)), big = true))
        card.addView(B2.statRow(ctx, "الهدف", DK.n(ctx, DK.i(ctx, "hsabha_t", 33))))
        val tRow = DK.hrow(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        }
        for (t in intArrayOf(33, 100, 0)) {
            DK.addW(tRow, B2.button(ctx, if (t == 0) "بلا هدف" else DK.n(ctx, t), primary = false) {
                DK.setI(ctx, "hsabha_t", t)
                build()
            }, 1f, if (t == 33) 0 else 6)
        }
        card.addView(tRow)

        col.addView(B2.button(ctx, "افتح الشاشة المعتمة") { openDim() }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })
        col.addView(B2.button(ctx, "صفّر العدّاد", primary = false) {
            DK.setI(ctx, "hsabha_n", 0)
            build()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 6)
            }
        })

        col.addView(B2.section(ctx, "إزاي تشتغل", onDark = true))
        val hCard = B2.card(ctx, 12, 12, 14)
        col.addView(hCard)
        listOf(
            "زرار الصوت + أو − = عدّة واحدة (واهتزاز خفيف).",
            "زرار الصوت مش بيغيّر صوت النظام وإنت جوه الشاشة المعتمة.",
            "ضغطة طويلة على الرقم بتقفل الشاشة المعتمة.",
            "العدّ محفوظ، وبيترجع له في المرة الجاية."
        ).forEach { hCard.addView(B2.row(ctx, GlyphKind.VIBRATE, it, "")) }

        col.addView(B2.note(ctx, "مفيش ذكر معروض في الشاشة المعتمة — عدّاد صامت. الذكر اللي بتقوله إنت اللي تختاره."))
    }

    private fun openDim() {
        val ctx = ctx0
        val dlg = Dialog(ctx)
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(0xF0000000.toInt())
            setPadding(B2.dp(ctx, 24), B2.dp(ctx, 24), B2.dp(ctx, 24), B2.dp(ctx, 24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val num = TextView(ctx).apply {
            text = DK.n(ctx, DK.i(ctx, "hsabha_n", 0))
            textSize = 92f
            setTextColor(0xFFF8F1E0.toInt())
            gravity = Gravity.CENTER
            typeface = B2.cairo(ctx, true)
        }
        val hint = TextView(ctx).apply {
            text = "زرار الصوت يعدّ · ضغطة طويلة تقفل"
            textSize = 12f
            setTextColor(0x88F8F1E0.toInt())
            gravity = Gravity.CENTER
        }
        box.addView(num)
        box.addView(hint, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B2.dp(ctx, 18) })

        var lastAt = 0L
        fun bump() {
            val now = System.currentTimeMillis()
            if (now - lastAt < 120) return
            lastAt = now
            val n = DK.i(ctx, "hsabha_n", 0) + 1
            DK.setI(ctx, "hsabha_n", n)
            num.text = DK.n(ctx, n)
            try {
                val v = ctx.getSystemService(Vibrator::class.java)
                v?.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE))
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            val target = DK.i(ctx, "hsabha_t", 0)
            if (target > 0 && n >= target) {
                try {
                    val v = ctx.getSystemService(Vibrator::class.java)
                    v?.vibrate(VibrationEffect.createOneShot(350, VibrationEffect.DEFAULT_AMPLITUDE))
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }
        }

        num.setOnLongClickListener { dlg.dismiss(); build(); true }
        dlg.setOnKeyListener { _, code, e ->
            if (e.action == KeyEvent.ACTION_DOWN && (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN)) {
                bump()
                true
            } else false
        }
        dlg.setContentView(box)
        dlg.setOnDismissListener { build() }
        dlg.show()
        dlg.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }
}
