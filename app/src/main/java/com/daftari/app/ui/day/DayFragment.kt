package com.daftari.app.ui.day

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.NumberPicker
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.PdfExporter
import com.daftari.app.data.*
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.databinding.DialogManageTasksBinding
import com.daftari.app.databinding.FragmentDayBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import com.daftari.app.ui.design.Depth

class DayFragment : Fragment() {
    private var _b: FragmentDayBinding? = null
    private val b get() = _b!!
    private lateinit var dao: DaftariDao
    private lateinit var prefs: Prefs
    private var date: LocalDate = LocalDate.now()
    private var day: DayEntry = DayEntry(U.today())
    private var tasks: List<FixedTask> = emptyList()
    private var taskStates: MutableMap<Long, Boolean> = mutableMapOf()
    private var prayers: MutableMap<String, PrayerState> = mutableMapOf()
    private var hourRows: MutableList<HourTask> = mutableListOf()
    private var bindingData = false
    private var lastSavedShown = 0L
    private var heroHandler: android.os.Handler? = null
    private var heroView: com.daftari.app.ui.home.MihrabView? = null
    private var meshDrawable: com.daftari.app.ui.design.MeshDrawable? = null

    private lateinit var tasksAdapter: FixedTasksAdapter
    private lateinit var prayersAdapter: PrayersAdapter
    private lateinit var hoursAdapter: HoursAdapter

