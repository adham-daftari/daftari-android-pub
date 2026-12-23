package com.daftari.app.tools

import com.daftari.app.ui.design.AppColors
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.AppDb
import com.daftari.app.data.PrayerState
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.ui.design.Ui
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Date

// ---------------- المفكرات: دعاء، شخصية، أهداف ----------------
class JournalScreen : ToolScreen() {
    companion object { fun make(kind: String) = JournalScreen().apply { arguments = android.os.Bundle().apply { putString("kind", kind) } } }
    private val k get() = arguments?.getString("kind") ?: "dua"
    override val screenTitle get() = when (k) { "dua" -> "مفكرة الدعاء"; "note" -> "مفكرتي الشخصية"; else -> "أهدافي" }
    override fun needsLock() = k != "goal"
    private val doneLabel get() = when (k) { "dua" -> "تحقق وأحمد الله"; "note" -> "تمت"; else -> "تحقق الهدف" }
    override fun render(ctx: Context, col: LinearLayout) {
        val st = T.Store(ctx, "journal_$k")
        col.addView(Ui.muted(ctx, when (k) {
            "dua" -> "اكتب دعواتك وتاريخها، وعلّم ما تحقق منها لتحمد الله عليه. تبقى على جهازك ويدخل فيها بقفل جهازك."
            "note" -> "مفكرة خاصة على جهازك فقط، بقفل جهازك."
            else -> "أهدافك الطويلة، قسّمها لخطوات صغيرة في عنوان واحد لكل خطوة."
        }))
        col.addView(Ui.button(ctx, "+ إضافة") { form("إضافة", listOf(if (k == "goal") "الهدف أو الخطوة" else "النص")) { v ->
            if (v[0].isNotBlank()) { st.add(JSONObject().put("text", v[0]).put("date", T.today()).put("done", false)); draw() } } })
        val l = st.list().sortedByDescending { it.optString("date") }
        if (k == "dua") col.addView(Ui.card(ctx, true).also { c -> c.addView(Ui.body(ctx, "دعوات: " + com.daftari.app.U.digits(l.size.toString()) + "   •   تحققت: " + com.daftari.app.U.digits(l.count { it.optBoolean("done") }.toString()), 15f)) })
        if (l.isEmpty()) col.addView(Ui.muted(ctx, "لا شيء بعد."))
        l.forEach { e ->
            col.addView(lineRow(ctx, e.optString("text"), e.optString("date") + (if (e.optBoolean("done")) "  ✓ " + doneLabel else ""), {
                AlertDialog.Builder(ctx).setItems(arrayOf(if (e.optBoolean("done")) "إلغاء العلامة" else doneLabel, "تعديل", "حذف")) { _, w ->
                    val id = e.optString("id")
                    when (w) {
                        0 -> { st.update(id) { it.put("done", !it.optBoolean("done")) }; draw() }
                        1 -> form("تعديل", listOf("النص"), listOf(e.optString("text"))) { v -> st.update(id) { it.put("text", v[0]) }; draw() }
                        else -> confirm("حذف هذا العنصر؟") { st.remove(id); draw() }
                    }
                }.show() }))
        }
    }
}

