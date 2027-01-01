package com.daftari.app.build.blk5

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * عدة البناء لشاشات ٢٦–٤٠ (حزمة blk5).
 *
 * الألوان الأربعة مقيسة من التصميم: كحلي #0A1224 · كريمي #F8F1E0 · ذهبي #C9A227 · زمردي #0F3D2E.
 * (كان مكتوب «أزرق #1E3A6E» — الأزرق خرج من اللوحة ٢٥ ديسمبر، ومصدره `design/diya_tokens.json`.)
 * الباقي مش ألوان جديدة — تدرّجات شفافية من الأربعة دول (نفس اللون بألفا أو مخلوط بالكريمي/الكحلي).
 *
 * الملف ده مالوش أي اعتماد غير على أندرويد نفسه: مفيش R ولا أي ملف مشترك،
 * عشان ينزل في الشجرة من غير ما يلمس حاجة. الخطوط بتتقرا بالاسم من الموارد
 * (getIdentifier) بدل ثوابت R.
 */
object B5 {

    // ===== اللوحة =====
    val NAVY = com.daftari.app.ui.design.DesignTokens.BG          // خلفية الشاشة
    // ٢٨ ديسمبر ٢٠٢٦ — لوحة ٧٤ المعتمدة: كارت #F8F1E0 ونص ثانوي #74777B.
    val SUB74 = com.daftari.app.ui.design.DesignTokens.SUB74
    val CREAM = com.daftari.app.ui.design.DesignTokens.CREAM         // الكروت
    val GOLD = com.daftari.app.ui.design.DesignTokens.GOLD          // الذهبي
    /** ذهبي-نص على الورق (٦٫٣٥:١ على الكريمي) — الذهبي نفسه ٢٫١٥:١، مش يصلح نص. */
    val GOLD_INK = com.daftari.app.ui.design.DesignTokens.GOLD_INK
    // ٢٧ ديسمبر ٢٠٢٧ — **`BLUE` كان بيشاور على `DesignTokens.EMERALD` وقيمته `#0F3D2E`
    // أخضر زمردي، مش أزرق.** النتيجة: شيبس «الكل» والتاب النشط والأزرار طلعوا خضر في
    // لقطة `Lib:hub` (52108112447) والأصل أزرق `#1F3B6F`. الاسم كان بيكدب والقيمة معاه.
    const val BLUE = 0xFF1F3B6F.toInt()                              // الأزرق المعتمد (§١٧)

    /** كحلي أفتح بدرجة واحدة: أرضية الحقول والتابات على الخلفية */
    const val NAVY_FIELD = 0xFF131C33.toInt()
    /** خط فاصل على الكحلي */
    const val NAVY_LINE = 0xFF26314C.toInt()
    /** شريط سفلي أغمق من الخلفية */
    const val NAVY_BAR = 0xFF0B1322.toInt()
    /** نص ثانوي على الكحلي: كريمي بشفافية ٦٥٪ */
    const val CREAM_65 = 0xA6F8F1E0.toInt()
    /** نص ثانوي على الكحلي: كريمي بشفافية ٤٥٪ */
    /** ٤٥٪ كريمي = **٤٫٠٥:١** على `NAVY_FIELD` — تحت ٤٫٥، ممنوع للنص. للنص استخدم [CREAM_65] (٦٫٩٧:١). */
    const val CREAM_45 = 0x73F8F1E0.toInt()
    /** نص ثانوي على الكريمي: كحلي بشفافية ٥٨٪ */
    // ٢٨ ديسمبر ٢٠٢٦ — كان كحلي بشفافية ٥٨٪ (بيرسم #6F727A = ٤٫٢٦:١ على الكريمي القديم).
    // بقى الدور المسجّل في المصدر الواحد: أفتح قيمة بتعدّي ٤٫٥:١ على كريمي لوحة ٧٤.
    val MUTED_ON_CREAM = com.daftari.app.ui.design.DesignTokens.SUB_ON_CREAM
    /** خط فاصل داخل الكروت الكريمي */
    const val CREAM_LINE = 0x1F0A1224.toInt()
    /** ذهبي باهت للأيقونات غير المفعّلة */
    const val GOLD_55 = 0x8CC9A227.toInt()

    /** حلقة فاتحة حول أيقونة صف على كريمي (§١٩) — الذهبي مش بيرسم حلقات. */
    // ٢٧ ديسمبر ٢٠٢٦ — الحلقة كانت ٠٫٢ شفافية = **٢٫١٦:١** على الكريمي (الحد ٣:١ لحد
    // غير النص). ٠٫٥٥ = **٤٫٠٣:١**.
    const val RING_LIGHT = 0x8C0A1224.toInt()

    // ===== مقاسات =====
    fun dp(c: Context, v: Float): Int = (v * c.resources.displayMetrics.density + 0.5f).toInt()

    // ===== خطوط =====
    private fun fontId(c: Context, name: String): Int =
        try { c.resources.getIdentifier(name, "font", c.packageName) } catch (e: Throwable) { 0 }

    /** خطّاف لاختبار الرندر: يحمّل الخط من ملف بدل الموارد. في التطبيق بيفضل null. */
    var faceHook: ((Context, String) -> Typeface?)? = null

    fun face(c: Context, name: String, fallback: String = "sans-serif"): Typeface =
        try {
            faceHook?.invoke(c, name)?.let { return it }
            val id = fontId(c, name)
            if (id != 0) c.resources.getFont(id) else Typeface.create(fallback, Typeface.NORMAL)
        } catch (e: Throwable) { Typeface.create(fallback, Typeface.NORMAL) }

    fun cairoBold(c: Context) = face(c, "cairo_bold", "sans-serif-medium")
    fun cairo(c: Context) = face(c, "cairo", "sans-serif")
    fun amiriBold(c: Context) = face(c, "amiri_bold", "serif")
    fun quranFace(c: Context) = face(c, "kfgqpc_hafs", "serif")

    // ===== نص =====
    fun tv(c: Context, t: String, size: Float, color: Int): TextView = TextView(c).apply {
        // ١ يناير ٢٠٢٧ — **نص فيه تشكيل ⇒ Amiri** (قرار Main). نفس قاعدة B4.text وB2.t.
        // و**أميرى تحت ١٣sp ممنوع**: الحركات بتتقارب من الحروف. الحجم بيترفع للحد.
        val amiriFace = com.daftari.app.Tashkeel.has(t)
        text = t; textSize = com.daftari.app.Tashkeel.size(size, amiriFace); setTextColor(color)
        if (amiriFace) {
            try { typeface = c.resources.getFont(com.daftari.app.R.font.amiri) } catch (e: Throwable) {}
        }
        includeFontPadding = false
        setTextDirection(TextView.TEXT_DIRECTION_RTL)
        gravity = Gravity.RIGHT
    }

    fun title(c: Context, t: String): TextView = tv(c, t, 26f, CREAM).apply {
        typeface = cairoBold(c); gravity = Gravity.CENTER
        setPadding(0, dp(c, 6f), 0, dp(c, 2f))
    }

    /** سطر تحت العنوان: «الرقية · المأثور · القرآن» أو التاريخ */
    fun sub(c: Context, t: String, top: Int = 4): TextView = tv(c, t, 13f, CREAM_65).apply {
        typeface = cairo(c); gravity = Gravity.CENTER
        setPadding(0, dp(c, top.toFloat()), 0, 0)
    }

    /** عنوان قسم ذهبي فوق الكارت */
    fun section(c: Context, t: String): TextView = tv(c, t, 14f, CREAM).apply {
        typeface = cairoBold(c)
        setPadding(dp(c, 4f), dp(c, 16f), dp(c, 4f), dp(c, 6f))
    }

    /** سطر داخل كارت: عنوان + وصف */
    fun rowTitle(c: Context, t: String): TextView = tv(c, t, 16f, NAVY).apply { typeface = cairoBold(c) }
    fun rowSub(c: Context, t: String): TextView = tv(c, t, 13f, MUTED_ON_CREAM).apply {
        typeface = cairo(c); setPadding(0, dp(c, 2f), 0, 0)
    }

    /** نص قرآني/دعاء بخط المصحف */
    fun scripture(c: Context, t: String, size: Float = 20f, color: Int = NAVY, center: Boolean = false): TextView =
        tv(c, t, size, color).apply {
            typeface = quranFace(c)
            setLineSpacing(0f, 1.85f)
            gravity = if (center) Gravity.CENTER else Gravity.RIGHT
        }

    /**
     * بلاسهولدر نص شرعي: أي آية أو حديث مش موجود في الشجرة بيتكتب كده،
     * مش بنخترع نص. واضح للمستخدم إنه محتوى لسه ما اتوصلش.
     */
    fun placeholder(c: Context, what: String): TextView = tv(c, what, 14f, MUTED_ON_CREAM).apply {
        typeface = cairo(c)
        setLineSpacing(0f, 1.5f)
        gravity = Gravity.CENTER
        setPadding(dp(c, 8f), dp(c, 10f), dp(c, 8f), dp(c, 10f))
        background = roundRect(dp(c, 10f).toFloat(), Color.TRANSPARENT, 0x33C9A227.toInt(), dp(c, 1f))
    }

    // ===== أشكال =====
    fun roundRect(radius: Float, fill: Int, stroke: Int = 0, strokeWidth: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(fill)
            if (strokeWidth > 0) setStroke(strokeWidth, stroke)
        }

    fun pill(c: Context, fill: Int, stroke: Int = 0): GradientDrawable =
        roundRect(dp(c, 22f).toFloat(), fill, stroke, if (stroke != 0) dp(c, 1f) else 0)

    /** الكارت الكريمي */
    fun card(c: Context, pad: Int = 16): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        background = roundRect(dp(c, 16f).toFloat(), CREAM)
        setPadding(dp(c, pad.toFloat()), dp(c, 14f), dp(c, pad.toFloat()), dp(c, 14f))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(c, 8f) }
    }

    fun divider(c: Context, onCream: Boolean = true): View = View(c).apply {
        setBackgroundColor(if (onCream) CREAM_LINE else NAVY_LINE)
        layoutParams = LinearLayout.LayoutParams(-1, dp(c, 1f)).apply {
            topMargin = dp(c, 10f); bottomMargin = dp(c, 10f)
        }
    }

    fun spacer(c: Context, h: Int): View = View(c).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(c, h.toFloat()))
    }

    // ===== أيقونات =====
    const val ICON_BOOK = 1
    const val ICON_LIST = 2
    const val ICON_BEADS = 3
    const val ICON_GRID = 4
    const val ICON_HOME = 5
    const val ICON_MOSQUE = 6
    const val ICON_SUN = 7
    const val ICON_BELL = 8
    const val ICON_HEART = 9
    const val ICON_STAR = 10
    const val ICON_LAYERS = 11
    const val ICON_LEAF = 12
    const val ICON_GEAR = 13
    const val ICON_MOON = 14
    const val ICON_CLOCK = 15
    const val ICON_SEARCH = 16
    const val ICON_PLAY = 17
    const val ICON_SHIELD = 18
    const val ICON_BOOKMARK = 19

    /** دائرة أيقونة: أزرق بحد ذهبي، أيقونة كريمي — زي التصميم */
    fun iconCircle(c: Context, icon: Int, sizeDp: Int = 40, filled: Boolean = true): FrameLayout {
        val box = FrameLayout(c)
        val size = dp(c, sizeDp.toFloat())
        box.layoutParams = LinearLayout.LayoutParams(size, size)
        box.background = roundRect(size / 2f, if (filled) BLUE else Color.TRANSPARENT, if (filled) GOLD_55 else RING_LIGHT, dp(c, 1f))
        box.addView(IconView(c, icon, if (filled) CREAM else MUTED_ON_CREAM, (sizeDp * 0.52f).toInt()),
            FrameLayout.LayoutParams(dp(c, sizeDp * 0.52f), dp(c, sizeDp * 0.52f)).apply { gravity = Gravity.CENTER })
        return box
    }

    private class IconView(c: Context, private val icon: Int, private val tint: Int, sizeDp: Int) : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint; style = Paint.Style.STROKE; strokeWidth = 1.7f
            strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        private val side = dp(c, sizeDp.toFloat())

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            setMeasuredDimension(side, side)
        }

        override fun onDraw(canvas: Canvas) {
            val k = width / 24f
            canvas.save(); canvas.scale(k, k)
            val fill = Paint(p).apply { style = Paint.Style.FILL }
            when (icon) {
                ICON_BOOK -> {
                    val path = Path()
                    path.moveTo(12f, 6.5f); path.lineTo(12f, 19f)
                    path.moveTo(12f, 6.5f); path.cubicTo(9.5f, 4.8f, 6.5f, 4.6f, 4f, 5f); path.lineTo(4f, 17.6f)
                    path.cubicTo(6.5f, 17.2f, 9.5f, 17.4f, 12f, 19f)
                    path.moveTo(12f, 6.5f); path.cubicTo(14.5f, 4.8f, 17.5f, 4.6f, 20f, 5f); path.lineTo(20f, 17.6f)
                    path.cubicTo(17.5f, 17.2f, 14.5f, 17.4f, 12f, 19f)
                    canvas.drawPath(path, p)
                }
                ICON_LIST -> {
                    for (i in 0..2) {
                        val y = 7f + i * 5f
                        canvas.drawCircle(5.5f, y, 1.3f, fill)
                        canvas.drawLine(9f, y, 19f, y, p)
                    }
                }
                ICON_BEADS -> {
                    for (i in 0 until 9) {
                        val a = Math.PI * 2 * i / 9.0
                        canvas.drawCircle((12 + 6.6 * Math.cos(a)).toFloat(), (12.6 + 6.6 * Math.sin(a)).toFloat(), 1.5f, fill)
                    }
                    canvas.drawLine(12f, 3.4f, 12f, 5.6f, p)
                }
                ICON_GRID -> {
                    canvas.drawRoundRect(RectF(4f, 4f, 11f, 11f), 1.6f, 1.6f, p)
                    canvas.drawRoundRect(RectF(13f, 4f, 20f, 11f), 1.6f, 1.6f, p)
                    canvas.drawRoundRect(RectF(4f, 13f, 11f, 20f), 1.6f, 1.6f, p)
                    canvas.drawRoundRect(RectF(13f, 13f, 20f, 20f), 1.6f, 1.6f, p)
                }
                ICON_HOME -> {
                    canvas.drawPath(Path().apply {
                        moveTo(3.6f, 11f); lineTo(12f, 3.8f); lineTo(20.4f, 11f)
                    }, p)
                    canvas.drawPath(Path().apply {
                        moveTo(6f, 10f); lineTo(6f, 20f); lineTo(18f, 20f); lineTo(18f, 10f)
                    }, p)
                }
                ICON_MOSQUE -> {
                    canvas.drawArc(RectF(7f, 6f, 17f, 16f), 180f, 180f, false, p)
                    canvas.drawLine(7f, 11f, 7f, 20f, p)
                    canvas.drawLine(17f, 11f, 17f, 20f, p)
                    canvas.drawLine(3.5f, 20f, 20.5f, 20f, p)
                    canvas.drawLine(4.5f, 20f, 4.5f, 14f, p)
                    canvas.drawLine(19.5f, 20f, 19.5f, 14f, p)
                }
                ICON_SUN -> {
                    canvas.drawCircle(12f, 12f, 4.2f, p)
                    for (i in 0 until 8) {
                        val a = Math.PI * 2 * i / 8.0
                        canvas.drawLine((12 + 6.4 * Math.cos(a)).toFloat(), (12 + 6.4 * Math.sin(a)).toFloat(),
                            (12 + 8.6 * Math.cos(a)).toFloat(), (12 + 8.6 * Math.sin(a)).toFloat(), p)
                    }
                }
                ICON_BELL -> {
                    canvas.drawPath(Path().apply {
                        moveTo(7f, 17f); lineTo(17f, 17f)
                        moveTo(9f, 17f); lineTo(9f, 11f)
                        cubicTo(9f, 7.6f, 15f, 7.6f, 15f, 11f)
                        lineTo(15f, 17f)
                    }, p)
                    canvas.drawLine(12f, 5f, 12f, 7.4f, p)
                    canvas.drawArc(RectF(10.2f, 17f, 13.8f, 20f), 0f, 180f, false, p)
                }
                ICON_HEART -> canvas.drawPath(Path().apply {
                    moveTo(12f, 20f)
                    cubicTo(5.4f, 14.6f, 3.6f, 11.4f, 3.6f, 8.8f)
                    cubicTo(3.6f, 6.2f, 5.6f, 4.4f, 8f, 4.4f)
                    cubicTo(9.8f, 4.4f, 11.2f, 5.4f, 12f, 6.8f)
                    cubicTo(12.8f, 5.4f, 14.2f, 4.4f, 16f, 4.4f)
                    cubicTo(18.4f, 4.4f, 20.4f, 6.2f, 20.4f, 8.8f)
                    cubicTo(20.4f, 11.4f, 18.6f, 14.6f, 12f, 20f)
                }, p)
                ICON_STAR -> {
                    val path = Path()
                    for (i in 0 until 10) {
                        val r = if (i % 2 == 0) 8.4f else 3.6f
                        val a = -Math.PI / 2 + Math.PI * i / 5.0
                        val x = (12 + r * Math.cos(a)).toFloat(); val y = (12.6f + r * Math.sin(a)).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close(); canvas.drawPath(path, p)
                }
                ICON_LAYERS -> {
                    for (i in 0..2) {
                        val y = 7f + i * 4.6f
                        canvas.drawPath(Path().apply {
                            moveTo(12f, y - 3f); lineTo(19f, y); lineTo(12f, y + 3f); lineTo(5f, y); close()
                        }, p)
                    }
                }
                ICON_LEAF -> {
                    canvas.drawPath(Path().apply {
                        moveTo(5f, 19f)
                        cubicTo(5f, 10f, 12f, 4.6f, 19f, 4.6f)
                        cubicTo(19f, 13.6f, 12f, 19f, 5f, 19f)
                    }, p)
                    canvas.drawLine(5.6f, 18.4f, 15f, 9f, p)
                }
                ICON_GEAR -> {
                    canvas.drawCircle(12f, 12f, 3.6f, p)
                    for (i in 0 until 8) {
                        val a = Math.PI * 2 * i / 8.0
                        canvas.drawLine((12 + 5.6 * Math.cos(a)).toFloat(), (12 + 5.6 * Math.sin(a)).toFloat(),
                            (12 + 8.4 * Math.cos(a)).toFloat(), (12 + 8.4 * Math.sin(a)).toFloat(), p)
                    }
                }
                ICON_MOON -> canvas.drawPath(Path().apply {
                    moveTo(15.5f, 4.4f)
                    cubicTo(9.6f, 5.4f, 6.4f, 12.4f, 10.2f, 17.4f)
                    cubicTo(12.6f, 20.6f, 16.6f, 20.2f, 18.6f, 18.2f)
                    cubicTo(12.4f, 18.4f, 9.4f, 10.4f, 15.5f, 4.4f)
                }, p)
                ICON_CLOCK -> {
                    canvas.drawCircle(12f, 12f, 7.6f, p)
                    canvas.drawLine(12f, 7.4f, 12f, 12.4f, p)
                    canvas.drawLine(12f, 12.4f, 15.4f, 14.2f, p)
                }
                ICON_SEARCH -> {
                    canvas.drawCircle(10.6f, 10.6f, 5.6f, p)
                    canvas.drawLine(14.8f, 14.8f, 19.4f, 19.4f, p)
                }
                ICON_PLAY -> canvas.drawPath(Path().apply {
                    moveTo(8.4f, 5.6f); lineTo(18.4f, 12f); lineTo(8.4f, 18.4f); close()
                }, fill)
                ICON_SHIELD -> canvas.drawPath(Path().apply {
                    moveTo(12f, 3.4f); lineTo(19f, 6.2f); lineTo(19f, 12f)
                    cubicTo(19f, 16.2f, 16f, 19.2f, 12f, 20.8f)
                    cubicTo(8f, 19.2f, 5f, 16.2f, 5f, 12f)
                    lineTo(5f, 6.2f); close()
                }, p)
                ICON_BOOKMARK -> canvas.drawPath(Path().apply {
                    moveTo(6.6f, 4.4f); lineTo(17.4f, 4.4f); lineTo(17.4f, 20f)
                    lineTo(12f, 15.6f); lineTo(6.6f, 20f); close()
                }, p)
            }
            canvas.restore()
        }
    }

    // ===== مكوّنات =====
    /** شريحة نصية صغيرة (زي «7 آيات» أو «3 مرات») */
    fun chip(c: Context, text: String, onCream: Boolean = true, icon: Int = 0): LinearLayout {
        val row = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pill(c, if (onCream) BLUE else NAVY_FIELD, if (onCream) 0 else NAVY_LINE)
            setPadding(dp(c, 10f), dp(c, 5f), dp(c, 10f), dp(c, 5f))
        }
        row.addView(tv(c, text, 12f, if (onCream) CREAM else CREAM_65).apply {
            typeface = cairoBold(c); gravity = Gravity.CENTER
        })
        if (icon != 0) {
            val f = FrameLayout(c)
            f.layoutParams = LinearLayout.LayoutParams(dp(c, 16f), dp(c, 16f)).apply { marginStart = dp(c, 6f) }
            f.addView(IconView(c, icon, if (onCream) CREAM else CREAM_65, 12), FrameLayout.LayoutParams(dp(c, 12f), dp(c, 12f)).apply { gravity = Gravity.CENTER })
            row.addView(f)
        }
        return row
    }

    /** شريحة عدّاد: «٣ مرات» + أيقونة سبحة، زي التصميم */
    fun countChip(c: Context, n: String, unit: String = "مرات"): LinearLayout =
        LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pill(c, BLUE)
            setPaddingRelative(dp(c, 12f), dp(c, 6f), dp(c, 10f), dp(c, 6f))
            val ic = FrameLayout(c)
            ic.layoutParams = LinearLayout.LayoutParams(dp(c, 18f), dp(c, 18f))
            ic.addView(IconView(c, ICON_BEADS, CREAM, 14), FrameLayout.LayoutParams(dp(c, 14f), dp(c, 14f)).apply { gravity = Gravity.CENTER })
            addView(ic)
            addView(tv(c, unit, 12f, CREAM_65).apply { typeface = cairoBold(c); setPaddingRelative(dp(c, 8f), 0, dp(c, 6f), 0) })
            addView(tv(c, n, 13f, CREAM).apply { typeface = cairoBold(c) })
        }

    /** تبويبات مقسّمة: active كريمي (نمط الشاشات ٢٦–٣٢) أو أزرق (نمط ٣٤–٤٠) */
    fun tabs(c: Context, items: List<String>, selected: Int, blueActive: Boolean = false): LinearLayout {
        val row = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = pill(c, NAVY_FIELD, NAVY_LINE)
            setPadding(dp(c, 4f), dp(c, 4f), dp(c, 4f), dp(c, 4f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(c, 14f) }
        }
        items.forEachIndexed { i, s ->
            val on = i == selected
            val t = tv(c, s, 13f, if (on) (if (blueActive) CREAM else NAVY) else CREAM_65).apply {
                typeface = cairoBold(c); gravity = Gravity.CENTER
                setPadding(dp(c, 6f), dp(c, 9f), dp(c, 6f), dp(c, 9f))
                background = when {
                    on && blueActive -> pill(c, BLUE)
                    on -> pill(c, CREAM)
                    else -> null
                }
            }
            row.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        }
        return row
    }

    /** حقل بحث: خلفية كحلية، أيقونة بحث، ونص خفيف */
    fun searchField(c: Context, hint: String, trailingChevron: Boolean = true): LinearLayout =
        LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pill(c, NAVY_FIELD, NAVY_LINE)
            setPadding(dp(c, 14f), dp(c, 10f), dp(c, 14f), dp(c, 10f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(c, 14f) }
            val ic = FrameLayout(c)
            ic.layoutParams = LinearLayout.LayoutParams(dp(c, 20f), dp(c, 20f))
            ic.addView(IconView(c, ICON_SEARCH, CREAM_65, 16), FrameLayout.LayoutParams(dp(c, 16f), dp(c, 16f)).apply { gravity = Gravity.CENTER })
            addView(ic)
            addView(tv(c, hint, 14f, CREAM_65).apply {
                typeface = cairo(c); setPaddingRelative(dp(c, 10f), 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            if (trailingChevron) {
                val ch = TextView(c).apply {
                    text = "‹"; textSize = 18f; setTextColor(MUTED_ON_CREAM); textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(dp(c, 22f), -2)
                }
                addView(ch)
            }
        }

    /** صف داخل كارت: (نص) + (أيقونة دائرية أو عدّاد) — RTL: النص يمين، الأيقونة شمال */
    fun cardRow(c: Context, title: String, sub: String?, trailing: View?, leading: View? = null, chevron: Boolean = false): LinearLayout =
        LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(c, 10f), 0, dp(c, 10f))
            val textCol = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            textCol.addView(rowTitle(c, title))
            if (sub != null) textCol.addView(rowSub(c, sub))
            addView(textCol)
            if (trailing != null) {
                val lp = (trailing.layoutParams as? LinearLayout.LayoutParams) ?: LinearLayout.LayoutParams(-2, -2)
                lp.marginEnd = dp(c, 12f)
                trailing.layoutParams = lp
                addView(trailing)
            }
            if (chevron) addView(TextView(c).apply {
                text = "‹"; textSize = 20f; setTextColor(MUTED_ON_CREAM); textDirection = View.TEXT_DIRECTION_LTR
                layoutParams = LinearLayout.LayoutParams(dp(c, 18f), -2)
            })
            if (leading != null) {
                val lp = (leading.layoutParams as? LinearLayout.LayoutParams) ?: LinearLayout.LayoutParams(-2, -2)
                lp.marginStart = dp(c, 10f)
                leading.layoutParams = lp
                addView(leading)
            }
        }

    /** مفتاح تشغيل/إيقاف مرسوم (ذهبي مفعّل، رمادي مطفي) */
    fun toggle(c: Context, on: Boolean): View = SwitchView(c, on)

    private class SwitchView(c: Context, private val on: Boolean) : View(c) {
        private val track = Paint(Paint.ANTI_ALIAS_FLAG)
        private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF10203A.toInt() }
        private val w = dp(c, 46f); private val h = dp(c, 26f); private val gap = dp(c, 2f)

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) { setMeasuredDimension(w, h) }

        override fun onDraw(canvas: Canvas) {
            track.color = if (on) GOLD else 0xFF3A4459.toInt()
            val r = h / 2f
            canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, track)
            val kr = r - gap
            val cx = if (on) w - r else r
            canvas.drawCircle(cx, r, kr, knob)
        }
    }

    /** عدّاد «+ قيمة −» في كبسولة */
    fun stepper(c: Context, value: String, unit: String = "د"): LinearLayout =
        LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pill(c, Color.TRANSPARENT, CREAM_LINE)
            setPadding(dp(c, 4f), dp(c, 2f), dp(c, 4f), dp(c, 2f))
            addView(stepBtn(c, "−"))
            addView(tv(c, "$unit $value", 13f, NAVY).apply {
                typeface = cairoBold(c); gravity = Gravity.CENTER
                setPadding(dp(c, 10f), dp(c, 6f), dp(c, 10f), dp(c, 6f))
            })
            addView(stepBtn(c, "+"))
        }

    private fun stepBtn(c: Context, s: String): TextView = TextView(c).apply {
        text = s; textSize = 16f; setTextColor(NAVY); gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(dp(c, 26f), dp(c, 26f))
        typeface = cairoBold(c)
    }

    /** شريط تقدّم رفيع */
    fun progress(c: Context, percent: Int): View = ProgressView(c, percent)

    private class ProgressView(c: Context, private val pct: Int) : View(c) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val h = dp(c, 6f)

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            setMeasuredDimension(View.MeasureSpec.getSize(widthMeasureSpec), h)
        }

        override fun onDraw(canvas: Canvas) {
            val r = h / 2f
            paint.color = 0x1F0A1224
            canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), h.toFloat()), r, r, paint)
            paint.color = GOLD
            val fw = width * (pct.coerceIn(0, 100) / 100f)
            if (fw > 0f) canvas.drawRoundRect(RectF(0f, 0f, fw, h.toFloat()), r, r, paint)
        }
    }

    /** زر ذهبي/أزرق كامل العرض */
    fun button(c: Context, text: String, gold: Boolean = true, onClick: (() -> Unit)? = null): TextView =
        // ٢٧ ديسمبر ٢٠٢٦ — الذهبي ما بيتعبّاش أبدًا (§١٧): الزر أزرق مليان، والنص كريمي.
        // الپارامتر `gold` اتساب للتوقيع بس ومش بيأثر على اللون.
        tv(c, text, 15f, CREAM).apply {
            typeface = cairoBold(c); gravity = Gravity.CENTER
            background = pill(c, BLUE)
            setPadding(dp(c, 18f), dp(c, 12f), dp(c, 18f), dp(c, 12f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(c, 12f) }
            isClickable = true
            setOnClickListener { onClick?.invoke() ?: toast(c, "هيتوصل بالتنقل عند الدمج") }
        }

    fun toast(c: Context, m: String) { try { Toast.makeText(c, m, Toast.LENGTH_SHORT).show() } catch (e: Throwable) { } }

    // ===== الشريط السفلي =====
    /**
     * الشريط السفلي زي الموكاب. مرسوم جوه الشاشة عشان اللقطة تطابق التصميم؛
     * لو الـhost بيرسم شريطه بنفسه، امسح النداء لـbar() وسيب الباقي.
     */
    fun bar(c: Context, active: Int): View {
        val wrap = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(NAVY_BAR, NAVY_BAR))
        }
        wrap.addView(View(c).apply {
            setBackgroundColor(NAVY_LINE)
            layoutParams = LinearLayout.LayoutParams(-1, dp(c, 1f))
        })
        val row = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(c, 6f), dp(c, 8f), dp(c, 6f), dp(c, 8f))
        }
        val items = listOf(
            Triple("الرئيسية", ICON_HOME, 0),
            Triple("المصحف", ICON_BOOK, 1),
            Triple("الأذكار", ICON_LIST, 2),
            Triple("السبحة", ICON_BEADS, 3),
            Triple("المزيد", ICON_GRID, 4)
        )
        items.forEach { (label, icon, idx) ->
            val on = idx == active
            val cell = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(c, 4f), dp(c, 6f), dp(c, 4f), dp(c, 6f))
                if (on) background = roundRect(dp(c, 14f).toFloat(), BLUE, GOLD, dp(c, 1f))
            }
            val icBox = FrameLayout(c)
            icBox.layoutParams = LinearLayout.LayoutParams(dp(c, 20f), dp(c, 20f))
            icBox.addView(IconView(c, icon, if (on) CREAM else CREAM_45, 18),
                FrameLayout.LayoutParams(dp(c, 18f), dp(c, 18f)).apply { gravity = Gravity.CENTER })
            cell.addView(icBox)
            cell.addView(tv(c, label, 10f, if (on) CREAM else CREAM_65).apply {
                typeface = cairo(c); gravity = Gravity.CENTER; setPadding(0, dp(c, 3f), 0, 0)
            })
            row.addView(cell, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(c, 3f); marginEnd = dp(c, 3f) })
        }
        wrap.addView(row)
        return wrap
    }

    // ===== الهيكل =====
    /**
     * شاشة كاملة: خلفية كحلية، إطار ذهبي رفيع حوالين كل حاجة، ترويسة (عنوان + سطرين)،
     * محتوى قابل للتمرير، وشريط سفلي.
     */
    fun screen(c: Context, title: String, sub1: String?, sub2: String?, active: Int, content: LinearLayout.() -> Unit): View {
        val root = FrameLayout(c).apply { setBackgroundColor(NAVY) }
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val frame = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = roundRect(dp(c, 18f).toFloat(), Color.TRANSPARENT, GOLD, dp(c, 1f))
            layoutParams = FrameLayout.LayoutParams(-1, -1).apply {
                setMargins(dp(c, 6f), dp(c, 6f), dp(c, 6f), dp(c, 6f))
            }
        }
        val head = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(c, 16f), dp(c, 8f), dp(c, 16f), dp(c, 4f))
        }
        head.addView(title(c, title))
        if (sub1 != null) head.addView(sub(c, sub1))
        if (sub2 != null) head.addView(sub(c, sub2, 2))
        frame.addView(head)

        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(c, 14f), 0, dp(c, 14f), dp(c, 24f))
        }
        col.content()
        val sv = ScrollView(c).apply {
            isVerticalScrollBarEnabled = false; clipToPadding = false; isFillViewport = true
            addView(col)
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        frame.addView(sv)
        frame.addView(bar(c, active))
        root.addView(frame)
        return root
    }

    /** عنوان الشاشة الثانوي الموحّد: «الوصف» ثم سطر التاريخ المحسوب من الجهاز (`B2.dateLine`). */
}
