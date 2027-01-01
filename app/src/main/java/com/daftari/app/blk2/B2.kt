package com.daftari.app.blk2

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Depth
import java.time.LocalDate

/**
 * لغة شكل «v8 الليلي» لشاشات 41–60: خلفية كحلي، إطار ذهبي رفيع، هيدر بعنوان وسطر تاريخ،
 * كروت كريمية بحواف كبيرة، صفوف أيقونتها دايرة كحلي على اليمين.
 *
 * كل المقاسات بالـdp على شبكة 360dp زي صور التصميم (1080px ÷ 3).
 * الألوان هنا مأخوذة بالقياس من صور التصميم نفسها (سكربت عيّنات على البكسل)،
 * ومافيش لون منها ليه مقابل في `res/values/colors.xml` — التفاصيل في تقرير التسليم.
 */
object B2 {

    // ——— رموز الألوان من res/values/colors.xml ———
    // الشاشات دي بتاخد ألوانها من نفس رموز المشروع (c_*)، مفيش قيمة لون جديدة هنا.
    // القيم بتتحمّل مرة واحدة من الريسورس في `load()` اللي بيندا من `screen()`.
    @JvmField var BG = com.daftari.app.ui.design.DesignTokens.BG
    @JvmField var CARD = com.daftari.app.ui.design.DesignTokens.CARD
    @JvmField var CARD_EDGE = 0xFFE8E1D4.toInt()
    @JvmField var CARD_IN = 0xFFF8F1E0.toInt()
    @JvmField var INK = 0xFF1B2430.toInt()
    // ٢٩ ديسمبر ٢٠٢٦ — **درجة أغمق بسيطة.** المقيس على `S58Live` (رن 52440312853):
    // `#6E5F3A` على آخر صف نص فوق التغميق = **٤٫٤٠:١** (المطلوب ٤٫٥). على الكريمي
    // الفاتح كان ٥٫٣١:١، فالنقص عند الحد السفلي بس. `#6A5B36` بيرفع آخر صف لـ~٤٫٥٥.
    @JvmField var MUTED = 0xFF6A5B36.toInt()
    /** ٢٥ ديسمبر ٢٠٢٦ — **حبر الشريحة الفاتحة درجة أغمق من `MUTED`.**
     * المقيس في `sharh9`: «ناقص» `ratio=4.46` (المطلوب ٤٫٥) — `MUTED` على `CHIP`
     * = `#545B68` على `#D8D0C0`. `#4E5561` بيدي ٤٫٦٩ على نفس الخلفية.
     * التغيير للشريحة بس، مش لـ`MUTED` نفسه — ده مستخدم في كل التطبيق. */
    @JvmField var CHIP_INK = 0xFF6E5F3A.toInt()
    /** نص ثانوي على CARD (#F8F1E0) بس — 5.12:1. على CARD_IN استخدم [MUTED]. */
    @JvmField var MUTED_SOFT = 0xFF6E5F3A.toInt()
    @JvmField var TITLE = 0xFFF8F1E0.toInt()
    @JvmField var SUB = 0xFF9FB6C2.toInt()
    @JvmField var GOLD = com.daftari.app.ui.design.DesignTokens.GOLD
    /** ٢٥ ديسمبر ٢٠٢٦ — الحبر الثانوي على الورق (#4A5570). `SUB` هنا #9FB6C2 ومش
     *  بيقرا على كارت ورق (١٫٤٧:١)؛ `INK2` بيقرا (٥٫٠٢:١). */
    @JvmField var INK2 = com.daftari.app.ui.design.DesignTokens.INK2
    /** ذهبي-نص على الورق (6٫35:1 على الكريمي) — الذهبي نفسه 2٫15:1، مش يصلح نص. */
    @JvmField var GOLD_INK = com.daftari.app.ui.design.DesignTokens.GOLD_INK
    /** ذهبي-نص على الخلفية الكحلية (7٫7:1) — `GOLD_INK` عليها 2٫43:1. */
    @JvmField var GOLD_ON_DARK = com.daftari.app.ui.design.DesignTokens.GOLD_ON_DARK
    // ٢٧ ديسمبر ٢٠٢٦ — **`NAVY` كان `#0F3D2E` زمردي.** كل خلفية «كحلية» في شاشات blk2
    // (شيبس مختار · سيجمنت · دايرة · خلفية بطاقة) كانت بتطلع أخضر غامق، والنص اللي
    // بيعتمد عليه كان أخضر على كريمي. بقى الكحلي المعتمد `#0D172C` — والاسم بقى صادق.
    // اللي محتاج زمردي فعلًا ياخد `DesignTokens.EMERALD` صريح.
    @JvmField var NAVY = 0xFF0D172C.toInt()
    @JvmField var TRACK = 0xFFE8E1D4.toInt()
    @JvmField var TRACK_OFF = 0xFFF8F1E0.toInt()
    @JvmField var DIV = 0xFFE8E1D4.toInt()
    @JvmField var CHIP = 0xFFF8F1E0.toInt()
    private var loaded = false