// ---------------- الأسرة: نجوم يومية وختمة عائلية ----------------
class FamilyScreen : ToolScreen() {
    override val screenTitle = "الأسرة: نجوم وختمة عائلية"
    private fun st(ctx: Context): JSONObject = try { JSONObject(T.sp(ctx).getString("family_state", "{}")!!) } catch (e: Exception) { JSONObject() }
    private fun save(ctx: Context, o: JSONObject) { T.sp(ctx).edit().putString("family_state", o.toString()).apply() }
    private fun members(o: JSONObject): JSONArray = o.optJSONArray("members") ?: JSONArray().also { o.put("members", it) }
    private fun items(o: JSONObject): List<String> { val a = o.optJSONArray("items") ?: return listOf("صلّى في وقتها", "قرأ وِرده", "قال أذكاره", "برّ والديه"); return (0 until a.length()).map { a.getString(it) } }
    override fun render(ctx: Context, col: LinearLayout) {
        val o = st(ctx); val ms = members(o); val its = items(o); val today = T.today()
        col.addView(Ui.muted(ctx, "ملفات أفراد الأسرة على هذا الجهاز فقط، ولا تُرسل لأحد. النجوم تشجيع لا مسابقة. بنود اليوم يمكنك تعديلها."))
        col.addView(Ui.button(ctx, "+ إضافة فرد") { form("اسم الفرد", listOf("الاسم")) { v -> if (v[0].isNotBlank()) {
            ms.put(JSONObject().put("name", v[0]).put("juz", "0".repeat(30)).put("owner", JSONArray()).put("stars", JSONObject())); save(ctx, o); draw() } } })
        col.addView(Ui.button(ctx, "تعديل بنود اليوم") { form("البنود (افصل بينها بفاصلة)", listOf("البنود"), listOf(its.joinToString("، "))) { v ->
            val l = v[0].split(Regex("[،,]")).map { it.trim() }.filter { it.isNotEmpty() }
            if (l.isNotEmpty()) { o.put("items", JSONArray(l)); save(ctx, o); draw() } } })
        if (ms.length() == 0) col.addView(Ui.muted(ctx, "أضف أفراد الأسرة لتبدأ."))
        for (i in 0 until ms.length()) {
            val m = ms.getJSONObject(i); val stars = m.optJSONObject("stars") ?: JSONObject().also { m.put("stars", it) }
            val mask = stars.optString(today, "0".repeat(its.size)).padEnd(its.size, '0')
            val c = Ui.card(ctx, true)
            val week = (0 until 7).sumOf { d -> stars.optString(LocalDate.now().minusDays(d.toLong()).toString(), "").count { it == '1' } }
            c.addView(Ui.heading(ctx, m.getString("name") + "   ★ " + mask.count { it == '1' } + " اليوم   •   " + week + " هذا الأسبوع"))
            its.forEachIndexed { k, label ->
                c.addView(Ui.check(ctx, label, mask[k] == '1') { on -> val cs = mask.toCharArray(); cs[k] = if (on) '1' else '0'; stars.put(today, String(cs)); save(ctx, o); if (on) T.logAction(ctx, "family") })
            }
            c.addView(Ui.muted(ctx, "اضغط مطولًا على الاسم في قائمة الختمة أسفل لحذفه"))
            col.addView(c)
        }
        // الختمة العائلية
        col.addView(Ui.heading(ctx, "الختمة العائلية (30 جزءًا)"))
        if (ms.length() > 0) {
            col.addView(Ui.button(ctx, "وزّع الأجزاء على الأفراد بالتساوي") {
                for (i in 0 until ms.length()) ms.getJSONObject(i).put("owner", JSONArray())
                for (j in 0 until 30) { val m = ms.getJSONObject(j % ms.length()); m.getJSONArray("owner").put(j + 1) }
                save(ctx, o); draw() })
            var doneTotal = 0
            for (i in 0 until ms.length()) {
                val m = ms.getJSONObject(i); val own = m.optJSONArray("owner") ?: JSONArray(); val mask = m.optString("juz", "0".repeat(30)).padEnd(30, '0').toCharArray()
                val c = Ui.card(ctx)
                c.addView(Ui.body(ctx, m.getString("name") + ": الأجزاء " + (0 until own.length()).joinToString("، ") { "${com.daftari.app.U.digits(own.getInt(it).toString())}" }, 14f).also { it.setOnLongClickListener { _ ->
                    confirm("حذف ${m.getString("name")}؟") { val na = JSONArray(); for (q in 0 until ms.length()) if (q != i) na.put(ms.getJSONObject(q)); o.put("members", na); save(ctx, o); draw() }; true } })
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                for (q in 0 until own.length()) {
                    val j = own.getInt(q); val d = mask[j - 1] == '1'; if (d) doneTotal++
                    row.addView(TextView(ctx).apply { text = "$j"; textSize = 15f; gravity = Gravity.CENTER; setPadding(T.dp(ctx, 10), T.dp(ctx, 8), T.dp(ctx, 10), T.dp(ctx, 8)); isClickable = true
                        setTextColor(if (d) Color.WHITE else ctx.resources.getColor(R.color.ink, null))
                        background = GradientDrawable().apply { cornerRadius = T.dp(ctx, 10).toFloat(); setColor(if (d) AppColors.c_1b7f5f else 0x22888888) }
                        contentDescription = "الجزء " + com.daftari.app.U.digits("$j") + (if (d) " تم" else "")
                        setOnClickListener { mask[j - 1] = if (d) '0' else '1'; m.put("juz", String(mask)); save(ctx, o); if (!d) T.logAction(ctx, "wird"); draw() } },
                        LinearLayout.LayoutParams(-2, -2).apply { marginEnd = T.dp(ctx, 6) })
                }
                val hs = android.widget.HorizontalScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt()); addView(row); isHorizontalScrollBarEnabled = false }
                c.addView(hs); col.addView(c)
            }
            col.addView(Ui.card(ctx, true).also { c -> c.addView(Ui.body(ctx, "المنجز: " + com.daftari.app.U.digits("$doneTotal") + " من " + com.daftari.app.U.digits(com.daftari.app.library.Khatma.TOTAL_JUZ.toString()) + " جزءًا", 17f))
                if (doneTotal == com.daftari.app.library.Khatma.TOTAL_JUZ) c.addView(Ui.muted(ctx, "تمّت الختمة. تقبّل الله منكم. لم نضف نص دعاء الختم لعدم وجود مصدر مرخّص له ضمن بياناتنا؛ يمكنك إضافته من لوحة الإدارة بمصدره.")) })
            col.addView(Ui.button(ctx, "مشاركة خطة الختمة كنص") {
                val sb = StringBuilder("خطة الختمة العائلية:\n")
                for (i in 0 until ms.length()) { val m = ms.getJSONObject(i); val own = m.optJSONArray("owner") ?: JSONArray(); sb.append(m.getString("name")).append(": ").append((0 until own.length()).joinToString("، ") { "${com.daftari.app.U.digits(own.getInt(it).toString())}" }).append("\n") }
                try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, sb.toString()), "مشاركة")) } catch (e: Throwable) { CrashGuard.log(e) } })
        }
    }
}

