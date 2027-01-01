package com.daftari.app.build.blk4

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.R

/**
 * عدة بناء الحزمة ٤ (شاشات ٨٠–٩٨) على لوحة التصميم الجديدة:
 * كحلي غامق للصفحة + كروت كريمي + ذهبي للتأكيد + دوائر زرقاء للأيقونات.
 * كل القيم من res/values/colors.xml (c_*) — مفيش قيمة لون جديدة هنا.
 */
object B4 {
    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    // ربط الرموز: الأسماء دي هي نقطة التحويل الوحيدة في الحزمة.
    // المطلوب عند الدمج: navy → R.color.c_bg (#0A1224) · cream → R.color.c_card (#F8F1E0)
    // · gold → R.color.c_gold (#C9A227) · blue → R.color.c_lapis (#1E3A6E).
    // لحد ما توكنات design_tokens.xml تبقى موجودة، القيم الحالية هي أقرب توكنات c_* متاحة.
    /**
     * ٢٣ ديسمبر ٢٠٢٦ — **اللوحة المزدوجة اتشالت.** كانت `Pal.OLD` (ألوان مكتوبة بالإيد) و`Pal.NEW`
     * (توكنات `design_tokens.xml`)، والافتراضي `OLD` — فـ٩٠ شاشة كانت بترسم القديم بلا ما حد
     * يطلب، و١٣٥ شاشة مخلوطة. القيم القديمة اتشالت والـenum اتشال: **كل دالة لون بترجّع توكن
     * التصميم، ومفيش بارامتر لون في أي دالة.** الشاشة اللي عايزة لون مختلف بتاخد التوكن بنفسها.
     *
     * **اللي مش محوّل وليه (مقيس):** `accentInk` = `accent_ink` نهاري #0F3D2E على الورق ١١٫٣:١ —
     * أقرب توكن ذهبي #C9A227 بيدي ٢٫١٥:١ و#8D6A18 بيدي ٤٫٤٣:١، يعني التحويل بيوحّش النص.
     * و`line` فاصل مش لون نص، و`ok`/`bad` ألوان حالة، فالتلاتة بيفضلوا زي ما هما.
     */
    // ٢٣ ديسمبر ٢٠٢٦ — **لوحة واحدة.** `Pal.OLD` كان بيختار `#0B1B3A`/`#FBF6E9` المكتوبين بالإيد،
    // و`Pal.OLD` هو الافتراضي، فـ٩٠ شاشة كانت بترسم القديم من غير ما حد ياخد باله (و١٣٥ مخلوطة).
    // القيم القديمة اتشالت: كل الدوال بترجع توكنات `design_tokens.xml` نفسها، والـenum
    // والافتراضي المخفي الاتنين اتشالوا — مفيش `p` تاني في أي دالة لون.
    fun navy(c: Context) = c.getColor(R.color.c_bg)
    fun cream(c: Context) = c.getColor(R.color.c_card)
    /**
     * ٢٠٢٦/١٢/٢٠ — `gold` كان `#C9A227` وبيتستخدم **لون نص** في ٢٩٢ موضع.
     * على الورق `#FBF6E9` ده تباين ٢٫١٣:١ — أقل من AA بكتير (عيب المراجع البصري).
     * دلوقتي `gold` = لون النص الآمن (`accent_ink`: نهاري #0F3D2E ٨٫٦:١ · ليلي #C9A227)،
     * و`goldFill` = الذهبي الأصلي للحدود والخلفيات والزينة بس.
     */
    // ٢٥ ديسمبر ٢٠٢٦ — **الاسم بقى يوصف الدور: `accent_ink`.** القيمة `#0F3D2E` (زمردي على
    // الورق، `#C9A227` على الليل) — نفس القيمة اللي المستخدم وافق عليها، الاسم بس اللي اتصلح.
    fun accentInk(c: Context) = c.getColor(R.color.accent_ink)
    /** ذهبي حبر حقيقي على الورق (٤٫٩٢:١). **مش** بديل عن `accentInk` — دول لونين مختلفين. */
    fun goldInk(c: Context) = c.getColor(R.color.gold_ink)
    /** ٢٥ ديسمبر ٢٠٢٦ — **ذهبي على الكحلي = `GOLD_ON_DARK` (٧٫٧:١).**
     * `accentInk()` (= `accent_ink` = `#0F3D2E`، زمردي غامق) على الكحلي ١٫٥٤:١ —
     * المقيس في `sharh9` على `Sys102`: «مسجد» و«سورة النساء · الآية ١٠٣».
     * القاعدة: الورق ⇒ `accentInk()` · الكحلي ⇒ `goldOnDark()`. */
    fun goldOnDark(c: Context) = com.daftari.app.ui.design.DesignTokens.GOLD_ON_DARK
    fun goldFill(c: Context) = c.getColor(R.color.c_c9a227)
    // ٢٣ ديسمبر ٢٠٢٦ — دور الإبراز/التمييز بقى **الزمردي**. الأزرق القديم `#24446E` هو اللون
    // التالت في الدور، والزمردي واخد نفس الدور بقرار المالك — التحويل ده هو اللي بيحل
    // مشكلة التباين الحقيقية (الكحلي والكريمي قريبين أصلًا).
    fun blue(c: Context) = c.getColor(R.color.c_accent)
    fun ink(c: Context) = c.getColor(R.color.c_ink)
    // muted على الكارت: القديم ٤٫٤٨:١ (تحت AA) → `c_ink2` بيدي ٦٫٦٠:١.
    fun muted(c: Context) = c.getColor(R.color.c_ink2)
    fun line(c: Context) = c.getColor(R.color.c_e8e1d4)
    fun soft(c: Context) = c.getColor(R.color.c_cream2)
    fun ok(c: Context) = c.getColor(R.color.c_2e7d4f)
    fun bad(c: Context) = c.getColor(R.color.c_9b2c2c)
    fun onNavySoft(c: Context) = c.getColor(R.color.c_9fcbe4)

