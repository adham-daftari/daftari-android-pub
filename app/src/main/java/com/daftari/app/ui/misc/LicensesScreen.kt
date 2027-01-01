package com.daftari.app.ui.misc

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.library.AdhkarCounts
import com.daftari.app.tools.T
import com.daftari.app.ui.design.Tokens

/** «التراخيص» — صف مستقل في المزيد: نفس نص المصادر والتراخيص في شاشة كاملة. */
class LicensesScreen : Fragment() {
    override fun onCreateView(i: android.view.LayoutInflater, c: ViewGroup?, s: Bundle?): View =
        content(requireContext())

    companion object {
    /** الشاشة والرندر بيتحاكوا من نفس الدالة — مش صورة من الشاشة. */
    /** أي رابط في النص — بيتعرض لوحده في سطر مش بيتكسر (قرار ٢٠٢٦-١٢-١٣ ٠٢:٠٦). */
    private val URL_RE by lazy { Regex("""[A-Za-z][A-Za-z0-9+.-]*://\S+""") }

    /**
     * «إيه اللي اتغيّر» لكل مصدر — نفس نص عمود التغييرات في `assets/SOURCES.md`.
     * خريطة ثابتة في الكود، لا قارئ Markdown ولا اعتماد جديد.
     * مصدر مش موجود هنا = مفيش سطر تغييرات، ومش معناها «كما هو» بالضرورة.
     */
    private val CHANGES = mapOf(
        "quran_tanzil" to "النص كما هو، عدا فصل البسملة عن أول آية لأن ملف تنزيل يدمجها. التطبيع للبحث يُحسب في الذاكرة ولا يُخزَّن ولا يُعرض.",
        "globalquran_tajweed" to "العلامات مطبَّقة على نص تنزيل؛ النص نفسه كما هو.",
        "library_tafsir_muyassar" to "كما هو — مطابقة آية بآية، 6236 من 6236.",
        "library_tafsir_mukhtasar" to "كما هو — مطابقة آية بآية، 6236 من 6236.",
        "library_tafsir_ibnkathir" to "اقتطاع المتن فقط، وحذف حواشي المحقق وتخريجه.",
        "hadith_api" to "المتون كما هي. الأحكام تظهر منسوبة لكل عالم باسمه.",
        "islamhouse_2522" to "نقل باللفظ مع حذف الإسناد وبعض التعليمات، وتشكيل مضبوط على المصدر.",
        "islamhouse_117065" to "نقل باللفظ مع حذف الإسناد وبعض التعليمات.",
        "islamhouse_339731" to "نقل باللفظ مع حذف الإسناد وبعض التعليمات.",
        "hadeethenc_tashkeel" to "كما هو.",
        "library_wikisource" to "إزالة وسوم التنسيق، وحذف الحواشي وترقيم الصفحات، وإعادة التقسيم إلى أبواب وفقرات.",
        "library_bukhari_wikisource" to "إزالة وسوم التنسيق، وحذف الحواشي وترقيم الصفحات، وإعادة التقسيم.",
        "library_muslim_wikisource" to "إزالة وسوم التنسيق، وحذف الحواشي وترقيم الصفحات، وإعادة التقسيم.",
        "library_qisas_wikisource" to "إزالة وسوم التنسيق، وحذف الحواشي وترقيم الصفحات، وإعادة التقسيم.",
        "library_arbaeen_nawawiya" to "إزالة وسوم التنسيق وإعادة التقسيم.",
        "library_tuhfat_al_atfal" to "إزالة وسوم التنسيق وإعادة التقسيم.",
        "library_adab_mufrad" to "إعادة التقسيم إلى 635 بابًا، ومتون مرقّمة بأسانيدها.",
        "library_openiti" to "لم يُتحقَّق من التغييرات على هذه النسخة بعد — يُراجع قبل الاعتماد.",
        "people_openiti" to "لم يُتحقَّق من التغييرات على هذه النسخة بعد — يُراجع قبل الاعتماد.",
        "mp3quran" to "كما هي.",
        "adhan_audio_andrewler" to "كما هو.",
        "adhan_lib" to "كما هي.",
        "openstreetmap" to "كما هي.",
        "podcast_rss" to "لا شيء — الصوت يبقى عند الناشر."
    )



    /** سطر رابط: TextView سطر واحد جوه HorizontalScrollView — بيتقرا وبيتنسخ وبيتسكرول، ومش بيتكسر. */
    private fun urlRow(ctx: android.content.Context, url: String, d: Float): View {
        val tv = TextView(ctx).apply {
            text = url
            maxLines = 1
            isSingleLine = true
            setTextIsSelectable(true)
            // الرابط معلومة مرجعية: حجمه ثابت بالـdp ومش بيكبر مع مقياس الخط، عشان ما يتكسرش على ١٦٠٪.
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 12f * ctx.resources.displayMetrics.density)
            setTextColor(Tokens.muted)
            gravity = Gravity.RIGHT
        }
        return android.widget.HorizontalScrollView(ctx).apply {
            // مساحة سفلية: من غير clipToPadding=false الحشو بيتقص مع الـclip وآخر سطر بيغرق تحت شريط التابات.
            clipToPadding = false
            setPadding(paddingLeft, paddingTop, paddingRight, (26 * resources.displayMetrics.density + 0.5f).toInt())
            isHorizontalScrollBarEnabled = false
            setPadding(0, (4 * d).toInt(), 0, 0)
            addView(tv)
        }
    }

