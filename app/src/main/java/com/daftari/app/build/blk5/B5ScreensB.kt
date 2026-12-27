package com.daftari.app.build.blk5

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.daftari.app.build.blk5.B5.BLUE
import com.daftari.app.build.blk5.B5.CREAM
import com.daftari.app.build.blk5.B5.CREAM_45
import com.daftari.app.build.blk5.B5.CREAM_65
import com.daftari.app.build.blk5.B5.CREAM_LINE
import com.daftari.app.build.blk5.B5.GOLD
import com.daftari.app.build.blk5.B5.GOLD_INK
import com.daftari.app.build.blk5.B5.GOLD_55
import com.daftari.app.build.blk5.B5.ICON_BEADS
import com.daftari.app.build.blk5.B5.ICON_BELL
import com.daftari.app.build.blk5.B5.ICON_BOOK
import com.daftari.app.build.blk5.B5.ICON_BOOKMARK
import com.daftari.app.build.blk5.B5.ICON_CLOCK
import com.daftari.app.build.blk5.B5.ICON_GEAR
import com.daftari.app.build.blk5.B5.ICON_GRID
import com.daftari.app.build.blk5.B5.ICON_HEART
import com.daftari.app.build.blk5.B5.ICON_HOME
import com.daftari.app.build.blk5.B5.ICON_LAYERS
import com.daftari.app.build.blk5.B5.ICON_LEAF
import com.daftari.app.build.blk5.B5.ICON_LIST
import com.daftari.app.build.blk5.B5.ICON_MOON
import com.daftari.app.build.blk5.B5.ICON_MOSQUE
import com.daftari.app.build.blk5.B5.ICON_PLAY
import com.daftari.app.build.blk5.B5.ICON_SEARCH
import com.daftari.app.build.blk5.B5.ICON_SHIELD
import com.daftari.app.build.blk5.B5.ICON_STAR
import com.daftari.app.build.blk5.B5.ICON_SUN
import com.daftari.app.build.blk5.B5.MUTED_ON_CREAM
import com.daftari.app.build.blk5.B5.NAVY
import com.daftari.app.build.blk5.B5.NAVY_BAR
import com.daftari.app.build.blk5.B5.NAVY_FIELD
import com.daftari.app.build.blk5.B5.NAVY_LINE
import com.daftari.app.build.blk5.B5.amiriBold
import com.daftari.app.build.blk5.B5.bar
import com.daftari.app.build.blk5.B5.button
import com.daftari.app.build.blk5.B5.cairo
import com.daftari.app.build.blk5.B5.cairoBold
import com.daftari.app.build.blk5.B5.card
import com.daftari.app.build.blk5.B5.cardRow
import com.daftari.app.build.blk5.B5.chip
import com.daftari.app.build.blk5.B5.countChip
import com.daftari.app.build.blk5.B5.divider
import com.daftari.app.build.blk5.B5.dp
import com.daftari.app.build.blk5.B5.face
import com.daftari.app.build.blk5.B5.iconCircle
import com.daftari.app.build.blk5.B5.pill
import com.daftari.app.build.blk5.B5.placeholder
import com.daftari.app.build.blk5.B5.progress
import com.daftari.app.build.blk5.B5.quranFace
import com.daftari.app.build.blk5.B5.roundRect
import com.daftari.app.build.blk5.B5.rowSub
import com.daftari.app.build.blk5.B5.rowTitle
import com.daftari.app.build.blk5.B5.screen
import com.daftari.app.build.blk5.B5.scripture
import com.daftari.app.build.blk5.B5.searchField
import com.daftari.app.build.blk5.B5.section
import com.daftari.app.build.blk5.B5.spacer
import com.daftari.app.build.blk5.B5.stepper
import com.daftari.app.build.blk5.B5.sub
import com.daftari.app.build.blk5.B5.tabs
import com.daftari.app.build.blk5.B5.title
import com.daftari.app.build.blk5.B5.toast
import com.daftari.app.build.blk5.B5.toggle
import com.daftari.app.build.blk5.B5.tv

/** شاشات ٣٣–٤٠: الموقع · البحث · المكتبة · بطاقات المعرفة · الكنز · النصوص */

