package com.daftari.app.ui.misc

import com.daftari.app.ui.design.Depth
import com.daftari.app.ui.design.ScopedPalette

import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.data.SabhaLog
import com.daftari.app.library.Adhkar2
import com.daftari.app.prayer.ReminderSound
import android.graphics.drawable.GradientDrawable
import android.widget.HorizontalScrollView

/**
 * السبحة: حلقة خرزات حقيقية — كل خرزة تسبيحة، والخرزة اللي اتعدّت بتتلوّن ذهبي.
 * العدّاد بيتحفظ على الجهاز يومًا بيوم، ومنه تُحسب تسبيحة النهاردة وأطول سلسلة ومجموع الأسبوع.
 * الهدف إعداد ظاهر على الشاشة (٣٣ / ٣٤ / ٩٩ / مفتوح) — مش رقم محفور في الكود.
 */
class SabhaFragment : Fragment() {

    private fun dp(n: Number) = (n.toFloat() * resources.displayMetrics.density).toInt()

    private lateinit var prefs: Prefs
    private lateinit var log: SabhaLog
    private var ring: BeadRingView? = null
    private var statsRow: LinearLayout? = null
    private var weekRow: LinearLayout? = null
    private var hint: TextView? = null
    private var chips: LinearLayout? = null
    private var root: LinearLayout? = null
    private var selected: TextView? = null
    // ٢٣ ديسمبر ٢٠٢٦ — اللونين كانوا مكتوبين بالإيد برّه اللوحة: `12352E` (أخضر مش الزمردي
    // المعتمد) و`F0E8D4` (كريمي مش `F8F1E0`). الحارس مش شايف الألوان المكتوبة `0xFFRRGGBB`،
    // فالشاشة كانت بتعدّي «نضيفة» وفيها مخالفتين. `14533E` هو دور الإبراز المعتمد وهو أقرب
    // للأسود-الأخضر اللي كان، فالتغيير البصري أصغر ما يمكن.
    private val ink = 0xFF14533E.toInt()
    private val gold = com.daftari.app.ui.design.Tokens.GOLD
    private val cream = 0xFFF8F1E0.toInt()
    private val dark = ScopedPalette.NAVY
    private fun rounded(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = 14 * resources.displayMetrics.density; setStroke(1, gold) }

    // ── الشاشة المعتمدة (DHIKR-12) ────────────────────────────────────────────
    // التعتيم جزء من فكرة «السبحة الخفية» مش إعداد: إعداد بعيد محدش هيعرفه، وزرار
    // على الشاشة معناه زرار زيادة في شاشة الغرض منها إنها فاضية. فبيتعمّق لما الشاشة
    // تكون مفتوحة، بيرجع أول ما تسيبها، وأي لمسة بترجّع النور شوية وبعدها يخفت تاني.
    private var prevBrightness = -1f
    private var dimmed = false
    private val dimHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val reDim = Runnable { dimNow() }

    /** التعتيم إعداد (افتراضيًا مقفول) — ممنوع تغيير سطوع الجهاز من غير موافقة. */
    private fun dimEnabled(): Boolean = try {
        Prefs(requireContext()).getB("sabha_dim", false)
    } catch (e: Throwable) { false }

    private fun dimNow() {
        if (!dimEnabled()) return
        try {
            val w = requireActivity().window
            val a = w.attributes
            if (!dimmed) { prevBrightness = a.screenBrightness; dimmed = true }
            a.screenBrightness = DIM_BRIGHTNESS
            w.attributes = a
        } catch (e: Throwable) { }
    }

    private fun undimNow() {
        try {
            if (!dimmed) return
            val w = requireActivity().window
            val a = w.attributes
            a.screenBrightness = prevBrightness
            w.attributes = a
            dimmed = false
        } catch (e: Throwable) { }
    }

