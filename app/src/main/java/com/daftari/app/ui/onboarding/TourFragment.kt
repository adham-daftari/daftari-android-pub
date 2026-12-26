package com.daftari.app.ui.onboarding

import com.daftari.app.ui.design.Kb
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.tools.T
import com.daftari.app.ui.design.DoorIcons
import com.daftari.app.ui.design.ThemeStore
import com.daftari.app.ui.design.Tokens
import com.daftari.app.ui.design.Ui

/** جولة «ما الجديد»: ثلاث شاشات بعد التحديث، ثم اختيار الشكل الجديد أو القديم */
class TourFragment : Fragment() {
    private var step = 0
    private var col: LinearLayout? = null
    private var footer: LinearLayout? = null

    override fun onCreateView(inflater: android.view.LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        Tokens.load(ctx)
        val c = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Tokens.dp(ctx, 16), Tokens.dp(ctx, 22), Tokens.dp(ctx, 16), Tokens.dp(ctx, 28))
            layoutParams = android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT)
        }
        col = c
        val sv = ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); isVerticalScrollBarEnabled = false; addView(c); setBackgroundColor(Tokens.bg); isFillViewport = true }
        // الأزرار ثابتة تحت بره منطقة التمرير: «التالي» يبان دايمًا من غير ما المستخدم يعرف إن الكارت بيتزحلق.
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Tokens.bg)
            addView(sv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        footer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Tokens.dp(ctx, 16), Tokens.dp(ctx, 8), Tokens.dp(ctx, 16), Tokens.dp(ctx, 16))
        }
        root.addView(footer)
        build()
        return root
    }

    /** يقفل الجولة ويوصل للرئيسية فعلًا (بدل recreate اللي كان بيرجّع لخطوة 1 ويسدّ الجولة). */
    private fun finishTour() {
        try {
            val ctx = requireContext()
            val st = ThemeStore(ctx)
            st.tourSeen = true
            // **`newShape` مبقى بينكتب.** كان علم بلا قارئ — أي حاجة بتقراه مش موجودة.
            val a = requireActivity()
            try { a.supportFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE) } catch (e: Throwable) { CrashGuard.log(e) }
            // ١٥ ديسمبر ٢٠٢٦: آخر الجولة كان بيروح `HomeFragment` مباشرة — شاشة قديمة، والشريط
            // السفلي بيفضل على تاب غلط. بقى يروح تاب اليوم الحقيقي (`MoslayHomeFragment`) وبيتنده
            // `refreshTabHighlight()` اللي بيقرا الشاشة الحالية ويصبغ التاب الصح.
            a.supportFragmentManager.beginTransaction()
                .replace(com.daftari.app.R.id.container, com.daftari.app.ui.home.MoslayHomeFragment())
                .commitAllowingStateLoss()
            (a as? com.daftari.app.MainActivity)?.refreshTabHighlight()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun build() {
        val ctx = requireContext()
        val c = col ?: return
        c.removeAllViews()
        val titles = arrayOf("أهلًا في الشكل الجديد", "أين صارت الأشياء؟", "تجربة الشكل الجديد")
        val bodies = arrayOf(
            "الرئيسية شبكة أبواب: كل باب بأيقونته واسمه، وتفتحه وتخرج منه بزر الرجوع. آخر الشبكة بوابة «الإعدادات» بنفس الشكل، وفيها إعدادات التطبيق: المظهر وحجم الخط والإشعارات وساعات الهدوء والتفعيلات.",
            "كل وحدة قديمة ليها باب الآن: الأذكار في باب الأذكار والدعاء، والمواقيت والقبلة في العبادة، والمكتبة والتفسير والحديث في العلم، والزكاة والميراث في المال والأمانة. وفي بحث «أين ذهب...؟» تكتب اسم أي ميزة قديمة وتوصلك لبابها.",
            // **الوعد اتشال.** «العودة للشكل القديم» كان بيقول إن الشكل القديم متاح، و`newShape`
            // اللي بينكتب هنا مكانش بيتقرا في ولا مكان في التطبيق — يعني القرار مالوش أثر.
            // والوصول للشكل القديم اتشال من `finishTour` نفسها (بقى يروح `MoslayHomeFragment`).
            // فالنص بقى يقول اللي حصل فعلًا: التنظيم اتغيّر، والبيانات ما اتغيّرتش.
            "اتنظّم التطبيق في أبواب، وكل وحدة قديمة ليها بابها. بياناتك كلها (المفضلة، التظليلات، السجلات، الإعدادات، الثيم، حجم الخط) كما هي ولم يمسها شيء."
        )
        val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(DoorIcons.icon(ctx, "home", Tokens.primary, 46))
        head.addView(TextView(ctx).apply {
            text = titles[step]; textSize = 21f; setTextColor(Tokens.primary)
            setPaddingRelative(Tokens.dp(ctx, 10), 0, 0, 0)
            try { typeface = ctx.resources.getFont(com.daftari.app.R.font.amiri_bold) } catch (e: Throwable) {}
        })
        c.addView(head)
        c.addView(TextView(ctx).apply {
            text = "خطوة " + (step + 1) + " من 3"; textSize = 12f; setTextColor(Tokens.muted)
            setPadding(0, Tokens.dp(ctx, 4), 0, Tokens.dp(ctx, 10))
        })
        c.addView(Ui.card(ctx).apply { addView(Ui.body(ctx, bodies[step], 15f)) })

        if (step == 1) {
            c.addView(Ui.button(ctx, "أين ذهب...؟ اكتب اسم أي ميزة") { T.push(this@TourFragment, WhereFragment()) })
        }
        val f = footer ?: return
        f.removeAllViews()
        if (step == 2) {
            // **زرار واحد.** «أرجع للشكل القديم الآن» كان بينادي `finishTour(false)` اللي بيكتب
            // `newShape = false` — علم مش مقروء في أي مكان، فالدوس عليه كان بيقفل الجولة وخلاص
            // من غير ما الشكل يتغيّر. زرار بيوعد بتغيير ومبيعملش حاجة أسوأ من زرار مش موجود.
            f.addView(Ui.button(ctx, "تمام، فهمت") { finishTour() })
        } else {
            f.addView(Ui.button(ctx, "التالي") { step++; build() })
            // ٢٦ ديسمبر ٢٠٢٦ — **تباين مقيس، مش مزاج.** مراجع العيوب قاس السطر ده ١٫٦٣:١
            // (#C6C4BF على #FAF7F1) وزرار «التالي» ٢٫١٢:١ (#CEAB3C على #8C711B).
            // الحساب على الكود الحالي بيدي ٦٫٩٥:١ و٧٫٧٢:١ — يعني اللي في الصورة مش نفس
            // اللي في الكود (حاجة بتغيّر الشفافية عند الرسم). فالعلاج هنا ما بيعتمدش على
            // التفسير: النص بقى `ink` الصريح على نفس الخلفية، وأسوأ حالة ليه ١٧٫٤٦:١.
            f.addView(TextView(ctx).apply {
                text = "الشكل الجديد لا يحذف شيئًا: نفس الوحدات، ونفس البيانات، وتنظيم أوضح."
                textSize = 12f
                setTextColor(ctx.resources.getColor(com.daftari.app.R.color.ink, null))
                setPadding(0, Tokens.dp(ctx, 8), 0, 0)
                gravity = Gravity.CENTER
            })
        }
    }
}

