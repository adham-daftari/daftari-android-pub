package com.daftari.app.build.dhikr

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind

/**
 * DHIKR-07 — ملصقات QR للبيت وأذكار الأماكن.
 *
 * **اللي بيشتغل فعلًا:** لكل مكان في البيت (البيت · المسجد · الحمام · الوضوء · الطعام · النوم ·
 * اللبس · السوق) الشاشة بتجيب **أذكار المكان من حزمة الأذكار المعتمدة بمصدرها**، وبتولّد
 * ملصق QR بمحتوى `daftari://place?name=<المكان>` تقدر تطبعه وتلزقه في المكان.
 *
 * **قاعدة المحتوى:** مفيش ذكر مكتوب في الكود. اللي بيتعرض هو اللي في `library2/adhkar.json`،
 * ولو باب مكان مش موجود في الحزمة بتظهر رسالة «مش موجود» بدل نص مخترع.
 */
class DhikrQrPlaces : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context
    private var selected = 0

    /** (اسم المكان، كلمات المطابقة على أسماء أبواب الحزمة) */
    private val places = listOf(
        Triple("البيت", arrayOf("المنزل", "البيت"), "الدخول والخروج"),
        Triple("المسجد", arrayOf("المسجد"), "الدخول والخروج"),
        Triple("الحمام", arrayOf("الخلاء"), "قبل الدخول وبعده"),
        Triple("الوضوء", arrayOf("الوضوء"), "قبل الوضوء وبعده"),
        Triple("الطعام", arrayOf("الطعام", "الأكل"), "قبل وبعد الطعام"),
        Triple("النوم", arrayOf("النوم"), "قبل النوم وعند الاستيقاظ"),
        Triple("اللبس", arrayOf("الثوب", "اللباس"), "عند اللبس"),
        Triple("السوق", arrayOf("السوق"), "دخول السوق")
    )

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "ملصقات البيت", "ملصق لكل مكان، وأذكاره بمصادرها")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "ملصقات البيت", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "ملصق لكل مكان، وأذكاره بمصادرها", 11f, B2.SUB, center = true))

        val chips = DK.hrow(ctx)
        places.forEachIndexed { i, p ->
            val on = i == selected
            chips.addView(B2.chipView(ctx, p.first, on).apply {
                isClickable = true
                setOnClickListener { selected = i; build() }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B2.dp(ctx, 4) })
        }
        col.addView(chips)

        val place = places[selected]
        val uri = "daftari://place?name=" + place.first
        val qCard = B2.card(ctx, 12, 12, 14)
        col.addView(qCard)
        qCard.addView(B2.t(ctx, place.first + " · " + place.third, 15f, B2.INK, bold = true))
        try {
            val bmp = com.daftari.app.tools.Qr.make(uri, 420)
            qCard.addView(ImageView(ctx).apply {
                setImageBitmap(bmp)
                contentDescription = "ملصق QR لمكان " + place.first
            }, LinearLayout.LayoutParams(B2.dp(ctx, 170), B2.dp(ctx, 170)).apply {
                gravity = android.view.Gravity.CENTER
                topMargin = B2.dp(ctx, 8)
            })
        } catch (e: Throwable) { CrashGuard.log(e) }
        qCard.addView(B2.t(ctx, uri, 10.5f, B2.MUTED, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        qCard.addView(B2.button(ctx, "انسخ محتوى الملصق", primary = false) {
            try {
                ctx.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("ملصق", uri))
                Toast.makeText(ctx, "اتنسخ", Toast.LENGTH_SHORT).show()
            } catch (e: Throwable) { Toast.makeText(ctx, "تعذّر النسخ", Toast.LENGTH_SHORT).show() }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })

        col.addView(B2.section(ctx, "أذكار المكان", onDark = true))
        val adh = DK.byKeyword(ctx, *place.second)
        val aCard = B2.card(ctx, 12, 10, 14)
        col.addView(aCard)
        if (adh.isEmpty()) {
            aCard.addView(B2.t(ctx, "الباب ده مش موجود في حزمة الأذكار على الجهاز — مفيش نص معروض.", 11.5f, B2.GOLD_INK))
            aCard.addView(B2.t(ctx, "المحتوى لسه مش موثّق", 11f, B2.GOLD_INK, bold = true))
        } else {
            for (it in adh) {
                aCard.addView(B2.t(ctx, it.text, 15f, B2.INK).apply {
                    typeface = B2.meem(ctx); setLineSpacing(0f, 1.6f)
                    setPadding(0, B2.dp(ctx, 4), 0, 0)
                })
                aCard.addView(B2.t(ctx, DK.sourceLine(it) + (if (it.count.isBlank()) "" else " · " + it.count), 10f, B2.MUTED).apply {
                    setPadding(0, B2.dp(ctx, 3), 0, B2.dp(ctx, 10))
                })
                DK.hr(ctx, aCard, 0, 0)
            }
        }

        col.addView(B2.section(ctx, "إزاي تستخدمه"))
        val uCard = B2.card(ctx, 12, 12, 14)
        col.addView(uCard)
        listOf(
            "1 · اطبع الملصق (أو صوّر الشاشة) وحطه في المكان.",
            "2 · اللي عنده التطبيق يفتح الأذكار من الباب، والملصق تذكير بصري.",
            "3 · محتوى الملصق قابل للقراءة بأي ماسح QR — مفيش بيانات شخصية فيه."
        ).forEach { uCard.addView(B2.row(ctx, GlyphKind.CHECK, it, "")) }

        col.addView(B2.note(ctx, "الأذكار من الحزمة المعتمدة بمصدرها. الملصق مولّد على الجهاز (ZXing) — مفيش إنترنت ولا رفع."))
    }
}
