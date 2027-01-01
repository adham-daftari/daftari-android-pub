package com.daftari.app.prayer

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.databinding.FragmentPrayerBinding
import com.daftari.app.databinding.ItemPrayerTimeBinding
import java.time.LocalDate
import com.daftari.app.ui.design.Depth

class PrayerFragment : Fragment() {
    private var _b: FragmentPrayerBinding? = null
    private val b get() = _b!!
    private lateinit var prefs: Prefs
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable { override fun run() { updateCountdown(); handler.postDelayed(this, 20000) } }
    private var todayTimes: Map<String, java.util.Date> = emptyMap()

    /** نص زرار المدينة الأصلي من الـlayout — بنرجّعه لما الموقع يتحدد. */
    private var pickCityLabel: CharSequence? = null
    private val locPerm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) locateByGps() else Toast.makeText(requireContext(), "بدون إذن الموقع، اختار مدينتك يدويًا", Toast.LENGTH_SHORT).show()
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentPrayerBinding.inflate(i, c, false); return b.root
    }
    override fun onViewCreated(v: View, s: Bundle?) {
        // طبقة العمق (١٧ ديسمبر ٢٠٢٦): إطار محفور حوالين الشاشة + كروت بتدرّج وحدّ ذهبي.
        Depth.attachFrame(v)
        Depth.deepenCards(v)
        prefs = Prefs(requireContext())
        b.rvTimes.layoutManager = LinearLayoutManager(requireContext())
        b.btnPickCity.setOnClickListener { pickCity() }
        b.btnGps.setOnClickListener {
            when {
                ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED -> locateByGps()
                else -> locPerm.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
        b.btnMethod.setOnClickListener { pickMethod() }
        b.btnMadhhab.setOnClickListener { pickMadhhab() }
        b.btnHighLat.setOnClickListener { pickHighLat() }
        b.btnOffsets.setOnClickListener { pickOffsets() }
        b.btnPreReminder.setOnClickListener { pickPreReminder() }
        b.btnPlus.setOnClickListener { parentFragmentManager.beginTransaction().replace(com.daftari.app.R.id.container, PrayerPlusFragment()).addToBackStack(null).commit() }
        // ٢٧ ديسمبر ٢٠٢٦ — **«سجّل الصلاة» انتقل من الرئيسية لشاشة الصلاة** (قرار الوالد:
        // الرئيسية للعرض في لمحة، مش للأزرار). و«إعدادات الإقامة» موجودة هنا أصلًا في
        // `btnPlus`، فمفيش حاجة اتشالت من غير بديل.
        addLogPrayerButton()
        b.btnBattery.setOnClickListener { batteryHelp() }
        refresh()
    }
    private fun refresh() {
        todayTimes = PrayerEngine.timesFor(prefs, LocalDate.now())
        // ١ يناير ٢٠٢٧ — كان `false`: الشاشة اللي المستخدم بيفتحها ٥ مرات في اليوم كانت
        // الأرقام فيها لاتينية («باقي 3 س 57 د» · «05:18» · «23 رجب 1448») وباقي التطبيق
        // عربي-هندي. القاعدة: كل رقم في نص ظاهر = عربي-هندي.
        val ar = true
        // ٢٤ ديسمبر ٢٠٢٦ — **مفيش صمت على موقع مش متحدد.** `Prefs.cityName` افتراضيها
        // «القاهرة»، و`Prefs` نفسه بيقول «افتراضيات القاهرة ليست موقع مستخدم»،
        // و`AdhanScheduler` بيرفض يجدول من غير `locationSet` — يعني هذه الشاشة كانت
        // المكان الوحيد اللي بيسكت. النتيجة: مستخدم في أسوان بيشوف مواقيت القاهرة
        // باسم مدينته، ومش بيجيله أذان، فمش هيلاحظ الغلط غير من صلاته.
        // الحل: الشاشة تقول الحقيقة — مواقيت افتراضية + زرار واضح. مفيش ادعاء.
        if (pickCityLabel == null) pickCityLabel = b.btnPickCity.text
        if (!prefs.locationSet) {
            b.tvCity.text = "مواقيت " + prefs.cityName + " الافتراضية — حدّد مدينتك"
            b.btnPickCity.text = "حدّد موقعي"
        } else {
            // ١ يناير ٢٠٢٧ — **اسم الطريقة جنب المدينة، ودوس** (قرار Main). أي جدول هيفضل
            // ناقص، فالمستخدم لازم يشوف إيه اللي بيحسب عليه ويغيّره من غير ما يدور في الإعدادات.
            b.tvCity.text = prefs.cityName + " · " + PrayerEngine.methodLabel(prefs.method)
            b.tvCity.setOnClickListener { pickMethod() }
            b.btnPickCity.text = pickCityLabel
        }
        b.btnMethod.text = "طريقة الحساب: " + (PrayerEngine.METHODS[prefs.method] ?: prefs.method)
        // ١ يناير ٢٠٢٧ — بلد مش في الجدول: الشاشة بتقول إن الطريقة محتاجة تأكيد، مش تسكت.
        b.tvMethodConfirm.visibility = if (prefs.methodNeedsConfirm) View.VISIBLE else View.GONE
        b.tvMethodConfirm.text = "طريقة الحساب محتاجة تأكيد — بلدك مش في جدول التطبيق، والافتراضي رابطة العالم الإسلامي. اضغط اسم الطريقة فوق وغيّرها."
        b.btnMadhhab.text = "مذهب العصر: " + (if (prefs.madhhab == "HANAFI") "حنفي" else "شافعي/جمهور")
        // ١٩ ديسمبر ٢٠٢٦: قاعدة خطوط العرض العالية بتظهر بس فوق ٤٨° — القاهرة وجدة ما يشوفوهاش.
        val highLat = Math.abs(prefs.lat) > 48.0
        b.btnHighLat.visibility = if (highLat) View.VISIBLE else View.GONE
        if (highLat) {
            val city = PrayerEngine.referenceCityName(prefs, LocalDate.now())
            b.btnHighLat.text = "خطوط العرض العالية: " + PrayerEngine.highLatLabel(PrayerEngine.ruleOf(prefs)) +
                (if (city.isNotEmpty()) " (" + city + ")" else "")
        }
        b.btnPreReminder.text = if (prefs.preReminderMin == 0) "تذكير قبل الأذان: مغلق"
            else "تذكير قبل الأذان بـ " + U.digits("${prefs.preReminderMin}", ar) + " دقيقة"
        // كل تاريخ في سطر واحد مستقل: لا يُقطع يوم الشهر عن شهره، ولا شرطة بينهما.
        b.tvDateHijri.text = U.hijri(LocalDate.now(), ar)
        b.tvDateGreg.text = U.gregorian(LocalDate.now(), ar)
        // سطر «مواقيت مقدّرة» — بيظهر بس لما قاعدة العرض العالي شغالة (فوق ٤٨° وشمس
        // اليوم ما بتوصلش زاوية الفجر). النص نفسه جاي من PrayerEngine.ruleLine.
        val ruleText = PrayerEngine.ruleLine(prefs, LocalDate.now())
        b.tvHighLatNote.text = ruleText
        b.tvHighLatNote.visibility = if (ruleText.isBlank()) View.GONE else View.VISIBLE
        b.rvTimes.adapter = TimesAdapter()
        updateCountdown()
        if (!prefs.batteryDialogShown) { prefs.batteryDialogShown = true; batteryHelp() }
    }
    private fun updateCountdown() {
        if (_b == null) return
        val next = PrayerEngine.nextPrayer(prefs)
        // ٢٤ ديسمبر ٢٠٢٦ — سطرين فاضيين مش رسالة. لو مفيش صلاة جاية، الشاشة تقول ليه.
        if (next == null) {
            b.tvNextPrayer.text = "مفيش صلاة جاية محسوبة"
            b.tvCountdown.text = "المواقيت غير محسوبة — راجع مدينتك أو طريقة الحساب"
            return
        }
        b.tvNextPrayer.text = "الصلاة القادمة: " + next.first
        val diff = (next.second.time - System.currentTimeMillis()) / 1000
        b.tvCountdown.text = remainingText(diff)
    }
    /**
     * عدّاد مكتوب بالكلمات العربية لا بصيغة «٣:١٤:٤٤».
     * الأرقام المفصولة بنقطتين تنقلب أو تُقصّ في العربية، والكلمات لا تنقلب ولا تُقصّ.
     */
    private fun remainingText(seconds: Long): String =
        com.daftari.app.ui.home.Mihrab.leftText(seconds * 1000L, false)

    private fun modeLabel(m: String) = when (m) { "short" -> "إشعار قصير"; "vibrate" -> "اهتزاز"; "silent" -> "صامت"; else -> "أذان كامل" }

    inner class TimesAdapter : RecyclerView.Adapter<TimesAdapter.VH>() {
        inner class VH(val ib: ItemPrayerTimeBinding) : RecyclerView.ViewHolder(ib.root)
        override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemPrayerTimeBinding.inflate(LayoutInflater.from(p.context), p, false))
        override fun getItemCount() = PrayerEngine.PRAYERS.size
        override fun onBindViewHolder(h: VH, pos: Int) {
            val name = PrayerEngine.PRAYERS[pos]
            // ٢٤ ديسمبر ٢٠٢٦ — الصف كان بيختفي لو وقته غير محسوب (`?: return`)، فالمستخدم
            // يشوف ٤ صلوات بدل ٦ ومش عارف ليه. الصف يفضل، والقيمة تقول الحقيقة.
            val d = todayTimes[name]
            h.ib.tvPName.text = name
            h.ib.tvPTime.text = if (d == null) "غير محسوب"
                else U.digits(PrayerEngine.fmt(prefs, name, d))
            if (name == "الشروق") { h.ib.btnPMode.visibility = View.INVISIBLE }
            else {
                h.ib.btnPMode.visibility = View.VISIBLE
                h.ib.btnPMode.text = modeLabel(prefs.adhanMode(name))
                h.ib.btnPMode.setOnClickListener { pickMode(name) }
            }
        }
    }
    private fun pickMode(prayer: String) {
        val modes = arrayOf("أذان كامل", "تنبيه قصير", "اهتزاز فقط", "صامت")
        val keys = arrayOf("full", "short", "vibrate", "silent")
        AlertDialog.Builder(requireContext()).setTitle("تنبيه " + prayer)
            .setItems(modes) { _, w -> prefs.setAdhanMode(prayer, keys[w]); AdhanScheduler.reschedule(requireContext()); refresh() }.show()
    }
    private fun pickCity() {
        val names = PrayerEngine.CITIES.keys.toTypedArray()
        AlertDialog.Builder(requireContext()).setTitle("اختيار المدينة")
            .setItems(names) { _, w ->
                val c = names[w]; val (la, lo) = PrayerEngine.CITIES[c]!!
                prefs.cityName = c; prefs.lat = la; prefs.lon = lo; prefs.locationSet = true
                // ١ يناير ٢٠٢٧ — **البلد بيحدد الطريقة**، والاختيار اليدوي فوق الكل.
                if (!prefs.methodManual) {
                    val m = PrayerEngine.methodForCountry(PrayerEngine.countryOfCity(c))
                    prefs.method = m ?: PrayerEngine.DEFAULT_METHOD
                    prefs.methodNeedsConfirm = (m == null)
                }
                // ١٥ ديسمبر ٢٠٢٦: المنطقة الزمنية تتحرك مع المدينة، مش تفضل منطقة المدينة القديمة.
                // الجدول هنا مفيهوش مناطق، فبنرجع لمنطقة الجهاز (وهي الصح للمستخدم اللي في مدينته).
                prefs.cityTz = ""
                AdhanScheduler.reschedule(requireContext()); refresh()
            }.show()
    }
    private fun locateByGps() {
        try {
            val lm = requireContext().getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
            val loc = lm.getProviders(true).firstNotNullOfOrNull { p -> try { lm.getLastKnownLocation(p) } catch (e: SecurityException) { null } }
            if (loc != null) {
                prefs.lat = loc.latitude; prefs.lon = loc.longitude; prefs.cityName = "موقعي الحالي (GPS)"; prefs.locationSet = true
                if (!prefs.methodManual) {
                    val country = try {
                        @Suppress("DEPRECATION")
                        val g = android.location.Geocoder(requireContext(), java.util.Locale.getDefault())
                        @Suppress("DEPRECATION")
                        g.getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()?.countryName
                    } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null }
                    val m = PrayerEngine.methodForCountry(country)
                    prefs.method = m ?: PrayerEngine.DEFAULT_METHOD
                    prefs.methodNeedsConfirm = (m == null)
                }
                prefs.cityTz = ""
                AdhanScheduler.reschedule(requireContext()); refresh()
            } else Toast.makeText(requireContext(), "تعذر تحديد الموقع، شغّل الـ GPS وحاول تاني", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) { Toast.makeText(requireContext(), "تعذر تحديد الموقع", Toast.LENGTH_SHORT).show() }
    }
    private fun pickMethod() {
        val names = PrayerEngine.METHODS.values.toTypedArray(); val keys = PrayerEngine.METHODS.keys.toTypedArray()
        AlertDialog.Builder(requireContext()).setTitle("طريقة الحساب")
            .setItems(names) { _, w -> prefs.method = keys[w]; prefs.methodManual = true; prefs.methodNeedsConfirm = false; AdhanScheduler.reschedule(requireContext()); refresh() }.show()
    }
    private fun pickMadhhab() {
        AlertDialog.Builder(requireContext()).setTitle("مذهب العصر")
            .setItems(arrayOf("شافعي/جمهور", "حنفي")) { _, w -> prefs.madhhab = if (w == 1) "HANAFI" else "SHAFI"; AdhanScheduler.reschedule(requireContext()); refresh() }.show()
    }
    /**
     * ١٩ ديسمبر ٢٠٢٦ — قاعدة خطوط العرض العالية. هذه القاعدة **حكم شرعي مش تفضيل**،
     * فأساسها مكتوب على الشاشة، والافتراضي «أقرب بلد» بقرار صاحبه.
     */
    private fun pickHighLat() {
        val names = PrayerEngine.HIGH_LAT.values.toTypedArray()
        val keys = PrayerEngine.HIGH_LAT.keys.toTypedArray()
        val cur = PrayerEngine.ruleOf(prefs)
        val idx = keys.indexOf(cur).coerceAtLeast(0)
        val msg = "فوق خط عرض ٤٨° في الصيف (وأحيانًا الشتاء) الشمس ما بتوصلش زاوية الفجر ولا العشاء، " +
            "فالفجر ما بيتحسبش بالزاوية، والمواقيت كلها مقدّرة. هذه الطرق كلها طرق تقدير، واللي بيتغير هو طريقة " +
            "التقدير: «أقرب بلد» بتاخد مواقيت أقرب مدينة عندها ليل كامل (واسمها بيتكتب تحت المواقيت)، " +
            "و«سُبع الليل» و«نصف الليل» و«أقرب الأيام» طرق تقدير معتبرة عند غيرهم. الهيئات بتختلف في " +
            "التقدير، والقول بالاحتياط فيه معروف."
        AlertDialog.Builder(requireContext()).setTitle("خطوط العرض العالية")
            .setSingleChoiceItems(names, idx) { d, w ->
                PrayerEngine.setRule(prefs, keys[w]); AdhanScheduler.reschedule(requireContext()); refresh(); d.dismiss()
            }
            .setMessage(msg)
            .setNegativeButton("إغلاق", null).show()
    }

    private fun pickOffsets() {
        val col = LinearLayout(requireContext()); col.orientation = LinearLayout.VERTICAL
        val pad = (16 * resources.displayMetrics.density).toInt(); col.setPadding(pad, 0, pad, 0)
        val pickers = mutableMapOf<String, NumberPicker>()
        PrayerEngine.FIVE.forEach { p ->
            val row = LinearLayout(requireContext()); row.orientation = LinearLayout.HORIZONTAL
            val tv = TextView(requireContext()); tv.text = p; tv.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            val np = NumberPicker(requireContext()); np.minValue = -10; np.maxValue = 10; np.value = prefs.offset(p)
            row.addView(tv); row.addView(np); col.addView(row); pickers[p] = np
        }
        AlertDialog.Builder(requireContext()).setTitle("تعديل الدقائق (+/-)").setView(col)
            .setPositiveButton("تم") { _, _ ->
                pickers.forEach { (p, np) -> prefs.setOffset(p, np.value) }
                AdhanScheduler.reschedule(requireContext()); refresh()
            }.setNegativeButton("إلغاء", null).show()
    }
    private fun pickPreReminder() {
        // ١ يناير ٢٠٢٧ — الأرقام كانت لاتينية في حوار ظاهر للمستخدم.
        val opts = arrayOf("مغلق", "٥ دقائق", "١٠ دقائق", "١٥ دقيقة", "٣٠ دقيقة")
        val vals = intArrayOf(0, 5, 10, 15, 30)
        AlertDialog.Builder(requireContext()).setTitle("تذكير قبل الأذان")
            .setItems(opts) { _, w -> prefs.preReminderMin = vals[w]; AdhanScheduler.reschedule(requireContext()); refresh() }.show()
    }
    private fun batteryHelp() {
        AlertDialog.Builder(requireContext())
            .setTitle("لكي يصل الأذان في وقته")
            .setMessage("بعض الأجهزة بتوقف التطبيقات في الخلفية. استثني دفتري من توفير البطارية من إعدادات الجهاز.")
            .setPositiveButton("افتح الإعدادات") { _, _ ->
                try {
                    val pm = requireContext().getSystemService(PowerManager::class.java)
                    if (!pm.isIgnoringBatteryOptimizations(requireContext().packageName)) {
                        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                } catch (e: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
            .setNegativeButton("لاحقًا", null).show()
    }
    override fun onResume() { super.onResume(); handler.post(ticker) }
    override fun onPause() { super.onPause(); handler.removeCallbacks(ticker) }
    override fun onDestroyView() { super.onDestroyView(); _b = null }

    /**
     * ٢٧ ديسمبر ٢٠٢٦ — زرار «سجّل الصلاة» اللي كان على الرئيسية. بيسجّل **آخر صلاة دخل
     * وقتها** (نفس منطق `lastDuePrayer` في الرئيسية)، ومش بيعرض زرار كدّاب قبل الفجر:
     * لو مفيش صلاة دخل وقتها بيقول الحالة بدل ما يسجّل غلط.
     */
    private fun addLogPrayerButton() {
        val ctx = context ?: return
        val parent = b.btnPlus.parent as? LinearLayout ?: return
        val btn = com.google.android.material.button.MaterialButton(ctx).apply {
            text = "سجّل الصلاة"
            textSize = 14f
            isAllCaps = false
            minHeight = resources.getDimensionPixelSize(R.dimen.space_48)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.on_gold))
            backgroundTintList = android.content.res.ColorStateList.valueOf(
                androidx.core.content.ContextCompat.getColor(ctx, R.color.gold))
            val lp = (b.btnPlus.layoutParams as? LinearLayout.LayoutParams)
                ?.let { LinearLayout.LayoutParams(it) } ?: LinearLayout.LayoutParams(-1, -2)
            lp.topMargin = resources.getDimensionPixelSize(R.dimen.space_s)
            layoutParams = lp
            setOnClickListener { logLastDuePrayer() }
        }
        parent.addView(btn, parent.indexOfChild(b.btnPlus) + 1)
    }

    private fun logLastDuePrayer() {
        val ctx = context ?: return
        val app = ctx.applicationContext
        val now = java.util.Date()
        val last = todayTimes.entries
            .filter { it.key != "الشروق" && !it.value.after(now) }
            .maxByOrNull { it.value.time }?.key
        if (last == null) {
            Toast.makeText(ctx, "مفيش صلاة دخل وقتها لسه اليوم", Toast.LENGTH_SHORT).show()
            return
        }
        Thread {
            try {
                val today = try { com.daftari.app.ui.design.Seasons.today() } catch (e: Throwable) { java.time.LocalDate.now() }
                // `savePrayerState` دالة suspend — بتتنادى جوّه runBlocking على خيط
                // الخلفية، مش على الخيط الرئيسي (Room بيمنع الوصول من main).
                kotlinx.coroutines.runBlocking {
                    com.daftari.app.data.AppDb.get(app).dao().savePrayerState(
                        com.daftari.app.data.PrayerState(today.toString(), last, true, ""))
                }
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(app, "سُجّلت " + last, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Throwable) {
                com.daftari.app.CrashGuard.log(e)
                android.util.Log.e("PRAYER_LOG", "savePrayerState failed: " + e, e)
            }
        }.start()
    }
}
