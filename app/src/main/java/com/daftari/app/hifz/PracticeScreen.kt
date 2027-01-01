package com.daftari.app.hifz

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.quran.MushafFragment
import com.daftari.app.quran.QuranDb
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import com.daftari.app.ui.design.Depth

/** Approved three-tab plan. The older tools remain accessible under prior tools. */
class PracticeScreen : Fragment() {
    companion object { fun open(tab: Int) = PracticeScreen().apply { arguments = Bundle().apply { putInt("tab", tab) } } }
    private lateinit var root: LinearLayout
    private lateinit var store: PracticeStore
    private var tab = 0
    private var revealed = false
    private var showWird = false
    // خمسة مقاطع في الجلسة الواحدة: جلسة قصيرة عشان المراجعة متتقلش على المستخدم.
    private val reviewLimit = 5
    private var reviewed = 0
    private var undo: String? = null
    private var note: String? = null
    // ١ يناير ٢٠٢٧ — **الألوان من `DesignTokens` مش مكتوبة بالإيد** (قرار Main).
    // كان ورقة `F9F8F2` وأخضر `144032` — أخضر كلون أساسي في تطبيق كحلي/ذهبي/كريمي،
    // يعني نظام ألوان تاني جوّه التطبيق.
    private val paper = com.daftari.app.ui.design.DesignTokens.CREAM
    private val green = com.daftari.app.ui.design.DesignTokens.GREEN
    private val ink = com.daftari.app.ui.design.DesignTokens.INK
    private val gold = com.daftari.app.ui.design.DesignTokens.GOLD
    private val muted = com.daftari.app.ui.design.DesignTokens.INK2

