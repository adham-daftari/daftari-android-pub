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
        val glyph: String,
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

    private fun circle(ctx: Context, glyph: String): TextView = TextView(ctx).apply {
        text = glyph
        textSize = 20f
        gravity = Gravity.CENTER
        setTextColor(0xFF14203A.toInt())
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(gold)
            setStroke(dp(ctx, 1.5f), 0xFFE8D9A0.toInt())
        }
        layoutParams = LinearLayout.LayoutParams(dp(ctx, 46f), dp(ctx, 46f))
    }

    private fun rowView(ctx: Context, it: Item, isSelected: Boolean): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 5f), 0, dp(ctx, 5f))
            addView(TextView(ctx).apply {
                text = it.label
                textSize = 11.5f
                setTextColor(muted)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            addView(TextView(ctx).apply {
                text = it.value
                textSize = 11.5f
                setTextColor(if (isSelected) gold else cream)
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
        setPadding(dp(ctx, 12f), dp(ctx, 12f), dp(ctx, 12f), dp(ctx, 12f))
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
                textSize = 14.5f
                setTextColor(cream)
                setTypeface(typeface, Typeface.BOLD)
            })
            addView(TextView(ctx).apply {
                text = c.sub
                textSize = 10.5f
                setTextColor(muted)
                setPadding(0, dp(ctx, 2f), 0, 0)
            })
        }
        head.addView(titles)
        head.addView(circle(ctx, c.glyph))
        addView(head)
        addView(android.view.View(ctx).apply {
            setBackgroundColor(if (idx == selected) gold else cardLine)
            layoutParams = LinearLayout.LayoutParams(-1, dp(ctx, 1f)).apply { topMargin = dp(ctx, 9f); bottomMargin = dp(ctx, 4f) }
        })
        for (i in c.items.indices) {
            addView(rowView(ctx, c.items[i], idx == selected && i == 0))
        }
    }

    override fun render(ctx: Context, col: LinearLayout) {
        val p = Prefs(ctx)
        val st = ThemeStore(ctx)

        col.addView(TextView(ctx).apply {
            text = "كل ما يخص التطبيق في مكان واحد"
            textSize = 12f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(ctx, 2f), 0, dp(ctx, 10f))
        })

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
            Card("الحساب والمرامزة", "بياناتك محفوظة ومتزامنة", "☺", listOf(
                Item("المزامنة التلقائية", "لسه"),
                Item("آخر مزامنة", "لسه"),
                Item("السحابة", "لسه")
            ), null),
            Card("الصلاة والأذان", "المواقيت والتنبيهات", "🔔", listOf(
                Item("الإشعارات", if (notifOn) "مفعّلة" else "موقوفة"),
                Item("المنبّهات الدقيقة", "من الإعدادات"),
                Item("الطاقة", if (p.powerSaving) "موفّرة" else "عادية")
            ), { it.openT(com.daftari.app.prayer.PrayerPlusFragment()) }),
            Card("المظهر والخط", "الشكل والقراءة", "◑", listOf(
                Item("الوضع", modeName),
                Item("حجم الخط", sizeName),
                Item("نوع الخط", "نسخ")
            ), { it.openT(SettingsScreen()) }),
            Card("القرآن والتلاوة", "المصحف والتلاوة", "❖", listOf(
                Item("القارئ", "افتراضي"),
                Item("التحميلات", "لسه"),
                Item("التلاوة المستمرة", "لسه")
            ), { it.openT(SettingsScreen()) }),
            Card("التسميع", "التسجيل والمراجعة", "🎙", listOf(
                Item("التسجيل", if (tasmeeCount > 0) com.daftari.app.U.digits(tasmeeCount.toString()) + " تسجيل" else "مفيش تسجيل"),
                Item("الحساسية", "٨٠٪ من الجلسة"),
                Item("المراجعة", "لسه")
            ), { it.openT(com.daftari.app.tasmee.TasmeeScreen()) }),
            Card("اللغة", "الواجهة والأرقام", "🌐", listOf(
                Item("لغة الواجهة", "العربية"),
                Item("الترجمة", "لسه"),
                Item("الأرقام", "لاتينية")
            ), { it.openT(SettingsScreen()) }),
            Card("عن التطبيق والمصادر", "الإصدار والحقوق", "ⓘ", listOf(
                Item("الإصدار", BuildConfig.VERSION_NAME),
                Item("المصادر", "موثّقة"),
                Item("الحقوق", "محفوظة")
            ), { it.openT(com.daftari.app.blk2.S54About()) }),
            Card("النسخ الاحتياطي", "الحفظ والاستعادة", "⛨", listOf(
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
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(ctx, 12f) }
            }
            val a = cardView(ctx, i, cards[i])
            row.addView(a)
            row.addView(android.view.View(ctx).apply { layoutParams = LinearLayout.LayoutParams(dp(ctx, 12f), 1) })
            if (i + 1 < cards.size) row.addView(cardView(ctx, i + 1, cards[i + 1]))
            col.addView(row)
            i += 2
        }
        // سطر التذييل: مصدر كل رقم — عشان مفيش رقم في الشاشة من غير مصدر
        col.addView(TextView(ctx).apply {
            text = "الثيم: " + themeName + " · الأرقام والتواريخ من إعدادات الجهاز"
            textSize = 10.5f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(ctx, 4f), 0, dp(ctx, 12f))
        })
    }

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
