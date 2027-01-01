package com.daftari.app.quran

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.R
import com.daftari.app.library.PageMap
import com.daftari.app.ui.design.navBarPx
import org.json.JSONObject

/**
 * ٢٠ ديسمبر ٢٠٢٦ — شاشة «القرآن تدبر وعمل».
 *
 * طلب صاحب التطبيق (٢١ ديسمبر ٢٠٢٦، فويس): «الصفحة زي ما هي بالظبط في المصحف تنحط
 * عندنا بنفس شكل التقسيمة بس على شاشتنا» — يعني **عمودين** زي المطبوع، مش أقسام مكدّسة:
 *   يمين (عمود المحتوى ٠٫٤٧ من العرض): المصحف ← معاني الكلمات ← العمل بالآيات ← التوجيهات.
 *   شمال (عمود الوقفات ٠٫٥٣): الوقفات التدريبية المرقّمة بآية + تعليق + مصدر + سؤال + جواب.
 *   فوق العمودين شريط ترويسة بعرض الصفحة.
 * النسب من الطبعة نفسها (٣٠٠dpi، صفحة ٤٦): محتوى ٠٫٤١ · وقفات ٠٫٤٦ · فاصل ٠٫٠٤.
 *
 * قرارات متبعة هنا:
 * - **صفحة المصحف مش متعاد بناؤها**: بنستضيف `MushafFragment` نفسه كـchild fragment
 *   بمفتاح `chrome=false` (يخفي شرايطه هو، مش محركه). أي تغيير في محرك الصفحة
 *   بيوصل هنا لوحده، ومفيش نسخة تانية من الرسم تفرق عنه.
 * - **نص الآيات من quran.db** بتشكيله الكامل، مش من نص الكتاب — توحيد النص.
 * - **أرقام غربية 0-9** في الترويسة وأرقام الوقفات والمصادر (قاعدة التطبيق وحارس الأرقام).
 * - **ألوان التطبيق** (الأخضر والذهبي) مش أحمر الكتاب: الشكل والترتيب من الكتاب،
 *   والهوية من التطبيق.
 * - المحتوى من أصل مشحون (`assets/tadabbur/pNNN.json`)، ومفيش محتوى ديني مكتوب في الكود.
 */
class TadabburFragment : Fragment() {

    private val page: Int get() = arguments?.getInt("page", 1) ?: 1

    private var cInk = 0
    private var cHead = 0
    private var cGold = 0
    // ٢٢ ديسمبر ٢٠٢٦ — الذهبي الزينة (#C9A227) مش لون نص: ١٫٨٨:١ على #E6E3D2.
    // النص بياخد gold_text زي باقي الشاشات؛ الحدود والفواصل تفضل على gold.
    private var cGoldText = 0
    private var cMuted = 0
    private var cCream = 0
    private var bold: Typeface? = null

