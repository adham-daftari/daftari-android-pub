package com.daftari.app.build.blk4

import com.daftari.app.ui.design.Kb
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.quran.QuranDb
import java.time.LocalDate

/**
 * الشاشات الأربع اللي كانت قشرة، بقت حيّة:
 * ٩٣ فهرس السور، ٩٠ قارئ السورة، ٩٢ الموقع، ٨٦ لوحة الأدوات.
 *
 * قاعدة الأرقام: كل رقم معروض محسوب من `QuranDb` أو `PrayerEngine` أو من إدخال المستخدم.
 * وكل حالة مش متاحة بتتعرض بحالتها، مش برقم بديل.
 */
private fun ar(ctx: Context, v: Int): String = U.digits("$v")

private fun pageOf(starts: List<Pair<Int, Int>>, sura: Int): Int {
    // صفحة أول آية من السورة = آخر صفحة بدايتها ≤ (sura, 1)، مش «أول صفحة بدايتها من السورة»:
    // ٦٤ سورة بتبدأ وسط صفحة، والطريقة القديمة كانت بتطلّع الصفحة اللي بعدها.
    var p = 1
    for (i in starts.indices) {
        val k = starts[i]
        if (k.first < sura || (k.first == sura && k.second <= 1)) p = i + 1 else break
    }
    return p
}

// ─────────────────────────────── ٩٣ · فهرس السور ───────────────────────────────

class B4SuraIndexLive : Fragment() {

    private lateinit var col: LinearLayout
    private lateinit var list: LinearLayout
    private var query = ""

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: Bundle?): View {
        val c = requireContext()
        val total = QuranDb.SURA_AYAH_COUNTS.sum()
        val (sv, c0) = B4.screen(c, "فهرس السور", ar(c, QuranDb.SURA_NAMES.size) + " سورة")
        col = c0
        // العددان في سطرين/خانتين منفصلتين: «١١٤ سورة» و«٦٢٣٦ آية» ما بيتجاوروش في نص واحد.
        col.addView(B4.text(c, ar(c, total) + " آية", 10.5f, B4.muted(c)))

        // الحالة الوحيدة المسموح عرضها هنا: كل شيء في الفهرس محسوب من الملف المضمّن.
        val search = EditText(c).apply {
            hint = "ابحث باسم السورة"
            textSize = 14f
            setSingleLine(true)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { v, _, _ -> Kb.hide(v); true }
            setBackgroundColor(B4.cream(c))
            setPadding(B4.dp(c, 10), B4.dp(c, 8), B4.dp(c, 10), B4.dp(c, 8))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(e: android.text.Editable?) { query = e?.toString().orEmpty(); fill() }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
            })
        }
        col.addView(search, LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) })

        list = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        col.addView(list)

        // نوع السورة (مكية/مدنية) مش موجود في بيانات المصحف المضمّنة، فمفيش شريحة بيه.
        // الرقم مش هيتكتب من بره الداتا.
        col.addView(B4.text(c, "نوع السورة (مكية/مدنية) غير موجود في بيانات المصحف المضمّنة — محتاج مصدر.", 10.5f, B4.muted(c)).apply {
            setPadding(0, B4.dp(c, 10), 0, 0)
        })
        fill()
        return sv
    }

    private fun fill() {
        val c = context ?: return
        list.removeAllViews()
        val starts = try { com.daftari.app.quran.MushafFragment.loadStarts(c) } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
        val q = QuranDb.normalize(query.trim())
        for (s in 1..QuranDb.SURA_NAMES.size) {
            val name = QuranDb.SURA_NAMES[s - 1]
            if (q.isNotEmpty() && !com.daftari.app.library.SearchText.matches(name, query)) continue
            val row = B4.hrow(c).apply {
                background = B4.rounded(c, B4.cream(c), 14)
                setPadding(B4.dp(c, 12), B4.dp(c, 10), B4.dp(c, 12), B4.dp(c, 10))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) }
                isClickable = true
            }
            // كل رقم في TextView لوحده: الرقم والكلمة ما بيتجاوروش في نص واحد،
            // فمفيش ترتيب بيتقلب في سياق RTL.
            row.addView(B4.text(c, ar(c, s), 12f, B4.accentInk(c), bold = true).apply {
                setPadding(0, 0, B4.dp(c, 10), 0)
            })
            val left = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
            left.addView(B4.text(c, name, 14f, B4.ink(c), bold = true))
            val subRow = B4.hrow(c)
            subRow.addView(B4.text(c, ar(c, QuranDb.SURA_AYAH_COUNTS[s - 1]), 10.5f, B4.muted(c)))
            subRow.addView(B4.text(c, "آية", 10.5f, B4.muted(c)).apply { setPadding(B4.dp(c, 4), 0, B4.dp(c, 10), 0) })
            subRow.addView(B4.text(c, "صفحة", 10.5f, B4.muted(c)).apply { setPadding(0, 0, B4.dp(c, 4), 0) })
            subRow.addView(B4.text(c, ar(c, pageOf(starts, s)), 10.5f, B4.muted(c)))
            left.addView(subRow)
            row.addView(left, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.circle(c, "›", 34).apply { contentDescription = null })
            row.setOnClickListener {
                // `search` مش في النطاق هنا (الصفوف بتتبني في fill()، والخانة في
                // الباني)، فبنخفي الكيبورد بنافذة الصف نفسه.
                Kb.hide(row)
                parentFragmentManager.beginTransaction()
                    .replace(com.daftari.app.R.id.container, B4SuraReaderLive.open(s))
                    .addToBackStack("sura$s")
                    .commitAllowingStateLoss()
            }
            list.addView(row)
        }
        if (list.childCount == 0) {
            list.addView(B4.text(c, "مفيش سورة بالاسم ده.", 13f, B4.muted(c)).apply { setPadding(0, B4.dp(c, 12), 0, 0) })
        }
    }
}

