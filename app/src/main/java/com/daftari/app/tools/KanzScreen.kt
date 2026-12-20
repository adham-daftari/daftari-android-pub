package com.daftari.app.tools

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.library.HadithMap
import com.daftari.app.ui.design.Ui
import org.json.JSONObject

/**
 * وحدة «الكنز»: أذكار وأدعية مأثورة، كل واحدة بحديثها ومرجعه، والعدد اللي في الحديث، وعدّاد، وهدف يومي، ومؤقت جلسة.
 * المحتوى من assets/kanz.json، وكل ذكر فيه متحقَّق آليًا: عبارته موجودة حرفيًا داخل نص الحديث المضمّن،
 * والفضل مقتبس حرفيًا من نص الحديث. مفيش نص ولا عدد ولا أجر مكتوب من عند المساعد.
 */
class KanzScreen : ToolScreen() {
    override val screenTitle = "الكنز"
    private val goals = listOf(1, 10, 33, 100)
    private var timerItem: String? = null
    private var timerStart = 0L
    private var timerTv: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val tv = timerTv ?: return
            val secs = (System.currentTimeMillis() - timerStart) / 1000
            tv.text = "الجلسة: " + U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", secs / 60, secs % 60))
            if (secs >= 3600) { stopTimer(auto = true) } else handler.postDelayed(this, 1000)
        }
    }

    /** بيحفظ الثواني المنقضية ويرجّعها. من غيرها أي جلسة أقل من دقيقة كانت بتضيع بصمت. */
    private fun saveElapsed(): Long {
        val id = timerItem ?: return 0L
        if (timerStart == 0L) return 0L
        val secs = ((System.currentTimeMillis() - timerStart) / 1000).coerceIn(0L, 3600L)
        if (secs > 0) {
            try {
                val sp = T.sp(requireContext())
                val k = "kanz_sec_${T.today()}_$id"
                sp.edit().putLong(k, sp.getLong(k, 0L) + secs).apply()
            } catch (e: Throwable) { CrashGuard.log(e) }
        }
        return secs
    }

    private fun stopTimer(auto: Boolean) {
        handler.removeCallbacks(tick)
        val secs = saveElapsed()
        timerStart = 0L; timerItem = null
        timerTv?.text = if (auto) "خلصت الجلسة (ساعة) واتسجلت" else "الجلسة اتسجلت"
        timerTv = null
        if (isAdded && secs > 0) draw()
    }

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        val prefs = Prefs(ctx)
        val ar = prefs.arabicDigits
        val sp = T.sp(ctx)
        val day = T.today()

        col.addView(Ui.muted(ctx, "كل ذكر هنا من نص حديث مضمّن في التطبيق، وفحصناه آليًا: العبارة موجودة حرفيًا داخل نص الحديث المذكور. الفضل مقتبس حرفيًا من نص الحديث، والعدد يُعرض فقط عندما ينصّ عليه الحديث."))

        // تذكير يومي واحد في وقت يختاره المستخدم (قرار المستخدم 2026-12-10). محلي بالكامل، ونص الإشعار عام بلا حكم شرعي.
        val rem = Ui.card(ctx, true)
        rem.addView(Ui.heading(ctx, "تذكير يومي"))
        val remOn = KanzReminder.valid(prefs.kanzReminderMin)
        rem.addView(Ui.body(ctx, if (remOn) "مفعّل الساعة " + KanzReminder.label(prefs.kanzReminderMin, ar) else "مقفل — لا تذكير", 15f))
        rem.addView(Ui.muted(ctx, "تذكير واحد في اليوم على جهازك، لا خادم ولا حساب. الوقت الذي تختاره هو الذي يظهر في الإشعار، ونص الإشعار عام وبلا حكم شرعي."))
        val remBtns = ArrayList<Pair<String, () -> Unit>>()
        remBtns.add((if (remOn) "تغيير الوقت" else "اختيار الوقت") to {
            try {
                val c = java.util.Calendar.getInstance()
                if (remOn) { c.set(java.util.Calendar.HOUR_OF_DAY, prefs.kanzReminderMin / 60); c.set(java.util.Calendar.MINUTE, prefs.kanzReminderMin % 60) }
                android.app.TimePickerDialog(ctx, { _, h, m ->
                    try {
                        prefs.kanzReminderMin = h * 60 + m
                        com.daftari.app.prayer.AdhanScheduler.reschedule(ctx)
                        draw()
                    } catch (e: Throwable) { CrashGuard.log(e) }
                }, c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE), true).show()
            } catch (e: Throwable) { CrashGuard.log(e) }
        })
        if (remOn) remBtns.add("إيقاف التذكير" to {
            try {
                prefs.kanzReminderMin = KanzReminder.OFF
                com.daftari.app.prayer.AdhanScheduler.reschedule(ctx)
                draw()
            } catch (e: Throwable) { CrashGuard.log(e) }
        })
        rem.addView(Ui.buttonRow(ctx, *remBtns.toTypedArray()))
        rem.addView(Ui.muted(ctx, "إذا كانت إشعارات التطبيق مغلقة من إعدادات أندرويد، فلن يظهر التذكير. الإعدادات ← الإشعارات ← دفتري."))
        col.addView(rem)

        val root = try {
            JSONObject(ctx.assets.open("kanz.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        } catch (e: Throwable) { CrashGuard.log(e); null }
        // ٢٠ ديسمبر ٢٠٢٦ — الجملة كانت واحدة لحالتين مختلفتين: «لم يُضف بعد — يحتاج مراجع».
        // الفشل مش زي الفراغ: الأول معناه إن الملف مش مقروء (نقص في النسخة)، والتاني معناه
        // إن الملف موجود ومفيش فيه أذكار لسه. المستخدم لازم يعرف هو في أنهي حالة.
        if (root == null) {
            col.addView(Ui.muted(ctx, "تعذّر قراءة محتوى الكنز من ملف النسخة. ده نقص في النسخة نفسها مش في استخدامك — جرّب تقفل التطبيق وتفتحه تاني، ولو فضلت المشكلة قول لنا."))
            return
        }
        val items = root.optJSONArray("items")
        if (items == null || items.length() == 0) {
            col.addView(Ui.muted(ctx, "الملف موجود لكن مفيهوش أذكار لسه — المحتوى ده بيتضاف في نسخة جاية."))
            return
        }
        // وفي حالة تالتة: الملف فيه أذكار لكن مفيش ولا واحدة مصنّفة تحت القسمين اللي بنعرضهم.
        // لو سيبتها تعدي، الشاشة بتطلع فاضية تحت التذكير من غير كلمة.
        val anyKnownSection = (0 until items.length()).any {
            val s = items.optJSONObject(it)?.optString("section") ?: ""
            s == "sahihayn" || s == "sunan"
        }
        if (!anyKnownSection) {
            col.addView(Ui.muted(ctx, "فيه أذكار في الملف لكنها مش مصنّفة تحت الصحيحين ولا السنن — ده نقص في البيانات مش في استخدامك."))
            return
        }

        for (sec in listOf("sahihayn" to "من الصحيحين", "sunan" to "من السنن")) {
            val secItems = (0 until items.length()).map { items.getJSONObject(it) }.filter { it.optString("section") == sec.first }
            if (secItems.isEmpty()) continue
            val head = Ui.card(ctx, true)
            head.addView(Ui.heading(ctx, sec.second))
            head.addView(Ui.muted(ctx, if (sec.first == "sunan")
                "أذكار من السنن، ودرجة الحديث معروضة كما هي في البيانات ومنسوبة لمن قالها بالاسم."
            else "البخاري ومسلم هما الأساس هنا."))
            col.addView(head)

            for (o in secItems) {
                // مفتاح العدّاد بيتحسب على نسخة مطبَّعة بـNFC، والنص المخزَّن والمعروض بيفضل
                // زي ما هو بايت ببايت. الحزمة بتخزّن الشدّة قبل الفتحة، وNFC بيعكس الترتيب،
                // فمن غير التطبيع مفتاح الذكر بيتغيّر لو ترميز الحزمة اتغيّر ويضيع عدّاد المستخدم.
                val id = o.optString("book") + o.optString("num") +
                    java.text.Normalizer.normalize(o.optString("text"), java.text.Normalizer.Form.NFC).hashCode()
                val card = Ui.card(ctx)
                card.addView(Ui.body(ctx, o.optString("text"), 17f))

                val count = if (o.isNull("count")) null else o.optInt("count")
                val goal = if (count != null) count else sp.getInt("kanz_goal_$id", 10)
                val done = sp.getInt("kanz_cnt_${day}_$id", 0)
                // الثواني هي وحدة الحفظ. المفتاح القديم بالدقايق بيتقرا كمان عشان
                // عدّاد المستخدم اللي اتسجل قبل التعديل ما يضيعش.
                val legacyMins = sp.getInt("kanz_min_${day}_$id", 0)
                val sessionSecs = legacyMins * 60L + sp.getLong("kanz_sec_${day}_$id", 0L)

                if (count != null) card.addView(Ui.body(ctx, "العدد في الحديث: " + U.digits("$count", ar) + " مرة", 14f))
                else card.addView(Ui.muted(ctx, "الحديث المذكور لم يحدد عددًا — الهدف تحت اختيارك أنت."))

                card.addView(Ui.source(ctx, "الفضل كما في نص الحديث: «" + o.optString("reward") + "»"))
                // ٢٠ ديسمبر ٢٠٢٦ — رقم سنّة.كوم مش رقم الملف. `kanz.json` فيه مسلم
                // ٥٦٠١ (×٤) · ٦٨٤٧، وهي أرقام الحزمة المتسلسلة؛ سنّة.كوم عندها
                // ٢١٣٧ a · ٢٦٩٥. طباعة رقم الحزمة بتسند الحديث للنبي ﷺ برقم غلط.
                // مفيش تعارض، ووجوده كان بيقر بالغلط بدل ما يصلّحه.
                val kanzBook = o.optString("book")
                val kanzEntry = try { HadithMap.entry(ctx, kanzBook, o.optString("num").toIntOrNull() ?: -1) } catch (t: Throwable) { CrashGuard.log(t); null }
                val kanzNum = kanzEntry?.number?.takeIf { kanzEntry.mapped }
                val kanzLabel = when (kanzBook) {
                    "bukhari" -> "صحيح البخاري"; "muslim" -> "صحيح مسلم"; "tirmidhi" -> "سنن الترمذي"
                    "abudawud" -> "سنن أبي داود"; "nasai" -> "سنن النسائي"; "ibnmajah" -> "سنن ابن ماجه"; else -> "موطأ مالك"
                }
                card.addView(Ui.source(ctx, if (kanzNum != null) kanzLabel + "، حديث " + U.digits(kanzNum, ar)
                                             else kanzLabel + " — الرقم مش موجود في المصدر"))
                val gr = o.optJSONArray("grades")
                if (gr != null && gr.length() > 0) {
                    val line = (0 until gr.length()).joinToString(" • ") { g -> gr.getJSONArray(g).let { a -> a.optString(0) + ": " + a.optString(1) } }
                    card.addView(Ui.source(ctx, "الدرجة كما في البيانات: " + line))
                }

                // العدّاد والهدف
                card.addView(Ui.body(ctx, "اليوم: " + U.digits("$done", ar) + " من " + U.digits("$goal", ar) +
                    (if (sessionSecs > 0) "   •   جلسات: " + sessionLabel(sessionSecs, ar) else ""), 14f))
                // الهدف اختيار واحد من أربعة → شرائح، مش أزرار. الأفعال لوحدها في صف تحتها.
                if (count == null) {
                    val goalRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                    for (g in goals) goalRow.addView(Ui.chip(ctx, "هدف " + U.digits("$g", ar), g == goal) {
                        sp.edit().putInt("kanz_goal_$id", g).apply(); draw()
                    })
                    card.addView(goalRow)
                }
                val actions = Ui.buttonRow(ctx,
                    ("عدّ" to {
                        sp.edit().putInt("kanz_cnt_${day}_$id", done + 1).apply(); draw()
                    }),
                    ("مؤقت جلسة" to {
                    try {
                        // جلسة شغالة على ذكر تاني بتتسجل قبل ما نبدأ واحدة جديدة — مش بتتبدل بصمت.
                        if (timerItem != null && timerItem != id) { handler.removeCallbacks(tick); saveElapsed(); timerStart = 0L; timerItem = null }
                        timerItem = id; timerStart = System.currentTimeMillis()
                        val tv = TextView(ctx).apply { textSize = 14f; setTextColor(ctx.resources.getColor(com.daftari.app.R.color.ink, null)) }
                        timerTv = tv
                        val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
                        box.addView(tv)
                        box.addView(Ui.muted(ctx, "المؤقت بيقف لوحده بعد ساعة، والجلسة بتتسجل لما توقفها أو تخرج من الشاشة."))
                        card.addView(box)
                        handler.post(tick)
                    } catch (e: Throwable) { CrashGuard.log(e) }
                    }))
                card.addView(actions)
                col.addView(card)
            }
        }
    }

    override fun onDestroyView() {
        handler.removeCallbacks(tick)
        if (timerItem != null) saveElapsed()   // الجلسة الشغالة بتتسجل، مش بتضيع بالخروج
        timerTv = null; timerStart = 0L; timerItem = null
        super.onDestroyView()
    }

    /** «أقل من دقيقة» بدل ما الجلسة القصيرة تختفي من العدّاد. */
    private fun sessionLabel(totalSecs: Long, ar: Boolean): String =
        if (totalSecs < 60) "أقل من دقيقة"
        else com.daftari.app.ArCount.count(totalSecs / 60, "دقيقة", "دقيقتين", "دقائق", "دقيقة", ar)
}