// ---------------- عدّاد الركعات ----------------
class RakatScreen : ToolScreen() {
    override val screenTitle = "عدّاد الركعات"
    // العدّاد بيتحفظ في التفضيلات مع كل زيادة. قبل كده كان `private var` على الشاشة، فأي دوران
    // أو رجوع من الخلفية بيرجّعه صفر — والمستخدم واقف في الصلاة يعدّ من الأول.
    private var count = 0; private var target = 2; private var prox = false; private var sm: SensorManager? = null; private var lastNear = 0L
    private fun save(ctx: Context) { try { val p = com.daftari.app.data.Prefs(ctx); p.rakatCount = count; p.rakatTarget = target } catch (e: Throwable) {} }
    private val listener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) { val near = e.values[0] < (e.sensor.maximumRange.coerceAtMost(5f)); val now = System.currentTimeMillis()
            if (near && now - lastNear > 1500) { lastNear = now; activity?.runOnUiThread { bump() } } }
        override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    }
    private var numView: TextView? = null
    override fun render(ctx: Context, col: LinearLayout) {
        val saved = com.daftari.app.data.Prefs(ctx)
        count = saved.rakatCount; target = saved.rakatTarget
        col.addView(Ui.muted(ctx, "اختر الصلاة ثم اضغط الشاشة (أو قرّب يدك من أعلى الهاتف إن فعّلت الاستشعار) عند كل ركعة. يهتز الهاتف عند كل ركعة، ويُسجَّل إتمام الصلاة في سجلك."))
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        // التحديد كان بالرقم: `target == r`. «الفجر» و«نافلة 2» الاتنين ٢ ركعة، فكانوا
        // بيتعلّموا مختارين مع بعض. التحديد بقى بالاسم، والاسم بيتحفظ.
        val picked = saved.getS("rakat_prayer").orEmpty().ifBlank { "الفجر" }
        listOf("الفجر" to 2, "الظهر" to 4, "العصر" to 4, "المغرب" to 3, "العشاء" to 4, "نافلة 2" to 2).forEach { (n, r) ->
            val on = n == picked
            row.addView(TextView(ctx).apply { text = n; textSize = 14f; setPadding(T.dp(ctx, 12), T.dp(ctx, 10), T.dp(ctx, 12), T.dp(ctx, 10)); isClickable = true
                setTextColor(if (on) Color.WHITE else ctx.resources.getColor(R.color.ink, null))
                background = GradientDrawable().apply { cornerRadius = T.dp(ctx, 16).toFloat(); setColor(if (on) AppColors.c_1b7f5f else 0x22888888) }
                setOnClickListener { saved.putS("rakat_prayer", n); target = r; count = 0; save(ctx); draw() } }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = T.dp(ctx, 6) })
        }
        col.addView(android.widget.HorizontalScrollView(ctx).apply { addView(row); isHorizontalScrollBarEnabled = false })
        val big = Ui.card(ctx, true).apply { isClickable = true; setOnClickListener { bump() }; minimumHeight = T.dp(ctx, 260) }
        // «0 / 2» كانت بتتعرض «2 / 0» في RTL. العزل LTR بيحفظ الترتيب.
        val n = TextView(ctx).apply { text = "\u2066" + digits(ctx, count) + " / " + digits(ctx, target) + "\u2069"; textSize = 64f; gravity = Gravity.CENTER; setTextColor(ctx.resources.getColor(R.color.accent_text, null)) }
        numView = n; big.gravity = Gravity.CENTER; big.addView(n); big.addView(Ui.muted(ctx, "اضغط هنا لكل ركعة").apply { gravity = Gravity.CENTER })
        col.addView(big)
        // ITM-0137: حالة الحساس بتتقال على الشاشة، مش توست بيطير. جهاز بلا حساس
        // بيكمّل باللمس، والسطر بيقول له كده — مش بيسيب الشاشة تفشل في السكوت.
        val proxSensor = ctx.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        if (proxSensor == null) {
            col.addView(Ui.muted(ctx, "جهازك بلا حساس قرب — العدّ باللمس، والشاشة شغالة عادي."))
        } else {
            val rp = com.daftari.app.data.Prefs(ctx)
            if (rp.rakatProximity && !prox) {
                sm = ctx.getSystemService(SensorManager::class.java)
                sm?.registerListener(listener, proxSensor, SensorManager.SENSOR_DELAY_NORMAL)
                prox = true
            }
            col.addView(Ui.button(ctx, "الاستشعار بالقرب: " + (if (prox) "مفعّل" else "متوقف")) { toggleProx(ctx) })
        }
        col.addView(Ui.button(ctx, "تصفير") { count = 0; save(ctx); draw() })
    }
    private fun bump() {
        val ctx = context ?: return
        count++; save(ctx); numView?.text = digits(ctx, count) + " / " + digits(ctx, target)
        try { val v = ctx.getSystemService(Vibrator::class.java); if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(if (count >= target) 400 else 80, VibrationEffect.DEFAULT_AMPLITUDE)) } catch (e: Throwable) {}
        if (count >= target) { T.logAction(ctx, "rakat_prayers"); T.toast(ctx, "تمّت الصلاة، تقبّل الله"); count = 0; save(ctx)
            numView?.postDelayed({ numView?.text = digits(ctx, count) + " / " + digits(ctx, target) }, 600) }
    }

    /** الأرقام بتحترم إعداد المستخدم — كانت بتتطبع غربية ٦٤sp وسط واجهة عربية. */
    private fun digits(ctx: Context, n: Int): String =
        com.daftari.app.U.digits(n.toString())
    private fun toggleProx(ctx: Context) {
        val rp = com.daftari.app.data.Prefs(ctx)
        if (prox) { sm?.unregisterListener(listener); prox = false; rp.rakatProximity = false } else {
            sm = ctx.getSystemService(SensorManager::class.java); val s = sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
            if (s == null) T.toast(ctx, "جهازك بلا حساس قرب") else { sm?.registerListener(listener, s, SensorManager.SENSOR_DELAY_NORMAL); prox = true; rp.rakatProximity = true }
        }
        draw()
    }
    override fun onResume() { super.onResume(); requireActivity().window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    override fun onPause() { super.onPause(); requireActivity().window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); sm?.unregisterListener(listener); prox = false }
}

// ---------------- وضع الخشوع ----------------
class KhushuScreen : ToolScreen() {
    override val screenTitle = "وضع الخشوع"
    private var timer: android.os.CountDownTimer? = null
    private var prevFilter = -1
    private var running = false
    private var black: TextView? = null
    /** سبب عدم كتم الإشعارات في الجلسة الحالية — فاضي = مكتومة. */
    private var dndNote = ""