    private fun touchLightsUp() {
        undimNow()
        dimHandler.removeCallbacks(reDim)
        dimHandler.postDelayed(reDim, RE_DIM_MS)
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        prefs = Prefs(ctx)
        log = SabhaLog(ctx)
        val d = resources.displayMetrics.density
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((16 * d).toInt(), (8 * d).toInt(), (16 * d).toInt(), (12 * d).toInt())
            setBackgroundColor(dark)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root = col
        col.addView(TextView(ctx).apply {
            text = "السبحة"
            textSize = 27f
            gravity = Gravity.CENTER
            // ١٤ ديسمبر ٢٠٢٦: `getFont` بترمي لو الخط مش في الحزمة، والرمي هنا بيوقّع الشاشة
            // كلها قبل ما تترسم — والمستخدم بيشوف «التاب مش شغال». الخط احتياطي مش عيب.
            typeface = try { resources.getFont(R.font.cairo_bold) } catch (e: Throwable) { android.graphics.Typeface.DEFAULT_BOLD }
            setTextColor(cream)
            setPadding(0, (4 * d).toInt(), 0, (10 * d).toInt())
        })

        ring = BeadRingView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(-1, (295 * d).toInt()).apply { topMargin = (4 * d).toInt() }
            onTap = { tap() }
            // مادة الخرزة (DHIKR-14) — بتتقرا هنا وبتتكتب من «إعدادات التسبيح».
            material = prefs.getI("sabha_bead", 0)
            isFocusable = true; isClickable = true
            isFocusableInTouchMode = true
            // أزرار الصوت بتسبّح من غير ما تلمس الشاشة: مفيدة والإيد ماسكة السلسلة أو
            // والشاشة في الجيب. المفتاح بيتاكل هنا (true) عشان ما يغيّرش مستوى الصوت.
            setOnKeyListener { _, keyCode, event ->
                val counted = keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP ||
                    keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN
                if (counted && event.action == android.view.KeyEvent.ACTION_DOWN) { tap(); true } else false
            }
        }
        col.addView(ring)
        ring?.requestFocus()