    fun font(c: Context, id: Int, fallback: String = "sans-serif"): Typeface =
        try { c.resources.getFont(id) } catch (e: Throwable) { Typeface.create(fallback, Typeface.NORMAL) }

    fun rounded(c: Context, fill: Int, radius: Int, stroke: Int? = null, strokeWidth: Int = 1): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill); cornerRadius = dp(c, radius).toFloat()
            if (stroke != null) setStroke(dp(c, strokeWidth), stroke)
        }

    fun text(c: Context, s: String, size: Float, color: Int, bold: Boolean = false, amiri: Boolean = false): TextView =
        TextView(c).apply {
            // ١ يناير ٢٠٢٧ — **نص فيه تشكيل ⇒ Amiri** (قرار Main). Cairo بيرسم الحركات
            // غلط: «زَرَان» طلعت «ززان» على جهاز حقيقي. الحارس هنا مش في ٤١٤ ملف.
            // و**أميرى تحت ١٣sp ممنوع**: الحركات بتتقارب من الحروف. الحجم بيترفع للحد.
            val amiriFace = amiri || com.daftari.app.Tashkeel.has(s)
            text = s; textSize = com.daftari.app.Tashkeel.size(size, amiriFace); setTextColor(color)
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            typeface = when {
                amiriFace -> font(c, R.font.amiri)
                bold -> font(c, R.font.cairo_bold, "sans-serif-medium")
                else -> font(c, R.font.cairo)
            }
        }

    /** «الأحد 4 رجب 1448 هـ · القاهرة» — محسوبة من تاريخ الجهاز وإعداد المدينة، مش مكتوبة. */
    fun dateLine(c: Context): String = com.daftari.app.blk2.B2.dateLine(c)

    fun page(c: Context): Pair<ScrollView, LinearLayout> {
        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            // ٢٢ ديسمبر ٢٠٢٦ — نفس عيب `Ui.page`: dp(40) = ١٢٠px والناف بار ١٧١px،
            // فآخر كارت (Quran46Games) كان بيتقصّ تحت شريط التابات. الرقم من النظام.
            setPadding(dp(c, 14), dp(c, 14), dp(c, 14),
                (try { val id = c.resources.getIdentifier("navigation_bar_height", "dimen", "android")
                       if (id > 0) c.resources.getDimensionPixelSize(id) else 0 } catch (e: Throwable) { 0 }) + dp(c, 24))
        }
        val sv = ScrollView(c).apply {
            isVerticalScrollBarEnabled = false; isFillViewport = true
            // **طبقة العمق:** الكحلي + نمط هندسي محفور بسقف شفافية ≈٥.٩٪، ورا المحتوى مش فوقه.
            // النمط مرسوم بالكود (مفيش صورة)، وشدّته من إعداد المستخدم، ومقصوصة عند السقف.
            // ترتيب الطبقات: تدرّج → نمط → محتوى → فينييت.
            background = try { com.daftari.app.build.sys.SysBPatterns.pageBackground(c) }
                         catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); android.graphics.drawable.ColorDrawable(navy(c)) }
            // الفينييت فوق المحتوى: `foreground` بيترسم بعد الأبناء وما بياخدش لمس.
            foreground = try { com.daftari.app.build.sys.SysBPatterns.vignette(c) }
                         catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null }
            addView(col)
        }
        // ٢٩ ديسمبر ٢٠٢٦ — **آخر صف كان بيروح تحت شريط التابات** (مقيس على `B4ZakatLive`:
        // «ديون لي عند الناس» مقطوع). الحشوة كانت بتحجز شريط النظام بس. بعد ما الشريط
        // بيتقاس، بنضيف ارتفاعه للحشوة السفلية عشان آخر صف يتسحب فوقه ويبان كامل.
        // ٢٩ ديسمبر ٢٠٢٦ — الحجز كان بيتحسب قبل ما الشريط يتقاس (height=0)، فآخر صف فضل
        // مقطوع (مقيس: ٧٣px من ١١٥ ظاهر، وسطر القيمة ٠٪). بقى: محاولة فورية + متأخرة،
        // وبديل 56dp لو الشريط لسه مالوش ارتفاع — الرقم من مقاس شريط التابات في التصميم.
        fun reserveBottom() = try {
                val bh = com.daftari.app.ui.design.TabInset.barHeight(c).let { if (it > 0) it else dp(c, 56) }
                run {
                    val navPx = try {
                        val id = c.resources.getIdentifier("navigation_bar_height", "dimen", "android")
                        if (id > 0) c.resources.getDimensionPixelSize(id) else 0
                    } catch (e: Throwable) { 0 }
                    val want = navPx + dp(c, 24) + bh
                    if (col.paddingBottom != want) {
                        col.setPadding(col.paddingLeft, col.paddingTop, col.paddingRight, want)
                    }
                }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        sv.post { reserveBottom() }
        sv.postDelayed({ reserveBottom() }, 400)
        return sv to col
    }

    /** الباب المفتوح دلوقتي — بيكتبه `DoorFragment` عند الفتح. فاضي = لون الهوية. */
    fun currentDoor(c: Context): String = try { com.daftari.app.build.sys.S.prefs(c).get("b4_door", "") } catch (e: Throwable) { "" }

    fun setCurrentDoor(c: Context, door: String) { try { com.daftari.app.build.sys.S.prefs(c).put("b4_door", door) } catch (e: Throwable) { } }

    /** لون الباب من نفس خريطة الأبواب — ومفيش لون جديد. ٠ = مفيش باب مفتوح. */
    fun doorAccent(c: Context): Int {
        val id = currentDoor(c)
        if (id.isBlank()) return 0
        return try { com.daftari.app.build.sys.SysBDoorDesign.accent(c, id) } catch (e: Throwable) { 0 }
    }

    /** خط ٢dp بيتلاشى من الطرفين — شكل محفور، مش شريط. */
    private fun accentRule(c: Context, color: Int): View = object : View(c) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
            super.onSizeChanged(w, h, ow, oh)
            p.shader = android.graphics.LinearGradient(0f, 0f, w.toFloat(), 0f,
                intArrayOf(0x00FFFFFF and color, (0xD0 shl 24) or (color and 0x00FFFFFF), 0x00FFFFFF and color),
                floatArrayOf(0f, 0.5f, 1f), android.graphics.Shader.TileMode.CLAMP)
        }
        override fun onDraw(canvas: Canvas) { canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), p) }
    }.apply {
        layoutParams = LinearLayout.LayoutParams(-1, dp(c, 2)).apply { topMargin = dp(c, 6); bottomMargin = dp(c, 6) }
    }

    fun header(c: Context, col: LinearLayout, title: String, sub: String = "", date: String = dateLine(c)) {
        // ٢٨ ديسمبر ٢٠٢٦ — **بلوك العنوان بقى كحلي `#131D34` زي التصميم المعتمد (family patch، B4).**
        // قبل كده العنوان والسطر والتاريخ كانوا بيتكتبوا على خلفية الصفحة نفسها. دلوقتي
        // بقوا جوّه بلوك كحلي مسطّح بزوايا سفلية — نفس بلوك B2 بالحرف، عشان الـ٤٠٠ شاشة
        // يبقى شكلهم واحد.
        // **مهم:** البلوك بيتضاف للـ`col` الموجود اللي الشاشة بتملكه. مفيش wrapper ومفيش
        // view جديدة بترجع — الرجوع اللي فات كسر ٣٠١ شاشة بـ`The specified child already
        // has a parent` لأن القالب بيرجّع views محتجزين جوّاه.
        val shownSub = sub.replace(Regex("^[A-Z]+-\\d+\\s*[·•-]?\\s*"), "")
        col.addView(LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF131D34.toInt())
                cornerRadii = floatArrayOf(0f, 0f, 0f, 0f,
                    dp(c, 18).toFloat(), dp(c, 18).toFloat(), dp(c, 18).toFloat(), dp(c, 18).toFloat())
            }
            setPadding(dp(c, 14), dp(c, 16), dp(c, 14), dp(c, 14))
            addView(text(c, title, 20f, 0xFFF8F1E0.toInt(), bold = true).apply { gravity = Gravity.CENTER })
            if (shownSub.isNotBlank()) addView(text(c, shownSub, 13f, 0xFFC9CEDA.toInt()).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(c, 4), 0, 0)
            })
            if (date.isNotBlank()) addView(text(c, date, 12f, 0xFFC9CEDA.toInt()).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(c, 4), 0, dp(c, 6))
            })
        })
    }

    fun screen(c: Context, title: String, sub: String = "", date: String = dateLine(c)): Pair<ScrollView, LinearLayout> {
        val (sv, col) = page(c); header(c, col, title, sub, date); return sv to col
    }

    fun card(c: Context, col: LinearLayout, goldBorder: Boolean = false): LinearLayout {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = rounded(c, cream(c), 22, if (goldBorder) accentInk(c) else null, 1)
            setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(c, 12) }
        }
        col.addView(box); return box
    }

    // ٢١ ديسمبر ٢٠٢٦ — **لون الرمز بيتحسب من سطوع اللي تحته، مش مفترض.**
    // الفئة كلها كانت بتفترض إن الخلفية فاتحة والرمز ذهبي. في لوحة NEW الخلفية بقت
    // كحلي غامق و`gold` بقت خضرا غامقة (#0F3D2E): الرمز على الدايرة **مش باين خالص**
    // (نفس عيب حبّة الأرقام اللي كان 1.84:1). الدالة دي بتاخد اللون المفضّل، ولو
    // التباين أقل من 4.5:1 بتختار كريمي/حبر حسب سطوع الخلفية.
    fun lumOf(color: Int): Double {
        fun lin(v: Int): Double { val x = v / 255.0; return if (x <= 0.03928) x / 12.92 else Math.pow((x + 0.055) / 1.055, 2.4) }
        return 0.2126 * lin((color shr 16) and 0xFF) + 0.7152 * lin((color shr 8) and 0xFF) + 0.0722 * lin(color and 0xFF)
    }

    fun contrastOf(a: Int, b: Int): Double {
        val la = lumOf(a); val lb = lumOf(b)
        val hi = Math.max(la, lb); val lo = Math.min(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    /**
     * اللون اللي يبان على [bg]: المفضّل لو تباينه ≥ 4.5، وإلا أعلى تباين من المرشّحين.
     *
     * ٢١ ديسمبر ٢٠٢٦ — **الوضع الليلي كسر الفكرة القديمة.** كانت بترجع `cream(c)` لو
     * الخلفية غامقة، وفي `values-night` الـ`cream` نفسه غامق (`c_card` = #1B1815) —
     * يعني الاختيار كان بيرجع لون غامق على خلفية غامقة. الأرقام اللي بلّغ عنها المراجع:
     * زر ممتلئ #1B1815 على #14211C = **1.06:1**، وشريحة #1B1815 على #12100E = 1.07:1.
     * فبقى فيه مرشّحين ثابتين (فاتح وغامق) بيتنافسوا بالتباين مع ألوان النظام — الأعلى
     * بيفوز، فالنهاري زي ما هو والليلي بيتصلح من نفسه.
     */
    private const val FG_LIGHT = 0xFFF8F1E0.toInt()
    private const val FG_DARK = 0xFF1B2436.toInt()

    fun fgOn(c: Context, bg: Int, preferred: Int): Int {
        if (contrastOf(preferred, bg) >= 4.5) return preferred
        val candidates = intArrayOf(cream(c), ink(c), FG_LIGHT, FG_DARK)
        var best = candidates[0]
        var bestRatio = contrastOf(best, bg)
        for (k in candidates) {
            val r = contrastOf(k, bg)
            if (r > bestRatio) { best = k; bestRatio = r }
        }
        return best
    }

    fun circle(c: Context, glyph: String, size: Int = 44, fill: Int = blue(c), glyphColor: Int = accentInk(c)): TextView =
        TextView(c).apply {
            text = glyph; textSize = 17f; gravity = Gravity.CENTER
            setTextColor(fgOn(c, fill, glyphColor))
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(fill) }
            layoutParams = LinearLayout.LayoutParams(dp(c, size), dp(c, size))
        }

    fun cardHead(c: Context, card: LinearLayout, title: String, sub: String = "", glyph: String = "") {
        val row = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val colT = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        colT.addView(text(c, title, 17f, ink(c), bold = true))
        if (sub.isNotBlank()) colT.addView(text(c, sub, 12f, muted(c)).apply { setPadding(0, dp(c, 2), 0, 0) })
        row.addView(colT, LinearLayout.LayoutParams(0, -2, 1f))
        if (glyph.isNotBlank()) row.addView(circle(c, glyph, 44, blue(c), accentInk(c)), LinearLayout.LayoutParams(dp(c, 44), dp(c, 44)).apply { marginStart = dp(c, 12) })
        card.addView(row)
    }

    fun hr(c: Context, card: LinearLayout, top: Int = 6, bottom: Int = 6) {
        card.addView(View(c).apply {
            setBackgroundColor(line(c))
            layoutParams = LinearLayout.LayoutParams(-1, dp(c, 1)).apply { topMargin = dp(c, top); bottomMargin = dp(c, bottom) }
        })
    }

    fun hrow(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }

    fun addW(parent: LinearLayout, v: View, weight: Float, gap: Int = 8) {
        parent.addView(v, LinearLayout.LayoutParams(0, -2, weight).apply { marginStart = B4.dp(v.context, gap) })
    }

    fun row(c: Context, card: LinearLayout, title: String, sub: String = "", end: View? = null, titleColor: Int? = null) {
        val r = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(0, dp(c, com.daftari.app.ui.design.Density.padV(c) + 7), 0, dp(c, com.daftari.app.ui.design.Density.padV(c) + 7))
        }
        val colT = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        colT.addView(text(c, title, com.daftari.app.ui.design.Density.textSp(c), titleColor ?: ink(c), bold = true))
        if (sub.isNotBlank()) colT.addView(text(c, sub, 11.5f, muted(c)).apply { setPadding(0, dp(c, 2), 0, 0) })
        r.addView(colT, LinearLayout.LayoutParams(0, -2, 1f))
        if (end != null) r.addView(end, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(c, 10) })
        card.addView(r)
    }

    fun pill(c: Context, s: String, on: Boolean = false, small: Boolean = false): TextView =
        // ٣٥ موضع. نفس العيب: `cream` على `blue` بيبقى 1.06:1 في الليلي.
        text(c, s, if (small) 11f else 12.5f,
            if (on) fgOn(c, blue(c), cream(c)) else onNavySoft(c), bold = true).apply {
            gravity = Gravity.CENTER
            background = if (on) rounded(c, blue(c), 14) else rounded(c, navy(c), 14, accentInk(c))
            setPadding(dp(c, 14), dp(c, 7), dp(c, 14), dp(c, 7))
        }

    fun creamPill(c: Context, s: String): TextView = text(c, s, 11f, ink(c), bold = true).apply {
        gravity = Gravity.CENTER
        background = rounded(c, soft(c), 12); setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5))
    }

    fun toggle(c: Context, on: Boolean): View = B4Toggle(c, on)

    fun toggleRow(c: Context, card: LinearLayout, title: String, sub: String, on: Boolean) {
        row(c, card, title, sub, toggle(c, on))
        hr(c, card, 2, 2)
    }

    fun button(c: Context, s: String, filled: Boolean = true, onClick: (() -> Unit)? = null): TextView =
        // ٢١ ديسمبر ٢٠٢٦ — ٤٠١ موضع. `cream` على `blue` = 9.89:1 نهاري، و**1.06:1** ليلي
        // (الاتنين بيبقوا شبه أسود). بقى يمرّ على `fgOn` فبيختار اللي يبان فعلًا.
        text(c, s, 15f, fgOn(c, if (filled) blue(c) else c.getColor(R.color.c_0b2a1f), cream(c)), bold = true).apply {
            gravity = Gravity.CENTER
            background = if (filled) rounded(c, blue(c), 18) else rounded(c, c.getColor(R.color.c_0b2a1f), 18, accentInk(c))
            setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14))
            isClickable = true
            if (onClick != null) setOnClickListener { onClick() }
        }

    fun footer(c: Context, col: LinearLayout, s: String) {
        col.addView(text(c, s, 12f, onNavySoft(c)).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(c, 18), 0, dp(c, 8))
        })
    }

    fun spacer(c: Context, col: LinearLayout, h: Int) {
        col.addView(View(c).apply { layoutParams = LinearLayout.LayoutParams(-1, dp(c, h)) })
    }

    fun bar(c: Context, ratio: Float, h: Int = 4): View {
        val wrap = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(-1, dp(c, h))
            background = rounded(c, line(c), h)
        }
        val fill = View(c).apply { background = rounded(c, accentInk(c), h) }
        wrap.addView(fill, LinearLayout.LayoutParams(0, dp(c, h), ratio.coerceIn(0f, 1f)))
        if (ratio < 1f) wrap.addView(View(c), LinearLayout.LayoutParams(0, dp(c, h), (1f - ratio).coerceIn(0f, 1f)))
        return wrap
    }


    // ---- مكوّنات مشتركة بين شاشات الحزمة ----
    /**
     * ٢١ ديسمبر ٢٠٢٦ — **لون النص بيتحسب من سطوع خلفيته، مش مفترض.**
     * في لوحة «NEW» الحبّة الذهبية بتطلع خضرا غامقة (#0F3D2E)، والنص كان `ink` كحلي
     * غامق: **1.84:1** — رقم مش مقروء (مقيس من بكسل لقطة `Quran46Dash`). الأبيض على
     * نفس الحبّة 10.8:1. الدالة كانت بتفترض إن الخلفية ذهبية فاتحة.
     */
    fun goldPill(c: Context, s: String): TextView {
        val bg = accentInk(c)
        return text(c, s, 11f, fgOn(c, bg, ink(c)), bold = true).apply {
            gravity = Gravity.CENTER
            background = rounded(c, bg, 12); setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5))
        }
    }

    fun chip(c: Context, s: String, on: Boolean): TextView =
        // ٦ مواضع. `cream` على `navy` = 16.58:1 نهاري و1.07:1 ليلي.
        text(c, s, 12.5f,
            if (on) fgOn(c, cream(c), ink(c)) else fgOn(c, navy(c), cream(c)), bold = true).apply {
        gravity = Gravity.CENTER
        background = if (on) rounded(c, cream(c), 16) else rounded(c, navy(c), 16, accentInk(c))
        setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8))
        isClickable = true
    }

    fun segmented(c: Context, items: List<String>, selected: Int): View {
        val row = hrow(c)
        items.forEachIndexed { i, s ->
            val on = i == selected
            row.addView(text(c, s, 11.5f, if (on) fgOn(c, blue(c), cream(c)) else muted(c), bold = on).apply {
                gravity = Gravity.CENTER
                background = if (on) rounded(c, blue(c), 10) else rounded(c, c.getColor(com.daftari.app.R.color.c_e8e1d4), 10)
                setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6))
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B4.dp(c, 4) })
        }
        return row
    }

    fun valueBox(c: Context, s: String, bg: Int? = null): TextView = text(c, s, 13f, ink(c), bold = true).apply {
        gravity = Gravity.CENTER
        background = rounded(c, bg ?: soft(c), 10); setPadding(dp(c, 12), dp(c, 8), dp(c, 12), dp(c, 8))
        layoutParams = LinearLayout.LayoutParams(dp(c, 96), -2)
    }

    fun stepper(c: Context, label: String, value: Int): View {
        val row = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = rounded(c, soft(c), 12)
            setPadding(dp(c, 8), dp(c, 5), dp(c, 8), dp(c, 5))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        row.addView(text(c, label, 12.5f, ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(text(c, "−", 14f, muted(c)).apply { gravity = Gravity.CENTER })
        row.addView(text(c, "$value", 13f, ink(c), bold = true).apply {
            gravity = Gravity.CENTER
            background = rounded(c, cream(c), 10, accentInk(c)); setPadding(dp(c, 9), dp(c, 3), dp(c, 9), dp(c, 3))
        })
        row.addView(text(c, "+", 14f, muted(c)).apply { gravity = Gravity.CENTER })
        return row
    }

    fun tableHead(c: Context, card: LinearLayout, cols: List<String>) {
        val r = hrow(c).apply { setPadding(0, dp(c, 8), 0, dp(c, 6)) }
        cols.forEachIndexed { i, s ->
            r.addView(text(c, s, 11f, muted(c), bold = true).apply {
                gravity = if (i == 0) Gravity.CENTER_VERTICAL else Gravity.CENTER
            }, LinearLayout.LayoutParams(0, -2, if (i == 0) 1.4f else 1f))
        }
        card.addView(r)
        hr(c, card, 0, 4)
    }

    fun tableRow(c: Context, card: LinearLayout, cells: List<String>, bold: Boolean = false) {
        val r = hrow(c).apply { setPadding(0, dp(c, 7), 0, dp(c, 7)) }
        cells.forEachIndexed { i, s ->
            r.addView(text(c, s, if (i == 0) 13f else 12.5f, ink(c), bold = bold || i == 0).apply {
                gravity = if (i == 0) Gravity.CENTER_VERTICAL else Gravity.CENTER
            }, LinearLayout.LayoutParams(0, -2, if (i == 0) 1.4f else 1f))
        }
        card.addView(r)
        hr(c, card, 0, 0)
    }

    fun dashed(c: Context, fill: Int): GradientDrawable = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(c, 18).toFloat()
        setStroke(dp(c, 1), accentInk(c), dp(c, 5).toFloat(), dp(c, 4).toFloat())
    }
}

