package com.daftari.app.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.FocusTouch
import com.daftari.app.ui.design.Illustrations
import com.daftari.app.ui.design.Ui

/**
 * شاشة «بطاقات المعرفة» (ضياء، البند ٦): بطاقة موحّدة لكل مادة، تتقلّب كرزمة بالسحب
 * من حافة الشاشة أو بزرّين. كل بطاقة بتعرض مصدرها، وبطاقة الرقم فيها «كيف حُسب؟».
 * المشاركة فعل حقيقي (نسخ النص بمصدره للاستوديو) وبتتفعّل بس لنص موثّق.
 */
class KnowledgeCardsScreen : ToolScreen() {
    override val screenTitle = "بطاقات المعرفة"

    override fun render(ctx: Context, col: LinearLayout) {
        val prefs = Prefs(ctx)
        val deck = KnowledgeCards.seed(Illustrations.shipped.size)
        var index = 0

        col.addView(Ui.muted(ctx, "بطاقة واحدة لكل مادة (آية، حديث، دعاء، معلومة، سؤال). اسحب من حافة الشاشة أو استخدم الزرّين لتقليب الرزمة. البطاقة التي ليس لها مصدر موثّق لا تظهر أصلًا حتى تُوثَّق."))

        val cardBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val savedBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        col.addView(cardBox)

        fun drawSaved() {
            savedBox.removeAllViews()
            val ids = prefs.savedCards()
            savedBox.addView(Ui.heading(ctx, "خريطتي (" + U.digits(ids.size.toString(), prefs.arabicDigits) + ")"))
            if (ids.isEmpty()) {
                savedBox.addView(Ui.muted(ctx, "لم تحفظ بطاقة بعد. اضغط «حفظ في خريطتي» في أي بطاقة لتظهر هنا."))
                return
            }
            for (id in ids) {
                val c = deck.firstOrNull { it.id == id }
                savedBox.addView(Ui.muted(ctx, if (c == null) id else c.kind.label + ": " + c.text))
            }
        }

        fun draw() {
            cardBox.removeAllViews()
            val c = deck[index]
            val card = Ui.card(ctx)
            card.addView(TextView(ctx).apply {
                text = c.kind.label
                textSize = 12f
                setTextColor(ctx.resources.getColor(com.daftari.app.R.color.muted, null))
            })
            card.addView(Ui.heading(ctx, c.text))
            if (c.number != null) {
                card.addView(TextView(ctx).apply {
                    text = U.digits(c.number, prefs.arabicDigits)
                    textSize = 30f
                    gravity = Gravity.CENTER
                    setTextColor(ctx.resources.getColor(com.daftari.app.R.color.accent, null))
                    setPadding(0, T.dp(ctx, 8), 0, T.dp(ctx, 8))
                })
            }
            card.addView(Ui.muted(ctx, if (c.source.isNotBlank()) "المصدر: " + c.source else "المصدر: غير مسجّل"))
            if (KnowledgeCards.needsHow(c)) {
                card.addView(TextView(ctx).apply {
                    text = "كيف حُسب؟"
                    textSize = 13f
                    setTextColor(ctx.resources.getColor(com.daftari.app.R.color.accent, null))
                    setPadding(0, T.dp(ctx, 10), 0, T.dp(ctx, 4))
                    isClickable = true
                    setOnClickListener {
                        com.daftari.app.ui.design.Dlg.build(ctx).setTitle("كيف حُسب؟")
                            .setMessage(c.numberHow ?: "الرقم مالوش شرح مسجّل، فما ينفعش يتعرض.")
                            .setPositiveButton("تم", null).show()
                    }
                })
            }

            // حفظ في خريطتي: فعل بحالة ظاهرة، والضغط التاني يشيل الحفظ
            val save = TextView(ctx).apply {
                text = if (prefs.cardSaved(c.id)) "محفوظ في خريطتي ✓" else "حفظ في خريطتي"
                textSize = 13f
                setPadding(0, T.dp(ctx, 10), 0, T.dp(ctx, 4))
                isClickable = true
                setTextColor(ctx.resources.getColor(com.daftari.app.R.color.accent, null))
                setOnClickListener {
                    if (prefs.cardSaved(c.id)) { prefs.removeCard(c.id); text = "حفظ في خريطتي" }
                    else { prefs.saveCardOrdered(c.id); text = "محفوظ في خريطتي ✓" }
                    drawSaved()
                }
            }
            card.addView(save)

            // المشاركة: فعل حقيقي لما تكون مسموحة، ورمادي بسببها لما تكون مقفولة
            val reason = KnowledgeCards.blockedReason(c)
            if (reason.isBlank()) {
                card.addView(TextView(ctx).apply {
                    text = "مشاركة النص"
                    textSize = 13f
                    setPadding(0, T.dp(ctx, 6), 0, T.dp(ctx, 4))
                    isClickable = true
                    setTextColor(ctx.resources.getColor(com.daftari.app.R.color.accent, null))
                    setOnClickListener {
                        try {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("دفتري", c.text + "\n\nالمصدر: " + c.source))
                            android.widget.Toast.makeText(ctx, "اتنسخ النص بمصدره — الصقه في استوديو الخط", android.widget.Toast.LENGTH_SHORT).show()
                        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                    }
                })
                card.addView(TextView(ctx).apply {
                    text = "مشاركة كصورة"
                    textSize = 13f
                    setPadding(0, T.dp(ctx, 6), 0, T.dp(ctx, 4))
                    isClickable = true
                    setTextColor(ctx.resources.getColor(com.daftari.app.R.color.accent, null))
                    setOnClickListener { shareCardImage(ctx, c, prefs.arabicDigits) }
                })
                card.addView(Ui.muted(ctx, "الحالة: المشاركة متاحة — البطاقة من نص موثّق بمصدره."))
            } else {
                card.addView(TextView(ctx).apply {
                    text = "مشاركة النص"
                    textSize = 13f
                    setPadding(0, T.dp(ctx, 6), 0, T.dp(ctx, 4))
                    setTextColor(ctx.resources.getColor(com.daftari.app.R.color.muted, null))
                })
                card.addView(Ui.muted(ctx, "الحالة: مقفولة — " + reason))
            }
            cardBox.addView(card)
            cardBox.addView(Ui.muted(ctx, "بطاقة " + U.digits((index + 1).toString(), prefs.arabicDigits) +
                " من " + U.digits(deck.size.toString(), prefs.arabicDigits)))
        }

        fun stepBy(dir: Int) { index = KnowledgeCards.step(index, dir, deck.size); draw() }

        col.addView(Ui.muted(ctx, U.digits(KnowledgeCards.pendingNote(), prefs.arabicDigits)))
        col.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(TextView(ctx).apply {
                text = "السابقة"; textSize = 14f; isClickable = true
                setTextColor(ctx.resources.getColor(com.daftari.app.R.color.accent, null))
                setOnClickListener { stepBy(-1) }
            })
            addView(TextView(ctx).apply { text = "     " })
            addView(TextView(ctx).apply {
                text = "التالية"; textSize = 14f; isClickable = true
                setTextColor(ctx.resources.getColor(com.daftari.app.R.color.accent, null))
                setOnClickListener { stepBy(1) }
            })
        })
        col.addView(savedBox)
        // السحب من الحافة يقلّب الرزمة — نفس إيماءة وضع التركيز (بند ٩)
        FocusTouch.attach(col, FocusTouch.Chrome(emptyList()), onTurn = { dir -> stepBy(dir) })
        draw()
        drawSaved()
    }
}

/** مشاركة البطاقة كصورة PNG من استوديو الخط. مفيش مشاركة لبطاقة مش موثّقة. */
private fun shareCardImage(ctx: android.content.Context, c: KnowledgeCards.Card, arabicDigits: Boolean) {
    try {
        val f = CardImage.writePng(ctx, c, arabicDigits)
        if (f == null) {
            android.widget.Toast.makeText(ctx, "لم تُكتب الصورة — البطاقة غير موثّقة", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "com.daftari.app.fileprovider", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "مشاركة البطاقة كصورة")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(chooser)
    } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
}