// ─────────────────────────────── ٩٠ · قارئ السورة ───────────────────────────────

class B4SuraReaderLive : Fragment() {

    companion object {
        fun open(sura: Int): B4SuraReaderLive = B4SuraReaderLive().apply {
            arguments = Bundle().apply { putInt("sura", sura) }
        }
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: Bundle?): View {
        val c = requireContext()
        val prefs = Prefs(c)
        val sura = (arguments?.getInt("sura", prefs.lastReadSura) ?: prefs.lastReadSura)
            .coerceIn(1, QuranDb.SURA_NAMES.size)
        val starts = try { com.daftari.app.quran.MushafFragment.loadStarts(c) } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
        val (sv, col) = B4.screen(
            c, QuranDb.SURA_NAMES[sura - 1],
            ar(c, QuranDb.SURA_AYAH_COUNTS[sura - 1]) + " آية"
        )
        val pageRow = B4.hrow(c)
        pageRow.addView(B4.text(c, "صفحة", 10.5f, B4.muted(c)).apply { setPadding(0, 0, B4.dp(c, 4), 0) })
        pageRow.addView(B4.text(c, ar(c, pageOf(starts, sura)), 10.5f, B4.muted(c)))
        col.addView(pageRow)

        val ayahs = try { QuranDb.ayahs(c, sura) } catch (e: Throwable) { CrashGuard.log(e); emptyList() }
        if (ayahs.isEmpty()) {
            // حالة صادقة: النص مش في النسخة دي، ومفيش نص بديل مكتوب بالكود.
            val box = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL
                background = B4.rounded(c, B4.cream(c), 14, B4.line(c), 1)
                setPadding(B4.dp(c, 14), B4.dp(c, 18), B4.dp(c, 14), B4.dp(c, 18))
            }
            box.addView(B4.text(c, "نص المصحف غير مضمَّن في هذه النسخة", 16f, B4.ink(c), bold = true))
            box.addView(B4.text(c, "القارئ بيقرأ من قاعدة المصحف على الجهاز. لما الحزمة تكون موجودة، الآيات تظهر هنا بالرسم العثماني.", 11.5f, B4.muted(c)).apply {
                setPadding(0, B4.dp(c, 6), 0, 0)
            })
            col.addView(box)
        } else {
            val page = B4.card(c, col, goldBorder = true)
            // ١ يناير ٢٠٢٧ — **البسملة سطر مستقل، مش جوّه نص الآية ١** (قرار Main).
            // القاعدة بتحفظ النص زي مصدر تنزيل بالحرف (وفيه تست بيثبت ده)، والفصل في العرض:
            // `SurahPosition.stripBasmala` بيشيلها بالكلمة لا بالحرف، فالتين والقدر
            // («بِّسْمِ» بشدّة) بيتشالوا هم كمان. الفاتحة مستثناة (البسملة آية ١)، والتوبة مالهاش.
            if (sura != 1 && sura != 9) {
                page.addView(B4.text(c, com.daftari.app.tasmee.SurahPosition.basmalaFor(sura), 16f, B4.goldInk(c), bold = true).apply {
                    gravity = android.view.Gravity.CENTER
                    setPadding(0, 0, 0, B4.dp(c, 10))
                })
            }
            for ((n, textRaw) in ayahs) {
                val text = com.daftari.app.tasmee.SurahPosition.stripBasmala(sura, textRaw)
                val line = LinearLayout(c).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6))
                }
                line.addView(B4.text(c, ar(c, n), 11f, B4.accentInk(c), bold = true).apply {
                    setPadding(0, 0, B4.dp(c, 8), 0)
                })
                line.addView(B4.text(c, text, 16f, B4.ink(c), amiri = true).apply {
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                })
                page.addView(line)
            }
            // آخر موضع: بيتحفظ من اللي المستخدم فتحه فعلًا، مش رقم مكتوب.
            prefs.lastReadSura = sura
        }

        val audio = B4.card(c, col)
        B4.cardHead(c, audio, "التلاوة", "الصوت بيتحمّل من مشغّل التلاوة", "♪")
        // القائمة الوحيدة للقرّاء هي assets/reciters.json (٢٤ قارئًا) عبر Reciters.all.
        // `QuranDb.RECITERS` كان ٦ قرّاء مكتوبين في الكود — مصدرين للحقيقة في نفس الحاجة.
        for (r0 in com.daftari.app.quran.Reciters.all(c)) {
            val r = B4.hrow(c).apply { setPadding(0, B4.dp(c, 4), 0, B4.dp(c, 4)) }
            r.addView(B4.text(c, r0.name, 12.5f, B4.ink(c)), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.pill(c, "استماع", false, true))
            r.isClickable = true
            r.setOnClickListener {
                try {
                    parentFragmentManager.beginTransaction()
                        .replace(com.daftari.app.R.id.container, com.daftari.app.quran.PlayerFragment())
                        .addToBackStack("player")
                        .commitAllowingStateLoss()
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
            audio.addView(r)
        }
        return sv
    }
}

