package com.daftari.app.build.pray

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import org.json.JSONObject

/**
 * محرّك المحتوى المدقَّق — الأساس المشترك لبنود المحتوى الديني.
 *
 * **الفكرة:** الكود ما بيعرفش نصًا دينيًا واحدًا. بيعرف **شكل** المدخل و**حارس** الاعتماد.
 * النصوص بتنزل في `app/src/main/assets/library2/<asset>.json` من المسار الديني المتخصص،
 * والشاشات بتشتغل من غير سطر كود جديد.
 *
 * **شكل المدخل (كل الحقول إلزامية إلا اللي بين قوسين):**
 * ```json
 * { "items": [
 *   { "id": "wudu-01",
 *     "title": "باب الوضوء",
 *     "body": "النص كما ورد",
 *     "source": "صحيح البخاري — كتاب الوضوء، باب …",
 *     "grade": "صحيح",
 *     "tags": ["الطهارة"],
 *     "verified": true } ] }
 * ```
 *
 * **حارس الاعتماد (ITM-0245):** أي مدخل `verified != true` أو `source` فاضي **ما بيظهرش**.
 * الشاشات بتستخدم [Content.visible] بس، فمافيش طريق تعرض بيه مادة غير معتمدة.
 */
data class ContentEntry(
    val id: String,
    val title: String,
    val body: String,
    val source: String,
    val grade: String,
    val tags: List<String>,
    val verified: Boolean,
    // ١ يناير ٢٠٢٧ — `kind` اختياري: «حديث» · «أثر» · «آية». الافتراضي فاضي = مفيش بادج،
    // فكل المحتوى القديم ما اتغيّرش. طلب صاحب المحتوى: أثر ابن مسعود/عمر يتكتب عليه
    // «أثر» مش «حديث».
    val kind: String = ""
)

object Content {

    private val cache = HashMap<String, List<ContentEntry>>()