/** مفتاح تشغيل/إيقاف بالشكل اللي في التصميم: مسار مستدير + قرص داخلي. */
class B4Toggle(c: Context, private var on: Boolean) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onMeasure(w: Int, h: Int) { setMeasuredDimension(B4.dp(context, 46), B4.dp(context, 26)) }
    override fun onDraw(canvas: Canvas) {
        val hh = height.toFloat(); val ww = width.toFloat(); val rad = hh / 2f
        p.color = if (on) B4.accentInk(context) else 0xFFCFCFCF.toInt()
        canvas.drawRoundRect(RectF(0f, 0f, ww, hh), rad, rad, p)
        r.color = B4.navy(context)
        canvas.drawCircle(if (on) rad else ww - rad, rad, rad - B4.dp(context, 3), r)
    }
}

/** قوس تقدّم (حلقة) للعدّادات والمؤقتات. */
class B4Ring(c: Context, private var progress: Float, private val trackColor: Int, private val arcColor: Int, private val thickDp: Int = 10) : View(c) {
    fun setProgress(v: Float) { progress = v }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    override fun onDraw(canvas: Canvas) {
        p.strokeWidth = B4.dp(context, thickDp).toFloat()
        val pad = p.strokeWidth / 2f
        val box = RectF(pad, pad, width - pad, height - pad)
        p.color = trackColor; canvas.drawArc(box, 0f, 360f, false, p)
        p.color = arcColor; canvas.drawArc(box, -90f, 360f * progress.coerceIn(0f, 1f), false, p)
    }
}
