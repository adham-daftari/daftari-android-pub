package com.daftari.app.ui.misc

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.library.Adhkar2
import com.daftari.app.library.Hadith2
import com.daftari.app.library.Hadith2Screen
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.quran.MushafFragment
import com.daftari.app.quran.QuranDb
import com.daftari.app.quran.QuranFragment
import com.daftari.app.tools.QiblaScreen
import com.daftari.app.tools.Tafsir3Screen
import java.time.LocalDate

/**
 * فهرس «المزيد» المعتمد: مسارات حقيقية، وأرقام محسوبة من الأصول، وبلا قيم نموذج.
 * الترتيب والمقاسات مأخوذة من shots/more.png في حزمة التصميم المعتمدة.
 */
class ReviewedMoreScreen : Fragment() {
    private val ink = ScopedPalette.NAVY
    private val cream = ScopedPalette.CREAM
    private val muted = ScopedPalette.CREAM
    private val gold = ScopedPalette.GOLD
    private val cardBg = ScopedPalette.EMERALD
    private val stroke = ScopedPalette.GOLD
    private val deep = ScopedPalette.NAVY

    private fun dp(n: Number) = (n.toFloat() * resources.displayMetrics.density).toInt()

    private fun round(c: Int, radius: Int, strokeWidth: Int = 0, strokeColor: Int = 0) =
        GradientDrawable().apply {
            setColor(c); cornerRadius = dp(radius).toFloat()
            if (strokeWidth > 0) setStroke(dp(strokeWidth), strokeColor)
        }

    private fun label(c: Context, s: String, size: Float, color: Int, bold: Boolean, amiri: Boolean = false) =
        TextView(c).apply {
            text = s; textSize = size; setTextColor(color)
            gravity = Gravity.CENTER
            textDirection = View.TEXT_DIRECTION_RTL
            typeface = resources.getFont(
                when {
                    amiri && bold -> R.font.amiri_bold
                    amiri -> R.font.amiri
                    bold -> R.font.cairo_bold
                    else -> R.font.cairo
                }
            )
        }


    /** وحدة العدد للكارت: 1 مفرد، 2-10 جمع، 11+ تمييز مفرد. */
    private fun arUnit(n: Int, one: String, few: String, many: String) = when {
        n == 1 -> one
        n in 2..10 -> few
        else -> many
    }

    /** صيغة العدد العربية: 1 مفرد، 2-10 جمع، 11+ تمييز مفرد. */
    private fun arCount(n: Int, one: String, few: String, many: String) = when {
        n == 1 -> one
        n in 2..10 -> "$n $few"
        else -> "$n $many"
    }

    private fun open(f: Fragment) { (activity as? com.daftari.app.MainActivity)?.openUnit(f) }