private fun plainRow(ctx: Context, title: String, sub: String?, icon: Int, faded: Boolean = false): LinearLayout =
    cardRow(ctx, title, sub, iconCircle(ctx, icon, 38, !faded), null, true)

/** ٣٣ — الموقع */
object S33 {
    const val ID = 33
    const val NAME = "الموقع"

    fun build(ctx: Context): View = screen(ctx, NAME, "المواقيت حسب مكانك", com.daftari.app.blk2.B2.dateLine(ctx), 4) {
        addView(card(ctx).apply {
            addView(cardRow(ctx, "القاهرة، مصر", "30.04° شمالًا · 31.24° شرقًا", iconCircle(ctx, ICON_MOSQUE, 42), toggle(ctx, false), false))
            addView(tv(ctx, "موقعك الحالي", 12f, CREAM).apply { typeface = cairoBold(ctx); gravity = Gravity.RIGHT })
        })
        addView(section(ctx, "المدينة"))
        addView(card(ctx).apply {
            val cities = listOf(
                Triple("القاهرة", "مصر", true), Triple("الجيزة", "مصر", false),
                Triple("الإسكندرية", "مصر", false), Triple("مكة المكرمة", "السعودية", false),
                Triple("المدينة المنورة", "السعودية", false)
            )
            cities.forEachIndexed { i, (city, country, on) ->
                if (i > 0) addView(divider(ctx))
                addView(cardRow(ctx, city, country, null, if (on) tv(ctx, "✓", 16f, CREAM) else null, !on))
            }
        })
        addView(section(ctx, "حساب المواقيت"))
        addView(card(ctx).apply {
            addView(cardRow(ctx, "طريقة حساب المواقيت", "الهيئة المصرية", null, null, true))
            addView(divider(ctx))
            addView(cardRow(ctx, "مذهب العصر", "الجمهور", null, null, true))
            addView(divider(ctx))
            addView(cardRow(ctx, "تعديل يدوي", "يُضاف على كل المواقيت", stepper(ctx, "0"), null, false))
        })
        addView(section(ctx, "تنبيهات الموقع"))
        addView(card(ctx).apply {
            addView(cardRow(ctx, "تحديث الموقع تلقائيًا", "عند تغيّر المدينة", toggle(ctx, true), null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "استخدام الموقع في المواقيت", "بدل من الاختيار اليدوي", toggle(ctx, true), null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "تنبيه دخول المسجد", "عند الاقتراب من مسجد", toggle(ctx, false), null, false))
        })
    }
}

/** ٣٤ — البحث */
object S34 {
    const val ID = 34
    const val NAME = "البحث"

    private fun hit(ctx: Context, chipText: String, title: String, sub: String, icon: Int, verse: Boolean = false): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundRect(dp(ctx, 14f).toFloat(), CREAM)
            setPadding(dp(ctx, 12f), dp(ctx, 10f), dp(ctx, 12f), dp(ctx, 10f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 8f) }
            addView(iconCircle(ctx, icon, 38))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPaddingRelative(dp(ctx, 12f), 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                addView(rowTitle(ctx, title))
                addView(rowSub(ctx, sub))
                if (verse) addView(placeholder(ctx, "مقتطف الآية من بيانات المصحف").apply {
                    setPadding(dp(ctx, 10f), dp(ctx, 8f), dp(ctx, 10f), dp(ctx, 8f))
                })
            })
            addView(tv(ctx, chipText, 11f, MUTED_ON_CREAM).apply {
                typeface = cairo(ctx)
                background = roundRect(dp(ctx, 11f).toFloat(), android.graphics.Color.TRANSPARENT, CREAM_LINE, dp(ctx, 1f))
                setPadding(dp(ctx, 9f), dp(ctx, 4f), dp(ctx, 9f), dp(ctx, 4f))
            })
        }

    fun build(ctx: Context): View = screen(ctx, NAME, "القرآن · الأذكار · التفاسير · المكتبة", com.daftari.app.blk2.B2.dateLine(ctx), 4) {
        addView(searchField(ctx, "الرحمن"))
        addView(tabs(ctx, listOf("الكل", "القرآن", "الأذكار", "التفاسير", "المكتبة"), 0, true))
        addView(section(ctx, "نتائج"))
        addView(hit(ctx, "القرآن", "سورة الرحمن", "مكية · 78 آية", ICON_BOOK, true))
        addView(hit(ctx, "القرآن", "طه · آية 5", "مكية · الجزء 16", ICON_BOOK, true))
        addView(hit(ctx, "الأذكار", "باب الصباح والمساء", "24 ذكرًا", ICON_LIST))
        addView(hit(ctx, "التفاسير", "تفسير ابن كثير", "ابن كثير الدمشقي، ت 774هـ", ICON_BOOK))
        addView(hit(ctx, "القرآن", "الأنبياء · آية 107", "مكية · الجزء 17", ICON_BOOKMARK, true))
        addView(hit(ctx, "الأذكار", "باب الاستغفار والتوبة", "6 أذكار", ICON_LIST))
        addView(section(ctx, "بحثت عنه قريبًا"))
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            listOf("آية الكرسي", "أذكار النوم", "سورة الملك", "السبحة").forEach { s ->
                addView(chip(ctx, s, false).apply {
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(ctx, 6f) }
                })
            }
        })
    }
}