    /**
     * بطاقة أعلى الرئيسية (قسم «ضياء»، البند ٢): المحراب أو بدون.
     * الاختيار محفوظ في الإعدادات، والبطاقة بتحترم تقليل الحركة وتوفير الطاقة.
     */
    private fun setupHero() {
        val host = try { b.heroHost } catch (e: Throwable) { null } ?: return
        host.removeAllViews()
        if (prefs.homeHero != "mihrab") { host.visibility = View.GONE; return }
        host.visibility = View.VISIBLE
        val v = com.daftari.app.ui.home.MihrabView(requireContext())
        v.layoutParams = android.widget.FrameLayout.LayoutParams(-1, (resources.displayMetrics.density * 190).toInt())
        host.addView(v)
        heroView = v
        val still = prefs.reduceMotion || prefs.powerSaving
        val tick = object : Runnable {
            override fun run() {
                try { updateHero(v, still) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                if (!still) heroHandler?.postDelayed(this, 1000)
            }
        }
        updateHero(v, still)
        if (!still) {
            val h = android.os.Handler(android.os.Looper.getMainLooper())
            heroHandler = h
            h.postDelayed(tick, 1000)
        }
        host.setOnClickListener { heroChooser() }
    }

    private fun updateHero(v: com.daftari.app.ui.home.MihrabView, still: Boolean) {
        val now = System.currentTimeMillis()
        val today = PrayerEngine.timesFor(prefs, LocalDate.now())
        val tomorrow = PrayerEngine.timesFor(prefs, LocalDate.now().plusDays(1))["الفجر"]
        val br = com.daftari.app.ui.home.Mihrab.bracket(now, today, tomorrow) ?: return
        val (prayer, prev, next) = br
        val phase = com.daftari.app.ui.home.Mihrab.phase(now, prev, next)
        // حالة الأداء من سجل صلوات اليوم نفسه اللي في الشاشة
        val done = try { prayers[prayer]?.done == true } catch (e: Throwable) { false }
        v.useScopedCountdownPalette = !done && phase == com.daftari.app.ui.home.Mihrab.Phase.BEFORE
        v.calm = done
        v.progress = if (done) 1f else com.daftari.app.ui.home.Mihrab.progress(now, prev, next)
        v.title = com.daftari.app.ui.home.Mihrab.phaseAr(if (done) com.daftari.app.ui.home.Mihrab.Phase.DONE else phase, prayer)
        v.countdown = when {
            done -> "تمّت بحمد الله"
            phase == com.daftari.app.ui.home.Mihrab.Phase.INSIDE -> "الوقت الآن"
            else -> com.daftari.app.ui.home.Mihrab.countdownAr(next - now)
        }
    }

    /** اختيار شكل البطاقة: المحراب، أو بدون. «سماء اليوم» (v12) مش مبنية بعد وبتظهر بحالتها. */
    private fun heroChooser() {
        val items = arrayOf("المحراب", "بدون بطاقة", "سماء اليوم — لم تُبنَ بعد")
        com.daftari.app.ui.design.Dlg.build(requireContext())
            .setTitle("بطاقة أعلى الرئيسية")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> prefs.homeHero = "mihrab"
                    1 -> prefs.homeHero = "off"
                    else -> return@setItems
                }
                setupHero()
            }.show()
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentDayBinding.inflate(i, c, false)
        return b.root
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        // طبقة العمق (١٧ ديسمبر ٢٠٢٦): إطار محفور حوالين الشاشة + كروت بتدرّج وحدّ ذهبي.
        Depth.attachFrame(v)
        Depth.deepenCards(v)
        // نسيج «المشربية الحية» (البند ٣ من ضياء) كخلفية للشاشة كلها
        try {
            val mesh = com.daftari.app.ui.design.MeshDrawable(requireContext())
            meshDrawable = mesh
            b.root.background = mesh
            b.root.viewTreeObserver.addOnScrollChangedListener {
                try { mesh.setScroll(b.root.scrollY.toFloat()) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
            }
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            try { b.root.background = com.daftari.app.ui.design.IslamicPattern(requireContext()) } catch (e2: Throwable) { com.daftari.app.CrashGuard.log(e2) }
        }
        dao = AppDb.get(requireContext()).dao()
        prefs = Prefs(requireContext())
        tasksAdapter = FixedTasksAdapter { id, done -> onTaskToggle(id, done) }
        prayersAdapter = PrayersAdapter({ name, done -> onPrayerToggle(name, done) }, { name, time -> onPrayerTime(name, time) }, { t -> U.digits(t) })
        hoursAdapter = HoursAdapter({ hour, task, done -> onHourChange(hour, task, done) }, { h -> U.hourLabel(h, false) })
        b.rvTasks.layoutManager = LinearLayoutManager(requireContext()); b.rvTasks.adapter = tasksAdapter
        b.rvPrayers.layoutManager = LinearLayoutManager(requireContext()); b.rvPrayers.adapter = prayersAdapter
        b.rvHours.layoutManager = LinearLayoutManager(requireContext()); b.rvHours.adapter = hoursAdapter
        // ITM-0327: الخط الزمني فوق القوايم — يوم واحد بيتحرك مع الوقت، مش تلات لستات المستخدم يوصّل بينهم.
        installTimeline()

        // ١ يناير ٢٠٢٧ (قرار Main) — **الزر بيعرف المستخدم هو واقف فين.**
        // التلاتة (السابق · اليوم · التالي) كانوا بنفس اللون والحد، فمفيش أى علامة
        // بتقول إن اليوم المعروض هو النهارده. الزر بقى ممتلئ دهبى ونصه غامق لما
        // تكون واقف على النهارده، وفاضى (محدد بحد دهبى) لما تكون على يوم تانى.
        try {
            val isToday = date == java.time.LocalDate.now()
            b.btnToday.backgroundTintList = android.content.res.ColorStateList.valueOf(
                if (isToday) 0xFFC9A227.toInt() else android.graphics.Color.TRANSPARENT)
            // النص على الزر الفاضى بـ`gold_ink` مش `gold`: الـ`gold` كنص على الورق
            // ٢٫١٥:١ (حارس النص الدهبى رفضه)، و`gold_ink` ٦٫٣٥:١.
            b.btnToday.setTextColor(if (isToday) 0xFF2B2B2B.toInt()
                else androidx.core.content.ContextCompat.getColor(requireContext(), com.daftari.app.R.color.gold_ink))
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        b.btnPrev.setOnClickListener { openDate(date.minusDays(1)) }
        b.btnNext.setOnClickListener { openDate(date.plusDays(1)) }
        b.btnToday.setOnClickListener { openDate(LocalDate.now()) }
        b.tvDates.setOnClickListener { pickDate() }
        b.tvWeekday.setOnClickListener { pickDate() }
        b.btnShuffle.setOnClickListener {
            var n = (0 until Phrases.list.size).random()
            if (n == day.phraseIndex) n = (n + 1) % Phrases.list.size
            day.phraseIndex = n; b.tvPhrase.text = Phrases.list[n]; persistDay()
        }
        b.btnManageTasks.setOnClickListener { manageTasks() }
        b.btnExportPdf.setOnClickListener { exportDayPdf() }
        b.btnResetTimes.setOnClickListener {
            lifecycleScope.launch {
                val auto = PrayerEngine.timesFor(prefs, date)
                withContext(Dispatchers.IO) { Defaults.prayers.forEach { p ->
                    val t = auto[p]
                    dao.savePrayerState(PrayerState(dateStr(), p, prayers[p]?.done ?: false, if (t != null) PrayerEngine.fmt(prefs, p, t) else ""))
                } }
                if (!isAdded || _b == null) return@launch
                reloadPrayers()
                Toast.makeText(requireContext(), "رجعت الأوقات التلقائية", Toast.LENGTH_SHORT).show()
            }
        }
        setupHero()
        b.btnAddHour.setOnClickListener { addHourDialog() }
        b.ratingBar.setOnRatingBarChangeListener { _, r, fromUser -> if (fromUser && !bindingData) { day.stars = r.toInt(); persistDay() } }

        val watcher1 = { t: String -> if (!bindingData) { day.intention = t; persistDay() } }
        b.etIntention.doAfterTextChanged { watcher1(it?.toString() ?: "") }
        val qs = listOf(b.etQ1, b.etQ2, b.etQ3, b.etQ4, b.etQ5, b.etQ6)
        qs.forEachIndexed { idx, et ->
            et.doAfterTextChanged { if (!bindingData) {
                val v = it?.toString() ?: ""
                when (idx) { 0 -> day.q1 = v; 1 -> day.q2 = v; 2 -> day.q3 = v; 3 -> day.q4 = v; 4 -> day.q5 = v; 5 -> day.q6 = v }
                persistDay()
            } }
        }
        openDate(LocalDate.now())
    }

    override fun onResume() {
        super.onResume()
        val p = prefs.pendingOpenDate
        if (!p.isNullOrEmpty()) { prefs.pendingOpenDate = null; openDate(U.parse(p)) }
        // ITM-0327: الخط الزمني بيتحرك مع الوقت الحقيقي طول ما الشاشة ظاهرة.
        refreshTimeline()
        android.os.Handler(android.os.Looper.getMainLooper()).post(tick)
    }

    /** يوقف نبضة الدقيقة مع الشاشة، وإلا الـHandler فضل شايل الشاشة بعد ما تسيبها. */
    override fun onPause() {
        android.os.Handler(android.os.Looper.getMainLooper()).removeCallbacks(tick)
        super.onPause()
    }

    private fun dateStr() = day.date

    /**
     * تصدير دفتر اليوم PDF: بيكتب ملف في `cacheDir/shares` ويفتح مشاركة.
     * المحتوى هو اللي على الشاشة فعلًا (النية، المهام، الصلوات، الساعات، العبارة) — مفيش حاجة بتتألّف.
     */
    private fun exportDayPdf() {
        val ctx = requireContext()
        try {
            val items = tasks.map { it.title to (taskStates[it.id] == true) }
            val pr = Defaults.prayers.map { p ->
                val st = prayers[p]
                p to ((st?.timeText ?: "") to (st?.done == true))
            }
            val hrs = hourRows.map { Triple(U.hourLabel(it.hour, false), it.task, it.done) }
            val phrase = Phrases.list.getOrElse(if (day.phraseIndex in Phrases.list.indices) day.phraseIndex else 0) { "" }
            val dir = java.io.File(ctx.cacheDir, "shares").apply { mkdirs() }
            val f = java.io.File(dir, "day-" + dateStr() + ".pdf")
            java.io.FileOutputStream(f).use { out ->
                PdfExporter.exportDay(ctx, out, day, U.gregorian(date, false),
                    U.weekday(date), items, pr, hrs, phrase)
            }
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = android.content.Intent.createChooser(send, "مشاركة دفتر اليوم")
            chooser.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(chooser)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    private var timeline: DayTimelineView? = null
    private val tick = object : Runnable {
        override fun run() {
            refreshTimeline()
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(this, 60_000)
        }
    }

    /** يحط الخط الزمني في عمود المحتوى تحت كارت التاريخ، من غير ما يلمس ملف التخطيط. */
    private fun installTimeline() {
        try {
            // الحاوية الصح هي **عمود المحتوى** (`fragment_day.xml` س٦)، مش كارت المهام.
            // `b.rvTasks.parent` = الـLinearLayout الداخلي لكارت المهام، و`.parent` = عمود المحتوى.
            // وindex ٢ = بين كارت التاريخ (١) وكارت التقدّم — الخط الزمني ده مواقيت اليوم،
            // فمكانه تحت رأس اليوم. قبل كده كان `addView(v, 0, …)` على كارت المهام،
            // يعني فوق عنوان الكارت وفي نص الصفحة السفلية.
            val host = b.rvTasks.parent?.parent as? android.view.ViewGroup ?: return
            if (timeline != null) return
            val v = DayTimelineView(requireContext())
            host.addView(v, 2.coerceAtMost(host.childCount), android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                (64 * resources.displayMetrics.density).toInt()
            ))
            timeline = v
            refreshTimeline()
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** يعيد حساب الخط على الوقت الحقيقي. المواقيت من نفس محرك الشاشة، فمفيش مصدر تاني. */
    private fun refreshTimeline() {
        val v = timeline ?: return
        try {
            val t = com.daftari.app.prayer.PrayerEngine.timesFor(prefs, date)
            val times = t.mapValues { it.value.time }
            val done = prayers.filterValues { it.done }.keys
            val now = System.currentTimeMillis()
            val l = DayLine.build(times, now, done)
            val d = { x: String -> U.digits(x) }
            val status = if (l == null) "" else DayLine.phaseText(l, now, d) + " · " + DayLine.windowText(l, now, d)
            v.show(l, now, status.trim().removeSuffix("·").trim())
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    private fun openDate(d: LocalDate) {
        date = d
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                var e = dao.day(d.toString())
                if (e == null) {
                    e = DayEntry(d.toString(), phraseIndex = d.dayOfYear % Phrases.list.size)
                    dao.saveDay(e)
                }
                Triple(e, dao.activeTasks(), dao.taskStates(d.toString()))
            }
            // ١٤ ديسمبر ٢٠٢٦: القاعدة بترجع على خيط خلفي، والمستخدم ممكن يقفل الشاشة أو يغيّر
            // اليوم قبل ما ترجع. من غير الحارس ده، `day` بيتكتب على Fragment اتشال، والـbindings
            // بتبقى null → انهيار. نفس الحارس المستخدم في «رجعت الأوقات التلقائية» فوق.
            if (!isAdded || _b == null) return@launch
            day = loaded.first; tasks = loaded.second
            taskStates = loaded.third.associate { it.taskId to it.done }.toMutableMap()
            buildHours()
            reloadPrayers()
            bindAll()
        }
    }

    private suspend fun buildHours() {
        val existing = withContext(Dispatchers.IO) { dao.hourTasks(dateStr()).associateBy { it.hour } }
        val extras = day.extraHours.split(",").mapNotNull { it.trim().toIntOrNull() }
        val base = (prefs.startHour..22).toList()
        val all = (base + extras).distinct().sortedBy { (it - prefs.startHour + 24) % 24 }
        hourRows = all.map { h -> existing[h] ?: HourTask(dateStr(), h) }.toMutableList()
    }

    private fun reloadPrayers() {
        lifecycleScope.launch {
            val st = withContext(Dispatchers.IO) { dao.prayerStates(dateStr()) }
            val auto = PrayerEngine.timesFor(prefs, date)
            prayers = Defaults.prayers.associateWith { p ->
                val found = st.find { it.prayer == p }
                if (found != null) found
                else {
                    val t = auto[p]
                    PrayerState(dateStr(), p, false, if (t != null) PrayerEngine.fmt(prefs, p, t) else "")
                }
            }.toMutableMap()
            prayersAdapter.submit(Defaults.prayers.map { prayers[it]!! })
            updateNextPrayer()
            refreshProgress()
        }
    }

    private fun bindAll() {
        bindingData = true
        // قرار المستخدم ١٥ ديسمبر ٢٠٢٦: أي شاشة بتعرض وقت صلاة تقول لمكان إيه
        b.tvWeekday.text = U.weekday(date) + " · " + PrayerEngine.cityLabel(prefs)
        b.tvDates.text = U.gregorian(date, false) + "\n" + U.hijri(date, false)
        b.etIntention.setText(day.intention); b.etIntention.setSelection(day.intention.length)
        b.tvPhrase.text = Phrases.list[if (day.phraseIndex in Phrases.list.indices) day.phraseIndex else 0]
        b.etQ1.setText(day.q1); b.etQ2.setText(day.q2); b.etQ3.setText(day.q3)
        b.etQ4.setText(day.q4); b.etQ5.setText(day.q5); b.etQ6.setText(day.q6)
        b.ratingBar.rating = day.stars.toFloat()
        bindingData = false
        tasksAdapter.submit(tasks, taskStates)
        hoursAdapter.submit(hourRows.toList())
        refreshProgress()
    }

    private fun onTaskToggle(id: Long, done: Boolean) {
        if (bindingData) return
        taskStates[id] = done
        lifecycleScope.launch(Dispatchers.IO) { dao.saveTaskState(FixedTaskState(dateStr(), id, done)) }
        afterChange()
    }
    private fun onPrayerToggle(name: String, done: Boolean) {
        if (bindingData) return
        val cur = prayers[name] ?: PrayerState(dateStr(), name, false, "")
        cur.let { prayers[name] = PrayerState(it.date, it.prayer, done, it.timeText) }
        lifecycleScope.launch(Dispatchers.IO) { dao.savePrayerState(prayers[name]!!) }
        afterChange()
    }
    private fun onPrayerTime(name: String, time: String) {
        if (bindingData) return
        val cur = prayers[name] ?: PrayerState(dateStr(), name, false, "")
        prayers[name] = PrayerState(cur.date, cur.prayer, cur.done, time)
        lifecycleScope.launch(Dispatchers.IO) { dao.savePrayerState(prayers[name]!!) }
        updateNextPrayer(); afterChange()
    }
    private fun onHourChange(hour: Int, task: String, done: Boolean) {
        if (bindingData) return
        val row = HourTask(dateStr(), hour, task, done)
        val i = hourRows.indexOfFirst { it.hour == hour }
        if (i >= 0) hourRows[i] = row else hourRows.add(row)
        lifecycleScope.launch(Dispatchers.IO) { dao.saveHourTask(row) }
        afterChange()
    }

    private fun afterChange() { refreshProgress(); persistDay(showSaved = true) }

    private fun refreshProgress() {
        val taskTotal = tasks.size
        val taskDone = tasks.count { taskStates[it.id] == true }
        val prayDone = prayers.values.count { it.done }
        val hourWritten = hourRows.filter { it.task.isNotBlank() }
        val hourDone = hourWritten.count { it.done }
        val total = taskTotal + Defaults.prayers.size + hourWritten.size
        val done = taskDone + prayDone + hourDone
        val pct = if (total == 0) 0 else (done * 100) / total
        day.progress = pct
        if (_b != null) {
            b.pbDay.progress = pct
            b.tvProgress.text = U.digits("$pct") + "٪"
        }
    }

    private fun persistDay(showSaved: Boolean = false) {
        day.updatedAt = System.currentTimeMillis()
        lifecycleScope.launch(Dispatchers.IO) { dao.saveDay(day) }
        if (showSaved) {
            val now = System.currentTimeMillis()
            if (now - lastSavedShown > 2500 && _b != null) {
                lastSavedShown = now
                b.tvSaved.visibility = View.VISIBLE
                b.tvSaved.postDelayed({ if (_b != null) b.tvSaved.visibility = View.GONE }, 1500)
            }
        }
    }

    private fun updateNextPrayer() {
        if (_b == null) return
        // سطر القاعدة: فاضي في اليوم العادي، وبيظهر بس لما قاعدة المناطق العالية تكون شغّالة فعلًا.
        val rule = PrayerEngine.ruleLine(prefs, date)
        if (date != LocalDate.now()) { b.tvNextPrayer.text = rule; return }
        val now = U.nowMinutes()
        val next = Defaults.prayers.mapNotNull { p ->
            val t = U.toMinutes(prayers[p]?.timeText ?: "") ?: return@mapNotNull null
            p to t
        }.filter { it.second >= now }.minByOrNull { it.second }
        val merged = listOf(
            if (next == null) "" else next.first + " بعد " + U.countdownAr(next.second, false),
            rule
        ).filter { it.isNotEmpty() }.joinToString("\n")
        // ١٩ ديسمبر ٢٠٢٦ (قرار صاحبه): سطر التقدير لازم يبان تحذير مش عنوان.
        val sp = android.text.SpannableString(merged)
        if (rule.isNotEmpty()) {
            val start = merged.length - rule.length
            val col = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.warn_text)
            sp.setSpan(android.text.style.ForegroundColorSpan(col), start, merged.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sp.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, merged.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        b.tvNextPrayer.text = sp
    }

    private fun pickDate() {
        DatePickerDialog(requireContext(), { _, y, m, d -> openDate(LocalDate.of(y, m + 1, d)) },
            date.year, date.monthValue - 1, date.dayOfMonth).show()
    }

    private fun addHourDialog() {
        val existing = hourRows.map { it.hour }.toSet()
        val avail = (0..23).filter { it !in existing }
        if (avail.isEmpty()) { Toast.makeText(requireContext(), "كل الساعات موجودة", Toast.LENGTH_SHORT).show(); return }
        val np = NumberPicker(requireContext())
        np.minValue = 0; np.maxValue = avail.size - 1
        np.displayedValues = avail.map { U.hourLabel(it, false) }.toTypedArray()
        AlertDialog.Builder(requireContext()).setTitle("إضافة ساعة").setView(np)
            .setPositiveButton("إضافة") { _, _ ->
                val h = avail[np.value]
                val extras = (day.extraHours.split(",").mapNotNull { it.trim().toIntOrNull() } + h).distinct()
                day.extraHours = extras.joinToString(",")
                persistDay()
                lifecycleScope.launch { buildHours(); hoursAdapter.submit(hourRows.toList()) }
            }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun manageTasks() {
        val dlgView = DialogManageTasksBinding.inflate(layoutInflater)
        val dlg = AlertDialog.Builder(requireContext()).setView(dlgView.root).create()
        val manageList = tasks.toMutableList()
        val adapter = ManageTasksAdapter(manageList,
            onDelete = { t ->
                lifecycleScope.launch(Dispatchers.IO) { dao.updateTask(t.copy(active = false)) }
                manageList.remove(t); tasks = manageList.toList()
                dlgView.rvManage.adapter?.notifyDataSetChanged()
                tasksAdapter.submit(tasks, taskStates); refreshProgress()
            },
            onMoved = {
                lifecycleScope.launch(Dispatchers.IO) {
                    dao.saveTasks(manageList.mapIndexed { i, t -> t.copy(position = i) })
                }
                tasks = manageList.toList()
                tasksAdapter.submit(tasks, taskStates)
            })
        dlgView.rvManage.layoutManager = LinearLayoutManager(requireContext())
        dlgView.rvManage.adapter = adapter
        val helper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
                val from = vh.bindingAdapterPosition; val to = target.bindingAdapterPosition
                manageList.add(to, manageList.removeAt(from))
                rv.adapter?.notifyItemMoved(from, to)
                return true
            }
            override fun onSwiped(vh: RecyclerView.ViewHolder, dir: Int) {}
            override fun clearView(rv: RecyclerView, vh: RecyclerView.ViewHolder) { super.clearView(rv, vh); adapter.notifyOrderChanged() }
        })
        helper.attachToRecyclerView(dlgView.rvManage)
        dlgView.btnAddTask.setOnClickListener {
            val title = dlgView.etNewTask.text.toString().trim()
            if (title.isEmpty()) return@setOnClickListener
            lifecycleScope.launch {
                val id = withContext(Dispatchers.IO) { dao.saveTask(FixedTask(title = title, position = manageList.size)) }
                val t = FixedTask(id = id, title = title, position = manageList.size)
                manageList.add(t); tasks = manageList.toList()
                dlgView.etNewTask.setText("")
                dlgView.rvManage.adapter?.notifyItemInserted(manageList.size - 1)
                tasksAdapter.submit(tasks, taskStates); refreshProgress()
            }
        }
        dlg.show()
    }

    override fun onDestroyView() {
        heroHandler?.removeCallbacksAndMessages(null)
        heroHandler = null
        heroView = null
        // الخط الزمني كان بيفضل شايل الـView القديم بعد هدم الشجرة:
        // `installTimeline` كان بيرجع بدري (`if (timeline != null) return`) والخط ما بيرجعش،
        // والمرجع نفسه تسريب لـView مهدوم محفوظ في الـFragment.
        timeline = null
        super.onDestroyView()
        _b = null
    }
}
