package com.daftari.app.blk2.know

import com.daftari.app.ui.design.ReadingColors
import com.daftari.app.ui.design.Typography
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import java.io.File

/**
 * KNOW-41 — قارئ EPUB.
 *
 * المحلل حقيقي (EpubParser): zip → container.xml → OPF → spine → نص كل فصل. العرض نصي أصلي
 * (مش WebView) عشان التطبيق أوفلاين وRTL، فـCSS والصور مش بتتعرض — وده مكتوب في الشاشة.
 */
class K41Epub : Fragment() {

    private var book: EpubBook? = null
    private var error: String? = null
    private var current = 0

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) load(uri)
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "قارئ EPUB", "نص الكتاب، بفصوله")
        val col = sc.col
        val loaded = book
        // ١٤ ديسمبر ٢٠٢٦: نص الكتاب بيتلوّن بألوان نمط القراءة اللي المستخدم اختاره
        // (سريع · مريح · كبير · حفظ)، مش بلون ثابت. نفس المصدر اللي الخط بياخد منه.
        val pal = ReadingColors.forSection(ctx, Typography.SEC_TEXT)

        // ١٤ ديسمبر ٢٠٢٦: سطح القراءة بياخد خلفية النمط نفسه، مش الكريمي الثابت. النص من
        // `ReadingColors` والخلفية من `B2.CARD` كانوا مصدرين مختلفين، فالنسبة الحقيقية كانت
        // 4.44 مش 4.60 اللي التست بيقيسها. دلوقتي الاتنين من نفس المصدر.
        val card = B2.card(ctx, 12, 14, 14).apply { background = B2.round(ctx, pal.bg, 14, 1, B2.CARD_EDGE) }
        card.addView(B2.t(ctx, loaded?.title ?: "مفيش كتاب مفتوح", 15f, pal.ink, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        card.addView(B2.t(ctx,
            when {
                error != null -> error!!
                loaded == null -> "اختار ملف EPUB من جهازك"
                else -> com.daftari.app.ArCount.count(loaded.chapters.size.toLong(), "فصل واحد", "فصلان", "فصول", "فصلًا", com.daftari.app.U.arabicMode) + " · " +
                    (if (loaded.hasCss) "فيه CSS (مش بيتعرض)" else "بلا CSS") +
                    (if (loaded.skippedImages > 0) " · " + loaded.skippedImages + " صورة (مش بتتعرض)" else "")
            }, 11f, if (error != null) pal.ink else pal.muted, center = true))
        col.addView(card)

        col.addView(B2.button(ctx, "اختار ملف EPUB").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 8)
            }
            setOnClickListener {
                try { picker.launch(arrayOf("application/epub+zip", "application/octet-stream")) } catch (e: Throwable) { CrashGuard.log(e) }
            }
        })

        if (loaded != null && loaded.chapters.isNotEmpty()) {
            col.addView(B2.section(ctx, "الفصول"))
            for ((index, ch) in loaded.chapters.withIndex()) {
                col.addView(B2.row(ctx, GlyphKind.BOOK, ch.title,
                    com.daftari.app.U.digits(ch.text.length.toString()) + " حرف", chevron = true,
                    onClick = {
                        current = index
                        recreate()
                    }))
            }
            val ch = loaded.chapters.getOrNull(current) ?: loaded.chapters[0]
            col.addView(B2.section(ctx, ch.title))
            col.addView(B2.t(ctx, ch.text, 13f, pal.ink).apply {
                setLineSpacing(0f, 1.7f)
                background = B2.round(ctx, pal.bg, 13, 1, B2.CARD_EDGE)
                setPadding(B2.dp(ctx, 12), B2.dp(ctx, 12), B2.dp(ctx, 12), B2.dp(ctx, 12))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        }

        col.addView(B2.note(ctx, "القارئ بيعرض النص بس: CSS والصور والخطوط المدمجة مش بتتعرض، والعناوين والفقرات محفوظة بترتيبها. الكتاب اللي بيعتمد على التنسيق هيبان كنص متسلسل — وده مكتوب هنا مش مخبّي."))
        return sc.root
    }

    private fun load(uri: Uri) {
        error = null
        try {
            val ctx = requireContext()
            val tmp = File(ctx.cacheDir, "epub-" + System.currentTimeMillis() + ".epub")
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { out -> input.copyTo(out) }
            }
            Thread {
                try {
                    book = EpubParser.parse(tmp)
                } catch (e: Throwable) {
                    error = e.message ?: "تعذّر قراءة الملف"
                } finally {
                    try { tmp.delete() } catch (x: Throwable) {}
                    try { activity?.runOnUiThread { recreate() } } catch (x: Throwable) {}
                }
            }.start()
        } catch (e: Throwable) {
            CrashGuard.log(e)
            error = "تعذّر فتح الملف"
        }
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}
