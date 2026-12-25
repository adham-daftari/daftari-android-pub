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

/** شاشات ٢٦–٣٢: الأذكار · الأذان · المصحف · التفاسير · الإشعارات */

/** سطر كارت بسيط: عنوان + وصف + أيقونة يمين + شيفرون شمال */
private fun listRow(ctx: Context, title: String, sub: String?, icon: Int, circle: Boolean = true): LinearLayout =
    cardRow(ctx, title, sub, iconCircle(ctx, icon), null, true)


/** سطر تذييل الكارت: المصدر على اليمين، والعدّاد على الشمال (زي الموكاب) */
private fun foot(ctx: Context, n: String, unit: String, label: String): LinearLayout =
    LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        setPadding(0, dp(ctx, 12f), 0, 0)
        addView(tv(ctx, label, 13f, MUTED_ON_CREAM).apply {
            typeface = cairo(ctx)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        addView(countChip(ctx, n, unit), LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(ctx, 10f) })
    }

/** ٢٦ — الدعاء والرقية */
object S26 {
    const val ID = 26
    const val NAME = "الدعاء والرقية"
    fun build(ctx: Context): View = screen(ctx, NAME, "الرقية · المأثور · القرآن", com.daftari.app.blk2.B2.dateLine(ctx), 2) {
        addView(tabs(ctx, listOf("القرآن", "المأثور", "الاستغفار"), 0))
        addView(section(ctx, "السبع المثاني"))
        addView(card(ctx).apply {
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    addView(tv(ctx, "السبع المثاني", 12f, GOLD).apply { typeface = cairoBold(ctx); gravity = Gravity.RIGHT })
                    addView(rowTitle(ctx, "سورة الفاتحة"))
                })
                addView(iconCircle(ctx, ICON_SHIELD, 40))
                addView(chip(ctx, "7 آيات").apply {
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(ctx, 10f) }
                })
            })
            addView(scripture(ctx, "نص سورة الفاتحة من بيانات المصحف", 18f).apply { setPadding(0, dp(ctx, 10f), 0, 0) })
            addView(placeholder(ctx, "بلاسهولدر — نص الآيات ييجي من بيانات المصحف"))
            addView(divider(ctx))
            addView(tv(ctx, "أم الكتاب", 13f, MUTED_ON_CREAM).apply { typeface = cairo(ctx); gravity = Gravity.CENTER })
        })
        addView(card(ctx).apply {
            addView(scripture(ctx, "نص المعوذتين من بيانات المصحف", 18f))
            addView(placeholder(ctx, "بلاسهولدر — نص الآيات ييجي من بيانات المصحف"))
            addView(foot(ctx, "3", "مرات", "الفلق والناس"))
        })
        addView(card(ctx).apply {
            addView(scripture(ctx, "دعاء من مكتبة الأذكار", 18f))
            addView(placeholder(ctx, "بلاسهولدر — نص الدعاء ييجي من مكتبة الأذكار"))
            addView(foot(ctx, "3", "مرات", "رواه مسلم"))
        })
        addView(card(ctx).apply {
            addView(scripture(ctx, "دعاء الشفاء من مكتبة الأذكار", 18f))
            addView(placeholder(ctx, "بلاسهولدر — نص الدعاء ييجي من مكتبة الأذكار"))
            addView(foot(ctx, "1", "مرة", "متفق عليه"))
        })
    }
}