/** ٣٥ — البحث الشامل */
object S35 {
    const val ID = 35
    const val NAME = "البحث الشامل"

    private fun match(ctx: Context, title: String, sub: String, icon: Int): LinearLayout =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundRect(dp(ctx, 14f).toFloat(), CREAM)
            setPadding(dp(ctx, 12f), dp(ctx, 10f), dp(ctx, 12f), dp(ctx, 10f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 8f) }
            addView(tv(ctx, "‹", 18f, MUTED_ON_CREAM).apply { textDirection = android.view.View.TEXT_DIRECTION_LTR })
            addView(iconCircle(ctx, icon, 38).apply {
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 38f), dp(ctx, 38f)).apply { marginStart = dp(ctx, 8f) }
            })
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPaddingRelative(dp(ctx, 12f), 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                addView(rowTitle(ctx, title))
                addView(rowSub(ctx, sub))
                addView(placeholder(ctx, "مقتطف من موضع المطابقة").apply {
                    setPadding(dp(ctx, 10f), dp(ctx, 8f), dp(ctx, 10f), dp(ctx, 8f))
                })
            })
        }

    fun build(ctx: Context): View = screen(ctx, NAME, "بحث في الأقسام الأربعة", com.daftari.app.blk2.B2.dateLine(ctx), 4) {
        addView(searchField(ctx, "الرحمن"))
        addView(section(ctx, "الفلاتر"))
        addView(card(ctx).apply {
            addView(cardRow(ctx, "النطاق", "كل الأقسام", null, null, true))
            addView(divider(ctx))
            addView(cardRow(ctx, "القسم", "الكل", null, null, true))
            addView(divider(ctx))
            addView(cardRow(ctx, "الترتيب", "الأكثر صلة", null, null, true))
        })
        addView(section(ctx, "نتائج مطابقة"))
        addView(match(ctx, "الرحمن · آية 1 و 2", "القرآن · الجزء 27", ICON_BOOK))
        addView(match(ctx, "الرحمن · آية 2", "القرآن · الجزء 27", ICON_BOOK))
        addView(match(ctx, "الملك · آية 3", "القرآن · الجزء 29", ICON_BOOKMARK))
        addView(match(ctx, "الفرقان · آية 63", "القرآن · الجزء 19", ICON_BOOKMARK))
        addView(match(ctx, "مريم · آية 96", "القرآن · الجزء 16", ICON_BOOKMARK))
        addView(button(ctx, "عرض نتائج أخرى", false))
    }
}

/** ٣٦ — المكتبة */
object S36 {
    const val ID = 36
    const val NAME = "المكتبة"
    val libTabs = listOf("الكل", "الأحاديث القدسية", "قصص الأنبياء", "الطب النبوي", "إعجاز القرآن")

