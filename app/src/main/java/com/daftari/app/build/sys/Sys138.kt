package com.daftari.app.build.sys

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-138 — جدول مصادر البيانات المفتوحة وتراخيصها.
 *
 * اللي كان: `TextsScreen`/`LicencesScreen` بيسردوا المصادر كلامًا. اللي هنا: جدول
 * واحد فيه الرخصة **وشروطها** ورابطها، لكل مصدر.
 *
 * التراخيص دي اتقرت من صفحات المصادر نفسها (١٧ ديسمبر ٢٠٢٦) — مش من الذاكرة:
 *   · Tanzil — https://tanzil.net/docs/text_license
 *   · OpenStreetMap — https://www.openstreetmap.org/copyright
 *   · Open Food Facts — https://world.openfoodfacts.org/data
 *   · Open-Meteo — https://open-meteo.com/en/licence
 */
object SysBOpenData {

    class Src(val name: String, val licence: String, val url: String, val terms: String)

    val list: List<Src> = listOf(
        Src(
            "Tanzil (نص القرآن)",
            "CC BY 3.0 — مع منع التغيير",
            "https://tanzil.net/docs/text_license",
            "نسخ وتوزيع حرفي مسموح. تغيير النص ممنوع. لازم ذكر المصدر ورابط tanzil.net وإرفاق نص حقوق النشر."
        ),
        Src(
            "OpenStreetMap (بيانات الخرائط)",
            "ODbL 1.0",
            "https://www.openstreetmap.org/copyright",
            "ذكر «© OpenStreetMap contributors» + بيان أن البيانات تحت ODbL برابط. المشتقات تفضل تحت ODbL."
        ),
        Src(
            "Open Food Facts",
            "ODbL (القاعدة) · DbCL (المحتوى) · CC BY-SA (الصور)",
            "https://world.openfoodfacts.org/data",
            "ذكر المصدر ورابط الموقع، والمشاركة بالمثل لأي قاعدة مشتقة. الصور عليها حقوق طرف تالت."
        ),
        Src(
            "Open-Meteo (الطقس)",
            "CC BY 4.0 · الاستخدام المجاني غير تجاري",
            "https://open-meteo.com/en/licence",
            "ذكر «Weather data by Open-Meteo.com» برابط. الحدود المجانية: 10 آلاف نداء يوميًا · 5 آلاف ساعة · 600 دقيقة."
        )
    )
}

class Sys138 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()

        val line = SB.n(c, SysBOpenData.list.size.toLong()) + " مصدر مفتوح · الرخصة وشروطها ورابطها"
        SB.banner(c, col, line, B4.blue(c, B4.Pal.NEW))

        val t = S.section(c, col, "الجدول", "المصدر · الرخصة · الشرط الأساسي", "▤")
        B4.tableHead(c, t, listOf("المصدر", "الرخصة"))
        SysBOpenData.list.forEach { s ->
            B4.tableRow(c, t, listOf(s.name, s.licence))
        }

        SysBOpenData.list.forEach { s ->
            val card = S.section(c, col, s.name, s.licence, "©")
            card.addView(B4.text(c, s.terms, 12f, B4.ink(c, B4.Pal.NEW)))
            SB.kv(c, card, "الرابط", s.url, B4.gold(c))
        }

        val own = S.section(c, col, "محتوى التطبيق نفسه", "من بيانات الحزمة", "◈")
        val packMeta = SysBContent.meta(c, "pack")
        val src = SysBContent.meta(c, "source")
        val rights = SysBContent.meta(c, "rights_note")
        SB.kv(c, own, "الحزمة", packMeta)
        SB.kv(c, own, "المصدر", if (src.isBlank()) "غير مكتوب" else src)
        SB.kv(c, own, "الحقوق", if (rights.isBlank()) "غير مكتوبة" else rights)
        S.note(c, own, "ده مقروء من حزمة المحتوى نفسها (source وrights_note)، مش مكتوب هنا. لو حزمة جديدة نزلت بحقوق مختلفة، الشاشة بتعرض الجديد.")

        val r = S.section(c, col, "قاعدة الترخيص", "اللي بيحكم", "⚖")
        S.note(c, r, "أي مصدر جديد يدخل التطبيق لازم يتحط في الجدول ده برخصته ورابط شرطه قبل ما يُستخدم. المصدر اللي رخصته مش معروفة = مش مصدر مفتوح، وما يدخلش.")
        B4.footer(c, col, "4 مصادر مفتوحة + حقوق حزمة المحتوى")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "مصادر البيانات المفتوحة", "الرخصة وشروطها ورابطها")
        col = c0; reload(); return sv
    }
}
