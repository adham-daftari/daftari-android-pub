package com.daftari.app.build.blk4

import android.content.Context
import android.view.Gravity as AGravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment

/** شاشات ٨٠–٨٤: الأسرة · الدعاء · الإشعارات · إعدادات الأدوات · حاسبة الزكاة */





/** ٨١ — الدعاء */
class B4Dua : Fragment() {
    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext(); val (sv, col) = B4.screen(c, "الدعاء", "مكتبة الأدعية")
        val chips = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) } }
        listOf("الكل", "الجنائز", "المساء", "السفر", "الهم", "الشفاء").forEachIndexed { n, t ->
            chips.addView(B4.chip(c, t, n == 0), LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 6) })
        }
        col.addView(chips)
        val hero = B4.card(c, col)
        val top = B4.hrow(c)
        top.addView(B4.creamPill(c, "هيكل فقط"))
        hero.addView(top)
        hero.addView(B4.text(c, "دعاء اليوم", 22f, B4.ink(c, B4.Pal.NEW), bold = true).apply { setPadding(0, B4.dp(c, 10), 0, 0) })
        hero.addView(B4.text(c, "المحتوى يتحدّث من قاعدة الأدعية.", 12f, B4.muted(c, B4.Pal.NEW)))
        val body = B4.card(c, col)
        B4.cardHead(c, body, "نص الدعاء", "خط نسخ · Amiri", "◇")
        val empty = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL; gravity = AGravity.CENTER
            background = B4.rounded(c, B4.soft(c, B4.Pal.NEW), 16, B4.line(c), 1)
            setPadding(B4.dp(c, 16), B4.dp(c, 40), B4.dp(c, 16), B4.dp(c, 40))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 12) }
        }
        empty.addView(B4.text(c, "▤", 22f, B4.gold(c)).apply { gravity = AGravity.CENTER })
        empty.addView(B4.text(c, "النص هيُتاح بعد المراجعة", 14f, B4.ink(c, B4.Pal.NEW), bold = true).apply { gravity = AGravity.CENTER; setPadding(0, B4.dp(c, 8), 0, 0) })
        empty.addView(B4.text(c, "مفيش نص جاهز معروض قبل ما أهل العلم يعتمدوه", 11.5f, B4.muted(c, B4.Pal.NEW)).apply { gravity = AGravity.CENTER })
        body.addView(empty)
        val det = B4.card(c, col)
        B4.cardHead(c, det, "التفاصيل", "بيانات الدعاء", "☰")
        listOf("المصدر", "وقت الدعاء", "الأذكار المرتبطة").forEach {
            B4.hr(c, det, 6, 6); B4.row(c, det, it, "", B4.text(c, "—", 14f, B4.ink(c, B4.Pal.NEW)))
        }
        B4.footer(c, col, "كل الأدعية بتتحدّث من قاعدة الأدعية وقت الفتح")
        return sv
    }
}