    fun build(ctx: Context): View = screen(ctx, NAME, null, com.daftari.app.blk2.B2.dateLine(ctx), 4) {
        addView(tabs(ctx, libTabs, 0, true))
        addView(searchField(ctx, "ابحث في 9 كتب أو 643 مدخلًا"))
        addView(section(ctx, "جاهز للقراءة · كتاب واحد"))
        addView(card(ctx).apply {
            addView(cardRow(ctx, "الأحاديث القدسية الأربعينية", "الأحاديث القدسية · 7 مداخل · جاهز", iconCircle(ctx, ICON_BOOK, 44), null, false))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(ctx, 12f), 0, 0)
                addView(tv(ctx, "0%", 12f, NAVY).apply { typeface = cairoBold(ctx) })
                addView(progress(ctx, 0).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 6f), 1f).apply { marginStart = dp(ctx, 10f) }
                })
            })
            addView(tv(ctx, "لم تبدأ بعد", 12f, MUTED_ON_CREAM).apply {
                typeface = cairo(ctx); gravity = Gravity.RIGHT; setPadding(0, dp(ctx, 6f), 0, 0)
            })
            addView(button(ctx, "ابدأ القراءة", false).apply {
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 150f), -2).apply { topMargin = dp(ctx, 12f); gravity = Gravity.RIGHT }
            })
        })
        addView(section(ctx, "كتب المكتبة · 9 كتب"))
        val books = listOf(
            Triple("البيان والتبيين", "قيد التحضير", ICON_BOOK),
            Triple("عيون الأخبار", "قيد التحضير", ICON_LIST),
            Triple("الشمائل المحمدية", "قيد التحضير", ICON_GEAR),
            Triple("أسد الغابة", "قيد التحضير", ICON_LAYERS),
            Triple("قصص الأنبياء", "قيد التحضير", ICON_LEAF),
            Triple("تفسير القرآن العظيم", "قيد التحضير", ICON_MOON)
        )
        books.forEach { (name, sub, icon) ->
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundRect(dp(ctx, 14f).toFloat(), CREAM)
                setPadding(dp(ctx, 12f), dp(ctx, 10f), dp(ctx, 12f), dp(ctx, 10f))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 8f) }
                addView(tv(ctx, "‹", 18f, GOLD_INK))
                addView(iconCircle(ctx, icon, 40, false).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(ctx, 40f), dp(ctx, 40f)).apply { marginStart = dp(ctx, 8f) }
                })
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPaddingRelative(dp(ctx, 12f), 0, 0, 0)
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    addView(rowTitle(ctx, name))
                    addView(rowSub(ctx, sub))
                })
            })
        }
    }
}

/** ٣٧ — أقسام المكتبة */
object S37 {
    const val ID = 37
    const val NAME = "أقسام المكتبة"
    private val cats = listOf(
        Triple("قصص الصحابة", "112 مدخلًا", ICON_BOOK),
        Triple("الناسخ والمنسوخ", "112 مدخلًا", ICON_LIST),
        Triple("خلفاء وقادة", "73 مدخلًا", ICON_GEAR),
        Triple("من وصايا الرسول", "55 مدخلًا", ICON_LAYERS),
        Triple("قصص التابعين", "37 مدخلًا", ICON_LEAF),
        Triple("إعجاز القرآن", "36 مدخلًا", ICON_MOON)
    )

