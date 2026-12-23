package com.daftari.app.build.pray

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import org.json.JSONObject

/**
 * ITM-0375 — مخطط بيانات موحّد لكل مادة.
 *
 * المخطط: `id` · `text` · `source` (كتاب/باب/رقم/طبعة) · `grade` (درجة الصحة) · `explanation`
 * · `tags` · `related` (الصلة بمادة أخرى) · `verified` (true/false).
 *
 * **القاعدة الحاكمة:** أي مادة `verified = false` **ما بتظهرش للمستخدم**. التنفيذ هنا في مكان
 * واحد ([Materials.visible])، فمافيش شاشة تقدر تعرض مادة غير معتمدة بالغلط لو استخدمت الدالة دي.
 *
 * **المصدر الأول للمواد:** حزمة الأذكار (`library2/adhkar.json`) — كل مدخل فيها بيتحوّل لمادة
 * بمصدره وسنده. التدقيق ([Materials.audit]) بيشتغل على البيانات الحقيقية وبيقول الأرقام:
 * كام مادة، وكام واحدة مصدرها موجود، وكام واحدة ناقصة. مفيش رقم مكتوب بالإيد.
 *
 * **اللي لسه محتاج شغل:** المخطط لسه **مش مفروض** على المكتبة (كتب الحديث والتفسير) — دي
 * ملفات ومحولات حد تاني. الشاشة بتقول ده صريح.
 */
data class Mat(
    val id: String,
    val text: String,
    val source: String,
    val grade: String,
    val explanation: String,
    val tags: List<String>,
    val related: List<String>,
    val verified: Boolean
)

object Materials {

    /** محوّل حزمة الأذكار إلى المخطط. المصدر والسند بينتقلوا زي ما هما. */
    fun fromAdhkar(ctx: Context): List<Mat> = try {
        val out = ArrayList<Mat>()
        for (g in com.daftari.app.library.Adhkar2.groups(ctx)) {
            for (e in g.entries) {
                val src = buildString {
                    if (e.source.isNotBlank()) append(e.source)
                    if (e.number != null) append(" · رقم ").append(e.number)
                    if (e.sanad.isNotBlank()) append(" · سند: ").append(e.sanad)
                }
                out.add(Mat(
                    id = e.id,
                    text = e.displayText,
                    source = src,
                    grade = if (e.number != null) "مخرَّج برقم" else "",
                    explanation = e.displayNote,
                    tags = listOf(g.titleClean.ifBlank { g.name }),
                    related = emptyList(),
                    // الحزمة مدقّقة ومصدرها مكتوب؛ المعيار هنا: وجود مصدر غير فارغ.
                    verified = src.isNotBlank()
                ))
            }
        }
        out
    } catch (e: Throwable) { CrashGuard.log(e); emptyList() }

    /** مواد من ملف `library2/materials.json` لو موجود (مخطط موحّد لمكتبة موسّعة). */
    fun fromAsset(ctx: Context): List<Mat> = try {
        val js = JSONObject(ctx.assets.open("library2/materials.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val arr = js.optJSONArray("items") ?: org.json.JSONArray()
        val out = ArrayList<Mat>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(Mat(
                id = o.optString("id"),
                text = o.optString("text"),
                source = o.optString("source"),
                grade = o.optString("grade"),
                explanation = o.optString("explanation"),
                tags = listOf(o.optString("tags")),
                related = emptyList(),
                verified = o.optBoolean("verified", false)
            ))
        }
        out
    } catch (e: Throwable) { emptyList() }

    fun all(ctx: Context): List<Mat> = fromAsset(ctx) + fromAdhkar(ctx)

    /** **الحارس الوحيد:** اللي بيظهر للمستخدم. مادة بلا مصدر أو `verified=false` ما بتعديش. */
    fun visible(ctx: Context): List<Mat> = all(ctx).filter { it.verified && it.source.isNotBlank() }

    fun isVisible(ctx: Context, id: String): Boolean = visible(ctx).any { it.id == id }

    data class Audit(val total: Int, val verified: Int, val noSource: Int, val sampleMissing: List<String>)

    fun audit(ctx: Context): Audit {
        val list = all(ctx)
        val ok = list.count { it.verified && it.source.isNotBlank() }
        val bad = list.filter { it.source.isBlank() }
        return Audit(list.size, ok, bad.size, bad.take(5).map { it.id })
    }
}

/** شاشة المخطط والتدقيق. */
class PrayMaterials : Fragment() {
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val sc = B2.screen(ctx, "المخطط الموحّد للمواد", "كل مادة: مصدرها ودرجتها وحالة اعتمادها")
        val col = sc.col