    /** يقرا ملف المحتوى. ملف غير موجود = قائمة فاضية (مش خطأ). */
    fun load(ctx: Context, asset: String): List<ContentEntry> {
        cache[asset]?.let { return it }
        val out = ArrayList<ContentEntry>()
        try {
            val js = JSONObject(ctx.assets.open("library2/" + asset + ".json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val arr = js.optJSONArray("items") ?: js.optJSONArray("entries")
            if (arr != null) for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val tags = ArrayList<String>()
                val t = o.optJSONArray("tags")
                if (t != null) for (k in 0 until t.length()) tags.add(t.optString(k))
                out.add(ContentEntry(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    body = o.optString("body"),
                    source = o.optString("source"),
                    grade = o.optString("grade"),
                    kind = o.optString("kind").trim(),
                    tags = tags,
                    verified = o.optBoolean("verified", false)
                ))
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        cache[asset] = out
        return out
    }

    /** **الحارس:** المعتمد فقط، وبمصدر غير فاضي. */
    fun visible(ctx: Context, asset: String): List<ContentEntry> =
        load(ctx, asset).filter { it.verified && it.source.isNotBlank() && it.body.isNotBlank() }

    fun ofTag(ctx: Context, asset: String, tag: String): List<ContentEntry> =
        visible(ctx, asset).filter { e -> e.tags.any { it == tag } }

    data class Audit(val total: Int, val visible: Int, val hiddenNoSource: Int, val hiddenUnverified: Int)

    fun audit(ctx: Context, asset: String): Audit {
        val all = load(ctx, asset)
        return Audit(
            all.size,
            all.count { it.verified && it.source.isNotBlank() && it.body.isNotBlank() },
            all.count { it.source.isBlank() },
            all.count { !it.verified }
        )
    }

    /**
     * كارت مدخل معتمد — الشكل الوحيد لعرض نص ديني في الباب ده.
     * المصدر بيتعرض مع النص دايمًا، والدرجة لو موجودة.
     */
    fun card(ctx: Context, col: LinearLayout, e: ContentEntry) {
        val c = B2.card(ctx, 12, 10, 13)
        col.addView(c)
        // الدايرة بتظهر **بس** على نص عنده مصدر أو درجة فعلًا (قرار المالك، ١٠ ديسمبر).
        // «مصدر: غير معروف» أسوأ من مفيش مصدر، فالنص بلا مصدر ما بيتحطلوش دايرة.
        val hasSrc = SourceSheetScreen.hasSource(e.source, e.grade)
        if (e.title.isNotBlank() || hasSrc) {
            val head = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = View.LAYOUT_DIRECTION_RTL
                gravity = Gravity.CENTER_VERTICAL
            }
            if (e.title.isNotBlank()) {
                head.addView(B2.t(ctx, e.title, 14f, B2.INK, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
            } else {
                head.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
            }
            if (hasSrc) {
                val dot = SourceSheetScreen.dot(ctx, e) { openSource(ctx, e) }
                head.addView(dot, LinearLayout.LayoutParams(B2.dp(ctx, 22), B2.dp(ctx, 22)).apply {
                    marginStart = B2.dp(ctx, 6)
                })
            }
            if (e.kind.isNotBlank()) {
                head.addView(B2.t(ctx, e.kind, 10f, B2.MUTED).apply {
                    setPadding(B2.dp(ctx, 6), 0, B2.dp(ctx, 6), 0)
                })
            }
            c.addView(head)
        }
        c.addView(B2.t(ctx, e.body, 16f, B2.INK).apply {
            typeface = B2.meem(ctx)
            setLineSpacing(0f, 1.65f)
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })
        c.addView(B2.t(ctx, "المصدر: " + e.source + (if (e.grade.isBlank()) "" else " · " + e.grade), 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })
    }

    /** يفتح ورقة مصدر النص من أي شاشة بتعرض كارت مدخل. */
    private fun openSource(ctx: Context, e: ContentEntry) {
        val act = ctx as? androidx.fragment.app.FragmentActivity ?: return
        try {
            act.supportFragmentManager.beginTransaction()
                .replace(com.daftari.app.R.id.container, SourceSheetScreen.of(e))
                .addToBackStack("source")
                .commitAllowingStateLoss()
        } catch (t: Throwable) { CrashGuard.log(t) }
    }

    /**
     * الحالة الفاضية الموحّدة: بتقول إن المحتوى محتاج مصدر، وبتقول إيه اللي ناقص بالظبط.
     * [asset] اسم حزمة المحتوى اللي الشاشة بتستناها — **مفتاح داخلي، مش بيتعرض للمستخدم**؛
     * بيتسجل في Log.d بس (tag: DaftariContent)، عشان اللي بينزّل المحتوى يعرف مكانه.
     */
    fun empty(ctx: Context, col: LinearLayout, what: String, asset: String) {
        // اسم الملف للسجل بس — المستخدم ميعرفش يعني إيه women-minorities، والعنوان العربي فوقه كفاية.
        android.util.Log.d("DaftariContent", "empty: asset=" + asset + " what=" + what)
        val c = B2.card(ctx, 12, 12, 14)
        col.addView(c)
        // ٢٣ ديسمبر ٢٠٢٦ — **رسالة واحدة للفراغ، بالكلمات اللي طلبها صاحب التطبيق.**
        // «المحتوى محتاج مصدر» كانت بتتكلم بلغة داخلية، واللي بيشوفها مستخدم فاتح شاشة
        // فاضية مش عارف يعني إيه «مصدر». النص اللي بيتعرض بقى «غير متاح في هذه النسخة»،
        // والسبب التفصيلي فضل في السطر اللي تحته مش اتشال.
        c.addView(B2.t(ctx, "غير متاح في هذه النسخة", 14f, B2.GOLD_INK, bold = true))
        c.addView(B2.t(ctx, what + " مش منشور، لأن مفيش نص مدقَّق بمصدره.", 11.5f, B2.INK).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })
        c.addView(B2.t(ctx, "المحتوى المعتمد بينزل هنا ويشتغل لوحده، من غير تحديث للتطبيق.", 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })
        c.addView(B2.t(ctx, "المحتوى لم يُوثَّق بعد", 11f, B2.GOLD_INK, bold = true).apply { setPadding(0, B2.dp(ctx, 4), 0, 0) })

        // ---- فعل حقيقي بعد الرسالة، مش زينة ----
        // الشكوى كانت إن الكارت بيقول «محتاج مصدر» وبيسيب المستخدم واقف. الزرارين بيفتحوا
        // شاشتين موجودتين فعلًا ومسجّلتين في `Routes.open`. ولو مسار واحد منهم غير مسجّل،
        // الزرار ما بيتضافش خالص: زرار ميت أسوأ من مفيش زرار.
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, B2.dp(ctx, 8), 0, 0)
        }
        addAction(ctx, row, "إيه اللي مشحون؟", "TextsScreen", primary = false)
        addAction(ctx, row, "بلّغ عن مصدر", "CorrectionsScreen", primary = true)
        if (row.childCount > 0) c.addView(row)
    }

    /** الزرار بيتضاف بس لو مساره موجود فعلًا. */
    private fun addAction(ctx: Context, row: LinearLayout, label: String, route: String, primary: Boolean) {
        if (!routeOpenable(route)) return
        val b = B2.button(ctx, label, primary) { openRoute(ctx, route) }
        row.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            if (row.childCount > 0) marginStart = B2.dp(ctx, 8)
        })
    }

    private fun routeOpenable(route: String): Boolean = try {
        com.daftari.app.ui.doors.Routes.open(route) != null
    } catch (e: Throwable) { CrashGuard.log(e); false }

    /**
     * يفتح مسار من `Context` مش من `Fragment`، لأن حالة الفراغ بتترسم من دالة على الـContext.
     * بيرجع false لو مفيش Activity أو المسار غير موجود.
     */
    private fun openRoute(ctx: Context, route: String): Boolean {
        val act = ctx as? androidx.fragment.app.FragmentActivity ?: return false
        val f = try { com.daftari.app.ui.doors.Routes.open(route) } catch (e: Throwable) { CrashGuard.log(e); null } ?: return false
        return try {
            act.supportFragmentManager.beginTransaction()
                .replace(com.daftari.app.R.id.container, f)
                .addToBackStack("content-empty")
                .commitAllowingStateLoss()
            true
        } catch (e: Throwable) { CrashGuard.log(e); false }
    }

    /** عدّاد صغير: «٣ معتمد من ١٢» — بيتعرض فوق أي قائمة محتوى. */
    fun countRow(ctx: Context, col: LinearLayout, a: Audit, label: String) {
        val c = B2.card(ctx, 12, 10, 13)
        col.addView(c)
        c.addView(B2.statRow(ctx, label + " — معتمد وظاهر", PK.n(ctx, a.visible), big = true))
        if (a.total > a.visible) {
            c.addView(B2.statRow(ctx, "محجوب (بلا مصدر أو غير معتمد)", PK.n(ctx, a.total - a.visible)))
        }
        c.addView(B2.t(ctx, "الأرقام من الملف المحمّل على الجهاز، مش من قائمة مكتوبة.", 10f, B2.MUTED))
    }
}