    override fun render(ctx: Context, col: LinearLayout) {
        col.addView(Ui.muted(ctx, "شاشة سوداء هادئة بلا شيء يشغلك، تبقى مضاءة بأقل سطوع للمدة التي تختارها. إن منحتَ التطبيق صلاحية «عدم الإزعاج» فسيكتم الإشعارات خلال الجلسة ثم يعيد وضعك. لا تلاوة في هذه الشاشة: شغّل التلاوة من المصحف قبل الدخول إن أردت."))
        val canDnd = com.daftari.app.prayer.PrayerPlus.canSilence(ctx)
        col.addView(Ui.muted(ctx, if (canDnd) "صلاحية عدم الإزعاج: ممنوحة" else "صلاحية عدم الإزعاج: غير ممنوحة (الإشعارات ستظهر كالمعتاد)"))
        // ٢٣ ديسمبر ٢٠٢٦ — «بدائل» في البند: لما الكتم مش ممكن، الشاشة السودا بتشتغل عادي
        // بالعدّاد وبتقول الحقيقة، والصلاحية بتتطلب من هنا بدل ما المستخدم يدوّر عليها.
        // الصيام بالشاشة مش مشروط بالكتم — الكتم ميزة إضافية.
        if (!canDnd) col.addView(Ui.button(ctx, "امنح صلاحية عدم الإزعاج") {
            try { ctx.startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
            catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, "افتح إعدادات النظام › إشعارات › صلاحية عدم الإزعاج") }
        })
        for (m in listOf(15, 30, 60, 120)) col.addView(Ui.button(ctx, "ابدأ " + com.daftari.app.U.digits("$m") + " دقيقة") { start(ctx, m, canDnd) })
        // «نوافذ محددة»: مدة حرة غير الأربعة الجاهزة.
        col.addView(Ui.button(ctx, "مدة أخرى") {
            val box = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(B2dp(ctx, 18), B2dp(ctx, 8), B2dp(ctx, 18), 0)
            }
            val f = android.widget.EditText(ctx).apply {
                hint = "الدقايق (1–600)"
                textSize = 15f
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
            }
            box.addView(f)
            AlertDialog.Builder(ctx).setTitle("مدة وضع الخشوع").setView(box)
                .setPositiveButton("ابدأ") { _, _ ->
                    val m = com.daftari.app.U.latin(f.text.toString().trim()).toIntOrNull()
                    if (m == null || m < 1 || m > 600) T.toast(ctx, "اكتب مدة بين 1 و600 دقيقة")
                    else start(ctx, m, canDnd)
                }
                .setNegativeButton("إلغاء", null).show()
        })
    }

    private fun B2dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    private fun start(ctx: Context, min: Int, dnd: Boolean) {
        val act = requireActivity()
        val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
        dndNote = ""
        if (!dnd) {
            dndNote = "الإشعارات مش مكتومة — الصلاحية مش ممنوحة"
        } else try {
            prevFilter = nm.currentInterruptionFilter
            nm.setInterruptionFilter(android.app.NotificationManager.INTERRUPTION_FILTER_ALARMS)
            // الفلتر ممكن يترفض بصمت لو الصلاحية سُحبت بعد الفحص — فبنسأل النظام تاني.
            if (nm.currentInterruptionFilter != android.app.NotificationManager.INTERRUPTION_FILTER_ALARMS) {
                dndNote = "الإشعارات مش مكتومة — النظام رفض تغيير الفلتر"
            }
        } catch (e: Throwable) {
            CrashGuard.log(e)
            // فشل الكتم بيتقال وسببه، ومش بنحاول تاني بصمت.
            dndNote = "تعذّر كتم الإشعارات: " + (e.message ?: e.javaClass.simpleName)
        }
        act.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        act.window.attributes = act.window.attributes.also { it.screenBrightness = 0.01f }
        // مفيش شريط تنقّل سفلي بعد قرار المستخدم، فمش محتاج نخفيه وقت الخشوع
        running = true
        // ٢٣ ديسمبر ٢٠٢٦ — النص كان `AppColors.c_3a3a3a` (رمادي 3A3A3A) وده لون برّه اللوحة:
        // «التوكن مش تصريح مرور». على الشاشة السودة، الرمادي المعتمد هو `DesignTokens.MUTED` (A8B0C4).
        val tv = TextView(ctx).apply {
            setBackgroundColor(Color.BLACK); setTextColor(com.daftari.app.ui.design.DesignTokens.MUTED); textSize = 28f; gravity = Gravity.CENTER
            text = label(min * 60_000L)
            isClickable = true; setOnClickListener { stop() }
        }
        black = tv
        (col.parent as? android.view.ViewGroup)?.let { it.removeAllViews(); it.addView(tv, android.view.ViewGroup.LayoutParams(-1, -1)) }
        timer = object : android.os.CountDownTimer(min * 60_000L, 1000) {
            override fun onTick(ms: Long) { tv.text = label(ms) }
            override fun onFinish() { stop() }
        }.start()
    }

    /** نص الشاشة السودا: الوقت + سبب عدم الكتم (لو موجود) + طريقة الخروج. */
    private fun label(ms: Long): String {
        val h = ms / 3_600_000L
        val m = (ms / 60_000L) % 60
        val s = (ms / 1000L) % 60
        val clock = if (h > 0) String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, s)
        else String.format(java.util.Locale.ROOT, "%d:%02d", m, s)
        val note = if (dndNote.isBlank()) "" else dndNote + "\n"
        return com.daftari.app.U.digits(clock) + "\n" + note + "اضغط الشاشة للخروج"
    }

    private fun stop() {
        if (!running) return; running = false
        timer?.cancel()
        try { val act = activity ?: return
            act.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            act.window.attributes = act.window.attributes.also { it.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
            if (prevFilter > 0) act.getSystemService(android.app.NotificationManager::class.java).setInterruptionFilter(prevFilter)
            T.logAction(act, "khushu")
            try { parentFragmentManager.popBackStack() } catch (e: Throwable) {}
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
    override fun onDestroyView() { stop(); super.onDestroyView() }
}

// ---------------- وضع المسافر ----------------
class TravelerScreen : ToolScreen() {
    override val screenTitle = "وضع المسافر"
    private val zones = mapOf("مكة المكرمة" to "Asia/Riyadh", "المدينة المنورة" to "Asia/Riyadh", "الرياض" to "Asia/Riyadh", "عمّان" to "Asia/Amman", "دبي" to "Asia/Dubai")
    private var city = ""
    override fun render(ctx: Context, col: LinearLayout) {
        val prefs = Prefs(ctx)
        col.addView(Ui.muted(ctx, "مواقيت الصلاة تُحسب على الجهاز بالخوارزمية، فتعمل بلا إنترنت لأي مدينة. اختر وجهتك لترى جدول 30 يومًا، وفيه الأوقات بتوقيت الوجهة."))
        col.addView(Ui.button(ctx, if (city.isBlank()) "اختر المدينة" else "الوجهة: $city") {
            val names = PrayerEngine.CITIES.keys.toTypedArray()
            AlertDialog.Builder(ctx).setItems(names) { _, w -> city = names[w]; draw() }.show() })
        if (city.isNotBlank()) {
            val (la, lo) = PrayerEngine.CITIES[city]!!
            val zone = java.util.TimeZone.getTimeZone(zones[city] ?: "Africa/Cairo")
            val f = java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).apply { timeZone = zone }
            col.addView(Ui.muted(ctx, "الطريقة: " + PrayerEngine.methodLabel(prefs.method) + " • المدينة: " + city))
            for (d in 0 until 30) {
                val date = LocalDate.now().plusDays(d.toLong()); val t = PrayerEngine.timesFor(la, lo, prefs.method, prefs.madhhab, date, zone.toZoneId())
                val c = Ui.card(ctx); c.addView(Ui.body(ctx, U.gregorian(date, false), 14f))
                c.addView(Ui.muted(ctx, PrayerEngine.PRAYERS.joinToString("   ") { it + " " + f.format(t[it]!!) }))
                col.addView(c)
            }
        }
    }
}

// ---------------- المساجد القريبة (OpenStreetMap) ----------------
class MosquesScreen : ToolScreen() {
    override val screenTitle = "أقرب المساجد"
    override fun render(ctx: Context, col: LinearLayout) {
        val prefs = Prefs(ctx)
        col.addView(Ui.muted(ctx, "تُجلب المساجد من خريطة OpenStreetMap حول موقعك المضبوط في التطبيق (" + prefs.cityName + ") عند الضغط على «بحث». هذا الجلب الوحيد الذي يتصل بالإنترنت هنا ويرسل إحداثيات موقعك فقط لخادم الخريطة. آخر نتيجة تُحفظ للعرض بلا إنترنت. الخريطة يضيفها متطوعون فقد تنقص مساجد أو أسماء."))
        col.addView(Ui.button(ctx, "بحث (نصف قطر 2 كم)") { search(ctx, prefs.lat, prefs.lon, 2000) })
        col.addView(Ui.button(ctx, "بحث أوسع (5 كم)") { search(ctx, prefs.lat, prefs.lon, 5000) })
        val cache = T.sp(ctx).getString("mosques_cache", null)
        if (cache != null) try { show(ctx, col, Mosques.parse(cache, prefs.lat, prefs.lon), "آخر نتيجة محفوظة") } catch (e: Throwable) { CrashGuard.log(e) }
        col.addView(Ui.muted(ctx, "© مساهمو OpenStreetMap، الرخصة ODbL: https://www.openstreetmap.org/copyright"))
    }
    private fun show(ctx: Context, col: LinearLayout, l: List<Mosque>, head: String) {
        col.addView(Ui.heading(ctx, head + " (" + com.daftari.app.U.digits(l.size.toString()) + ")"))
        l.take(40).forEach { m -> col.addView(lineRow(ctx, m.name, "على بعد " + (if (m.meters >= 1000) com.daftari.app.U.digits(String.format(java.util.Locale.ROOT, "%.1f", m.meters / 1000.0)) + " كم" else com.daftari.app.U.digits("${m.meters}") + " م") + " • اضغط لفتحه في الخرائط", {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:${m.lat},${m.lon}?q=${m.lat},${m.lon}(" + Uri.encode(m.name) + ")") /* digits-ok: URI لخريطة مش نص معروض */)) } catch (e: Throwable) { T.toast(ctx, "لا يوجد تطبيق خرائط") } })) }
    }
    private fun search(ctx: Context, lat: Double, lon: Double, r: Int) {
        T.toast(ctx, "جارٍ البحث…")
        viewLifecycleOwner.lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                if (!com.daftari.app.build.sys.SysBOffline.allowed(ctx)) return@withContext null
                try {
                    val u = java.net.URL("https://overpass-api.de/api/interpreter"); val c = u.openConnection() as java.net.HttpURLConnection
                    c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 40000; c.setRequestProperty("User-Agent", "Daftari/3.6 (personal app)")
                    c.outputStream.use { it.write(("data=" + java.net.URLEncoder.encode(Mosques.query(lat, lon, r), "UTF-8")).toByteArray()) }
                    if (c.responseCode != 200) null else c.inputStream.bufferedReader().use { it.readText() }
                } catch (e: Throwable) { null }
            }
            if (!isAdded) return@launch
            if (res == null) { T.toast(ctx, "تعذّر الاتصال بخادم الخريطة الآن. جرّب لاحقًا."); return@launch }
            T.sp(ctx).edit().putString("mosques_cache", res).apply(); draw()
        }
    }
}

// ---------------- الأصوات والتراخيص ----------------
fun licLabel(k: String): String = when (k) {
    "credit" -> "الإسناد"; "licence" -> "الرخصة"; "licence_url" -> "رابط الرخصة"; "source" -> "المصدر"
    "dataset" -> "مجموعة البيانات"; "note" -> "ملاحظة"; "file" -> "الملف"; "title" -> "العنوان"
    "author" -> "المؤلف"; "reciter" -> "القارئ"; "name" -> "الاسم"; "url" -> "الرابط"; "id" -> "المعرّف"
    "page" -> "صفحة المصدر"; "text" -> "النص"; "attribution" -> "حقوق النسب"
    "licenceUrl" -> "رابط الرخصة"; "shipped" -> "مضمّنة في التطبيق"; "use" -> "الاستخدام"; else -> k
}

/**
 * صور المساجد: النسبة إلزامية برخصة CC BY-SA. تُقرأ من `assets/mosque/photos.json`،
 * والاختبار MosquePhotoCreditTest بيفشل لو صورة دخلت الحزمة ومفيش لها سطر هنا.
 */
fun mosqueCredits(ctx: Context, col: LinearLayout) {
    try {
        val js = JSONObject(ctx.assets.open("mosque/photos.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val c = Ui.card(ctx, true)
        c.addView(Ui.heading(ctx, "صور المساجد"))
        c.addView(Ui.muted(ctx, js.optString("note")))
        val arr = js.optJSONArray("items") ?: org.json.JSONArray()
        var shipped = 0
        for (i in 0 until arr.length()) {
            val e = arr.getJSONObject(i)
            val isIn = e.optBoolean("shipped")
            if (isIn) shipped++
            c.addView(Ui.divider(ctx))
            c.addView(Ui.body(ctx, e.optString("title"), 13f))
            c.addView(Ui.body(ctx, "المؤلف: " + e.optString("author"), 12f))
            c.addView(Ui.body(ctx, "الرخصة: " + e.optString("licence"), 12f))
            c.addView(Ui.link(ctx, e.optString("page")))
            c.addView(Ui.body(ctx, if (isIn) "مضمّنة في التطبيق" else "غير مضمّنة (" + e.optString("use") + ")", 11f))
        }
        if (shipped == 0) c.addView(Ui.muted(ctx, "لا توجد صورة مسجد مضمّنة في التطبيق حاليًا. الصور أعلاه سجل للمرشحات ومصادرها."))
        col.addView(c)
    } catch (e: Throwable) { CrashGuard.log(e) }
}

class LicencesScreen : ToolScreen() {
    override val screenTitle = "الأصوات والتراخيص"
    override fun render(ctx: Context, col: LinearLayout) {
        col.addView(Ui.muted(ctx, "كل صوت مضمّن في التطبيق له سجل هنا: صاحبه ومصدره ورخصته. لا نشغّل صوتًا بلا سجل. الملفات التي تضيفها أنت من جهازك تبقى عندك فقط ولا تُرفع."))
        fun dump(title: String, path: String) {
            try {
                val js = JSONObject(ctx.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() })
                val c = Ui.card(ctx, true); c.addView(Ui.heading(ctx, title))
                for (k in listOf("credit", "licence", "licence_url", "source", "dataset", "note")) if (js.has(k)) c.addView(Ui.body(ctx, licLabel(k) + ": " + js.optString(k), 13f))
                val arr = js.optJSONArray("items") ?: js.optJSONArray("clips")
                if (arr != null) for (i in 0 until arr.length()) { val e = arr.getJSONObject(i); c.addView(Ui.divider(ctx))
                    c.addView(Ui.body(ctx, e.keys().asSequence().filter { e.optString(it).isNotBlank() }.joinToString("\n") { licLabel(it) + ": " + e.optString(it) }, 12f)) }
                col.addView(c)
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        try {
            val sb = JSONObject(ctx.assets.open("docs/sbom.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val c = Ui.card(ctx, true); c.addView(Ui.heading(ctx, "مواد البرمجيات"))
            val deps = sb.optJSONArray("dependencies") ?: org.json.JSONArray()
            val byLic = LinkedHashMap<String, Int>()
            for (i in 0 until deps.length()) {
                val l = deps.getJSONObject(i).optString("licence"); byLic[l] = (byLic[l] ?: 0) + 1
            }
            val arD = false
            c.addView(Ui.body(ctx, "المكتبات المسجّلة: " + com.daftari.app.U.digits(deps.length().toString(), arD), 13f))
            for ((lic, cnt) in byLic) c.addView(Ui.body(ctx, lic + ": " + com.daftari.app.U.digits(cnt.toString(), arD), 12f))
            for (i in 0 until deps.length()) {
                val o = deps.getJSONObject(i)
                c.addView(Ui.body(ctx, o.optString("artifact") + " " + o.optString("version") + " — " + o.optString("licence") + " — " + o.optString("purpose"), 12f))
            }
            val fonts = sb.optJSONArray("fonts")
            if (fonts != null) for (i in 0 until fonts.length()) {
                val o = fonts.getJSONObject(i)
                c.addView(Ui.body(ctx, "خط " + o.optString("name") + " — " + o.optString("licence"), 12f))
            }
            c.addView(Ui.muted(ctx, "البناء يفشل لو دخلت مكتبة بلا ترخيص أو بترخيص يمنع التوزيع أو بلا سبب استعمال، أو لو ظهرت مكتبة تتبع أو ذكاء اصطناعي."))
            col.addView(c)
        } catch (e: Throwable) { CrashGuard.log(e) }
        dump("أذان (ويكيميديا كومنز)", "adhan/sources.json")
        mosqueCredits(ctx, col)
        val r = Ui.card(ctx); r.addView(Ui.heading(ctx, "التلاوات"))
        r.addView(Ui.body(ctx, "تُبثّ من روابط mp3quran.net الرسمية مع اسم القارئ، ولا نحمّلها ولا نعيد توزيعها. ختمة الآية (الأحزاب 56) بصوت العفاسي اختيارية ومطفأة افتراضيًا ومن mp3quran.net بالبث فقط.", 13f))
        col.addView(r)
        val dir = java.io.File(ctx.filesDir, "admin_audio"); val files = dir.listFiles()?.toList() ?: emptyList()
        val u = Ui.card(ctx); u.addView(Ui.heading(ctx, "ملفاتك المستوردة (" + com.daftari.app.U.digits(files.size.toString()) + ")"))
        if (files.isEmpty()) u.addView(Ui.muted(ctx, "لم تستورد ملفات. تضيفها من لوحة الإدارة أو من إعدادات أصوات الأذان والتنبيهات."))
        files.forEach { f -> u.addView(Ui.button(ctx, "حذف: " + f.name.takeLast(40)) { confirm("حذف الملف نهائيًا من التطبيق؟") { f.delete(); draw() } }) }
        col.addView(u)
    }
}


// ---------------- أوقات النهي (محسوبة من مواقيت اليوم) ----------------
object Nahy {
    data class Win(val title: String, val from: Date, val to: Date)
    /** النوافذ الثلاثة من مواقيت اليوم: من الفجر إلى الشروق، وعند الاستواء (قبل الظهر بقليل إلى دخوله)، ومن العصر إلى المغرب */
    fun windows(t: Map<String, Date>): List<Win> {
        val out = ArrayList<Win>()
        val fajr = t["الفجر"]!!; val sun = t["الشروق"]!!; val dhuhr = t["الظهر"]!!; val asr = t["العصر"]!!; val mag = t["المغرب"]!!
        out.add(Win("من طلوع الفجر إلى الشروق", fajr, sun))
        out.add(Win("وقت الاستواء (قبل الظهر)", Date(dhuhr.time - 5 * 60_000L), dhuhr))
        out.add(Win("من العصر إلى المغرب", asr, mag))
        return out
    }
    fun hm(d: Date): String { val c = java.util.Calendar.getInstance(); c.time = d; return U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))) }
}

class NahyScreen : ToolScreen() {
    override val screenTitle = "أوقات النهي عن الصلاة"
    override fun render(ctx: Context, col: LinearLayout) {
        val prefs = Prefs(ctx); val today = LocalDate.now()
        val t = PrayerEngine.timesFor(prefs, today)
        col.addView(Ui.muted(ctx, "محسوبة آليًا من مواقيت يومك في التطبيق (الفجر والشروق والظهر والعصر والمغرب). هذا تذكير زمني حسابي، وليس فتوى؛ لتفاصيل الحكم راجع عالمًا موثوقًا."))
        for (w in Nahy.windows(t)) {
            val c = Ui.card(ctx); c.addView(Ui.heading(ctx, w.title))
            c.addView(Ui.body(ctx, "من " + com.daftari.app.U.digits(Nahy.hm(w.from)) + " إلى " + com.daftari.app.U.digits(Nahy.hm(w.to)), 16f))
            val now = Date()
            if (now in w.from..w.to) c.addView(Ui.body(ctx, "أنت الآن داخل هذه الفترة.", 13f))
            col.addView(c)
        }

        val nc = Ui.card(ctx, true)
        nc.addView(Ui.heading(ctx, "الإشعارات"))
        nc.addView(Ui.muted(ctx, "إشعار عند دخول كل وقت من الأوقات الثلاثة. الجدولة في نواة الأذان نفسها، فلو تعطلت الشاشة تبقى الإشعارات شغالة. تحترم ساعات الهدوء ووضع الصامت وسقف الإشعارات."))
        val allowed = androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        if (!allowed) {
            nc.addView(Ui.body(ctx, "إشعارات التطبيق مقفولة من إعدادات الهاتف، فلن يصلك أي إشعار. افتحها من: إعدادات الهاتف ← التطبيقات ← دفتري ← الإشعارات ← السماح، ثم ارجع لهذه الشاشة.", 13f))
            nc.addView(Ui.button(ctx, "فتح إعدادات إشعارات التطبيق") {
                val i = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                try { ctx.startActivity(i) } catch (e: Throwable) { CrashGuard.log(e) }
            })
        }
        nc.addView(Ui.check(ctx, "تشغيل إشعارات أوقات النهي", prefs.nahyMaster) {
            prefs.nahyMaster = it; com.daftari.app.prayer.AdhanScheduler.reschedule(ctx); draw()
        })
        nc.addView(Ui.check(ctx, "الفجر إلى الشروق", prefs.nahyFajr) {
            prefs.nahyFajr = it; com.daftari.app.prayer.AdhanScheduler.reschedule(ctx); draw()
        })
        nc.addView(Ui.check(ctx, "الاستواء", prefs.nahyIstiwa) {
            prefs.nahyIstiwa = it; com.daftari.app.prayer.AdhanScheduler.reschedule(ctx); draw()
        })
        nc.addView(Ui.check(ctx, "العصر إلى المغرب", prefs.nahyAsr) {
            prefs.nahyAsr = it; com.daftari.app.prayer.AdhanScheduler.reschedule(ctx); draw()
        })
        nc.addView(Ui.muted(ctx, "نص الإشعار لا يحمل حكمًا شرعيًا: يعرض الوقت فقط ويقول إن الحكم لم يُضف بعد حتى يعتمده مراجع. هذا اختيار مقصود، لا نقصًا في التطبيق."))
        col.addView(nc)
    }
}

// ---------------- الإعدادات: قفل، حجم خط، تنبيهات ----------------
class ToolsSettingsScreen : ToolScreen() {
    override val screenTitle = "إعدادات الأدوات"
    private val credLauncher2 = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) { T.sp(requireContext()).edit().putBoolean("app_lock", true).putLong("unlocked_at", System.currentTimeMillis()).apply(); draw() }
        else T.toast(requireContext(), "لم يتم التحقق، لم يُفعَّل القفل")
    }
    override fun render(ctx: Context, col: LinearLayout) {
        val sp = T.sp(ctx)
        val km = ctx.getSystemService(android.app.KeyguardManager::class.java)
        val c = Ui.card(ctx); c.addView(Ui.heading(ctx, "قفل التطبيق"))
        c.addView(Ui.muted(ctx, "يطلب بصمتك أو نمط/رقم جهازك عند فتح التطبيق بعد دقيقة من الغياب. يعتمد على قفل شاشة الهاتف نفسه، فلا نخزّن أي رقم سري."))
        val secure = km?.isDeviceSecure == true
        c.addView(Ui.check(ctx, "تفعيل قفل التطبيق", sp.getBoolean("app_lock", false)) { on ->
            if (!on) { sp.edit().putBoolean("app_lock", false).apply() }
            else if (!secure) { T.toast(ctx, "فعّل قفل شاشة للهاتف أولًا من إعدادات الجهاز"); draw() }
            else { @Suppress("DEPRECATION") val i = km!!.createConfirmDeviceCredentialIntent("قفل دفتري", "تحقق لتفعيل القفل"); if (i != null) credLauncher2.launch(i) } })
        col.addView(c)
        val f = Ui.card(ctx); f.addView(Ui.heading(ctx, "حجم الخط في كل التطبيق"))
        val opts = listOf(85 to "أصغر", 100 to "عادي", 115 to "كبير", 130 to "كبير جدًا", 160 to "وضع كبار السن")
        val cur = sp.getInt("font_pct", 100)
        opts.forEach { (p, n) -> f.addView(Ui.check(ctx, "$n (" + com.daftari.app.U.digits("$p") + "%)", cur == p) { on -> if (on) { sp.edit().putInt("font_pct", p).apply(); T.toast(ctx, "سيُطبَّق عند إعادة فتح التطبيق"); activity?.recreate() } }) }
        f.addView(Ui.muted(ctx, "وضع كبار السن يكبّر الخط بنسبة 160٪."))
        f.addView(Ui.check(ctx, "وضع كبار السن: شاشة رئيسية مبسّطة بأزرار كبيرة", sp.getBoolean("elderly", false)) { on ->
            sp.edit().putBoolean("elderly", on).apply()
            if (on) sp.edit().putInt("font_pct", 160).apply()
            T.toast(ctx, if (on) "فُعّل: رئيسية مبسّطة وخط 160٪" else "أُطفئ وضع كبار السن"); activity?.recreate() })
        col.addView(f)
        val b = Ui.card(ctx); b.addView(Ui.heading(ctx, "تذكيرات الأيام الفاضلة"))
        b.addView(Ui.check(ctx, "نبّهني مساء اليوم السابق لعرفة وعاشوراء والأيام البيض", sp.getBoolean("blessed_alert", true)) { on -> sp.edit().putBoolean("blessed_alert", on).apply(); ToolsScheduler.schedule(ctx) })
        col.addView(b)
        val j = Ui.card(ctx); j.addView(Ui.heading(ctx, "تذكير صلاة الجماعة"))
        j.addView(Ui.muted(ctx, "يذكّرك قبل الإقامة بدقائق لتتجهّز للجماعة. المدة تحت ضبطك هنا، والتنبيه بيتبني عليها."))
        j.addView(Ui.check(ctx, "نبّهني قبل الإقامة للجماعة", Prefs(ctx).jamaahOn) { on -> val p = Prefs(ctx); p.jamaahOn = on; com.daftari.app.prayer.AdhanScheduler.reschedule(ctx) })
        // 2026-12-12: jamaahBeforeMin كان بيتقرأ في PrayerPlus.kt:99,149 ومفيش أي شاشة بتضبطه
        val minutes = listOf(3, 5, 10, 15, 20)
        j.addView(Ui.buttonSecondary(ctx, "التنبيه قبل الإقامة بـ" + U.digits(Prefs(ctx).jamaahBeforeMin.toString()) + " دقيقة") {
            val curMin = Prefs(ctx).jamaahBeforeMin
            com.daftari.app.ui.design.Dlg.build(ctx).setTitle("قبل الإقامة بكام دقيقة؟")
                .setSingleChoiceItems(minutes.map { U.digits(it.toString()) + " دقيقة" }.toTypedArray(), minutes.indexOf(curMin)) { d, w ->
                    val p = Prefs(ctx); p.jamaahBeforeMin = minutes[w]
                    com.daftari.app.prayer.AdhanScheduler.reschedule(ctx)
                    d.dismiss(); activity?.recreate()
                }.setNegativeButton("إلغاء", null).show()
        })
        col.addView(j)
    }
}
