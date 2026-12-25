package com.daftari.app.build.blk4

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment

/** شاشات ٨٥–٨٧: المواريث · لوحة الأدوات · الحوارات */




/** ٨٧ — الحوارات (أربعة أنواع: تأكيد · إدخال نص · اختيار من قائمة · إشعار قصير) */
class B4Dialogs : Fragment() {
    private fun label(c: Context, col: LinearLayout, s: String) {
        col.addView(B4.text(ScopedPalette.b4(c), s, 12f, ScopedPalette.CREAM, bold = true).apply {
            gravity = Gravity.START; setPadding(0, B4.dp(c, 14), 0, 0)
        })
    }
    private fun actions(c: Context, card: LinearLayout, cancel: String, ok: String) {
        val r = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } }
        B4.addW(r, B4.button(ScopedPalette.b4(c), cancel, filled = false), 1f, 0)
        B4.addW(r, B4.button(ScopedPalette.b4(c), ok, filled = true), 1f, 8)
        card.addView(r)
    }
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, col) = B4.screen(ScopedPalette.b4(c), "الحوارات", "4 أنواع · كروت كريمية على خلفية عامة")
        label(c, col, "1 · تأكيد")
        val a = B4.card(ScopedPalette.b4(c), col)
        a.addView(B4.text(ScopedPalette.b4(c), "حذف كل البيانات؟", 17f, B4.ink(ScopedPalette.b4(c)), bold = true))
        a.addView(B4.text(ScopedPalette.b4(c), "هتتمسح الأذكار وعدّاد التسبيح ومواضع القراءة من الجهاز. مش ممكن الرجوع فيها.", 11.5f, B4.muted(ScopedPalette.b4(c))).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
        actions(c, a, "إلغاء", "حذف نهائي")
        label(c, col, "2 · إدخال نص")
        val b = B4.card(ScopedPalette.b4(c), col)
        b.addView(B4.text(ScopedPalette.b4(c), "اسم الملف", 17f, B4.ink(ScopedPalette.b4(c)), bold = true))
        b.addView(B4.text(ScopedPalette.b4(c), "الاسم يظهر في المكان اللي تختاره للحفظ", 11.5f, B4.muted(ScopedPalette.b4(c))).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
        b.addView(B4.text(ScopedPalette.b4(c), "daftari-backup", 14f, B4.ink(ScopedPalette.b4(c))).apply {
            background = B4.rounded(c, B4.cream(ScopedPalette.b4(c)), 12, B4.line(ScopedPalette.b4(c))); setPadding(B4.dp(c, 12), B4.dp(c, 12), B4.dp(c, 12), B4.dp(c, 12))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        })
        actions(c, b, "إلغاء", "حفظ")
        label(c, col, "3 · اختيار من قائمة")
        val d = B4.card(ScopedPalette.b4(c), col)
        d.addView(B4.text(ScopedPalette.b4(c), "اختر المدينة", 17f, B4.ink(ScopedPalette.b4(c)), bold = true))
        listOf("القاهرة" to true, "مكة المكرمة" to false, "الإسكندرية" to false).forEach {
            val r = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, 0) }
            r.addView(B4.text(ScopedPalette.b4(c), it.first, 14f, B4.ink(ScopedPalette.b4(c))), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(ScopedPalette.b4(c), if (it.second) "◉" else "○", 16f, if (it.second) B4.blue(ScopedPalette.b4(c)) else B4.muted(ScopedPalette.b4(c))))
            d.addView(r)
        }
        actions(c, d, "إلغاء", "تم")
        label(c, col, "4 · إشعار قصير")
        val n = B4.card(ScopedPalette.b4(c), col)
        val r = B4.hrow(c)
        r.addView(B4.text(ScopedPalette.b4(c), "تم التصدير", 16f, B4.ink(ScopedPalette.b4(c)), bold = true))
        r.addView(B4.circle(ScopedPalette.b4(c), "✓", 34, B4.blue(ScopedPalette.b4(c)), B4.emeraldInk(c)), LinearLayout.LayoutParams(B4.dp(c, 34), B4.dp(c, 34)).apply { marginStart = B4.dp(c, 10) })
        n.addView(r)
        n.addView(B4.text(ScopedPalette.b4(c), "الملف في المكان اللي اخترته", 11.5f, B4.muted(ScopedPalette.b4(c))))
        val okRow = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) } }
        okRow.addView(B4.button(ScopedPalette.b4(c), "حسناً"), LinearLayout.LayoutParams(B4.dp(c, 90), -2))
        n.addView(okRow)
        return sv
    }
}