    override fun onCreateView(i: LayoutInflater, host: ViewGroup?, state: Bundle?): View {
        val c = requireContext()
        tab = state?.getInt("tab") ?: arguments?.getInt("tab") ?: 0
        store = PracticeStore(c)
        root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; setBackgroundColor(paper)
            // ضوء الصفحة والفينييت (١٨ ديسمبر ٢٠٢٦) — على الجذر، تحت كل العناصر.
            Depth.pageLight(this)
        }
        draw(); return root
    }
    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); out.putInt("tab", tab) }
    override fun onDestroyView() { store.close(); super.onDestroyView() }
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    /** المؤشر المرتّب: أطول بادئة معلّمة — بيتحسب من المجموعة، مش من المرآة. */
    private fun cursorPages() = com.daftari.app.library.KhatmaStore.prefix(com.daftari.app.library.KhatmaStore(requireContext()).donePages())
    // سقف على الحجم الفعلي بالـdp: عند ١٦٠٪ كان النص بيتقطع («المراج/عة») والشرائح بتطلع بره الكارت.
    private fun cap(size: Float, maxEffectiveDp: Float) = minOf(size, maxEffectiveDp / maxOf(1f, resources.configuration.fontScale))
    private fun id() = UUID.randomUUID().toString()
    private fun round(color: Int, radius: Int = 15, border: Int = 0) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); if (border != 0) setStroke(dp(1), border) }
    private fun label(textValue: String, size: Float = 15f, bold: Boolean = false, color: Int = ink) = TextView(requireContext()).apply {
        text = textValue; textSize = size; setTextColor(color); gravity = Gravity.START or Gravity.CENTER_VERTICAL
        typeface = resources.getFont(if (bold) R.font.cairo_bold else R.font.cairo); setPadding(0, dp(3), 0, dp(3))
    }
    private fun button(t: String, main: Boolean = false, size: Float = 14f, f: () -> Unit) = label(t, size, true, if (main) Color.WHITE else green).apply {
        minHeight = dp(48); gravity = Gravity.CENTER; background = round(if (main) green else Color.WHITE, 12, 0xFFD2DFD5.toInt())
        setPadding(dp(7), dp(5), dp(7), dp(5)); isClickable = true; isFocusable = true; setOnClickListener { safe(f) }
    }
    private fun safe(f: () -> Unit) { try { f() } catch (e: Exception) { CrashGuard.log(e); Toast.makeText(requireContext(), "تعذّر إتمام العملية. حاول مرة أخرى.", Toast.LENGTH_LONG).show() } }
    private fun row() = LinearLayout(requireContext()).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL }
    private fun add(c: LinearLayout, v: View, top: Int = 8) { c.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }) }
    private fun card(c: LinearLayout, title: String, dark: Boolean = false): LinearLayout {
        val box = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL; background = round(if (dark) green else Color.WHITE, 16, 0xFFD8E1D8.toInt()); setPadding(dp(14), dp(10), dp(14), dp(12)) }
        // السطح بياخد دور CARD بألوانه هو (أخضر/أبيض) — الطبقة بتضيف الظل والحافة المضيئة بس.
        if (!dark) Depth.raised(box, Depth.Role.CARD)
        box.addView(label(title, 15f, true, if (dark) 0xFFF8F1E0.toInt() else ink)); add(c, box, 11); return box
    }
    private fun lead(c: LinearLayout, big: String, detail: String, value: Int, total: Int) {
        c.addView(label(big, cap(23f, 26f), true, Color.WHITE)); c.addView(label(detail, 14f, false, 0xFFDEEBDF.toInt()))
        add(c, ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal).apply { max = total.coerceAtLeast(1); progress = value; progressTintList = ColorStateList.valueOf(gold) }, 5)
    }
    private fun draw() {
        root.removeAllViews()
        val header = row().apply { setPadding(dp(14),dp(5),dp(14),dp(4)) }
        header.addView(button("رجوع") { if (!parentFragmentManager.popBackStackImmediate()) (activity as? com.daftari.app.MainActivity)?.openDayTab() }, LinearLayout.LayoutParams(-2, -2))
        header.addView(label("القرآن / الحفظ والختمة", cap(17f, 19f), true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0,-2,1f))
        root.addView(header)
        val tabs = row().apply { setPadding(dp(12), 0, dp(12), dp(3)) }
        // سقف حجم: عند ١٦٠٪ النص كان بيتقطع («المراج/عة»). السقف بيخلي الكلمة تفضل كاملة.
        // قاعدة عرض زي شريط التنقّل: سقف = ٠٫٢١ × عرض التبويب (مش رقم ثابت) — «المراجعة» عرضها ٣٫٥٦×الحجم.
        val tabWidthDp = (resources.displayMetrics.widthPixels / resources.displayMetrics.density - 24f - 8f) / 3f
        val tabSize = minOf(14f, 0.21f * tabWidthDp / maxOf(1f, resources.configuration.fontScale))
        // ١ يناير ٢٠٢٧ — «التعليم» ← «التلقين» (قرار Main): التلقين = الشيخ يقرأ والطالب يردّد،
        // والتسميع = الطالب يقرأ، والمراجعة = يعيد. «التعليم» كانت عامة أوي.
        listOf("الخطة", "المراجعة", "التلقين").forEachIndexed { n, text ->
            tabs.addView(button(text, tab == n, tabSize) { tab = n; note = null; draw() }.apply { maxLines = 1; minHeight = dp(48); minimumHeight = dp(48) },
                LinearLayout.LayoutParams(0,-2,1f).apply { marginEnd = dp(4) })
        }
        root.addView(tabs)
        val col = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14),dp(2),dp(14),dp(96)) }
        root.addView(ScrollView(requireContext()).apply { isFillViewport = true; addView(col) }, LinearLayout.LayoutParams(-1,0,1f))
        try {
            note?.let { add(col,label(it,14f,true,muted)); undo?.let { key -> add(col,button("تراجع") { note = if (store.undo(id(),key)) "تم التراجع." else "لم يعد ممكنًا التراجع عن هذه الخطوة."; undo = null; draw() }) } }
            when(tab) { 1 -> review(col); 2 -> read(col); else -> plan(col) }
        } catch (e: Exception) {
            CrashGuard.log(e)
            // «حاول مرة أخرى» على خطأ حتمي بيعيد نفس الخطأ للأبد. الطريق للخروج: شاشة الحفظ نفسها.
            add(col,label("تعذّر عرض الحالة المحفوظة."))
            add(col,label("لو تكرر ذلك، افتح أدوات الحفظ وابدأ خطة جديدة — لن يُمسح شيء مما ثبت."))
            add(col,button("عرض أدوات الحفظ السابقة",true) { push(HifzFragment()) })
        }
    }
    private fun plan(col: LinearLayout) {
        val p = store.plan()
        if (p == null) {
            val c = card(col,"خطة الحفظ")
            c.addView(label("اختر سورة وحدد عدد الآيات الجديدة في اليوم."))
            add(c,button("اختر سورة",true) { choosePlan() })
            add(col,button("عرض أدوات الحفظ السابقة") { push(HifzFragment()) })
            return
        }
        val today = requireNotNull(store.planDay()); val left = store.planRemaining()
        val text = QuranDb.ayahs(requireContext(),p.sura).toMap()
        // الخطة المحفوظة ممكن تشاور على آية مش في النص (نسخة مصحف اتغيّرت، أو خطة من إصدار أقدم).
        // قبل كده كان `check(...)` بيرمي، والـcatch العام بيرسم «حاول مرة أخرى» اللي بيعيد نفس الخطأ للأبد.
        if (text.isEmpty() || left.any { it.ayah !in text }) {
            val bad = card(col,"خطة الحفظ")
            bad.addView(label("خطة الحفظ المحفوظة فيها آية مش موجودة في نص المصحف، فمش ممكن نعرضها."))
            bad.addView(label("الخطة محفوظة على جهازك ومفيش حاجة اتمسحت. اختيار خطة جديدة بيستبدلها."))
            add(bad,button("اختر خطة جديدة",true) { choosePlan() })
            add(col,button("عرض أدوات الحفظ السابقة") { push(HifzFragment()) })
            return
        }
        val total = text.size; val done = total - left.size
        val hero = card(col,"خطة الحفظ",true)
        lead(hero,"سورة ${QuranDb.SURA_NAMES[p.sura-1]}","${ar(done)} من ${ar(total)} آية · ${ar(p.target)} آيات جديدة في اليوم", done,total)
        val c = card(col,"ورد اليوم")
        if (today.pending.isEmpty()) c.addView(label(if (left.isEmpty()) "اكتملت الخطة." else "اكتمل ورد اليوم."))
        else {
            c.addView(label(refRange(today.pending),21f,true))
            c.addView(label("أكمل من أول آية لم تثبتها.",13f,false,muted))
            if (!showWird) add(c,button("ابدأ الحفظ",true) { showWird = true; draw() }) else {
                today.pending.forEach { a -> c.addView(label("آية ${ar(a.ayah)}",13f,true)); c.addView(verse(requireNotNull(text[a.ayah]))) }
                add(c,button("ثبّت الآيات",true) {
                    val names = today.pending.mapIndexed { n,a -> "حتى الآية ${ar(a.ayah)} (${ar(n+1)})" }.toTypedArray()
                    AlertDialog.Builder(requireContext()).setTitle("أي آيات ثبّتّ؟").setItems(names) { _, n -> safe {
                        if (store.memorize(id(),p.id,today.date,today.pending.take(n+1))) { note="سُجّل تقدمك."; undo=null }
                        showWird = false; draw()
                    } }.setNegativeButton("إلغاء",null).show()
                })
            }
        }
        if (left.isNotEmpty()) {
            val future = card(col,"الأيام التالية")
            val steps=PracticeRules.estimateWorkDays(left.size,p.target,today.pending.size)
            future.addView(label("الإكمال المتوقع: " + com.daftari.app.U.gregorian(today.date.plusDays((steps-1).toLong()), com.daftari.app.U.arabicMode),13f,false,muted))
            left.drop(today.pending.size).chunked(p.target).take(2).forEachIndexed { n, refs -> future.addView(label("${ar(today.date.plusDays((n+1).toLong()))} · ${refRange(refs)}")) }
        }
        add(col,button("تعديل الهدف") { number("عدد الآيات في اليوم",p.target,286) { n -> store.changeTarget(id(),n); note="الهدف الجديد يبدأ من الورد التالي."; undo=null; draw() } })
        add(col,button("خطة لسورة أخرى") { choosePlan() })
        add(col,button("عرض أدوات الحفظ السابقة") { push(HifzFragment()) })
    }
    /** كل رقم في الشاشة بيمر من هنا — نفس قاعدة الأرقام في باقي التطبيق (٢٠٢٦-١٢-١٣ ٠١:٤٠). */
    private fun ar(v: Any): String = // digits-ok: wrapper بيفوّض لـU.digits وبيقرا false
        com.daftari.app.U.digits("$v")

    private fun refRange(list: List<PracticeStore.Ref>) = if (list.size == 1) "الآية ${ar(list.first().ayah)}" else "الآيات ${ar(list.first().ayah)} إلى ${ar(list.last().ayah)}"
    private fun choosePlan() {
        AlertDialog.Builder(requireContext()).setTitle("اختر سورة").setItems(QuranDb.SURA_NAMES) { _, i -> safe {
            val refs = QuranDb.ayahs(requireContext(),i+1).map { PracticeStore.Ref(i+1,it.first) }
            if (refs.isEmpty()) { Toast.makeText(requireContext(), "نص السورة مش متاح على الجهاز.", Toast.LENGTH_LONG).show(); return@safe }
            number("آيات جديدة في اليوم",minOf(3,refs.size),refs.size) { n ->
                AlertDialog.Builder(requireContext()).setTitle("سورة ${QuranDb.SURA_NAMES[i]}").setMessage("الهدف ${ar(n)} آيات في اليوم. الآيات المثبتة سابقًا تظل محفوظة.") // digits-ok: الرقم على ar() اللي بيفوّض لـU.digits
                    .setPositiveButton("ابدأ الخطة") { _, _ -> safe { store.startPlan(id(),i+1,n,ZoneId.systemDefault(),refs); showWird=false; note=null; undo=null; draw() } }
                    .setNegativeButton("إلغاء",null).show()
            }
        } }.setNegativeButton("إلغاء",null).show()
    }
    private fun review(col: LinearLayout) {
        val due = store.dueReviews()
        // كارت البيانات بيتشال لما مفيش بيانات (قرار ٢٠٢٦-١٢-١٣ ٠٢:١٣): شريط صفر + «٠ مقاطع»
        // بيقول للمستخدم إن فيه حاجة مستحقة وهي مش موجودة. الحالة الفارغة بتحل محله.
        if (due.isEmpty()) {
            // «لا شيء ينتظرك اليوم» + أقرب موعد محسوب من البيانات (ومفيش موعد = بنقول كده).
            add(col, label("لا شيء ينتظرك اليوم", cap(21f, 26f), true))
            val nd = store.nextDue()
            add(col, label(if (nd == null) "لا موعد مراجعة قادم مسجَّل بعد."
                           else "أقرب موعد: " + com.daftari.app.U.gregorian(nd, com.daftari.app.U.arabicMode) + "."))
            return
        }
        val c = card(col,"مراجعة اليوم",true)
        lead(c,"${ar(due.size)} مقاطع مستحقة","تقييم ذاتي بعد كشف النص",reviewed,reviewLimit)
        if (reviewed >= reviewLimit) {
            add(col,label("انتهت الجلسة. المقاطع الباقية محفوظة.")); add(col,button("ابدأ جلسة أخرى",true) { reviewed=0; draw() }); return
        }
        val target=due.first(); val ref=target.ref
        val text = card(col,"سورة ${QuranDb.SURA_NAMES[ref.sura-1]} · آية ${ar(ref.ayah)}") // digits-ok: الرقم على ar() اللي بيفوّض لـU.digits
        if (!revealed) {
            text.addView(label("الآية مخفية للتسميع",21f,true)); text.addView(label("سمّع لنفسك، وبعدها اكشف الآية.",14f,false,muted))
            add(col,button("أظهر الآية",true) { revealed=true; draw() })
        } else {
            val item=QuranDb.ayahs(requireContext(),ref.sura).firstOrNull { it.first==ref.ayah }?.second
            if (item == null) { text.addView(label("تعذّر قراءة الآية من مصدر المصحف.")); return }
            text.addView(verse(item)); val panel=card(col,"تقييم التسميع")
            PracticeRules.Rating.values().forEach { r -> add(panel,button(r.label) {
                val action=id(); val updated=store.rate(action,ref,r)
                if(updated!=null) { undo=action; note="المراجعة التالية: " + com.daftari.app.U.gregorian(updated.due, com.daftari.app.U.arabicMode); reviewed++ }
                revealed=false; draw()
            }) }
        }
        add(col,button("أجّل المقطع إلى الغد") { store.rate(id(),ref,null); revealed=false; note="أُجّل المقطع من غير تقييم."; undo=null; reviewed++; draw() })
    }
    private fun read(col: LinearLayout) {
        val edition=PracticeEdition.load(requireContext()); val r=store.reading()
        if(r==null) {
            val c=card(col,"خطة الختمة"); c.addView(label("حدد مدة للختمة بالصفحات."))
            // شرائح ٣٠/٦٠/٩٠ (قرار ٢٠٢٦-١٢-١٣ ٠١:٤٤) + إدخال حر لمن عنده مدة تانية.
            // صف واحد: معيار المصمم — ٣×(٢.٩٣×١٥+٢٠) + فاصلين ٨ = ٢٠٨dp من ٢٨٨dp الداخلية للكارت.
            val seg=LinearLayout(requireContext()).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            for (d in listOf(30,60,90)) seg.addView(button(ar(d)+" يومًا", false, cap(14f, 15f)) { setDeadline(edition,null,d) }.apply { maxLines = 1 },
                LinearLayout.LayoutParams(0,-2,1f).apply { marginEnd=(4*resources.displayMetrics.density).toInt() })
            c.addView(seg)
            // «مدة أخرى» سطر رابط هادي مش زر أساسي (قرار ٢٠٢٦-١٢-١٣ ٠٢:١٨): الزر الغامق بعرض الشاشة
            // كان بيقرا كفعل أساسي، والفعل الأساسي هنا بدء الختمة. وشريحة رابعة في الصف كسرت
            // «٣٠ يومًا» على ١٦٠٪ (التست أثبتها)، فبقت رابطًا تحت الصف.
            c.addView(TextView(requireContext()).apply {
                text = "مدة أخرى"; textSize = cap(14f, 15f); setTextColor(muted)
                gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
                paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
                minHeight = dp(48); setPadding(dp(4), dp(6), dp(4), dp(6))
                isClickable = true; isFocusable = true
                setOnClickListener { safe { deadline(edition, null) } }
            })
            return
        }
        if (r.edition!=edition.id) { add(col,label("طبعة المصحف مختلفة. لم يتغيّر تقدم ختمتك المحفوظ.")); return }
        val done=com.daftari.app.library.KhatmaStore(requireContext()).donePages()
        val cursor=cursorPages()
        val rday=requireNotNull(store.readingDay(edition)); val remaining=edition.pages-done.size
        val days=PracticeRules.daysLeft(rday.date,r.end); val c=card(col,"خطة الختمة",true)
        lead(c,"${ar(done.size)} من ${ar(edition.pages)} صفحة","اليوم ${ar(ChronoUnit.DAYS.between(r.start,rday.date)+1)} · ${ar(remaining)} صفحة متبقية",done.size,edition.pages)
        if(remaining==0) add(col,label("الختمة اكتملت",21f,true))
        else if(days==0) add(col,label("انتهت المدة. اختر موعدًا جديدًا من غير بدء من جديد."))
        else {
            val panel=card(col,"ورد القراءة اليوم")
            panel.addView(label(if(rday.pending.isEmpty()) "لا صفحات متبقية من ورد اليوم." else "الصفحات ${ar(rday.pending.first())} إلى ${ar(rday.pending.last())}",21f,true))
            panel.addView(label("فتح الصفحة وحده لا يُسجّل القراءة.",13f,false,muted))
            add(panel,button("افتح الصفحة ${ar(cursor+1)}",true) { push(MushafFragment.new(cursor+1)) })
            add(panel,button("تأكيد آخر صفحة مقروءة") { number("آخر صفحة قرأتها بالترتيب من ${ar(cursor+1)}",rday.pending.lastOrNull() ?: cursor+1,edition.pages,cursor+1) { pg ->
                val action=id(); if (store.confirmReading(action,edition,cursor,pg)) { undo=action; note="تم تأكيد الصفحات ${ar(cursor+1)} إلى ${ar(pg)}." }; draw()
            } })
            val future=card(col,"الأيام التالية")
            val start=maxOf(cursor,rday.original.lastOrNull() ?: cursor)
            var pos=start
            for(n in 1..minOf(2,days-1)) { val q=PracticeRules.quota(edition.pages-start,days-1,n); future.addView(label(if(q==0) "${ar(rday.date.plusDays(n.toLong()))} · لا ورد" else "${ar(rday.date.plusDays(n.toLong()))} · الصفحات ${ar(pos+1)} إلى ${ar(pos+q)}")); pos+=q }
        }
        if(remaining>0) add(col,button("تعديل موعد الختمة") { deadline(edition,r) })
        add(col,button("ختمة عند فتح القفل") { push(com.daftari.app.quran.KhatmaFragment()) })
        add(col,button("عرض سجل التلقين السابق") { push(com.daftari.app.tools.KhatmaScreen()) })
    }
    /** معاينة الحفظ لمدة [n] يومًا — و«آخر يوم» محسوب من نفس دالة التوزيع (مش رقم مكتوب). */
    private fun setDeadline(edition: PracticeEdition, r: PracticeStore.Reading?, n: Int) {
        val remaining=edition.pages-cursorPages()
        val first=PracticeRules.quota(remaining,n,1)
        val last=PracticeRules.quota(remaining,n,n)
        AlertDialog.Builder(requireContext()).setTitle("معاينة موعد الختمة")
            .setMessage("${ar(remaining)} صفحة متبقية على ${ar(n)} يومًا.\n" +
                "كل يوم ${ar(first)} صفحة · آخر يوم ${ar(last)} صفحة.\n" +
                "تقدمك المؤكد لا يتغير.")
            .setPositiveButton("احفظ الموعد") { _, _ -> safe { store.setDeadline(id(),edition,ZoneId.systemDefault(),n); note=null; undo=null; draw() } }
            .setNegativeButton("إلغاء",null).show()
    }

    private fun deadline(edition: PracticeEdition,r: PracticeStore.Reading?) = number("عدد الأيام، شاملًا اليوم",30,3650) { n ->
        val remaining=edition.pages-cursorPages(); val first=PracticeRules.quota(remaining,n,1)
        AlertDialog.Builder(requireContext()).setTitle("معاينة موعد الختمة").setMessage("${ar(remaining)} صفحة متبقية على ${ar(n)} يومًا. ورد اليوم ${ar(first)} صفحة. تقدمك المؤكد لا يتغير.")
            .setPositiveButton("احفظ الموعد") { _, _ -> safe { store.setDeadline(id(),edition,ZoneId.systemDefault(),n); note=null; undo=null; draw() } }.setNegativeButton("إلغاء",null).show()
    }
    private fun number(title: String,value: Int,max: Int,min: Int=1, cb: (Int)->Unit) {
        val input=EditText(requireContext()).apply { inputType=InputType.TYPE_CLASS_NUMBER; setText(value.toString()); selectAll() }
        val d=AlertDialog.Builder(requireContext()).setTitle(title).setView(input).setNegativeButton("إلغاء",null).setPositiveButton("متابعة",null).create()
        d.setOnShowListener { d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val n=input.text.toString().toIntOrNull()
            if(n==null || n !in min..max) input.error="اكتب عددًا من $min إلى $max" else { d.dismiss(); safe { cb(n) } }
        } }; d.show()
    }
    private fun verse(value: String) = label(value,28f).apply { typeface=resources.getFont(R.font.amiri); includeFontPadding=true; setLineSpacing(0f,1.35f) }
    private fun push(f: Fragment) { parentFragmentManager.beginTransaction().replace(R.id.container,f).addToBackStack(null).commit() }
}