/** شاشة «أين ذهب...؟»: بحث يدل على باب كل ميزة قديمة */
class WhereFragment : Fragment() {
    override fun onCreateView(inflater: android.view.LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        Tokens.load(ctx)
        val c = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Tokens.dp(ctx, 16), Tokens.dp(ctx, 18), Tokens.dp(ctx, 16), Tokens.dp(ctx, 28))
        }
        val sv = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false; addView(c); setBackgroundColor(Tokens.bg); isFillViewport = true }

        c.addView(TextView(ctx).apply {
            text = "أين ذهب...؟"; textSize = 21f; setTextColor(Tokens.primary); gravity = Gravity.CENTER
            try { typeface = ctx.resources.getFont(com.daftari.app.R.font.amiri_bold) } catch (e: Throwable) {}
        })
        c.addView(Ui.muted(ctx, "اكتب اسم أي ميزة قديمة (مثال: المصحف، الزكاة، السبحة) ونقولك بابها الجديد."))

        val results = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val input = android.widget.EditText(ctx).apply {
            hint = "ابحث عن ميزة"; textSize = 15f; setSingleLine()
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { v, _, _ -> Kb.hide(v); true }
            setTextColor(Tokens.ink); setHintTextColor(Tokens.muted)
            setBackgroundColor(Tokens.surface)
            setPadding(Tokens.dp(ctx, 12), Tokens.dp(ctx, 10), Tokens.dp(ctx, 12), Tokens.dp(ctx, 10))
        }
        input.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) {
                results.removeAllViews()
                val hits = Where.search(ctx, s?.toString() ?: "")
                if (hits.isEmpty()) {
                    results.addView(Ui.muted(ctx, if ((s?.length ?: 0) < 2) "اكتب حرفين على الأقل." else "لا نتيجة بهذا الاسم. جرّب كلمة أقصر."))
                    return
                }
                hits.forEach { h ->
                    results.addView(Ui.card(ctx).apply {
                        addView(TextView(ctx).apply { text = h.title; textSize = 15f; setTextColor(Tokens.ink) })
                        addView(TextView(ctx).apply { text = "الباب: " + h.doorLabel; textSize = 12f; setTextColor(Tokens.muted) })
                        isClickable = true
                        setOnClickListener { Kb.hide(input); try { T.push(this@WhereFragment, com.daftari.app.ui.doors.DoorFragment.of(h.doorId)) } catch (e: Throwable) { CrashGuard.log(e) } }
                    })
                }
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        c.addView(input)
        c.addView(results)
        return sv
    }
}
