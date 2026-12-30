package com.daftari.app.ui.design

import com.daftari.app.ui.design.AppColors
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.R

/**
 * لغة شكل «المصلي» المشتركة: سما متدرجة فوق، كروت بيضا بزوايا كبيرة وظل،
 * دوائر لامعة للأيقونات، ونصوص عربية بخط عريض.
 *
 * القاعدة (قرار المستخدم، 11 ديسمبر 2026): مفيش شاشة تفضل بشكلها القديم؛
 * كل الشاشات تاخد نفس الشكل، والميزات القديمة تفضل شغالة زي ما هي.
 */
object MoslayUi {

    // ٢١ ديسمبر ٢٠٢٦ — لوحة الأدوات كانت بتترسم بألوان اللوحة القديمة (أزرق #029CCD
    // على خلفية #F3FAFC). الشكل والترتيب زي ما هما؛ الألوان بس بقت رموز اللوحة الجديدة
    // (كريمي/كحلي/ذهبي) عشان ما تفضلش أي شاشة على اللوحة القديمة.
    private val C_BG = 0xFFF8F1E0.toInt()    // cream
    private val C_TITLE = 0xFF0A1224.toInt() // navy
    private val C_SUB = 0xFF1F3B6F.toInt()   // muted
    private val C_ACCENT = 0xFFC9A227.toInt()// gold
    private val C_SEC = 0xFF1B2436.toInt()   // ink
    private val C_CHEV = 0xFFC9A227.toInt()  // gold

    fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    /** خلفية الشاشة: سما المصلي فوق ولون فاتح تحت. */
    fun sky(ctx: Context, heightDp: Int = 168): View {
        val f = FrameLayout(ctx)
        f.setBackgroundResource(R.drawable.bg_home_sky)
        f.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, heightDp))
        return f
    }

    /** عنوان الشاشة في شريط السما. */
    fun titleBar(ctx: Context, title: String, subtitle: String? = null): View {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 6))
        }
        box.addView(TextView(ctx).apply {
            text = title
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setShadowLayer(3f, 0f, 1.5f, 0x99000000.toInt())
            setTypeface(typeface, Typeface.BOLD)
            try { typeface = ctx.resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { CrashGuard.log(e) }
        })
        if (!subtitle.isNullOrBlank()) box.addView(TextView(ctx).apply {
            text = subtitle
            textSize = 12.5f
            gravity = Gravity.CENTER
            setTextColor(0xF2FFFFFF.toInt())
            setShadowLayer(3f, 0f, 1.5f, 0x99000000.toInt())
            setPadding(0, dp(ctx, 4), 0, 0)
        })
        return box
    }

    /** كارت أبيض بزوايا كبيرة وظل، زي كروت المصلي. */
    fun card(ctx: Context, padDp: Int = 12): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(ctx, padDp), dp(ctx, padDp), dp(ctx, padDp), dp(ctx, padDp))
        setBackgroundResource(R.drawable.bg_word_card)
        elevation = dp(ctx, 9).toFloat()
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6)) }
    }

    /** دايرة لامعة بلون من لوحة المصلي وعلامة بيضا، زي أيقونات الرئيسية. */
    fun glossy(ctx: Context, iconRes: Int, color: Int, sizeDp: Int): ImageView {
        val grad = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(shade(color, 1.30f), shade(color, 0.74f))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(ctx, 1), 0x40FFFFFF)
        }
        val gloss = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = dp(ctx, sizeDp / 2 + 4).toFloat()
            colors = intArrayOf(0x66FFFFFF, 0x1AFFFFFF, 0x00FFFFFF)
            setGradientCenter(0.34f, 0.28f)
        }
        val ring = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0x00000000)
            setStroke(dp(ctx, 1), 0x33FFFFFF)
        }
        return ImageView(ctx).apply {
            setImageResource(iconRes)
            background = LayerDrawable(arrayOf(grad, gloss, ring))
            setColorFilter(Color.WHITE)
            contentDescription = null
            setPadding(dp(ctx, sizeDp / 5), dp(ctx, sizeDp / 5), dp(ctx, sizeDp / 5), dp(ctx, sizeDp / 5))
            layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
            elevation = dp(ctx, 6).toFloat()
        }
    }

    /** صف داخل كارت: دايرة + عنوان + وصف، والصفحة كلها قابلة للمس. */
    fun row(ctx: Context, iconRes: Int, color: Int, title: String, sub: String, onClick: () -> Unit): View {
        val line = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 4), dp(ctx, 8), dp(ctx, 4), dp(ctx, 8))
            isClickable = true
            setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
        }
        line.addView(glossy(ctx, iconRes, color, 34))
        val txt = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(dp(ctx, 10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        txt.addView(TextView(ctx).apply {
            text = title; textSize = 15f; setTextColor(C_TITLE); setTypeface(typeface, Typeface.BOLD)
        })
        if (sub.isNotBlank()) txt.addView(TextView(ctx).apply {
            text = sub; textSize = 11.5f; setTextColor(C_SUB); setPadding(0, dp(ctx, 2), 0, 0)
        })
        line.addView(txt)
        line.addView(TextView(ctx).apply {
            text = "‹"; textSize = 20f; setTextColor(C_CHEV)
        })
        return line
    }

    /** عنوان قسم داخل الشاشة، بخط المصلي الغامق. */
    fun section(ctx: Context, title: String): View = TextView(ctx).apply {
        text = title
        textSize = 14f
        setTextColor(C_SEC)
        setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(ctx, 20), dp(ctx, 14), dp(ctx, 20), dp(ctx, 4))
    }

    /** الهيكل العام: سما + عنوان + محتوى قابل للتمرير على خلفية فاتحة. */
    // ٢٧ ديسمبر ٢٠٢٦ — **سطر القسم بقى جزء من الهيدر الكحلي** (المرجع المعتمد
    // `tools-cc248753`): السطر عند ٤١٧–٤٤٦px **جوّه** الكحلي، والكحلي بيخلص عند ٤٧٩
    // والكارت الأول بيبدأ من ٤٧٩. النسخة القديمة كانت بتحط السطر أول المحتوى على
    // الورق، فالكحلي كان بيخلص عند ٣٨٩ والسطر يقع برّه.
    // الشاشات اللي مالهاش سطر قسم بتنده النسخة القديمة، فبيفضل نفس الارتفاع ١٥٩dp
    // ومن غير سطر — ومحتاجة تتقاس لوحدها (مش بنفترض إنها مطابقة).
    fun screen(ctx: Context, title: String, subtitle: String?, build: (LinearLayout) -> Unit): View =
        screen(ctx, title, subtitle, null, build)

    /**
     * ٢٨ ديسمبر ٢٠٢٦ — **نفس القالب، بس بيسلّم الـScrollView كمان.** شاشة المكتبة
     * محتاجة الـScrollView نفسها لـ`FocusTouch` (القرص بيغيّر حجم النص)، والقالب
     * كان بيبني الـScrollView جوّه ومش بيرجّعه، فالشاشة كانت مضطرة تبني قوقعتها
     * بنفسها وتطلع بلغة تصميم تانية (كريمي + نقش + إطار ذهبي) بدل كحلي + كروت.
     * القالب واحد: `screen(...)` بقت بتنده الدالة دي.
     */
    fun screenWithScroll(ctx: Context, title: String, subtitle: String?, section: String? = null,
                         build: (LinearLayout, ScrollView) -> Unit): View {
        val outer = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val header = FrameLayout(ctx).apply {
            // ٢٨ ديسمبر ٢٠٢٦ — **الهيدر لون مسطّح `#131D34`، مش متدرّج.** المقيس على
            // المرجع: (19,29,52) في الأربع نقط. التطبيق كان بيعمل تدرّج من (5,9,18)
            // لـ(17,35,57) — أغمق من المرجع في الأول ومتدرّج في الآخر.
            setBackgroundColor(0xFF131D34.toInt())
            // ٢٧ ديسمبر ٢٠٢٦ — **الهيدر بقى مضغوط وفيه السطر التوضيحي والتاريخ.**
            // المراجعة البصرية: كان ١٥٠dp والتاريخ مش موجود خالص، فطلع بلوك كحلي فاضي
            // فوق أول كارت. التصميم المعتمد فيه: العنوان + سطر توضيحي + سطر تاريخ.
            // ٢٧ ديسمبر ٢٠٢٦ — **١٥٩dp كان هيعمل الفراغ اللي المستخدم اشتكى منه، فبقى ١٠٠.**
            // المقارنة بالتصميم المعتمد (`tools-bed96ee2`): الكحلي بيخلص عند ٤٧٨px **لأنه
            // فيه سطر القسم** («الحساب · ٥ أدوات») جوه الكحلي عند ٤٣٧. القالب ده مابيعرفش
            // سطر القسم (الشاشة اللي بتحدده)، فلو مدّينا الهيدر لـ٤٧٨ من غير السطر نبقى
            // زوّدنا الفراغ الفاضي بالظبط. فالمظبوط دلوقتي: المحتوى **متوسّط** في هيدر
            // أقصر (١٠٠dp = ٣٠٠px)، فالعنوان يبدأ عند ~١٠٥px زي التصميم، ومفيش شريط فاضي.
            // ٢٧ ديسمبر ٢٠٢٦ — **١٥٩dp = ٤٧٨px زي المرجع الجديد** (`tools-cc248753`):
            // الكحلي بيخلص عند ٤٧٩ وسطر القسم جوّه الكحلي عند ٤١٧–٤٤٦. الشاشات اللي
            // مالهاش سطر قسم (٦٠ شاشة) هتاخد نفس الارتفاع، فمحتاجة تتقيس لوحدها.
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 159))
        }
        // ١٩ ديسمبر ٢٠٢٦ — قرار نطاق الصور (docs/decisions.md): الصور الطبيعية في مكانين بس،
        // شاشة الأذان والرئيسية. القالب المشترك ده بيبني شاشات كتير، فمكانش ينفع يحمل صورة:
        // كل شاشة بتستخدمه كانت بتاخد مشهد مسجد من غير ما حد يطلب. الصورة اتشالت من هنا،
        // والهيدر رجع تدرّج لوني بس. اللي بيقرا السطر ده: متضيفش صورة خلفية لقالب مشترك.
        header.addView(View(ctx).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x4D0B2E3A, 0x1A0B2E3A, 0x000B2E3A))
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 80), Gravity.TOP)
        })
        // ٢٧ ديسمبر ٢٠٢٦ — **العنوان والتاريخ في عمود واحد مش اتنين مربوطين بحرفين متعاكسين.**
        // القياس على رن `52142664154` (لقطة `th7`): العنوان اتوسّط في الهيدر، والتاريخ اتثبّت
        // في القاع، فالسطر التوضيحي نزل على سطر التاريخ — الحروف كانت متداخلة (صفوف ٣٠٠–٣٥٠px
        // فيهم ٤٤٧ و٤٩١ و٥٨٣ بكسل مش خلفية، يعني سطرين في نفس المكان). العمود الواحد بيخلي
        // المسافة بينهم محسوبة بالـlayout نفسه، مش بالحظ.
        header.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            // ٢٧ ديسمبر ٢٠٢٦ — **من فوق مش متوسّط**: المرجع بيبدأ العنوان عند ١٠٥px
            // (٣٥dp) وسطر القسم في القاع، فالتوسيط كان بيسيب فراغ فوق وتحت.
            setPadding(0, dp(ctx, 35), 0, 0)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP)
            addView(titleBar(ctx, title, subtitle))
            // سطر التاريخ تحت السطر التوضيحي — من نفس مصدر التاريخ اللي الشاشات التانية بتستخدمه.
            addView(TextView(ctx).apply {
                text = try { com.daftari.app.blk2.B2.dateLine(ctx) } catch (e: Throwable) { "" }
                textSize = 10.5f
                gravity = Gravity.CENTER
                setTextColor(0xCCF8F1E0.toInt())
                setPadding(0, dp(ctx, 2), 0, 0)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        })
        // ٢٧ ديسمبر ٢٠٢٦ — سطر القسم في قاع الكحلي (٤١٧–٤٤٦px = ٣٣px من القاع).
        if (section != null) {
            header.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(ctx, 8), 0, dp(ctx, 8), 0)
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
                    bottomMargin = dp(ctx, 11)
                }
                addView(TextView(ctx).apply {
                    text = section; textSize = 12.5f; setTextColor(0xFFF8F1E0.toInt())
                    typeface = ctx.resources.getFont(R.font.cairo_bold)
                })
            })
        }
        outer.addView(header)
        val sv = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            // ٢٧ ديسمبر ٢٠٢٦ — **خلفية المحتوى كحلية، مش كريمي** (المرجع الجديد):
            // الكروت كريمي بتطفو على كحلي، وعناوين الأقسام على الكحلي. كانت كريمي
            // فالعناوين اتلوّنت غامق والكروت ماكانش ليها ظل.
            setBackgroundColor(0xFF0D172C.toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            // ٢٧ ديسمبر ٢٠٢٦ — **صفر فوق**: المرجع الكارت الأول بيبدأ عند ٤٧٩ وده نفس
            // آخر بكسل في الكحلي. حشوة ١٠dp كانت بتزحلق الكارت ٣٠px تحت الأصل.
            // ٢٨ ديسمبر ٢٠٢٦ — **٩٦dp تحت مش ٢٤.** آخر كارت كان بيتغطى بشريط التابات
            // (مقيس في لقطة رن 52292428403: كارت «الصحابة والصحابيات» في المكتبة و«أقرب
            // المساجد» في أدواتي نصّهم تحت الشريط). الحشو في القايمة نفسها مش في آخر
            // كارت، فأي شاشة فيها قايمة آخر عنصر بيطلع كامل فوق الشريط.
            setPadding(0, 0, 0, dp(ctx, 96))
        }
        // ٢٧ ديسمبر ٢٠٢٦ — **السطر التوضيحي كان مكتوب مرتين.** اتقاس من `VERDICT.txt` بتاع
        // رن `52145043974`: قائمة النصوص فيها «كل الأدوات في مكان واحد، شغالة على جهازك»
        // مرة في الهيدر ومرة تانية أول المحتوى — لأن الهيدر بياخده من `titleBar` والسطر ده
        // بيضيفه تاني. التكرار ده في **كل** شاشة بتستخدم القالب، مش في أدواتي بس.
        // اتشال من الجسم: مكانه الهيدر، والمحتوى يبدأ بأول عنصر حقيقي.
        build(col, sv)
        sv.addView(col)
        outer.addView(sv)
        return outer
    }

    /** نفس `screenWithScroll` للمكالمات اللي مش محتاجة الـScrollView. */
    fun screen(ctx: Context, title: String, subtitle: String?, section: String?, build: (LinearLayout) -> Unit): View =
        screenWithScroll(ctx, title, subtitle, section) { col, _ -> build(col) }

    /**
     * ٢٨ ديسمبر ٢٠٢٦ — **كارت لوحة ٧٤: كريمي `#F8F1E0` مسطّح، بلا ظل.**
     * `card()` القديم بيستخدم `bg_word_card` + elevation ٩dp (ظل تقيل). المرجع
     * المعتمد بيقول كروت مسطّحة على كحلي، فالفرق في النوع مش في الرقم.
     */
    /**
     * ٢٨ ديسمبر ٢٠٢٦ — **خلفية الكارت: كريمي `#F8F1E0` بتدرّج بيغمق في آخره.**
     * المقيس على المرجع: التدرّج في آخر ~٢٠٪ من ارتفاع الكارت، من `(248,241,224)`
     * لـ`(205,199,187)`. ده اللي بيدّي إحساس إن الكارت مرفوع — مش ظل خارجي.
     */
    fun cardBg(ctx: Context, radiusDp: Int): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        // ٢٨ ديسمبر ٢٠٢٦ — **خمس توقفات بلا `setPositions`.** التدرّج بتوقّفين على
        // الطول كله كان بيوصل ٢٢ درجة بس عند الحرف (المطلوب ٣٦). تلات توقفات بتتوزّع
        // ٠٪/٥٠٪/١٠٠٪، واللقطة 52352262236 قاست التغميق بيمسك **آخر ٤٦٪** من الكارت
        // والمرجع آخره ~٢٠٪. خمس توقفات بتتوزّع ٠٪/٢٥٪/٥٠٪/٧٥٪/١٠٠٪، فالنص بيغمّق
        // في آخر ٢٥٪ بس — أقرب للمرجع وبلا API ممكن ما يتحلّش (`setPositions` وقع في
        // رن 52238572035). اللون النهائي زي ما هو `(205,199,187)`.
        intArrayOf(
            DesignTokens.CREAM, DesignTokens.CREAM, DesignTokens.CREAM,
            DesignTokens.CREAM, DesignTokens.CARD_SHADE
        )
    ).apply {
        // ٢٨ ديسمبر ٢٠٢٦ — **تدرّج خطّي بسيط، بلا `setPositions`.** الطريقة الأولى
        // استخدمت `setPositions` (API 24) والبناء وقع: `Unresolved reference: setPositions`
        // (رن 52238572035). توقّفين كفاية: كريمي فوق، الدرجة المقيسة تحت.
        cornerRadius = dp(ctx, radiusDp).toFloat()
    }

    fun cardFlat(ctx: Context, padDp: Int = 14): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(ctx, padDp), dp(ctx, padDp), dp(ctx, padDp), dp(ctx, padDp))
        background = cardBg(ctx, 12)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6)) }
    }

    fun shade(c: Int, f: Float): Int {
        val a = Color.alpha(c); val r = (Color.red(c) * f).toInt().coerceIn(0, 255)
        val g = (Color.green(c) * f).toInt().coerceIn(0, 255); val b = (Color.blue(c) * f).toInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    /** دايرة لامعة بتحط جواها أي أيقونة مرسومة (مش صورة جاهزة). */
    fun glossyWrap(ctx: Context, color: Int, sizeDp: Int, child: View): FrameLayout {
        val grad = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(shade(color, 1.30f), shade(color, 0.74f))
        ).apply { shape = GradientDrawable.OVAL; setStroke(dp(ctx, 1), 0x40FFFFFF) }
        val gloss = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = dp(ctx, sizeDp / 2 + 4).toFloat()
            colors = intArrayOf(0x66FFFFFF, 0x1AFFFFFF, 0x00FFFFFF)
            setGradientCenter(0.34f, 0.28f)
        }
        val ring = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x00000000); setStroke(dp(ctx, 1), 0x33FFFFFF) }
        return FrameLayout(ctx).apply {
            background = LayerDrawable(arrayOf(grad, gloss, ring))
            elevation = dp(ctx, 6).toFloat()
            layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
            val inner = dp(ctx, sizeDp / 2)
            addView(child, FrameLayout.LayoutParams(inner, inner, Gravity.CENTER))
        }
    }

    /** صف بكارت: أيقونة مرسومة جوه دايرة لامعة + عنوان + وصف. */
    fun rowWith(ctx: Context, icon: View, title: String, sub: String, onClick: () -> Unit): View {
        val line = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 4), dp(ctx, 8), dp(ctx, 4), dp(ctx, 8))
            isClickable = true
            setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
        }
        line.addView(icon)
        val txt = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(dp(ctx, 10), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        txt.addView(TextView(ctx).apply {
            text = title; textSize = 15f; setTextColor(C_TITLE); setTypeface(typeface, Typeface.BOLD)
        })
        if (sub.isNotBlank()) txt.addView(TextView(ctx).apply {
            text = sub; textSize = 11.5f; setTextColor(C_SUB); setPadding(0, dp(ctx, 2), 0, 0)
        })
        line.addView(txt)
        line.addView(TextView(ctx).apply { text = "\u2039"; textSize = 20f; setTextColor(C_CHEV) })
        return line
    }

    /**
     * هيدر الشاشات الداخلية زي Moslay بالحرف (من التفكيك):
     * ارتفاع 50dp (dimen/header_height)، لون واحد #029CCD (color/default_header_color)،
     * زوايا سفلية 20dp (drawable/default_header_background_transparent_curved)، elevation 5dp،
     * والعنوان أبيض في النص.
     */
    fun header(ctx: Context, title: String, heightDp: Int = 50, titleSp: Float = 17f): View {
        val f = FrameLayout(ctx)
        f.background = GradientDrawable().apply {
            setColor(C_ACCENT)
            cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dp(ctx, 20).toFloat(), dp(ctx, 20).toFloat(), dp(ctx, 20).toFloat(), dp(ctx, 20).toFloat())
        }
        f.elevation = dp(ctx, 5).toFloat()
        f.addView(TextView(ctx).apply {
            text = title
            textSize = titleSp
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            try { typeface = ctx.resources.getFont(R.font.cairo_bold) } catch (e: Throwable) { CrashGuard.log(e) }
            setPadding(dp(ctx, 12), 0, dp(ctx, 12), 0)
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        f.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, heightDp))
        return f
    }

    /**
     * يحط هيدر المصلي فوق محتوى أي شاشة داخلية موجودة، من غير ما يلمس محتواها.
     * بيرجع true لو اتحط. الشاشات اللي جذرها ScrollView بيتحط الهيدر جوه أول LinearLayout فيها.
     */
    fun prependHeader(root: View, title: String): Boolean = try {
        val ctx = root.context
        val parent: ViewGroup? = when (root) {
            is androidx.core.widget.NestedScrollView -> root.getChildAt(0) as? ViewGroup
            is android.widget.ScrollView -> root.getChildAt(0) as? ViewGroup
            is ViewGroup -> root
            else -> null
        }
        if (parent == null || parent.childCount == 0) false
        else {
            if (parent.findViewWithTag<View>("moslay_header") == null) {
                val h = header(ctx, title)
                h.tag = "moslay_header"
                parent.addView(h, 0)
            }
            true
        }
    } catch (e: Throwable) { CrashGuard.log(e); false }
}
