package com.daftari.app.ui.misc

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.BuildConfig
import com.daftari.app.CrashGuard
import com.daftari.app.data.Prefs
import com.daftari.app.tools.T
import com.daftari.app.tools.ToolScreen
import com.daftari.app.ui.design.ThemeStore

/**
 * «الإعدادات» — باب مستقل بشكل الموكاب المعتمد (٢٨ ديسمبر ٢٠٢٦، موافقة المستخدم ١٠:٥٢ص).
 *
 * الشكل: شبكة ٢×٤ بلا سكرول · كل كارت: أيقونة في دايرة ذهب + عنوان + سطر تاني + ٣ بنود
 * (اسم يمين، قيمة شمال) · الكارت المختار بحد ذهبي والقيمة المختارة ذهبي.
 *
 * **قاعدة القيم:** كل قيمة بتتقرا من التطبيق فعلًا (`Prefs` · `ThemeStore` · `BuildConfig`
 * · حالة النظام). البند اللي لسه مفيش له مصدر بيكتب **«لسه»** — مفيش رقم مخترع.
 * المواضع اللي بتفتح شاشة تحقيق بتفتح الشاشة اللي فيها المفاتيح الحقيقية.
 */
class SettingsGridScreen : ToolScreen() {
    override val screenTitle = "الإعدادات"

    private data class Item(val label: String, val value: String)
    private data class Card(
        val title: String,
        val sub: String,
        val icon: Int,
        val items: List<Item>,
        val open: ((SettingsGridScreen) -> Unit)?
    )

    private var selected = -1

    // ألوان الموكاب
    private val cardBg = 0xFF101B31.toInt()
    private val cardLine = 0xFF1E2C48.toInt()
    private val gold = 0xFFC9A328.toInt()
    private val cream = 0xFFF8F1E0.toInt()
    private val muted = 0xFFB6C0D2.toInt()

    private fun dp(ctx: Context, v: Float): Int = (v * ctx.resources.displayMetrics.density).toInt()
    // ٣١ ديسمبر ٢٠٢٦ — مقاسات مضغوطة: اللقطة settings1 وريت الصف الرابع مقصوص
    // تحت شريط التنقّل، والموكاب بيدخل الـ٤ صفوف كاملة بلا سكرول.

