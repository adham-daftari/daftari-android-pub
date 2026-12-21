package com.daftari.app.build.sys

import android.content.Context
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0577 — شريط علوي سياقي: عنوان الشاشة + **إجراء أساسي واحد** + زر بحث عام.
 *
 * اللي كان: عنوان الشاشة موجود، وإجراء أساسي في شريط علوي لأ.
 * اللي هنا: مكوّن واحد ([SysBTopBar.build]) بثلاث فتحات بس:
 * عنوان · إجراء أساسي واحد (اختياري) · بحث (اختياري). الشريط اللي فيه ٥ أزرار
 * مش بيقول للمستخدم إيه المهم.
 */
object SysBTopBar {

    fun build(
        c: Context,
        title: String,
        primary: String? = null,
        onPrimary: (() -> Unit)? = null,
        onSearch: (() -> Unit)? = null,
        onBack: (() -> Unit)? = null
    ): View {
        val bar = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(B4.dp(c, 14), B4.dp(c, 10), B4.dp(c, 14), B4.dp(c, 10))
            setBackgroundColor(B4.navy(c, B4.Pal.NEW))
        }
        if (onBack != null) {
            bar.addView(B4.text(c, "‹", 24f, B4.onNavySoft(c), bold = true).apply {
                setPadding(0, 0, B4.dp(c, 10), 0)
                setOnClickListener { onBack() }
            })
        }
        bar.addView(
            B4.text(c, title, 16f, B4.fgOn(c, B4.navy(c, B4.Pal.NEW), B4.cream(c, B4.Pal.NEW)), bold = true),
            LinearLayout.LayoutParams(0, -2, 1f).apply { gravity = Gravity.CENTER_VERTICAL }
        )
        if (onSearch != null) {
            bar.addView(B4.text(c, "⌕", 20f, B4.onNavySoft(c)).apply {
                setPadding(B4.dp(c, 10), 0, B4.dp(c, 4), 0)
                setOnClickListener { onSearch() }
            })
        }
        if (primary != null && onPrimary != null) {
            val b = B4.text(c, primary, 12.5f, B4.ink(c, B4.Pal.NEW), bold = true).apply {
                setPadding(B4.dp(c, 12), B4.dp(c, 6), B4.dp(c, 12), B4.dp(c, 6))
                background = B4.rounded(c, B4.goldFill(c), 14)
                setOnClickListener { onPrimary() }
            }
            bar.addView(b, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 8) })
        }
        return bar
    }
}

class Itm577 : Fragment() {

    private lateinit var col: LinearLayout
    private var lastAction = ""

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        if (lastAction.isNotBlank()) SB.banner(c, col, lastAction, B4.ok(c))

        val s = S.section(c, col, "الشريط", "ثلاث حالات", "▤")

        val card1 = B4.card(c, s, false)
        B4.cardHead(c, card1, "عنوان + إجراء + بحث", "الشكل الكامل", "")
        card1.addView(SysBTopBar.build(c, "الورد اليومي", "إضافة", { lastAction = "اتضغط الإجراء الأساسي"; reload() }, { lastAction = "اتضغط البحث"; reload() }))

        val card2 = B4.card(c, s, false)
        B4.cardHead(c, card2, "عنوان + بحث", "بلا إجراء أساسي", "")
        card2.addView(SysBTopBar.build(c, "قائمة السور", null, null, { lastAction = "بحث السور"; reload() }))

        val card3 = B4.card(c, s, false)
        B4.cardHead(c, card3, "عنوان + رجوع", "شاشة فرعية", "")
        card3.addView(SysBTopBar.build(c, "تفاصيل الدرس", null, null, null, { lastAction = "رجوع"; reload() }))

        val r = S.section(c, col, "القواعد", "عشان الشريط ما يبقاش زحمة", "⌘")
        S.note(c, r, "إجراء أساسي واحد بس. لو محتاج أكتر من واحد، واحد منهم هو المهم والباقي جوّه الشاشة.")
        S.note(c, r, "البحث عام وثابت في نفس المكان — المستخدم ما بيدوّرش عليه.")
        S.note(c, r, "العنوان هو اسم الشاشة اللي المستخدم شايفها، مش معرّف تذكرة.")
        S.note(c, r, "الرجوع بيظهر في الشاشات الفرعية بس — مش في الأبواب.")
        S.note(c, r, "الهدف 44dp على الأقل، والألوان من الهوية: كحلي شريط، كريمي نص، ذهبي إجراء.")

        val t = S.section(c, col, "الحد", "بصراحة", "⚑")
        S.note(c, t, "المكوّن جاهز ومستخدم في الشاشة دي، لكن تطبيقه على الهيكل العام لسه ما اتعملش. الشريط الحالي مش مكسور، ومش هغيّره من غير ما أقرا سطوره.")
        B4.footer(c, col, "عنوان · إجراء واحد · بحث")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الشريط العلوي", "عنوان وإجراء واحد وبحث")
        col = c0; reload(); return sv
    }
}