// ─────────────────────────────── ٩٢ · الموقع ───────────────────────────────

class B4LocationLive : Fragment() {

    private lateinit var col: LinearLayout
    private val perm = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) readLocation() else fill("الصلاحية مرفوضة — هنعرض المواقيت للمدينة المختارة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الموقع", "المواقيت تُحسب على الجهاز من إحداثياتك")
        col = c0
        fill("")
        return sv
    }

    private fun fill(note: String) {
        val c = context ?: return
        col.removeAllViews()
        val prefs = Prefs(c)
        if (note.isNotEmpty()) {
            col.addView(B4.text(c, note, 11f, B4.accentInk(c)).apply { setPadding(0, 0, 0, B4.dp(c, 6)) })
        }

        // ١٥ ديسمبر ٢٠٢٦: الشرط القديم (lat != 0.0 || lon != 0.0) كان دايمًا true لأن افتراضيات
        // القاهرة مش أصفار، فحالة «لم يُحدَّد موقعك» كانت مستحيلة الظهور. الشرط الصح هو الاختيار المؤكد.
        val hasPos = prefs.locationSet
        val card = B4.card(c, col)
        B4.cardHead(c, card, if (hasPos) PrayerEngine.cityLabel(prefs) else "لم يُحدَّد موقعك", if (hasPos) "الإحداثيات محفوظة على الجهاز" else "المواقيت محتاجة موقع أو مدينة", "◉")

        if (!hasPos) {
            card.addView(B4.text(c, "مفيش إحداثيات محفوظة، فمفيش مواقيت تتعرض. مش هنكتب وقت من غير موقع.", 11.5f, B4.muted(c)).apply {
                setPadding(0, B4.dp(c, 8), 0, 0)
            })
        } else {
            val times = try { PrayerEngine.timesFor(prefs, LocalDate.now()) } catch (e: Throwable) { CrashGuard.log(e); emptyMap() }
            if (times.isEmpty()) {
                card.addView(B4.text(c, "تعذّر حساب المواقيت للإحداثيات المحفوظة.", 11.5f, B4.muted(c)))
            } else {
                for (name in PrayerEngine.PRAYERS) {
                    val d = times[name] ?: continue
                    val r = B4.hrow(c).apply { setPadding(0, B4.dp(c, 6), 0, B4.dp(c, 6)) }
                    r.addView(B4.text(c, name, 13f, B4.ink(c), bold = true), LinearLayout.LayoutParams(0, -2, 1f))
                    r.addView(B4.text(c, PrayerEngine.fmt(prefs, name, d), 13f, B4.accentInk(c)))
                    card.addView(r)
                }
                val nxt = PrayerEngine.nextPrayer(prefs)
                if (nxt == null) {
                    card.addView(B4.text(c, "الموعد الجاي غير متاح", 11.5f, B4.muted(c)).apply {
                        setPadding(0, B4.dp(c, 8), 0, 0)
                    })
                } else {
                    // اسم الصلاة والوقت في خانتين منفصلتين.
                    val nr = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, 0) }
                    nr.addView(B4.text(c, "الجاي:", 11.5f, B4.muted(c)).apply { setPadding(0, 0, B4.dp(c, 6), 0) })
                    nr.addView(B4.text(c, nxt.first, 11.5f, B4.ink(c), bold = true).apply { setPadding(0, 0, B4.dp(c, 8), 0) })
                    nr.addView(B4.text(c, PrayerEngine.fmt(prefs, nxt.first, nxt.second), 11.5f, B4.accentInk(c)))
                    card.addView(nr)
                }
            }
        }

        val buttons = B4.hrow(c).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 10) } }
        buttons.addView(B4.button(c, "استخدم موقعي") { askLocation() }, LinearLayout.LayoutParams(0, -2, 1f))
        buttons.addView(B4.button(c, "اختر مدينة", filled = false) {
            try {
                parentFragmentManager.beginTransaction()
                    .replace(com.daftari.app.R.id.container, com.daftari.app.prayer.LocationScreen())
                    .addToBackStack("loc")
                    .commitAllowingStateLoss()
            } catch (e: Throwable) { CrashGuard.log(e) }
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 8) })
        col.addView(buttons)
    }

    private fun askLocation() {
        val c = context ?: return
        val granted = ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (granted) readLocation() else perm.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    @Suppress("MissingPermission")
    private fun readLocation() {
        val c = context ?: return
        try {
            val lm = c.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
            val loc = lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
            if (loc == null) { fill("مفيش قراءة موقع متاحة دلوقتي — جرّب في مكان مفتوح"); return }
            val prefs = Prefs(c)
            prefs.lat = loc.latitude
            prefs.lon = loc.longitude
            // ١٩ ديسمبر ٢٠٢٦ — الاسم القديم مع إحداثيات جديدة بيوهم المستخدم إنه عارف مكانه.
            // أي مسار بيغيّر الإحداثيات من غير اسم بيمسح الاسم ويقول «موقع مخصص».
            prefs.cityName = "موقع مخصص"
            // ١٥ ديسمبر ٢٠٢٦: المنطقة الزمنية تتحرك مع الإحداثيات، وإلا مواقيت مكان تتعرض بساعة مكان تاني.
            prefs.cityTz = ""
            prefs.locationSet = true
            fill("تم حفظ موقعك على الجهاز")
        } catch (e: Throwable) {
            CrashGuard.log(e)
            fill("تعذّرت قراءة الموقع")
        }
    }
}