/** ٢٧ — إعدادات الأذكار */
object S27 {
    const val ID = 27
    const val NAME = "إعدادات الأذكار"
    fun build(ctx: Context): View = screen(ctx, NAME, "الورد والتنبيهات", com.daftari.app.blk2.B2.dateLine(ctx), 2) {
        addView(section(ctx, "الورد اليومي"))
        addView(card(ctx).apply {
            addView(cardRow(ctx, "أذكار الصباح والمساء", "عدد الأذكار في الباب", stepper(ctx, "24"), null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "أذكار النوم", "عدد الأذكار في الباب", stepper(ctx, "13"), null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "الذكر بعد السلام من الصلاة", "عدد الأذكار في الباب", stepper(ctx, "8"), null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "إعادة الورد كل يوم", "يبدأ من أول ذكر كل فجر", toggle(ctx, true), null, false))
        })
        addView(section(ctx, "التنبيهات"))
        addView(card(ctx).apply {
            addView(cardRow(ctx, "تنبيه أذكار الصباح", "5:30 صباحًا · كل يوم", toggle(ctx, true), null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "تنبيه أذكار المساء", "4:45 عصرًا · كل يوم", toggle(ctx, true), null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "تنبيه أذكار النوم", "10:30 مساءً · كل يوم", toggle(ctx, false), null, false))
        })
        addView(section(ctx, "العداد والمظهر"))
        addView(card(ctx).apply {
            addView(cardRow(ctx, "عداد التسبيح", "القيمة الافتراضية للزر", stepper(ctx, "33"), null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "حجم خط الأذكار", null, tabs(ctx, listOf("صغير", "وسط", "كبير"), 1, true).apply {
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 150f), -2)
            }, null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "صوت النقرة", "عند كل تسبيحة", toggle(ctx, true), null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "إخفاء الأذكار المكتملة", "تختفي بعد «تم»", toggle(ctx, true), null, false))
        })
        addView(section(ctx, "عام"))
    }
}

/** ٢٨ — الأذان */
object S28 {
    const val ID = 28
    const val NAME = "الأذان"
    fun build(ctx: Context): View = screen(ctx, NAME, "الأذان والإقامة", com.daftari.app.blk2.B2.dateLine(ctx), 2) {
        addView(section(ctx, "صلوات اليوم"))
        addView(card(ctx).apply {
            val prayers = listOf(
                Triple("الفجر", "5:09 صباحًا", true),
                Triple("الظهر", "11:49 صباحًا", true),
                Triple("العصر", "2:38 مساءً", true),
                Triple("المغرب", "4:56 مساءً", true),
                Triple("العشاء", "6:19 مساءً", true)
            )
            prayers.forEachIndexed { i, (n, t, on) ->
                if (i > 0) addView(divider(ctx))
                addView(cardRow(ctx, n, t, toggle(ctx, on), null, false))
            }
        })
        addView(section(ctx, "الصوت"))
        addView(card(ctx).apply {
            addView(cardRow(ctx, "نغمة الأذان", "أذان الحرم", null, null, true))
            addView(divider(ctx))
            addView(cardRow(ctx, "الأذان أثناء المكالمات", "يؤجل لآخر المكالمة", toggle(ctx, false), null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "اهتزاز مع الأذان", null, toggle(ctx, true), null, false))
        })
        addView(section(ctx, "التوقيت"))
        addView(card(ctx).apply {
            addView(cardRow(ctx, "تنبيه قبل الأذان", "إشعار خفيف قبل الموعد", stepper(ctx, "15"), null, false))
            addView(divider(ctx))
            addView(cardRow(ctx, "مدة الإقامة", "بعد كل أذان", stepper(ctx, "15"), null, false))
        })
        addView(section(ctx, "الفجر"))
        addView(card(ctx).apply {
            addView(cardRow(ctx, "التثويب في أذان الفجر", "الصلاة خير من النوم", toggle(ctx, true), null, false))
        })
    }
}

/** ٢٩ — فهرس السور */
object S29 {
    const val ID = 29
    const val NAME = "فهرس السور"
    private val surahs = listOf(
        Triple("الفاتحة", "مكية", 7), Triple("البقرة", "مدنية", 286), Triple("آل عمران", "مدنية", 200),
        Triple("النساء", "مدنية", 176), Triple("المائدة", "مدنية", 120), Triple("الأنعام", "مكية", 165),
        Triple("الأعراف", "مكية", 206), Triple("الأنفال", "مدنية", 75), Triple("التوبة", "مدنية", 129),
        Triple("يونس", "مكية", 109), Triple("هود", "مكية", 123), Triple("يوسف", "مكية", 111),
        Triple("الرعد", "مدنية", 43), Triple("إبراهيم", "مكية", 52), Triple("الحجر", "مكية", 99)
    )

