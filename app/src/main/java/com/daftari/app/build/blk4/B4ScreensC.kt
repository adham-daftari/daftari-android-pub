package com.daftari.app.build.blk4

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment

/** شاشات ٩٠–٩٣: قارئ السورة · الأذكار · الموقع · فهرس السور */


/** ٩١ — الأذكار (حالة بلا إنترنت) */
class B4Adhkar : Fragment() {
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, col) = B4.screen(c, "الأذكار", "أذكار اليوم والليلة")
        B4.spacer(c, col, 90)
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = B4.dashed(c, B4.navy(c, B4.Pal.NEW))
            setPadding(B4.dp(c, 16), B4.dp(c, 26), B4.dp(c, 16), B4.dp(c, 26))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        box.addView(B4.circle(c, "≋", 54), LinearLayout.LayoutParams(B4.dp(c, 54), B4.dp(c, 54)))
        box.addView(B4.text(c, "لا يوجد اتصال بالإنترنت", 18f, B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)), bold = true).apply { gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 12), 0, 0) })
        box.addView(B4.text(c, "قسم الأذكار غير محقّل على الجهاز. يحتاج اتصالًا في أول مرة، وبعدها يعمل بلا إنترنت.", 12f, B4.onNavySoft(c)).apply {
            gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 6), 0, 0)
        })
        box.addView(B4.button(c, "إعادة المحاولة").apply {
            layoutParams = LinearLayout.LayoutParams(B4.dp(c, 170), -2).apply { topMargin = B4.dp(c, 14) }
        })
        box.addView(B4.text(c, "تأكد من تشغيل الواي فاي أو بيانات الموبايل", 10.5f, B4.muted(c, B4.Pal.NEW)).apply { gravity = Gravity.CENTER; setPadding(0, B4.dp(c, 10), 0, 0) })
        col.addView(box)
        col.addView(B4.text(c, "يعمل بلا إنترنت", 12f, B4.gold(c), bold = true).apply { gravity = Gravity.START; setPadding(0, B4.dp(c, 14), 0, 0) })
        val card = B4.card(c, col)
        B4.row(c, card, "السبحة", "العدّ محفوظ على الجهاز", B4.circle(c, "◌", 40))
        B4.hr(c, card)
        B4.row(c, card, "السور المحمّلة", "تُقرأ وتُسمع بلا إنترنت", B4.circle(c, "▤", 40))
        B4.hr(c, card)
        B4.row(c, card, "المواقيت المحفوظة", "تُحسب من المدينة المختارة", B4.circle(c, "◉", 40))
        return sv
    }
}