    fun build(ctx: Context): View = screen(ctx, NAME, null, com.daftari.app.blk2.B2.dateLine(ctx), 4) {
        addView(tabs(ctx, S36.libTabs, 0, true))
        addView(section(ctx, "الأقسام الرئيسية · 19 تصنيفًا"))
        val grid = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        cats.chunked(2).forEach { pair ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 8f) }
            }
            pair.forEach { (name, count, icon) ->
                row.addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = roundRect(dp(ctx, 14f).toFloat(), CREAM)
                    setPadding(dp(ctx, 8f), dp(ctx, 14f), dp(ctx, 8f), dp(ctx, 14f))
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(ctx, 4f); marginEnd = dp(ctx, 4f) }
                    addView(iconCircle(ctx, icon, 40, false))
                    addView(tv(ctx, name, 15f, NAVY).apply {
                        typeface = cairoBold(ctx); gravity = Gravity.CENTER; setPadding(0, dp(ctx, 10f), 0, 0)
                    })
                    addView(tv(ctx, count, 12f, MUTED_ON_CREAM).apply {
                        typeface = cairo(ctx); gravity = Gravity.CENTER; setPadding(0, dp(ctx, 4f), 0, 0)
                    })
                })
            }
            if (pair.size == 1) row.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
            grid.addView(row)
        }
        addView(grid)
        addView(section(ctx, "تصنيفات أخرى · 4"))
        addView(card(ctx).apply {
            addView(plainRow(ctx, "الأحاديث القدسية", "7 مداخل · جاهز", ICON_BOOK))
            addView(divider(ctx))
            addView(plainRow(ctx, "قصص الصحابيات", "30 مدخلًا · قيد التحضير", ICON_LIST, true))
            addView(divider(ctx))
            addView(plainRow(ctx, "الطب النبوي", "30 مدخلًا · قيد التحضير", ICON_BEADS, true))
            addView(divider(ctx))
            addView(plainRow(ctx, "غزوات الرسول", "29 مدخلًا · قيد التحضير", ICON_BOOKMARK, true))
        })
    }
}

/** ٣٨ — بطاقات المعرفة */
object S38 {
    const val ID = 38
    const val NAME = "بطاقات المعرفة"

    fun build(ctx: Context): View = screen(ctx, NAME, null, com.daftari.app.blk2.B2.dateLine(ctx), 4) {
        addView(tabs(ctx, listOf("الكل", "القرآن", "الحديث", "الفقه", "السيرة"), 0, true))
        addView(section(ctx, "بطاقة اليوم · بطاقة واحدة"))
        addView(card(ctx).apply {
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(chip(ctx, "القرآن"))
                addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                addView(chip(ctx, "بطاقة 7", true))
            })
            addView(tv(ctx, "أطول سور القرآن", 18f, NAVY).apply {
                typeface = cairoBold(ctx); gravity = Gravity.RIGHT; setPadding(0, dp(ctx, 10f), 0, 0)
            })
            addView(tv(ctx, "سورة البقرة هي أطول سور المصحف، وعدد آياتها 286 آية، وفيها آية الكرسي عند الآية 255.",
                15f, NAVY).apply {
                typeface = cairo(ctx); setLineSpacing(0f, 1.6f); setPadding(0, dp(ctx, 8f), 0, 0)
            })
            addView(tv(ctx, "سورة البقرة · آية الكرسي · عدد الآيات", 12f, MUTED_ON_CREAM).apply {
                typeface = cairo(ctx); gravity = Gravity.RIGHT; setPadding(0, dp(ctx, 10f), 0, 0)
            })
            addView(tv(ctx, "اسحب لليمين للبطاقة التالية ‹", 12f, MUTED_ON_CREAM).apply {
                typeface = cairo(ctx); gravity = Gravity.CENTER; setPadding(0, dp(ctx, 12f), 0, 0)
            })
        })
        addView(section(ctx, "بطاقات في نفس الباب"))
        addView(card(ctx).apply {
            addView(plainRow(ctx, "عدد سور المصحف", "القرآن", ICON_BOOK))
            addView(divider(ctx))
            addView(plainRow(ctx, "أول ما نزل من القرآن", "القرآن", ICON_STAR))
            addView(divider(ctx))
            addView(plainRow(ctx, "أصح كتب الحديث", "الحديث", ICON_LIST))
            addView(divider(ctx))
            addView(plainRow(ctx, "أركان الإسلام", "الفقه", ICON_LAYERS))
            addView(divider(ctx))
            addView(plainRow(ctx, "عام الفيل", "السيرة", ICON_LEAF))
            addView(divider(ctx))
            addView(plainRow(ctx, "معنى التوحيد", "العقيدة", ICON_GEAR))
        })
    }
}

/** ٣٩ — الكنز */
object S39 {
    const val ID = 39
    const val NAME = "الكنز"