    fun build(ctx: Context): View = screen(ctx, NAME, "114 سورة · 6236 آية", com.daftari.app.blk2.B2.dateLine(ctx), 1) {
        addView(searchField(ctx, "ابحث باسم السورة أو رقمها"))
        addView(tabs(ctx, listOf("الكل · 114", "مكية · 86", "مدنية · 28"), 0))
        addView(card(ctx).apply {
            surahs.forEachIndexed { i, (name, kind, ayat) ->
                if (i > 0) addView(divider(ctx))
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(ctx, 9f), 0, dp(ctx, 9f))
                    addView(LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                        addView(rowTitle(ctx, name))
                        addView(rowSub(ctx, "$kind · $ayat آية"))
                    })
                    addView(android.widget.TextView(ctx).apply {
                        // ٢٥ ديسمبر ٢٠٢٦ — الرقم ده على كارت ورقي: الذهبي عليه ٢٫١٥:١، والنص بقى GOLD_INK.
                        text = (i + 1).toString(); textSize = 13f; setTextColor(GOLD_INK); gravity = Gravity.CENTER
                        typeface = cairoBold(ctx)
                        background = roundRect(dp(ctx, 15f).toFloat(), android.graphics.Color.TRANSPARENT, GOLD_55, dp(ctx, 1f))
                        layoutParams = LinearLayout.LayoutParams(dp(ctx, 30f), dp(ctx, 30f))
                    })
                })
            }
        })
    }
}

/** ٣٠ — قارئ السورة */
object S30 {
    const val ID = 30
    const val NAME = "قارئ السورة"
    fun build(ctx: Context): View = screen(ctx, NAME, "الجزء 29", com.daftari.app.blk2.B2.dateLine(ctx), 1) {
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 10f), 0, 0)
            addView(tv(ctx, "آخر ما قرأت", 12f, CREAM_45).apply { typeface = cairo(ctx) })
            addView(android.view.View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            addView(iconCircle(ctx, ICON_BOOKMARK, 34, false).apply {
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 34f), dp(ctx, 34f)).apply { marginStart = dp(ctx, 8f) }
            })
            addView(iconCircle(ctx, ICON_SHIELD, 34, false).apply {
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 34f), dp(ctx, 34f)).apply { marginStart = dp(ctx, 8f) }
            })
        })
        addView(tabs(ctx, listOf("لون أحكام التجويد", "عادي", "ملون"), 2, true))
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 10f), dp(ctx, 18f), dp(ctx, 10f), dp(ctx, 18f))
            background = roundRect(dp(ctx, 10f).toFloat(), CREAM, GOLD_55, dp(ctx, 1f))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 12f) }
            addView(tv(ctx, "سُورَةُ المُلْك", 22f, NAVY).apply {
                typeface = amiriBold(ctx); gravity = Gravity.CENTER
            })
            addView(tv(ctx, "مكية · 30 آية", 11f, MUTED_ON_CREAM).apply {
                typeface = cairo(ctx); gravity = Gravity.CENTER
            })
            addView(tv(ctx, "بِسْمِ اللَّهِ الرَّحْمَنِ الرَّحِيمِ", 18f, NAVY).apply {
                typeface = quranFace(ctx); gravity = Gravity.CENTER
                setPadding(0, dp(ctx, 14f), 0, dp(ctx, 10f))
            })
            addView(scripture(ctx, "نص صفحة المصحف (604 صفحات) يترسم هنا من بيانات المصحف المتشققة", 17f, NAVY, true))
            addView(placeholder(ctx, "بلاسهولدر — نص الصفحة من بيانات المصحف، مش من عندي"))
        })
        addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 12f), 0, 0)
            addView(iconCircle(ctx, ICON_PLAY, 36).apply {
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 36f), dp(ctx, 36f))
            })
            addView(tv(ctx, "562 من 604", 12f, CREAM_65).apply {
                typeface = cairo(ctx); gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(ctx, 12f) }
            })
            addView(progress(ctx, 93).apply {
                layoutParams = LinearLayout.LayoutParams(dp(ctx, 120f), dp(ctx, 6f))
            })
        })
    }
}