    /** نص فيه روابط: النص العادي زي ما هو، وكل رابط في سطر مستقل ما بيتكسرش. */
    private fun addTextWithUrls(col: LinearLayout, text: String, size: Float, color: Int, d: Float,
                                emphasize: String? = null) {
        fun plainView(body: String, bold: Boolean = false) {
            if (body.isBlank()) return
            col.addView(TextView(col.context).apply {
                this.text = body
                textSize = size
                setTextColor(color)
                gravity = Gravity.RIGHT
                setLineSpacing(5 * d, 1f)
                if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
                if (bold) setPadding(0, (6 * d).toInt(), 0, (2 * d).toInt())
            })
        }
        text.split("\n").forEach { line ->
            if (line.isBlank()) return@forEach
            // الجملة اللي بتغيّر سلوك القارئ تبان لوحدها وبولد — من غير تغيير كلمة (قرار ٢٠٢٦-١٢-١٣ ٠٢:١١)
            if (emphasize != null && line.contains(emphasize)) {
                plainView(line.substringBefore(emphasize).trim())
                plainView(emphasize, bold = true)
                plainView(line.substringAfter(emphasize).trim())
                return@forEach
            }
            val urls = URL_RE.findAll(line).map { it.value }.toList()
            val plain = URL_RE.replace(line, " ").replace(Regex("\\s+"), " ").trim()
            plainView(plain)
            urls.forEach { col.addView(urlRow(col.context, it, d)) }
        }
    }

    /** أول جملة من نص طويل — بتقطع على حدّ جملة أو حدّ كلمة، مش في نص كلمة. */
    private fun firstSentence(s: String, limit: Int): String {
        if (s.length <= limit) return s
        val cut = s.take(limit)
        val stop = cut.indexOfFirst { it == '.' || it == '؛' || it == '\n' }
        if (stop > 40) return cut.substring(0, stop + 1).trim()
        val sp = cut.lastIndexOf(' ')
        return (if (sp > 40) cut.substring(0, sp) else cut).trim()
    }