        chips = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, (8 * d).toInt(), 0, (10 * d).toInt())
        }
        selected = TextView(ctx).apply {
            textSize = 22f; typeface = try { resources.getFont(R.font.amiri) } catch (e: Throwable) { android.graphics.Typeface.SERIF }; setTextColor(ink); gravity = Gravity.START
            background = rounded(cream); setPadding((12*d).toInt(),(12*d).toInt(),(12*d).toInt(),(12*d).toInt()); includeFontPadding = true
            // عمق بدل الـdrawable المسطّح: نفس لونه (كريمي) + الحافة المضيئة والتدرّج الغامق.
            Depth.raised(this, Depth.Role.CARD)
            setLineSpacing(0f, 1.35f)
        }.also { col.addView(it) }
        col.addView(HorizontalScrollView(ctx).apply { isFillViewport = true; addView(chips) })
        col.addView(chip("اختر ذكرًا من الحزمة الموثقة", false) {
            val entries = Adhkar2.groups(ctx).flatMap { it.entries }
            if (entries.isNotEmpty()) com.daftari.app.ui.design.Dlg.build(ctx).setTitle("اختر الذكر")
                .setItems(entries.map { "${it.section} · ${it.duaText}" }.toTypedArray()) { _, n ->
                    prefs.putS("sabha_entry_id",entries[n].id); refresh()
                }.setNegativeButton("إغلاق",null).show()
        })

        val haptics = android.widget.CheckBox(ctx).apply {
            text = "اهتزاز عند كل تسبيحة"
            textSize = 14f
            isChecked = prefs.getB("sabha_vib_each", true)
            setTextColor(cream)
            setOnCheckedChangeListener { _, on -> prefs.putB("sabha_vib_each", on) }
        }
        col.addView(haptics)

        statsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, (12 * d).toInt(), 0, (6 * d).toInt())
        }
        col.addView(statsRow)

        weekRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        col.addView(weekRow)

        // **السطر ده كان بيتضاف مرة ومش بيتشال** — بعد أول تسبيحة الأرقام بقت حقيقية والسطر لسه
        // بيقول «لا سجل بعد». بقى عنصر محفوظ، وظهوره بيتحسب في `refresh()` من السجل نفسه.
        hint = TextView(ctx).apply {
            text = "لا سجل بعد — حين تسبّح تصبح الأرقام هنا من عدّادك الحقيقي."
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(cream)
            setPadding(0, (8 * d).toInt(), 0, (12 * d).toInt())
        }
        col.addView(hint)

        col.addView(chip("تصفير عدّاد اليوم", false) {
            com.daftari.app.ui.design.Dlg.build(ctx).setMessage("تصفير عدّاد اليوم؟")
                .setPositiveButton("تصفير") { _, _ -> log.resetToday(); prefs.sabhaCount = 0; refresh() }
                .setNegativeButton("إلغاء",null).show()
        })
        refresh()
        val sv = android.widget.ScrollView(ctx).apply {
            // نفس مساحة B2.screen السفلية: من غير clipToPadding=false المساحة بتتقص
            // مع الـclip ومش بتفيد، وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            isFillViewport = true
            setPadding(0, 0, 0, dp(26))
            addView(col)
            setOnTouchListener { _, _ -> touchLightsUp(); false }
        }
        // ٢٤ ديسمبر ٢٠٢٦ — الزر «تصفير عدّاد اليوم» كان مقطوع عند شريط التابات. الحل
        // اللي مشي: **جذر بلون الشاشة** والـScrollView بيسيب مساحة الشريط تحته (هامش).
        // الحشوة جوه المحتوى ما زقّتش الزر لفوق، والهامش لوحده كشف خلفية الجذر الكريمية.
        val shell = android.widget.FrameLayout(ctx).apply {
            setBackgroundColor(dark)
            addView(sv, android.widget.FrameLayout.LayoutParams(-1, -1))
        }
        com.daftari.app.ui.design.TabInset.reserveBelow(sv, dp(10))
        return shell
    }

    override fun onResume() { super.onResume(); dimNow() }

    override fun onPause() {
        dimHandler.removeCallbacks(reDim)
        undimNow()
        super.onPause()
    }

    override fun onDestroyView() {
        dimHandler.removeCallbacks(reDim)
        undimNow()
        super.onDestroyView()
    }

    private companion object {
        /** إضاءة منخفضة لكن مقروءة — مش صفر، عشان الشاشة تفضل شغالة. */
        const val DIM_BRIGHTNESS = 0.12f
        /** بعد آخر لمسة، الشاشة تخفت تاني بعد ٤ ثواني. */
        const val RE_DIM_MS = 4000L
    }

    /**
     * لمسة واحدة = تسبيحة واحدة: تتحفظ في سجل اليوم، وتُهزّ الجهاز أو تُصوّت لو الإعداد مفتوح.
     *
     * الفاصل عند **٣٣ و١٠٠** (وكل ٣٣ خرزة في الحلقة) — والتوجل هو المفتاح.
     * (قبل ١٤ ديسمبر ٢٠٢٦ كان التوجلان بيحفظوا مفتاحين ومحدش بيقراهم: جملة بتوصف سلوك مش موجود.
     * وقبل ٢٤ ديسمبر ٢٠٢٦ كان الفاصل عند ١٠٠ بس — DHIKR-14 وسّعه لـ٣٣.)
     * «أو عند بلوغ الهدف» = `Prefs.sabhaTarget` اللي المستخدم بيغيّره من نفس الشاشة.
     */
    private fun tap() {
        touchLightsUp()
        val now = log.bump()
        prefs.sabhaCount = now

        // ٢٤ ديسمبر ٢٠٢٦ (DHIKR-14) — الفاصل بقى عند **٣٣ و١٠٠**: السبحة ٣٣ خرزة،
        // فالفاصل عند رجوع الحلقة لنقطتها (٣٣ · ٦٦ · ٩٩) وعند المئة. قبل كده كان ١٠٠ بس.
        val atHundred = now % 100 == 0
        val atBead33 = now % 33 == 0
        val target = prefs.sabhaTarget
        val atTarget = target > 0 && now == target
        val strong = prefs.getB("sabha_vib_target", true) && (atHundred || atBead33 || atTarget)

        if (strong) buzz(true)
        else if (prefs.getB("sabha_vib_each", true)) buzz(false)

        if (atHundred && prefs.getB("sabha_snd_100", false)) {
            // صوت المكتبة المختار لو موجود؛ ولو مفيش (مكتبة الأصوات خرجت من الحزمة بقرار تراخيص)
            // بنستخدم نغمة النظام — عشان الجملة تبقى صحيحة بلا أصل صوتي جديد وبلا ترخيص.
            val played = try {
                ReminderSound.playLibrary(requireContext(), prefs.getS("sabha_snd_id") ?: "tasbih_tick")
            } catch (e: Throwable) { false }
            if (!played) {
                try {
                    val am = requireContext().getSystemService(android.media.AudioManager::class.java)
                    am?.playSoundEffect(android.media.AudioManager.FX_KEY_CLICK, 0.7f)
                } catch (e: Throwable) { }
            }
        }
        refresh()
        // نبضة بصرية على الخرزة اللي اتعدّت — **بعد** `refresh()` عشان `filled` يكون محدَّث،
        // وعرض بس: العدّ اتحفظ قبلها فمفيش أي تأثير على الرقم.
        ring?.pulse()
    }

    /**
     * اهتزاز التسبيحة (DHIKR-14) — نمط من إعداد `sabha_vib_pattern`:
     * 0 خفيف · 1 متوسط (الافتراضي) · 2 قوي. الفاصل بيبقى **نبضتين** بنفس النمط عشان يتعرف بالإيد.
     * ليه إعداد مش رقم في الكود: شدة الاهتزاز بتختلف من جهاز لجهاز، والمستخدم هو اللي يحسّها.
     */
    private fun buzz(strong: Boolean) {
        val pattern = try { prefs.getI("sabha_vib_pattern", 1) } catch (e: Throwable) { 1 }
        val amp = when (pattern) { 0 -> 110; 2 -> 255; else -> 190 }
        val ms = when (pattern) { 0 -> 18L; 2 -> 55L; else -> 32L }
        try {
            val vib = requireContext().getSystemService(Vibrator::class.java) ?: return
            if (Build.VERSION.SDK_INT >= 26) {
                val eff = if (strong)
                    VibrationEffect.createWaveform(longArrayOf(0, ms, 70, ms), intArrayOf(0, amp, 0, amp), -1)
                else VibrationEffect.createOneShot(ms, amp)
                vib.vibrate(eff)
            } else @Suppress("DEPRECATION") vib.vibrate(if (strong) ms * 2 + 70 else ms)
        } catch (e: Throwable) { }
    }

    private fun refresh() {
        val ctx = requireContext()
        val d = resources.displayMetrics.density
        val today = log.today()
        // السطر بيظهر بس ولو مفيش أي سجل — والرقم محسوب من السجل مش من عدّاد منفصل.
        hint?.visibility = if (today == 0 && log.weekTotal() == 0 && log.longestStreak() == 0) View.VISIBLE else View.GONE
        val target = prefs.sabhaTarget
        val open = target <= 0
        val entries = Adhkar2.groups(ctx).flatMap { it.entries }
        // الافتراضي كان أول مدخل في الحزمة (دعاء طويل). بقى «سبحان الله»، وأول مدخل احتياطي.
        val chosen = entries.firstOrNull { it.id == prefs.getS("sabha_entry_id") }
            ?: entries.firstOrNull { it.duaText.contains("سبحان الله") }
            ?: entries.firstOrNull()
        selected?.text = chosen?.duaText ?: "لا يتوفر نص من حزمة الأذكار."
        ring?.apply {
            // الحلقة على ارتفاع ثابت، فـ٩٩ خرزة بقت بتتلاصق. السقف المعروض ٣٣ خرزة،
            // والعدد الحقيقي في العدّاد وفي «من ٩٩» — الرقم هو الحقيقة.
            val shown = if (open) 33 else target.coerceAtMost(33)
            beadCount = shown
            filled = if (open) (today % 33) else (today % shown)
            count = today
            label = if (open) "عدّ حر" else "من $target"
            contentDescription = "عدد التسبيحات اليوم: " + com.daftari.app.U.digits("$today")
            openTarget = open
            invalidate()
        }

        chips?.removeAllViews()
        listOf(33 to "33", 99 to "99", 100 to "100", 0 to "حر", 34 to "34").forEach { (value, label) ->
            val on = (value == 0 && open) || (value != 0 && target == value)
            chips?.addView(chip(label, on) {
                prefs.sabhaTarget = if (value == 0) 0 else value
                refresh()
            })
        }

        statsRow?.removeAllViews()
        statsRow?.addView(stat(ctx, d, U.digits("$today"), "النهاردة"))
        statsRow?.addView(divider(ctx, d))
        statsRow?.addView(stat(ctx, d, U.digits("${log.longestStreak()}"), "أطول سلسلة"))
        statsRow?.addView(divider(ctx, d))
        statsRow?.addView(stat(ctx, d, U.digits("${log.weekTotal()}"), "الأسبوع"))

        weekRow?.removeAllViews()
        for ((name, n) in log.week()) {
            val box = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            box.addView(TextView(ctx).apply {
                text = U.digits("$n")
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(if (n > 0) com.daftari.app.ui.design.Tokens.accent else com.daftari.app.ui.design.OnPaper.onDark(ctx, R.color.muted))
            })
            // ٢٤ ديسمبر ٢٠٢٦ — الاسم المختصر («اثنين» · «ثلاثاء») أطول من حرف، فالمقاس
            // ١٠sp عشان السبعة يفضلوا في سطر، وآخر خانة (النهاردة) بلون الذهب.
            box.addView(TextView(ctx).apply {
                text = name
                textSize = 10f
                maxLines = 1
                gravity = Gravity.CENTER
                setTextColor(
                    if (name == com.daftari.app.Util.U.weekdayShort(java.time.LocalDate.now()))
                        com.daftari.app.ui.design.Tokens.accent else cream
                )
            })
            weekRow?.addView(box)
        }
    }

    private fun chip(label: String, on: Boolean, onClick: () -> Unit): View {
        val ctx = requireContext()
        val d = resources.displayMetrics.density
        return TextView(ctx).apply {
            text = label
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding((16 * d).toInt(), (6 * d).toInt(), (16 * d).toInt(), (6 * d).toInt())
            setTextColor(if (on) ink else cream)
            background = rounded(if (on) cream else dark)
            // الشرائح أسطح صغيرة: دور ROW وحشو مضغوط (raised بيقيس المقاس لوحده).
            Depth.raised(this, Depth.Role.ROW)
            isClickable = true
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { leftMargin = (5 * d).toInt(); rightMargin = (5 * d).toInt() }
        }
    }

    private fun stat(ctx: android.content.Context, d: Float, value: String, label: String): View {
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        box.addView(TextView(ctx).apply {
            text = value; textSize = 18f; gravity = Gravity.CENTER
            setTextColor(cream)
        })
        box.addView(TextView(ctx).apply {
            text = label; textSize = 12f; gravity = Gravity.CENTER
            setTextColor(cream)
        })
        return box
    }

    private fun divider(ctx: android.content.Context, d: Float) = View(ctx).apply {
        setBackgroundColor(resources.getColor(R.color.muted, null))
        alpha = 0.25f
        layoutParams = LinearLayout.LayoutParams((1 * d).toInt(), (26 * d).toInt())
    }
}