/** ٣١ — التفاسير */
object S31 {
    const val ID = 31
    const val NAME = "التفاسير"
    fun build(ctx: Context): View = screen(ctx, NAME, "جزء 3 · رف 4", com.daftari.app.blk2.B2.dateLine(ctx), 1) {
        addView(card(ctx).apply {
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(tv(ctx, "آخر آية فتحتها", 12f, GOLD).apply { typeface = cairoBold(ctx) })
                addView(android.view.View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                addView(tv(ctx, "الملك · 1", 12f, MUTED_ON_CREAM).apply { typeface = cairo(ctx) })
            })
            addView(placeholder(ctx, "بلاسهولدر — نص الآية من بيانات المصحف"))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(ctx, 10f), 0, 0)
                addView(button(ctx, "متابعة", false).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(ctx, 110f), -2)
                })
                addView(android.view.View(ctx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                addView(tv(ctx, "ابن كثير · الجزء 29", 12f, MUTED_ON_CREAM).apply { typeface = cairo(ctx) })
            })
        })
        addView(section(ctx, "حزمة التفاسير"))
        addView(card(ctx).apply {
            addView(listRow(ctx, "التفسير الميسر", "مجمع الملك فهد", ICON_BOOK))
            addView(divider(ctx))
            addView(listRow(ctx, "المختصر في التفسير", "مركز تفسير للدراسات القرآنية", ICON_BOOK))
            addView(divider(ctx))
            addView(listRow(ctx, "تفسير الجلالين", "جلال الدين المحلي (ت 864هـ) وجلال الدين السيوطي (ت 911هـ)", ICON_BOOK))
        })
        addView(section(ctx, "في المكتبة"))
        addView(card(ctx).apply {
            addView(listRow(ctx, "تفسير ابن كثير", "ابن كثير الدمشقي، ت 774هـ", ICON_BOOK))
        })
    }
}

/** ٣٢ — الإشعارات */
object S32 {
    const val ID = 32
    const val NAME = "الإشعارات"

    private fun note(ctx: Context, title: String, sub: String, whenText: String, icon: Int): LinearLayout =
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
            })
            addView(tv(ctx, whenText, 11f, MUTED_ON_CREAM).apply { typeface = cairo(ctx) })
        }

    fun build(ctx: Context): View = screen(ctx, NAME, "سجل التنبيهات", com.daftari.app.blk2.B2.dateLine(ctx), 2) {
        addView(tabs(ctx, listOf("الكل", "الأذكار", "المصحف", "الصلاة"), 0))
        addView(section(ctx, "اليوم"))
        addView(note(ctx, "أذكار الصباح جاهزة", "24 ذكرًا في باب الصباح، ابدأ يومك بالورد اليومي.", "6:15 صباحًا", ICON_SUN))
        addView(note(ctx, "المغرب بعد 15 دقيقة", "الأذان 4:56 مساءً", "4:41 مساءً", ICON_MOSQUE))
        addView(note(ctx, "ورد اليوم", "أكملت 11 من 45 · الباقي 34", "9:02 صباحًا", ICON_BOOKMARK))
        addView(section(ctx, "أمس"))
        addView(note(ctx, "آية اليوم", "«ومن يتق الله يجعل له مخرجًا»", "7:00 صباحًا", ICON_BOOK))
        addView(note(ctx, "انتهى ورد المساء", "24 من 24 · بارك الله فيك", "5:30 مساءً", ICON_BEADS))
        addView(note(ctx, "تنبيه أذكار النوم", "10:30 مساءً · كل يوم", "10:30 مساءً", ICON_MOON))
        addView(note(ctx, "أكملت 100 تسبيحة", "سبحان الله وبحمده · ورد الصباح", "2:10 مساءً", ICON_HEART))
        addView(section(ctx, "قبل يومين"))
        addView(note(ctx, "أذكار الصباح جاهزة", "24 ذكرًا في باب الصباح، ابدأ يومك بالورد اليومي.", "قبل يومين", ICON_SUN))
        addView(note(ctx, "آية اليوم", "«فإن مع العسر يسرًا»", "قبل يومين", ICON_BOOK))
    }
}
