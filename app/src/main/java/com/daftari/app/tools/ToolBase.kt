package com.daftari.app.tools

import android.app.AlarmManager
import android.app.AlertDialog
import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationCompat
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.ui.design.OrnamentView
import com.daftari.app.ui.design.Ui
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** أدوات مشتركة لشاشات «أدواتي»: تخزين محلي بسيط، حوارات، وسجل أفعال الإشعارات. */
object T {
    fun sp(ctx: Context) = ctx.getSharedPreferences("daftari_tools", Context.MODE_PRIVATE)
    fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
    fun today(): String = LocalDate.now().toString()
    fun toast(ctx: Context, t: String) = Toast.makeText(ctx, t, Toast.LENGTH_SHORT).show()
    fun push(from: Fragment, f: Fragment) = push(from, f, null)

    /**
     * نفس [push] لكن مع انتقال «البوابة» (ضياء، البند ٤): صورة البطاقة [source]
     * تتوسّع لشاشة كاملة. ولو تقليل الحركة أو توفير الطاقة شغّال، الانتقال بيتعطّل
     * والفتح يبقى فوري.
     */
    fun push(from: Fragment, f: Fragment, source: View?) {
        try {
            com.daftari.app.ui.design.ScrollKeeper.save(from)
            val fm = from.parentFragmentManager
            val activity = from.activity
            val container = activity?.findViewById<android.view.ViewGroup>(R.id.container)
            val still = activity == null || com.daftari.app.ui.design.Gate.still(from.requireContext())
            val gate = !still && source != null && container != null
            // ملاحظة مهمة: commitNow مع addToBackStack يرمي «already being added to the back stack»،
            // وده كان بيخلي الضغط على الوحدات ميعملش حاجة. نستخدم commit ثم ننفّذ فورًا.
            fm.beginTransaction().replace(R.id.container, f).addToBackStack(null).commitAllowingStateLoss()
            try { fm.executePendingTransactions() } catch (e: Throwable) { CrashGuard.log(e) }
            if (gate && source != null && container != null) {
                val ms = com.daftari.app.ui.design.Gate.durationMs(false, 0.35f)
                com.daftari.app.ui.design.Gate.open(container, source, ms)
            }
            com.daftari.app.ui.design.ScrollKeeper.bind(f)
            try { com.daftari.app.ui.design.NavMemo.remember(from.requireContext(), f) } catch (e: Throwable) { CrashGuard.log(e) }
            // الخرزة النشطة بتتبع الشاشة اللي فتحت. `T.push` هي المسار الوحيد للتنقّل من
            // شاشات الأدوات، فالسطر ده بيغطي ٥٣ شاشة من مكان واحد.
            try { (from.activity as? com.daftari.app.MainActivity)?.syncTabFor(f) } catch (e: Throwable) { CrashGuard.log(e) }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** قائمة كائنات JSON محفوظة باسم */
    class Store(private val ctx: Context, private val key: String) {
        fun list(): MutableList<JSONObject> {
            val out = ArrayList<JSONObject>()
            try { val a = JSONArray(sp(ctx).getString(key, "[]")); for (i in 0 until a.length()) out.add(a.getJSONObject(i)) } catch (e: Throwable) { CrashGuard.log(e) }
            return out
        }
        fun save(l: List<JSONObject>) { val a = JSONArray(); l.forEach { a.put(it) }; sp(ctx).edit().putString(key, a.toString()).apply() }
        fun add(o: JSONObject) { val l = list(); o.put("id", "i" + System.currentTimeMillis() + (Math.random() * 1000).toInt()); l.add(o); save(l) }
        fun update(id: String, f: (JSONObject) -> Unit) { val l = list(); l.firstOrNull { it.optString("id") == id }?.let(f); save(l) }
        fun remove(id: String) { save(list().filter { it.optString("id") != id }) }
        fun raw(): String = sp(ctx).getString(key, "[]") ?: "[]"
        fun setRaw(s: String) { try { JSONArray(s); sp(ctx).edit().putString(key, s).apply() } catch (e: Throwable) { CrashGuard.log(e) } }
    }
    // ⚠ متضيفش مفتاح هنا قبل ما يكون فيه **كاتب وقارئ** في الشجرة. مفتاح محمي في النسخة
    // الاحتياطية ومفيش شاشة بتكتبه = تعليق بيدّعي حماية بيانات مفيش بيانات.
    // (`"meeting_list"` كان هنا لحد ١٦ ديسمبر ٢٠٢٦ — شاشته `MeetingListScreen` مش في الشجرة.)
    // ٢٠٢٦/١٢/٢٠ — `s69_goals` (S69 أهدافي): من غيره الأهداف بتفضل بعد قفل التطبيق
    // وبتضيع مع استرجاع نسخة احتياطية.
    val STORE_KEYS = listOf("ledger", "journal_dua", "journal_note", "journal_goal", "family", "qada", "fastlog", "cards", "s69_goals")

    // ---- سجل أفعال الإشعارات والعدّادات اليومية ----
    fun logAction(ctx: Context, kind: String, n: Int = 1, date: String = today()) {
        val k = "act_${date}_$kind"; sp(ctx).edit().putInt(k, sp(ctx).getInt(k, 0) + n).apply()
    }
    fun actionCount(ctx: Context, kind: String, date: String): Int = sp(ctx).getInt("act_${date}_$kind", 0)

    /** سجل موثوقية الأذان والتنبيهات: أحداث مختومة بالوقت، محلي فقط، آخر ٣٠٠ حدث */
    fun logEvent(ctx: Context, tag: String, detail: String) {
        try {
            val f = java.io.File(ctx.filesDir, "events.log")
            if (f.length() > 120_000) { val lines = f.readLines(); f.writeText(lines.takeLast(200).joinToString("\n") + "\n") }
            f.appendText(java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date()) + " " + tag + " " + detail.take(120) + "\n")
        } catch (e: Throwable) {}
    }
    fun fmtMoney(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else String.format(java.util.Locale.ROOT, "%.2f", v)
}

/** قاعدة شاشة: عنوان وزخرفة ثم محتوى يُعاد رسمه عند التغيير. تحوي الإملاء الصوتي والتحقق بقفل الجهاز. */
abstract class ToolScreen : Fragment() {
    abstract val screenTitle: String
    protected lateinit var col: LinearLayout
    private var credCb: (() -> Unit)? = null
    private val credLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) { try { credCb?.invoke() } catch (e: Throwable) { CrashGuard.log(e) } }
        else T.toast(requireContext(), "لم يتم التحقق")
    }
    /**
     * تاب الشاشة في الشريط السفلي (٠ الرئيسية · ١ المصحف · ٢ الأذكار · ٣ السبحة · ٤ المزيد).
     * `-1` = الشاشة مش تاب. **`T.push` بتنادي `syncTabFor` بعد كل انتقال**، فالخرزة النشطة
     * بتتبع الشاشة فعلًا — قبل كده كانت بتفضل على تاب الشاشة اللي دخلت منها.
     */
    open val parentTab: Int = -1
    /**
     * ٢٨ ديسمبر ٢٠٢٦ — **الشاشات اللي ليها تصميمها المستقل بتخرج من القالب المشترك.**
     * `ToolScreen` بيبني القوقعة في `onCreateView`/`draw()`، فأي تحويل للقالب بيوصل كل
     * ورّاثه. الشاشات المستثناة (القبلة · الصيام) بتعمل `override val moslayShell = false`
     * وتبني قوقعتها بنفسها، فتفضل بتصميمها وحركتها.
     */
    open val moslayShell: Boolean = true