    fun content(ctx: android.content.Context): View {
        Tokens.load(ctx)
        val d = ctx.resources.displayMetrics.density
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            // ٩٦dp سفلي: نفس باقي الشاشات، عشان ذيل الرخصة ما يقعش تحت شريط التنقّل.
            setPadding((20 * d).toInt(), (28 * d).toInt(), (20 * d).toInt(), (96 * d).toInt())
        }
        col.addView(TextView(ctx).apply {
            text = "المصادر والتراخيص"
            textSize = 24f
            setTextColor(Tokens.ink)
            gravity = Gravity.RIGHT
        })
        // العدد محسوب من السجل (تصميم المصادر v2): «٢٥ مصدرًا · ١٧ نقصًا معلومًا».
        col.addView(TextView(ctx).apply {
            text = com.daftari.app.library.Credits.countLine(ctx)
            textSize = 13f
            setTextColor(Tokens.muted)
            gravity = Gravity.RIGHT
            setPadding(0, (6 * d).toInt(), 0, (14 * d).toInt())
        })
        // كارت الإفصاح — من السجل نفسه (مدخل الأذكار)، وفوق القايمة مش تحتها.
        val disclosure = com.daftari.app.library.Credits.disclosure(ctx)
        if (disclosure.isNotBlank()) col.addView(LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = (14 * d)
                setColor(ctx.resources.getColor(com.daftari.app.R.color.license_disclosure_card, null))
                setStroke((1 * d).toInt().coerceAtLeast(1), ctx.resources.getColor(com.daftari.app.R.color.gold, null))
            }
            addView(TextView(ctx).apply {
                text = disclosure
                textSize = 12.5f
                setTextColor(Tokens.ink)
                gravity = Gravity.RIGHT
                setLineSpacing((4 * d), 1f)
            })
        })
        // نصوص التراخيص الجاهزة (رخصة الخطوط وغيرها) تُقرأ من assets/licenses/*.txt كما هي.
        val extra = try {
            (ctx.assets.list("licenses") ?: emptyArray()).filter { it.endsWith(".txt") }.sorted()
        } catch (e: Throwable) { emptyList<String>() }
        // ملفات `assets/licenses/` بتفضل مشحونة (شرط OFL: stand-alone text file)،
        // لكن العرض بيجي من السجل اللي بيحمل نفس النص بالبصمة وبيعرضه بالاسم العربي
        // — عرضها هنا كمان كان بيعمل سطر بلا اسم عربي فوق قايمة عربية (قرار 2026-12-13 01:29).
        // سجل الحقوق المشحون (credits-final-v3): المؤكد أولًا، ثم «المصدر قيد التثبيت» منفصل.
        // اللينك بيتعرض بس لما يكون موجود فعلًا، والإشعار بس لما يكون مليان.
        fun heading(title: String) {
            col.addView(TextView(ctx).apply {
                text = title
                textSize = 11f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ctx.resources.getColor(com.daftari.app.R.color.accent_ink, null))
                gravity = Gravity.RIGHT
                setPadding(0, (16 * d).toInt(), 0, (4 * d).toInt())
            })
        }
        fun source(s: com.daftari.app.library.CreditSource) {
            col.addView(TextView(ctx).apply {
                text = s.name
                textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(Tokens.ink)
                gravity = Gravity.RIGHT
                setPadding(0, (10 * d).toInt(), 0, (2 * d).toInt())
            })
            // وصف طويل (زي hadith-api) بيمدّ ١٠ سطور على ١٦٠٪: أول جملة في الصف، والباقي
            // جوّه السطر المطوي — مفيش قص ومفيش «…» (قرار ٢٠٢٦-١٢-١٣ ٠٢:٠٧).
            val whatShort = firstSentence(s.what, 120)
            val whatRest = s.what.removePrefix(whatShort).trim()
            if (whatShort.isNotBlank()) col.addView(TextView(ctx).apply {
                text = whatShort
                textSize = 12.5f
                setTextColor(Tokens.ink)
                gravity = Gravity.RIGHT
                setLineSpacing((4 * d), 1f)
            })
            // سطر الحقوق فوق الرخصة (شرط ٢ في OFL) و«نسخة معدَّلة من» سطر لوحده.
            // ١ يناير ٢٠٢٧ — **قيد الرخصة ظاهر** (قرار Main). المستخدم لازم يعرف إيه اللي
            // مقيد في التطبيق من غير ما يفتح ١٠٩ مصادر، عشان لو شاركه يعرف إيه اللي يتراجع.
            val licenceFlag = when {
                s.unknownLicence -> "الرخصة غير معروفة — للاستخدام الشخصي، وتُراجع قبل أي توزيع"
                s.noModification -> "الرخصة تمنع التعديل — النص معروض كما هو"
                s.restricted -> "الرخصة مقيدة (غير تجاري أو للاستخدام الشخصي)"
                else -> ""
            }
            if (licenceFlag.isNotBlank()) col.addView(TextView(ctx).apply {
                text = licenceFlag
                textSize = 11f
                setTextColor(Tokens.INK2)
                gravity = Gravity.RIGHT
                setPadding(0, (4 * d).toInt(), 0, 0)
            })
            if (s.copyrightLine.isNotBlank()) col.addView(TextView(ctx).apply {
                text = s.copyrightLine
                textSize = 11.5f
                setTextColor(Tokens.muted)
                gravity = Gravity.RIGHT
                setPadding(0, (6 * d).toInt(), 0, 0)
            })
            if (s.modifiedVersion.isNotBlank()) col.addView(TextView(ctx).apply {
                text = s.modifiedVersion
                textSize = 11.5f
                setTextColor(Tokens.muted)
                gravity = Gravity.RIGHT
                setPadding(0, (2 * d).toInt(), 0, 0)
            })
            // الرخصة والإشعار والرابط في سطر واحد مطوي — سطرين لكل مصدر كان بيعمل قايمة مكرّرة.
            // الرابط الخام مش سطر لوحده في القايمة (قرار ٢٠٢٦-١٢-١٣ ١٠:٤٧): بيتحط جوه السطر
            // المطوي مع نص الرخصة، فالصفحة تفضل هادية والعين تقع على اسم المصدر.
            val urlLine = if (s.hasLink && s.linkUrl.isNotBlank()) s.linkUrl else ""
            if (s.licenceText.isNotBlank() || s.licenceFull.isNotBlank() ||
                s.notice.isNotBlank() || urlLine.isNotBlank()) {
                val parts = ArrayList<String>()
                if (whatRest.isNotBlank()) parts.add(whatRest)
                if (s.licenceText.isNotBlank()) parts.add(s.licenceText)
                if (s.licenceFull.isNotBlank()) parts.add(s.licenceFull)
                if (s.notice.isNotBlank()) parts.add(s.notice)
                if (urlLine.isNotBlank()) parts.add(urlLine)
                col.addView(LicenceRow.make(ctx, "", parts.joinToString("\n\n"), d, CHANGES[s.id]))
            }
            // `user_note_ar` مش بيتعرض (قرار 00:46): مكتوب بصيغة التزام على اللي هيعيد
            // استخدام المادة، والقارئ مش ناشر — الصفحة كانت بتتقرا إخلاء مسؤولية.
            // الالتزام نفسه بيتنفَّذ بالسطر اللي في `notice`، وهو معروض تحت.
        }
        val plain = com.daftari.app.library.Credits.plain(ctx)
        val conditional = com.daftari.app.library.Credits.conditional(ctx)
        val pending = com.daftari.app.library.Credits.pending(ctx)
        if (plain.isNotEmpty()) {
            heading(com.daftari.app.library.Credits.CONFIRMED_TITLE)
            for (s in plain) source(s)
        }
        if (conditional.isNotEmpty()) {
            // «مؤكد بشرط» مجموعة لوحدها — الشرط جوه السطر المفتوح.
            heading("مصادر بشرط")
            for (s in conditional) source(s)
        }
        if (pending.isNotEmpty()) {
            // قسم منفصل تمامًا: المصادر دي مصدرها لسه مش مثبَت، وما بيتعرضش ليها لينك.
            heading(com.daftari.app.library.Credits.PENDING_TITLE)
            for (s in pending) source(s)
        }
        // نسبة التلاوات (mp3quran) بقت من `credits.json` — مصدر حقيقة واحد.
        // أي سطر فيه اسم مصدر أو رابط أو التزام حقوق بيتولّد من السجل، مش من الكود.
        // سطر المجانية — كارت أخضر، ده شرط رخصة OpenITI (NC).
        col.addView(TextView(ctx).apply {
            text = com.daftari.app.library.Credits.FREE_LINE
            textSize = 13f
            setTextColor(Tokens.ink)
            gravity = Gravity.RIGHT
            setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = (14 * d)
                setColor(ctx.resources.getColor(com.daftari.app.R.color.license_free_card, null))
                setStroke((1 * d).toInt().coerceAtLeast(1), ctx.resources.getColor(com.daftari.app.R.color.license_free_card_stroke, null))
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = (16 * d).toInt(); bottomMargin = (6 * d).toInt()
            }
        })
        // الخطوط المشحونة ورخصها — كل خط برخصته، والنص مقروء من ملفه كما هو.
        // KFGQPC Hafs **مش** OFL: رخصة خاصة من مجمع الملك فهد، التعديل فيها ممنوع،
        // والشرط إن الرخصة ترفق مع الخط — فبتتعرض لوحدها من `assets/docs/`،
        // وملفها مشحون جوه الحزمة (`unzip -l` بيوريه).
        heading("الخطوط")
        val fonts = listOf(
            Triple("Cairo", "SIL Open Font License 1.1 — التعديل والتوزيع مسموح بشرط إبقاء الرخصة وعدم استخدام الأسماء المحفوظة.", "licenses/Cairo-OFL.txt"),
            Triple("Amiri", "SIL Open Font License 1.1 — التعديل والتوزيع مسموح بشرط إبقاء الرخصة وعدم استخدام الأسماء المحفوظة.", "licenses/Amiri-OFL-1.002.txt"),
            Triple("Daftari Naskh — نسخة معدّلة من Amiri", "SIL Open Font License 1.1 — نسخة معدّلة من Amiri (حقوق The Amiri Project Authors)، والاسم اتغيّر حسب شرط OFL للنسخ المعدّلة.", "licenses/Amiri-OFL-1.002.txt"),
            Triple("KFGQPC Hafs v3.0", "رخصة خاصة من مجمع الملك فهد لطباعة المصحف الشريف: الاستخدام والنسخ والتوزيع مسموح، والتعديل ممنوع، والرخصة ترفق مع الخط. ليست OFL.", "docs/KFGQPC_Hafs_LICENSE.txt")
        )
        for ((fontName, fontLicence, fontFile) in fonts) {
            val body = try {
                ctx.assets.open(fontFile).bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
            } catch (e: Throwable) { "" }
            col.addView(TextView(ctx).apply {
                text = fontName
                textSize = 12.5f
                setTextColor(Tokens.ink)
                gravity = Gravity.RIGHT
                setPadding(0, (10 * d).toInt(), 0, (2 * d).toInt())
            })
            col.addView(LicenceRow.make(ctx, fontLicence, body, d))
        }
        // النواقص المعلومة: قايمة مرقّمة، العدد محسوب من الملف.
        val gaps = com.daftari.app.library.Credits.gaps(ctx)
        if (gaps.isNotEmpty()) {
            heading("نواقص معلومة")
            gaps.forEachIndexed { i, g ->
                val title = g.first
                val body = g.second
                col.addView(TextView(ctx).apply {
                    text = AdhkarCounts.digits(i + 1) + ". " +
                        (if (title.isNotBlank()) title + ": " + body else body)
                    textSize = 12f
                    setTextColor(Tokens.ink)
                    gravity = Gravity.RIGHT
                    setLineSpacing((4 * d), 1f)
                    setPadding(0, (6 * d).toInt(), 0, (6 * d).toInt())
                })
            }
        }
        addTextWithUrls(col, AboutInfo.text(), 13f, Tokens.ink, d,
            "السنن والموطأ فيها الصحيح والضعيف، فانظر الدرجة المكتوبة تحت كل حديث.")
        return ScrollView(ctx).apply { addView(col) }
    }
    }
}
