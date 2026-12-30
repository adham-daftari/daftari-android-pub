package com.daftari.app.ui.design

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.prayer.PrayerFragment
import com.daftari.app.tools.QiblaMath
import com.daftari.app.tools.QiblaScreen
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Native implementation of the dial reference; the actual times and qibla use the existing engines. */
class AstrolabePrayerPanel : Fragment() {
    companion object {
        fun open(prayer: Boolean) = AstrolabePrayerPanel().apply { arguments = Bundle().apply { putBoolean("prayer",prayer) } }
        const val NAVY = 0xFF0A1224.toInt()
        // ٢٨ ديسمبر ٢٠٢٦ — بقى بيشاور على التوكن المسجّل `c_page_mushaf` بدل قيمة حرفية.
        val PAPER = DesignTokens.PAGE_MUSHAF
        const val INK = 0xFF173B34.toInt()
        const val GOLD = 0xFFC9A328.toInt()
    }
    val isPrayer get() = arguments?.getBoolean("prayer") == true
    private var updateView: (() -> Unit)? = null
    /** صلوات اليوم المعلّمة في قاعدة البيانات — مصدر العدّاد. */
    private var doneKeys: Set<String> = emptySet()
    private var doneLoaded = false
    /** فشل قراءة السجل — بيتعرض على الشاشة، مش بيتخبّى في اللوج. */
    private var readFailed = false
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val refresh = object : Runnable { override fun run() {
        updateView?.invoke()
        // ١٥ ديسمبر ٢٠٢٦: لو السجل ما وصلش، بنعيد المحاولة مع كل نبضة (٣٠ ثانية) بدل ما نستنى
        // المستخدم يخرج ويرجع. محاولة واحدة كل ٣٠ ثانية، مش حلقة.
        if (!doneLoaded) loadDone()
        handler.postDelayed(this,30_000)
    } }
    override fun onResume() { super.onResume(); handler.post(refresh); loadDone() }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) { super.onViewCreated(view, savedInstanceState); loadDone() }
    override fun onPause() { handler.removeCallbacks(refresh); super.onPause() }
    override fun onDestroyView() { updateView=null; super.onDestroyView() }
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
    private fun cardBg(color:Int)=GradientDrawable().apply{setColor(color); cornerRadius=dp(17).toFloat(); setStroke(dp(1),ScopedPalette.GOLD)}
    private fun label(t:String,sp:Float,color:Int,bold:Boolean=false)=TextView(requireContext()).apply{
        text=t;textSize=sp;setTextColor(color);gravity=Gravity.CENTER
        typeface=resources.getFont(if(bold) R.font.amiri_bold else R.font.amiri)
        setPadding(dp(3),dp(2),dp(3),dp(2))
    }
    private fun go(f:Fragment) { (activity as? com.daftari.app.MainActivity)?.openUnit(f) }
    override fun onCreateView(i:LayoutInflater,v:ViewGroup?,b:Bundle?):View {
        val c=requireContext();val prefs=Prefs(c)
        val col=LinearLayout(c).apply{orientation=LinearLayout.VERTICAL;layoutDirection=View.LAYOUT_DIRECTION_RTL;setPadding(dp(17),dp(10),dp(17),dp(16));background=cardBg(ScopedPalette.NAVY)}
        fun add(v:View, margin:Int=6){col.addView(v,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(margin)})}
        // ٢٣ ديسمبر ٢٠٢٦ — الوضع المبسّط (`s581_simple`) بيقراه الرئيسية: أزرار أكبر وإحصاءات مخفية.
        // المدى معلن في `Sys581`: الرئيسية بس. مش «وضع مبسّط» عام.
        val simple=prefs.simpleMode
        fun action(text:String,f:()->Unit)=label(text,if(simple) 19f else 16f,ScopedPalette.CREAM,true).apply{minHeight=dp(48);background=cardBg(ScopedPalette.EMERALD);isClickable=true;isFocusable=true;setOnClickListener{f()}}
        add(label(if(isPrayer) "الصلاة" else "دفتري",31f,ScopedPalette.CREAM,true),0)
        val hasCity=prefs.locationSet
        val subtitle=label("",15f,ScopedPalette.CREAM);add(subtitle,1)
        // P1 #١٥ — التحذير **فوق المواقيت** مش في آخر الشاشة: لو المنبّهات الدقيقة مقفولة،
        // الأذان ممكن يتأخر أو ما يضربش. المستخدم لازم يشوف ده قبل ما يقرا الأرقام.
        // الكارت مبني دايمًا وبيتخبّى/بيظهر من updateView — مش مرة واحدة وقت البناء.
        // ١٥ ديسمبر ٢٠٢٦: لو بنيناه شرطي، المستخدم يفعّل الصلاحية ويرجع والكارت يفضل بيقول له
        // إن المنبّهات مقفولة — التطبيق يكدب عليه بعد ما صلّح المشكلة بنفسه.
        val alarmCard=label("المنبّهات الدقيقة مقفولة — الأذان ممكن يتأخر. اضغط للسماح",13f,ScopedPalette.CREAM,true).apply{
            minHeight=dp(48);background=cardBg(ScopedPalette.EMERALD);isClickable=true;isFocusable=true
            setOnClickListener{
                try{
                    val i=com.daftari.app.prayer.AlarmGuard.requestIntent(c)
                    if(i!=null) c.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    else c.startActivity(android.content.Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }catch(e:Throwable){
                    com.daftari.app.CrashGuard.log(e)
                    try{c.startActivity(android.content.Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))}catch(e2:Throwable){com.daftari.app.CrashGuard.log(e2)}
                }
            }
        }
        // تمييز بين حالتين مختلفتين: «المنبّه موجود بس متأخر» و«المنبّه مش موجود خالص».
        if(com.daftari.app.prayer.AlarmGuard.hardFailed(c)){
            alarmCard.text="المنبّه ما اتسجّلش خالص — افتح إعدادات المنبّهات واسمح بها. اضغط هنا"
            alarmCard.background=cardBg(ScopedPalette.NAVY)
        }
        alarmCard.visibility=if(com.daftari.app.prayer.AlarmGuard.canExact(c) && !com.daftari.app.prayer.AlarmGuard.hardFailed(c)) View.GONE else View.VISIBLE
        add(alarmCard,4)
        // آخر حالة مقروءة — عشان نعرف لحظة ما الصلاحية تتفعّل، فنسجّل المواقيت من جديد.
        var wasBlocked=com.daftari.app.prayer.AlarmGuard.blocked(c)
        val dial=Dial(c,isPrayer,!hasCity);add(dial,10)
        val timeCard=LinearLayout(c).apply{orientation=LinearLayout.VERTICAL;background=cardBg(ScopedPalette.CREAM);setPadding(dp(8),dp(8),dp(8),dp(8))}
        val next=label("",21f,ScopedPalette.NAVY,true)
        // ١٥ ديسمبر ٢٠٢٦ — الشاشة دي هي الرئيسية اللي المستخدم بيفتحها (MainActivity:114/119/317)،
        // فالتسجيل لازم يكون هنا: كل صلاة صف بيتداس عليه ويسجّل، والشروق صف عرض بس (مش صلاة).
        val countLabel=label("",14f,ScopedPalette.NAVY).apply{ maxLines=1; ellipsize=null }
        val rowsBox=LinearLayout(c).apply{orientation=LinearLayout.VERTICAL}
        // قرار المالك ١٥ ديسمبر ٢٠٢٦: **المواقيت تظهر دايمًا**، والسطر بيقول إنها افتراضية لو
        // مفيش مدينة، والزرار بيوديه يحددها. قبل كده كانت الشاشة بتخفي المواقيت لما مفيش مدينة،
        // بينما المنبّهات بتشتغل على المدينة الافتراضية — فالمستخدم يسمع أذان لميعاد مش شايفه.
        if(!hasCity){
            timeCard.addView(label("المواقيت دي افتراضية — مش موقعك",14f,ScopedPalette.NAVY,true))
            timeCard.addView(label("حدد مدينتك عشان المواقيت تبقى لموقعك انت.",13f,ScopedPalette.NAVY))
            timeCard.addView(action("حدد مدينتك"){go(com.daftari.app.prayer.LocationScreen())})
        }
        timeCard.addView(label("الصلاة القادمة",14f,ScopedPalette.NAVY));timeCard.addView(next);timeCard.addView(countLabel);timeCard.addView(rowsBox)
        add(timeCard,15)
        val stat=label("",15f,ScopedPalette.CREAM).apply{background=cardBg(ScopedPalette.EMERALD);setPadding(dp(9),dp(6),dp(9),dp(6))}
        // بلا مدينة: زر فعل ظاهر فوق الشريط الخبري، عشان المستخدم يعرف يعمل إيه.
        add(stat,11)
        // قرار المستخدم ١٥ ديسمبر ٢٠٢٦: «سجّل الصلاة» ظاهر على الرئيسية. الهدف بيتحسب وقت الضغط
        // (آخر صلاة دخل وقتها) عشان ما يسجّلش صلاة لسه ما جاتش، والزرار ما يبقاش قديم.
        if(hasCity) add(action("سجّل الصلاة"){
            val due=lastDuePrayer(prefs)
            if(due==null) com.daftari.app.tools.T.toast(c,"لسه ما دخلش وقت صلاة النهاردة") else logPrayer(due)
        },8)
        if(isPrayer){add(action("إعدادات الصلاة والمواقيت"){go(PrayerFragment())});if(hasCity)add(action("بوصلة القبلة"){go(QiblaScreen())})}
        else {add(action("الصلاة والقبلة"){go(open(true))});add(action("أدوات الرئيسية"){go(com.daftari.app.ui.home.MoslayHomeFragment())});add(action("الحفظ والمراجعة والختمة"){go(com.daftari.app.hifz.PracticeScreen.open(0))})}
        // (تحذير المنبّهات الدقيقة انتقل فوق المواقيت — شوف أول الشاشة.)
        updateView={
            // إعادة تقييم الصلاحية في كل تحديث (والتحديث بيتنادى في onResume وكل ٣٠ ثانية):
            // الكارت يختفي فورًا لو المستخدم فعّلها، والمواقيت اللي فشلت وهي مقفولة تتسجّل من جديد.
            val blockedNow=com.daftari.app.prayer.AlarmGuard.blocked(c)
            val hard=com.daftari.app.prayer.AlarmGuard.hardFailed(c)
            alarmCard.text=if(hard) "المنبّه ما اتسجّلش خالص — افتح إعدادات المنبّهات واسمح بها. اضغط هنا"
                else "المنبّهات الدقيقة مقفولة — الأذان ممكن يتأخر. اضغط للسماح"
            alarmCard.background=cardBg(if(hard) ScopedPalette.NAVY else ScopedPalette.EMERALD)
            alarmCard.visibility=if(blockedNow || hard) View.VISIBLE else View.GONE
            if(wasBlocked && !blockedNow){
                wasBlocked=false
                prefs.exactAlarmBlocked=false
                try{com.daftari.app.prayer.AdhanScheduler.reschedule(c)}catch(e:Throwable){com.daftari.app.CrashGuard.log(e)}
            }
            val zone=PrayerEngine.zoneOf(prefs);val now=ZonedDateTime.now(zone);val date=now.toLocalDate()
            subtitle.text="${U.weekday(date)} ${U.hijri(date,U.arabicMode)}" + (if(prefs.locationSet) " · ${prefs.cityName}" else " · لم تحدد مدينتك") // digits-ok: التاريخ على U.hijri/U.weekday
            if(!prefs.locationSet) stat.text=""
            // المواقيت بتتحسب وتتعرض دايمًا — بمدينة المستخدم لو موجودة، وبالافتراضي غير كده،
            // والسطر فوق بيقول له أي حالة هو فيها.
            if(true){
            val t=PrayerEngine.timesFor(prefs,date);val tomorrow=PrayerEngine.timesFor(prefs,date.plusDays(1));val fmt=DateTimeFormatter.ofPattern("HH:mm",Locale.ROOT)
            fun effective(name:String,d:Date)= if(name=="الشروق")d else PrayerEngine.dateWithOffset(prefs,name,d)
            fun time(d:Date)=U.digits(fmt.format(d.toInstant().atZone(zone)))
            val nc=(listOf(t,tomorrow).flatMap { m -> PrayerEngine.FIVE.mapNotNull { n -> m[n]?.let{n to effective(n,it)} } }).firstOrNull{it.second.toInstant().isAfter(now.toInstant())}
            next.text=nc?.let { val mins=(it.second.time-now.toInstant().toEpochMilli()).coerceAtLeast(0)/60_000
                // ٢٠ ديسمبر ٢٠٢٦ — الكارت بيجيب الصلاة القادمة من النهاردة **أو بكرة**، والسطر
                // تحت بيعرض مواقيت النهاردة. فوقت الفجر كان بيبان ٠٥:١٤ فوق و٠٥:١٣ تحت (فرق
                // دقيقة بين فجر بكرة وفجر النهاردة) — رقمين لنفس الاسم في شاشة واحدة.
                val tomorrow = it.second.toInstant().atZone(zone).toLocalDate() != date
                "${it.first}" + (if (tomorrow) " (بكرة)" else "") + " · ${time(it.second)}\n" + "بعد " + U.digits("${mins/60}") + " س " + U.digits("${mins%60}") + " د" } ?: "الموعد غير متاح" // digits-ok: الوقت على U.digits جوه time() والعدّاد على U.digits
            // ١٥ ديسمبر ٢٠٢٦: السطر ده كان بيطول (اسم المدينة + «بتوقيت جهازك») فيتقصّ بنقاط.
            // بقى قصير وثابت الطول: العدّاد بس، والمدينة مكانها سطر العنوان فوق. ومفيش «…»:
            // قبل ما السجل يوصل بنكتب شرطة، مش صفر ومش نقاط.
            // ١٥ ديسمبر ٢٠٢٦: فشل القراءة بيتقال. قبل كده كان بيقع على «…» ويبان كأنه حالة عادية.
            countLabel.text=if(readFailed) "تعذّر قراءة السجل"
                // ٢٤ ديسمبر ٢٠٢٦ — **«5 / 0» مكانش عدّاد مقلوب، ده ترتيب bidi.** الرقمين
                // بيتقلبوا في السطر العربي فيطلع «٥ من ٠»: بسط أكبر من المقام، وكل مستخدم
                // بيشوفه أول ما يفتح التطبيق. العزل (U+2066 … U+2069) بيخلّي «٠ / ٥» زي ما هو.
                else "صلوات اليوم " + "\u2066" + (if(!doneLoaded) "—" else U.digits("${doneKeys.size}")) + " / " + U.digits("5") + "\u2069"
            rowsBox.removeAllViews()
            rowsBox.isClickable=false
            for(n in PrayerEngine.PRAYERS){
                val d0=t[n] ?: continue
                val isPrayer = n!="الشروق"
                val mark = if(isPrayer && doneKeys.contains(n)) "✓  " else ""
                // ١٥ ديسمبر ٢٠٢٦: الحاوية هي اللي بتستقبل اللمس (مش النص جواها)، وليها خلفية
                // خفيفة تبان قابلة للدوس — الصف كان TextView بلا أي أثر بصري، واللمس عليه ما كانش بيوصل.
                val box=LinearLayout(rowsBox.context).apply{
                    orientation=LinearLayout.HORIZONTAL; layoutDirection=View.LAYOUT_DIRECTION_RTL
                    gravity=Gravity.CENTER_VERTICAL; setPadding(dp(6),dp(4),dp(6),dp(4)); minimumHeight=dp(44)
                }
                val tv=label(mark+n+"   "+time(effective(n,d0)),if(simple) 19f else 15f,ScopedPalette.NAVY,isPrayer).apply{ isClickable=false; isFocusable=false }
                box.addView(tv, LinearLayout.LayoutParams(0,-2,1f))
                if(isPrayer){
                    box.isClickable=true; box.isFocusable=true
                    box.background=cardBg(ScopedPalette.CREAM)
                    box.setOnClickListener{ logPrayer(n) }
                }
                rowsBox.addView(box, LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(2)})
            }
            val sunrise=t["الشروق"];val sunset=t["المغرب"]
            if(sunrise!=null && sunset!=null && sunrise.before(sunset)) dial.update(now,sunrise,sunset,prefs.lat,prefs.lon)
            val bearing=QiblaMath.bearing(prefs.lat,prefs.lon);val dist=QiblaMath.distanceKm(prefs.lat,prefs.lon)
            // ٢٣ ديسمبر ٢٠٢٦ — في الوضع المبسّط الإحصاءات بتختفي (قرار الوالد: «يخفي الإحصاءات»).
            stat.text=if(simple) "" else if(isPrayer) "القبلة من الشمال الحقيقي " + com.daftari.app.U.digits("${bearing.roundToInt()}") + "° · للكعبة " + com.daftari.app.U.digits("${dist.roundToInt()}") + " كم" else if(sunrise!=null && sunset!=null) {
                val day=((sunset.time-sunrise.time)/60_000).coerceAtLeast(0)
                val mag=effective("المغرب",sunset).time
                val fajr=tomorrow["الفجر"]?.let{effective("الفجر",it).time}
                "طول النهار " + U.digits("${day/60}") + " س " + U.digits("${day%60}") + " د" + if(fajr!=null && fajr>mag) "\nمنتصف الليل ${time(Date(mag+(fajr-mag)/2))} · الثلث الأخير ${time(Date(mag+(fajr-mag)*2/3))}" else ""
            } else "طول النهار غير متاح"
            }
        }
        updateView?.invoke()
        return ScrollView(c).apply{
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); isFillViewport=true;setBackgroundColor(ScopedPalette.NAVY);addView(col)}
    }
    /** آخر صلاة دخل وقتها النهاردة — عشان التسجيل ما يسبقش الوقت. */
    private fun lastDuePrayer(prefs: Prefs): String? {
        val today = try { Seasons.today() } catch (e: Throwable) { LocalDate.now() }
        val t = try { PrayerEngine.timesFor(prefs, today) } catch (e: Throwable) { return null }
        val now = Date()
        var last: String? = null
        for (k in PrayerEngine.FIVE) {
            val d = t[k] ?: continue
            if (PrayerEngine.dateWithOffset(prefs, k, d).before(now)) last = k
        }
        return last
    }

    /** يسجّل صلاة اليوم ويعيد قراءة السجل عشان العدّاد يتحرك فورًا. */
    private fun logPrayer(prayer: String) {
        // ١٥ ديسمبر ٢٠٢٦: تغذية راجعة فورية — الصف بيتعلّم والعدّاد بيتحرك **قبل** أي حاجة تانية،
        // وقبل التحقق من الـcontext كمان: لو الـcontext ناقص أو القاعدة رمت، الدوس لازم يبان عمل حاجة.
        val before = doneKeys
        doneKeys = doneKeys + prayer
        try { updateView?.invoke() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        val ctx = context
        if (ctx == null) {
            doneKeys = before
            try { updateView?.invoke() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val today = try { Seasons.today() } catch (e: Throwable) { LocalDate.now() }
                withContext(Dispatchers.IO) {
                    com.daftari.app.data.AppDb.get(ctx).dao().savePrayerState(
                        com.daftari.app.data.PrayerState(today.toString(), prayer, true, "")
                    )
                }
                com.daftari.app.tools.T.logAction(ctx, "prayer_done")
                com.daftari.app.tools.T.toast(ctx, "سُجّلت " + prayer)
                loadDone()
            } catch (e: Throwable) {
                com.daftari.app.CrashGuard.log(e)
                doneKeys = before
                try { updateView?.invoke() } catch (e2: Throwable) { com.daftari.app.CrashGuard.log(e2) }
                com.daftari.app.tools.T.toast(ctx, "تعذّر التسجيل — حاول تاني")
            }
        }
    }

    /** يقرا صلوات اليوم من قاعدة البيانات ويحدّث الصفوف والعدّاد. */
    private fun loadDone() {
        val ctx = context ?: return
        if (!isAdded || view == null) return
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val today = try { Seasons.today() } catch (e: Throwable) { LocalDate.now() }
                val st = withContext(Dispatchers.IO) { com.daftari.app.data.AppDb.get(ctx).dao().prayerStates(today.toString()) }
                if (!isAdded) return@launch
                doneKeys = st.filter { it.done }.map { it.prayer }.toSet()
                doneLoaded = true
                readFailed = false
                try { updateView?.invoke() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            } catch (e: Throwable) {
                // ١٥ ديسمبر ٢٠٢٦: القراءة لو رمت، الفشل بيتقال على الشاشة — ما يبقاش «…» للأبد.
                com.daftari.app.CrashGuard.log(e)
                doneLoaded = false
                readFailed = true
                try { updateView?.invoke() } catch (e2: Throwable) { com.daftari.app.CrashGuard.log(e2) }
            }
        }
    }

    private class Dial(c:Context,val qibla:Boolean,val compact:Boolean=false):View(c){
        private val p=Paint(Paint.ANTI_ALIAS_FLAG)
        private var fraction:Float?=null
        private var bearing=0.0
        fun update(now:ZonedDateTime,rise:Date,set:Date,lat:Double,lon:Double){
            val f=(now.toInstant().toEpochMilli()-rise.time).toDouble()/(set.time-rise.time)
            fraction=f.toFloat().takeIf{it in 0f..1f};bearing=QiblaMath.bearing(lat,lon)
            contentDescription=if(qibla) "رسم لمسار النهار والقبلة من الشمال الحقيقي" else "رسم توضيحي لمسار النهار"
            invalidate()
        }
        override fun onMeasure(w:Int,h:Int){val ww=MeasureSpec.getSize(w);setMeasuredDimension(ww,minOf(ww,(resources.displayMetrics.density*(if(compact)224 else 332)).toInt()))}
        override fun onDraw(c:Canvas){
            val x=width/2f;val y=height/2f;val r=min(x,y)*.94f;if(r<=0)return
            p.style=Paint.Style.FILL;p.shader=RadialGradient(x-r*.15f,y-r*.18f,r*1.3f,intArrayOf(ScopedPalette.NAVY,ScopedPalette.NAVY,ScopedPalette.NAVY),null,Shader.TileMode.CLAMP);c.drawCircle(x,y,r,p);p.shader=null
            p.style=Paint.Style.STROKE;p.strokeWidth=max(1f,r*.011f);p.color=ScopedPalette.GOLD;c.drawCircle(x,y,r*.94f,p);c.drawCircle(x,y,r*.76f,p)
            for(n in 0 until 48){c.save();c.rotate(n*7.5f,x,y);c.drawLine(x,y-r*.93f,x,y-r*(if(n%4==0).87f else .90f),p);c.restore()}
            p.style=Paint.Style.FILL;p.color=ScopedPalette.CREAM;p.textAlign=Paint.Align.CENTER;p.textSize=r*.075f
            c.drawText("شمال",x,y-r*.78f,p);c.drawText("جنوب",x,y+r*.84f,p);c.drawText("شرق",x+r*.83f,y,p);c.drawText("غرب",x-r*.83f,y,p)
            fun px(f:Float)=x+r*.81f*(1f-2f*f)
            fun py(f:Float)=y-r*.46f*sin(PI*f).toFloat()
            val a=Path().apply{moveTo(px(0f),py(0f));for(n in 1..40){val f=n/40f;lineTo(px(f),py(f))}}
            p.style=Paint.Style.STROKE;p.color=ScopedPalette.GOLD;p.strokeWidth=r*.023f;c.drawPath(a,p);p.style=Paint.Style.FILL
            fraction?.let{p.color=ScopedPalette.EMERALD;c.drawCircle(px(it),py(it),r*.045f,p)}
            if(qibla){val rad=Math.toRadians(bearing);val qx=x+(sin(rad)*r*.73).toFloat();val qy=y-(cos(rad)*r*.73).toFloat();p.color=ScopedPalette.GOLD;p.strokeWidth=r*.014f;c.drawLine(x,y,qx,qy,p);c.drawCircle(qx,qy,r*.026f,p)}
            p.color=ScopedPalette.EMERALD;c.drawCircle(x,y,r*.015f,p)
        }
    }
}
