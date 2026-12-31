package com.daftari.app.ui.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.widget.Scroller
import com.daftari.app.U
import com.daftari.app.ui.design.GoldGlyphDrawable
import com.daftari.app.ui.doors.Placement
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * ٢٦ ديسمبر ٢٠٢٦ — **دايرة الأبواب** (المرجع النهائي للرئيسية).
 *
 * الدواير هي اللي بتلف، والقرص اللي في النص ثابت (بيترسم بره المكوّن ده).
 * - كل باب = دايرة ذهبية بأيقونته + اسمه في حجيرة تحتها.
 * - الدوران بالإصبع وبيوقف على **خانة** (snap) مش حر.
 * - الباب اللي بيقف على ١٢ اتجاه بيكبر ويضيء واسمه يبان أوضح.
 * - دوسة على دايرة بتفتح بابها.
 *
 * **الأسماء والأعداد بتتقرا من `Placement.doors()`** — مش أرقام مكتوبة هنا، فلو
 * الأبواب زادت أو نقصت الدايرة بتتظبط لوحدها وكل اسم بيظهر مرة واحدة.
 */
class DoorDialView @JvmOverloads constructor(
    ctx: Context,
    attrs: AttributeSet? = null,
) : View(ctx, attrs) {

    /** باب واحد على الدايرة. */
    data class Node(val id: String, val label: String, val target: String)

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **أسماء العرض المختصرة على الدايرة.** الأسماء الكاملة تفضل في
     * `placement.json` زي ما هي؛ دي للعرض بس، مكتوبة بالقصد عشان تلمّ من غير قصّ آلي.
     * الترتيب هنا هو ترتيب الدايرة، والمفتاح هو `id` الباب.
     */
    private val SHORT = mapOf(
        "quran" to "القرآن",
        "dhikr" to "الأذكار",
        "library" to "المكتبات",
        "tajweed" to "التجويد",
        "fatwa" to "الفتاوى",
        "knowledge" to "العلم",
        "seasons" to "المواسم",
        "alarm" to "المنبه",
        "money" to "المال",
        "family" to "الأسرة",
        "life" to "حياتي",
        "system" to "النظام",
        "settings" to "الإعدادات",
        "usul-fiqh" to "الأصول",
        "adhkar-raaqiq" to "الرقائق",
        "tarajim" to "التراجم",
        "tafsir" to "التفسير",
        "tarikh" to "التاريخ",
        "fiqh" to "الفقه",
        "hadith" to "الحديث",
        "worship" to "العبادة"
    )

    var nodes: List<Node> = emptyList()
        set(v) { field = v; slotAngle = if (v.isEmpty()) 360f else 360f / v.size; invalidate(); updateA11y() }
    var onPick: ((Node) -> Unit)? = null

    // ٣٠ ديسمبر ٢٠٢٦ — **الوصول مش اختياري.** الدولاب كان بياخد اللمس جوه `onTouchEvent`
    // وما كانش بيطلّع أي عنصر في شجرة الـaccessibility، يعني قارئ الشاشة كان بيشوف
    // شاشة الرئيسية فاضية: ٢١ بابًا مش موجودين لمستخدم كفيف. دلوقتي الـView نفسه عنصر
    // قابل للضغط، ووصفه بيتغيّر مع الباب اللي واقف فوق.
    init {
        isClickable = true
        isFocusable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
        updateA11y()
    }

    /** فهرس الباب الواقف فوق (أقرب باب لزاوية ١٢ظ). */
    private fun topDoorIndex(): Int {
        if (nodes.isEmpty()) return -1
        var best = 0
        var bestD = Float.MAX_VALUE
        for (i in nodes.indices) {
            val rel = normalize(rotationDeg + i * slotAngle)
            val d = minOf(rel, 360f - rel)
            if (d < bestD) { bestD = d; best = i }
        }
        return best
    }

    /** وصف قارئ الشاشة: الباب الحالي + عدد الأبواب + إزاي يتنقّل. */
    private fun updateA11y() {
        val i = topDoorIndex()
        contentDescription = if (i < 0 || i >= nodes.size) "دايرة أبواب التطبيق"
        else "دايرة الأبواب — الباب الحالي: " + nodes[i].label + ". حواليه " +
            U.digits(nodes.size.toString()) + " بابًا. اسحب يمين أو شمال للتنقل، ودوس مرتين للفتح."
    }

    /** دوسة قارئ الشاشة (أو Enter) = فتح الباب اللي واقف فوق. */
    override fun performClick(): Boolean {
        val i = topDoorIndex()
        if (i >= 0 && i < nodes.size) onPick?.invoke(nodes[i])
        return super.performClick()
    }

    private val scroller = Scroller(ctx)
    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private var slotAngle = 360f / 14f

    /** كاش الأيقونات: مكوّن واحد لكل اسم، مش رسم جديد في كل إطار. */
    private val glyphs = HashMap<String, GoldGlyphDrawable>()

    /** أيقونة الباب — من مجموعة التطبيق الموجودة، بلا أي صورة جديدة. */
    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **كل باب أيقونته.** كان ١٤ باب بيرجعوا نفس أيقونة الكتاب،
     * فالتايرة كانت ٢١ دايرة فيهم ٨ نسخ من نفس الرمز. الخريطة من ماب Main (Font Awesome
     * Free solid)، والملفات في `res/drawable/door_*.xml` — مسار المصدر نفسه، واللون
     * بيتحدد بالتنت في `GoldGlyphDrawable`.
     */
    private fun glyphFor(label: String): Int = when (label) {
        "القرآن" -> com.daftari.app.R.drawable.door_book_quran
        "الأذكار" -> com.daftari.app.R.drawable.door_hands_praying
        "المكتبات" -> com.daftari.app.R.drawable.door_book_open
        "التجويد" -> com.daftari.app.R.drawable.door_highlighter
        "الفتاوى" -> com.daftari.app.R.drawable.door_comment_dots
        "العلم" -> com.daftari.app.R.drawable.door_graduation_cap
        "المواسم" -> com.daftari.app.R.drawable.door_calendar_days
        "المنبه" -> com.daftari.app.R.drawable.door_bell
        "المال" -> com.daftari.app.R.drawable.door_coins
        "الأسرة" -> com.daftari.app.R.drawable.door_users
        "حياتي" -> com.daftari.app.R.drawable.door_heart
        "النظام" -> com.daftari.app.R.drawable.door_sliders
        "الإعدادات" -> com.daftari.app.R.drawable.door_gear
        "الأصول" -> com.daftari.app.R.drawable.door_sitemap
        "الرقائق" -> com.daftari.app.R.drawable.door_seedling
        "التراجم" -> com.daftari.app.R.drawable.door_address_card
        "التفسير" -> com.daftari.app.R.drawable.door_magnifying_glass
        "التاريخ" -> com.daftari.app.R.drawable.door_landmark
        "الفقه" -> com.daftari.app.R.drawable.door_scale_balanced
        "الحديث" -> com.daftari.app.R.drawable.door_scroll
        "العبادة" -> com.daftari.app.R.drawable.door_mosque
        else -> com.daftari.app.R.drawable.mh_glyph_more
    }

    /** زاوية الدوران الحالية بالدرجات. */
    private var rotationDeg = 0f

    // ——— القرص الذهبي في القلب (٢٦ ديسمبر ٢٠٢٦) ———
    // المرجع بيحط «الصلاة القادمة» جوه قرص في نص الدايرة، والقرص **ثابت** والدواير هي
    // اللي بتلف حواليه. البيانات بتيجي من MoslayHomeFragment.setCenter().
    private var centerName: String = ""
    private var centerTime: String = ""
    private var centerRemain: String = ""

    /** نص القرص. الفاضي بيترسم مكانه شرطة، مش سكوت. */
    fun setCenter(name: String, time: String, remain: String) {
        if (name == centerName && time == centerTime && remain == centerRemain) return
        centerName = name; centerTime = time; centerRemain = remain
        invalidate()
    }

    private val discBody = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val discRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(1.6f); color = 0x88C9A227.toInt()
    }
    private val discStar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val discCap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.NORMAL)
        color = 0xFF3A4454.toInt()
    }
    private val discName = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        color = com.daftari.app.ui.design.Tokens.NAVY
    }
    private val discTime = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        color = com.daftari.app.ui.design.Tokens.NAVY
    }
    private val discRemain = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.NORMAL)
        color = 0xFF3A4454.toInt()
    }

    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(2f); color = 0x66C9A227
    }
    private val thinRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(1f); color = 0x33C9A227
    }
    private val arcInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val innerRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val dotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0x55C9A227
    }
    private val nodeBody = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val nodeRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(1.5f)
    }
    private val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp(1f); color = 0x66C9A227
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = w / 2f; val cy = h / 2f
        // ٢٦ ديسمبر ٢٠٢٦ — **نصف القطر من العرض، مش من الأصغر.** المربع بقى أقصر من عرضه
        // (ضغط رأسي للرئيسية)، و`min(w,h)` كان هيصغّر الدايرة مع كل قصّ. الدايرة قطرها
        // ٠٫٧٣ من العرض وبتدخل في ارتفاع ٠٫٨٤، فالارتفاع الزيادة مش محتاج يتحسب.
        val outer = w / 2f - dp(10f)
        // ٢٦ ديسمبر ٢٠٢٦ — القطر نزل من ٠٫٨٦ لـ٠٫٧٥: الاسم بقى ١١sp (الحد المقبول للقراية)،
        // والحجيرة اللي تحت العقدة بقت أعرض وأطول، فالمساحة الرأسية للهوامش لازم تكفيها.
        // ٢٦ ديسمبر ٢٠٢٦ — الدايرة رجعت لـ٠٫٧٨ (كانت ٠٫٧٥) والقرص نزل لـ٠٫٤٨ من نص القطر:
        // اللقطة nav12 قاست ٤ حجيرات قاعدة على حرف القرص (المكتبات · التجويد · الفتاوى · العلم).
        // ٢٦ ديسمبر ٢٠٢٦ — ٠٫٨٢ بيدي قطر ٠٫٧٢ من عرض الشاشة بالظبط (المقاس في الموك أب):
        // 2 × 0.82 × (W/2 − 10dp) ≈ 0.72W. كانت ٠٫٧٥ = ٠٫٦٧، فالفاصل بين القرص والعقد ضاق.
        // ٢٧ ديسمبر ٢٠٢٦ — **الحلقة نزلت لـ٠٫٧٣٥ زي الموك أب.** مقاس من `home-v5.png`:
        // نصف قطر حلقة الأبواب ٢٦٥px من ٧٦٠ = **٠٫٣٤٩ من العرض**، وعندنا كانت ٤٢٠٫٨px من
        // ١٠٨٠ = ٠٫٣٩٠ — أكبر ١٢٪. الفرق ده هو اللي كان بيمنع المحراب من إن قمته تطلع فوق
        // الحلقة زي الموك أب: المساحة فوق الحلقة كانت ٦٦px، وبقت ~١١٠px.
        val dialR = outer * 0.735f
        val nodeR = dp(15f)

        drawMihrab(canvas, cx, cy, outer)
        drawInnerRing(canvas, cx, cy, dialR)
        canvas.drawCircle(cx, cy, dialR, thinRing)
        drawDots(canvas, cx, cy, dialR - dp(4f))
        drawCenterDisc(canvas, cx, cy, dialR * 0.555f)

        val n = nodes.size
        if (n == 0) return
        // ٢٧ ديسمبر ٢٠٢٦ — **الأسماء قبل الأيقونات، مش معاها.** كان الرسم في حلقة واحدة:
        // أيقونة العقدة i+1 بتترسم فوق اسم العقدة i، فاللقطة nav16 طلعت «المواسم» تحت
        // أيقونة التخرج و«مكتبات» تحت القلم و«التفسير» تحت أيقونته. حلقتين: كل الأيقونات،
        // وبعدها كل الأسماء — فمهما زحمت الدايرة، الاسم فوق الأيقونة اللي جنبه.
        val placed = ArrayList<FloatArray>(n)
        for (i in nodes.indices) {
            val a = Math.toRadians((rotationDeg + i * slotAngle - 90f).toDouble())
            val x = cx + (dialR * cos(a)).toFloat()
            val y = cy + (dialR * sin(a)).toFloat()
            // ١٢ اتجاه = أعلى الدايرة = زاوية ٠ بعد الدوران.
            val rel = normalize(rotationDeg + i * slotAngle)
            val top = min(rel, 360f - rel) / (slotAngle / 2f)      // ٠ = فوق بالظبط
            val focus = (1f - top).coerceIn(0f, 1f)
            placed.add(floatArrayOf(x, y, focus, sin(a).toFloat(), cos(a).toFloat()))
        }
        for (i in nodes.indices) {
            val q = placed[i]
            drawGlyph(canvas, q[0], q[1], nodeR, q[2], nodes[i].label)
        }
        // ٢٧ ديسمبر ٢٠٢٦ — **المسافة بين الاسم والأيقونة أكبر من نص عرض أطول اسم.**
        // «التفسير» كان راكب على أيقونة المبنى بـ٤٢٪، و«المواسم» على قبعة التخرج ٣٦٪،
        // و«الفقه» على الكتاب ٢٦٪. `rr + 3dp` مسافة ثابتة أصغر من نص عرض أي اسم.
        // المسافة بقت `rr + نصف عرض أطول اسم + ٢dp` — مقيسة من النص نفسه مش رقم مكتوب.
        labelPaint.textSize = width.toFloat() * 0.022f
        val maxHalf = if (nodes.isEmpty()) 0f else
            nodes.maxOf { labelPaint.measureText(it.label) } / 2f
        for (i in nodes.indices) {
            val q = placed[i]
            drawLabel(canvas, q[0], q[1], nodeR, q[2], nodes[i].label, i, q[3], q[4], maxHalf)
        }
    }

    /**
     * القرص الذهبي في القلب: «الصلاة القادمة» + اسمها + وقتها + الباقي عليها.
     * **ثابت** — مش بيلف مع الدواير، زي المرجع.
     */
    private fun drawCenterDisc(c: Canvas, cx: Float, cy: Float, r: Float) {
        // ٢٦ ديسمبر ٢٠٢٦ — **القرص كريمي (رُق) بإطار ذهب غامق، والنص كحلي** زي الموك أب.
        // كان دهب ممتلئ والنص غامق فوقه، فبقى تقيل وبيسحب العين. التدرّج من خطوات
        // مسجّلة بين CREAM وGOLD (مش ألوان جديدة).
        val creamHi = com.daftari.app.ui.design.Tokens.step(
            com.daftari.app.ui.design.Tokens.CREAM, android.graphics.Color.WHITE, 0.55f)
        val creamLo = com.daftari.app.ui.design.Tokens.step(
            com.daftari.app.ui.design.Tokens.CREAM, com.daftari.app.ui.design.Tokens.GOLD, 0.34f)
        discBody.shader = android.graphics.RadialGradient(
            cx, cy - r * 0.30f, r * 1.30f,
            intArrayOf(creamHi, com.daftari.app.ui.design.Tokens.CREAM, creamLo),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        discBody.setShadowLayer(dp(7f), 0f, dp(3f), 0x99000000.toInt())
        c.drawCircle(cx, cy, r, discBody)
        discBody.clearShadowLayer()
        discBody.shader = null
        discRim.strokeWidth = dp(4f)
        discRim.color = com.daftari.app.ui.design.Tokens.GOLD
        c.drawCircle(cx, cy, r - dp(2f), discRim)

        // النجمة الثمانية فوق العنوان — زخرفة هندسية، مش صورة.
        val starY = cy - r * 0.60f
        val starR = r * 0.10f
        val star = Path()
        for (k in 0 until 16) {
            val ang = Math.toRadians((k * 22.5) - 90.0)
            val rad = if (k % 2 == 0) starR else starR * 0.42f
            val sx = cx + (rad * cos(ang)).toFloat()
            val sy = starY + (rad * sin(ang)).toFloat()
            if (k == 0) star.moveTo(sx, sy) else star.lineTo(sx, sy)
        }
        star.close()
        discStar.color = com.daftari.app.ui.design.Tokens.GOLD
        c.drawPath(star, discStar)

        discCap.textSize = dp(10f)
        c.drawText("الصلاة القادمة", cx, cy - r * 0.40f, discCap)
        discName.textSize = dp(19f)
        val nm = centerName.ifBlank { "—" }
        c.drawText(nm, cx, cy + r * 0.06f, discName)
        discTime.textSize = dp(15f)
        c.drawText(centerTime.ifBlank { "--:--" }, cx, cy + r * 0.40f, discTime)
        discRemain.textSize = dp(11f)
        c.drawText(centerRemain.ifBlank { " " }, cx, cy + r * 0.68f, discRemain)
    }

    private fun normalize(d: Float): Float {
        var v = d % 360f
        if (v < 0) v += 360f
        return v
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **المحراب المدبّب** (المرجع home-v5): رأس مدبّب فوق الدايرة
     * والجنبين نازلين حواليها لتحت — **خطين، خارجي وداخلي**.
     * قبل كده كان قوسين تربيعيين بيرسموا نص دايرة رفيع، وده اللي Main سمّاه «خط نص دايرة».
     */
    private fun drawMihrab(c: Canvas, cx: Float, cy: Float, r: Float) {
        // ٢٧ ديسمبر ٢٠٢٦ — **الرأس كان بيتقص برّه الـView.** `cy - r - 30dp` بيطلع
        // سالب: صندوق الدايرة ارتفاعه ٠٫٩٠ من عرضه، فـcy ≈ ١٦٥dp وouter ≈ ١٧٣dp،
        // يعني الرأس على ‎-٣٨dp. النتيجة في لقطة nav19: خطين بيرتفعوا ويتقاطعوا فوق،
        // مش محراب. الرأس بيتثبّت جوّه الـView، والقوس بيتحسب من فوق لفوق.
        // ٢٧ ديسمبر ٢٠٢٦ — **شكل المحراب من الموك أب بالأرقام:** العرض `0.78r` (كان `1.02r`
        // فجنباه كانوا بيطلعوا برّه الـView)، والقمة أعلى ما الـView يسمح (`2dp` من حده
        // العلوي) — والـView نفسه كله فوق سطر التاريخ، فالشرط «ما توصلش سطر التاريخ»
        // محقّق بالبناء مش بالتقدير.
        // ٢٧ ديسمبر ٢٠٢٦ — **القوس من جدول الوالد المقاس من الموك أب**، مش تقدير:
        // `up` = الارتفاع فوق مركز الحلقة ÷ عرض الشاشة، `hw` = نصف العرض ÷ عرض الشاشة.
        //   up 0.4618 → hw 0.0026 (الرأس)   up 0.4197 → 0.0763
        //   up 0.3776 → 0.1671             up 0.3355 → 0.2355
        //   up 0.2724 → 0.3066             up 0.2303 → 0.3401
        //   up 0.1632 → 0.3750             up 0.1421 → 0.3822
        // الشكل: قرب الرأس العرض بيتحرك ببطء (٠٫٠٠٣→٠٫٠٧٦ على ٠٫٠٤ ارتفاع)، وبعدين
        // بيتسارع، وبعدين بيفلطح — توقيع قوسين بيلتقوا في نقطة. الخط المستقيم مستحيل
        // يطلع الشكل ده (الجولة nav34 قاست ٢٢px لكل ٢٠ صف = خط).
        // القوس بينزل لتحت الحلقة كمان: أقل نقطة عند up=٠٫١٤٢١ = ١٥٣px تحت المركز،
        // فهو بيأطّر الحلقة كلها مش «طاقية» فوقها.
        // ٣٠ ديسمبر ٢٠٢٦ — **القوس بيتقاس بعرض الشاشة، مش بعرض الـView.** جدول النقاط
        // (up/hw) اتقاس من الموك أب كنسبة **من عرض الشاشة**. الـView أضيق من الشاشة
        // (هوامش)، فالقوس كان بيطلع أقصر: القياس على لقطة home6 = up/W ٠٫٤١٦ بدل
        // ٠٫٤٦١٨ (أقصر ١٠٪). دلوقتي المرجع هو عرض الشاشة زي الجدول بالظبط.
        val w = width.toFloat()
        val wRef = resources.displayMetrics.widthPixels.toFloat().coerceAtLeast(w)
        val apexY = cy - 0.4618f * wRef
        val footY = cy + r * 0.34f
        // (dy من الرأس، نصف العرض) ÷ العرض
        val ARCH = floatArrayOf(
            0.0000f, 0.0026f,
            0.0421f, 0.0763f,
            0.0842f, 0.1671f,
            0.1263f, 0.2355f,
            0.1894f, 0.3066f,
            0.2315f, 0.3401f,
            0.2986f, 0.3750f,
            0.3197f, 0.3822f,
            // امتداد لتحت لحد قاعدة القوس — ورا دواير الأبواب فشكله هناك مش بيتشاف
            0.4000f, 0.4100f
        )
        val n = ARCH.size / 2

        /** نقطة على الجناح: [sign] = -1 شمال، +1 يمين. */
        fun pt(i: Int, sign: Float, scale: Float, dy: Float, dx: Float): FloatArray {
            val k = i.coerceIn(0, n - 1) * 2
            return floatArrayOf(
                cx + sign * (ARCH[k + 1] + dx) * wRef * scale,
                apexY + (ARCH[k] + dy) * wRef
            )
        }

        /**
         * الجناح كـ**منحنى Catmull-Rom محوَّل لـcubic** — بيمرّ بالنقط المقاسة كلها
         * (انحراف صفر عندها) وبيدوّر بينها، فمفيش «خطين مستقيمين».
         */
        fun flank(sign: Float, scale: Float, dy: Float, dx: Float): Path {
            val p = Path()
            val p0 = pt(0, sign, scale, dy, dx)
            p.moveTo(p0[0], p0[1])
            for (i in 0 until n - 1) {
                val pm = pt(i - 1, sign, scale, dy, dx)
                val a = pt(i, sign, scale, dy, dx)
                val b = pt(i + 1, sign, scale, dy, dx)
                val bp = pt(i + 2, sign, scale, dy, dx)
                val c1x = a[0] + (b[0] - pm[0]) / 6f
                val c1y = a[1] + (b[1] - pm[1]) / 6f
                val c2x = b[0] - (bp[0] - a[0]) / 6f
                val c2y = b[1] - (bp[1] - a[1]) / 6f
                p.cubicTo(c1x, c1y, c2x, c2y, b[0], b[1])
            }
            // نزول لتحت لحد footY بنفس اتجاه آخر جزء
            p.lineTo(p0[0] + sign * 0.004f * w, footY)
            return p
        }

        fun arch(scale: Float, dy: Float, paint: Paint) {
            val left = flank(-1f, scale, dy, 0f)
            val right = flank(1f, scale, dy, 0f)
            paint.shader = LinearGradient(
                0f, apexY, 0f, footY,
                0xFFF8F1E0.toInt(), 0x33C9A227, Shader.TileMode.CLAMP
            )
            c.drawPath(left, paint)
            c.drawPath(right, paint)
            paint.shader = null
        }
        arch(1f, 0f, arc)              // خارجي
        arcInner.strokeWidth = dp(1f)
        arcInner.color = 0x66C9A227
        arch(0.965f, 0.004f, arcInner) // داخلي: أضيق ٣٫٥٪ ونازل شوية

        // ٢٧ ديسمبر ٢٠٢٦ — **نجمة ثمانية عند الرأس** (زي الموك أب): الرأس كان نقطة عريانة.
        val starR = w * 0.016f
        val star = Path()
        for (k in 0 until 16) {
            val ang = Math.toRadians((k * 22.5) - 90.0)
            val rad = if (k % 2 == 0) starR else starR * 0.42f
            val sx = cx + (rad * cos(ang)).toFloat()
            val sy = apexY + (rad * sin(ang)).toFloat()
            if (k == 0) star.moveTo(sx, sy) else star.lineTo(sx, sy)
        }
        star.close()
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0xFFF8F1E0.toInt() }
        c.drawPath(star, starPaint)
    }

    /** الحلقة الداخلية: مسار رفيع بتقعد عليه الأسماء، فالمحيط يبقى حلقة مش حقل نص سايب. */
    private fun drawInnerRing(c: Canvas, cx: Float, cy: Float, r: Float) {
        innerRing.strokeWidth = dp(1f)
        innerRing.color = 0x22C9A227
        c.drawCircle(cx, cy, r - dp(20f), innerRing)
    }

    private fun drawDots(c: Canvas, cx: Float, cy: Float, r: Float) {
        val count = 96
        for (i in 0 until count) {
            val a = Math.toRadians((i * 360.0 / count) - 90.0)
            val x = cx + (r * cos(a)).toFloat()
            val y = cy + (r * sin(a)).toFloat()
            c.drawCircle(x, y, dp(1.2f), dotRing)
        }
    }

    private fun drawGlyph(c: Canvas, x: Float, y: Float, r: Float, focus: Float, label: String) {
        val rr = r * (1f + 0.28f * focus)
        // ٢٦ ديسمبر ٢٠٢٦ — **الدايرة بقت أيقونة حجرية** من `GoldGlyphDrawable` (تدرّج ذهبي،
        // حافة لامعة فوق، ظل داخلي تحت، رمز محفور). مفيش أيقونات خط رفيعة هنا.
        val g = glyphs.getOrPut(label) {
            GoldGlyphDrawable(context, glyphFor(label), glow = false)
        }
        g.setBounds((x - rr).toInt(), (y - rr).toInt(), (x + rr).toInt(), (y + rr).toInt())
        g.draw(c)
    }

    private fun drawLabel(c: Canvas, x: Float, y: Float, r: Float, focus: Float, label: String, index: Int, sinA: Float, cosA: Float, maxHalf: Float) {
        val rr = r * (1f + 0.28f * focus)

        // ٢٧ ديسمبر ٢٠٢٦ — **مقاس الاسم من عرض الشاشة، مش من رقم ثابت.**
        // الموك أب المعتمد: اسم الباب ≈ **٢٫٢٪ من عرض الشاشة** (≈١٧px على ٧٦٠). على ١١sp
        // (اللي كان هنا) الاسم كان أكبر من كده بالضعف تقريبًا، و٢١ اسم بالحجم ده على محيط
        // دايرة مستحيل ما يتركبوش — وده اللي طلّع «الحديث/الإعدادات/الفقه» فوق بعض في nav21.
        labelPaint.textSize = width.toFloat() * 0.022f * (1f + 0.10f * focus)
        labelPaint.textAlign = Paint.Align.CENTER
        // **محاذاة شعاعية:** منتصف الاسم على استقامة نصف قطر الباب، **برّه** دواير الأبواب.
        // ٢٧ ديسمبر ٢٠٢٦ — **المسافة الشعاعية ثابتة، والقصّ بيتعالج بزحزحة أفقية.**
        // كنت بقلّل `gap` عشان الكلمة تفضل جوّه، والنتيجة إن الاسمين اللي على القمة
        // («القرآن» و«الأصول») لزقوا في دواير الأبواب — لأن `gapMax` بتاعت العرض بترجّع
        // الاسم على الأيقونة. الصح: المسافة الشعاعية تفضل `rr + maxHalf + 2dp`، والنص
        // نفسه يتزحزح أفقيًا جوّه حدود الـView بدل ما نصف القطر يقل.
        val gap = rr + maxHalf + dp(2f)
        // ٢٧ ديسمبر ٢٠٢٦ — **الأسماء برّه الحلقة، شعاعيًا للخارج** زي الموك أب المعتمد
        // (كانت جوّاها ناحية المركز). السبب اللي خلّى الأسماء تتركب قبل كده كان مقاس الخط،
        // وده اتصلّح (٢٫٢٪ من العرض)، فبرّه بقى ممكن. عرض الـView كامل، فنصف قطر الاسم
        // = dialR + rr + maxHalf + 2dp ≈ ١٩٦dp من ٢٠٥dp المتاحة.
        val lxRaw = x + cosA * gap
        // ٣٠ ديسمبر ٢٠٢٦ — **اسم الباب المختار فوق قمة القوس، مش عليها** (زي الموك أب).
        // كان على القمة فبيغطيها. الرفع للعنصر النشط بس، والقصّ بيسمح بالخروج فوق
        // حدّ الـView (الصندوق الأب `clipChildren=false`)، فمش محتاجين نطوّل الصندوق
        // ونكسر «آخر كارت يبان كامل».
        val lift = if (focus > 0.5f) labelPaint.textSize + dp(12f) else 0f
        val lyRaw = y + sinA * gap - lift
        val fm = labelPaint.fontMetrics
        // **مفيش اسم مقطوع:** النص بيتزحزح جوّه حدود الـView بدل ما نصف القطر يقل
        val halfTxt = labelPaint.measureText(label) / 2f + dp(3f)
        val lx = lxRaw.coerceIn(halfTxt, (width.toFloat() - halfTxt).coerceAtLeast(halfTxt))
        val half = (fm.descent - fm.ascent) / 2f
        val ly = if (focus > 0.5f) lyRaw
        else lyRaw.coerceIn(dp(4f) + half, (height.toFloat() - dp(4f) - half).coerceAtLeast(dp(4f) + half))
        val baseline = ly - (fm.ascent + fm.descent) / 2f
        val tw = labelPaint.measureText(label)
        val padX = dp(4f); val pillH = labelPaint.textSize + dp(6f)
        if (focus > 0.5f) {
            // الباب النشط: شيب ذهبي مصمت ونص كحلي — هو الوحيد اللي ليه خلفية.
            val pr = RectF(lx - tw / 2f - padX, baseline + fm.ascent - dp(3f),
                lx + tw / 2f + padX, baseline + fm.descent + dp(3f))
            // ٢٧ ديسمبر ٢٠٢٦ — **البيل النشط كحلي #19253E بحد ذهبي رفيع والنص كريمي**
            // (الورقة §15/§16). كان ذهب مليان بنص كحلي.
            // ٢٧ ديسمبر ٢٠٢٦ — الورقة §17: **كل حالة مختارة = بيل مليان.**
            // (الورقة قالت أزرق #1F3B6F؛ قرار Main ٣٠ ديسمبر ألغاه: زمردي #0F3D2E.)
            // الذهبي ما بيتعبّاش أبدًا (حد رفيع · أيقونة · نص عنوان بس).
            // ٣٠ ديسمبر ٢٠٢٦ — **الزمردي مش الأزرق** (قرار Main بعد ما المستخدم عدّ الألوان):
            // البيل كان `#1F3B6F` — أزرق مش من ألوان التطبيق. الألوان المعتمدة أربعة بس:
            // كحلي #0A1224 · كريمي #FAF7F1 · ذهبي #C9A227 · زمردي #0F3D2E.
            // ٣١ ديسمبر ٢٠٢٦ — **ذهبي بقرار الوالد** (المراجعة: «الكبسولة خضراء واللوحة ذهبية»).
            // ده يعكس قرار ٣٠ ديسمبر (زمردي #0F3D2E) وقاعدة «الذهبي ما بيتعبّاش أبدًا».
            // نفّذت الأحدث لأنه صريح ومكرر؛ لو رجعت في القرار أرجع سطر واحد.
            pill.color = 0xFFC9A227.toInt()
            c.drawRoundRect(pr, pillH / 2f, pillH / 2f, pill)
            pillStroke.color = 0x66C9A227.toInt()
            c.drawRoundRect(pr, pillH / 2f, pillH / 2f, pillStroke)
            labelPaint.color = 0xFF0A1224.toInt()
        } else {
            labelPaint.color = 0xFFF8F1E0.toInt()
        }
        c.drawText(label, lx, baseline, labelPaint)
        labelPaint.textAlign = Paint.Align.LEFT
    }

    // ——— اللف بالصبع + snap ———

    private var lastX = 0f
    private var dragging = false

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = e.x; dragging = false
                scroller.forceFinished(true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.x - lastX
                if (abs(dx) > dp(2f)) dragging = true
                rotationDeg = normalize(rotationDeg + dx * 0.35f)
                lastX = e.x
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!dragging) {
                    pickAt(e.x, e.y)
                } else {
                    snapToNearest()
                }
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    /** بيقرّب الدوران على أقرب خانة — اللفة بتوقف على خانة مش حر. */
    private fun snapToNearest() {
        if (nodes.isEmpty()) return
        val target = Math.round(rotationDeg / slotAngle) * slotAngle
        val start = rotationDeg
        val delta = target - start
        if (abs(delta) < 0.01f) return
        scroller.startScroll(0, 0, 0, 0, 0)   // تصفير الحالة
        animate().cancel()
        val steps = 12
        for (i in 1..steps) {
            postDelayed({
                rotationDeg = normalize(start + delta * (i / steps.toFloat()))
                invalidate()
                if (i == steps) updateA11y()
            }, (i * 16L))
        }
    }

    /** الدوسة على دايرة = فتح بابها. */
    private fun pickAt(px: Float, py: Float) {
        if (nodes.isEmpty()) return
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = h / 2f
        val dialR = min(w, h) / 2f * 0.86f - dp(10f)
        val dx = px - cx; val dy = py - cy
        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
        if (abs(dist - dialR) > dp(34f)) return
        val ang = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
        val rel = normalize(ang - rotationDeg)
        val idx = Math.round(rel / slotAngle).toInt() % nodes.size
        onPick?.invoke(nodes[idx])
    }

    /** تحميل الأبواب من الشبكة — مرة واحدة عند التركيب. */
    fun loadDoors() {
        try {
            nodes = Placement.doors(context)
                .filter { it.id != "home" }
                .map { Node(it.id, SHORT[it.id] ?: it.label, it.target) }
        } catch (e: Throwable) {
            nodes = emptyList()
            com.daftari.app.CrashGuard.log(e)
        }
    }
}
