package com.daftari.app.build.pray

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
 * ITM-0199 — وسم NFC على سجادة الصلاة.
 *
 * **إيه اللي بيشتغل من غير أي باتش:** هذه الشاشة بتولّد المحتوى اللي بيتكتب على الوسم
 * (`daftari://pray?salah=الفجر`) لكل صلاة، وبعرضه كـQR كمان (لو حبيت تطبعه)، وبنسخه للحافظة
 * عشان تكتبه بأي أداة NFC على جهازك.
 *
 * **اللي محتاج باتش المانيفست (مكتوب في مؤجَّل):**
 *  - `<uses-permission android:name="android.permission.NFC"/>`
 *  - `<intent-filter>` على [NfcPrayActivity] لـ`daftari://pray`.
 * من غيرهم، لمس الوسم بيفتح المتصفح أو مفيش حاجة.
 *
 * **اللي مش في الشاشة:** كتابة الوسم نفسها — محتاجة `NfcAdapter.enableReaderMode` من Activity
 * في المقدمة وNDEF write، وأبسط طريق إن المستخدم يكتب الـURI بأي أداة NFC جاهزة.
 */
class PrayNfcTag : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context
    private var prayer = "الفجر"

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "وسم السجادة", "لمسة على الوسم تسجّل الصلاة")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "وسم السجادة", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "لمسة على الوسم تسجّل الصلاة", 11f, B2.SUB, center = true))

        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.t(ctx, "اختار الصلاة اللي على الوسم", 13f, B2.INK, bold = true))
        val row = PK.hrow(ctx).apply { setPadding(0, B2.dp(ctx, 8), 0, 0) }
        for (p in PK.FIVE) {
            val on = p == prayer
            row.addView(B2.chipView(ctx, p, on).apply {
                isClickable = true
                setOnClickListener { prayer = p; build() }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B2.dp(ctx, 4) })
        }
        card.addView(row)

        val uri = NfcPrayActivity.PREFIX + prayer
        val uCard = B2.card(ctx, 12, 12, 14)
        col.addView(uCard)
        uCard.addView(B2.t(ctx, "المحتوى اللي يتكتب على الوسم", 12f, B2.MUTED))
        uCard.addView(B2.t(ctx, uri, 13f, B2.INK, bold = true).apply { setPadding(0, B2.dp(ctx, 6), 0, 0) })
        try {
            val bmp = com.daftari.app.tools.Qr.make(uri, 420)
            uCard.addView(ImageView(ctx).apply {
                setImageBitmap(bmp)
                contentDescription = "رمز QR لمحتوى الوسم"
            }, LinearLayout.LayoutParams(B2.dp(ctx, 170), B2.dp(ctx, 170)).apply {
                gravity = android.view.Gravity.CENTER
                topMargin = B2.dp(ctx, 8)
            })
        } catch (e: Throwable) { CrashGuard.log(e) }
        uCard.addView(B2.button(ctx, "انسخ المحتوى", primary = false) {
            try {
                ctx.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("وسم السجادة", uri))
                Toast.makeText(ctx, "اتنسخ — اكتبه على الوسم بأي أداة NFC", Toast.LENGTH_LONG).show()
            } catch (e: Throwable) { Toast.makeText(ctx, "تعذّر النسخ", Toast.LENGTH_SHORT).show() }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
        })

        col.addView(B2.section(ctx, "إيه اللي بيحصل عند اللمس", onDark = true))
        val steps = B2.card(ctx, 12, 12, 14)
        col.addView(steps)
        listOf(
            "الوسم بيتبعت للتطبيق كـ" + NfcPrayActivity.PREFIX + "…",
            "الشاشة بتسجّل الصلاة في دفتر الصلوات بوقت اللمسة.",
            "وبتدّيك زر يفتح وضع الخشوع."
        ).forEachIndexed { n, s ->
            steps.addView(B2.row(ctx, GlyphKind.CHECK, PK.n(ctx, n + 1) + " · " + s, ""))
        }

        col.addView(B2.section(ctx, "اللي لسه ناقص"))
        val pCard = B2.card(ctx, 12, 12, 14)
        col.addView(pCard)
        pCard.addView(B2.t(ctx, "فتح الشاشة تلقائيًا لسه غير متاح", 13f, B2.GOLD_INK, bold = true))
        pCard.addView(B2.t(ctx, "إذن NFC موجود في التطبيق. اللي لسه ناقص إن التطبيق يفتح الشاشة لوحده أول ما تلمّس الوسم — الآن بتفتحها إنت من الباب.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })

        col.addView(B2.note(ctx, "هذه الشاشة بتجهّز المحتوى بس. كتابة الوسم بتتعمل بأداة NFC على الجهاز، والتطبيق بيقراه بعد كده."))
    }
}