        val card = B2.card(ctx, 12, 12, 14)
        col.addView(card)
        card.addView(B2.t(ctx, "الحقول", 14f, B2.INK, bold = true))
        // ٢٣ ديسمبر ٢٠٢٦ — **مفاتيح الحقول كانت بتتعرض للمستخدم** (`text` · `source` ·
        // `verified` · `true / false`). دي أسماء أعمدة في ملف المحتوى، مش كلام يفهمه قارئ.
        // بقى اللي بيظهر: اسم الحقل بالعربي ووظيفته. المفتاح نفسه مكانه الملف.
        val fields = listOf(
            "معرّف المادة" to "رقم ثابت لكل مادة، بيتغيرش",
            "النص" to "المادة كما وردت في مصدرها",
            "المصدر" to "الكتاب والباب ورقم الصفحة والطبعة",
            "درجة الصحة" to "لو المادة حديث: صحته ومَن حكم بها",
            "الشرح" to "توضيح المادة بكلام مفهوم",
            "الوسوم" to "كلمات بتساعد على البحث",
            "الصلة" to "مادة تانية ليها علاقة",
            "الظهور" to "المادة اللي لسه ما اتراجعتش ما بتظهرش في الشاشات"
        )
        for ((k, v) in fields) card.addView(B2.row(ctx, null, k, v))

        val a = Materials.audit(ctx)
        col.addView(B2.section(ctx, "تدقيق فعلي على البيانات الموجودة"))
        val sCard = B2.card(ctx, 12, 10, 14)
        col.addView(sCard)
        sCard.addView(B2.statRow(ctx, "إجمالي المواد", PK.n(ctx, a.total), big = true))
        sCard.addView(B2.statRow(ctx, "معتمدة وتظهر", PK.n(ctx, a.verified)))
        sCard.addView(B2.statRow(ctx, "بلا مصدر (محجوبة)", PK.n(ctx, a.noSource)))
        if (a.sampleMissing.isNotEmpty()) {
            sCard.addView(B2.t(ctx, "أمثلة محجوبة: " + a.sampleMissing.joinToString(" · "), 10.5f, B2.MUTED).apply {
                setPadding(0, B2.dp(ctx, 4), 0, 0)
            })
        }
        sCard.addView(B2.t(ctx, "الأرقام دي محسوبة من حزمة الأذكار الموجودة على الجهاز (" + PK.n(ctx, a.total) + " مدخل)، مش مكتوبة بالإيد.", 10.5f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 6), 0, 0)
        })

        col.addView(B2.section(ctx, "اللي لسه مش مفروض عليه"))
        val gCard = B2.card(ctx, 12, 12, 14)
        col.addView(gCard)
        gCard.addView(B2.t(ctx, "محتاج شغل في ملفات تانية", 13f, 0xFFC9A227.toInt(), bold = true))
        gCard.addView(B2.t(ctx, "المخطط ده مفروض على الأذكار. مكتبة الحديث والتفسير والقوائم ليها مخازنها الخاصة — فرض المخطط عليها لسه ما اتعملش.", 11f, B2.MUTED).apply {
            setPadding(0, B2.dp(ctx, 4), 0, 0)
        })

        val list = Materials.visible(ctx).take(5)
        col.addView(B2.section(ctx, "عيّنة من المواد المعتمدة"))
        val lCard = B2.card(ctx, 12, 10, 14)
        col.addView(lCard)
        if (list.isEmpty()) lCard.addView(B2.t(ctx, "مفيش مواد معتمدة مقروءة دلوقتي", 11.5f, B2.MUTED))
        for (m in list) {
            lCard.addView(B2.row(ctx, GlyphKind.BOOK, com.daftari.app.U.clipAtWord(m.text, 60), m.source.take(70)))
            PK.hr(ctx, lCard, 2, 2)
        }

        col.addView(B2.note(ctx, "كل شاشة بتعرض مواد بتمر على حارس واحد، فمفيش مادة غير معتمدة بتظهر بالغلط. أي شاشة بتعرض مواد من غير الحارس ده هي اللي محتاجة تعديل."))
        return sc.root
    }
}