// ─────────────────────────────── ٨٦ · لوحة الأدوات ───────────────────────────────

class B4ToolsHubLive : Fragment() {

    private data class Tile(val title: String, val sub: String, val open: () -> Fragment?)

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: Bundle?): View {
        val c = requireContext()
        val (sv, col) = B4.screen(c, "لوحة الأدوات", "كل بلاطة تفتح شاشتها")
        val tiles = listOf(
            // ٣١ ديسمبر ٢٠٢٦ — الشاشة الموحّدة (قرار الوالد): نسخة واحدة للحاسبة.
            Tile("حاسبة الزكاة", "النصاب والحول", { com.daftari.app.ui.misc.ZakatFragment() }),
            Tile("الحاسبة", "حسابات فقهية", { B4CalcLive() }),
            // بوصلة B4QiblaLive بتحسب من إحداثيات مكتوبة (افتراضيًا القاهرة) ومش بتقرا موقع
            // الجهاز — فاتحوّلت البلاطة لشاشة القبلة اللي بتاخد موقع الجهاز (٢٠٢٦-١٢-١٤).
            Tile("القبلة", "اتجاه القبلة", { com.daftari.app.tools.QiblaScreen() }),
            Tile("المواريث", "تقسيم الفروض", { B4InheritLive() }),
            Tile("الأسرة", "الأنساب والمواريث", { B4FamilyLive() }),
            Tile("المؤقتات", "عدّادات وقت", { B4TimersLive() }),
            Tile("التقويم الهجري", "التاريخ الهجري", { B4HijriLive() }),
            Tile("السبحة", "عدّاد التسبيح", { B4SabhaLive() }),
            Tile("فهرس السور", ar(c, QuranDb.SURA_NAMES.size) + " سورة", { B4SuraIndexLive() }),
            Tile("قارئ السورة", "نص من قاعدة المصحف", { B4SuraReaderLive() }),
            Tile("الموقع", "المواقيت من إحداثياتك", { B4LocationLive() })
        )
        for (t in tiles) {
            val row = B4.hrow(c).apply {
                background = B4.rounded(c, B4.cream(c), 14)
                setPadding(B4.dp(c, 12), B4.dp(c, 12), B4.dp(c, 12), B4.dp(c, 12))
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 6) }
                isClickable = true
            }
            val colT = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
            colT.addView(B4.text(c, t.title, 14f, B4.ink(c), bold = true))
            colT.addView(B4.text(c, t.sub, 10.5f, B4.muted(c)))
            row.addView(colT, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(B4.circle(c, "›", 32).apply { contentDescription = null })
            row.setOnClickListener {
                val f = t.open()
                if (f == null) return@setOnClickListener
                try {
                    parentFragmentManager.beginTransaction()
                        .replace(com.daftari.app.R.id.container, f)
                        .addToBackStack(t.title)
                        .commitAllowingStateLoss()
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
            col.addView(row)
        }
        return sv
    }
}
