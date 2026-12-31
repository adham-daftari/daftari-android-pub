package com.daftari.app.ui.misc

import com.daftari.app.R
import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.daftari.app.BuildConfig
import com.daftari.app.U
import com.daftari.app.data.*
import com.daftari.app.databinding.FragmentMoreBinding
import com.daftari.app.ui.design.Sys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * «الإعدادات والنسخ الاحتياطي» (كان اسمه «المزيد») — فهرس التطبيق، بنظام التصميم المعتمد (screens/more/design/index.html).
 *
 * ترتيب البلوكات هو قرار المالك: اللي لسه مش جاهز فوق، واللي شغّال تحت.
 * مفيش صف ميت بشكل شغّال: اللي التطبيق مش بيعمله بياخد شيب «قريبًا» بلا سهم.
 */
class MoreFragment : Fragment() {
    private var _b: FragmentMoreBinding? = null
    private val b get() = _b!!
    private lateinit var prefs: Prefs
    private lateinit var dao: DaftariDao

    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) lifecycleScope.launch {
            val json = withContext(Dispatchers.IO) { buildBackup() }
                if (!isAdded || _b == null) return@launch
            try {
                // زيب واحد: backup.json + review.db + تسجيلات tasmee/ + قايمة تحقق.
                // `write` بترمي لو أي مدخل ما اتكتبش، فمفيش «تم» على نسخة ناقصة.
                val n = requireContext().contentResolver.openOutputStream(uri)?.use { out ->
                    withContext(Dispatchers.IO) { BackupZip.write(requireContext(), json, out) }
                } ?: throw BackupZip.ZipFailed("مفيش مكان للحفظ اتحدد.")
                // ٣١ ديسمبر ٢٠٢٦ — «آخر نسخة» في شاشة الإعدادات بيقرا من هنا. الكتابة
                // بعد نجاح الكتابة فعلًا، عشان الرقم ما يبقاش كذبة لو التصدير فشل.
                try { prefs.lastBackupAt = System.currentTimeMillis() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                toast("تم تصدير النسخة الاحتياطية (" + com.daftari.app.U.digits("$n") + " ملف)")
            } catch (e: BackupZip.ZipFailed) { toast(e.message ?: "فشل التصدير") }
            catch (e: Exception) { toast("فشل التصدير: " + (e.message ?: "خطأ غير معروف")) }
        }
    }
    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) lifecycleScope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    requireContext().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } ?: throw Exception("empty")
                // زيب؟ نفه: backup.json و tasmee بترجع هنا، و review.db بتتحط في الطابور
                val text = withContext(Dispatchers.IO) { BackupZip.read(requireContext(), bytes) }
                val rep = withContext(Dispatchers.IO) { BackupImport.run(requireContext(), dao, prefs, text) }
                if (!isAdded || _b == null) return@launch
                reportImport(rep)
            } catch (e: BackupZip.ZipFailed) { toast(e.message ?: "النسخة مش سليمة") }
            catch (e: Exception) { toast("فشل الاستيراد: ملف غير صالح") }
        }
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentMoreBinding.inflate(i, c, false)
        return b.root
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        prefs = Prefs(requireContext())
        dao = AppDb.get(requireContext()).dao()
        Sys.paintScreen(v)
        build()
    }

    private fun dp(v: Int) = Sys.dp(requireContext(), v)

    /** يبني الشاشة كلها من الأول — بيتنادى تاني لما إعداد بيتغيّر عشان النصوص تتحدّث. */
    private fun build() {
        val ctx = requireContext()
        val col = b.linksBox
        col.removeAllViews()
        val ar = false

        col.addView(Sys.header(ctx, "الإعدادات والنسخ الاحتياطي", headerSub()))

        // ١) الموقع
        col.addView(Sys.sectionMuted(ctx, "الموقع"))
        col.addView(locationCard())

        // ٢) مسارات «أنا مسلم»
        col.addView(Sys.sectionMuted(ctx, "مسارات «أنا مسلم»"))
        col.addView(Sys.darkCardOfRows(ctx, listOf(
            Sys.row(ctx, R.drawable.mh_glyph_azkar, "الأذكار", "الأبواب والأذكار كلها في تاب الأذكار") {
                openT(com.daftari.app.library.Adhkar2Screen())
            },
            Sys.row(ctx, R.drawable.mh_glyph_azkar, "حصن المسلم", "الأبواب كاملة بترتيب الكتاب") {
                openT(com.daftari.app.library.Adhkar2Screen())
            },
        )))

        // ٣) المكتبة
        col.addView(Sys.sectionMuted(ctx, "المكتبة"))
        col.addView(Sys.darkCardOfRows(ctx, listOf(
            Sys.row(ctx, R.drawable.mh_glyph_library, "المكتبة", "كتب ومراجع") {
                openT(com.daftari.app.ui.doors.DoorFragment.of("knowledge"))
            }
        )))

        // ٤) الأقسام
        col.addView(Sys.sectionMuted(ctx, "الأقسام"))
        col.addView(Sys.darkCardOfRows(ctx, listOf(
            Sys.row(ctx, R.drawable.mh_glyph_qibla, "القبلة", "من موقعك") { openT(com.daftari.app.tools.QiblaScreen()) },
            Sys.row(ctx, R.drawable.mh_glyph_khatma, "المواسم والسفر", "تقويم ورمضان") { openT(com.daftari.app.ui.doors.DoorFragment.of("seasons")) },
            Sys.row(ctx, R.drawable.mh_glyph_zakat, "المال والأمانة", "زكاة وميراث") { openT(com.daftari.app.ui.doors.DoorFragment.of("money")) },
            Sys.row(ctx, R.drawable.mh_glyph_hifz, "الأسرة والأطفال", "ختمة عائلية") { openT(com.daftari.app.ui.doors.DoorFragment.of("family")) },
            Sys.row(ctx, R.drawable.mh_glyph_tasks, "حياتي", "مهام وعادات") { openT(com.daftari.app.ui.doors.DoorFragment.of("life")) }
        )))

        // ٥) التطبيق
        col.addView(Sys.sectionMuted(ctx, "التطبيق"))
        col.addView(Sys.darkCardOfRows(ctx, listOf(
            Sys.row(ctx, R.drawable.mh_glyph_day, "الملف الشخصي", "الاسم، الزخرفة الرمزية، مدينتك") {
                openT(com.daftari.app.ui.misc.ProfileScreen())
            },
            Sys.row(ctx, R.drawable.mh_glyph_gear, "الإعدادات", "المظهر، حجم النص، التنبيهات") {
                openT(com.daftari.app.ui.misc.SettingsGridScreen())
            },
            Sys.row(ctx, R.drawable.mh_glyph_home, "بداية يومي", U.digits("${prefs.startHour}", ar) + ":00") {
                val np = NumberPicker(ctx).apply { minValue = 0; maxValue = 23; value = prefs.startHour }
                AlertDialog.Builder(ctx).setTitle("بداية يومي من الساعة").setView(np)
                    .setPositiveButton("تم") { _, _ -> prefs.startHour = np.value; build() }
                    .setNegativeButton("إلغاء", null).show()
            },
            // ٢٣ ديسمبر ٢٠٢٦ — **إعداد «الأرقام» اتشال.** قرار المستخدم: التطبيق كله
            // 1234، والهندي جوّه المصحف بس (`U.ayahNum`). إعداد يخالف القاعدة مش خيار.

            Sys.row(ctx, R.drawable.mh_glyph_library, "النسخ الاحتياطي", "تصدير الدفتر كاملًا أو استيراده") {
                backupDialog()
            },
            Sys.row(ctx, R.drawable.mh_glyph_library, "عن دفتري", "الإصدار والمصادر") {
                openT(LicensesScreen())
            }
        )))

        // ٦) كل الوحدات — قاعدة المستخدم: كل وحدة في التطبيق تتفتح من «المزيد».
        col.addView(Sys.sectionMuted(ctx, "كل الوحدات"))
        val mods = com.daftari.app.ui.design.Modules.ALL
        val modRows = ArrayList<View>(mods.size)
        for (m in mods) modRows.add(
            Sys.row(ctx, moduleIcon(m.icon), m.label) { openT(m.make()) }
        )
        col.addView(Sys.darkCardOfRows(ctx, modRows))

        col.addView(versionLine())
    }

    /** سطر تحت العنوان: تاريخ هجري · المدينة (زي .head .sub في التصميم). */
    private fun headerSub(): String {
        val ar = false
        val today = LocalDate.now()
        val h = try { U.hijri(today, ar) } catch (e: Throwable) { "" }
        val days = arrayOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")
        val dayName = try { days[today.dayOfWeek.value - 1] } catch (e: Throwable) { "" }
        val city = prefs.cityName.ifBlank { "" }
        val head = if (dayName.isBlank()) h else "$dayName $h"
        return if (city.isBlank()) head else "$head · $city"
    }

    /** بلوك الموقع: مدينة + توقيت، أو الحالة الفاضية بزر «تحديد الموقع». */
    private fun locationCard(): LinearLayout {
        val ctx = requireContext()
        val city = prefs.cityName.ifBlank { "" }
        val card = Sys.darkCard(ctx)
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(12), dp(13), dp(12))
        }
        row.addView(Sys.iconCircle(ctx, R.drawable.mh_glyph_qibla))
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = dp(11) }
        }
        if (city.isBlank()) {
            box.addView(Sys.text(ctx, "لم تُحدَّد مدينة", 13.5f, 0xFFE8E4D8.toInt(), bold = true))
            box.addView(Sys.text(ctx, "المواقيت والقبلة محتاجة مدينة", 9.5f, 0xFFA8B0C4.toInt()).apply {
                setPadding(0, dp(2), 0, 0)
            })
            row.addView(box)
            row.addView(pickButton("تحديد الموقع") {
                openT(com.daftari.app.prayer.LocationScreen())
            })
        } else {
            box.addView(Sys.text(ctx, city, 13.5f, 0xFFE8E4D8.toInt(), bold = true))
            box.addView(Sys.text(ctx, "التوقيت " + tzOffset() + " · المواقيت والقبلة محسوبة من هنا", 9.5f, 0xFFA8B0C4.toInt()).apply {
                setPadding(0, dp(2), 0, 0)
            })
            row.addView(box)
            row.addView(Sys.chevron(ctx))
            row.isClickable = true
            row.setOnClickListener { openT(com.daftari.app.prayer.LocationScreen()) }
        }
        card.addView(row)
        return card
    }

    /** فرق التوقيت الحالي عن UTC، بالأرقام اللي المستخدم اختارها. */
    private fun tzOffset(): String = try {
        val off = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000
        val sign = if (off < 0) "−" else "+"
        val h = Math.abs(off) / 60
        val m = Math.abs(off) % 60
        val raw = sign + h + if (m > 0) ":" + String.format(java.util.Locale.ROOT, "%02d", m) else ""
        U.digits(raw)
    } catch (e: Throwable) { "" }

    private fun pickButton(label: String, onClick: () -> Unit): android.widget.TextView =
        Sys.text(requireContext(), label, 11f, 0xFFF5EFE0.toInt(), bold = true, gravity = android.view.Gravity.CENTER).apply {
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF2B4E8C.toInt(), 0xFF162C55.toInt())
            ).apply {
                cornerRadius = Sys.dpf(requireContext(), 9f)
                setStroke(dp(1).coerceAtLeast(1), android.graphics.Color.argb(115, 201, 162, 39))
            }
            isClickable = true
            setOnClickListener { try { onClick() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) } }
        }

    private fun moduleIcon(key: String): Int = when (key) {
        "quran" -> R.drawable.mh_glyph_quran
        "adhkar2" -> R.drawable.mh_glyph_azkar
        "sabha" -> R.drawable.mh_glyph_sebha
        "qibla" -> R.drawable.mh_glyph_qibla
        "library" -> R.drawable.mh_glyph_library
        "day" -> R.drawable.mh_glyph_tasks
        "khatma" -> R.drawable.mh_glyph_khatma
        "hifz" -> R.drawable.mh_glyph_hifz
        "settings" -> R.drawable.mh_glyph_gear
        "zakat" -> R.drawable.mh_glyph_zakat
        else -> R.drawable.mh_glyph_more
    }

    private fun backupDialog() {
        val items = arrayOf("تصدير الدفتر كاملًا (JSON)", "استيراد نسخة احتياطية")
        AlertDialog.Builder(requireContext()).setTitle("النسخ الاحتياطي")
            .setMessage("النسخة فيها إعداداتك ودفاترك وتسجيلاتك وقاعدة المراجعة.\n" +
                "الموقع (الإحداثيات والمدينة) وأصوات النغمات اللي اخترتها مش جواها — دي بتفضل على الجهاز.")
            .setItems(items) { _, w ->
            if (w == 0) exportLauncher.launch("daftari-backup.zip")
            else importLauncher.launch(arrayOf("application/zip", "application/json", "text/*", "*/*"))
        }.setNegativeButton("إلغاء", null).show()
    }

    private fun openT(fr: Fragment) {
        try {
            parentFragmentManager.beginTransaction()
                .replace(com.daftari.app.R.id.container, fr)
                .addToBackStack(null).commit()
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** سطر النسخة: يبان في أي لقطة من الشاشة، فيقدر أي حد يتأكد من نسخة اللي بيشوفها. */
    private fun versionLine(): android.widget.TextView {
        val name = try {
            requireContext().packageManager.getPackageInfo(requireContext().packageName, 0).versionName ?: ""
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); "" }
        return Sys.text(
            requireContext(),
            "نسخة " + U.isolate(U.digits(name)),
            11f, 0xFF8E96AA.toInt(), gravity = android.view.Gravity.CENTER
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
    }

    private fun toast(t: String) = Toast.makeText(requireContext(), t, Toast.LENGTH_SHORT).show()

    private suspend fun buildBackup(): String {
        val root = JSONObject()
        root.put("version", 1)
        val days = JSONArray(); dao.allDays().forEach { d ->
            days.put(JSONObject().apply {
                put("date", d.date); put("intention", d.intention); put("phraseIndex", d.phraseIndex)
                put("q1", d.q1); put("q2", d.q2); put("q3", d.q3); put("q4", d.q4); put("q5", d.q5); put("q6", d.q6)
                put("stars", d.stars); put("extraHours", d.extraHours); put("progress", d.progress); put("updatedAt", d.updatedAt)
            })
        }
        root.put("days", days)
        val tasks = JSONArray(); dao.allTasks().forEach { t ->
            tasks.put(JSONObject().apply { put("id", t.id); put("title", t.title); put("position", t.position); put("active", t.active)
                put("durationMin", t.durationMin); put("anchorKind", t.anchorKind); put("anchorRef", t.anchorRef) })
        }
        root.put("fixed_tasks", tasks)
        val ts = JSONArray(); dao.allTaskStates().forEach { s ->
            ts.put(JSONObject().apply { put("date", s.date); put("taskId", s.taskId); put("done", s.done) })
        }
        root.put("fixed_task_state", ts)
        val ps = JSONArray(); dao.allPrayerStates().forEach { p ->
            ps.put(JSONObject().apply { put("date", p.date); put("prayer", p.prayer); put("done", p.done); put("timeText", p.timeText); put("state", p.state) })
        }
        root.put("prayer_state", ps)
        val ht = JSONArray(); dao.allHourTasks().forEach { h ->
            ht.put(JSONObject().apply { put("date", h.date); put("hour", h.hour); put("task", h.task); put("done", h.done) })
        }
        root.put("hour_tasks", ht)
        run { val p = com.daftari.app.data.Prefs(requireContext())
            root.put("ayah_marks", p.ayahMarksJson)
            root.put("khatma", JSONObject().put("sura", p.khatmaSura).put("ayah", p.khatmaAyah).put("count", p.khatmaCount))
            root.put("prayer_plus", JSONObject().put("pre", p.preReminderMin).put("iqamaOn", p.iqamaOn).put("gap", p.iqamaGapMin)
                .put("silenceOn", p.silenceOn).put("silenceMin", p.silenceMin).put("dhikrOn", p.dhikrOn).put("dhikrMin", p.dhikrIntervalMin)
                .put("quietFrom", p.quietFrom).put("quietTo", p.quietTo).put("jumuahOn", p.jumuahOn).put("jumuahAt", p.jumuahAt)
                .put("fastOn", p.fastOn).put("fastAt", p.fastAt).put("barOn", p.barOn)) }
        root.put("admin_entries", org.json.JSONArray(com.daftari.app.data.Prefs(requireContext()).adminJson))
        // اكتشاف كل ملفات التفضيلات الموجودة (مش قايمة مكتوبة بالإيد): أي مفتاح **مصنَّف**
        // في `SyncPolicy` بيتصدّر تلقائيًا، والمفتاح اللي ملوش تصنيف **بيتحجب** (فشل آمن).
        // مفاتيح `NEVER` (الموقع ومسارات الملفات والتوكنات) بتتمنع،
        // وعددها بيتكتب في الملف عشان يبان إنها مش غايبة بالغلط.
        val d = PrefsDump.dump(requireContext())
        root.put(PrefsDump.BLOCK, d.block)
        root.put("prefs_withheld", d.withheld)
        return root.toString()
    }
    /**
     * تقرير الاستيراد — أرقام محسوبة من الدمج، مش «تم بنجاح».
     * الرسالة الثابتة: الملف بيحل محل الأقدم منه بس، واللي أحدث على الجهاز مش بيتغير.
     */
    private fun reportImport(rep: BackupImport.Report) {
        val ar = false
        val ctx = requireContext()
        val msg = if (!rep.ok) {
            rep.message
        } else buildString {
            append("الملف بيحل محل البيانات الأقدم منه بس. اللي أحدث على جهازك مش هيتغير.\n")
            append("الإعدادات: بيتملا اللي مش موجود عندك بس، وأي إعداد موجود ما بيتغيّرش.\n\n")
            append("جديد: ").append(U.digits("${rep.added}", ar))
            append(" · اتحدّث: ").append(U.digits("${rep.updated}", ar))
            append(" · زي ما هو: ").append(U.digits("${rep.unchanged}", ar))
            append(" · اتمسح: ").append(U.digits("${rep.deleted}", ar))
            if (rep.skipped > 0) append("\nاتخطّى: ").append(U.digits("${rep.skipped}", ar))
                .append(" (موجود على جهازك ومش معروف وقت تعديله في الملف)")
            if (rep.prefsRestored > 0) append("\nإعدادات مستعادة: ").append(U.digits("${rep.prefsRestored}", ar)).append(" مفتاح")
            if (rep.prefsKept > 0) append(" · موجود عندك وسيبناه: ").append(U.digits("${rep.prefsKept}", ar))
            if (rep.unknownBlocks.isNotEmpty())
                append("\n\nفيه بلوكات في الملف النسخة دي مش بتفهمها وفضلت على حالها: ")
                    .append(rep.unknownBlocks.joinToString(" · "))
        }
        try {
            AlertDialog.Builder(ctx).setTitle(if (rep.ok) "الاستيراد" else "الملف مش مقروء")
                .setMessage(msg).setPositiveButton("تم") { _, _ -> build() }.show()
        } catch (e: Throwable) { toast(msg) }
    }

    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