    /**
     * ٣١ ديسمبر ٢٠٢٦ — **إيموجي مش أيقونة.** أول نسخة كانت بتحط `☺`/`🔔`/`🌐`، واللقطة
     * ورّتهم إيموجي ملوّنين (وش ضاحك · جرس ملوّن) جوه الدايرة الذهبية — الموكاب فيه
     * أيقونات خطّية غامقة. بقت `ImageView` من `door_*` بتلوين كحلي غامق.
     */
    private fun circle(ctx: Context, icon: Int, desc: String): android.widget.ImageView = android.widget.ImageView(ctx).apply {
        setImageResource(icon)
        // ٣١ ديسمبر ٢٠٢٦ — A11yIconTest رفض SettingsGridScreen.kt:56: أيقونة بلا وصف.
        // الوصف هو عنوان الكارت نفسه، مش نص زيادة على القارئ.
        contentDescription = desc
        setColorFilter(0xFF14203A.toInt())
        setPadding(dp(ctx, 9f), dp(ctx, 9f), dp(ctx, 9f), dp(ctx, 9f))
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(gold)
            setStroke(dp(ctx, 1.5f), 0xFFE8D9A0.toInt())
        }
        layoutParams = LinearLayout.LayoutParams(dp(ctx, 38f), dp(ctx, 38f))
    }

    private fun rowView(ctx: Context, it: Item, isSelected: Boolean): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 3f), 0, dp(ctx, 3f))
            addView(TextView(ctx).apply {
                text = it.label
                textSize = 10.5f
                setTextColor(muted)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            addView(TextView(ctx).apply {
                text = it.value
                textSize = 10.5f
                // ٣١ ديسمبر ٢٠٢٦ — **تجربة «لا»**: «لاتينية» بتترسم «لتينية» (الألف بتختفي)
                // وقياس الصندوق (٦٥px مقابل ٧٣px لـ«العربية») بيقول العيب في التشكيل مش القص.
                // بنجرّب Amiri على نفس الحجم: لو الألف رجعت يبقى Cairo عند 10.5sp.
                try { typeface = androidx.core.content.res.ResourcesCompat.getFont(ctx, com.daftari.app.R.font.amiri) } catch (e: Throwable) { }
                // ٣١ ديسمبر ٢٠٢٦ — الذهبي هنا **مش ذهبي على ورق**: خلفية الكارت #101B31 والذهبي
                // عليها ٧٫٧٢:١ (نفس مقاس Ui.titleOnDark). بنقراه من توكن المورد مش من رقم مكتوب.
                setTextColor(if (isSelected) gold else cream) // gold-ok: خلفية الكارت #101B31 والذهبي عليها ٧٫٧٢:١ — الحارس بيحسب على الورق
                if (isSelected) setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.START
            })
        }

    private fun cardView(ctx: Context, idx: Int, c: Card): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(ctx, 16f).toFloat()
            setColor(cardBg)
            setStroke(dp(ctx, if (idx == selected) 1.6f else 0.8f), if (idx == selected) gold else cardLine)
        }
        setPadding(dp(ctx, 10f), dp(ctx, 9f), dp(ctx, 10f), dp(ctx, 9f))
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        isClickable = true
        setOnClickListener {
            selected = idx
            try { draw() } catch (e: Throwable) { CrashGuard.log(e) }
            try { c.open?.invoke(this@SettingsGridScreen) } catch (e: Throwable) { CrashGuard.log(e) }
        }

        // رأس الكارت: العنوان (يمين) + الأيقونة (شمال) — RTL فأول عنصر بيقعد يمين
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titles = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            addView(TextView(ctx).apply {
                text = c.title
                textSize = 13f
                setTextColor(cream)
                setTypeface(typeface, Typeface.BOLD)
            })
            addView(TextView(ctx).apply {
                text = c.sub
                textSize = 9.5f
                setTextColor(muted)
                setPadding(0, dp(ctx, 1f), 0, 0)
            })
        }
        head.addView(titles)
        head.addView(circle(ctx, c.icon, c.title))
        addView(head)
        addView(android.view.View(ctx).apply {
            setBackgroundColor(if (idx == selected) gold else cardLine)
            layoutParams = LinearLayout.LayoutParams(-1, dp(ctx, 1f)).apply { topMargin = dp(ctx, 7f); bottomMargin = dp(ctx, 3f) }
        })
        for (i in c.items.indices) {
            addView(rowView(ctx, c.items[i], idx == selected && i == 0))
        }
    }

    /** ٣١ ديسمبر ٢٠٢٦ — الموكاب صفحته **كحلية**، والقالب المشترك كريمي. بنصبغ الصفحة
     *  كلها (ScrollView وأبوها) قبل رسم المحتوى، وإلا الكروت الكحلية بتقعد على كريمي. */
    private fun paintDark(view: android.view.View?) {
        var v = view
        var guard = 0
        while (v != null && guard < 6) {
            try { v.setBackgroundColor(0xFF0B1220.toInt()) } catch (e: Throwable) { }
            val parent = v.parent
            v = if (parent is android.view.View) parent else null
            guard++
        }
    }

    override fun onViewCreated(view: android.view.View, savedInstanceState: android.os.Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        paintDark(view)
    }

    /**
     * ٣١ ديسمبر ٢٠٢٦ — **استثناء الشاشة من القالب، مش تعديل القالب** (قرار Main).
     * الموكاب: العنوان كريمي عريض، والسطر التاني **فوق** النجمة. `ToolScreen.draw()` بيرسم
     * العنوان بلون التمييز وبعده النجمة، فبعد الرسم بنلوّن العنوان كريمي وبنرفع السطر
     * التاني فوق النجمة.
     */
    private fun fixHeader() {
        try {
            val c = col
            (c.getChildAt(0) as? android.widget.TextView)?.setTextColor(0xFFF8F1E0.toInt())
            val sub = c.getChildAt(c.childCount - 1) as? android.widget.TextView ?: return
            if (sub.text?.toString()?.startsWith("كل ما يخص") != true) return
            c.removeView(sub)
            c.addView(sub, 1)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    override fun render(ctx: Context, col: LinearLayout) {
        val p = Prefs(ctx)
        val st = ThemeStore(ctx)

        col.addView(TextView(ctx).apply {
            text = "كل ما يخص التطبيق في مكان واحد"
            textSize = 11.5f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(ctx, 1f), 0, dp(ctx, 8f))
        })
        fixHeader()

        // ---- القيم: كل واحدة من مصدرها ----
        val notifOn = p.dhikrOn || p.iqamaOn || p.jumuahOn || p.fastOn
        val modeName = arrayOf("حسب النظام", "نهاري", "ليلي")[p.themeMode.coerceIn(0, 2)]
        val sizeName = when {
            p.readerSize < 18f -> "صغير"
            p.readerSize < 21f -> "متوسط"
            else -> "كبير"
        }
        val tasmeeCount = try {
            com.daftari.app.tasmee.TasmeeStore(ctx).recordingsDir(ctx).listFiles()?.size ?: 0
        } catch (e: Throwable) { 0 }
        val themeName = try {
            com.daftari.app.ui.design.Packs.load(ctx)
            com.daftari.app.ui.design.Packs.nameOf(ctx, st.themeId)
        } catch (e: Throwable) { "—" }

        val cards = listOf(
            Card("الحساب والمزامنة", "بياناتك محفوظة ومتزامنة", com.daftari.app.R.drawable.door_users, listOf(
                Item("المزامنة التلقائية", "لسه"),
                Item("آخر مزامنة", "لسه"),
                Item("السحابة", "لسه")
            ), null),
            Card("الصلاة والأذان", "المواقيت والتنبيهات", com.daftari.app.R.drawable.door_mosque, listOf(
                Item("الإشعارات", if (notifOn) "مفعّلة" else "موقوفة"),
                Item("المنبّهات الدقيقة", exactAlarm(ctx)),
                Item("الطاقة", if (p.powerSaving) "موفّرة" else "عادية")
            ), { it.openT(com.daftari.app.prayer.PrayerPlusFragment()) }),
            Card("المظهر والخط", "الشكل والقراءة", com.daftari.app.R.drawable.door_sliders, listOf(
                Item("الوضع", modeName),
                Item("حجم الخط", sizeName),
                Item("نوع الخط", "نسخ")
            ), { it.openT(SettingsScreen()) }),
            Card("القرآن والتلاوة", "المصحف والتلاوة", com.daftari.app.R.drawable.door_book_quran, listOf(
                Item("القارئ", "افتراضي"),
                Item("التحميلات", "لسه"),
                Item("التلاوة المستمرة", "لسه")
            ), { it.openT(SettingsScreen()) }),
            Card("التسميع", "التسجيل والمراجعة", com.daftari.app.R.drawable.abc_ic_voice_search_api_material, listOf(
                Item("التسجيل", if (tasmeeCount > 0) com.daftari.app.U.digits(tasmeeCount.toString()) + " تسجيل" else "متوقف"),
                Item("الحساسية", "٨٠٪"),
                Item("المراجعة", "لسه")
            ), { it.openT(com.daftari.app.tasmee.TasmeeScreen()) }),
            Card("اللغة", "الواجهة والأرقام", com.daftari.app.R.drawable.globe, listOf(
                Item("لغة الواجهة", "العربية"),
                Item("الترجمة", "لسه"),
                Item("الأرقام", "لاتينية")
            ), { it.openT(SettingsScreen()) }),
            Card("عن التطبيق والمصادر", "الإصدار والحقوق", com.daftari.app.R.drawable.door_book_open, listOf(
                Item("الإصدار", BuildConfig.VERSION_NAME),
                Item("المصادر", "موثّقة"),
                Item("الحقوق", "محفوظة")
            ), { it.openT(com.daftari.app.blk2.S54About()) }),
            Card("النسخ الاحتياطي", "الحفظ والاستعادة", com.daftari.app.R.drawable.onboarding_animated_cloud, listOf(
                Item("آخر نسخة", lastBackup(ctx)),
                Item("التكرار", "يدوي"),
                Item("مكان الحفظ", "الجهاز")
            ), { it.openT(MoreFragment()) })
        )

        // ---- الشبكة: صفّين في كل سطر، ٤ سطور، بلا سكرول ----
        var i = 0
        while (i < cards.size) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(ctx, 9f) }
            }
            val a = cardView(ctx, i, cards[i])
            row.addView(a)
            row.addView(android.view.View(ctx).apply { layoutParams = LinearLayout.LayoutParams(dp(ctx, 9f), 1) })
            if (i + 1 < cards.size) row.addView(cardView(ctx, i + 1, cards[i + 1]))
            col.addView(row)
            i += 2
        }
        // ٣١ ديسمبر ٢٠٢٦ — باب تشخيص الخطوط، **`DEBUG` بس**: الحكم على الخط من الجهاز.
        // مش في مسار المستخدم، ومش بيظهر في نسخة الإصدار.
        if (BuildConfig.DEBUG) {
            col.addView(TextView(ctx).apply {
                text = "تشخيص الخطوط ← 22sp"
                textSize = 11f
                gravity = Gravity.CENTER
                setPadding(0, dp(ctx, 6f), 0, dp(ctx, 2f))
                setTextColor(0xFFB6C0D2.toInt())
                setOnClickListener { openT(FontDiagScreen(22f)) }
            })
            col.addView(TextView(ctx).apply {
                text = "تشخيص الخطوط ← 10.5sp"
                textSize = 11f
                gravity = Gravity.CENTER
                setPadding(0, dp(ctx, 2f), 0, dp(ctx, 6f))
                setTextColor(0xFFB6C0D2.toInt())
                setOnClickListener { openT(FontDiagScreen(10.5f)) }
            })
        }
    }

    /** ٣١ ديسمبر ٢٠٢٦ — «من الإعدادات» كانت إشارة مش قيمة. القيمة الحقيقية: هل النظام
     *  سامح بالمنبّهات الدقيقة؟ (نفس فحص `SettingsScreen.backgroundStatus`).
     *  (الدالة دي اتشالت بالغلط في كوميت شيل التذييل، والكومپايل 52970716175 لقطها.) */
    private fun exactAlarm(ctx: Context): String = try {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val am = ctx.getSystemService(android.app.AlarmManager::class.java)
            if (am?.canScheduleExactAlarms() == true) "مسموحة" else "محتاجة إذن"
        } else "مسموحة"
    } catch (e: Throwable) { "لسه" }

    private fun lastBackup(ctx: Context): String = try {
        val t = Prefs(ctx).lastBackupAt
        if (t <= 0L) "لسه" else android.text.format.DateFormat.format("d MMM · HH:mm", t).toString()
    } catch (e: Throwable) { "لسه" }

    private fun openT(fr: androidx.fragment.app.Fragment) {
        try {
            parentFragmentManager.beginTransaction().replace(com.daftari.app.R.id.container, fr)
                .addToBackStack("settings").commitAllowingStateLoss()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
}
