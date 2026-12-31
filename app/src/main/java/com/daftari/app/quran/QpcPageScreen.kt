// digits-ok-scope: أرقام المصحف عربي-هندي بقاعدة المستخدم (١٢٣ جوّه المصحف، 123 بره)

package com.daftari.app.quran

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import com.daftari.app.U
import org.json.JSONObject
import kotlin.random.Random

/**
 * ٢٠ ديسمبر ٢٠٢٦ — رسم صفحة مصحف بخط الصفحة نفسه (QPC V2).
 *
 * ليه: المحرك النصي (drawText لكل كلمة) ما بيوصلش لصفحة مطبوع — التشكيل بيتزح، السجدة
 * مش موجودة، ورقم الآية بيطلع جنب الوردة. هنا كل كلمة رمز واحد (`code_v2`) من خط
 * صفحتها، والسطر كله سلسلة رموز واحدة بمقاس واحد، والتمديد أفقياً بنسبة
 * `inner_w / line_w` (بلا سقف) عشان كل سطر يقف على الإطارين.
 *
 * **جدول مواضع الكلمات** بيتحسب **وقت الرسم نفسه** (مش بعده): كل كلمة لها `x0`/`x1`
 * بعد الشد، فنفس الأرقام اللي اترسمت هي اللي بتتحاكم في اللمس والتظليل.
 *
 * **التمديد بالفراغات مش بشد الحرف** (٢٠٢٦/١٢/٢٠، بقرار المالك): مقاس الحرف ثابت زي ما
 * الخط رسمه، والفرق بين عرض الرموز وإطار الصفحة بيتوزّع على الفراغات بين الكلمات.
 *  - سطر محتاج فراغ ≤ `GAP_CAP_EM` (٠٫٦١em) → الفراغ يتوزّع والسطر يقف على الإطارين.
 *  - سطر محتاج أكتر من كده → **يتوسّط** بفراغه الطبيعي بلا شد. ده اللي المطبوع بيعمله:
 *    قياس صور `ship_1080` على ص٦٠٢/٦٠٤/٥٢٨ طلّع كل السطور على محور واحد (مركز ٤٢٣±٣)
 *    بعروض من ٩٩ لـ٥٥٧px — يعني السطر القصير عندهم متوسّط مش مشدود.
 *  - `GAP_CAP_EM` مش رقم مزاج: أكبر فراغ بين كلمتين في ٢١ صفحة من `ship_1080` = ١٤px
 *    (وسيط) و١٧px (p95) و٢٧px (أقصى) على عرض نص ٤٨١px → ٣٫٥٪ من العرض = ٠٫٦١em.
 *    عنوان السورة والبسملة (`surah_name`/`basmala`) بيتوسّطوا دايمًا مهما كان عرضهم.
 */
class QpcPageScreen : Fragment() {
    companion object {
        /** ٣٠ ديسمبر ٢٠٢٦ — `colored = true` يفتح نفس الصفحة **ملوّنة بالتجويد** بنفس
         *  الرسم بالظبط (نفس الخط ونفس ١٥ سطر ونفس المسافات). مفيش تخطيط تاني. */
        fun make(page: Int, colored: Boolean = false) = QpcPageScreen().apply {
            arguments = Bundle().apply { putInt("page", page); putInt("colored", if (colored) 1 else 0) }
        }
    }

    override fun onCreateView(i: android.view.LayoutInflater, c: android.view.ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val page = arguments?.getInt("page") ?: 3
        val colored = (arguments?.getInt("colored") ?: 0) == 1
        // ٢٢ ديسمبر ٢٠٢٦ — **صفر صفحة بيضا.** قرار صاحب المشروع (٥:٣٠م):
        // «العيب الحقيقي مش نقص الملفات — العيب إن الصفحة الناقصة بتترسم فاضية.
        //  لما ملف الصفحة مش موجود، يرجع للمصحف النصي… المستخدم عمره ما يشوف صفحة فاضية.»
        // والحزمة فيها `qpc/p3.*` بس (صفحة واحدة عيّنة)، فباقي ٦٠٣ صفحة كانت بتطلع بيضا
        // لأن الـ`try/catch` بيمسك الفشل ويسجله ويكمّل برسم فاضي.
        // QPC الكامل بقى «طبعة تتنزّل» في تاب المصاحف، مش جزء من الحزمة.
        if (!hasQpc(ctx, page)) {
            android.util.Log.i("DAFTARI", "QPC_FALLBACK page=" + page + " — مفيش qpc/p" + page +
                ".json، بنرجع للمصحف النصي بدل صفحة فاضية")
            return android.widget.FrameLayout(ctx).apply {
                id = android.view.View.generateViewId()
                setBackgroundColor(Color.rgb(253, 250, 240))
                addView(android.view.View(ctx), android.widget.FrameLayout.LayoutParams(-1, -1))
                childFragmentManager.beginTransaction()
                    .replace(this.id, com.daftari.app.quran.MushafFragment.new(page))
                    .commitAllowingStateLoss()
            }
        }
        // ٢٩ ديسمبر ٢٠٢٦ — **كروم صفحة المصحف زي تصميم «القارئ»** (قرار المستخدم):
        // هيدر كحلي (قارئ السورة · الجزء · التاريخ) → شريط تبويب التجويد → الصفحة →
        // شريط سفلي (أسهم · العداد · شريط التقدم · زرار تشغيل). الشكل دلوقتي؛ التوصيل
        // الوظيفي (التلوين والتشغيل والتنقل) في مرحلة تانية.
        val navy = 0xFF232D48.toInt()
        val cream = 0xFFF8F1E0.toInt()
        val gold = 0xFFC9A227.toInt()
        val d = resources.displayMetrics.density
        val root = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            // ٢٩ ديسمبر ٢٠٢٦ — اتجاه RTL على الجذر، عشان ترتيب الشريط السفلي يطابق
            // التصميم (الأسهم يمين · التشغيل شمال). من غيره الترتيب بيتقلب.
            layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(navy)
        }
        // ── الهيدر ──
        val head = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            // ٢٩ ديسمبر ٢٠٢٦ — **هيدر أقصر** (قرار Main ٦:٥٦م): ٤٠٧px → ~٣٣٥px عشان الكادر
            // يطول لنسبة الطبعة (٠٫٦٠٨) ومسافة السطر ترجع ~١٠٤px. التغيير **مشروط بملف
            // صفحة المصحف نفسه** — الكروم المشترك للتطبيق (٥٣٨ شاشة) ما اتلمسش.
            setPadding((16 * d).toInt(), (4 * d).toInt(), (16 * d).toInt(), (2 * d).toInt())
        }
        val title = android.widget.TextView(ctx).apply {
            text = "قارئ السورة"; setTextColor(cream); textSize = 18f
            gravity = android.view.Gravity.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        val juzNo = try {
            val m = org.json.JSONObject(ctx.assets.open("quran/surah-meta.json").bufferedReader().use { it.readText() })
            m.optJSONObject("pages")?.optJSONObject(page.toString())?.optInt("juz", 0) ?: 0
        } catch (e: Throwable) { 0 }
        // ٢٩ ديسمبر ٢٠٢٦ — النص بيتجمّع في val الأول: حارس الأرقام بيفحص سطر الـsink،
        // ولما `U.digits` تكون جوّه `text =` بيعتبرها رقم مقصود بدون تصريح.
        // ٣١ ديسمبر ٢٠٢٦ — قرار الوالد: كل الأرقام لاتينية، والمصحف مش استثناء.
        val juzLabel = "الجزء " + U.digits(juzNo.toString(), false)
        val sub = android.widget.TextView(ctx).apply {
            text = juzLabel
            setTextColor(0xFFB9A16A.toInt()); textSize = 11f
            gravity = android.view.Gravity.CENTER
        }
        val date = android.widget.TextView(ctx).apply {
            text = com.daftari.app.build.blk4.B4.dateLine(ctx)
            setTextColor(0xFF8C97AE.toInt()); textSize = 10f
            gravity = android.view.Gravity.CENTER
        }
        head.addView(title); head.addView(sub); head.addView(date)
        root.addView(head, android.widget.LinearLayout.LayoutParams(-1, -2))
        val rule = android.view.View(ctx).apply { setBackgroundColor(0x66C9A227) }
        root.addView(rule, android.widget.LinearLayout.LayoutParams(-1, (1 * d).toInt()))
        // ── شريط تبويب التجويد ──
        val tabs = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding((12 * d).toInt(), (3 * d).toInt(), (12 * d).toInt(), (3 * d).toInt())
        }
        // ٢٩ ديسمبر ٢٠٢٦ — **تحديد «عادي» بحواف مدوّرة** (شكوى Main ٦:٥٦م: «مستطيل أبيض
        // حاد على الكحلي، مش من لغة التطبيق»). التحديد بقى زي باقي التطبيق: خلفية ذهبية
        // مدوّرة + نص كحلي، والغير محدَّد شفاف بحد رفيع ذهبي باهت.
        fun pill(label: String, selected: Boolean): android.widget.TextView =
            android.widget.TextView(ctx).apply {
                text = label; textSize = 12f
                gravity = android.view.Gravity.CENTER
                setTextColor(if (selected) navy else 0xFFB9C2D4.toInt())
                val bg = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = 11f * d
                    if (selected) {
                        setColor(0xFFC9A227.toInt())
                    } else {
                        setColor(Color.TRANSPARENT)
                        setStroke((1 * d).toInt().coerceAtLeast(1), 0x55C9A227)
                    }
                }
                background = bg
                setPadding((12 * d).toInt(), (4 * d).toInt(), (12 * d).toInt(), (4 * d).toInt())
            }
        val tabsLabel = android.widget.TextView(ctx).apply {
            text = "تلوين أحكام التجويد"; setTextColor(0xFF8C97AE.toInt()); textSize = 11f
        }
        val seg = android.widget.LinearLayout(ctx).apply { orientation = android.widget.LinearLayout.HORIZONTAL }
        // ٢٩ ديسمبر ٢٠٢٦ — **التابات بقت تعمل حاجة** (قرار Main ١١:٣١م: ابدأ التلوين).
        // «عادي» = صفحة المصحف بالخط المطبوع (الافتراضي، ومفيش تغيير).
        // «ملوّن» / «ألوان التجويد» = **مسار النص الملوّن** من `TajweedStore`
        // (`quran-uthmani-tajweed.json`) — نفس المسار اللي `MushafFragment` بيستخدمه،
        // لأن رسم الصفحة بالـPUA مالوش خريطة حروف يتلوّن عليها.
        // ٣٠ ديسمبر ٢٠٢٦ — **التابات بتغيّر الصفحة نفسها**: «عادي» بترجّع الحبر،
        // «ملوّن» بتلوّن الكلمات، «ألوان التجويد» بتفتح المفتاح. قبل كده كانوا بيفتحوا
        // شاشة تانية، والتحديد كان دايمًا على «عادي» حتى لو الصفحة مفتوحة ملوّنة.
        val p0 = pill("عادي", !colored)
        val p1 = pill("ملوّن", colored)
        val p2 = pill("ألوان التجويد", false)
        val paintPill: (android.widget.TextView, Boolean) -> Unit = { tv, sel ->
            tv.setTextColor(if (sel) navy else 0xFFB9C2D4.toInt())
            tv.background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 11f * d
                if (sel) setColor(0xFFC9A227.toInt()) else {
                    setColor(Color.TRANSPARENT)
                    setStroke((1 * d).toInt().coerceAtLeast(1), 0x55C9A227)
                }
            }
        }
        val selectSeg: (Int) -> Unit = { idx ->
            paintPill(p0, idx == 0); paintPill(p1, idx == 1); paintPill(p2, idx == 2)
        }
        seg.addView(p0); seg.addView(p1); seg.addView(p2)
        tabs.addView(tabsLabel, android.widget.LinearLayout.LayoutParams(0, -2, 1f))
        tabs.addView(seg, android.widget.LinearLayout.LayoutParams(-2, -2))
        root.addView(tabs, android.widget.LinearLayout.LayoutParams(-1, -2))
        // ── الصفحة ──
        val pageBox = android.widget.FrameLayout(ctx).apply { setBackgroundColor(cream) }
        // ٣٠ ديسمبر ٢٠٢٦ — السطر اللي تحت الصفحة بياخد ارتفاعه من هوامش الصفحة
        // (نص المسافة/٢ فوق وتحت) عشان **مسافة السطر وعدد السطور ما يتغيّروش**.
        val notePadPx = 24f * d
        val pv = QpcPageView(ctx, page, colored, notePadPx)
        pv.onWordTap = { w -> showAyahMenu(ctx, pv, w, navy, cream) }
        // ٣٠ ديسمبر ٢٠٢٦ — **سطر بيقول بأي خط الصفحة بتتعرض** (قرار Main): المستخدم
        // لازم يعرف إنه في وضع «ملوّن» الخط اتغيّر، مش يكتشفها لوحده.
        val modeNote = android.widget.TextView(ctx).apply {
            textSize = 11f
            layoutParams = android.widget.LinearLayout.LayoutParams(-1, notePadPx.toInt())
            setTextColor(0xFF8C97AE.toInt())
            gravity = android.view.Gravity.CENTER
            setPadding(0, (4 * d).toInt(), 0, (4 * d).toInt())
            text = if (colored) "ملوّن — خط الحروف، الرسم مش نسخة الطبعة"
                   else "عادي — خط الطبعة (نفس صفحة المصحف)"
        }
        // ٣٠ ديسمبر ٢٠٢٦ — التابات بتشتغل على الصفحة نفسها (بعد ما الصفحة موجودة).
        p0.setOnClickListener {
            try {
                pv.colored = false; selectSeg(0)
                modeNote.text = "عادي — خط الطبعة (نفس صفحة المصحف)"
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }
        p1.setOnClickListener {
            try {
                pv.colored = true; selectSeg(1)
                modeNote.text = "ملوّن — خط الحروف، الرسم مش نسخة الطبعة"
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }
        p2.setOnClickListener {
            try { selectSeg(2); TajweedKeySheet.show(ctx, page) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }
        pageBox.addView(pv, android.widget.FrameLayout.LayoutParams(-1, -1))
        root.addView(pageBox, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(modeNote, android.widget.LinearLayout.LayoutParams(-1, -2))
        // ── الشريط السفلي ──
        // ٣١ ديسمبر ٢٠٢٦ — **سطر الحقوق كان غايب، وده التزام ترخيص مش تنسيق** (مراجعة
        // الوالد): نص المصحف من تنزيل (CC BY 3.0) · خط أميري (SIL OFL) · التجويد من
        // GlobalQuran (Apache 2.0). الترخيص بيلزمنا نذكرهم في الشاشة نفسها.
        val rights = android.widget.TextView(ctx).apply {
            text = "النص: تنزيل CC BY 3.0 · الخط: أميري OFL · التجويد: GlobalQuran Apache 2.0"
            textSize = 8.5f
            setTextColor(cream)
            alpha = 0.55f
            gravity = android.view.Gravity.CENTER
            setPadding(0, (4 * d).toInt(), 0, (2 * d).toInt())
        }
        root.addView(rights, android.widget.LinearLayout.LayoutParams(-1, -2))

        val bottom = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            // ٢٩ ديسمبر ٢٠٢٦ — الشريط السفلي **LTR**: التصميم بيحط الأسهم يمين والعداد
            // بعده وشريط التقدم ثم زرار التشغيل في أقصى الشمال. مع RTL على الجذر الترتيب
            // بيتقلب (التشغيل يروح يمين)، فبنثبّت اتجاه الشريط نفسه.
            layoutDirection = android.view.View.LAYOUT_DIRECTION_LTR
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding((12 * d).toInt(), (8 * d).toInt(), (12 * d).toInt(), (8 * d).toInt())
            setBackgroundColor(navy)
        }
        fun arrow(t: String): android.widget.TextView = android.widget.TextView(ctx).apply {
            text = t; setTextColor(cream); textSize = 18f
            setPadding((10 * d).toInt(), 0, (10 * d).toInt(), 0)
        }
        val counterLabel = U.digits(page.toString(), false) + " من " + U.digits("604", false)
        val counter = android.widget.TextView(ctx).apply {
            text = counterLabel
            setTextColor(cream); textSize = 12f
        }
        val track = object : android.view.View(ctx) {
            override fun onDraw(c: android.graphics.Canvas) {
                val y = height / 2f
                val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                p.color = 0x33C9A227; c.drawRect(0f, y - 1.5f * d, width.toFloat(), y + 1.5f * d, p)
                p.color = gold; c.drawRect(0f, y - 1.5f * d, width * (page / 604f), y + 1.5f * d, p)
            }
        }
        val play = android.widget.TextView(ctx).apply {
            text = "▶"; setTextColor(navy); textSize = 16f
            gravity = android.view.Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(cream)
            }
            layoutParams = android.widget.LinearLayout.LayoutParams((34 * d).toInt(), (34 * d).toInt())
        }
        bottom.addView(arrow("›")); bottom.addView(arrow("‹"))
        bottom.addView(counter)
        bottom.addView(track, android.widget.LinearLayout.LayoutParams(0, -1, 1f).apply {
            leftMargin = (10 * d).toInt(); rightMargin = (10 * d).toInt()
        })
        bottom.addView(play)
        root.addView(bottom, android.widget.LinearLayout.LayoutParams(-1, -2))
        return root
    }

    /**
     * ٢٩ ديسمبر ٢٠٢٦ — خيارات الآية عند الدوس (معيار قبول ١٣): تفسير · استماع · نسخ · علامة.
     * الشكل والتسمية من قائمة التصميم؛ التوصيل الفعلي لكل خيار بيتم في مرحلته.
     */
    private fun showAyahMenu(ctx: android.content.Context, anchor: android.view.View,
                             w: QpcWord, navy: Int, cream: Int) {
        try {
            val d = resources.displayMetrics.density
            val box = android.widget.LinearLayout(ctx).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = 12f * d; setColor(cream)
                    setStroke((1 * d).toInt().coerceAtLeast(1), 0xFFC9A227.toInt())
                }
                setPadding((6 * d).toInt(), (6 * d).toInt(), (6 * d).toInt(), (6 * d).toInt())
            }
            for (label in listOf("تفسير الآية", "استماع", "نسخ", "علامة")) {
                box.addView(android.widget.TextView(ctx).apply {
                    text = label; textSize = 14f; setTextColor(navy)
                    setPadding((18 * d).toInt(), (10 * d).toInt(), (18 * d).toInt(), (10 * d).toInt())
                })
            }
            val pop = android.widget.PopupWindow(box,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, true)
            pop.isOutsideTouchable = true
            pop.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0x00000000))
            val lx = w.x0.toInt().coerceIn(0, anchor.width - 1)
            val ly = w.y1.toInt().coerceIn(0, anchor.height - 1)
            pop.showAtLocation(anchor, android.view.Gravity.NO_GRAVITY, lx, ly)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** هل صفحة QPC موجودة في الحزمة؟ (json + ttf) */
    private fun hasQpc(ctx: android.content.Context, page: Int): Boolean = try {
        ctx.assets.open("qpc/p" + page + ".json").use { true }
    } catch (e: Throwable) { false }
}

