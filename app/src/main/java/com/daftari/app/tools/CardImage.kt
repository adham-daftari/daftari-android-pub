package com.daftari.app.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

/**
 * رسم بطاقة المعرفة كصورة مشاركة (ضياء، بند ٦ + استوديو الخط).
 *
 * الصورة بتترسم بالكود بنفس ألوان التطبيق ونفس ترتيب البطاقة: النوع فوق، النص،
 * الرقم كبطل في نص الصورة، وخط رفيع فاصل، وسطر المصدر، وسطر «دفتري» في الركن.
 * مفيش نص من غير مصدر: [KnowledgeCards.shareable] هي البوابة.
 */
object CardImage {

    const val W = 1080
    const val H = 1350

    private const val MARGIN = 96f
    private const val KIND_SP = 34f
    private const val TITLE_SP = 56f
    private const val TITLE_LINE = 78f
    private const val HERO_SP = 220f
    private const val SRC_SP = 36f
    private const val SRC_LINE = 48f
    private const val FOOT_SP = 30f

    // ١٦ ديسمبر ٢٠٢٦: ألوان البطاقة بقت من الموارد (تتبدّل مع الوضع الليلي) بدل ثوابت مكتوبة.

    /** يرسم البطاقة على صورة. بيرجّع null لو البطاقة مش مسموح تشارك. */
    fun render(ctx: Context, card: KnowledgeCards.Card, arabicDigits: Boolean = com.daftari.app.U.arabicMode): Bitmap? {
        if (!KnowledgeCards.shareable(card)) return null
        val CREAM = androidx.core.content.ContextCompat.getColor(ctx, com.daftari.app.R.color.cream)
        val INK = androidx.core.content.ContextCompat.getColor(ctx, com.daftari.app.R.color.ink)
        val ACCENT = androidx.core.content.ContextCompat.getColor(ctx, com.daftari.app.R.color.heading)
        val MUTED = androidx.core.content.ContextCompat.getColor(ctx, com.daftari.app.R.color.muted)
        val SOURCE_INK = androidx.core.content.ContextCompat.getColor(ctx, com.daftari.app.R.color.ink)
        val RULE = androidx.core.content.ContextCompat.getColor(ctx, com.daftari.app.R.color.line)

        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(CREAM)

        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 4f; color = ACCENT
        }
        c.drawRect(48f, 48f, W - 48f, H - 48f, frame)

        val amiri = try { ctx.resources.getFont(com.daftari.app.R.font.amiri) } catch (e: Throwable) { Typeface.DEFAULT }
        val maxText = W - MARGIN * 2