    /** يحمّل رموز الألوان من الريسورس (نفس مفاتيح الثيم، فالوضع الليلي بيتغيّر معاها). */
    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        // الرموز الثلاثة اللي هيضيفها مالك الدمج (خلفية/كارت/كحلي) بتتحمّل من الريسورس
        // وقت الدمج؛ لحد ما تتضاف، القيم الافتراضية فوق هي نفس قيم التصميم بالظبط.
        // **بلا `try/catch` صامت.** كان بيلفّ `ctx.getColor(R.color.c_c9a227)` في `catch` بيسجّل
        // ويسكت — يعني لو الاسم اتشال من `colors.xml` يوم، كل شاشة تفقد الذهبي والافتراضي
        // يشتغل، ومحدش يعرف. الاسم موجود (`colors.xml:77`) فالفشل هنا مستحيل إلا لو الريسورس
        // نفسه انكسر — وساعتها لازم يبان، مش يتغطى.
        GOLD = ctx.getColor(R.color.c_c9a227)
    }

    fun dp(ctx: Context, v: Number): Int = (v.toFloat() * ctx.resources.displayMetrics.density).toInt()

    fun round(ctx: Context, color: Int, radiusDp: Number, strokeDp: Number = 0, strokeColor: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(ctx, radiusDp).toFloat()
            if (strokeDp.toFloat() > 0f) setStroke(dp(ctx, strokeDp).coerceAtLeast(1), strokeColor)
        }

    fun cairo(ctx: Context, bold: Boolean = false): Typeface = try {
        ctx.resources.getFont(if (bold) R.font.cairo_bold else R.font.cairo)
    } catch (e: Throwable) { if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT }

    fun meem(ctx: Context): Typeface = try { ctx.resources.getFont(R.font.daftari_meem) } catch (e: Throwable) { cairo(ctx) }

    /** نص عام: الحجم بـsp، واللون والوزن صريحين. */
    /**
     * نص عادي. **بيعدّي على `U.bidi`** زي كيت `Ui` بالظبط: أي مقطع لاتيني (اسم مصدر، صيغة،
     * كود) بيتعزل بـFSI/PDI، فما بيتقلبش ترتيبه جوه الجملة العربية. النص العربي الخالص
     * ما بيتغيّرش (مفيش مقطع لاتيني فيتعزلش).
     */
    fun t(ctx: Context, text: String, size: Float, color: Int, bold: Boolean = false, center: Boolean = false): TextView =
        TextView(ctx).apply {
            this.text = com.daftari.app.U.bidi(text)
            // ١ يناير ٢٠٢٧ — **نص فيه تشكيل ⇒ Amiri** (قرار Main). Cairo بيخرّب الحركات.
            // و**أميرى تحت ١٣sp ممنوع**: الحركات بتتقارب من الحروف. الحجم بيترفع للحد.
            val amiriFace = com.daftari.app.Tashkeel.has(text)
            textSize = com.daftari.app.Tashkeel.size(size, amiriFace)
            setTextColor(color)
            typeface = if (amiriFace) {
                try { ctx.resources.getFont(com.daftari.app.R.font.amiri) } catch (e: Throwable) { cairo(ctx, bold) }
            } else cairo(ctx, bold)
            if (center) gravity = Gravity.CENTER else gravity = Gravity.RIGHT
            includeFontPadding = false
            setLineSpacing(0f, 1.25f)
        }

    fun quran(ctx: Context, text: String, size: Float = 19f): TextView = TextView(ctx).apply {
        this.text = text
        textSize = size
        setTextColor(INK)
        typeface = meem(ctx)
        gravity = Gravity.CENTER
        includeFontPadding = false
        setLineSpacing(0f, 1.7f)
    }

    /** «الأحد 4 رجب 1448 هـ · القاهرة» — نفس سطر التصميم، بأرقام لاتينية زي الصور. */
    fun dateLine(ctx: Context): String = try {
        val today = LocalDate.now()
        // ٢٨ ديسمبر ٢٠٢٦ — **اسم المدينة، مش «أم القرى».** المرجع المعتمد
        // (`tools-bed96ee2` و`22-adhkar`) مكتوب فيه «الأحد 4 رجب 1448 هـ · القاهرة»:
        // «أم القرى» تقويم (ومحسوب فعلاً بـISLAMIC_UMALQURA)، والمكان اللي بعد النقطة
        // هو المدينة اللي المستخدم شغّال عليها. كان اتغيّر لأم القرى بغلطة مني — اترجع.
        // ٢٨ ديسمبر ٢٠٢٦ — **(افتراضي) بتاعة الإعدادات، مش الهيدر.** `cityLabel` بترجّع
        // «القاهرة (افتراضي)» لما المستخدم ما اختارش؛ الهيدر بيعرض اسم المدينة بس.
        val city = try {
            com.daftari.app.prayer.PrayerEngine.cityLabel(com.daftari.app.data.Prefs(ctx))
                .substringBefore(" (").substringBefore("(").trim()
        } catch (e: Throwable) { "" }
        (U.weekday(today) + " " + U.hijri(today, false) + " · " + city).trim()
    } catch (e: Throwable) { CrashGuard.log(e); "" }

    /** حاوية الشاشة: خلفية + إطار ذهبي + سكرول + هيدر. بترجّع عمود المحتوى. */
    // 21 ديسمبر 2026 — الشاشة بقت بتعرض الـScrollView نفسه: قارئ الحديث محتاج يسمع السكرول
    // عشان يحمّل النافذة اللي بعدها (كتاب متصل، مش صفحة واحدة).
    class Screen(val root: FrameLayout, val col: LinearLayout, val sv: ScrollView)

    fun screen(ctx: Context, title: String, sub: String? = null, date: String? = null): Screen {
        load(ctx)
        // السطح الافتراضي للشاشة = خلفيتها. أي حبر بيتكتب بعد كده بيتحسب عليه.
        SURFACE = BG
        val root = FrameLayout(ctx).apply { setBackgroundColor(BG) }
        // ضوء الصفحة والفينييت (18 ديسمبر 2026): طبقة على الجذر تحت كل العناصر.
        Depth.pageLight(root)
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 8), dp(ctx, 10), dp(ctx, 8), dp(ctx, 26))
        }
        val sv = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            isFillViewport = true
            addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        // 22 ديسمبر 2026 — **نفس عيب `Ui.page` و`TadabburFragment`، مرة تالتة:** الإطار
        // الذهبي والـScrollView بيمتدوا لآخر الشاشة، فآخر كارت في شاشة الحديث بيروح
        // تحت شريط التابات. الهامش بقى **على الحاوية** بارتفاع شريط النظام من النظام.
        // ٢٩ ديسمبر ٢٠٢٦ — `navInset` بقى غير مستخدم بعد شيل الإطار الداخلي (كان بياخده
        // كـbottomMargin)، فاتشال هو وحسابه — متغير غير مستخدم = تحذير في البناء.
        // ٢٥ ديسمبر ٢٠٢٦ — **الحشوة السفلية كانت بتتحسب مرتين، والفراغ ١٣٢px = ارتفاع
        // شريط النظام بالظبط.** المقيس في `sharh10`: جذر الشاشة بينتهي عند 2043 (فوق شريط
        // التابات)، والـScrollView بينتهي عند 1911 — فرق ١٣٢px بالظبط، وهو `navInset`.
        // يعني المضيف بيحجز مكان الشريط، والشاشة بتحجز نفس المساحة تاني. الشريط الفاضي ده
        // كان بيبان في ٨ شاشات (`#12100E` و`#070E1B`). الهامش المكرر اتشال من الـScrollView
        // بس؛ الإطار الذهبي لسه بياخده لأنه مش بيتأثر بحدود المحتوى.
        root.addView(sv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        // ٢٤ ديسمبر ٢٠٢٦ — **`navInset` لوحده مش كفاية.** شريط التابات بتاع التطبيق
        // (`mh_tabbar`) بيرسم فوق الـcontainer، فآخر عنصر كان بيروح تحته ومقطوع نصّه
        // (شاشة السبحة: زر «تصفير عدّاد اليوم»). بنحجز ارتفاعه المقيس كمان.
        // ٢٥ ديسمبر ٢٠٢٦ — **الحجز ده هو الـ١٣٢px اللي فاضل.** المقيس في `full3` على
        // `CoverageScreen`: المضيف بينهي المحتوى عند 2043 (أول شريط التابات)، والـScrollView
        // بينتهي عند 1911 = 2043−**132**. و`TabInset.reserveBelow` بيحط
        // `bottomMargin = navBarHeight + barHeight + extra` — يعني بيحجز نفس اللي المضيف
        // حجزه. الهامش المكرر التاني اتشال قبله، وده الأول: ١٧٣ شاشة كان فيها الشريط.
        // المضيف بقى بيحجز مكان الشريط، والشريط مش بيرسم فوق المحتوى (الحدّين متلاصقين).

        // ٢٩ ديسمبر ٢٠٢٦ — **الإطار الذهبي الداخلي اتشال: كان بيرسم إطار تاني جوّه إطار الـwindow.**
        // الطبقة دي (١٧ ديسمبر) بترسم `Depth.frameDrawable` على حدود حاوية المحتوى، وحدودها
        // بتنتهي عند شريط التابات وبتقطع أي كارت واصل لطرفها. المقيس على `S58Live`
        // (شجرة uiautomator على ٣٢٠×٦٤٠): مستطيل داخلي [4..315]×[28..507]، وخط ذهبي عند
        // y=28 تحت الهيدر، وحدّه السفلي ٥٣px فوق التاب بار بيقطع كارت «الأذكار».
        // الإطار بقى طبقة واحدة على الـwindow في `MainActivity.installWindowFrame()`
        // (٢٦ ديسمبر) وهي اللي بتلفّ الشاشة كلها والتاب بار — فالتانية دي تكرار.

        // ٢٨ ديسمبر ٢٠٢٦ — **بلوك العنوان بقى زي التصميم المعتمد (family patch، B2 لوحده).**
        // كان: عنوان + نجمة + سطرين رماديين على ورق كريمي. بقى: بلوك كحلي مسطّح `#131D34`
        // بزوايا سفلية، والعنوان كريمي في النص، وتحته السطر التوضيحي والتاريخ.
        // **مهم:** الـScrollView والـcol هما هما اللي الشاشة بتملكهم — مفيش wrapper جديد
        // ولا view بتترجع تاني. الرجوع اللي فات كسر ٣٠١ شاشة بـ`The specified child already
        // has a parent` لأن القالب بيرجّع views محتجزين جوّاه.
        val d = date ?: dateLine(ctx)
        col.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF131D34.toInt())
                cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dp(ctx, 18).toFloat(), dp(ctx, 18).toFloat(), dp(ctx, 18).toFloat(), dp(ctx, 18).toFloat())
            }
            setPadding(dp(ctx, 14), dp(ctx, 16), dp(ctx, 14), dp(ctx, 14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(ctx, 4)
            }
            addView(t(ctx, title, 20f, 0xFFF8F1E0.toInt(), bold = true, center = true))
            if (!sub.isNullOrBlank()) addView(t(ctx, sub, 12f, 0xFFC9CEDA.toInt(), center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(ctx, 4) }
            })
            if (d.isNotBlank()) addView(t(ctx, d, 11f, 0xFFC9CEDA.toInt(), center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(ctx, 2) }
            })
        })
        return Screen(root, col, sv)
    }

    /** عنوان قسم: نص ذهبي على اليمين + معيّن صغير، وعلى الشمال عدّاد/وصف باهت. */
    /**
     * 24 ديسمبر 2026 — `ink` و`trailingNear` بقرار من لقطة `streamC4`:
     *  - `ink`: الشاشات الكحلية كانت بترسم العنوان بـ`GOLD_INK` (6٫35:1 على الورق،
     *    2٫43:1 على الكحلي) — فبقى ليها `GOLD_ON_DARK`.
     *  - `trailingNear`: الرقم كان بيتزق لآخر الشاشة بعيد عن الكلمة اللي بيعدّها.
     */
    // ٢٥ ديسمبر ٢٠٢٦ — **الحبر بيتختار من السطح، مش العكس** (قرار الوالد بعد `full3`:
    // ٢٠١ موضع `GOLD_INK` على كحلي في ١١٥ شاشة، و١٠٣ موضع حبر باهت على كريمي).
    // `SURFACE` هو اللون اللي الشاشة بترسم عليه فعلاً — `screen()` بيحدده من `BG`.
    // أي نص بيتكتب من غير ما يقول سطحه بياخد حبر السطح الحالي، فمستحيل يتكتب حبر
    // غلط «بالنسيان» تاني.
    @JvmField var SURFACE: Int = BG

    /** إضاءة اللون ٠..١ — الحكم على السطح بالقياس مش بالاسم. */
    fun lum(c: Int): Double {
        fun ch(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * ch((c shr 16) and 0xFF) + 0.7152 * ch((c shr 8) and 0xFF) + 0.0722 * ch(c and 0xFF)
    }

    /** الحبر المقروء على سطح: `dark` لو السطح غامق، `paper` لو فاتح. */
    fun inkOn(surface: Int, paper: Int, dark: Int): Int = if (lum(surface) < 0.35) dark else paper

    /** ذهبي-نص على السطح ده: كحلي ⇒ `GOLD_ON_DARK` (٧٫٧) · ورق ⇒ `GOLD_INK` (٦٫٣٥). */
    fun goldOn(surface: Int = SURFACE): Int = inkOn(surface, GOLD_INK, GOLD_ON_DARK)

    /** نص ثانوي على السطح ده: كحلي ⇒ `SUB` · ورق ⇒ `INK2`.
     *
     * ٢٥ ديسمبر ٢٠٢٦ — **الدالة كانت بترجّع نفس اللون في الحالتين.** `MUTED` و`SUB`
     * بنفس القيمة `#A8B0C4`، فـ`inkOn(surface, MUTED, SUB)` مابيختارش حاجة أبدًا،
     * و`subOn` مكانش مستخدم في ولا موضع. والمقيس على `full4`: `SUB` على كارت ورق
     * `#DAD4C3` = **١٫٤٧:١** (عيب حقيقي، ٤٤ موضع في العيلة دي)، و`INK2 #4A5570`
     * على نفس الكارت = **٥٫٠٢:١**. وعلى الكحلي `SUB` = ٧٫٧ فسليم. يعني المشكلة
     * في فرع الورق بس.
     */
    fun subOn(surface: Int = SURFACE): Int = inkOn(surface, INK2, SUB)

    fun section(ctx: Context, text: String, trailing: String? = null,
                onDark: Boolean = false, trailingNear: Boolean = false): View {
        // 24 ديسمبر 2026 — العنوان ده **بيتقرا**: الذهبي الزينة (#C9A227) على الورق 2٫15:1
        // وGOLD_DIM 4٫43. مقيس بالبكسل على PraySeerah 1٫93، فبقى GOLD_INK (6٫35:1).
        val line = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 4), 0, dp(ctx, 4), 0)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(ctx, 10); bottomMargin = dp(ctx, 5)
            }
        }
        // 24 ديسمبر 2026 — حارس توكن النص بيرفض التوكن كقيمة افتراضية لباراميتر (بيشوفه
        // مش جوّه موضع نص). فالقرار هنا **جوّه نداء النص نفسه**: كل توكن بيتحاكم في
        // `t(...)` — يعني الحارس شايفه في دوره الحقيقي، ومش محتاج استثناء ولا استعارة.
        line.addView(
            // ٢٥ ديسمبر ٢٠٢٦ — **الافتراضي فضل `onDark = false` عن قصد.** `section` بتتنادى
            // جوّه كروت كريميّة كمان (٢٢٢ نداء، منهم اللي جوّه `B2.card`)، و`card` بترجّع
            // `LinearLayout` فمفيش طريقة تحدد `SURFACE` حوالين أبنائها. تحويل الافتراضي
            // لكحلي كان هيبوّظ الأقسام اللي على كريمي (٢٫١٥:١). فالحبر بيتحدد **صراحةً**
            // في كل موضع، والدالة `goldOn()` موجودة عشان الاختيار يبقى من السطح مش بالاسم.
            if (onDark) t(ctx, text, 13f, GOLD_ON_DARK, bold = true)
            else t(ctx, text, 13f, GOLD_INK, bold = true)
        )
        if (trailingNear) {
            if (!trailing.isNullOrBlank()) line.addView(t(ctx, trailing, 11f, SUB).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = dp(ctx, 6)
                }
            })
            return line
        }
        line.addView(Diamond(ctx, dp(ctx, 5), GOLD).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 5), dp(ctx, 5)).apply { marginStart = dp(ctx, 5) }
        })
        line.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        if (!trailing.isNullOrBlank()) line.addView(t(ctx, trailing, 11f, SUB))
        return line
    }

    /** كارت كريمي فاضي، تحطّ جواه اللي التصميم بيقوله. */
    fun card(ctx: Context, padH: Int = 12, padV: Int = 10, radius: Int = 13, role: com.daftari.app.ui.design.Depth.Role = com.daftari.app.ui.design.Depth.Role.CARD): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            // **نقطة دخول العمق لكل التطبيق.** 115 ملف بينادوا على `B2.card` فبياخدوا
            // نظام الارتفاع ده تلقائيًا. قبل كده كان `elevation = 2dp` مسطّحة واحدة،
            // والظل المرسوم (تلات طبقات) كان بيدور بحسابه — دلوقتي المستوى هو المدخل.
            background = Depth.cardBg(ctx, light = false, strokeColor = CARD_EDGE, radiusDp = radius.toFloat(), role = role)
            // ٢٩ ديسمبر ٢٠٢٦ — **حشو سفلي أكبر ١٠dp.** المقيس على `S58Live`: التغميق
            // (آخر ١٨٪ من ارتفاع الكارت) كان بيبدأ عند y≈587 والنص التاني بينتهي عند ٥٨٨،
            // فالتباين عند سطر النص = ٣٫٣٣:١ (المطلوب ٤٫٥). زيادة الحشو بتزحزح المحتوى
            // لفوق فالتغميق يفضل تحت النص، والتدرّج يفضل بنسبته زي المرجع.
            setPadding(dp(ctx, padH), dp(ctx, padV), dp(ctx, padH), dp(ctx, padV) + dp(ctx, 10))
            // الـelevation الحقيقي بيتصفّر: ظل المنصّة مش بيترسم في الهارنس، والمرسوم
            // بيغطي دوره — والاتنين مع بعض بيبقوا ظلين.
            elevation = 0f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(ctx, 4)
            }
        }

    /**
     * صف قائمة: دايرة أيقونة على اليمين، عنوان (وسطر ثانوي)، وعلى الشمال قيمة نصية
     * أو مفتاح أو سهم — حسب اللي التصميم بيحطه.
     */
    fun row(
        ctx: Context,
        icon: GlyphKind?,
        title: String,
        sub: String? = null,
        value: String? = null,
        toggle: Boolean? = null,
        chevron: Boolean = false,
        chip: String? = null,
        chipDark: Boolean = false,
        titleColor: Int = INK,
        onClick: (() -> Unit)? = null
    ): View {
        val rh = dp(ctx, com.daftari.app.ui.design.Density.rowH(ctx))
        val line = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = round(ctx, CARD, 11, 1, CARD_EDGE)
            setPadding(dp(ctx, 8), dp(ctx, com.daftari.app.ui.design.Density.padV(ctx)), dp(ctx, 8), dp(ctx, com.daftari.app.ui.design.Density.padV(ctx)))
            // ٢٥ ديسمبر ٢٠٢٦ — **سطر الوصف كان بيتقصّ بالكامل في الصفوف بارتفاع ثابت.**
            // المقيس على `PrayFiqhEasy` و`PrayWomenFiqh`: عقدة نص «محتاج مصدر» ارتفاعها
            // **8px** (≈٢٫٧dp) وصندوقها **لون واحد** — يعني النص مكتوب في الشجرة ومش مرسوم
            // على الشاشة. الحساب: ارتفاع الصف 34dp ناقص الحشو 6dp = 28dp، والعنوان 13sp
            // (≈١٧dp) + الوصف 10sp (≈١٣dp) + فراغ 1dp = 31dp. الصف اللي فيه وصف بياخد
            // ارتفاعه الطبيعي (بحد أدنى 34dp)، واللي مفيش فيه وصف بيفضل 34dp زي ما هو.
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                if (sub.isNullOrBlank()) rh else ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(ctx, 4)
            }
            minimumHeight = rh
            if (onClick != null) {
                isClickable = true
                setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
            }
        }
        // يمين: العنوان والوصف
        val texts = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(t(ctx, title, 13f, titleColor, bold = true))
        if (!sub.isNullOrBlank()) texts.addView(t(ctx, sub, 10f, MUTED).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(ctx, 1)
            }
        })
        line.addView(texts)

        // شمال: القيمة / الشريحة / المفتاح
        if (!chip.isNullOrBlank()) line.addView(chipView(ctx, chip, chipDark).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(ctx, 8)
            }
        })
        if (!value.isNullOrBlank()) line.addView(t(ctx, value, 11f, MUTED).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(ctx, 8)
            }
        })
        if (toggle != null) line.addView(Switch(ctx, toggle).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 34), dp(ctx, 18)).apply { marginStart = dp(ctx, 8) }
        })
        // **سهم = وعد بفعل** (من `batch46`). `onClick` بيتوصّل فوق أصلًا، فالحارس هنا بيمنع
        // السهم من أي صف بلا فعل — 51 صف في 13 ملف كان بيوعد ومفيش حاجة بتحصل.
        if (chevron && onClick != null) line.addView(com.daftari.app.library.ChevronLeft(ctx, 0xFF6E5F3A.toInt(), 13, false).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 13), dp(ctx, 13)).apply { marginStart = dp(ctx, 8) }
        })
        // الآيقونة أقصى اليمين
        if (icon != null) line.addView(circle(ctx, icon, 21).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 21), dp(ctx, 21)).apply { marginStart = dp(ctx, 8) }
        })
        return line
    }

    /** دايرة كحلية بأيقونة فاتحة. */
    fun circle(ctx: Context, kind: GlyphKind, sizeDp: Int = 21, bg: Int = NAVY, tint: Int = TITLE): View {
        val f = FrameLayout(ctx)
        f.background = if (bg == NAVY) Depth.ringBg(ctx) else round(ctx, bg, sizeDp / 2)
        f.addView(Glyph(ctx, kind, tint).apply {
            layoutParams = FrameLayout.LayoutParams(dp(ctx, (sizeDp * 0.56f).toInt()), dp(ctx, (sizeDp * 0.56f).toInt()), Gravity.CENTER)
        })
        return f
    }

    /** شريحة نص صغيرة (زي «آية» و«مراجعة» و«مستني»). */
    fun chipView(ctx: Context, text: String, dark: Boolean = false): TextView = t(ctx, text, 10f, if (dark) TITLE else CHIP_INK, bold = false, center = true).apply {
        background = round(ctx, if (dark) NAVY else CHIP, 8)
        setPadding(dp(ctx, 7), dp(ctx, 3), dp(ctx, 7), dp(ctx, 3))
    }

    /** شريط تقدم أفقي: مسار باهت وملى ذهبي. */
    fun progress(ctx: Context, fraction: Float, heightDp: Number = 4): View {
        val holder = FrameLayout(ctx).apply {
            background = round(ctx, TRACK, heightDp.toFloat() / 2)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, heightDp)).apply {
                topMargin = dp(ctx, 6)
            }
        }
        holder.addView(View(ctx).apply {
            background = round(ctx, GOLD, heightDp.toFloat() / 2)
        }, FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT).apply {
            gravity = Gravity.RIGHT
            // العرض بيتحدد بعد القياس
        }.also { lp -> holder.post { lp.width = (holder.width * fraction.coerceIn(0f, 1f)).toInt(); holder.requestLayout() } })
        return holder
    }

    /** شريط مقسّم: 7 خانات، الممتلئ ذهبي والباقي باهت (شاشات 44 و48). */
    fun segments(ctx: Context, total: Int, filled: Int, heightDp: Number = 4): View {
        val line = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, heightDp)).apply {
                topMargin = dp(ctx, 6)
            }
        }
        for (i in 0 until total) {
            line.addView(View(ctx).apply {
                background = round(ctx, if (i < filled) GOLD else TRACK, heightDp.toFloat() / 2)
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = if (i == 0) 0 else dp(ctx, 3)
            })
        }
        return line
    }

    /** زر أساسي كحلي، أو ثانوي بإطار ذهبي. */
    // ٢٥ ديسمبر ٢٠٢٦ — **زر شغّال بنص مش بيتشاف.** المقيس على `PraySeerah`: «افتح مكتبة
    // السيرة» ١٫٢٩ — `TITLE` (#F8F1E0 كريمي) على زر شفاف جوّه كارت كريمي. الزر شغّال
    // (`onClick` بيفتح `K20Seerah`)، فالمشكلة لونه مش حالته. الزر الثانوي على سطح فاتح
    // بياخد حبر غامق؛ الافتراضي `TITLE` بيفضل للأسطح الغامقة.
    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **حبر الزرار بيتحدد من السطح، مش من اسم الزرار.**
     *
     * العيب المقاس: الزرار الثانوي (خلفية شفافة + حدّ ذهبي) كان بياخد `TITLE` = `#F8F1E0`
     * على كارت فاتح `#ECE5D3` = **١٫١٢:١** — يعني نص بنفس لون الأرضية، الزرار بيبان فاضي.
     * وُجد على ١٠ شاشات على الأقل (DhikrTibb · PrayFidya · PraySchedule · DhikrQrPlaces ·
     * PrayWater · PrayRakatSmart · PrayEclipse · PrayHabits · PrayNfcTag · PrayDeafAccess)،
     * ونفس الزرار على `PraySeerah` كان نصه `#1B2430` بـ١٢٫٤٦:١ — يعني النموذج الصح موجود
     * في نفس الودجت. فالإصلاح هنا مرة واحدة: الزرار الأساسي (كحلي) ياخد `TITLE`،
     * والثانوي ياخد حبر سطحه (`inkOn`)، واللي بيمرّر `ink` صراحةً ما بيتغيّرش.
     */
    fun button(ctx: Context, text: String, primary: Boolean = true,
               ink: Int = if (primary) TITLE else inkOn(SURFACE, INK, TITLE),
               onClick: (() -> Unit)? = null): TextView =
        t(ctx, text, 12.5f, ink, bold = true, center = true).apply {
            background = if (primary) round(ctx, NAVY, 15, 1, GOLD)
            else round(ctx, Color.TRANSPARENT, 15, 1, GOLD)
            setPadding(dp(ctx, 14), dp(ctx, 9), dp(ctx, 14), dp(ctx, 9))
            isClickable = true
            if (onClick != null) setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } }
        }

    /** سطر ملاحظة أسفل الشاشة (باهت، وسط). */
    /**
     * إفصاح عن قايمة مقصوصة: «معروض 12 من 40».
     *
     * الشاشات كانت بتعرض `.take(N)` من غير ما تقول إن فيه باقي — فالمستخدم يفتكر إن دي
     * القايمة كلها. بيرجّع null لو مفيش قص، فما بيتضافش سطر زيادة.
     */
    fun moreNote(ctx: Context, shown: Int, total: Int): TextView? {
        if (total <= shown) return null
        val a = com.daftari.app.U.digits(shown.toString())
        val b = com.daftari.app.U.digits(total.toString())
        return note(ctx, "معروض " + a + " من " + b)
    }

    /**
     * ملاحظة صغيرة تحت المحتوى.
     * ⚠ لونها [SUB] — **للعمود الكحلي بس**. [SUB] على [CARD_IN] الكريمي = 1.39:1 (نص مش متشاف).
     * جوّه كارت كريمي استخدم [INK] مباشرة (`t(ctx, text, 10.5f, INK)`).
     */
    fun note(ctx: Context, text: String): TextView = t(ctx, text, 10.5f, SUB, center = true).apply {
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(ctx, 10)
        }
    }

    /** شريط تبويبات مقسّم: الكل | آيات | أحاديث … */
    fun tabbar(ctx: Context, items: List<String>, selected: Int): View {
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            background = round(ctx, Color.TRANSPARENT, 17, 1, 0x66C9A227)
            setPadding(dp(ctx, 3), dp(ctx, 3), dp(ctx, 3), dp(ctx, 3))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 34)).apply {
                topMargin = dp(ctx, 10)
            }
        }
        items.forEachIndexed { i, s ->
            val on = i == selected
            bar.addView(t(ctx, s, 11f, if (on) TITLE else SUB, bold = on, center = true).apply {
                gravity = Gravity.CENTER
                if (on) background = round(ctx, NAVY, 14, 1, GOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            })
        }
        return bar
    }

    /**
     * 21 ديسمبر 2026 — شريط تبويبات **بيتسحب أفقيًا** لما الأسماء تطول.
     *
     * `tabbar` بتقسّم العرض بالتساوي (وزن 1 لكل تاب)، فسبعة أسماء كتب على 1080px
     * طلّعت «سنن أبي» · «سنن» · «سنن ابن» · «صحيح» — بدايات أسماء مش أسماء.
     * هنا كل تاب بياخد عرضه الطبيعي، والشريط بيتسحب لو مجموعهم زاد عن الشاشة.
     */
    fun tabbarScroll(ctx: Context, items: List<String>, selected: Int): View {
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(ctx, 3), dp(ctx, 3), dp(ctx, 3), dp(ctx, 3))
        }
        items.forEachIndexed { i, s ->
            val on = i == selected
            bar.addView(t(ctx, s, 11.5f, if (on) TITLE else SUB, bold = on, center = true).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                if (on) background = round(ctx, NAVY, 14, 1, GOLD)
                setPadding(dp(ctx, 12), 0, dp(ctx, 12), 0)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                    marginEnd = dp(ctx, 4)
                }
            })
        }
        return android.widget.HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            background = round(ctx, Color.TRANSPARENT, 17, 1, 0x66C9A227)
            addView(bar, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(ctx, 34)))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 40)).apply {
                topMargin = dp(ctx, 10)
            }
        }
    }

    /** حالة فراغ: دايرة أيقونة كبيرة، عنوان، وصف، وزر. */
    fun emptyState(
        ctx: Context,
        kind: GlyphKind,
        title: String,
        sub: String,
        action: String? = null,
        onAction: (() -> Unit)? = null
    ): LinearLayout {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(ctx, 150), 0, 0)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val ring = FrameLayout(ctx).apply {
            background = round(ctx, Color.TRANSPARENT, 33, 1, 0x33A8B0C4)
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 66), dp(ctx, 66))
        }
        ring.addView(Glyph(ctx, kind, 0xFF8E97AC.toInt()).apply {
            layoutParams = FrameLayout.LayoutParams(dp(ctx, 26), dp(ctx, 26), Gravity.CENTER)
        })
        col.addView(ring)
        col.addView(t(ctx, title, 15f, TITLE, bold = true, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(ctx, 16)
            }
        })
        // ٢٥ ديسمبر ٢٠٢٦ — كان `SUB` (#A8B0C4) على كارت ورق = ١٫٤٧:١. المقيس على
        // `full4`: عيلة (200,194,180) على (218,212,195) = ٤٤ موضع، وأغلبهم نصوص
        // الحالة الفاضية دي. `INK2` على نفس الكارت = ٥٫٠٢:١.
        col.addView(t(ctx, sub, 11f, INK2, center = true).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(ctx, 6)
            }
        })
        // الزرار الصغير ده هو الفعل الوحيد في الحالة الفاضية (الزرار العريض مخفي وقتها)،
        // فلازم يشتغل. قبل كده كان بيترسم من غير onClick، يعني زرار بيقول «إضافة» ومش بيعمل حاجة.
        if (action != null) col.addView(button(ctx, action, onClick = onAction).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(ctx, 14)
            }
        })
        return col
    }

    /** صف إحصاء داخل بطاقة: اسم على اليمين ورقم على الشمال. */
    fun statRow(ctx: Context, label: String, value: String, big: Boolean = false): View {
        val line = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = round(ctx, CARD_IN, 8)
            setPadding(dp(ctx, 10), dp(ctx, if (big) 8 else 6), dp(ctx, 10), dp(ctx, if (big) 8 else 6))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(ctx, 4)
            }
        }
        // 23 ديسمبر 2026 — **«لا شيء» كانت بتتسرّب كقيمة.** حارس الصفر هنا كان بيحوّل أي
        // صفر لـ«لا شيء»، فالمستخدم بيقرا «لا شيء» جنب «الكتب» أو «الطهارة» ومش فاهم:
        // دي مش شاشة فاضية بلا رسالة، دي ليبل بقيمة اسمها «لا شيء». (المراجع لقاها في
        // PrayFiqhEasy · PraySeerah · PrayWomenFiqh — وكلها من نفس السطر ده.)
        // القيمة الفاضية بقت رسالة مفهومة، والرقم بيتفضل رقم.
        val shown = value.trim().let { if (it == "0" || it == "٠") "لسه مفيش" else value }
        line.addView(t(ctx, shown, if (big) 15f else 12.5f, INK, bold = true))
        line.addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        // 20 ديسمبر 2026 — MUTED (#6B7280) على CARD_IN (#D9D1C1) = تباين 3٫2:1، تحت 4٫5 لخط
        // صغير، فالسطور كانت بتبان «معطّلة» وهي إعدادات المستخدم بيعدّلها. بقت INK + حجم أكبر.
        line.addView(t(ctx, label, if (big) 12f else 11.5f, INK))
        return line
    }

    /** مفتاح تبديل مرسوم: كحلي مقفول/مفتوح زي التصميم. */
    class Switch(ctx: Context, on: Boolean) : FrameLayout(ctx) {
        private val knob = View(ctx)
        init {
            background = round(ctx, if (on) NAVY else TRACK_OFF, 9)
            knob.background = round(ctx, if (on) TITLE else 0xFFFFFFFF.toInt(), 7)
            addView(knob, LayoutParams(dp(ctx, 14), dp(ctx, 14), if (on) Gravity.RIGHT else Gravity.START).apply {
                topMargin = dp(ctx, 2)
                marginStart = dp(ctx, 2)
                marginEnd = dp(ctx, 2)
                bottomMargin = dp(ctx, 2)
            })
        }
    }

    /** معيّن ذهبي صغير (زخرفة عنوان القسم). */
    class Diamond(ctx: Context, private val side: Int, private val color: Int) : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
        private val path = Path()
        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            path.reset()
            path.moveTo(w / 2f, 0f); path.lineTo(w, h / 2f); path.lineTo(w / 2f, h); path.lineTo(0f, h / 2f); path.close()
            canvas.drawPath(path, paint)
        }
    }

    /** حلقة السبحة: حلقة ذهبية منقّطة، قلب كريمي، رقم كبير. */
    class BeadRing(ctx: Context, private val sizeDp: Int, private val count: String, private val caption: String) : View(ctx) {
        private val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; style = Paint.Style.FILL }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; style = Paint.Style.STROKE; strokeWidth = dp(context, 7).toFloat() }
        private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CARD; style = Paint.Style.FILL }
        private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK; textSize = dp(context, 30).toFloat(); typeface = cairo(context, true); textAlign = Paint.Align.CENTER }
        private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = MUTED; textSize = dp(context, 10).toFloat(); typeface = cairo(context, false); textAlign = Paint.Align.CENTER }
        override fun onMeasure(w: Int, h: Int) {
            val s = dp(context, sizeDp)
            setMeasuredDimension(s, s)
        }
        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f; val cy = height / 2f
            val rOuter = width / 2f - dp(context, 3)
            val rInner = rOuter - dp(context, 10)
            canvas.drawCircle(cx, cy, rInner + dp(context, 5), ringPaint)
            canvas.drawCircle(cx, cy, rInner, cardPaint)
            val beads = 44
            for (i in 0 until beads) {
                val a = Math.toRadians(i * 360.0 / beads)
                val x = cx + (rOuter - dp(context, 5) / 2f) * Math.cos(a).toFloat()
                val y = cy + (rOuter - dp(context, 5) / 2f) * Math.sin(a).toFloat()
                canvas.drawCircle(x, y, dp(context, 1.6).toFloat(), gold)
            }
            canvas.drawText(count, cx, cy + dp(context, 4).toFloat(), big)
            canvas.drawText(caption, cx, cy + dp(context, 20).toFloat(), small)
        }
    }

    /** زخرفة «نجمة ثمانية» الذهبية (شاشة عن دفتري). */
    class Ornament(ctx: Context, private val sizeDp: Int) : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; style = Paint.Style.STROKE; strokeWidth = dp(context, 1.4).toFloat() }
        private val path = Path()
        override fun onMeasure(w: Int, h: Int) { val s = dp(context, sizeDp); setMeasuredDimension(s, s) }
        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f; val cy = height / 2f; val r = width / 2f - dp(context, 2)
            path.reset()
            val n = 16
            for (i in 0 until n) {
                val rr = if (i % 2 == 0) r else r * 0.72f
                val a = Math.toRadians(i * 360.0 / n - 90)
                val x = cx + rr * Math.cos(a).toFloat(); val y = cy + rr * Math.sin(a).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            canvas.drawPath(path, paint)
            canvas.drawCircle(cx, cy, r * 0.42f, paint)
        }
    }
}