    fun build(ctx: Context): View = screen(ctx, NAME, null, com.daftari.app.blk2.B2.dateLine(ctx), 4) {
        addView(tabs(ctx, listOf("الكل", "أحاديث", "آيات", "أذكار", "فوائد"), 0, true))
        addView(section(ctx, "كنز اليوم · مختار"))
        addView(card(ctx).apply {
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(chip(ctx, "متفق عليه"))
                addView(View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                addView(chip(ctx, "كنز اليوم", true, ICON_STAR))
            })
            addView(placeholder(ctx, "بلاسهولدر — نص الحديث من مكتبة الكنوز").apply {
                setPadding(dp(ctx, 12f), dp(ctx, 14f), dp(ctx, 12f), dp(ctx, 14f))
            })
            addView(tv(ctx, "عن أنس بن مالك رضي الله عنه", 12f, MUTED_ON_CREAM).apply {
                typeface = cairo(ctx); gravity = Gravity.CENTER; setPadding(0, dp(ctx, 6f), 0, 0)
            })
            addView(divider(ctx))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(button(ctx, "حفظ في كنزي", false).apply {
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                })
                addView(button(ctx, "مشاركة", false).apply {
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(ctx, 8f) }
                })
            })
        })
        addView(section(ctx, "كنوز محفوظة"))
        addView(card(ctx).apply {
            addView(plainRow(ctx, "أذكار الصباح والمساء", "أذكار", ICON_BEADS))
            addView(divider(ctx))
            addView(plainRow(ctx, "أدعية من القرآن", "آيات", ICON_BOOK))
            addView(divider(ctx))
            addView(plainRow(ctx, "أحاديث الأخلاق", "أحاديث", ICON_LIST))
            addView(divider(ctx))
            addView(plainRow(ctx, "فوائد في التزكية", "فوائد", ICON_LEAF))
            addView(divider(ctx))
            addView(plainRow(ctx, "كنوز السيرة", "سيرة", ICON_MOON))
            addView(divider(ctx))
            addView(plainRow(ctx, "آيات الرفاق", "آيات", ICON_GEAR))
        })
    }
}

/** ٤٠ — النصوص */
object S40 {
    const val ID = 40
    const val NAME = "النصوص"

    fun build(ctx: Context): View = screen(ctx, NAME, null, com.daftari.app.blk2.B2.dateLine(ctx), 4) {
        addView(tabs(ctx, listOf("الكل", "متون", "شروح", "فوائد", "تجويد"), 0, true))
        addView(section(ctx, "أكمل القراءة · 1 من 3"))
        addView(card(ctx).apply {
            addView(cardRow(ctx, "الأربعون النووية", "الإمام يحيى بن شرف النووي · متن", iconCircle(ctx, ICON_BOOK, 44), null, false))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(ctx, 12f), 0, 0)
                addView(tv(ctx, "29%", 12f, NAVY).apply { typeface = cairoBold(ctx) })
                addView(progress(ctx, 29).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 6f), 1f).apply { marginStart = dp(ctx, 10f) }
                })
            })
            addView(tv(ctx, "12 من 42 حديثًا", 12f, MUTED_ON_CREAM).apply {
                typeface = cairo(ctx); gravity = Gravity.RIGHT; setPadding(0, dp(ctx, 6f), 0, 0)
            })
            addView(button(ctx, "متابعة القراءة", false).apply {
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 160f), -2).apply { topMargin = dp(ctx, 12f); gravity = Gravity.RIGHT }
            })
        })
        addView(section(ctx, "المتون"))
        addView(card(ctx).apply {
            val items = listOf(
                Triple("الأربعون النووية", "الحديث · 42 حديثًا", ICON_LIST),
                Triple("متن أبي شجاع", "الفقه الشافعي · متن", ICON_LAYERS),
                Triple("تحفة الأطفال", "التجويد · متن منظوم", ICON_STAR),
                Triple("المقدمة الجزرية", "التجويد · متن منظوم", ICON_BEADS),
                Triple("الورقات", "أصول الفقه · متن", ICON_GEAR),
                Triple("البيقونية", "مصطلح الحديث · متن منظوم", ICON_LEAF),
                Triple("عقيدة العوام", "العقيدة · متن منظوم", ICON_MOON)
            )
            items.forEachIndexed { i, (name, sub, icon) ->
                if (i > 0) addView(divider(ctx))
                addView(plainRow(ctx, name, sub, icon))
            }
        })
    }
}
