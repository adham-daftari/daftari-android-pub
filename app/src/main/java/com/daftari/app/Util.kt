package com.daftari.app

import android.content.Context
import android.content.res.Configuration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object U {
    private val AR = charArrayOf('٠','١','٢','٣','٤','٥','٦','٧','٨','٩')
    /** عزل اتجاه (LRI…PDI) حول أي رقم فيه فواصل، فالترتيب ما ينقلبش في نص عربي. */
    fun isolate(s: String): String = "\u2066" + s + "\u2069"

    /**
     * عزل أي مقطع لاتيني (كلمة أو اسم أو رخصة) جوه نص عربي، فالترتيب ما يتكسرش
     * وما ينفصلش حرف عن باقي الكلمة في العرض. الأثر بصري بحت، ومفيش أي تغيير في النص نفسه.
     */
    // ١٩ ديسمبر ٢٠٢٦: المقطع بيبدأ بحرف أو رقم، والشرطة السفلية جزء منه.
    // قبل كده «3.65.0 build 122» كان بيتعزل من «build» بس، و«pages/quran_page_map.sqlite3»
    // كان بيتقطع عند أول «_». والعزل بيحصل **بس** لو المقطع فيه حرف لاتيني،
    // فالأرقام الخالصة (3.65.0 · 1/8 · 45%) مابتتعزلش زي ما الاختبارات بتشترط.
    private val LATIN_RUN by lazy {
        Regex("\\(?[A-Za-z0-9_][A-Za-z0-9 .,:;'\\-_/()]*[A-Za-z0-9_).]|[A-Za-z]")
    }
    fun bidi(s: String): String = try {
        LATIN_RUN.replace(s) { m ->
            val v = m.value
            val hasLatin = v.any { it in 'A'..'Z' || it in 'a'..'z' }
            if (v.length < 2 || !hasLatin) v else "\u2066" + v + "\u2069"
        }
    } catch (e: Throwable) { s }

    /**
     * وضع الأرقام العام. الافتراضي **الأرقام العربية 1 2 3 4** (قرار المستخدم 2026-12-13)،
     * واللي عايز الهندية ٠١٢٣ بيوّلها من الإعدادات. النص في الكود بيفضل لاتيني دايمًا،
     * والتحويل بيحصل وقت العرض عن طريق [digits] — قاعدة `latin_digits_allowed.txt`.
     */
    // ٢٤ ديسمبر ٢٠٢٦ — **رجعت `var` لأن `val` كسرت التستات.** كوميت `b8ffc52` حوّلها لـ`val`
    // بكومنت بيقول «صفر إسناد في الشجرة كلها» — والفحص كان على `app/src/main` بس،
    // والتستات بتسندها في ٣ مواضع (`LibraryLocationDigitsTest.kt:20` · `UtilTest.kt:15` ·
    // `UtilTest.kt:47`) عشان تختبر التحويل نفسه مش حالة الإعداد. النتيجة:
    // `e: ... : Val cannot be reassigned` في `compileDebugUnitTestKotlin`.
    // **الرقم الافتراضي فضل لاتيني** (قرار المستخدم ٢٠٢٦-١٢-١٣) والتوجل لسه مشال من
    // الإعدادات (`SettingsScreen.kt:120` · `Prefs.kt:74`) — القيمة `false` زي ما هي،
    // واللي اتغير إن الحقل يقبل الإسناد تاني. **و`@Volatile` رجع معاه** لأن
    // `volatile` على `var` قانوني، والحقل بيتقرا من خيوط غير خيط الإقلاع.
    @Volatile var arabicMode: Boolean = false

    /** ITM-0057: تصحيح المستخدم للتاريخ الهجري بالأيام (−٢..+٢)، بيتحدّث من `Prefs.hijriOffset`. */
    @Volatile
    var hijriOffsetDays: Int = 0

    /**
     * المُنسّق الوحيد للأرقام في الواجهة. **الافتراضي غربي 0-9** بقرار المستخدم (١٢ ديسمبر ٧:٢١م،
     * وأكّده ١٣ ديسمبر ٣:١٥م): «احنا متفقين على ارقام هتكون مش هنديه... زي كده 123655488».
     * الهندية ٠١٢٣ اختيار من الإعدادات، مش الافتراضي.
     *
     * استخدم `digits(s)` من غير الراية: بيقرا `arabicMode` اللي بيتحدّث من `false`
     * عند الإقلاع وعند كل تبديل. الراية الصريحة للحالتين دول بس: قيمة قابلة للنسخ (رقم/كود)
     * بـ`false`، ونص لازم يفضل هندي مهما كان الإعداد بـ`true`.
     */
    /**
     * ١٥ ديسمبر ٢٠٢٦: قص نص عربي عند **آخر كلمة كاملة**، مش عند حرف.
     * `.take(n)` على نص عربي بيقصّ الكلمة («الرحمن الرحي») — والقارئ بيفتكر إن ده خطأ في
     * المصحف أو في الحديث، مش في العرض. لو مفيش مسافة معقولة بنرجع القص كما هو.
     */
    fun clipAtWord(s: String, limit: Int): String {
        if (s.length <= limit) return s
        val cut = s.take(limit)
        val sp = cut.lastIndexOf(' ')
        return if (sp > limit / 2) cut.substring(0, sp).trimEnd() + "…" else cut.trimEnd() + "…"
    }

    /**
     * ١ يناير ٢٠٢٧ — **الوقت ١٢ ساعة بـ«ص»/«م»، وبلا صفر في خانة الساعة** (قرار Main).
     *
     * السبب مقيس: في مقاس الساعة (٢٤–٣٠px) «٠» بتترسم نقطة و«٥» بتترسم دايرة، فـ«٠٥:١٨»
     * بتتقري «·O:١٨» و«٠٠:١٨» نقطتين وبس — الوقت نفسه بيبقى غامض. فالساعة بلا صفر
     * («٥:١٨ ص» · «١٢:٠٠ ص») والدقايق رقمين دايمًا.
     *
     * @param h24 الساعة بنظام ٢٤ (٠..٢٣)
     */
    fun time12(h24: Int, minute: Int): String {
        val h = ((h24 % 24) + 24) % 24
        val suffix = if (h < 12) "ص" else "م"
        val h12 = when (h % 12) { 0 -> 12; else -> h % 12 }
        val mm = if (minute < 10) "0" + minute else "" + minute
        return digits("$h12:$mm") + " " + suffix
    }

    fun digits(s: String, arabic: Boolean): String {
        if (!arabic) return s
        val sb = StringBuilder()
        for (c in s) sb.append(if (c in '0'..'9') AR[c - '0'] else c)
        return sb.toString()
    }
    /** النسخة الافتراضية: تتبع إعداد المستخدم (`arabicMode` ← `false`). */
    fun digits(s: String): String = digits(s, arabicMode)

    /**
     * ٢٥ ديسمبر ٢٠٢٦ — **٠-٩ ⇒ 0-9 في المحتوى وقت العرض.**
     *
     * قاعدة صاحب التطبيق «1234 بس». `digits` بتحوّل من **لاتيني لهندي** بس؛ فالمحتوى
     * اللي مكتوب فيه رقم عربي-هندي بالإيد (`نص المصحف — سورة البقرة: ٢٠١` · `البقرة: ٢٥٥` ·
     * `الآية ١١٩` · `١١٤ سور`) كان بيوصل الشاشة زي ما هو مهما كان الإعداد، لأن ولا دالة
     * كانت بتلمسه. القياس لقى ٩ نصوص كده على الشاشات.
     *
     * **علامة الآية ﴿…﴾ مستثناة**: قرار ٢٢ ديسمبر إن رقم الآية جوّاها عربي-هندي دايمًا،
     * لأنه جزء من النص القرآني والرقم اللاتيني بيكسر شكل العلامة في الطبعة.
     */
    fun latinDigits(s: String): String {
        var has = false
        for (c in s) if (c in '٠'..'٩') { has = true; break }
        if (!has) return s
        val sb = StringBuilder(s.length)
        var inAyah = false
        for (c in s) {
            if (c == '\uFD3F') inAyah = true          // ﴿
            else if (c == '\uFD3E') inAyah = false    // ﴾
            sb.append(if (!inAyah && c in '٠'..'٩') ('0' + (c - '٠')) else c)
        }
        return sb.toString()
    }


    /**
     * رقم آية **جوّه علامة الآية** ﴿…﴾ — عربي-هندي دايمًا، مهما كان إعداد أرقام المستخدم.
     *
     * ٢٢ ديسمبر ٢٠٢٦ — قرار صاحب التطبيق (٦:٤٧م): «أرقام الآيات (علامة الآية) ١٢٣
     * عربي-هندي زي المصحف، وباقي أرقام الشاشة لاتينية.» والسبب إن العلامة جزء من
     * النص القرآني، والرقم اللاتيني جوّاها بيكسر شكلها في الطبعة.
     *
     * ليه دالة مش `digits(n, true)` في كل موضع: الحكم ده اتطبّق في ١٠ مواضع، ولما
     * الحكم يتكتب في مكان واحد ما بيتنساش في موضع جديد. أي `﴿` بيتحط جنبه رقم
     * لازم يعدّي من هنا.
     */
    fun ayahNum(n: Int): String = digits(n.toString(), true)

    /**
     * حجم مقروء: بايت تحت الكيلو، وبعدها ك.ب/م.ب/ج.ب/ت.ب.
     * التقريب: عدد صحيح لو ≥١٠٠، وعشري واحد تحت كده.
     * [arabic] الافتراضي الإعداد العام؛ اللي عنده `Context` يبعت `false`.
     */
    fun size(bytes: Long, arabic: Boolean = arabicMode): String {
        val units = arrayOf("ك.ب", "م.ب", "ج.ب", "ت.ب")
        if (bytes < 1024L) return digits(bytes.toString(), arabic) + " بايت"
        var v = bytes.toDouble() / 1024.0
        var i = 0
        while (v >= 1024.0 && i < units.lastIndex) { v /= 1024.0; i++ }
        val s = if (v >= 100.0) String.format(Locale.US, "%.0f", v) else String.format(Locale.US, "%.1f", v)
        return digits(s, arabic) + " " + units[i]
    }

    /**
     * تحليل رقم من نص المستخدم: بيقبل الأرقام الهندية (٠-٩) والفارسية (۰-۹) واللاتينية.
     * الحقل اللي بيتعرض بـ[digits] لازم يتحلّل من هنا، وإلا `toIntOrNull()` بيرجّع null
     * والقيمة بتبقى الافتراضي من غير ما المستخدم يعرف.
     */
    fun parseInt(s: String): Int? = s.map { c ->
        when {
            c in '٠'..'٩' -> '0' + (c - '٠')
            c in '۰'..'۹' -> '0' + (c - '۰')
            else -> c
        }
    }.joinToString("").trim().toIntOrNull()

    /**
     * ٢٤ ديسمبر ٢٠٢٦ — **الأرقام الهندية الجاية من المحتوى.** قاعدة المستخدم (١٠ ديسمبر):
     * 1234 بس. `digits` بتحوّل اللاتيني لعربي، لكن النص الجاي من الكتب والفتاوى فيه أرقام
     * هندية **مكتوبة في المصدر** («الآية ١١٩» · «حديث ٥٤٧١»)، و`digits` ما بتمسهاش.
     * الدالة دي بترجّعها لاتيني وقت العرض.
     *
     * **المستثنى باتفاق مع صاحب التطبيق:** أرقام جوّه علامة الآية ﴿…﴾ (جزء من النص
     * القرآني)، والسنين الهجرية اللي بعدها «ه» زي «(ت ٧٥١هـ)».
     */
    fun latin(s: String): String {
        if (s.isEmpty()) return s
        val sb = StringBuilder(s.length)
        var inAyah = false
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\uFD3F') { inAyah = true; sb.append(c); i++; continue }
            if (c == '\uFD3E') { inAyah = false; sb.append(c); i++; continue }
            val idx = AR.indexOf(c)
            if (idx >= 0 && !inAyah) {
                var j = i
                while (j < s.length && AR.indexOf(s[j]) >= 0) j++
                val after = if (j < s.length) s[j] else ' '
                if (after == 'ه') { sb.append(s, i, j); i = j; continue }
                sb.append(('0' + idx))
            } else sb.append(c)
            i++
        }
        return sb.toString()
    }

    /**
     * ١٦ ديسمبر ٢٠٢٦ — **سؤال واحد، مصدر واحد: «الشاشة ليليّة دلوقتي؟»**
     *
     * `Prefs.themeMode` فيه تلات حالات مش اتنين: `0` حسب النظام · `1` نهاري · `2` ليلي
     * (`SettingsScreen:200`، و`DaftariApp.applyTheme` بيترجمهم لـAppCompat).
     * يعني `themeMode == 2` **مش** إجابة: على `0` مع نظام ليلي الشاشة ليلية فعلًا
     * و`== 2` بترجّع `false`؛ وعلى `1` في نظام ليلي بترجّع `false` وده صح بالحظ مش بالحساب.
     *
     * بعد `applyTheme` الـconfig هو اللي عارف الحقيقة، فبنسأله هو — نفس اللي
     * `ThemePacks:166` و`:195` بيعملوه.
     */
    fun isDarkNow(ctx: Context): Boolean =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private val FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    fun today(): String = LocalDate.now().format(FMT)
    fun parse(d: String): LocalDate = LocalDate.parse(d, FMT)

    private val WEEKDAYS = mapOf(
        java.time.DayOfWeek.SATURDAY to "السبت", java.time.DayOfWeek.SUNDAY to "الأحد",
        java.time.DayOfWeek.MONDAY to "الاثنين", java.time.DayOfWeek.TUESDAY to "الثلاثاء",
        java.time.DayOfWeek.WEDNESDAY to "الأربعاء", java.time.DayOfWeek.THURSDAY to "الخميس",
        java.time.DayOfWeek.FRIDAY to "الجمعة")
    fun weekday(d: LocalDate): String = WEEKDAYS[d.dayOfWeek] ?: ""

    /**
     * ١٥ ديسمبر ٢٠٢٦: اسم اليوم **بدون أداة التعريف** — للتسميات الضيقة (مخططات وأعمدة).
     * كل أسماء [WEEKDAYS] بتبدأ بـ«ال»، فقصّها بـ`take(2)` بيرجّع «ال» لكل الأعمدة.
     * الشكل المختصر بييجي من جدول، **مش من قص نص**.
     */
    private val WEEKDAYS_SHORT = mapOf(
        java.time.DayOfWeek.SATURDAY to "سبت", java.time.DayOfWeek.SUNDAY to "أحد",
        java.time.DayOfWeek.MONDAY to "اثنين", java.time.DayOfWeek.TUESDAY to "ثلاثاء",
        java.time.DayOfWeek.WEDNESDAY to "أربعاء", java.time.DayOfWeek.THURSDAY to "خميس",
        java.time.DayOfWeek.FRIDAY to "جمعة")
    fun weekdayShort(d: LocalDate): String = WEEKDAYS_SHORT[d.dayOfWeek] ?: ""

    private val G_MONTHS = arrayOf("يناير","فبراير","مارس","أبريل","مايو","يونيو","يوليو","أغسطس","سبتمبر","أكتوبر","نوفمبر","ديسمبر")
    fun gregorian(d: LocalDate, arabic: Boolean): String =
        digits("${d.dayOfMonth}", arabic) + " " + G_MONTHS[d.monthValue - 1] + " " + digits("${d.year}", arabic) + " م"

    private val H_MONTHS = arrayOf("محرم","صفر","ربيع الأول","ربيع الآخر","جمادى الأولى","جمادى الآخرة","رجب","شعبان","رمضان","شوال","ذو القعدة","ذو الحجة")
    /**
     * ITM-0212: (سنة، شهر ١..١٢، يوم) هجري — بنفس تقويم أم القرى وبنفس تصحيح الهلال
     * اللي `hijri` بيستخدمه، عشان شاشة المناسبات ما تختلفش عن باقي الشاشات.
     */
    fun hijriFields(d: LocalDate): Triple<Int, Int, Int> {
        val cal = try {
            val c = android.icu.util.IslamicCalendar(android.icu.util.ULocale("ar_SA"))
            c.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
            c
        } catch (e: Throwable) { android.icu.util.IslamicCalendar() }
        val dd = if (hijriOffsetDays == 0) d else d.plusDays(hijriOffsetDays.toLong())
        cal.time = java.util.Date.from(dd.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant())
        return Triple(
            cal.get(android.icu.util.IslamicCalendar.YEAR),
            cal.get(android.icu.util.IslamicCalendar.MONTH) + 1,
            cal.get(android.icu.util.IslamicCalendar.DAY_OF_MONTH)
        )
    }

    fun hijri(d: LocalDate, arabic: Boolean): String {
        return try {
            // أم القرى هي التقويم اللي المستخدم المصري/الخليجي بيتوقعه (١ رجب ١٤٤٨ = الخميس ١٠ ديسمبر ٢٠٢٦).
            // IslamicCalendar() الافتراضي تقويم جدولي حسابي وبيطلع يوم قبلها: اتقاس إن ١٣ ديسمبر ٢٠٢٦
            // كان بيطلع «٣ رجب» والصح «٤ رجب».
            val cal = try {
                val c = android.icu.util.IslamicCalendar(android.icu.util.ULocale("ar_SA"))
                c.calculationType = android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
                c
            } catch (e: Throwable) { android.icu.util.IslamicCalendar() }
            // التصحيح بيتطبّق على اليوم اللي بنحوّله، فكل تواريخ التطبيق بتتحرك مع بعضها.
            val dd = if (hijriOffsetDays == 0) d else d.plusDays(hijriOffsetDays.toLong())
            cal.time = java.util.Date.from(dd.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant())
            val hy = cal.get(android.icu.util.IslamicCalendar.YEAR)
            val hm = cal.get(android.icu.util.IslamicCalendar.MONTH)
            val hd = cal.get(android.icu.util.IslamicCalendar.DAY_OF_MONTH)
            digits("$hd", arabic) + " " + H_MONTHS[hm] + " " + digits("$hy", arabic) + " هـ"
        } catch (e: Exception) { "" }
    }

    fun hourLabel(h: Int, arabic: Boolean): String {
        val ampm = if (h < 12) "ص" else "م"
        var h12 = h % 12; if (h12 == 0) h12 = 12
        return digits("$h12", arabic) + " " + ampm
    }
    fun nowMinutes(): Int { val t = LocalTime.now(); return t.hour * 60 + t.minute }
    fun toMinutes(timeText: String): Int? {
        val m = Regex("^(\\d{1,2})[:٫.](\\d{2})").find(timeText.trim()) ?: return null
        val h = m.groupValues[1].toInt(); val mi = m.groupValues[2].toInt()
        if (h > 23 || mi > 59) return null
        return h * 60 + mi
    }
    fun countdownAr(targetMin: Int, arabic: Boolean): String {
        var diff = targetMin - nowMinutes(); if (diff < 0) diff += 24 * 60
        if (diff <= 0) return "الآن"
        val h = diff / 60; val m = diff % 60
        val parts = mutableListOf<String>()
        // ١٥ ديسمبر ٢٠٢٦: الكولر الوحيد (DayFragment:402) بيحط الناتج بعد «بعد»،
        // فالمثنى مجرور: «بعد ساعتين» و«بعد دقيقتين»، مش «ساعتان» و«دقيقتان».
        if (h == 1) parts.add("ساعة") else if (h == 2) parts.add("ساعتين") else if (h > 2) parts.add(digits("$h", arabic) + " ساعات")
        if (m == 1) parts.add("دقيقة") else if (m == 2) parts.add("دقيقتين") else if (m > 2) parts.add(digits("$m", arabic) + " دقيقة")
        return parts.joinToString(" و")
    }
    fun countdownText(targetMin: Int, arabic: Boolean): String {
        var diff = targetMin - nowMinutes(); if (diff < 0) diff += 24 * 60
        val h = diff / 60; val m = diff % 60
        return digits("${h}:${String.format(java.util.Locale.ROOT, "%02d", m)}", arabic)
    }
}