    override fun onCreateView(i: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        val c = requireContext(); val p = Prefs(c)
        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(14), dp(16), dp(22))
        }
        fun add(v: View, top: Int = 6) { col.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }) }

        add(label(c, "المزيد", 19f, cream, false, amiri = true), 0)

        val date = U.hijri(LocalDate.now(PrayerEngine.zoneOf(p)), false)
        // بلا اسم مدينة: Prefs.cityName افتراضه «القاهرة» والمواقيت افتراضها إحداثيات القاهرة،
        // فكتابة المدينة هنا هتكون قيمة نموذج مش موقع المستخدم.
        // المدينة تظهر فقط لو المستخدم اختار مدينة أو ثبّت موقعًا؛ افتراضي القاهرة ليس موقعه.
        val sub = if (p.locationSet) listOf(date, p.cityName).filter { it.isNotBlank() }.joinToString(" · ") else date
        if (sub.isNotEmpty()) add(label(c, sub, 12.5f, muted, false).apply { setPadding(0, dp(3), 0, 0) })

        val pages = c.assets.list("ship_1080").orEmpty()
            .count { Regex("page_[0-9]{3}\\.webp").matches(it) }
        // ٢٦ ديسمبر ٢٠٢٦ — **الكارت كان بيكدب على المستخدم.** عدد صفحات المصحف كان
        // بيتقاس من `ship_1080` (صور الصفحات) اللي بتتشال في النسخة الأساسية، والمصحف
        // شغال فعلًا من `quran.db` + `riwayat/mushaf` + `quran-library`. النتيجة: الكارت
        // بيقول «غير مضمَّن في هذه النسخة» والتاب بيفتح ٨ روايات بنصها. القاعدة:
        // **الكارت يقيس اللي بيشغّل الشاشة، مش أصل تاني بيخصها.**
        val riwayatMushaf = c.assets.list("riwayat/mushaf").orEmpty().count { it.endsWith(".json") }
        val hasQuranText = try { c.assets.open("quran.db").close(); true } catch (e: Throwable) { false }
        val mushafOk = pages > 0 || (riwayatMushaf > 0 && hasQuranText)
        val adhkar = Adhkar2.total(c)
        val suras = QuranDb.SURA_NAMES.size
        // أعداد مقروءة من الحزمة نفسها، عشان النسخة المقتطعة ما تدّعيش محتوى مش موجود.
        // عدد كتب الحديث = كتب سجل التطبيق نفسه (`Hadith2.BOOKS`) اللي ملفها موجود في library2.
        // العدّ القديم كان بيحسب كل JSON في المجلد، فكان بيعُدّ catalog.json وpaths.json وsigns.json
        // كتبَ حديث ويقول ٥ بدل ٢.
        val libFiles = c.assets.list("library2").orEmpty().toSet()
        val hadithBooks = Hadith2.BOOKS.count { (it + ".json") in libFiles }
        val tafsirs = c.assets.list("tafsir3").orEmpty()
            .count { it.endsWith(".json") && it != "limits.txt" }

        val summary = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(ScopedPalette.CREAM, ScopedPalette.CREAM)).apply { cornerRadius = dp(16).toFloat() }
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        summary.addView(label(c, "دفتري", 17f, ink, true, amiri = true))
        summary.addView(View(c).apply { setBackgroundColor(ScopedPalette.GOLD) },
            LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(8); leftMargin = dp(28); rightMargin = dp(28) })
        val stats = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(8), 0, 0) }
        listOf(
            adhkar to arUnit(adhkar, "ذكر في الأذكار", "أذكار موثّقة", "ذكرًا في الأذكار"),
            suras to arUnit(suras, "سورة", "سور", "سورة"),
            pages to arUnit(pages, "صفحة مصحف", "صفحات مصحف", "صفحة مصحف")
        ).filter { it.first > 0 }.forEach { (n, t) ->
            val item = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
            item.addView(label(c, n.toString(), 21f, ink, true))
            item.addView(label(c, t, 11.5f, ink, false).apply {
                maxLines = 2; setLineSpacing(0f, 1.05f); setPadding(dp(2), dp(1), dp(2), 0)
            })
            stats.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        summary.addView(stats)
        add(summary, 12)

        fun section(s: String) {
            add(TextView(c).apply {
                text = s; textSize = 12.5f; setTextColor(muted)
                typeface = resources.getFont(R.font.cairo)
                textDirection = View.TEXT_DIRECTION_RTL
                gravity = Gravity.START
            }, 14)
        }

        fun row(title: String, desc: String, icon: Int, go: () -> Unit) {
            val bar = LinearLayout(c).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(54)
                setPadding(dp(14), dp(9), dp(14), dp(9))
                background = round(cardBg, 14, 1, stroke)
                isClickable = true; isFocusable = true
                contentDescription = title
                setOnClickListener { go() }
            }
            bar.addView(ImageView(c).apply {
                setImageResource(icon)
                imageTintList = ColorStateList.valueOf(gold)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(dp(21), dp(21)))
            val labels = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                setPaddingRelative(dp(12), 0, 0, 0)
            }
            labels.addView(TextView(c).apply {
                text = title; textSize = 15f; setTextColor(cream)
                typeface = resources.getFont(R.font.cairo_bold)
                textDirection = View.TEXT_DIRECTION_RTL
            })
            labels.addView(TextView(c).apply {
                text = desc; textSize = 11.5f; setTextColor(muted)
                typeface = resources.getFont(R.font.cairo)
                textDirection = View.TEXT_DIRECTION_RTL
                setLineSpacing(0f, 1.05f)
            })
            bar.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
            add(bar, 6)
        }

        section("المحتوى")
        // ٢٦ ديسمبر ٢٠٢٦ — **ده الباب الوحيد للمكتبة والعلم في التطبيق.** كان الصف التاسع،
        // تحت حد الشاشة على شاشة مبتسكرولش (مقيس: آخر عقدة ظاهرة «التطبيق» عند y=2043)،
        // فالمستخدم مكانش بيوصله أصلًا و٥٧ كتاب كانوا بره المسار. **بقى أول صف.**
        row("كل الأبواب والأدوات", "فهرس الوحدات والبحث", R.drawable.mh_glyph_home) { open(com.daftari.app.ui.doors.DoorsGridFragment()) }
        row("المصحف", when {
            pages > 0 -> "الرسم العثماني، " + arCount(pages, "صفحة واحدة", "صفحات", "صفحة").replace(" ", "\u00A0")
            mushafOk -> "نص المصحف و" + arCount(riwayatMushaf, "رواية واحدة", "روايات", "رواية").replace(" ", "\u00A0")
            else -> "غير مضمَّن في هذه النسخة"
        }, R.drawable.mh_glyph_quran) { open(MushafFragment()) }
        row("الحديث", if (hadithBooks > 0) arCount(hadithBooks, "كتاب واحد بلا إنترنت", "كتب بلا إنترنت", "كتابًا بلا إنترنت") else "غير مضمَّن في هذه النسخة", R.drawable.mh_glyph_library) { open(Hadith2Screen.of("bukhari")) }
        // ٢٦ ديسمبر ٢٠٢٦ — **المكتبة كانت على بُعد ٣ دوسات كلهم تحت حد الشاشة**
        // (المزيد ← كل الأبواب ← العلم ← المكتبة)، والمستخدم مكانش بيوصلها. صف مباشر
        // بيوصّلها بدوسة واحدة، والعدد من الكتالوج نفسه مش من رقم مكتوب في الكود.
        val libBooks = try {
            val js = org.json.JSONObject(
                c.assets.open("library2/catalog.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            js.optJSONObject("books")?.length() ?: 0
        } catch (e: Throwable) { 0 }
        row("المكتبة", if (libBooks > 0) arCount(libBooks, "كتاب واحد", "كتب", "كتابًا").replace(" ", "\u00A0") + " وكتب ومراجع" else "غير مضمَّنة في هذه النسخة", R.drawable.mh_glyph_library) { open(com.daftari.app.library.LibraryFragment()) }
        row("التفسير", if (tafsirs > 0) arCount(tafsirs, "تفسير واحد في التطبيق", "تفاسير في التطبيق", "تفسيرًا في التطبيق") else "غير مضمَّن في هذه النسخة", R.drawable.mh_glyph_library) { open(Tafsir3Screen.of(1, 1)) }
        row("التلاوة", "فهرس السور والاستماع", R.drawable.ic_playing_sound) { open(QuranFragment()) }

        section("العبادة")
        row("الحفظ والختمة", "خطة حفظ ومراجعة", R.drawable.mh_glyph_khatma) { open(com.daftari.app.hifz.PracticeScreen.open(0)) }
        row("القبلة", "اتجاه القبلة من موقعك", R.drawable.mh_glyph_qibla) { open(QiblaScreen()) }

        section("التطبيق")
        row("الإعدادات", "الإشعارات والمظهر", R.drawable.mh_glyph_gear) { open(SettingsGridScreen()) }
        row("عن دفتري", "الإصدار والمصادر", R.drawable.mh_glyph_more) { open(LicensesScreen()) }
        row("جولة في التطبيق", "أين تجد كل شيء، خطوة خطوة", R.drawable.mh_glyph_more) { open(com.daftari.app.ui.onboarding.TourFragment()) }
        // ٢٥ ديسمبر ٢٠٢٦ — المدخل اتشال من الواجهة. مزامنة جوجل محتاجة تسجيل SHA-1 على
        // Google Cloud، ومفيش طريق تاني على أندرويد ⇒ مش بند قبل ٢٧. شاشة بتفتح وتقول
        // «مش متظبط» أسوأ من مدخل مش موجود: بتوعد بحاجة وبتعتذر عنها في نفس اللحظة.
        row("النسخ الاحتياطي", "تصدير واستيراد الدفتر", R.drawable.mh_glyph_tasks) { open(MoreFragment()) }

        val scroll = ScrollView(c).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt())
            setBackgroundColor(deep)
            isFillViewport = true
            addView(col)
        }
        val frame = FrameLayout(c).apply { setBackgroundColor(deep) }
        frame.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        // ٢٦ ديسمبر ٢٠٢٦ — **اتشالت طبقة زخرفية كانت متراكبة على الشاشة كلها.**
        // كانت `View` بإطار ذهبي ١px فوق الـScrollView بالظبط (`-1,-1`)، وهي الحاجة
        // الوحيدة بين الإصبع والقايمة. الشاشة مش بتسكرول عند المستخدم رغم إن الشجرة
        // بتقول `scrollable=true` — فالطبقة هي المشتبه الوحيد، وشيلها مش بيغيّر أي محتوى
        // (إطار زخرفي). «ممنوع شغل تجميلي» — وده بالظبط اللي اتشال.
        return frame
    }
}