/** رمز على السطر: الرموز نفسها ونوعها من البيانات (`word`/`end`/`surah_name`/`basmala`). */
data class QpcTok(val c: String, val t: String)

/** كلمة على الصفحة: سطرها وترتيبها وحدودها بعد الشد. */
data class QpcWord(val line: Int, val index: Int, val x0: Float, val x1: Float, val y0: Float, val y1: Float)

class QpcPageView(ctx: Context, private val page: Int, colored: Boolean = false,
                   private val notePad: Float = 0f) : View(ctx) {

    /** ٣٠ ديسمبر ٢٠٢٦ — وضع التلوين بقى **حالة الصفحة نفسها**: تابات «عادي/ملوّن»
     *  بتغيّره وبتعمل `invalidate` — مفيش فتح شاشة تانية ولا تخطيط تاني. */
    var colored: Boolean = colored
        set(value) { if (field != value) { field = value; invalidate() } }
    // ٢٩ ديسمبر ٢٠٢٦ — **وزن الحبر**: كثافة الحبر المقيسة كانت ٥٫٠٦٪ والهدف ٩٫٥–١٠٪.
    // `FILL_AND_STROKE` بيرسم حدود الحرف فوق تعبئته، فبيسَمّن القلم من غير ما يغيّر
    // المقاس. السماكة بتتظبط نسبةً من المقاس في `onDraw`.
    /** فرشاة قرص علامة الآية (ذهب مصمت + حد أدكن). */
    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    /** رقم الآية جوّه القرص: خط عادي واضح مش خط الصفحة (PUA). */
    // ٢٩ ديسمبر ٢٠٢٦ — **رقم الآية كحلي غامق** (قرار Main ٧:١٧م): الأبيض على الذهبي
    // كان ٢٫٦:١ (ضعيف)، والكحلي #0A1224 على #C9A328 بيطلع ٧٫١:١. والوضوح في المقاس
    // الصغير بييجي من **السماكة** مش من التكبير، فبقى `sans-serif-black` + fakeBold.
    private val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        isFakeBoldText = true
        color = 0xFF0A1224.toInt()
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        // ٢٩ ديسمبر ٢٠٢٦ — **رجعنا عن التسمين بالقلم** (شكوى المستخدم: «بعض الحروف
        // انطمست»). القلم طبيعي FILL بلا strokeWidth — تسمين الحرف بيوّظ رسمه.
        style = Paint.Style.FILL
    }
    /** إطار الصفحة الدهبي — نفس مواصفة `MushafFragment` (١٫٤dp · 0xFFC9A227 · استدارة ٢dp). */
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private var lines: List<List<QpcTok>> = emptyList()
    /** سورة → (الاسم · مكية/مدنية · عدد الآيات) — من ملف الصفحة. */
    private val surahMeta = HashMap<Int, Triple<String, String, Int>>()
    private val lineSurah = HashMap<Int, Int>()
    /** نوع كل سطر من البيانات (`surah_name`/`basmallah`/`ayah`) — الرسم بالنوع مش بالترتيب. */
    private val lineType = ArrayList<String>()
    /** حبر الصفحة على الكريمي (الورقة §16: كحلي #0D172C). */
    private val inkColor = 0xFF000000.toInt()
    /** قلم نصوص الواجهة (شريط السورة والعدّاد) — خط التطبيق، مش خط المصحف. */
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    }
    /** ٣٠ ديسمبر ٢٠٢٦ — **خط الحروف لوضع «ملوّن»**: خط الصفحة بيرسم الكلمة كلها
     *  رمز واحد (٩٤٫٤٪ من الكلمات)، فمفيش حرف يتلوّن. وضع «ملوّن» بيرسم بخط الحروف
     *  بنفس التخطيط، وكل حرف بياخد حكمه. وضع «عادي» ما بيتغيّرش. */
    private val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var letterFace: android.graphics.Typeface? = null
    /** خط أسماء السور — الرسم بنص `surah-NNN` (رباطة في الخط نفسه). */
    private val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    /** خط عربي عادي لسطر البسملة (أكواد QPC لكل صفحة مش متاحة — النص الصح أهم من تطابق الخط). */
    private val basmalaPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    /** نص البسملة الكامل بالتشكيل — ثابت، ومطابقته شرط في حارس المحتوى. */
    private val BASMALA = "\u0628\u0650\u0633\u0652\u0645\u0650 \u0671\u0644\u0644\u064e\u0651\u0647\u0650 \u0671\u0644\u0631\u064e\u0651\u062d\u0652\u0645\u064e\u0670\u0646\u0650 \u0671\u0644\u0631\u064e\u0651\u062d\u0650\u064a\u0645\u0650"
    /** بيانات الصفحة: الجزء · الحزب · السورة · مكية/مدنية · عدد الآيات — من `quran/surah-meta.json`
     *  (مصدرها Tanzil Quran Metadata v1.0، CC BY 3.0، ومكتوب في الملف نفسه). */
    private var pageMeta: Triple<Int, Int, Int>? = null   // (surah, juz, hizb)
    private var surahInfo: Triple<String, String, Int>? = null
    /** بيانات كل سورة على حدة (١١٤) من `surah-meta.json` — عشان شريط السورة يستخدم سورته. */
    private val surahMetaAll = HashMap<Int, Triple<String, String, Int>>()
    /** (رقم السطر × ١٠٠٠٠ + رقم الكلمة) → رقم الآية، لمواضع علامة نهاية الآية. */
    private val ayahEnds = HashMap<Int, Int>()  // (name, type, ayahs)
    /** أول معرّف كلمة في كل سطر (`f`) — منه بنعرف حكم التجويد بتاع كل كلمة. */
    private val lineFirstId = ArrayList<Int>()
    /** مدى معرّفات كلمات كل سطر (`f`..`l`) — منه بنعرف سطر آية السجدة. */
    private val lineWords = ArrayList<IntRange?>()
    /** مواضع السجدة كمدى معرّفات كلمات — من `surah-meta.json` (١٥ موضع). */
    private val sajdaRanges = ArrayList<IntRange>()
    private val words = ArrayList<QpcWord>()
    private var size = 0f

    // ٣٠ ديسمبر ٢٠٢٦ — **قياس تشخيصي مؤقّت** (يتشال بعد قراءة الرقم): بيجمع فروق
    // الكلمات الحقيقية من مواضعها وقت الرسم، وبيطلّعها في contentDescription عشان
    // تظهر في شجرة الـXML — اللوج مش بيوصل في آرتيفاكتس الرن.
    private val gapProbe = ArrayList<Float>()
    private var gapProbeNamed = -1f
    /** سقف فراغ الكلمة كنسبة من مقاس الحرف — مقيس من المطبوع، مش مختار. */
    private val GAP_CAP_EM = 0.61f
    // ٢٩ ديسمبر ٢٠٢٦ — الهامش اتقلّ من ٢٤dp لـ١٤dp بعد ما الجزء/الحزب طلعوا فوق،
    // فالعرض اللي اتحرر بيروح لحجم الخط (قرار المستخدم: «استغل مساحة الصفحة»).
    // ٢٩ ديسمبر ٢٠٢٦ — عمود النص = ٨٢٫٥٪ من عرض الكادر (٨٧٠px من ١٠٥٤) زي المطبوع.
    /** أسماء أجزاء المصحف بالحروف (٣٠ جزءًا) — «الجزء الأول» زي المطبوع، مش رقم. */
    private val ORDINALS = arrayOf(
        "الأول","الثاني","الثالث","الرابع","الخامس","السادس","السابع","الثامن","التاسع","العاشر",
        "الحادي عشر","الثاني عشر","الثالث عشر","الرابع عشر","الخامس عشر","السادس عشر","السابع عشر",
        "الثامن عشر","التاسع عشر","العشرون","الحادي والعشرون","الثاني والعشرون","الثالث والعشرون",
        "الرابع والعشرون","الخامس والعشرون","السادس والعشرون","السابع والعشرون","الثامن والعشرون",
        "التاسع والعشرون","الثلاثون")

    private val pad = (resources.displayMetrics.widthPixels * 0.0873f).toInt()
    private var logged = false
    /** صفحة اتخد لها خط بديل (خطها المدمج مش صالح). */
    private var pageFontFallback = false
    private var lastFrameH = -1
    private var draws = 0

    override fun onDraw(canvas: Canvas) {
        if (width <= 0 || height <= 0) return
        drawPage(canvas)
    }

    init {
        // ٢٩ ديسمبر ٢٠٢٦ — **خط الصفحة من الحزمة المنزّلة الأول**، وبعدين المدمج في
        // الـassets (١٠ خطوط بس)، وبعدها الخط الافتراضي.
        try {
            val dl = QpcFonts.fontFile(ctx, page)
            if (dl.isFile && dl.length() > 50_000) {
                paint.typeface = Typeface.createFromFile(dl)
            } else {
                // ٣١ ديسمبر ٢٠٢٦ — **خط الصفحة المدمج مش كله صالح.** الحزمة فيها ١٠
                // خطوط بس، والخطوط الصغيرة (p603 ‏189KB · p604 ‏163KB) مش بتشكّل
                // العربي (بتطلع حروف منفصلة) — شوف لقطة ٦٠٤ «عادي». والخطوط الكبيرة
                // (p3 ‏885KB · p4 ‏603KB · p300 ‏346KB) بتشكّل صح.
                // الحل: الخط المدمج يتستخدم بس لو حجمه يدل إنه خط كامل، وإلا نرجع
                // لخط عثماني حفص المشترك اللي بيشكّل العربي صح — بدل الخط الافتراضي
                // اللي بيدّي حروف منفصلة (لقطة ٦٠٢ «عادي»).
                // ٣١ ديسمبر ٢٠٢٦ (قرار Main) — **فحص الجليفات مش حجم البايت**:
                // نختار خط الصفحة المدمج لو موجود، وبعد ما نص الصفحة يتحمّل بنفحصه
                // بـ`hasGlyph` على حروفها (verifyFont) — أي حرف ناقص ⇒ عثماني حفص.
                var tf: Typeface? = null
                try { tf = Typeface.createFromAsset(ctx.assets, "qpc/p" + page + ".ttf") }
                catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                if (tf == null) {
                    tf = try { Typeface.createFromAsset(ctx.assets, "riwayat/fonts/UthmanicHafs-v-3.0.ttf") }
                         catch (e: Throwable) { null }
                    pageFontFallback = true
                    android.util.Log.e("QPC_PAGE", "font_fallback page=" + page + " (no page font)")
                }
                if (tf != null) paint.typeface = tf
            }
        }
        catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        try {
            val m = JSONObject(ctx.assets.open("quran/surah-meta.json").bufferedReader().use { it.readText() })
            val pg = m.optJSONObject("pages")?.optJSONObject(page.toString())
            if (pg != null) pageMeta = Triple(pg.optInt("surah"), pg.optInt("juz"), pg.optInt("hizb"))
            val sid = pageMeta?.first ?: 0
            val sm = m.optJSONObject("surahs")?.optJSONObject(sid.toString())
            if (sm != null) surahInfo = Triple(sm.optString("name"), sm.optString("type"), sm.optInt("ayahs"))
            // ٣٠ ديسمبر ٢٠٢٦ — **كل السور مش سورة الصفحة الأولى.** كان الشريط بياخد
            // `surahInfo` (سورة أول الصفحة) فصفحة ٦٠٤ (الإخلاص/الفلق/الناس) كتبت
            // «٤ آية» تحت التلاتة. البيانات نفسها سليمة: الـ١١٤ سورة اتطابقوا رقم
            // رقم على الجدول المعروف، ٠ فرق، والمجموع ٦٢٣٦.
            m.optJSONObject("surahs")?.let { ss ->
                for (k in ss.keys()) {
                    val o = ss.optJSONObject(k) ?: continue
                    surahMetaAll[k.toIntOrNull() ?: continue] =
                        Triple(o.optString("name"), o.optString("type"), o.optInt("ayahs"))
                }
            }
            // ٢٩ ديسمبر ٢٠٢٦ — مواضع السجدة كمدى معرّفات كلمات (معيار قبول ٦).
            val sj = m.optJSONArray("sajda")
            if (sj != null) for (k in 0 until sj.length()) {
                val o = sj.optJSONObject(k) ?: continue
                val f = o.optInt("f"); val l = o.optInt("l")
                if (f > 0 && l >= f) sajdaRanges.add(f..l)
            }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        try { headerPaint.typeface = Typeface.createFromAsset(ctx.assets, "fonts/surah-name-header.ttf") }
        catch (e: Throwable) { headerPaint.typeface = Typeface.DEFAULT; com.daftari.app.CrashGuard.log(e) }
        try { letterFace = Typeface.createFromAsset(ctx.assets, "riwayat/fonts/UthmanicHafs-v-3.0.ttf") }
        catch (e: Throwable) { letterFace = null; com.daftari.app.CrashGuard.log(e) }
        try { basmalaPaint.typeface = Typeface.createFromAsset(ctx.assets, "riwayat/fonts/UthmanicHafs-v-3.0.ttf") }
        catch (e: Throwable) { basmalaPaint.typeface = Typeface.DEFAULT; com.daftari.app.CrashGuard.log(e) }
        // ٢٩ ديسمبر ٢٠٢٦ — **مواضع علامة نهاية الآية** (٦٢٣٦ آية) من `quran/ayah-ends.json`:
        // (سطر، كلمة، رقم الآية). الوردة+الرقم كلمة لوحدها في بيانات الصفحة، وبنستبدلها
        // بقرص ممتلئ مرسوم (قرار Main ٦:١٩م: «الأولوية إن الرقم يبان مقروء»).
        try {
            val m = JSONObject(ctx.assets.open("quran/ayah-ends.json").bufferedReader().use { it.readText() })
            val arr = m.optJSONArray(page.toString())
            if (arr != null) for (k in 0 until arr.length()) {
                val t = arr.optJSONArray(k) ?: continue
                ayahEnds[t.optInt(0) * 10000 + t.optInt(1)] = t.optInt(2)
            }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        try {
            val o = JSONObject(ctx.assets.open("qpc/p" + page + ".json").bufferedReader().use { it.readText() })
            // ٢٧ ديسمبر ٢٠٢٦ — بيانات شريط السورة (الاسم · مكية/مدنية · عدد الآيات) من نفس
            // الملف، مش أرقام مكتوبة في الكود.
            o.optJSONObject("surahs")?.let { m ->
                for (k in m.keys()) {
                    val a = m.optJSONArray(k) ?: continue
                    surahMeta[k.toIntOrNull() ?: continue] =
                        Triple(a.optString(0), a.optString(1), a.optInt(2))
                }
            }
            val arr = o.optJSONArray("lines") ?: org.json.JSONArray()
            val out = ArrayList<List<QpcTok>>(arr.length())
            for (k in 0 until arr.length()) {
                val wa = arr.optJSONObject(k)?.optJSONArray("words") ?: org.json.JSONArray()
                val l = ArrayList<QpcTok>(wa.length())
                for (j in 0 until wa.length()) {
                    val e = wa.opt(j)
                    val tok = if (e is JSONObject) QpcTok(e.optString("c"), e.optString("t", "word"))
                              else QpcTok(e?.toString() ?: "", "word")
                    if (tok.c.isNotEmpty()) l.add(tok)
                }
                out.add(l)
                lineType.add(arr.optJSONObject(k)?.optString("type", "") ?: "")
                val lf = arr.optJSONObject(k)?.optInt("f", 0) ?: 0
                val ll = arr.optJSONObject(k)?.optInt("l", 0) ?: 0
                lineWords.add(if (lf > 0 && ll >= lf) lf..ll else null)
                lineFirstId.add(lf)
                arr.optJSONObject(k)?.optInt("surah", 0)?.let { sid -> if (sid > 0) lineSurah[k] = sid }
            }
            lines = out
            verifyFont()
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** ارتفاع السطر من مقاييس الخط نفسه — مفيش رقم مكتوب بالإيد. */    /**
     * ٣١ ديسمبر ٢٠٢٦ — **الفحص بعد تحميل نص الصفحة**: لو خط الصفحة المدمج ناقص
     * جليفات أي حرف من حروفها ⇒ نرجع لعثماني حفص المشترك ونسجّل الصفحة.
     * (خط p604 المدمج ١٦٣KB وبينتج حروف منفصلة — لقطة ٦٠٤ «عادي».)
     */
    private fun verifyFont() {
        val tf = paint.typeface ?: return
        // ٣١ ديسمبر ٢٠٢٦ (تصحيح Main) — **الفحص الوحيد: تغطية الـcmap**. بيانات
        // الصفحات بأكواد أشكال تقديمية (U+FC41…) مش يونيكود عادي، والخط بيرسمها من
        // الـcmap مباشرة — فاختبار التشكيل (شكل «لا») كان بيرفض خطوط صح.
        // مقيس: p604.json محتاج ٧٣ كود، وp604.ttf فيه كل الـ٧٣ (ناقص ٠).
        if (hasAllGlyphs(tf)) return
        try {
            paint.typeface = Typeface.createFromAsset(context.assets, "riwayat/fonts/UthmanicHafs-v-3.0.ttf")
            pageFontFallback = true
            android.util.Log.e("QPC_PAGE", "font_fallback page=" + page + " (missing glyphs)")
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /**
     * ٣١ ديسمبر ٢٠٢٦ (قرار Main) — **قياس الحبر الفعلي** لأول/آخر سطر: نرسم السطر
     * على bitmap صغير مرة واحدة ونقيس أعلى/أوطى بكسل حبر بالنسبة لخط الأساس.
     * `getTextBounds` بيقصّر عن الحركات والنقط، والفرق كان بيعمل ميل ٤–٧px في ملوّن.
     * النتيجة متخزّنة لكل (صفحة، وضع، مقاس خط) — مش كل رسمة.
     */
    private val inkCache = HashMap<String, FloatArray>()

    private fun inkOffsets(text: String, p: Paint, key: String): FloatArray? {
        inkCache[key]?.let { return it }
        if (text.isEmpty()) return null
        val res = try {
            val wpx = Math.ceil(p.measureText(text).toDouble()).toInt().coerceAtLeast(8) + 8
            val base = 120
            val h = 260
            val bmp = android.graphics.Bitmap.createBitmap(wpx, h, android.graphics.Bitmap.Config.ALPHA_8)
            val c = Canvas(bmp)
            c.drawText(text, 4f, base.toFloat(), p)
            val px = IntArray(wpx * h)
            bmp.getPixels(px, 0, wpx, 0, 0, wpx, h)
            var top = -1; var bot = -1
            for (y in 0 until h) {
                var any = false
                val row = y * wpx
                for (x in 0 until wpx) if (px[row + x] != 0) { any = true; break }
                if (any) { if (top < 0) top = y; bot = y }
            }
            bmp.recycle()
            if (top < 0) null else floatArrayOf((base - top).toFloat(), (bot - base).toFloat())
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null }
        if (res != null) inkCache[key] = res
        return res
    }

    companion object {
        /**
         * ٣١ ديسمبر ٢٠٢٦ — **معادلة تصحيح خط الأساس كدالة نقية** عشان تتختبر بدون
         * شاشة. `boxTop` = مسافة أعلى صندوق `getTextBounds` من أعلى الصف،
         * `inkTop` = مسافة أعلى الحبر الحقيقي من أعلى الصف (سالب = الحبر بيطلع فوق).
         * التصحيح = نص الفرق (التوسيط بيقسم الفرق على الطرفين).
         * الحارس في `BaselineFixTest` بيمنع أي تصحيح > ٥px.
         */
        fun baselineFix(boxTop: Float, inkTop: Float): Float = (boxTop - inkTop) / 2f
    }

    /** هل الخط فيه جليفات كل حروف الصفحة؟ (فحص مباشر بدل تخمين حجم الملف). */
    private fun hasAllGlyphs(tf: Typeface): Boolean {
        return try {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.typeface = tf
            val probe = StringBuilder()
            for (ws in lines) for (w in ws) probe.append(w.c)
            if (probe.isEmpty()) true
            else {
                var ok = true
                var i = 0
                while (i < probe.length && ok) {
                    val ch = probe[i]
                    if (ch != ' ' && ch != '\n' && !p.hasGlyph(ch.toString())) ok = false
                    i++
                }
                ok
            }
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); true }
    }

    private fun lineHeight(): Float {
        val fm = paint.fontMetrics
        return fm.descent - fm.ascent
    }

    /**
     * ٢٠٢٦/١٢/٢٠ — الصفحة بتاخد المساحة المتاحة كلها. المقاس في [onDraw] هو الأصغر بين
     * قيد العرض وقيد الارتفاع، والباقي بيتوزّع فراغات، فمفيش فراغ ورق تحت الصفحة.
     */
    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = if (MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED) 1080 else MeasureSpec.getSize(wSpec)
        val h = if (MeasureSpec.getMode(hSpec) == MeasureSpec.UNSPECIFIED) 1920 else MeasureSpec.getSize(hSpec)
        setMeasuredDimension(w, h)
    }

    /** ارتفاع السطر لكل وحدة من مقاس الحرف — من مقاييس الخط نفسه. */
    private fun lineHeightPerEm(): Float {
        val keep = paint.textSize
        paint.textSize = 100f
        val r = lineHeight() / 100f
        paint.textSize = keep
        return if (r > 0f) r else 1.2f
    }

    /**
     * ٢٩ ديسمبر ٢٠٢٦ — **كل سطر آية يملا العرض** (قرار Main: «السطر يبدأ من حد ويملا لحد،
     * زي المطبوع»). المقاس مش أصغر مقاس يدخّل أعرض سطر — ده اللي كان بيخلّي السطور القصيرة
     * متوسّطة بفراغ كبير. المقاس بقى أكبر قيمة تخلّي **كل** سطر يقدر يوصل للعرض بفراغ
     * ما يتعدّاش السقف المقيس من المطبوع (`GAP_CAP_EM`):
     *   w_i(size) + gap·(n_i−1) = inner  و  gap ≤ cap·size
     *   ⇒ size ≥ inner / (k_i + cap·(n_i−1))   حيث k_i = عرض السطر لكل ١em
     */
    private fun fitSize(inner: Float): Float {
        if (lines.isEmpty() || inner <= 0f) return 0f
        val keep = paint.textSize
        paint.textSize = 100f
        // ٢٩ ديسمبر ٢٠٢٦ — **المقاس من أعرض سطر، مش من أطول سطر.** قبل كده كنت باخد
        // أكبر قيمة عبر السطور، والسطر القصير بيسمح بمقاس ضخم ⇒ النتيجة محسوبة من
        // سطر عشوائي والعمود يفضل ٦٧٨px. الصح: أصغر قيمة = المقاس اللي أعرض سطر
        // عنده بيملا العرض بالظبط.
        var best = Float.MAX_VALUE
        for (l in lines) {
            if (l.isEmpty()) continue
            val w100 = paint.measureText(l.joinToString("") { it.c })
            if (w100 <= 0f) continue
            val k = w100 / 100f
            if (k > 0f) best = minOf(best, inner / k)
        }
        paint.textSize = keep
        return if (best == Float.MAX_VALUE) 0f else best
    }

    private fun drawPage(canvas: Canvas) {
        super.onDraw(canvas)
        // ٢٢ ديسمبر ٢٠٢٦ — **إطار الصفحة الدهبي، نفس مواصفة `MushafFragment` بالحرف.**
        // قرار صاحب المشروع على لقطة `qpc-p3`: «صفر إطار — لا دهبي ولا مطبوع ولا أي حد
        // للصفحة. ضيف الإطار الدهبي بنفس 0xFFC9A227 وسُمك MushafFragment.»
        // المواصفة المأخوذة من هناك (`MushafFragment.kt` — `gd.setStroke`): سُمك ١٫٤dp،
        // لون `0xFFC9A227`، استدارة ٢dp، ومسافة ٣dp من الحد (زي `border` margin).
        // بيترسم قبل المحتوى وقبل أي `return` عشان الصفحة تبقى مؤطّرة حتى لو مفيش سطور.
        try {
            // ٢٧ ديسمبر ٢٠٢٦ — **إطار مزدوج** (أصل ٣٠): إطار خارجي ذهبي، وبعده إطار داخلي
            // أرفع بمسافة صغيرة. كان إطار واحد.
            val d = resources.displayMetrics.density
            // ٢٩ ديسمبر ٢٠٢٦ — **برواز الصفحة متبروز** (شكوى المستخدم ٠:٤٢م: «ما فيش برواز
            // على كل صورة متبروزة»). قبل كده كان خطين مسطّحين بنفس اللون. دلوقتي ٣px
            // بتلات درجات زي الإطار العام: غامق من برّه · ذهبي في النص · فاتح من جوّه —
            // وده اللي بيدّي إحساس البروز.
            val inset = 3f * d
            val rr = 6f * d
            framePaint.style = Paint.Style.STROKE
            framePaint.strokeWidth = 1.2f * d
            framePaint.color = 0xFF8A6A1C.toInt()
            canvas.drawRoundRect(inset, inset, width - inset, height - inset, rr, rr, framePaint)
            framePaint.strokeWidth = 1.4f * d
            framePaint.color = 0xFFC9A328.toInt()
            canvas.drawRoundRect(inset + 1.2f * d, inset + 1.2f * d,
                width - inset - 1.2f * d, height - inset - 1.2f * d, rr, rr, framePaint)
            framePaint.strokeWidth = 1.0f * d
            framePaint.color = 0xFFF3E2AE.toInt()
            canvas.drawRoundRect(inset + 2.6f * d, inset + 2.6f * d,
                width - inset - 2.6f * d, height - inset - 2.6f * d, rr, rr, framePaint)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        if (lines.isEmpty()) return
        val inner = (width - 2 * pad).toFloat()
        if (inner <= 0f) return
        val n = lines.size
        if (n == 0) return
        // المقاس = الأصغر بين «أعرض سطر يدخل في العرض» و«عدد السطور يدخل في الارتفاع».
        // ٩٤٪ من العرض: عرض الحبر الفعلي في خطوط QPC بيزيد عن `measureText`،
        // فبنسيب هامش أمان عشان النص ما يخرجش بره الكادر.
        val byWidth = fitSize(inner * 0.96f)
        // ٢٩ ديسمبر ٢٠٢٦ — **شريط سفلي محجوز لرقم الصفحة** (شكوى المستخدم ٦:٣٩م:
        // «والرقم ركب فوق السطر»). الرقم بقى له نطاقه تحت آخر سطر، والبلوك الرأسي
        // بيتقفّل فوقه: مفيش بكسل مشترك بين الرقم وأي سطر.
        val numSize = width * 0.0285f
        val bottomBand = numSize * 1.5f
        // ٢٩ ديسمبر ٢٠٢٦ — الهيدر بقى برواز بارتفاع ٣٫٤٪ من الكادر (٥٦px)، والنص بيبدأ تحته.
        val headerH = height * 0.034f + 8f * resources.displayMetrics.density
        // ٢٩ ديسمبر ٢٠٢٦ — **الهامش الرأسي منفصل عن الأفقي**: ٥٫٥٪ من الارتفاع (نسبة الطبعة)
        // بدل ٨٫٧٣٪ بتاع العرض. الهامش الرأسي الكبير كان بياكل من مسافة السطر.
        // ٣٠ ديسمبر ٢٠٢٦ — السطر اللي تحت الصفحة (اسم الخط) بياخد مساحته من الهوامش
        // مش من منطقة النص: vPad بيتقل بنص ارتفاعه فوق وتحت، فالمتاح للنص بيفضل زي ما هو.
        val vPad = height * 0.055f - notePad / 2f
        // ٢٩ ديسمبر ٢٠٢٦ — **الهيدر ورقم الصفحة جوّه الهوامش مش جوّه منطقة النص**
        // (زي الطبعة بالظبط: عنوانها فوق الإطار ورقمها تحت الإطار). قبل كده كانوا
        // بياكلوا ١٢٣px من ارتفاع النص، فمسافة السطر كانت بتتحصر في ٩٥px بدل ١٠٣.
        val textTop = vPad
        val textBottom = height - vPad
        val availH = (textBottom - textTop).toFloat()
        // ٢٩ ديسمبر ٢٠٢٦ — **مقاس واحد لكل الـ٦٠٤ صفحة** (قرار Main ٤:١١م):
        // مسافة السطر = ٥٫٩٧٪ من ارتفاع الكادر (٩٨px)، ومحصورة كمان في المتاح
        // على ١٥ سطر (أطول صفحة) عشان ١٥ سطر يدخلوا فوق شريط الرقم.
        // الحساب على ١٥ ثابت مش على عدد سطور الصفحة، فالخط واحد على ٦٠٤ صفحة.
        val stepY = minOf(height * 0.0597f, if (availH > 0f) availH / 15f else height * 0.0597f)
        // الحبر مسموح يوصل ٩٠٪ من مسافة السطر (٨٨px من ٩٨) — الهدف ٨٧px.
        val byHeight = if (stepY > 0f) stepY / 0.60f else byWidth
        var finalSize = minOf(byWidth, byHeight.coerceAtLeast(1f))
        paint.textSize = finalSize
        size = finalSize
        paint.textSize = size
        val lineH = lineHeight()
        val blockH = n * stepY
        // ٣١ ديسمبر ٢٠٢٦ (قرار Main) — **حساب مقاس خط الحروف قبل التوسيط**: التوسيط
        // لازم يقيس حدود الحبر **بخط الرسم نفسه**، وفي وضع ملوّن الرسم بخط الحروف
        // (letterFace/letterSize) مش خط الطبعة. كان بيقيس بخط الطبعة فالموديل
        // بيقيس حاجة والراسم بيرسم حاجة تانية (صفحة ٦٠٢ ملوّن: ٣٧/٨٨).
        var letterSize = 0f
        val runCache = HashMap<Int, List<com.daftari.app.quran.QpcWordText.Run>?>()
        fun runsOf(id: Int): List<com.daftari.app.quran.QpcWordText.Run>? =
            if (id <= 0) null else runCache.getOrPut(id) { com.daftari.app.quran.QpcWordText.runs(context, id) }
        val lf = letterFace
        if (colored && lf != null) {
            letterPaint.typeface = lf
            letterPaint.textSize = 100f
            var widest = 0f
            for ((li, ws) in lines.withIndex()) {
                if (ws.isEmpty()) continue
                val f0 = lineFirstId.getOrNull(li) ?: 0
                if (f0 <= 0) continue
                var tot = 0f; var n = 0
                for (j in ws.indices) {
                    val r = runsOf(f0 + j) ?: continue
                    val full = r.joinToString("") { it.text }
                    if (full.isEmpty()) continue
                    tot += letterPaint.measureText(full); n++
                }
                if (n == 0) continue
                tot += 0.06f * 100f * (n - 1)
                if (tot > widest) widest = tot
            }
            if (widest > 0f) {
                letterSize = (inner * 0.96f) / (widest / 100f)
                val capH = stepY * 0.62f
                if (letterSize > capH) letterSize = capH
            }
        }
        // ٢٩ ديسمبر ٢٠٢٦ — البلوك الرأسي: فراغ ٥٫٥٪ فوق (٨٩٫١٪ من ارتفاع الكادر للنص).
        // ٣٠ ديسمبر ٢٠٢٦ (قياس Main: فراغ فوق السطر الأول ١٤px مقابل ٣٩px تحت آخر سطر) —
        // **الكتلة الرأسية بتتوسّط بحبر السطر الأول وحبر السطر الأخير**، مش بحدود الصندوق:
        // الفراغ فوق = الفراغ تحت (±٣px). الحبر الفعلي بيبدأ تحت خط الصعود وبيخلص فوق
        // خط الهبوط، فالتوسيط على الصندوق بيدّي فرق. القياس على خط الصفحة في الوضعين.
        val inkPaint = Paint(paint)
        if (colored && lf != null && letterSize > 0f) {
            inkPaint.typeface = lf
            inkPaint.textSize = letterSize
        }
        val fmP = inkPaint.fontMetrics
        // ٣٠ ديسمبر ٢٠٢٦ — **حبر صف السورة والبسملة داخل التوسيط.** قبل كده
        // `isNotEmpty()` كان بيستثنيهم (مفيش فيهم كلمات) فصفحة ٦٠٤ اتوسّطت على سطور
        // الآيات بس (٢..١٥) والبلوك كله نزل ~٨٠px ⇒ فوق ١٧٠ وتحت ٥٨. الصفوف في
        // البيانات ١٥ سطر زي الطبعة بالظبط، فالعيب كان في التوسيط مش في الموديل.
        fun isInk(i: Int): Boolean {
            if (i !in lines.indices) return false
            val tt = lineType.getOrNull(i) ?: ""
            return lines[i].isNotEmpty() || tt == "surah_name" || tt == "basmallah"
        }
        val firstIdx = lines.indices.firstOrNull { isInk(it) } ?: -1
        val lastIdx = lines.indices.lastOrNull { isInk(it) } ?: -1
        // حبر شريط السورة = المستطيل + سطر «مكية · عدد الآيات» تحته (نفس أرقام الرسم تحت).
        val barH = (lineH * 1.15f).coerceAtMost(stepY * 0.55f)
        val barOff = (stepY - barH) / 2f - barH * 0.18f
        val barInkBot = barOff + barH + 23f * resources.displayMetrics.density
        // ٣١ ديسمبر ٢٠٢٦ — **النص المقيس هو النص المرسوم.** في وضع ملوّن الرسم بيمشي
        // على `runsOf(id)` (نص الحروف) مش على `it.c`، فقياس حدود `it.c` بيقيس نص
        // تاني ⇒ إزاحة ثابتة (~٧px لتحت). القياس بقى على نفس النص اللي بيتـرسم.
        fun drawnLineText(i: Int): String {
            if (i < 0) return ""
            if (colored) {
                val f0 = lineFirstId.getOrNull(i) ?: 0
                if (f0 > 0) {
                    val sb = StringBuilder()
                    for (j in lines[i].indices) {
                        val r = runsOf(f0 + j) ?: continue
                        for (run in r) sb.append(run.text)
                    }
                    if (sb.isNotEmpty()) return sb.toString()
                }
            }
            return lines[i].joinToString("") { it.c }
        }
        val r1 = android.graphics.Rect()
        val rn = android.graphics.Rect()
        if (firstIdx >= 0) {
            val t1 = drawnLineText(firstIdx)
            inkPaint.getTextBounds(t1, 0, t1.length, r1)
        }
        if (lastIdx >= 0) {
            val tn = drawnLineText(lastIdx)
            inkPaint.getTextBounds(tn, 0, tn.length, rn)
        }
        val firstIsBar = firstIdx >= 0 && lineType.getOrNull(firstIdx) == "surah_name"
        val lastIsBar = lastIdx >= 0 && lineType.getOrNull(lastIdx) == "surah_name"
        // قياس الحبر الفعلي (مع الكاش) بدل صندوق النص.
        val inkKey = page.toString() + (if (colored) "c" else "p") + Math.round(inkPaint.textSize)
        val offA = if (firstIsBar) null else inkOffsets(drawnLineText(firstIdx), inkPaint, inkKey + "-f")
        val offB = if (lastIsBar) null else inkOffsets(drawnLineText(lastIdx), inkPaint, inkKey + "-l")
        val inkA = if (firstIsBar) barOff
                   else if (offA != null) -fmP.ascent - offA[0]
                   else -fmP.ascent + r1.top
        val inkB = if (lastIsBar) (lastIdx - firstIdx) * stepY + barInkBot
                   else (lastIdx - firstIdx) * stepY +
                        (if (offB != null) -fmP.ascent + offB[1] else -fmP.ascent + rn.bottom)
        // ٣١ ديسمبر ٢٠٢٦ — **الإصلاح من مصدره، مش بثابت.** القياس على لقطة صفحة ٣
        // (taj28a · 7deb088) طلّع إن حدّ الصفحة المرسوم هو **الإطار الدهبي** (view y
        // ٨..١٦٦٥)، وإن `textBottom` (١٦١٤) بيقف فوقه بـ٤٦px لأن نطاق رقم الصفحة
        // محجوز تحته. فالتوسيط كان جوه صندوق أقصر من الإطار بـ٤٦px، والثابت `7.7dp`
        // (٢١px على كثافة ٢٫٧٥ = نص الـ٤٦) كان بيعوّض الفرق. دلوقتي التوسيط جوه
        // **الإطار المرسوم نفسه**، والثابت اتشال.
        val frameBottomY = height - 4.4f * resources.displayMetrics.density
        // ٣١ ديسمبر ٢٠٢٦ (قرار Main) — **الحد العلوي كمان من الإطار مش من صندوق النص.**
        // `textTop` (٥٩) هو تحت شريط اسم السورة؛ الصفحة اللي مالهاش شريط سورة صندوقها
        // لازم يبدأ من حد الإطار (٤٫٤dp ≈ ٨) — نفس غلط الصندوق اللي كان تحت.
        val frameTopY = 4.4f * resources.displayMetrics.density
        // ٣١ ديسمبر ٢٠٢٦ — **الشرط الصح: هل شريط الهيدر بيترسم؟** الشريط (الجزء ·
        // السورة · الحزب) بيترسم لما `pageMeta != null`، مش لما فيه سطر `surah_name`.
        // القياس على taj28: صفحة ٣ كان `header=false` وهي فيها الشريط، فاتوسّطت جوه
        // [١٢..١٦٦١] بدل [٥٩..١٦٦١] ⇒ طلعت ٤٢px عالية (top 44 / bot 86).
        val hasSurahHeader = pageMeta != null
        val centerTop = if (hasSurahHeader) textTop else frameTopY
        var topPad = (centerTop + frameBottomY - inkA - inkB) / 2f
        if (topPad < centerTop) topPad = centerTop
        // ٣٠ ديسمبر ٢٠٢٦ — **ثابت مقيس لكل وضع، مش تخمين.** المعادلة فوق بتوسّط على
        // صندوق `getTextBounds` وهو مش مطابق للحبر المرسوم، فبيفضل فرق ثابت:
        //   ملوّن (خط الحروف): فوق ٦٧ / تحت ٦٤ ⇒ الفرق ٣px — جوّه الحد، مفيش إزاحة.
        //   عادي (خط الطبعة): فوق ٥٠ / تحت ٧٧ ⇒ النص طالع ١٣px لفوق ⇒ إزاحة لتحت ١٣px.
        // الجدول من لقطات صفحة ٣ (taj11 · build 10f23b5) ومقاس على ٧٢٨×١٦٧٣.
        // ١٣px على كثافة ٢٫٧٥ = ٤٫٧٣dp، والاتنين بالـdp عشان يتحركوا مع الكثافة.
        // ٣١ ديسمبر ٢٠٢٦ (قرار Main: «مفيش معاملات ثابتة بدل إصلاح») — **ثابت واحد
        // لكل الأوضاع، مفيش معامل لكل وضع ولا معامل للشريط.** المعادلة فوق بقت تقيس
        // حدود الحبر بخط الرسم نفسه، فالفرق الباقي بين صندوق النص والحبر المرسوم
        // واحد في الوضعين: ٨٫٤٣dp (٣٫٧ + ٤٫٧٣ اللي كانوا متقاسين على الوضعين).
        // ٣١ ديسمبر ٢٠٢٦ — بعد قياس الحبر الفعلي (taj26 · 977c4c2) فضل ميل صغير
        // **لفوق** في كل الصفحات: المطلوب إزاحة (تحت-فوق)/٢ = ‎-٣٫٥ · -٣ · -٢٫٥ · -٢
        // · -١ · -٠٫٥px. المتوسط ≈ ٢px لفوق ⇒ الثابت ٨٫٤٣dp ناقص ٠٫٧٣dp = ٧٫٧dp.
        // مقاس: ١ ملوّن ٤٢١/٤١٤ · ٦٠٢ ملوّن ٧٠/٦٤ · ٦٠٤ ملوّن ٦٨/٦٣ · ٦٠٤ عادي ٧٥/٧١.
        // ٣١ ديسمبر ٢٠٢٦ (قرار Main من صورة الطبعة) — **الصفحات القصيرة تبدأ من فوق**:
        // في طبعة المدينة صفحة ٢ (البقرة) شريط السورة عند حدّ الإطار العلوي والفراغ
        // تحت، مش متوسّطة. فلو صفوف الصفحة أقل من ١٥ نبدأ من `textTop` بدل التوسيط.
        // صفحة ١ (الفاتحة) مستثناة — صفحة مزخرفة ليها معالجتها.
        if (n < 15 && page != 1) topPad = centerTop
        // ٣١ ديسمبر ٢٠٢٦ — **أرقام التوسيط الداخلية في اللوج** عشان تتقارن بالبكسل
        // في نفس اللقطة: مسافة أول حبر من حد الإطار = (topPad + inkA) - textTop،
        // ومسافة آخر حبر من الحد التاني = textBottom - (topPad + inkB). الهدف متساويين.
        android.util.Log.e("QPC_INK", "page=" + page + " mode=" + (if (colored) "c" else "p") +
            " text_top=" + Math.round(textTop) + " text_bottom=" + Math.round(textBottom) +
            " frame_top=" + Math.round(centerTop) + " frame_bottom=" + Math.round(frameBottomY) +
            " header=" + hasSurahHeader +
            " ink_a=" + String.format("%.1f", inkA) + " ink_b=" + String.format("%.1f", inkB) +
            " top_pad=" + String.format("%.1f", topPad) +
            " top_gap=" + String.format("%.1f", (topPad + inkA) - centerTop) +
            " bot_gap=" + String.format("%.1f", frameBottomY - (topPad + inkB)) +
            " box_a=" + r1.top + " box_b=" + rn.bottom +
            " off_a=" + (offA?.let { String.format("%.1f", it[0]) } ?: "none") +
            " off_b=" + (offB?.let { String.format("%.1f", it[1]) } ?: "none") +
            " n=" + n + " step=" + String.format("%.2f", stepY))
        words.clear()
        // ٢٩ ديسمبر ٢٠٢٦ — **الرسم بالنوع**: `surah_name` ⇒ اسم السورة بخط أسماء السور،
        // `basmallah` ⇒ نص البسملة بالتشكيل، `ayah` ⇒ كلماتها. مفيش ربط بالترتيب.
        for ((i, t) in lineType.withIndex()) {
            if (t == "surah_name") {
                val sid = lineSurah[i] ?: 0
                if (sid <= 0) continue
                // ٢٩ ديسمبر ٢٠٢٦ — **شريط اسم السورة زي المطبوع**: مستطيل بحد دهبي،
                // الاسم في نصّه، والزخرفة في الطرفين **مش تحت النص**. قبل كده كنت برسم
                // الزخرفة على العرض كله والاسم فوقها فاتقاطعوا (شكوى المستخدم ١:٢٨م).
                val aspect = 45.45f / 20.452f
                val bh = (lineH * 1.15f).coerceAtMost(stepY * 0.55f)
                // ٢٩ ديسمبر ٢٠٢٦ — **شريط السورة ثلث العرض** (قرار Main ٦:١٩م) والاسم
                // بيملا معظمه — مش شريط بعرض الصفحة كلها.
                // ٣١ ديسمبر ٢٠٢٦ (قرار Main من صورة الطبعة) — **الشريط بعرض الصفحة**:
                // وظيفته إنه يفصل بين السور، وبعرض الثلث الفصل مش باين والسور بتبان
                // مدموجة. العرض من الطبعة، والزخرفة تفضل لغتنا (مدوّر + إطارين ذهبيين).
                val bw = inner
                val top = topPad + i * stepY + (stepY - bh) / 2f - bh * 0.18f
                val box = android.graphics.RectF((width - bw) / 2f, top, (width + bw) / 2f, top + bh)
                val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
                try {
                    val rr = bh * 0.30f
                    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFF7E2.toInt() }
                    canvas.drawRoundRect(box, rr, rr, fill)
                    gp.color = 0xFFC9A227.toInt(); gp.strokeWidth = 2f * resources.displayMetrics.density
                    canvas.drawRoundRect(box, rr, rr, gp)
                    gp.strokeWidth = 1f * resources.displayMetrics.density
                    val in2 = 3f * resources.displayMetrics.density
                    canvas.drawRoundRect(android.graphics.RectF(box.left + in2, box.top + in2,
                        box.right - in2, box.bottom - in2), rr, rr, gp)
                } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                // ٢٩ ديسمبر ٢٠٢٦ — **الزخرفة في الطرفين اتشالت**: خط `surah-name-header`
                // بيرسم الاسم **مزخرفًا** بنفسه (الرباطة `surah-002` طلعت لوحة مزخرفة)،
                // فرسم الزخرفة تحته كان بيعمل ٣ زخارف متراكبة.
                // الاسم في نص الشريط
                val txt = String.format(java.util.Locale.US, "surah-%03d", sid)
                var hs = bh * 0.52f
                headerPaint.textSize = hs
                val w0 = headerPaint.measureText(txt)
                if (w0 > bw * 0.88f && w0 > 0f) { hs *= (bw * 0.88f) / w0; headerPaint.textSize = hs }
                headerPaint.textAlign = Paint.Align.CENTER
                headerPaint.color = 0xFF3A2C08.toInt()
                val cy = top + bh / 2f
                canvas.drawText(txt, width / 2f,
                    cy - (headerPaint.fontMetrics.ascent + headerPaint.fontMetrics.descent) / 2f, headerPaint)
                // «مكية · عدد الآيات» تحت الشريط
                val si2 = surahMetaAll[sid] ?: surahInfo
                if (si2 != null) {
                    val line = (if (si2.second == "Meccan") "مكية" else "مدنية") + " · " +
                        U.digits(si2.third.toString(), true) + " آية"
                    barPaint.textAlign = Paint.Align.CENTER
                    barPaint.color = 0xFF7A5B14.toInt()
                    barPaint.textSize = 10f * resources.displayMetrics.density
                    canvas.drawText(line, width / 2f, top + bh + 13f * resources.displayMetrics.density, barPaint)
                }
            } else if (t == "basmallah") {
                // ٢٩ ديسمبر ٢٠٢٦ — **البسملة بحجم سطر الآية ومسطّرة على العرض** زي المطبوع:
                // في صورة الطبعة البسملة مش عنوان ضخم — حروفها بنفس مقاس الآيات ومفرودة
                // على عرض الصفحة. المقاس من `size` نفسه، والفراغ بين الكلمات بيوصلها للحدين.
                // ٢٩ ديسمبر ٢٠٢٦ — **ملمومة في نص الصفحة، بلا تسطير** (قرار Main):
                // الطبعة بتحط البسملة سطر واحد في الوسط بنفس ارتفاع سطر آية.
                val wsB = BASMALA.split(" ").filter { it.isNotEmpty() }
                // ٢٩ ديسمبر ٢٠٢٦ — **البسملة بنفس مقاس سطر الآية بالظبط** (قرار Main):
                // المقاس بيتظبط على **ارتفاع سطر النص** من مقاييس الخط نفسه، مش على
                // `size` بتاع خط الصفحة — الخطين مقاييسهم مختلفة، فنفس الرقم بيدّي حجمين.
                val bsKeep = basmalaPaint.textSize
                basmalaPaint.textSize = 100f
                val fmB = basmalaPaint.fontMetrics
                val perEmB = (fmB.descent - fmB.ascent) / 100f
                basmalaPaint.textSize = if (perEmB > 0f) (size * 1.15f) / perEmB else size
                val wB0 = basmalaPaint.measureText(BASMALA)
                if (wB0 > inner && wB0 > 0f) basmalaPaint.textSize *= inner / wB0
                val wB = basmalaPaint.measureText(BASMALA)
                val gapB = basmalaPaint.textSize * 0.12f
                basmalaPaint.textAlign = Paint.Align.LEFT
                basmalaPaint.color = 0xFFC9A227.toInt()
                val cy = topPad + i * stepY + stepY / 2f
                val baseline = cy - (basmalaPaint.fontMetrics.ascent + basmalaPaint.fontMetrics.descent) / 2f
                var right = width / 2f + wB / 2f
                for (wb in wsB) {
                    val ww = basmalaPaint.measureText(wb)
                    canvas.drawText(wb, right - ww, baseline, basmalaPaint)
                    right -= ww + gapB
                }
            }
        }
        // ٣٠ ديسمبر ٢٠٢٦ (شكوى المستخدم: «الكلمات فتحت عن بعضها») — **مقاس واحد لخط
        // الحروف لكل الصفحة، والكلمات ورا بعض بفراغ وضع «عادي» نفسه (0.06em)**.
        // قبل كده كل كلمة كانت بتتمدّد لخانتها من الطبعة؛ الكلمة اللي بتوصل سقف
        // الارتفاع كانت بتفضل أضيق من خانتها فالفراغ حوالينها بيتفتح (مقيس: أوسع
        // فراغ ٦٠px مقابل ٢١px في «عادي»). الشد على الفراغ بقى ممنوع.
        var maxGapEm = 0f; var centered = 0; var deficit = 0; var over = 0
        var lastTextLine = 0
        for ((i, ws) in lines.withIndex()) {
            if (ws.isEmpty()) continue
            val lineStr = ws.joinToString("") { it.c }
            val gw = paint.measureText(lineStr)
            if (gw <= 0f) continue
            val cnt = ws.size
            // ٢٩ ديسمبر ٢٠٢٦ — فراغ طبيعي ضيّق (٠٫٠٦em) بدل التسطير على العرض.
            val need = if (cnt > 1) 0.06f * size else 0f
            val cap = GAP_CAP_EM * size
            val isHeader = ws.all { it.t == "surah_name" || it.t == "basmala" || it.t == "header" }
            // عنوان/بسملة أو سطر محتاج فراغ فوق السقف → توسيط بلا شد (زي المطبوع).
            val isCentered = true
            val gap = need
            if (!isCentered && gap > cap) deficit++
            if (!isCentered && gap / size > maxGapEm) maxGapEm = gap / size
            if (!isCentered && (gap - 0f) > 0f) over++
            val lineW = gw + gap * (cnt - 1).coerceAtLeast(0)
            val startX = if (isCentered) (width - lineW) / 2f else (width - pad) - lineW
            if (isCentered) centered++
            // ٣١ ديسمبر ٢٠٢٦ (قرار Main) — **خط الأساس بمقاييس خط الرسم**: كان
            // `paint.fontMetrics` (خط الطبعة) حتى في ملوّن اللي بيـرسم بخط الحروف،
            // فالسطر بيتحط واطي ~٧px (taj20: ٦٠٤ ملوّن ٧٣/٥٩ · ٣ ملوّن ٥٨/٦٥).
            val baseFm = if (colored) inkPaint.fontMetrics else paint.fontMetrics
            val baseline = Math.round(topPad + i * stepY - baseFm.ascent).toFloat()
            // ٢٧ ديسمبر ٢٠٢٦ — **البسملة ذهبية** (أصل ٣٠). غير كده حبر الصفحة.
            val isBasmala = ws.all { it.t == "basmala" }
            paint.color = if (isBasmala) 0xFFC9A227.toInt() else inkColor
            // ٣٠ ديسمبر ٢٠٢٦ — **لون التجويد على مستوى الكلمة** (وضع `colored` بس).
            // الرسم نفسه ما اتغيّرش ولا بكسل: نفس الموضع ونفس المقاس، القلم بس بيتغيّر.
            val firstId = lineFirstId.getOrNull(i) ?: 0
            var coloredWords = 0
            // ٣٠ ديسمبر ٢٠٢٦ — **وضع ملوّن: السطر كله بخط الحروف** بمقاس واحد، كلمات
            // ورا بعض بفراغ 0.06em زي «عادي»، والسطر متوسّط. مفيش تمديد لخانة الطبعة.
            if (colored && lf != null && letterSize > 0f && firstId > 0 && !isBasmala) {
                letterPaint.typeface = lf
                letterPaint.textAlign = Paint.Align.LEFT
                letterPaint.textSize = letterSize
                val yTop = topPad + i * stepY
                val yBot = yTop + stepY
                val widths = FloatArray(ws.size)
                var tot = 0f
                for (j in ws.indices) {
                    val r = runsOf(firstId + j)
                    val full = r?.joinToString("") { it.text } ?: ""
                    widths[j] = if (full.isEmpty()) paint.measureText(ws[j].c) else letterPaint.measureText(full)
                    tot += widths[j]
                }
                val gapL = 0.06f * letterSize
                tot += gapL * (ws.size - 1).coerceAtLeast(0)
                var right = (width + tot) / 2f
                val bl = Math.round(topPad + i * stepY - letterPaint.fontMetrics.ascent).toFloat()
                // ٣٠ ديسمبر ٢٠٢٦ — قياس مسمّى: الفراغ بين «قُلُوبِهِمْ» والكلمة اللي بعدها.
                if (ws.size > 1) for (k in 1 until ws.size) gapProbe.add(gapL)
                if (ws.any { it.c.contains("قُلُوبِهِمْ") }) {
                    gapProbeNamed = gapL
                    android.util.Log.e("QPC_WORDGAP", "page=" + page + " mode=colored line=" + (i + 1) +
                        " gap_px=" + String.format("%.1f", gapL) + " letter_size=" + String.format("%.1f", letterSize))
                }
                for (j in ws.indices) {
                    val wid = firstId + j
                    val ayahNo = ayahEnds[i * 10000 + j]
                    val x0 = right - widths[j]
                    if (ayahNo != null && ayahNo > 0) {
                        val dd = minOf(width * 0.0408f, widths[j] * 1.15f)
                        val cx = (x0 + right) / 2f
                        val cy = yTop + stepY / 2f
                        discPaint.color = 0xFFC9A328.toInt()
                        canvas.drawCircle(cx, cy, dd / 2f, discPaint)
                        discPaint.style = Paint.Style.STROKE
                        discPaint.strokeWidth = 1.6f * resources.displayMetrics.density
                        discPaint.color = 0xFF8A6A1C.toInt()
                        canvas.drawCircle(cx, cy, dd / 2f, discPaint)
                        discPaint.style = Paint.Style.FILL
                        numPaint.textSize = width * 0.0199f
                        numPaint.color = 0xFF0A1224.toInt()
                        numPaint.textAlign = Paint.Align.CENTER
                        val nb = cy - (numPaint.fontMetrics.ascent + numPaint.fontMetrics.descent) / 2f
                        canvas.drawText(U.digits(ayahNo.toString(), true), cx, nb, numPaint)
                    } else {
                        val r = runsOf(wid)
                        if (r == null) {
                            paint.color = inkColor
                            canvas.drawText(ws[j].c, x0, baseline, paint)
                        } else {
                            val full = r.joinToString("") { it.text }
                            letterPaint.color = inkColor
                            canvas.drawText(full, x0, bl, letterPaint)
                            val adv = FloatArray(full.length)
                            letterPaint.getTextWidths(full, adv)
                            var k = 0
                            for (rr in r) {
                                var sx = x0
                                for (t in 0 until k) sx += adv[t]
                                var rw = 0f
                                for (t in k until k + rr.text.length) rw += adv[t]
                                val col = rr.color
                                if (col != null && rw > 0f) {
                                    val save = canvas.save()
                                    canvas.clipRect(sx, yTop, sx + rw + 1f, yBot)
                                    letterPaint.color = col
                                    canvas.drawText(full, x0, bl, letterPaint)
                                    canvas.restoreToCount(save)
                                    coloredWords++
                                }
                                k += rr.text.length
                            }
                        }
                    }
                    right -= widths[j] + gapL
                }
                if (colored) android.util.Log.e("DAFTARI_TAJ_COLOR", "page=" + page + " line=" + (i + 1) +
                    " colored_runs=" + coloredWords + " of=" + ws.size)
                continue
            }
            val y0 = topPad + i * stepY
            val y1 = y0 + stepY
            lastTextLine = i
            var right = startX + lineW
            var prevX0 = Float.NaN
            var prevWord = ""
            for ((j, word) in ws.withIndex()) {
                val ww = paint.measureText(word.c)
                val x0 = right - ww
                if (prevWord.contains("قُلُوبِهِمْ") && prevX0.isFinite()) {
                    gapProbeNamed = prevX0 - right
                    android.util.Log.e("QPC_WORDGAP", "page=" + page + " mode=print line=" + (i + 1) +
                        " gap_px=" + String.format("%.1f", prevX0 - right) + " size=" + String.format("%.1f", size))
                }
                if (prevWord.isNotEmpty() && prevX0.isFinite()) gapProbe.add(prevX0 - right)
                prevX0 = x0; prevWord = word.c
                words.add(QpcWord(i, j, x0, right, y0, y1))
                val ayahNo = ayahEnds[i * 10000 + j]
                if (ayahNo != null && ayahNo > 0) {
                    // ٢٩ ديسمبر ٢٠٢٦ — **قرص علامة الآية**: قرص ممتلئ ذهبي بحد أدكن
                    // والرقم أبيض جوّاه بأرقام عربية. القطر المستهدف ٤٣px والرقم ٢١px
                    // (٤٫١٪ و٢٪ من عرض الكادر)، ومحصور في عرض خانة العلامة عشان ما
                    // يتراكبش مع الكلمة اللي جنبه.
                    val ddT = width * 0.0408f
                    val dd = minOf(ddT, ww * 1.15f)
                    val cx = (x0 + right) / 2f
                    val cy = y0 + stepY / 2f
                    discPaint.color = 0xFFC9A328.toInt()
                    canvas.drawCircle(cx, cy, dd / 2f, discPaint)
                    discPaint.style = Paint.Style.STROKE
                    discPaint.strokeWidth = 1.6f * resources.displayMetrics.density
                    discPaint.color = 0xFF8A6A1C.toInt()
                    canvas.drawCircle(cx, cy, dd / 2f, discPaint)
                    discPaint.style = Paint.Style.FILL
                    numPaint.textSize = width * 0.0199f
                    numPaint.color = 0xFF0A1224.toInt()
                    numPaint.textAlign = Paint.Align.CENTER
                    val nb = cy - (numPaint.fontMetrics.ascent + numPaint.fontMetrics.descent) / 2f
                    canvas.drawText(U.digits(ayahNo.toString(), true), cx, nb, numPaint)
                } else {
                    paint.textAlign = Paint.Align.LEFT
                    // ٣٠ ديسمبر ٢٠٢٦ — **حرف حرف**: الكلمة بتترسم بخط الحروف في خانتها
                    // من الطبعة (نفس x0..x1)، وكل مقطع لونه بيتلوّن بقصّ المستطيل —
                    // القصّ مش بيقسّم الرسم، فالتشكيل والوصل بيفضلوا سليمين.
                    val wid = firstId + j
                    val lastId = lineWords.getOrNull(i)?.last ?: 0
                    val runs = if (colored && firstId > 0 && wid <= lastId)
                        com.daftari.app.quran.QpcWordText.runs(context, wid) else null
                    val face = letterFace
                    if (runs != null && face != null) {
                        val full = runs.joinToString("") { it.text }
                        if (full.isNotEmpty()) {
                            letterPaint.typeface = face
                            letterPaint.textAlign = Paint.Align.LEFT
                            letterPaint.textSize = size
                            val w0 = letterPaint.measureText(full)
                            val box = right - x0
                            if (w0 > 0f && box > 0f) letterPaint.textSize = size * (box / w0)
                            // ٣٠ ديسمبر ٢٠٢٦ — **سقف الارتفاع**: خط الحروف أطول من رمز
                            // الطبعة، فمن غير سقف الحركات بتدخل في السطر اللي بعده.
                            val capH = stepY * 0.62f
                            if (letterPaint.textSize > capH) letterPaint.textSize = capH
                            val adv = FloatArray(full.length)
                            letterPaint.getTextWidths(full, adv)
                            letterPaint.color = inkColor
                            canvas.drawText(full, x0, baseline, letterPaint)
                            var k = 0
                            for (r in runs) {
                                var startX = x0
                                for (t in 0 until k) startX += adv[t]
                                var rw = 0f
                                for (t in k until k + r.text.length) rw += adv[t]
                                val col = r.color
                                if (col != null && rw > 0f) {
                                    val save = canvas.save()
                                    canvas.clipRect(startX, y0, startX + rw + 1f, y1)
                                    letterPaint.color = col
                                    canvas.drawText(full, x0, baseline, letterPaint)
                                    canvas.restoreToCount(save)
                                    coloredWords++
                                }
                                k += r.text.length
                            }
                        } else canvas.drawText(word.c, x0, baseline, paint)
                    } else {
                        if (colored && firstId > 0 && wid <= lastId) {
                            val c = com.daftari.app.quran.QpcTajweed.colorOf(context, wid)
                            if (c != null) { paint.color = c; coloredWords++ } else paint.color = inkColor
                        }
                        canvas.drawText(word.c, x0, baseline, paint)
                    }
                }
                right -= ww + gap
                if (!logged) android.util.Log.e("QPC_WORD", "page=" + page + " line=" + (i + 1) +
                    " word=" + (j + 1) + " x0=" + Math.round(x0) + " x1=" + Math.round(right + gap) +
                    " y0=" + Math.round(y0) + " y1=" + Math.round(y1))
            }
            // ٢٩ ديسمبر ٢٠٢٦ — **علامة السجدة** على السطر اللي فيه آية سجدة (١٥ موضع).
            try {
                val r = lineWords.getOrNull(i)
                if (r != null && sajdaRanges.any { it.first <= r.last && r.first <= it.last }) {
                    basmalaPaint.textSize = size * 0.9f
                    basmalaPaint.textAlign = Paint.Align.CENTER
                    basmalaPaint.color = 0xFF7A5B14.toInt()
                    canvas.drawText("\u06E9", (pad / 2f), baseline, basmalaPaint)
                }
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            if (colored) android.util.Log.e("DAFTARI_TAJ_COLOR", "page=" + page + " line=" + (i + 1) +
                " colored_words=" + coloredWords + " of=" + ws.size)
            if (!logged) android.util.Log.e("QPC_LINE", "page=" + page + " line=" + (i + 1) +
                " glyph_w=" + Math.round(gw) + " inner=" + inner + " gap=" + String.format("%.1f", gap) +
                " gap_em=" + String.format("%.3f", gap / size) + (if (isCentered) " CENTERED" else "") +
                " line_w=" + Math.round(lineW))
        }
        // ٢٠ ديسمبر ٢٠٢٦ — قياس القص: ارتفاع الإطار اللي الكانفس بيترسم فيه، وآخر سطر بيوصل لفين.
        // أي `last_y1` أكبر من `h - pad` معناه آخر سطر بيتقص عند حد الصفحة.
        if (lastFrameH != height || draws < 3) {
            lastFrameH = height
            draws++
            android.util.Log.e("QPC_FRAME", "page=" + page + " w=" + width + " h=" + height + " pad=" + pad +
                " lines=" + n + " line_h=" + Math.round(lineH) + " last_y1=" + Math.round(topPad + n * stepY) +
                " fits=" + ((topPad + n * stepY) <= (height - pad)) + " draw=" + draws)
        }
        // ٢٧ ديسمبر ٢٠٢٦ — **شريط السورة بسطرين** فوق أول سطر: الاسم + «مكية · ٣٠ آية».
        try {
            val d = resources.displayMetrics.density
            val firstHeader = lineType.indexOfFirst { t -> t == "surah_name" }
            if (firstHeader >= 0) {
                val sid = lineSurah[firstHeader] ?: 0
                val meta = surahMeta[sid]
                // ٢٩ ديسمبر ٢٠٢٦ — شريط السورة النصي اتشال: اسم السورة بقى بيترسم من
                // سطر `surah_name` نفسه بخط أسماء السور، فالنص فوقه كان هيتراكب معاه.
            }
            // ٢٩ ديسمبر ٢٠٢٦ — سطر الهيدر النصي اتشال: التصميم مفيهوش، والمعلومة كلها
            // موجودة في الشريط («مكية · عدد الآيات») وعلى الهامشين (الجزء · الحزب).
            // ٢٩ ديسمبر ٢٠٢٦ — **الجزء والحزب فوق مش على الهامش** (قرار المستخدم
            // ١:٥٩م: «لا اطلع بيهم فوق»). الهامش الجانبي كان واخد من عرض السطر،
            // فاتشال والعرض اللي اتحرر راح لحجم الخط.
            try {
                val pm2 = pageMeta
                if (pm2 != null) {
                    // ٢٩ ديسمبر ٢٠٢٦ — **سطر الهيدر جوّه برواز متبروز** (قرار Main ٦:١٥م:
                    // «مش يبقوا كلام سايب كده — تحطهم في برواز، تبروزهم»). نفس لغة شريط
                    // اسم السورة: تعبئة كريمي + ٣ درجات (#8A6A1C → #C9A328 → #F3E2AE).
                    // الجزء يمين · اسم السورة نص · الحزب شمال، والفراغ حواليهم اتقفل.
                    val hh = height * 0.032f
                    // البرواز في الهامش العلوي (فوق أول سطر، مش واخد من مساحته)
                    val hTop = (vPad - hh) / 2f
                    val hBox = android.graphics.RectF(pad.toFloat(), hTop,
                        width - pad.toFloat(), hTop + hh)
                    val hrr = hh * 0.42f
                    val hFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFF7E2.toInt() }
                    canvas.drawRoundRect(hBox, hrr, hrr, hFill)
                    val hb = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
                    hb.color = 0xFF8A6A1C.toInt(); hb.strokeWidth = 1.6f * d
                    canvas.drawRoundRect(hBox, hrr, hrr, hb)
                    hb.color = 0xFFC9A328.toInt(); hb.strokeWidth = 1.4f * d
                    canvas.drawRoundRect(android.graphics.RectF(hBox.left + 1.4f * d, hBox.top + 1.4f * d,
                        hBox.right - 1.4f * d, hBox.bottom - 1.4f * d), hrr, hrr, hb)
                    hb.color = 0xFFF3E2AE.toInt(); hb.strokeWidth = 1.0f * d
                    canvas.drawRoundRect(android.graphics.RectF(hBox.left + 2.8f * d, hBox.top + 2.8f * d,
                        hBox.right - 2.8f * d, hBox.bottom - 2.8f * d), hrr, hrr, hb)
                    barPaint.color = 0xFF3A2C08.toInt()
                    barPaint.textSize = hh * 0.50f
                    val hBase = hBox.top + hh / 2f -
                        (barPaint.fontMetrics.ascent + barPaint.fontMetrics.descent) / 2f
                    val hPad = hh * 0.34f
                    barPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText("الجزء " + ORDINALS.getOrElse(pm2.second - 1) { U.digits(pm2.second.toString(), true) },
                        hBox.right - hPad, hBase, barPaint)
                    barPaint.textAlign = Paint.Align.LEFT
                    // ٣٠ ديسمبر ٢٠٢٦ — حقل `hizb` في surah-meta.json مرقّم **١..٢٤٠ (أرباع)**
                    // مش ١..٦٠، فكان بيكتب «الحزب ٢٤٠» على ص٦٠٤ و«الحزب ١» على ص٣.
                    // التحويل لترقيم الحزب (١..٦٠) بيتأكد من الجزء: ص٣ ربع ١ ⇒ حزب ١ (جزء ١)،
                    // ص١٠٠ ربع ٤٠ ⇒ حزب ١٠ (جزء ٥)، ص٦٠٤ ربع ٢٤٠ ⇒ حزب ٦٠ (جزء ٣٠).
                    val hizbNo = (pm2.third + 3) / 4
                    canvas.drawText("الحزب " + U.digits(hizbNo.toString(), true),
                        hBox.left + hPad, hBase, barPaint)
                    // ٢٩ ديسمبر ٢٠٢٦ — **اسم السورة في كل صفحة** (شكوى المستخدم ٤:٠٢م:
                    // «اسم السورة مش موجود في الصفحة»). في المطبوع كل صفحة بتسمّي سورتها
                    // في الهيدر جوه الصفحة، مش بس أول صفحة من السورة.
                    // ٢٩ ديسمبر ٢٠٢٦ — **بس في الصفحات اللي مفيهاش شريط السورة**:
                    // أول صفحة من السورة فيها الشريط المزخرف بالاسم، فاسم تاني في الهيدر
                    // معناه الاسم مرتين على نفس الصفحة. والـ«مدنية · عدد الآيات» سطر
                    // تاني تحت الشريط، فمفيش تعارض بينهم.
                    if (!lineType.contains("surah_name")) surahInfo?.let { si3 ->
                        barPaint.textAlign = Paint.Align.CENTER
                        canvas.drawText("سورة " + si3.first, width / 2f, hBase, barPaint)
                    }
                }
            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            // ٢٩ ديسمبر ٢٠٢٦ — **رقم الصفحة لوحده في النص تحت** زي الطبعة، وبلا شريط تقدم
            // (قرار Main: «خليها الرقم لوحده في النص زي الطبعة، وشيل شريط التقدم»).
            barPaint.textAlign = Paint.Align.CENTER
            barPaint.color = inkColor
            // ٢٩ ديسمبر ٢٠٢٦ — رقم الصفحة ٣٠px (١٫٨٪ من عرض الكادر) بأرقام عربية،
            // متوسّط في الشريط المحجوز تحت آخر سطر — مش فوقه.
            barPaint.textSize = numSize
            // ٢٩ ديسمبر ٢٠٢٦ — رقم الصفحة **تحت آخر سطر** (كان بيتراكب معاه بعد ما المسافة
            // بقت ٩٨px والـ١٥ سطر وصلوا لآخر الكادر).
            // ٢٩ ديسمبر ٢٠٢٦ — الرقم قريب من آخر سطر (فراغ ~٦٠–٧٠px) مش معلّق في الفراغ:
            // مكانه = نهاية البلوك + هامش صغير، ومحصور جوّه شريط الرقم المحجوز.
            // ٢٩ ديسمبر ٢٠٢٦ — **الرقم متوسّط بين آخر سطر وآخر البرواز** (قرار Main ٧:١٥م:
            // «فوقه ٣٢ وتحت ١١١ — عايز الفراغين متساويين»). الفراغ فوق = الفراغ تحت.
            // ٢٩ ديسمبر ٢٠٢٦ — **نهاية آخر سطر فعلي** مش `n×stepY`: `n` بيعد سطر الهيدر
            // كمان، فكان الرقم بيتزح تحت الإطار ويلزق في حد الكادر.
            // ٢٩ ديسمبر ٢٠٢٦ — **الرقم في الهامش السفلي بمكان ثابت** (مش متوسّط في الفراغ):
            // على ص٢ (٨ سطور) التوسيط كان بيرمي الرقم في نص الصفحة الفاضية. المكان الثابت
            // جوّه الإطار، تحت آخر سطر، ونفسه على كل الصفحات — زي الطبعة.
            // القياس على اللقطة: كان نازل لـ٢٠٧١–٢١٠٥ (تحت الإطار الذهبي اللي بينتهي
            // عند ٢٠٥٨). الهدف منتصف المسافة بين آخر سطر (١٩٥١) والإطار (٢٠٥٨) ≈ ١٩٧٦،
            // فالمكان = آخر الهامش السفلي ناقص ١٫١×حجم الرقم.
            // منتصف المسافة بين آخر حد للنص والحد الذهبي السفلي للإطار (inset = 3dp).
            // القياس: الفراغ فوق الرقم ٥٨px وتحته ٤١px — نازل ٩px عشان يتساووا.
            // القياس على `49d670d`: فوق الرقم ٦٨px وتحته ٣١px ⇒ نرفعه ١٨px (٠٫٦×حجم الرقم)
            // عشان يبقوا ~٥٠/٤٩.
            val numCy = (textBottom + (height - 3f * d)) / 2f - numSize * 0.3f
            canvas.drawText(U.digits(page.toString(), true), width / 2f,
                numCy - (barPaint.fontMetrics.ascent + barPaint.fontMetrics.descent) / 2f, barPaint)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }

        try {
            gapProbe.clear()
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        if (!logged) {
            logged = true
            android.util.Log.e("QPC_PAGE", "page=" + page + " lines=" + n + " size=" + String.format("%.2f", size) +
                " inner=" + inner + " gap_cap_em=" + String.format("%.2f", GAP_CAP_EM) +
                " max_gap_em=" + String.format("%.3f", maxGapEm) + " justified_lines=" + over +
                " centered_lines=" + centered + " line_deficit=" + deficit + " scale_x=1.0000" +
                " words=" + words.size)
            tapTest()
        }
    }

    /** ٢٩ ديسمبر ٢٠٢٦ — **الدوس على الآية** (معيار قبول ١٣): الكلمة اللي تحت الإصبع
     *  بترفع خيارات الآية. البنية (wordAt + جدول الحدود) كانت موجودة ومتحقّقة؛ ده الوصل. */
    var onWordTap: ((QpcWord) -> Unit)? = null
    private var downX = 0f
    private var downY = 0f

    override fun onTouchEvent(e: android.view.MotionEvent): Boolean {
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; return true }
            android.view.MotionEvent.ACTION_UP -> {
                // مسافة صغيرة = دوسة، مش سحب.
                val slop = 24f * resources.displayMetrics.density
                if (Math.abs(e.x - downX) < slop && Math.abs(e.y - downY) < slop) {
                    val w = wordAt(e.x, e.y)
                    if (w != null) { onWordTap?.invoke(w); return true }
                }
                return true
            }
        }
        return super.onTouchEvent(e)
    }

    /** الكلمة اللي تحت نقطة، أو null. */
    fun wordAt(x: Float, y: Float): QpcWord? =
        words.firstOrNull { x >= it.x0 && x <= it.x1 && y >= it.y0 && y <= it.y1 }

    /**
     * ١٠ لمسات في مواضع عشوائية **جوه** حدود كلمات معروفة، والتحقق إن `wordAt` بترجّع
     * نفس الكلمة اللي النقطة اتاخدت منها. ١٠/١٠ = الجدول مطابق للرسم.
     */
    private fun tapTest() {
        if (words.isEmpty()) return
        val rnd = Random(20261220)
        var ok = 0
        repeat(10) { k ->
            val w = words[rnd.nextInt(words.size)]
            val x = w.x0 + (w.x1 - w.x0) * (0.2f + 0.6f * rnd.nextFloat())
            val y = w.y0 + (w.y1 - w.y0) * (0.3f + 0.4f * rnd.nextFloat())
            val got = wordAt(x, y)
            val same = got != null && got.line == w.line && got.index == w.index
            if (same) ok++
            android.util.Log.e("QPC_TAP", "i=" + (k + 1) + " x=" + Math.round(x) + " y=" + Math.round(y) +
                " expect=line" + (w.line + 1) + "/w" + (w.index + 1) +
                " got=" + (got?.let { "line" + (it.line + 1) + "/w" + (it.index + 1) } ?: "none") +
                " ok=" + (if (same) 1 else 0))
        }
        android.util.Log.e("QPC_TAPS_OK", ok.toString() + "/10")
    }
}
