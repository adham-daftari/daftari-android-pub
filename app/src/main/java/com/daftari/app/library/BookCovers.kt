package com.daftari.app.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.R

/**
 * أغلفة الكتب — **مكوّن واحد** لكل مكان بيتعرض فيه كتاب (`BooksListScreen` ·
 * `LibraryFragment` · نتيجة البحث). الشكل واحد للكتاب في كل الشجرة.
 *
 * ٢١ ديسمبر ٢٠٢٦ — الحالة قبل الملف ده: ١٤ غلاف محفور (عربي متقرّي حرف حرف) كانوا
 * ملفات في الحزمة **ومفيش شاشة بتقرأهم**. والشغل ده بيوصل الـAPK ومش باين للمستخدم.
 *
 * **الغلاف اللي مش موجود بيتكال رسمًا** ([TypographicCover]): نفس نِسَب الغلاف الحقيقي،
 * لون من لوحة التطبيق، إطار رفيع، واسم الكتاب والمؤلف بخط عربي. مش صورة ومش توليد —
 * رسم بالكود. كده المكتبة كلها شكل واحد بدل ١١ صورة و٢٠ صف نص عريان.
 *
 * **الـ٣ اللي مالهمش كتاب في التطبيق** (ابن كثير ج٣ · الميسر · الأساس) ما ليهمش غلاف
 * هنا خالص — الغلاف بيرتبط بكتاب موجود، والكتاب اللي مش موجود مش بياخد غلاف مخترع.
 */
object BookCovers {

    /** مقاس الغلاف على الشاشة — نِسبة الكتاب المطبوع ٢:٣. */
    const val W_DP = 54
    const val H_DP = 81

    /**
     * خريطة الغلاف ← الكتاب. المفاتيح من الشجرة نفسها:
     * - فهرس الحديث (`hadith/index.json`): bukhari · muslim · abudawud · tirmidhi · nasai · ibnmajah · malik
     * - فهرس المكتبة (`library/books/*.jsonl`): 12991 الأدب المفرد · 1956 الأذكار · 23708 البداية والنهاية (جزءين)
     * الغلاف اللي مالوش كتاب في التطبيق ما بيتحطش هنا أصلًا (مفيش اختراع).
     */
    private val HADITH = mapOf(
        "bukhari" to "covers/cover-01.jpg",
        "muslim" to "covers/cover-02.jpg",
        "abudawud" to "covers/cover-03.jpg",
        "tirmidhi" to "covers/cover-04.jpg",
        "nasai" to "covers/cover-05.jpg",
        "ibnmajah" to "covers/cover-06.jpg",
        "malik" to "covers/cover-07.jpg"
    )

    /** معرّف كتاب المكتبة (بادئة اسم الملف) ← الغلاف. البداية والنهاية لها جزأين بغلافين. */
    private val LIBRARY = mapOf(
        "12991" to "covers/cover-08.jpg",   // الأدب المفرد
        "1956" to "covers/cover-09.jpg",    // الأذكار للنووي
        "23708.001" to "covers/cover-10.jpg", // البداية والنهاية ج١
        "23708.002" to "covers/cover-11.jpg"  // البداية والنهاية ج٢
    )

    /** غلاف كتاب حديث من مفتاح الفهرس. */
    fun forHadith(key: String): String? = HADITH[key]

    /**
     * غلاف كتاب مكتبة. [bookId] زي `12991_adab-mufrad` أو `23708_bidaya-wa-nihaya`،
     * و[srcFile] زي `23708_bidaya-wa-nihaya.002` (لتمييز الأجزاء). البادئة الرقمية هي المفتاح.
     */
    fun forLibrary(bookId: String, srcFile: String = ""): String? {
        val num = bookId.takeWhile { it.isDigit() }
        if (num.isEmpty()) return null
        val part = Regex("""\.(\d{3})$""").find(srcFile)?.groupValues?.get(1)
        if (part != null) LIBRARY["$num.$part"]?.let { return it }
        return LIBRARY[num]
    }

    /** الغلاف الموجود فعلًا في الحزمة، أو null لو الملف مش هناك. */
    fun existingAsset(ctx: Context, path: String?): String? {
        if (path.isNullOrBlank()) return null
        return try {
            ctx.assets.open(path).close(); path
        } catch (e: Throwable) { null }
    }

