package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4
import org.json.JSONArray
import org.json.JSONObject

/**
 * SYS-96 — قائمة المواد (SBOM) والبناء القابل للتكرار ونموذج التهديد.
 *
 * اللي كان: `sbom.json` + `SbomTest` موجودين، و«بناء قابل للتكرار» مش متحقق.
 * اللي هنا: الشاشة بتقرا `sbom.json` الحقيقي (عدد المكوّنات وأنواعها)، وبتعرض
 * نموذج التهديد بحالة **كل** تهديد (متحقق/غير متحقق)، وبتقول صريح إن البناء
 * القابل للتكرار **مش متحقق** وليه.
 */
class Sys96 : Fragment() {

    private lateinit var col: LinearLayout

    /** (التهديد، الأثر، الحالة) */
    private val threats = listOf(
        Triple("قراءة ملفات التطبيق من جهاز مروّت", "بيانات المستخدم (سجل الحقوق · الديون · المهام)", "غير محقّق — التشفير متاح في SYS-56 بس مش مربوط بكل مخزن"),
        Triple("نسخ البيانات من الإشعارات أو المعاينة الأخيرة", "ظهور نص خاص في شاشة القفل", "جزئي — الحماية من لقطات الشاشة لسه مش مفعّلة"),
        Triple("ملف حزمة محتوى مغشوش", "نصوص دينية مبدّلة", "غير محقّق — التوقيع في ITM-0345/0547 لسه"),
        Triple("تصدير نسخة احتياطية ومشاركتها بالغلط", "كل الإعدادات", "جزئي — النسخة بتتكتب في مجلد التطبيق بس، والمشاركة يدوية"),
        Triple("اتصال شبكي مخفي", "تسريب استخدام", "موجود وموصول — وضع «بلا شبكة» بيتحقق منه في مواضع الشبكة السبعة"),
        Triple("حزمة واجهة مكسورة تمنع الإقلاع", "التطبيق مش بيفتح", "غير محقّق — PackBootGuard موجود، والتراجع التلقائي لسه")
    )

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val sbom = SB.jsonAsset(c, "sbom.json")
        if (sbom == null) {
            SB.banner(c, col, "قائمة المواد مش مرفقة في الشجرة دي — القايمة مش مقروءة هنا.", B4.muted(c, B4.Pal.NEW))
        } else {
            val comps = sbom.optJSONArray("components") ?: sbom.optJSONArray("dependencies")
            val n = if (comps == null) 0 else comps.length()
            SB.banner(c, col, "قائمة مواد مقروءة: " + SB.n(c, n.toLong()) + " مكوّن", B4.ok(c))
            val s = S.section(c, col, "المكوّنات", "من قائمة المواد المرفقة", "▤")
            if (comps != null) {
                val lim = if (comps.length() > 25) 25 else comps.length()
                B4.tableHead(c, s, listOf("المكوّن", "الإصدار", "الرخصة"))
                for (i in 0 until lim) {
                    val o = comps.optJSONObject(i) ?: continue
                    B4.tableRow(c, s, listOf(o.optString("name", o.optString("module", "")), o.optString("version", ""), o.optString("license", o.optString("licence", ""))))
                }
                if (comps.length() > lim) S.note(c, s, "و" + SB.n(c, (comps.length() - lim).toLong()) + " مكوّن تاني في الملف")
            }
        }

        val r = S.section(c, col, "البناء القابل للتكرار", "الحالة بصراحة", "⟳")
        SB.kv(c, r, "الحالة", "غير متحقق", B4.bad(c))
        SB.kv(c, r, "بصمة الشجرة", "بتتطبع قبل كل بناء (tree_sha256)", B4.gold(c))
        SB.kv(c, r, "كاش الاعتماديات", "--offline على كاش موجود = مش نسخة موثّقة", B4.gold(c))
        S.note(c, r, "«قابل للتكرار» يعني نفس الشجرة + نفس الأدوات = نفس الـAPK بالبايت. اللي متحقق: بصمة الشجرة قبل البناء، والنسخ المثبتة في gradle. اللي ناقص: بصمة للكاش والـSDK نفسه، ومقارنة APK من جهازين.")
        S.note(c, r, "مفيش ادعاء إنه متحقق. الشاشة دي بتسجّل الفرق بين «بنبني» و«بنبني بنفس الناتج».")

        val t = S.section(c, col, "نموذج التهديد", "6 تهديدات وحالة كل واحد", "⚠")
        threats.forEach { tr ->
            B4.hr(c, t, 5, 4)
            t.addView(B4.text(c, tr.first, 12.5f, B4.ink(c, B4.Pal.NEW), bold = true))
            t.addView(B4.text(c, "الأثر: " + tr.second, 11f, B4.muted(c, B4.Pal.NEW)))
            val bad = tr.third.startsWith("غير")
            t.addView(B4.pill(c, if (bad) "غير محقّق" else "جزئي", bad))
            t.addView(B4.text(c, tr.third, 11f, if (bad) B4.bad(c) else B4.gold(c)).apply { setPadding(0, B4.dp(c, 2), 0, 0) })
        }
        B4.footer(c, col, "SBOM · بناء قابل للتكرار · نموذج تهديد")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "قائمة المواد والتهديدات", "SBOM · قابلية التكرار · نموذج التهديد")
        col = c0; reload(); return sv
    }
}