        val kind = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED; textSize = KIND_SP; textAlign = Paint.Align.RIGHT; typeface = amiri
        }
        c.drawText(card.kind.label, W - MARGIN, 190f, kind)

        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK; textSize = TITLE_SP; textAlign = Paint.Align.RIGHT; typeface = amiri
        }
        val titleLines = wrap(card.text, title, maxText)
        var y = 270f
        for (line in titleLines) { c.drawText(line, W - MARGIN, y, title); y += TITLE_LINE }
        val titleEnd = y - TITLE_LINE

        // سطر المصدر و«دفتري» مثبتين تحت، والرقم بيتوسّط المساحة اللي بينهم.
        val src = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SOURCE_INK; textSize = SRC_SP; textAlign = Paint.Align.RIGHT; typeface = amiri
        }
        val srcLines = wrap("المصدر: " + card.source, src, maxText)
        val srcBottom = H - 190f
        val srcTop = srcBottom - (srcLines.size - 1) * SRC_LINE
        val ruleY = srcTop - 70f

        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RULE; strokeWidth = 2f }
        c.drawLine(MARGIN, ruleY, W - MARGIN, ruleY, rule)

        var sy = srcTop
        for (line in srcLines) { c.drawText(line, W - MARGIN, sy, src); sy += SRC_LINE }

        val foot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT; textSize = FOOT_SP; textAlign = Paint.Align.RIGHT; typeface = amiri
        }
        c.drawText("دفتري", W - MARGIN, H - 96f, foot)

        val heroTop = titleEnd + 60f
        val heroBottom = ruleY - 50f
        val heroMid = (heroTop + heroBottom) / 2f
        if (card.number != null) {
            drawHeroNumber(c, card.number, arabicDigits, ctx, heroMid)
        } else {
            // مفيش رقم: النص هو البطل، فبيتوسّط هو كمان
            val mid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ACCENT; textSize = KIND_SP; textAlign = Paint.Align.CENTER; typeface = amiri
            }
            c.drawText("", W / 2f, heroMid, mid)
        }
        return bmp
    }

    /** يكتب صورة البطاقة في cache التطبيق عشان تتشارك. بيرجّع الملف أو null. */
    fun writePng(ctx: Context, card: KnowledgeCards.Card, arabicDigits: Boolean = com.daftari.app.U.arabicMode): java.io.File? {
        val bmp = render(ctx, card, arabicDigits) ?: return null
        val dir = java.io.File(ctx.cacheDir, "shares")
        if (!dir.exists() && !dir.mkdirs()) return null
        val f = java.io.File(dir, "daftari-card-" + card.id + ".png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return if (f.length() > 1000L) f else null
    }

    /**
     * الرقم كبطل الصورة. الصفر بأرقام هندية نقطة في كل الخطوط، ولو اتساب للخط بيتقرا
     * كنقطة آخر سطر، فبنرسمه دايرة مليانة بنفس سماكة «٤» وبنوسّط الكتلة على عرض الصورة.
     */
    private fun drawHeroNumber(c: Canvas, number: String, arabicDigits: Boolean, ctx: Context, midY: Float) {
        val ACCENT = androidx.core.content.ContextCompat.getColor(ctx, com.daftari.app.R.color.heading)
        val num = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT; textSize = HERO_SP; textAlign = Paint.Align.LEFT
            typeface = try { ctx.resources.getFont(com.daftari.app.R.font.cairo_bold) } catch (e: Throwable) { Typeface.DEFAULT_BOLD }
        }
        val digits = com.daftari.app.U.digits(number, arabicDigits)
        // قياس الرقم من جليفه الفعلي، مش من تقدير: الجسم والمركز والدايرة كلهم على مقاسه
        val b = android.graphics.Rect()
        val probe = digits.firstOrNull { it != '\u0660' } ?: '\u0664'
        num.getTextBounds(probe.toString(), 0, 1, b)
        val digitH = if (b.height() > 0) b.height().toFloat() else HERO_SP * 0.7f
        val baseline = midY + digitH / 2f
        val digitCenterY = baseline + (b.top + b.bottom) / 2f
        val zeroR = digitH * 0.35f / 2f
        val widths = FloatArray(digits.length) { i ->
            if (digits[i] == '\u0660') zeroR * 2f else num.measureText(digits[i].toString())
        }
        var total = 0f
        for (w in widths) total += w
        var x = (W - total) / 2f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ACCENT; style = Paint.Style.FILL }
        for (i in digits.indices) {
            if (digits[i] == '\u0660') {
                c.drawCircle(x + widths[i] / 2f, digitCenterY, zeroR, fill)
            } else {
                c.drawText(digits[i].toString(), x, baseline, num)
            }
            x += widths[i]
        }
    }

    private fun wrap(text: String, p: Paint, maxWidth: Float): List<String> {
        val out = ArrayList<String>()
        val line = StringBuilder()
        for (w in text.split(" ")) {
            val trial = if (line.isEmpty()) w else line.toString() + " " + w
            if (p.measureText(trial) > maxWidth && line.isNotEmpty()) {
                out.add(line.toString())
                line.setLength(0); line.append(w)
            } else {
                line.setLength(0); line.append(trial)
            }
        }
        if (line.isNotEmpty()) out.add(line.toString())
        return out
    }

    /** الصورة فيها محتوى فعلي (مش خلفية سادة) — للاختبار. */
    fun hasContent(bmp: Bitmap): Boolean {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val base = px[0]
        var diff = 0
        var i = 0
        while (i < px.size) {
            if (px[i] != base) diff++
            i += 2
        }
        return diff > 500
    }
}