    abstract fun render(ctx: Context, col: LinearLayout)
    open fun needsLock(): Boolean = false
    private var unlocked = false

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        // ٢٨ ديسمبر ٢٠٢٦ — **القوقعة بقت من `MoslayUi` للشاشات اللي `moslayShell = true`.**
        // ده الـfamily patch: ٣٥ شاشة ورّاثة `ToolScreen` بتاخد هيدر كحلي مسطّح + كروت
        // كريمي بدل صفحة `Ui.page`. الستة المستثنيين (القبلة · الصيام …) بيعملوا
        // `override val moslayShell = false` فبيفضلوا على مسارهم القديم بتصميمهم.
        if (moslayShell) {
            var holder: LinearLayout? = null
            val outer = com.daftari.app.ui.design.MoslayUi.screen(requireContext(), screenTitle, null) { cc -> holder = cc }
            col = holder ?: LinearLayout(requireContext())
            if (needsLock() && !unlocked) {
                // العنوان جاي من القالب، فمش بنضيف `Ui.title` تاني هنا.
                val km = requireContext().getSystemService(KeyguardManager::class.java)
                if (km != null && km.isDeviceSecure) {
                    col.addView(Ui.muted(requireContext(), "هذه الشاشة خاصة. تحقق بقفل جهازك (بصمة أو نمط أو رقم)."))
                    col.addView(Ui.button(requireContext(), "فتح") { unlock() })
                    outer.post { unlock() }
                } else {
                    unlocked = true; draw()
                }
            } else draw()
            return outer
        }
        val (sv, c2) = Ui.page(requireContext()); col = c2
        if (needsLock() && !unlocked) {
            col.addView(Ui.title(requireContext(), screenTitle))
            val km = requireContext().getSystemService(KeyguardManager::class.java)
            if (km != null && km.isDeviceSecure) {
                col.addView(Ui.muted(requireContext(), "هذه الشاشة خاصة. تحقق بقفل جهازك (بصمة أو نمط أو رقم)."))
                col.addView(Ui.button(requireContext(), "فتح") { unlock() })
                sv.post { unlock() }
            } else {
                unlocked = true; draw()
                col.addView(Ui.muted(requireContext(), "جهازك بلا قفل شاشة، فخصوصية هذه الشاشة تعتمد على أن جهازك بيدك. فعّل قفلًا من إعدادات الهاتف لحمايتها."), 2)
            }
        } else draw()
        return sv
    }
    private fun unlock() {
        val km = requireContext().getSystemService(KeyguardManager::class.java)
        @Suppress("DEPRECATION") val it = km.createConfirmDeviceCredentialIntent("شاشة خاصة", "تحقق للدخول") ?: run { unlocked = true; draw(); return }
        credCb = { unlocked = true; draw() }
        try { credLauncher.launch(it) } catch (e: Throwable) { CrashGuard.log(e); unlocked = true; draw() }
    }
    protected fun draw() {
        val ctx = requireContext()
        col.removeAllViews()
        // ٢٨ ديسمبر ٢٠٢٦ — في مسار القالب العنوان جوّه الهيدر، فمفيش عنوان تاني هنا.
        if (!moslayShell) col.addView(Ui.title(ctx, screenTitle))
        // نجمة ذهبية صغيرة تحت العنوان (١٧ ديسمبر ٢٠٢٦): ده اللي في المرجع اللي بعته صاحب
        // التطبيق — عنوان، نجمة، سطر وصفي. `OrnamentView` (خطّان ونجمة) فاضلة للفواصل بين الأقسام.
        if (!moslayShell) col.addView(Ui.star(ctx))
        // العنوان فوق، والمحتوى في حاوية لوحده. قبل كده كان `render` بياخد `col` نفسه،
        // فأي شاشة بتبدأ بـ`col.removeAllViews()` كانت بتمسح العنوان (LocationScreen ·
        // KhatmaScreen · CoverageScreen · ReviewersScreen · SuraIndexScreen).
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        col.addView(content)
        try { render(ctx, content) } catch (e: Throwable) { CrashGuard.log(e); content.addView(Ui.muted(ctx, "تعذّر عرض هذه الشاشة، ارجع وحاول مرة أخرى.")) }
    }
    /**
     * نموذج إدخال بحقول نصية.
     *
     * الإملاء الصوتي اتشال بالكامل: RecognizerIntent خدمة نظام مش ملزمة تكون محلية،
     * وEXTRA_PREFER_OFFLINE تفضيل مش إلزام — يعني صوت المستخدم ممكن يتبعت لخدمة بره الجهاز.
     * التطبيق كله مبني على إن البيانات على الجهاز، فالإدخال بقى بالكتابة بالإيد.
     */
    fun form(title: String, hints: List<String>, initial: List<String> = emptyList(), numeric: Set<Int> = emptySet(), onOk: (List<String>) -> Unit) {
        val ctx = requireContext()
        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(T.dp(ctx, 18), T.dp(ctx, 8), T.dp(ctx, 18), 0) }
        val fields = hints.mapIndexed { i, h ->
            val e = EditText(ctx).apply { hint = h; setText(initial.getOrElse(i) { "" }); textSize = 15f
                if (i in numeric) inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                else { minLines = 1; gravity = Gravity.START or Gravity.TOP } }
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(e, LinearLayout.LayoutParams(0, -2, 1f))
            box.addView(row); e
        }
        AlertDialog.Builder(ctx).setTitle(title).setView(box).setPositiveButton("حفظ") { _, _ -> try { onOk(fields.map { it.text.toString().trim() }) } catch (e: Throwable) { CrashGuard.log(e) } }
            .setNegativeButton("إلغاء", null).show()
    }
    fun stepper(ctx: Context, label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit): View {
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, T.dp(ctx, 4), 0, T.dp(ctx, 4)) }
        val tv = TextView(ctx).apply { text = label; textSize = 15f; setTextColor(ctx.resources.getColor(R.color.ink, null)) }
        row.addView(tv, LinearLayout.LayoutParams(0, -2, 1f))
        var v = value
        val num = TextView(ctx).apply { text = com.daftari.app.U.digits("$v"); textSize = 18f; gravity = Gravity.CENTER; minWidth = T.dp(ctx, 36); setTextColor(ctx.resources.getColor(R.color.heading, null)) }
        fun b(t: String, d: Int) = TextView(ctx).apply { text = t; textSize = 22f; gravity = Gravity.CENTER; isClickable = true; // 2026-12-24: «+»/«−» were R.color.gold on a cream card = 2.17:1 contrast.
            setTextColor(com.daftari.app.ui.design.DesignTokens.GOLD_INK)
            minWidth = T.dp(ctx, 44); minHeight = T.dp(ctx, 44); contentDescription = if (d > 0) "زيادة" else "إنقاص"
            setOnClickListener { v = (v + d).coerceIn(min, max); num.text = "$v"; try { onChange(v) } catch (e: Throwable) { CrashGuard.log(e) } } }
        row.addView(b("−", -1)); row.addView(num); row.addView(b("+", 1))
        return row
    }
    fun lineRow(ctx: Context, title: String, sub: String, onClick: (() -> Unit)? = null, onLong: (() -> Unit)? = null): View {
        val c = Ui.card(ctx)
        c.addView(Ui.body(ctx, title, 15f))
        if (sub.isNotBlank()) c.addView(Ui.muted(ctx, sub))
        if (onClick != null) { c.isClickable = true; c.setOnClickListener { try { onClick() } catch (e: Throwable) { CrashGuard.log(e) } } }
        if (onLong != null) c.setOnLongClickListener { try { onLong() } catch (e: Throwable) { CrashGuard.log(e) }; true }
        return c
    }
    fun confirm(msg: String, ok: () -> Unit) {
        AlertDialog.Builder(requireContext()).setMessage(msg).setPositiveButton("نعم") { _, _ -> try { ok() } catch (e: Throwable) { CrashGuard.log(e) } }.setNegativeButton("لا", null).show()
    }
}