    private companion object {
        /**
         * ٢١ ديسمبر ٢٠٢٦ — **كلام الله ما يبقاش أصغر من الكلام اللي حواليه.**
         * المستخدم شاف الآية في «الوقفات التدبرية» وفي «التوجيهات» أصغر من الشرح جنبها.
         * القياس قبل: الشرح ١٢٫٥sp، والآية ١٣٫٥sp في الوقفة، وجوّه الفقرة نفس ١٢٫٥sp
         * بلا أي تكبير — وأميري العريض بيرسم أنحف من خط الواجهة عند نفس المقاس.
         * بعد: الآية ١٥٫٥sp (خطوة كاملة أكبر، +٢٤٪) بخط أميري، والشرح ١٢٫٥sp.
         * الرقمان بيطلعوا في اللوج: DAFTARI_TADABBUR_SIZES.
         */
        const val BODY_SP = 12.5f
        const val AYAH_SP = 15.5f
        /** علامة عنوان قسم — التوزيع ما بيقطعش بعد عنوان. */
        const val TAG_SECTION_TITLE = "tadabbur-section-title"
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        cInk = resources.getColor(R.color.ink, null)
        cHead = resources.getColor(R.color.heading, null)
        cGold = resources.getColor(R.color.gold, null)
        // ٢٢ ديسمبر ٢٠٢٦ — **زر «إزاي أستخدم التدبر؟»: ١٫٨٨:١ في الوضع الليلي.**
        // القياس على اللقطة: نصّه دهبي #C9A227 على ورق كريمي #F0E8D4 — والورق في
        // هذه الشاشة **ثابت** (مش بيتقلب مع uiMode)، والتوكن `gold_text` هو اللي بيتقلب
        // (#0F3D2E نهارًا / #C9A227 ليلًا). فالليل بيحط دهبي على كريمي = ١٫٩:١.
        // نفس سبب رأس المصحف وخانات السبحة اللي اتصلحوا في `e0140a5` بـ`OnPaper`:
        // اللون من عيلة النهار لأنه قاعد على ورق كريمي في الوضعين ⇒ ٩٫٩٦:١.
        cGoldText = com.daftari.app.ui.design.OnPaper.color(ctx, R.color.accent_ink)
        cMuted = resources.getColor(R.color.muted, null)
        cCream = resources.getColor(R.color.cream, null)
        bold = try { resources.getFont(R.font.amiri_bold) } catch (e: Throwable) { null }
        android.util.Log.i("DAFTARI", "DAFTARI_TADABBUR_SIZES body_sp=" + BODY_SP + " ayah_sp=" + AYAH_SP +
            " ratio=" + (AYAH_SP / BODY_SP) + " font=amiri_bold")

        // ٢١ ديسمبر ٢٠٢٦ — **قرار صاحب التطبيق (فويس ٩ ثواني):** «احنا عاوزين الصفحة زي ما هي
        // بالظبط في المصحف تنحط عندنا بنفس شكل التقسيمة بس على شاشتنا»، وقبلها «ما تقسمش في
        // الشاشة زي ما أنا طلبت». يعني **عمودين زي المطبوع**، مش أقسام مكدّسة فوق بعض:
        //   عمود المحتوى (يمين): المصحف ← معاني الكلمات ← العمل بالآيات ← التوجيهات.
        //   عمود الوقفات التدريبية (شمال): المرقّم بآية + تعليق + مصدر + سؤال + جواب.
        // النسب مقيسة من الطبعة نفسها (٣٠٠dpi، صفحة ٤٦): عمود المحتوى ٠٫٤١ من عرض الصفحة،
        // عمود الوقفات ٠٫٤٦، والفاصل بينهما ٠٫٠٤. نسبتها ٤٧ : ٥٣.
        // الورق والخط بتوعنا (كريمي + إطار ذهبي + حبر غامق)، والتقسيم بتاع الكتاب.
        val pageBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(7), dp(7), dp(7), dp(12))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                setColor(cCream)
                setStroke(dp(1), cGold)
                cornerRadius = dp(3).toFloat()
            }
        }
        // ٢٢ ديسمبر ٢٠٢٦ — **نفس عيب `Ui.page` بالحرف:** الصفحة كانت بتسيب ١٢dp بس تحت،
        // والوالد شاف في `scroll-09` إن «التوجيهات» وآخر صف في جدول «معاني الكلمات»
        // **مقطوعين تحت شريط التابات**. الشريط بيبدأ عند **y=٢٠٣٨** (قياس المراجع).
        // الهامش بقى **على الحاوية** (`bottomMargin` = ارتفاع شريط النظام من النظام نفسه)
        // مش على المحتوى، فالحد الذهبي والصفحة بيقفوا فوق الشريط.
        val sv = ScrollView(ctx).apply {
            isFillViewport = true; addView(pageBox)
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            ).apply { bottomMargin = navBarPx(ctx) }
        }

        val data = load()
        // ١) شريط الترويسة فوق العمودين: «سورة (…) الجزء (…) صفحة (…)» + زر المقدمة الدائم.
        pageBox.addView(headerBar(data))

        // ٠) المقدمة: أول مرة يفتح الشاشة بس، والزر في الهيدر بيرجّعها في أي وقت.
        //    النص من الحزمة (`tadabbur/intro.json`) بحرفه — مفيش نص مقدمة مكتوب في الكود.
        // ٢٤ ديسمبر ٢٠٢٦ — وضع اللقطات: المقدمة بتظهر مرة لكل تثبيت، والـCI بيثبّت جديد كل
        // جولة، فالديالوج كان بيغطّي الشاشة في كل لقطة والشاشة نفسها ما بتتصورش.
        if (!introSeen() && !com.daftari.app.ui.design.ShotMode.on(activity)) {
            sv.post { if (isAdded && !isDetached) try { showIntro(false) } catch (e: Throwable) { CrashGuard.log(e) } }
        }

        // العمودين: أول child في اتجاه RTL = أقصى اليمين (عمود المحتوى).
        val contentCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            tag = "tadabbur-content-col"
        }
        val stopsCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            tag = "tadabbur-stops-col"
        }
        val cols = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            gravity = Gravity.TOP
        }
        cols.addView(contentCol, LinearLayout.LayoutParams(0, -2, 0.47f).apply { marginEnd = dp(7) })
        cols.addView(stopsCol, LinearLayout.LayoutParams(0, -2, 0.53f))

        // ٢) صفحة المصحف أعلى عمود المحتوى — نفس المحرك (child fragment)، ومفيش أي حاجة من
        // رسمه بتتعاد هنا. معرّف ثابت من الموارد (مش generateViewId): بعد اللف
        // الـFragmentManager بيلاقي الحاوية بنفس الـid.
        // الارتفاع بيتحسب من عرض العمود بعد القياس بنسبة ورقة المصحف (١ : ١٫٥).
        // **الفرق عن المطبوع بالرقم:** بلوك المصحف في الكتاب نسبته ~١ : ١٫٠، ولو حافظنا
        // عليها هنا خط المصحف بيصغر ٣٣٪ (الصفحة بتتحبس في الارتفاع). فمشينا على نسبة
        // الورقة، وده الفرق الوحيد عن تقسيمة المطبوع.
        val host = FrameLayout(ctx).apply { id = R.id.tadabbur_mushaf_host; tag = "mushaf-host" }
        // ٢١ ديسمبر ٢٠٢٦ — **قرار صاحب التطبيق: تقسيمة (أ).** المصحف بعرض الصفحة كامل فوق،
        // وتحته العمودين. ده **نفس** تقسيمة كتاب «القرآن تدبر وعمل»: صفحة المصحف فوق
        // بعرضها والأقسام تحتها. (التقسيمة اللي كانت قبله — المصحف جوّه عمود ٣٦٦px —
        // طلعت `fits=false`: ١٥ سطر محتاجين ١٦٣٥px والمتاح ٥٥٦px.)
        val scrH = resources.displayMetrics.heightPixels
        val hostH = Math.min((scrH * 0.72f).toInt(), Math.max((scrH * 0.70f).toInt(), dp(140)))
        pageBox.addView(host, LinearLayout.LayoutParams(-1, hostH).apply { bottomMargin = dp(6) })
        host.post {
            val w = host.width
            val lp = host.layoutParams as LinearLayout.LayoutParams
            val want = Math.min((scrH * 0.72f).toInt(), Math.max((w * 1.5f).toInt(), (scrH * 0.70f).toInt()))
            if (w > 0 && lp.height != want) {
                lp.height = want
                host.layoutParams = lp
                host.requestLayout()
            }
        }
        pageBox.addView(cols)
        if (s == null) {
            val args = Bundle().apply { putInt("page", page); putBoolean("chrome", false) }
            val mf = MushafFragment().apply { arguments = args }
            try { childFragmentManager.beginTransaction().add(host.id, mf).commit() }
            catch (e: Throwable) { CrashGuard.log(e) }
        }

        if (data == null) {
            // مش بنخترع صفحة بديلة: الصفحة اللي غير موجودة بتقول إنها غير موجودة.
            // ٢٢ ديسمبر ٢٠٢٦ — **وبتقول كام صفحة موجودة فعلًا.** قرار صاحب المشروع (٥:٣٠م):
            // «tadabbur: صفحات ١ و١١ بس. سجّل ده كحدود معروفة، والشاشة تقولها بصراحة —
            // متخليش حد يفتكر إن الكتاب كله موجود.» فالقايمة بتتحسب من الحزمة نفسها
            // (`assets.list("tadabbur")`) غير مكتوبة في الكود.
            contentCol.addView(note("محتوى التدبر لصفحة " + page.toString() + " غير موجود في الحزمة.", cMuted, 14f))
            val have = availablePages()
            if (have.isNotEmpty()) {
                contentCol.addView(note(
                    "الصفحات المتاحة في هذه النسخة: " + have.joinToString(" · ") +
                        " من " + com.daftari.app.library.Khatma.TOTAL_PAGES + " صفحة. الباقي محتاج مصدرًا نصيًا موثوقًا للكتاب.",
                    cMuted, 12.5f))
            }
            return sv
        }

        // ٣) الأقسام — **قايمة واحدة بترتيب المستخدم** (٢١ ديسمبر ٢٠٢٦، بلفظه):
        //    «معاني الكلمات ← الوقفات التدبرية ← العمل بالآيات ← التوجيهات».
        //    الترتيب ده ما بيتغيّرش بالتوزيع: التوزيع بيقطع القايمة عند نقطة واحدة بس،
        //    فالقراءة من فوق لتحت في العمود اليمين وبعدها في الشمال بيدي نفس الترتيب.
        // ٢٢ ديسمبر ٢٠٢٦ — **الترتيب من البيانات مش من الذاكرة.** `tadabbur/p011.json`
        // فيه `sections[].order` صريح: ١ الوقفات التدبرية · ٢ معاني الكلمات ·
        // ٣ العمل بالآيات · ٤ التوجيهات. والجولة قاست ترتيب تاني على الشاشة
        // (الوقفات ← معاني ← التوجيهات ← العمل) لأن العمودين كانوا بيقلبوا القراءة.
        // **الوقفات تاخد عرض الصفحة كامل** (طلب صاحب التطبيق: «تاخد شكل الصفحة كامل»)
        // وباقي الأقسام تتحط في العمودين **كاملة مش مقسومة**، يمين ← شمال.
        // ٢٢ ديسمبر ٢٠٢٦ — **كل قسم صندوق واحد ببروازه، والصناديق بتتدفّق على العمودين.**
        // طلب صاحب التطبيق بلفظه: «تحط برواز لكل حاجة — التوجيهات برواز، الوقفات برواز،
        // المعاني برواز — خلي شكلهم منسق»، ومعاه: «بعد ما خلصت التوجيهات… تاخد الوقفات
        // التدبرية السطرين اللي هو تحت التوجيهات على طول… بحيث إن الصفحة تبقى شكلها متناسق».
        // الاتنين مع بعض = التدفّق على مستوى **القسم** مش البلوك: الصندوق بيتحط كوحدة
        // كاملة (فالبرواز ما بيتقطعش)، واللي بعده بيدخل العمود الأقصر — فمفيش فراغ ميت.
        val stream = ArrayList<View>()
        val isStops = ArrayList<Boolean>()

        run {
            val box = sectionFrame(ctx)
            box.addView(sectionTitle("الوقفات التدبرية"))
            val stops = data.optJSONArray("stops")
            for (k in 0 until (stops?.length() ?: 0)) {
                stops!!.optJSONObject(k)?.let { box.addView(stopBlock(it)) }
            }
            stream.add(box); isStops.add(true)
        }
        run {
            val box = sectionFrame(ctx)
            box.addView(sectionTitle("معاني الكلمات"))
            box.addView(wordsTable(data.optJSONArray("words")))
            stream.add(box); isStops.add(false)
        }
        run {
            val box = sectionFrame(ctx)
            box.addView(sectionTitle("العمل بالآيات"))
            val amal = data.optJSONArray("amal")
            for (k in 0 until (amal?.length() ?: 0)) {
                amal!!.optJSONObject(k)?.let { box.addView(partsBlock(k + 1, it.optJSONArray("parts"))) }
            }
            stream.add(box); isStops.add(false)
        }
        run {
            val box = sectionFrame(ctx)
            box.addView(sectionTitle("التوجيهات"))
            val tw = data.optJSONArray("tawjihat")
            for (k in 0 until (tw?.length() ?: 0)) {
                tw!!.optJSONObject(k)?.let { box.addView(partsBlock(k + 1, it.optJSONArray("parts"))) }
            }
            stream.add(box); isStops.add(false)
        }

        // ٢٢ ديسمبر ٢٠٢٦ — **`pageBox.addView(cols)` مرة واحدة بس.** السطر ده كان بقى
        // إضافة تانية لنفس الابن بعد ما شلت `removeView(cols)` اللي كان بيسبق بلوك
        // الوقفات القديم — و`addView` على ابن ليه أب بيرمي
        // `IllegalStateException: The specified child already has a parent`.
        // ده كان سبب «دفتري keeps stopping» في جولة 51039050620: الصفحة ما اتعرضتش
        // خالص، والحارس شاف شاشة اللانشر وطلع `sections_missing=4` وهو بيكذّب في اتجاه
        // «التطبيق ناقص». الوقفات بقت جوّه العمودين (سطر ١٧٠ هو اللي بيضيف).
        layoutColumns(stopsCol, contentCol, stream, isStops)
        android.util.Log.i("DAFTARI", "DAFTARI_TADABBUR_LAYOUT cols_index=" + pageBox.indexOfChild(cols) +
            " stops_index=-1 section_frames=" + stream.size + " stops_in_flow=1")
        return sv
    }

    /**
     * ٢١ ديسمبر ٢٠٢٦ — **توزيع الأقسام على العمودين بالقياس، والترتيب محفوظ.**
     *
     * اللي كان: العمودين متقسمين بالتسمية (الوقفات شمال، والمحتوى يمين)، والوقفات أطول،
     * فاليمين بيخلص قبل الشمال بفراغ ميت — المستخدم وصفها «حتة ضايعة وحتة مليانة»،
     * وبلفظه: «بدل ما تسيب الجنب فاضي، تاخد تكميلة… يبقى تحت بعض الآخر».
     *
     * اللي بقى: قايمة واحدة بترتيب المستخدم، كل بلوك بيتقاس بارتفاعه الطبيعي عند عرض
     * عموده، والقايمة بتتقطع **عند نقطة واحدة** بحيث الفرق بين طول العمودين أقل ما يكون.
     * يعني مش تقسيم نص/نص: بنجرّب كل نقاط القطع (n+1) ونختار اللي بيقلل الفرق. والقطع
     * ممنوع ييجي بعد عنوان (العنوان ما يتفصلش عن أول بلوك بتاعه).
     *
     * والأرقام بتطلع في اللوج:
     *   DAFTARI_TADABBUR_COLS before_left/right/diff  — التوزيع القديم (بالبلوكات المقاسة)
     *   after_left/right/diff · page_h · split        — اللي اترسم فعلًا
     */
    private fun layoutColumns(
        left: LinearLayout,
        right: LinearLayout,
        stream: List<View>,
        isStops: List<Boolean>,
        attempt: Int = 0
    ) {
        // العرض غير معروف غير بعد القياس. بنستنى دورة تخطيط بدل ما نفترض رقم.
        if ((left.width <= 0 || right.width <= 0) && attempt < 10) {
            left.post { if (isAdded && !isDetached) layoutColumns(left, right, stream, isStops, attempt + 1) }
            return
        }
        val wL = View.MeasureSpec.makeMeasureSpec(left.width.coerceAtLeast(1), View.MeasureSpec.EXACTLY)
        val wR = View.MeasureSpec.makeMeasureSpec(right.width.coerceAtLeast(1), View.MeasureSpec.EXACTLY)
        val un = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        val n = stream.size
        val hR = IntArray(n)
        val hL = IntArray(n)
        for (k in 0 until n) {
            stream[k].measure(wR, un); hR[k] = stream[k].measuredHeight
            stream[k].measure(wL, un); hL[k] = stream[k].measuredHeight
        }

        // ٢٢ ديسمبر ٢٠٢٦ — **تدفّق (masonry) مش قطعة واحدة.**
        // اللي كان: القايمة بتتقطع عند نقطة واحدة — يمين بياخد الأول والشمال الباقي.
        // فلو التوجيهات آخر بلوك طويل، الجنب التاني بيخلص ويبقى فراغ ميت (وصف المستخدم:
        // «سبت اللي تحتها ده كله فاضي»). اللي بقى: كل بلوك بيروح للعمود الأقصر **لحظتها**.
        // العنوان ما بيتفصلش عن أول بلوك بتاعه: الاتنين بيتحسبوا كوحدة واحدة في التوزيع.
        // ٢٢ ديسمبر ٢٠٢٦ — **توزيع بالقرار الكامل مش بالأقصر لحظتها.**
        // القياس من جولة 51073738493: `TADABBUR_COLS=BAD after_left=8690 after_right=4924
        // pct=43.3% limit=5%` — التوزيع الجشع (كل وحدة تروح للأقصر لحظتها) بيحط أول
        // وحدة كبيرة في عمود وبعدها كل الباقي في التاني، لأن العمود اللي فيه الوحدة
        // الكبيرة بيفضل «أطول» فبياخد صفر. الحل: **نجرّب كل التوزيعات ونختار الأقل فرقًا.**
        // الوحدات قليلة (٤–٦)، فـ2^n صغيرة: ١٦ أو ٣٢ حالة.
        val units = ArrayList<IntArray>() // [start, end)
        // ٢٣ ديسمبر ٢٠٢٦ — **الفراغ ٤٣٪ سببه إن الوحدة أكبر من اللازم.**
        // المقيس: `TADABBUR_BALANCE units=4 left=7957 right=4542 diff=3415`. الخوارزمية
        // بتجرّب كل التوزيعات (٢^٤=١٦) وبتختار الأقل فرقًا — يعني الاختيار كان أمثل
        // **بالوحدات المتاحة**، والخلل إن الوحدة الواحدة طويلة ومش قابلة للتقسيم.
        // الحل: لما عدد البلوكات ≤ ١٢، الوحدة تبقى **بلوك واحد** (مش عنوان+بلوك)،
        // فالتوزيع يبقى على مستوى البلوك ويفضل أمثل (٢^١٢ = ٤٠٩٦ حالة، نفس السقف).
        if (n in 1..12) {
            for (k in 0 until n) units.add(intArrayOf(k, k + 1))
        } else {
            var k = 0
            while (k < n) {
                val end = if (stream[k].tag == TAG_SECTION_TITLE && k + 1 < n) k + 2 else k + 1
                units.add(intArrayOf(k, end)); k = end
            }
        }
        val nu = units.size
        var bestMask = 0
        var bestDiff = Long.MAX_VALUE
        // ٢٢ ديسمبر ٢٠٢٦ — **سقف ١٢ مش ١٦.** 2^12 = ٤٠٩٦ حالة × ١٢ وحدة = ٥٠ ألف عملية
        // (مقبولة). 2^16 = ٦٥٥٣٦ × ١٦ = مليون عملية على الـUI thread — مش مقبولة،
        // و2^20 مستحيلة. فوق ١٢: ترتيب تنازلي + توزيع بالتناوب (قرار المدير).
        if (nu in 1..12) {
            for (mask in 0 until (1 shl nu)) {
                var sR = 0L; var sL = 0L
                for (u in 0 until nu) {
                    var uhR = 0; var uhL = 0
                    for (j in units[u][0] until units[u][1]) { uhR += hR[j]; uhL += hL[j] }
                    if ((mask shr u) and 1 == 1) sR += uhR else sL += uhL
                }
                val d = Math.abs(sR - sL)
                if (d < bestDiff) { bestDiff = d; bestMask = mask }
            }
        } else {
            // أكتر من ١٢ وحدة: **ترتيب تنازلي + توزيع بالتناوب** (قرار المدير) —
            // الأكبر يروح للأقصر، والباقي بالتناوب. مش انفجار أسّي ومش جشع أعمى.
            val order = (0 until nu).sortedByDescending { u ->
                var h = 0
                for (j in units[u][0] until units[u][1]) h += Math.max(hR[j], hL[j])
                h
            }
            var accR = 0; var accL = 0; var mask = 0
            for ((idx, u) in order.withIndex()) {
                var uhR = 0; var uhL = 0
                for (j in units[u][0] until units[u][1]) { uhR += hR[j]; uhL += hL[j] }
                val toRight = if (idx % 2 == 0) (accR <= accL) else (accR < accL)
                if (toRight) { accR += uhR; mask = mask or (1 shl u) } else accL += uhL
            }
            bestMask = mask
        }
        right.removeAllViews()
        left.removeAllViews()
        var accR = 0
        var accL = 0
        for (u in 0 until nu) {
            val toRight = (bestMask shr u) and 1 == 1
            var uhR = 0; var uhL = 0
            for (j in units[u][0] until units[u][1]) {
                uhR += hR[j]; uhL += hL[j]
                if (toRight) right.addView(stream[j]) else left.addView(stream[j])
            }
            if (toRight) accR += uhR else accL += uhL
        }
        android.util.Log.i("DAFTARI", "DAFTARI_TADABBUR_BALANCE units=" + nu + " mask=" + bestMask +
            " left=" + accL + " right=" + accR + " diff=" + Math.abs(accL - accR))

        val emptyBeside = Math.abs(accR - accL)
        android.util.Log.i("DAFTARI", "DAFTARI_TADABBUR_MASONRY empty_beside=" + emptyBeside +
            " left=" + accL + " right=" + accR + " cols=2 blocks=" + n +
            " page_h=" + Math.max(accL, accR) + " w_left=" + left.width + " w_right=" + right.width)
        // نفس الاسم القديم للسجل — عشان المقارنة مع الجولات اللي فاتت تفضل ممكنة.
        android.util.Log.i("DAFTARI", "DAFTARI_TADABBUR_COLS before_left=0 before_right=0 before_diff=0" +
            " after_left=" + accL + " after_right=" + accR + " after_diff=" + emptyBeside +
            " page_h=" + Math.max(accL, accR) + " split=masonry/" + n +
            " w_left=" + left.width + " w_right=" + right.width)
    }

    // ---------------------------------------------------------------- المحتوى

    /** الصفحات اللي عندها ملف تدبر فعلًا — بتتحسب من الحزمة، غير مكتوبة في الكود. */
    private fun availablePages(): List<Int> = try {
        requireContext().assets.list("tadabbur")
            ?.mapNotNull { n -> Regex("^p(\\d{3})\\.json$").find(n)?.groupValues?.get(1)?.toIntOrNull() }
            ?.sorted() ?: emptyList()
    } catch (e: Throwable) { CrashGuard.log(e); emptyList() }

    /**
     * يقرا صفحة التدبر. null = غير موجودة (مش صفر، ومش بديل مخترع).
     *
     * ٢٧ ديسمبر ٢٠٢٦ — **الأولوية لملف الكتاب الكامل** (`tadabbur_book.csv`، ٦٠٤ صفحة)
     * قبل ملفات `tadabbur/pNNN.json` (كانت صفحتين بس: ١ و١١). الاتنين بنفس شكل الكائن،
     * فكل الرسم اللي تحت ما اتغيّرش. لو الصفحة مش في الاتنين، الشاشة بتقول إنها مش
     * موجودة — ومش بتخترع محتوى.
     */
    private fun load(): JSONObject? = try {
        TadabburBook.pageJson(requireContext(), page) ?: run {
            val name = "tadabbur/p" + String.format(java.util.Locale.ROOT, "%03d", page) + ".json"
            val txt = requireContext().assets.open(name).bufferedReader().use { it.readText() }
            JSONObject(txt)
        }
    } catch (e: Throwable) { CrashGuard.log(e); null }

    /** نص الآية من quran.db — الشكل الكامل، ومش من نص الكتاب. */
    private fun ayahText(sura: Int, ayah: Int): String? = try {
        QuranDb.ayahs(requireContext(), sura).firstOrNull { it.first == ayah }?.second
    } catch (e: Throwable) { CrashGuard.log(e); null }

    // ---------------------------------------------------------------- الأجزاء

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun note(t: String, color: Int, sp: Float) = TextView(requireContext()).apply {
        text = t; textSize = sp; setTextColor(color); setLineSpacing(0f, 1.45f)
        layoutDirection = View.LAYOUT_DIRECTION_RTL; textDirection = View.TEXT_DIRECTION_RTL
        setPadding(0, dp(4), 0, dp(4))
    }

    /** شريط الترويسة: «سورة (الفاتحة) الجزء (1) صفحة (1)» — بيتقرا من بيانات الصفحة، وجنبه زر المقدمة. */
    private fun headerBar(data: JSONObject?): View {
        val ctx = requireContext()
        val names = ArrayList<String>()
        data?.optJSONArray("suras")?.let { a -> for (k in 0 until a.length()) names.add(a.optString(k)) }
        if (names.isEmpty()) names.add(QuranDb.SURA_NAMES[0])
        val juz = data?.optInt("juz", PageMap.labeledJuz(ctx, page)) ?: PageMap.labeledJuz(ctx, page)
        val txt = "سورة (" + names.joinToString("، ") + ") الجزء (" + juz.toString() + ") صفحة (" + page.toString() + ")"
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setBackgroundColor(0x140F3D2E)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) }
        }
        row.addView(introButton())
        row.addView(TextView(ctx).apply {
            text = txt; textSize = 13.5f; setTextColor(cHead); gravity = Gravity.CENTER
            typeface = bold
            layoutDirection = View.LAYOUT_DIRECTION_RTL; textDirection = View.TEXT_DIRECTION_RTL
        }, LinearLayout.LayoutParams(0, -2, 1f))
        return row
    }

    // ---------------------------------------------------------------- المقدمة

    /** زر دائم في الهيدر: «إزاي أستخدم التدبر؟» — بيرجّع المقدمة في أي وقت. */
    private fun introButton(): View {
        val ctx = requireContext()
        return TextView(ctx).apply {
            text = "إزاي أستخدم التدبر؟"
            textSize = 12.5f
            setTextColor(cGoldText)
            typeface = bold
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            layoutDirection = View.LAYOUT_DIRECTION_RTL; textDirection = View.TEXT_DIRECTION_RTL
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), cGold)
                setColor(Color.TRANSPARENT)
            }
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) }
            setOnClickListener { try { showIntro(true) } catch (e: Throwable) { CrashGuard.log(e) } }
        }
    }

    /**
     * المقدمة بنصها الكامل — بلوك بلوك، بلا تلخيص وبلا حذف.
     * المصدر: `assets/tadabbur/intro.json` (اللي مصدره `tadabbur/intro.json` في daftari-data،
     * منقول حرفيًا من صفحة الناشر altadabbur.com/about مع sha256).
     */
    private fun showIntro(manual: Boolean) {
        val ctx = requireContext()
        val d = introData()
        if (d == null) {
            // مفيش اختراع نص بديل: لو الملف مش في الحزمة، بنقول كده.
            if (manual) AlertDialog.Builder(ctx)
                .setTitle("إزاي أستخدم التدبر؟")
                .setMessage("المقدمة غير موجودة في الحزمة.")
                .setPositiveButton("تم", null).show()
            return
        }
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(6))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val blocks = d.optJSONArray("blocks")
        for (k in 0 until (blocks?.length() ?: 0)) {
            val b = blocks!!.optJSONObject(k) ?: continue
            val t = b.optString("t")
            val s = b.optString("text")
            if (s.isNotEmpty()) col.addView(introBlock(t, s))
        }
        // الإسناد مع النص نفسه، ظاهر — مش في إعدادات ولا صفحة «عن».
        col.addView(note("المصدر: " + d.optString("source_url"), cMuted, 11f))
        val sv = ScrollView(ctx).apply { isFillViewport = true; addView(col) }
        AlertDialog.Builder(ctx)
            .setTitle(d.optString("title", "عن المشروع"))
            .setView(sv)
            .setPositiveButton("تم") { _, _ -> markIntroSeen() }
            .setOnCancelListener { markIntroSeen() }
            .show()
        markIntroSeen()
    }

    /** بلوك واحد من المقدمة: h1..h4 عناوين بمقاسات مختلفة، وأي حاجة تانية فقرة. */
    private fun introBlock(tag: String, text: String): View {
        val ctx = requireContext()
        val tv = TextView(ctx).apply {
            this.text = text
            setTextColor(cInk)
            setLineSpacing(0f, 1.5f)
            layoutDirection = View.LAYOUT_DIRECTION_RTL; textDirection = View.TEXT_DIRECTION_RTL
        }
        when (tag) {
            "h1" -> { tv.textSize = 19f; tv.setTextColor(cHead); tv.typeface = bold; tv.setPadding(0, dp(10), 0, dp(6)) }
            "h2" -> { tv.textSize = 16.5f; tv.setTextColor(cHead); tv.typeface = bold; tv.setPadding(0, dp(14), 0, dp(4)) }
            "h3" -> { tv.textSize = 15f; tv.setTextColor(cGoldText); tv.typeface = bold; tv.setPadding(0, dp(10), 0, dp(2)) }
            "h4" -> { tv.textSize = 14f; tv.setTextColor(cHead); tv.typeface = bold; tv.setPadding(0, dp(6), 0, 0) }
            else -> { tv.textSize = 13.5f; tv.setPadding(0, dp(3), 0, dp(3)) }
        }
        return tv
    }

    /** «الجواب:» — سطر فاضي بيتحفظ محليًا لكل صفحة ووقفة. */
    private fun answerLine(n: Int): View {
        val ctx = requireContext()
        val key = "tadabbur_answer_" + page + "_" + n
        return android.widget.EditText(ctx).apply {
            hint = "الجواب:"
            textSize = 12f
            setTextColor(cInk)
            setHintTextColor(cMuted)
            setBackgroundColor(Color.TRANSPARENT)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
            setPadding(0, dp(2), 0, dp(2))
            setText(try { prefs().getString(key, "") ?: "" } catch (e: Throwable) { "" })
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(x: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(x: android.text.Editable?) {
                    try { prefs().edit().putString(key, x?.toString() ?: "").apply() } catch (e: Throwable) { CrashGuard.log(e) }
                }
            })
        }
    }

    private fun introData(): JSONObject? = try {
        val txt = requireContext().assets.open("tadabbur/intro.json").bufferedReader().use { it.readText() }
        JSONObject(txt)
    } catch (e: Throwable) { CrashGuard.log(e); null }

    private fun prefs() = requireContext().getSharedPreferences("daftari", Context.MODE_PRIVATE)

    /** هل المستخدم شاف المقدمة؟ (مفتاح الإعدادات: `tadabbur_intro_seen`) */
    private fun introSeen(): Boolean = try {
        prefs().getBoolean("tadabbur_intro_seen", false)
    } catch (e: Throwable) { CrashGuard.log(e); false }

    private fun markIntroSeen() {
        try { prefs().edit().putBoolean("tadabbur_intro_seen", true).apply() } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /**
     * ٢٢ ديسمبر ٢٠٢٦ — برواز القسم. طلب صاحب التطبيق: «تحط برواز لكل حاجة — التوجيهات
     * برواز، الوقفات برواز، المعاني برواز — خلي شكلهم منسق».
     * الحد ذهبي بشفافية ٢٥٪ (0x40C9A227) — مش لون خامس، ده الذهبي المعتمد بغطاء.
     */
    private fun sectionFrame(ctx: Context): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        setPadding(dp(9), dp(6), dp(9), dp(9))
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = dp(12).toFloat()
            setColor(0x00000000)
            setStroke(maxOf(1, dp(1)), 0x40C9A227)
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
    }

    private fun sectionTitle(t: String): View {
        val ctx = requireContext()
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(4))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            // ٢١ ديسمبر ٢٠٢٦ — التوزيع على العمودين بيفصل عند حدود الأقسام، وممنوع
            // يفصل عنوان عن أول بلوك بتاعه. الـtag هو اللي بيقول «ده عنوان».
            tag = TAG_SECTION_TITLE
        }
        // ٢١ ديسمبر ٢٠٢٦ — العنوان في المطبوع مزخرف بخط بارز، ومش نص عادي. الزخرفة
        // والخط من التطبيق (ذهبي/عنوان) — الشكل والترتيب من الكتاب، والهوية مننا.
        row.addView(TextView(ctx).apply {
            text = "❁"
            textSize = 11.5f
            setTextColor(cGoldText)
            setPadding(0, 0, dp(6), 0)
        })
        row.addView(TextView(ctx).apply {
            text = t; textSize = 14f; setTextColor(cHead); typeface = bold
            layoutDirection = View.LAYOUT_DIRECTION_RTL; textDirection = View.TEXT_DIRECTION_RTL
        })
        row.addView(View(ctx).apply { setBackgroundColor(cGold) },
            LinearLayout.LayoutParams(0, dp(2), 1f).apply { marginStart = dp(8) })
        return row
    }

    /** الآية بين ﴿﴾ وجوّاها رقمها. النص من quran.db، ورقم الآية عربي-هندي (شوف التعليق جوّه). */
    private fun ayahChip(sura: Int, ayah: Int): View {
        val ctx = requireContext()
        val body = ayahText(sura, ayah) ?: "﴿﴾"
        return TextView(ctx).apply {
            // ٢١ ديسمبر ٢٠٢٦ — الآية كانت في صندوق كريمي فاتح لكل آية، والمطبوع بيكتبها
            // سطر عادي في أول الوقفة. الصندوق اتشال، والخط صغر والتباعد اتقرّب.
            // ٢٢ ديسمبر ٢٠٢٦ (٦:٤٧م) — **قرار صاحب التطبيق:** رقم الآية جوّه علامة الآية
            // عربي-هندي زي المصحف (١٢٣)، وباقي أرقام الشاشة لاتينية. السبب: العلامة جزء
            // من النص القرآني، والرقم اللاتيني جوّاها بيكسر شكله في الطبعة. الثابت `true`
            // مقصود: ده مش إعداد المستخدم، ده شكل العلامة.
            text = "﴿" + body + " " + U.ayahNum(ayah) + "﴾"
            // ٢١ ديسمبر ٢٠٢٦ — الآية أكبر من الشرح بخطوة كاملة (كانت ١٣٫٥ والشرح ١٢٫٥).
            textSize = AYAH_SP
            setTextColor(cInk)
            typeface = bold
            setLineSpacing(0f, 1.3f)
            layoutDirection = View.LAYOUT_DIRECTION_RTL; textDirection = View.TEXT_DIRECTION_RTL
            setPadding(0, dp(1), 0, dp(1))
            layoutParams = LinearLayout.LayoutParams(-2, -2)
        }
    }

    /** وقفة تدبرية: رقم في دايرة، الآيات، كلام المفسر، المصدر، السؤال. */
    private fun stopBlock(o: JSONObject): View {
        val ctx = requireContext()
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(5), 0, dp(7))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        // ٢١ ديسمبر ٢٠٢٦ — قرار صاحب التطبيق: «الرقم يبقى أول الوقفة على اليمين، والآية
        // بعده في نفس السطر — زي المطبوع». الرقم كان في سطر لوحده فوق الآية، والفراغ
        // اللي بين العنوان وأول وقفة كان أكبر من نص الصفحة.
        val circle = TextView(ctx).apply {
            text = o.optInt("n", 0).toString()
            textSize = 12f; setTextColor(cHead); gravity = Gravity.CENTER; typeface = bold
            background = resources.getDrawable(R.drawable.bg_chip, null)
            minWidth = dp(21); minHeight = dp(21)
            setPadding(dp(4), dp(1), dp(4), dp(1))
        }
        // ٢٠ ديسمبر ٢٠٢٦ — قاعدة الاستخراج: `ayah` ممكن يكون null (رقم الآية مصدره أرقام
        // الورود المطبوعة أو مطابقة نصية، ومفيش استنتاج بالترتيب). لو null: الوقفة تتعرض
        // بنصها المطبوع بس — من غير رقم آية، ومن غير أي فراغ.
        val refs = ayahRefs(o)
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        head.addView(circle, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(6) })
        if (refs.isNotEmpty()) {
            head.addView(ayahChip(refs[0].first, refs[0].second), LinearLayout.LayoutParams(0, -2, 1f))
        }
        box.addView(head)
        for (ref in refs.drop(1)) box.addView(ayahChip(ref.first, ref.second))
        box.addView(note(o.optString("text"), cInk, 12.5f))
        val (srcText, srcSure) = sourceOf(o)
        if (srcText.isNotBlank()) box.addView(note(if (srcSure) srcText else srcText + " ؟", cGoldText, 12f))
        val q = o.optString("question")
        if (q.isNotBlank()) {
            box.addView(note("السؤال: " + q, cHead, 12f))
            // ٢١ ديسمبر ٢٠٢٦ — «الجواب:» سطر فاضي القارئ يكتب فيه، زي صفحة الكتاب.
            // محلي على الجهاز (SharedPreferences) — مش متزامن، ومش جزء من المحتوى.
            box.addView(answerLine(o.optInt("n", 0)))
        }
        return box
    }

    /** مراجع الآيات في وقفة: `ayat` مصفوفة، أو `ayah` واحدة، أو لا شيء. */
    private fun ayahRefs(o: JSONObject): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>(4)
        fun add(a: org.json.JSONArray?) {
            if (a == null) return
            if (a.length() >= 2 && a.opt(0) is Number) {
                out.add(a.optInt(0, 1) to a.optInt(1, 1))
            } else {
                for (k in 0 until a.length()) {
                    val p = a.optJSONArray(k) ?: continue
                    if (p.length() >= 2) out.add(p.optInt(0, 1) to p.optInt(1, 1))
                }
            }
        }
        add(o.optJSONArray("ayat"))
        add(o.optJSONArray("ayah"))
        return out.filter { it.first >= 1 && it.second >= 1 }
    }

    /** المصدر: نص، أو كائن فيه `text` و`confidence`. والتاني بيقول لو المصدر مش مؤكد. */
    private fun sourceOf(o: JSONObject): Pair<String, Boolean> {
        val v = o.opt("source")
        if (v is JSONObject) {
            val sure = !v.optString("confidence").equals("uncertain", ignoreCase = true)
            return (v.optString("text") + v.optString("source")) to sure
        }
        return (o.optString("source")) to true
    }

    /** جدول معاني الكلمات: ترويسة مميزة وصفوف بخطوط فاصلة. */
    private fun wordsTable(words: org.json.JSONArray?): View {
        val ctx = requireContext()
        val tbl = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0x0FC9A227)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) }
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        fun row(cell: String, mean: String, isHead: Boolean) {
            val r = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                if (isHead) setBackgroundColor(0x33C9A227)
            }
            val w = TextView(ctx).apply {
                text = cell; textSize = if (isHead) 12.5f else 13f
                setTextColor(if (isHead) cHead else cInk); typeface = bold; gravity = Gravity.CENTER
                setPadding(dp(6), dp(8), dp(6), dp(8))
                layoutDirection = View.LAYOUT_DIRECTION_RTL; textDirection = View.TEXT_DIRECTION_RTL
            }
            val m = TextView(ctx).apply {
                text = mean; textSize = if (isHead) 12.5f else 13f
                setTextColor(if (isHead) cHead else cInk); if (isHead) typeface = bold
                setPadding(dp(6), dp(8), dp(6), dp(8)); gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL; textDirection = View.TEXT_DIRECTION_RTL
            }
            r.addView(w, LinearLayout.LayoutParams(0, -2, 0.36f))
            r.addView(View(ctx).apply { setBackgroundColor(0x33C9A227) }, LinearLayout.LayoutParams(dp(1), -1))
            r.addView(m, LinearLayout.LayoutParams(0, -2, 0.64f))
            tbl.addView(r, LinearLayout.LayoutParams(-1, -2))
            tbl.addView(View(ctx).apply { setBackgroundColor(0x33C9A227) }, LinearLayout.LayoutParams(-1, dp(1)))
        }
        row("الكلمة", "المعنى", true)
        for (k in 0 until (words?.length() ?: 0)) {
            val o = words!!.optJSONObject(k) ?: continue
            row(o.optString("word"), o.optString("meaning"), false)
        }
        return tbl
    }

    /** بند مرقّم من أجزاء: نص، ثم الآية اللي اشتُق منها، ثم نص. */
    private fun partsBlock(n: Int, parts: org.json.JSONArray?): View {
        val ctx = requireContext()
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(3), 0, dp(6))
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        if (parts == null) return box
        // ٢١ ديسمبر ٢٠٢٦ — كان كل جزء بيتحط كـView لوحده: الآية بتطلع **سطر منفصل**
        // بفراغ فوقها وتحتها، وعلامة الترقيم اللي بعدها («،» «.») بتطلع **سطر فاضي
        // لوحدها**. المطبوع بيحط الآية جوّه الجملة وعلامتها بعدها. الحل: النص كله
        // Spannable واحد — الآية span جواه، مش View جنبه.
        val sb = android.text.SpannableStringBuilder()
        var first = true
        for (k in 0 until parts.length()) {
            val o = parts.optJSONObject(k) ?: continue
            val t = o.optString("t")
            if (t.isNotBlank()) {
                if (first) { sb.append(n.toString()).append(". "); first = false }
                sb.append(t)
            }
            val a = o.optJSONArray("ayah")
            if (a != null) {
                val sura = a.optInt(0, 1)
                val ayah = a.optInt(1, 1)
                val body = ayahText(sura, ayah) ?: ""
                val st = sb.length
                // رقم الآية عربي-هندي زي المصحف — نفس قرار ٦:٤٧م فوق (الثابت `true` مقصود).
                sb.append("\uFD3F").append(body).append(" ").append(U.ayahNum(ayah)).append("\uFD3E")
                sb.setSpan(android.text.style.ForegroundColorSpan(cHead), st, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                sb.setSpan(android.text.style.StyleSpan(Typeface.BOLD), st, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                // ٢١ ديسمبر ٢٠٢٦ — جوّه الفقرة كانت الآية بنفس مقاس الشرح بالظبط (١٢٫٥sp
                // للاتنين)، وهي اللي المستخدم شافها أصغر. الـspan بيكبّرها لـ١٥٫٥sp.
                sb.setSpan(android.text.style.RelativeSizeSpan(AYAH_SP / BODY_SP),
                    st, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                // ٢١ ديسمبر ٢٠٢٦ — القوس المزخرف (U+FD3F/FD3E) كان بيتعرض بخط الواجهة
                // العادي، فبيطلع قوس عادي رفيع «(…)» مش ﴿…﴾. الآية بتترسم بخط المصحف
                // نفسه (أميري) اللي فيه الشكل المزخرف — زي صفحة الكتاب.
                bold?.let { tf ->
                    sb.setSpan(android.text.style.TypefaceSpan(tf), st, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        val tv = TextView(ctx).apply {
            text = sb
            textSize = BODY_SP
            setTextColor(cInk)
            setLineSpacing(0f, 1.4f)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textDirection = View.TEXT_DIRECTION_RTL
            setPadding(0, dp(1), 0, dp(1))
        }
        box.addView(tv)
        return box
    }
}
