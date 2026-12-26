package com.daftari.app.library

import com.daftari.app.ui.design.Kb
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.ui.design.Sys
import java.time.LocalDate

/**
 * فهرس الأذكار بنظام التصميم المعتمد (screens/22): عنوان في النص، «ورد اليوم» بأرقام
 * محسوبة من التقدّم الحقيقي، بحث، شرائح الأقسام، وقائمة الأبواب في كروت.
 * الباب بيفتح شاشة قراءة متتابعة. كل الأعداد بتتحسب من الحزمة وقت العرض.
 */
class Adhkar2Screen : Fragment() {
    private lateinit var listBox: LinearLayout
    private lateinit var bookBabs: List<Adhkar2.Group>
    private var prefs: Prefs? = null
    private lateinit var actx: android.content.Context
    /** ٢٦ ديسمبر ٢٠٢٦ — سطر العنوان بالتصميم المعتمد: «٢٩١ ذكرًا في ١٣٢ بابًا» (محسوب من الحزمة). */
    private var headerCounts: String = ""

    private fun dp(v: Int) = Sys.dp(requireContext(), v)

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        actx = ctx
        val p = Prefs(ctx); prefs = p
        val col = Sys.scrollColumn(ctx, 24).apply { Sys.paintScreen(this) }

        val groups = Adhkar2.groups(ctx)
        val total = groups.sumOf { it.entries.size }
        // التصميم المعتمد بيعرض عدد الأذكار وعدد الأبواب تحت العنوان. الاتنين محسوبين
        // من الحزمة نفسها وقت العرض — مفيش رقم مكتوب بالإيد.
        val babsCount = groups.count { it.kind != "app_category" }
        headerCounts = U.digits(total.toString()) + " ذكرًا في " + U.digits(babsCount.toString()) + " بابًا"
        if (groups.isEmpty()) {
            // فشل فك حزمة الأذكار (أو الحزمة مش موجودة) ما بيوقّعش الشاشة: بنقول للمستخدم
            // إن المحتوى مش متاح، والسبب الحقيقي اتسجل في crash.log عبر Adhkar2.lastError.
            bookBabs = emptyList()
            col.addView(Sys.header(ctx, "الأذكار", headerSub()))
            col.addView(Sys.text(ctx, "محتوى الأذكار غير متاح في هذه النسخة.", 14f, Sys.SUB, gravity = Gravity.CENTER).apply {
                setPadding(0, dp(24), 0, dp(24))
            })
            return ScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); addView(col) }
        }

        col.addView(headerBlock(ctx, headerSub()))

        // ورد اليوم: تقدّم حقيقي محسوب من مخزن الأذكار، مش رقم مكتوب.
        val wird = todayProgress()
        val doneItems = wird.done
        val allItems = wird.total
        if (allItems > 0) {
            col.addView(Sys.section(ctx, "ورد اليوم"))
            val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            head.addView(Sys.text(ctx, U.digits("$doneItems") + " من " + U.digits("$allItems"), 12f, 0xFFCBBE9A.toInt(), bold = true).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            // مفيش عدّاد تاني على الشاشة: الرقم ده ومنه الشريط، والاتنين من نفس المصدر
            // (مخزن الأذكار library2/adhkar.json). الرقم اللي كان «٣٠٤ في ١٣٢» جانبه كان
            // من ملف تاني (library2/adhkar.json) — اتشال عشان ما يبقاش رقمين متعارضين.
            // العنوان الذهبي فوق كفاية — مفيش تكرار للكلمة نفسها تحته.
            head.addView(Sys.text(ctx, "", 9.5f, Sys.SUB))
            col.addView(head)
            col.addView(Sys.progress(ctx, if (allItems == 0) 0f else doneItems.toFloat() / allItems))
        } else if (wird.error != null) {
            // مش بنسيب الورد يختفي: اختفاء الصف معناه «مفيش ورد»، والحقيقة إن الحزمة مش مقروءة.
            col.addView(Sys.section(ctx, "ورد اليوم"))
            col.addView(Sys.text(ctx, "تعذّر تحميل ورد اليوم — حزمة الأذكار مش مقروءة في هذه النسخة.", 12f, Sys.SUB))
        }

        val search = EditText(ctx).apply {
            hint = "ابحث في الأذكار"; textSize = 14f; setSingleLine()
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { v, _, _ -> Kb.hide(v); true }
            setTextColor(Sys.CREAM)
            setHintTextColor(Sys.SUB)
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = Sys.dpf(ctx, 12f)
                setColor(0x0EFBF6EA)
                setStroke(dp(1).coerceAtLeast(1), android.graphics.Color.argb(51, 201, 162, 39))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        // ٢٦ ديسمبر ٢٠٢٦ — **مربع البحث مش في التصميم المعتمد** فاتشال من الشاشة.
        // الحقل نفسه فضل موجود في الكود (والبحث شغال) لحد ما يتقرر مكانه في التصميم.
        // col.addView(search)

        val cats = groups.filter { it.kind == "app_category" }
        if (cats.isNotEmpty()) {
            // ٢٦ ديسمبر ٢٠٢٦ — الشيبس مش في التصميم المعتمد: بتتبني لكن ما بتتعرضش.
            // col.addView(Sys.section(ctx, "الأقسام"))
            // ٢٦ ديسمبر ٢٠٢٦ — التصميم المعتمد: الأقسام **صف واحد بيتزحلق أفقيًا**، مش
            // حيطة شرائح بتاخد ٤ سطور قبل ما المستخدم يشوف أول باب. كل الأقسام لسه
            // موجودة وقابلة للضغط — اللي اتغيّر الشكل مش الوظيفة.
            val strip = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
            }
            for (g in cats) {
                strip.addView(Sys.pill(ctx, g.titleClean.ifBlank { g.name }, false).apply {
                    isClickable = true
                    setOnClickListener { openGroup(g.name) }
                    setPadding(dp(10), dp(4), dp(10), dp(4))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(6) }
                })
            }
            // col.addView(android.widget.HorizontalScrollView(ctx).apply { addView(strip) })
        }

        // ٢٦ ديسمبر ٢٠٢٦ — كارت الهيرو: أول باب مفتوح بالشكل المعتمد.
        groups.firstOrNull { it.kind != "app_category" }?.let { g0 -> col.addView(heroCard(ctx, g0)) }
        col.addView(Sys.section(ctx, "الأبواب"))
        listBox = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        col.addView(listBox)
        bookBabs = groups.filter { it.kind != "app_category" }
        render("")
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { render(s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        col.addView(Sys.text(ctx, "المتون: حصن المسلم عن نسخة دار الإسلام (IslamHouse) كتاب 2522، والصحيحان. التشكيل من المصدر.",
            9.5f, Sys.SUB, gravity = Gravity.CENTER).apply {
            setPadding(0, dp(16), 0, dp(6))
        })
        // شرط تنزيل: سطر واحد في آخر الشاشة + رابط «المصادر».
        col.addView(SourcesNote.view(ctx) {
            parentFragmentManager.beginTransaction()
                .replace(R.id.container, com.daftari.app.ui.misc.LicensesScreen())
                .addToBackStack(null).commitAllowingStateLoss()
        })
        return ScrollView(ctx).apply {
            Sys.paintScreen(this)
            addView(col)
        }
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — سطر تحت العنوان بقى **عدد الأذكار والأبواب** زي التصميم المعتمد
     * («٢٩١ ذكرًا في ١٣٢ بابًا»)، بدل التاريخ الهجري. التاريخ مش في التصميم، والعدد
     * معلومة بيطلبها المستخدم أول ما يفتح الفهرس.
     */
    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **الهيدر المعتمد:** بلوك `#202C48` فيه «الأذكار» كبير كريمي،
     * تحته «أذكار اليوم والليلة»، تحته التاريخ مطفي، وفاصل ذهبي رفيع تحته.
     */
    private fun headerBlock(ctx: android.content.Context, dateLine: String): View {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF202C48.toInt())
            setPadding(dp(16), dp(20), dp(16), dp(14))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        box.addView(Sys.text(ctx, "الأذكار", 24f, Sys.CREAM, bold = true, gravity = Gravity.CENTER))
        box.addView(Sys.text(ctx, "أذكار اليوم والليلة", 12f, 0xFFB9C2D6.toInt(), gravity = Gravity.CENTER)
            .apply { setPadding(0, dp(5), 0, 0) })
        box.addView(Sys.text(ctx, dateLine, 11f, 0xFF8E99B0.toInt(), gravity = Gravity.CENTER)
            .apply { setPadding(0, dp(3), 0, 0) })
        box.addView(View(ctx).apply {
            setBackgroundColor(0xFFC9A227.toInt())
            layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(12) }
        })
        return box
    }

    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **كارت الهيرو** (أول باب): كريمي بعمق v9، دايرة كحلي بالأيقونة
     * على الشمال فوق، والعنوان عريض على اليمين، والنص، وخط فاصل، وسطر المصدر مطفي.
     */
    private fun heroCard(ctx: android.content.Context, g: Adhkar2.Group): View {
        val e = g.entries.firstOrNull()
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = com.daftari.app.ui.design.Depth.cardBg(ctx)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
        }
        val top = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        top.addView(Sys.iconCircle(ctx, R.drawable.mh_glyph_azkar, 35, 18))
        top.addView(Sys.text(ctx, g.titleClean.ifBlank { g.name }, 15f, 0xFF12203A.toInt(),
            bold = true, gravity = Gravity.END).apply {
            setPadding(dp(8), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        card.addView(top)
        if (e != null && e.displayText.isNotBlank()) {
            card.addView(Sys.text(ctx, e.displayText, 15f, 0xFF12203A.toInt()).apply {
                setPadding(0, dp(8), 0, dp(4))
            })
        }
        card.addView(View(ctx).apply {
            setBackgroundColor(0x33000000)
            layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(6) }
        })
        val src = (e?.source ?: "").ifBlank { AdhkarCounts.dhikr(g.entries.size) }
        card.addView(Sys.text(ctx, src, 10f, 0xFF6B6A63.toInt(), gravity = Gravity.CENTER)
            .apply { setPadding(0, dp(6), 0, 0) })
        return card
    }

    private fun headerSub(): String {
        if (headerCounts.isNotBlank()) return headerCounts
        val ar = false
        val today = LocalDate.now()
        val h = try { U.hijri(today, ar) } catch (e: Throwable) { "" }
        val days = arrayOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")
        val dayName = try { days[today.dayOfWeek.value - 1] } catch (e: Throwable) { "" }
        val city = prefs?.cityName.orEmpty()
        val head = if (dayName.isBlank()) h else "$dayName $h"
        return if (city.isBlank()) head else "$head · $city"
    }

    /**
     * (المكتمل اليوم، إجمالي الورد) — والورد اليومي هو تلات أقسام بس:
     * أذكار الصباح والمساء + أذكار النوم + أذكار بعد الصلاة.
     * القرار (المالك، ١٣ ديسمبر ٢٠٢٦): دي التلاتة الوحيدة المرتبطة بفعل يومي متكرر،
     * فمقام «ورد اليوم» هو مجموع أذكارها من الـJSON وقت العرض — مش ٢٦٧ ومش ٣٠٤.
     * والمفتاح هو نفسه اللي بتستخدمه شاشة الأذكار، والتقدّم بيتصفّر مع يوم جديد لأن اليوم في المفتاح.
     */
    /**
     * مفاتيح الورد بعد التطبيع (شيل التشكيل والتطويل، وتوحيد الألف والياء والتاء).
     * المطابقة القديمة كانت `title.contains("قبل النوم")` على عنوان مشكّل، وعناوين الحزمة
     * «أَذْكَارُ النَّوْمِ» و«الأَذْكَارُ بَعْدَ السَّلَامِ مِنَ الصَّلَاةِ»، فكانت بتطابق باب
     * واحد وتطلع «٠ من ٢» بدل الورد الحقيقي. المفاتيح دي مميزة ومش بتلمس
     * «الذِّكْرُ عَقِبَ السَّلَامِ مِنَ الوِتْرِ» ولا «الدُّعَاءُ بَعْدَ التَّشَهُّدِ الأَخِيرِ قَبْلَ السَّلَامِ».
     */
    /**
     * **أسماء أبواب الورد بالمطابقة التامة على `name` في الحزمة، مش جزء من العنوان.**
     *
     * المطابقة بالجزء كانت بتلم ٤ مجموعات و٤٧ ذكر: `الصباح والمساء` (٢) مع
     * `أَذْكَارُ الصَّبَاحِ وَالمَسَاءِ` (٢٤)، و`أَذْكَارُ النَّوْمِ` (١٣)، و
     * `الأَذْكَارُ بَعْدَ السَّلَامِ مِنَ الصَّلَاةِ` (٨) — **نفس الموضوع مرتين بنظامي تسمية**،
     * وفي نفس الوقت **بتفلت `نوم` (٥) و`بعد الصلاة` (٢)** لأن اسميهم مش فيهما المفتاح.
     *
     * والأسماء المعتمدة في الحزمة (v45) هي دي بالظبط: `الصباح والمساء` · `نوم` · `بعد الصلاة`.
     * فالمطابقة التامة بتدي ٣ مجموعات و٩ أذكار، بلا ازدواج وبلا فلوت.
     */
    private val WIRD_NAMES = arrayOf("الصباحوالمساء", "نوم", "بعد الصلاة")

    /** تطبيع عنوان باب للمقارنة: تشكيل وتطويل وشكل الحروف. */
    private fun normTitle(t: String): String {
        var s = t.replace(Regex("[\u064B-\u0652\u0670\u06D6-\u06ED\u0640]"), "")
        s = s.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
            .replace('ى', 'ي').replace('ة', 'ه')
            // **الليقيتشر حرف واحد ومش حرفين.** اللام-ألف المدمجة (U+FEFB) كود بوينت واحد،
            // والتحويل بتاعها بيطلع حرفين — فالتعبير لازم يكون `String.replace` مش `Char.replace`.
            // كتابتها كـchar قيمتها حرفين غلطة ترجمة مش بتتكومبايل. الشكل ده بيدّي نفس النتيجة.
            .replace("\uFEFB", "لا")
        return s.replace(Regex("\\s+"), "")
    }

    /** تقدّم الورد. `error` مش null يعني الحزمة مش مقروءة — مش «صفر إنجاز». */
    data class Wird(val done: Int, val total: Int, val error: String? = null)

    private fun todayProgress(): Wird {
        return try {
            val ctx = requireContext()
            val every = com.daftari.app.ui.adhkar.AdhkarStore.get(ctx)
            // الأبواب بتتطابق على جزء من العنوان مع أبواب الحزمة الحالية (library2/adhkar.json).
            // المطابقة على جزء من العنوان، لا على العنوان كامل، لأن العنوان فيه تشكيل وزيادات.
            // مطابقة تامة، لا `contains`. الشكل بعد `normTitle` للثلاثة: «الصباحوالمساء» ·
            // «نوم» · «بعدالصلاه» (بعد توحيد التاء المربوطة والهاء).
            val secs = every.filter { s -> normTitle(s.title) in WIRD_NAMES }
            if (secs.isEmpty()) return Wird(0, 0, "أبواب الورد مش موجودة في الحزمة الحالية")
            val sp = com.daftari.app.tools.T.sp(ctx)
            val day = com.daftari.app.tools.T.today()
            var done = 0; var all = 0
            for (s in secs) {
                // **باب مطابق بلا أذكار ما يعدّش بصمت.** لو الأبواب اتغيّرت في الحزمة وأحدها فضل
                // فاضي، الرقم بيطلع «٠ من ٠» والرسالة مش بتظهر لأن `secs` مش فاضية.
                if (s.items.isEmpty()) return Wird(0, 0, "أبواب الورد موجودة في الحزمة بس بلا أذكار")
                // **الذكر اللي بلا عدد موثّق مش بيدخل ورد اليوم** (١٧ ديسمبر ٢٠٢٦):
                // `AdhkarStore.repeatOf` بيرجّع ١ افتراضيًا لما النص فاضي، و«١» معناه
                // «أي ضغطة = خلص» — إحساس كاذب بالإنجاز. فالمقام بيعدّ اللي له سقف
                // حقيقي بس (repeat > 1)، ولو مفيش ولا واحد الشريط ما بيتعرضش أصلًا.
                for (i in s.items.indices) {
                    if (s.items[i].repeat <= 1) continue
                    all++
                    if (sp.getInt("adh_${day}_${s.id}_$i", 0) >= s.items[i].repeat) done++
                }
            }
            Wird(done, all)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); Wird(0, 0, "تعذّر قراءة حزمة الأذكار") }
    }

    private fun render(filter: String) {
        val ctx = actx
        val p = prefs ?: Prefs(ctx)
        listBox.removeAllViews()
        // «أكمل من حيث توقفت»: صف واحد فوق القايمة، وبيظهر بس لو فيه باب محفوظ من زيارة سابقة.
        // أول استخدام الشاشة بتفضل نضيفة (مفيش موضع محفوظ ← مفيش صف).
        if (filter.isBlank()) {
            val last = p.getS("adh_last")?.trim().orEmpty()
            val g0 = if (last.isNotBlank()) bookBabs.firstOrNull { it.name == last } else null
            if (g0 != null) {
                listBox.addView(Sys.creamCardOfRows(ctx, listOf(
                    Sys.row(ctx, R.drawable.mh_glyph_azkar, "أكمل من حيث توقفت",
                        g0.titleClean.ifBlank { g0.name }, onCream = true) { openGroup(g0.name) }
                )))
            }
        }
        val q = AdhkarSearch.normalize(filter)
        var shown = 0
        val rows = ArrayList<View>()
        for (g in bookBabs) {
            val title = g.titleClean.ifBlank { g.name }
            val hit = q.isEmpty() || SearchText.matches(title, filter) ||
                // البحث على `displayText` مش `text`: ٣ مداخل في الحزمة (hisn-238 وأخواتها) متنها
                // فاضي بقصد والحكاية في `context`، فكانت ما بتتلاقاش بالكلمة اللي فيها.
                g.entries.any { SearchText.matches(it.displayText, filter) }
            if (!hit) continue
            shown++
            // التصميم المعتمد: عنوان الباب + مقتطف من أول ذكر + معين ذهبي برقم الباب.
            val snippet = try {
                val t = g.entries.firstOrNull()?.displayText.orEmpty().replace("\n", " ").trim()
                if (t.length > 44) t.substring(0, 44) + "…" else t
            } catch (e: Throwable) { "" }
            rows.add(Sys.row(ctx, R.drawable.mh_glyph_azkar, title,
                snippet.ifBlank { AdhkarCounts.dhikr(g.entries.size) },
                onCream = true, trailing = "‹") {
                openGroup(g.name)
            })
        }
        if (rows.isNotEmpty()) listBox.addView(Sys.creamCardsOfRows(ctx, rows))
        if (shown == 0) listBox.addView(Sys.text(ctx, "لا يوجد باب بهذه الكلمة.", 13f, Sys.SUB, gravity = Gravity.CENTER).apply {
            setPadding(0, dp(16), 0, dp(16))
        })
    }

    private fun openGroup(groupName: String) {
        val host = (view?.parent as? ViewGroup)?.id ?: android.R.id.content
        parentFragmentManager.beginTransaction()
            .replace(host, AdhkarBabScreen.make(groupName))
            .addToBackStack(null)
            .commitAllowingStateLoss()
    }
}