/** أزرار داخل الإشعار نفسه: «تمت» و«سبّحت» و«قرأت وردي» و«أجّل ١٠ دقائق» بلا فتح التطبيق. */
object NotifActions {
    const val A_DONE = "com.daftari.app.NOTIF_DONE"
    const val A_SNOOZE = "com.daftari.app.NOTIF_SNOOZE"
    const val SNOOZE_MIN = 10
    fun add(ctx: Context, b: NotificationCompat.Builder, nid: Int, title: String, text: String, kind: String, doneLabel: String, channel: String) {
        fun pi(action: String, req: Int, extra: (Intent) -> Unit = {}) = PendingIntent.getBroadcast(ctx, req,
            Intent(ctx, ActionReceiver::class.java).setAction(action).putExtra("nid", nid).putExtra("kind", kind).putExtra("title", title).putExtra("text", text).putExtra("ch", channel).also(extra),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        b.addAction(0, doneLabel, pi(A_DONE, nid * 3 + 1))
        b.addAction(0, "أجّل $SNOOZE_MIN دقائق", pi(A_SNOOZE, nid * 3 + 2))
    }
    fun snoozeAt(now: Long) = now + SNOOZE_MIN * 60_000L
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        try {
            val nid = i.getIntExtra("nid", 0); val kind = i.getStringExtra("kind") ?: "done"
            val nm = ctx.getSystemService(NotificationManager::class.java)
            when (i.action) {
                NotifActions.A_DONE -> { T.logAction(ctx, kind); nm.cancel(nid) }
                NotifActions.A_SNOOZE -> {
                    nm.cancel(nid)
                    val re = Intent(ctx, ActionReceiver::class.java).setAction("com.daftari.app.NOTIF_REPOST").putExtras(i.extras ?: Bundle())
                    val pi = PendingIntent.getBroadcast(ctx, nid * 3 + 0, re, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    try { ctx.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, NotifActions.snoozeAt(System.currentTimeMillis()), pi) } catch (e: SecurityException) {}
                }
                "com.daftari.app.NOTIF_REPOST" -> {
                    val title = i.getStringExtra("title") ?: return; val text = i.getStringExtra("text") ?: ""
                    val ch = i.getStringExtra("ch") ?: com.daftari.app.prayer.PrayerPlus.CH
                    val open = PendingIntent.getActivity(ctx, 61, Intent(ctx, com.daftari.app.MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    val b = NotificationCompat.Builder(ctx, ch).setSmallIcon(R.drawable.ic_prayer).setContentTitle(title).setContentText(text)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true)
                    NotifActions.add(ctx, b, nid, title, text, kind, labelFor(kind), ch)
                    try { nm.notify(nid, b.build()) } catch (e: SecurityException) {}
                }
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
    companion object {
        fun labelFor(kind: String) = when (kind) { "tasbih" -> "سبّحت"; "wird" -> "قرأت وردي"; else -> "تمت" }
    }
}