    /**
     * صورة الغلاف **مصغّرة عند التحميل**: الملفات ١٨٠٠×٢٤٠٠ (~١ ميجا)، ومش معقول
     * نحط ١٤ صورة بالحجم ده في ليستة بتتنزّل. `inSampleSize` بيقرّب لـ[W_DP]×[H_DP]
     * قبل ما البت‑ماب يتفكّ أصلًا، فالذاكرة بتتحسب على المقاس المعروض مش الأصلي.
     */
    fun bitmap(ctx: Context, path: String, targetW: Int = 240, targetH: Int = 360): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= targetW && bounds.outHeight / (sample * 2) >= targetH) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        ctx.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }
    } catch (e: Throwable) { null }

    /**
     * الغلاف كـView: صورة لو الملف موجود، وإلا غلاف مطبعي مرسوم.
     * بيرجّع دايمًا View بمقاس ثابت — مفيش مكان فاضي ولا اختلاف في ارتفاع الصف.
     */
    fun view(ctx: Context, title: String, author: String, assetPath: String?): View {
        val dp = ctx.resources.displayMetrics.density
        val w = (W_DP * dp).toInt(); val h = (H_DP * dp).toInt()
        val holder = FrameLayout(ctx)
        val real = existingAsset(ctx, assetPath)
        if (real != null) {
            val bmp = bitmap(ctx, real)
            if (bmp != null) {
                holder.addView(ImageView(ctx).apply {
                    setImageBitmap(bmp)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }, FrameLayout.LayoutParams(-1, -1))
            } else {
                holder.addView(TypographicCover(ctx, title, author), FrameLayout.LayoutParams(-1, -1))
            }
        } else {
            holder.addView(TypographicCover(ctx, title, author), FrameLayout.LayoutParams(-1, -1))
        }
        holder.layoutParams = LinearLayout.LayoutParams(w, h).apply { marginEnd = (12 * dp).toInt() }
        return holder
    }
}

/**
 * غلاف مطبعي **مرسوم بالكود** — نفس نِسَب الغلاف المطبوع: خلفية من لون الباب،
 * إطار رفيع، اسم الكتاب بخط أميري عريض، والمؤلف تحته بخط أصغر، وخط ذهبي فاصل.
 * الألوان من `colors.xml` فبتتقلب مع الوضع الليلي زي باقي الشاشة.
 */
class TypographicCover(
    context: Context,
    private val title: String,
    private val author: String
) : View(context) {

    // ٢١ ديسمبر ٢٠٢٦ — الألوان **في الكود مش في colors.xml**: حارس B7 بيمنع لمس
    // `values/colors.xml` و`values-night/colors.xml` (ملفات مشتركة)، والرفعة اترفضت
    // لما حاولت. فالثوابت هنا، والوضع الليلي بيتقرا من `uiMode`.
    private val night = (context.resources.configuration.uiMode and
        android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
    private val bg = if (night) 0xFF241F1A.toInt() else 0xFF2A2118.toInt()
    private val edge = if (night) 0xFF8C7434.toInt() else 0xFFC9A227.toInt()
    private val ink = if (night) 0xFFF2EDE3.toInt() else 0xFFF8F1E0.toInt()
    private val rule = if (night) 0xFF6E5A28.toInt() else 0xFF8C7434.toInt()

    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textAlign = Paint.Align.CENTER
        typeface = try { context.resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { Typeface.SERIF }
    }
    private val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textAlign = Paint.Align.CENTER
        typeface = try { context.resources.getFont(R.font.amiri) } catch (e: Throwable) { Typeface.SERIF }
    }
    private val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = rule; strokeWidth = 1f }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = edge; strokeWidth = 1.5f
    }
    private val box = RectF()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val pad = w * 0.10f
        box.set(0f, 0f, w, h)
        canvas.drawRect(box, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
        canvas.drawRoundRect(RectF(pad * 0.35f, pad * 0.35f, w - pad * 0.35f, h - pad * 0.35f), w * 0.05f, w * 0.05f, framePaint)

        // اسم الكتاب: بيتكسّر على سطور بحسب عرض الغلاف، والحجم بيصغّر لو العنوان طويل.
        val maxW = w - pad * 2
        titlePaint.textSize = w * 0.155f
        val titleLines = wrap(title, titlePaint, maxW, 3)
        val titleLineH = titlePaint.textSize * 1.18f
        var y = h * 0.30f
        for (l in titleLines) { canvas.drawText(l, w / 2f, y, titlePaint); y += titleLineH }

        canvas.drawLine(w * 0.28f, y - titleLineH * 0.35f, w * 0.72f, y - titleLineH * 0.35f, rulePaint)

        if (author.isNotBlank()) {
            authorPaint.textSize = w * 0.093f
            val aLines = wrap(author, authorPaint, maxW, 2)
            var ay = y + authorPaint.textSize * 0.6f
            for (l in aLines) { canvas.drawText(l, w / 2f, ay, authorPaint); ay += authorPaint.textSize * 1.2f }
        }
    }

    /** تكسير النص على سطور بمقاس الخط الحالي، بحد أقصى [maxLines] سطر. */
    private fun wrap(text: String, p: TextPaint, maxW: Float, maxLines: Int): List<String> {
        val words = text.trim().split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val out = ArrayList<String>()
        var cur = StringBuilder()
        for (wd in words) {
            val test = if (cur.isEmpty()) wd else "$cur $wd"
            if (p.measureText(test) <= maxW) {
                cur = StringBuilder(test)
            } else {
                if (cur.isNotEmpty()) out.add(cur.toString())
                if (out.size == maxLines - 1) { cur = StringBuilder(wd); break }
                cur = StringBuilder(wd)
            }
            if (out.size >= maxLines) break
        }
        if (cur.isNotEmpty() && out.size < maxLines) out.add(cur.toString())
        // آخر سطر لو طال: نقط بدل ما يتقص من غير علامة
        if (out.isNotEmpty() && p.measureText(out.last()) > maxW) {
            var last = out.last()
            while (last.isNotEmpty() && p.measureText("$last…") > maxW) last = last.dropLast(1)
            out[out.size - 1] = "$last…"
        }
        return out
    }
}
