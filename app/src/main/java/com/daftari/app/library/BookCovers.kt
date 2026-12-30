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
    // ٢٢ ديسمبر ٢٠٢٦ — **الغلاف كان ٥٤×٨١dp = ١٤٧×٢٢١px = ١٣٫٦٪ من عرض الشاشة**،
    // وحرف العنوان جوّاه ~١٠px — مش مقروء على ١× (قياس المراجع). بقى ٧٢×١٠٨dp =
    // ١٩٨×٢٩٧px = ١٨٫٣٪، والحرف ~١٣px. الغلاف في القايمة مش عنصر تزييني: هو اللي
    // بيفرّق «البداية والنهاية ج١» عن «ج٢».
    const val W_DP = 72
    const val H_DP = 108

    /**
     * خريطة الغلاف ← الكتاب. المفاتيح من الشجرة نفسها:
     * - فهرس الحديث (`hadith/index.json`): bukhari · muslim · abudawud · tirmidhi · nasai · ibnmajah · malik
     * - فهرس المكتبة (`library/books` ملفات jsonl): 12991 الأدب المفرد · 1956 الأذكار · 23708 البداية والنهاية (جزءين)
     * ملاحظة: شرطة النجمة اللي بعد سلاش (علامة بداية تعليق) جوّه تعليق كوتلن بتفتح
     * تعليق متداخل وما بيتقفلش — الكومبايلر قال `BookCovers.kt:246:1 Unclosed comment`،
     * والسبب كان اسم المسار ده مكتوب بالشكل ده. اتكتب هنا بالكلام مش بالرمز.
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

    /**
     * معرّف كتاب المكتبة (بادئة اسم الملف) ← الغلاف.
     *
     * ٢٥ ديسمبر ٢٠٢٦ — **الخريطة دي كانت بتحفّر اسم كتاب على غلاف كتاب تاني.**
     * `cover-09` محفور عليه «الأربعون النووية» وكان مربوط بـ`1956` الأذكار،
     * و`cover-10/11` محفور عليهم «تفسير القرآن العظيم ج١/ج٢» وكانوا مربوطين
     * بالبداية والنهاية. المستخدم يفتح الأذكار يلاقي غلاف مكتوب عليه اسم كتاب تاني.
     *
     * القاعدة اللي الحارس بيفرضها: **الغلاف يتّراجع مع `library2/catalog.json`
     * والاسم المحفور عليه قبل الربط.** الكتاب اللي غلافه المحفور مش باسمه ما بياخدش
     * غلاف صورة — بيرجع للغلاف المطبعي اللي بيقرا الاسم من الفهرس، وده أصح.
     */
    private val LIBRARY = mapOf(
        "12991" to "covers/cover-08.jpg",   // الأدب المفرد — محفور باسمه
        "940" to "covers/cover-09.jpg",     // الأربعون النووية — محفور باسمه (كان مربوط بالأذكار بالغلط)
        // ٣٠ ديسمبر ٢٠٢٦ — التلاتة دول محفور عليهم اسم الكتاب نفسه، والكتاب موجود في
        // `library2/catalog.json` (1956_adhkar · 23708_bidaya-wa-nihaya بجزئين).
        "1956" to "covers/cover-15.jpg",        // الأذكار للنووي — محفور باسمه
        "23708.001" to "covers/cover-16.jpg",   // البداية والنهاية ج١ — محفور باسمه
        "23708.002" to "covers/cover-17.jpg"    // البداية والنهاية ج٢ — محفور باسمه
    )

    /** غلاف كتاب حديث من مفتاح الفهرس. */
    fun forHadith(key: String): String? = HADITH[key]

    /**
     * غلاف كتاب مكتبة. [bookId] زي `12991_adab-mufrad` أو `23708_bidaya-wa-nihaya`،
     * و[srcFile] زي `23708_bidaya-wa-nihaya.002` (لتمييز الأجزاء). البادئة الرقمية هي المفتاح.
     */
    fun forLibrary(bookId: String, srcFile: String = ""): String? {
        // ٢٥ ديسمبر ٢٠٢٦ — كانت `bookId.takeWhile { it.isDigit() }` وبس، فمعرّف زي
        // `tafsir` أو `usd` أو `nasikh` بيرجّع نصًا فاضيًا و`null` من أول سطر:
        // **عشرات كتب المكتبة مستحيل يظهر لها غلاف** مهما حفرنا، لأن معرّفاتها مش أرقام.
        // المفتاح بقى المعرّف كامل، والبادئة الرقمية مسار احتياطي للتوافق.
        val key = bookId.substringBefore('.')
        if (key.isEmpty()) return null
        val num = key.takeWhile { it.isDigit() }
        val part = Regex("""\.(\d{3})(?:\.[A-Za-z0-9]+)?$""").find(srcFile)?.groupValues?.get(1)
        if (part != null) {
            if (num.isNotEmpty()) LIBRARY["$num.$part"]?.let { return it }
            LIBRARY["$key.$part"]?.let { return it }
        }
        if (num.isNotEmpty()) LIBRARY[num]?.let { return it }
        return LIBRARY[key]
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
                    // ٢١ ديسمبر ٢٠٢٦ — A11yIconTest رفض الصورة من غير وصف
                    // (`صور بلا contentDescription: BookCovers.kt:116`). الوصف اسم الكتاب
                    // نفسه، مش كلمة عامة زي «غلاف»: قارئ الشاشة لازم يقول أي كتاب.
                    contentDescription = title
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

    /**
     * ٢١ ديسمبر ٢٠٢٦ — الألوان **في الكود مش في colors.xml**: حارس B7 بيمنع لمس
     * `values/colors.xml` و`values-night/colors.xml` (ملفات مشتركة)، والرفعة اترفضت
     * لما حاولت. والقراءة **في `onDraw` مش في الـconstructor**: الثيم بيتغيّر من إعدادات
     * النظام والـview ممكن ما يتعادش بناؤه، فلو قُرأ مرة واحدة الغلاف بيفضل بلونه القديم.
     *
     * وفرق الغلاف عن الصفحة في الليلي مقيس: الجلد القديم `#241F1A` على الصفحة
     * `#12100E` = **1.16:1** — الغلاف بيدوب في الصفحة. بقى `#3A322A` = **1.51:1**،
     * والإطار `#D4AF37` على الصفحة = **9.03:1** (كان 4.22). النص 14:1 في الوضعين.
     */
    private fun isNight(): Boolean = (context.resources.configuration.uiMode and
        android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
    private fun bgColor() = if (isNight()) 0xFF3A322A.toInt() else 0xFF2A2118.toInt()
    private fun edgeColor() = if (isNight()) 0xFFD4AF37.toInt() else 0xFFC9A227.toInt()
    private fun inkColor() = if (isNight()) 0xFFF2EDE3.toInt() else 0xFFF8F1E0.toInt()
    private fun ruleColor() = if (isNight()) 0xFFB08D2E.toInt() else 0xFF8C7434.toInt()

    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColor()
        textAlign = Paint.Align.CENTER
        typeface = try { context.resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { Typeface.SERIF }
    }
    private val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColor()
        textAlign = Paint.Align.CENTER
        typeface = try { context.resources.getFont(R.font.amiri) } catch (e: Throwable) { Typeface.SERIF }
    }
    private val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ruleColor(); strokeWidth = 1f }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = edgeColor(); strokeWidth = 1.5f
    }
    private val box = RectF()

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val pad = w * 0.10f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor() }
        framePaint.color = edgeColor()
        rulePaint.color = ruleColor()
        titlePaint.color = inkColor()
        authorPaint.color = inkColor()

        box.set(0f, 0f, w, h)
        canvas.drawRect(box, fill)
        canvas.drawRoundRect(RectF(pad * 0.35f, pad * 0.35f, w - pad * 0.35f, h - pad * 0.35f), w * 0.05f, w * 0.05f, framePaint)

        // ٢١ ديسمبر ٢٠٢٦ — **اسم الكتاب ما يتقصّش أبدًا.** الطريقة القديمة كانت تقصّ آخر
        // سطر بـ«…»، والمراجع رفضها بحق: كتاب لازم يتقرا اسمه كامل على غلافه. دلوقتي:
        // بنجرّب ٤ سطور بأكبر خط، ولو لسه ما دخلش بنصغّر الخط درجات لحد ما يدخل.
        val maxW = w - pad * 2
        val maxH = h * 0.46f          // المساحة المتاحة للعنوان قبل الخط الفاصل
        var size = w * 0.155f
        var lines: List<String>
        while (true) {
            titlePaint.textSize = size
            lines = wrap(title, titlePaint, maxW, 4)
            val total = lines.size * size * 1.18f
            if (fits(title, titlePaint, maxW, lines) && total <= maxH) break
            if (size <= w * 0.075f) break   // أصغر مقاس مقروء على غلاف ٥٤dp
            size *= 0.92f
        }
        val titleLineH = titlePaint.textSize * 1.18f
        var y = h * 0.26f
        for (l in lines) { canvas.drawText(l, w / 2f, y, titlePaint); y += titleLineH }

        canvas.drawLine(w * 0.28f, y - titleLineH * 0.35f, w * 0.72f, y - titleLineH * 0.35f, rulePaint)

        if (author.isNotBlank()) {
            authorPaint.textSize = w * 0.093f
            val aLines = wrap(author, authorPaint, maxW, 2)
            var ay = y + authorPaint.textSize * 0.6f
            for (l in aLines) { canvas.drawText(l, w / 2f, ay, authorPaint); ay += authorPaint.textSize * 1.2f }
        }
    }

    /** كل كلمات العنوان ظهرت في السطور؟ (مفيش كلمة اتقصّت). */
    private fun fits(text: String, p: TextPaint, maxW: Float, lines: List<String>): Boolean {
        val words = text.trim().split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val joined = lines.joinToString(" ").trim()
        if (!joined.contains(words.last())) return false
        return lines.all { p.measureText(it) <= maxW + 0.5f }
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
        // ٢١ ديسمبر ٢٠٢٦ — مفيش «…»: العنوان لازم يتقرا كامل. لو ما دخلش، `onDraw` بيصغّر
        // الخط ويعيد التكسير؛ فالدالة دي بترجّع اللي دخل بس، و`fits()` هي اللي بتحكم.
        return out
    }
}
