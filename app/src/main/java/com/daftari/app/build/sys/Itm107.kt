package com.daftari.app.build.sys

import android.content.pm.PackageManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * ITM-0107 — أمان وخصوصية: مفيش اتصال خارجي إلا فتح رابط أو تحميل اختياري صريح.
 *
 * الشاشة **بتدقّق** بدل ما تدّعي: بتقرا جرد المضيفين (`docs/network-hosts.json`،
 * مولَّد آليًا من نص الشجرة) وبتشوف صلاحية الإنترنت من نظام أندرويد نفسه.
 *
 * **الذكر مش تشغيل:** وجود رابط في الكود مش معناه إن التطبيق بيتصل.
 */
object SysBPrivacy {

    const val ASSET = "docs/network-hosts.json"

    /** مضيفين متوقعين ولهم سبب مكتوب — الباقي «غير متحقق». */
    val expected: Map<String, String> = mapOf(
        "tanzil.net" to "نص المصحف ورخصته",
        "www.openstreetmap.org" to "خرائط المساجد (ODbL)",
        "overpass-api.de" to "بحث المساجد القريب",
        "open-meteo.com" to "الطقس (CC BY 4.0)",
        "world.openfoodfacts.org" to "بيانات أغذية (ODbL)",
        "mp3quran.net" to "تلاوة — تحميل اختياري",
        "cdn.mp3quran.net" to "تلاوة — تحميل اختياري",
        "opendua.org" to "مقاطع CC BY 4.0",
        "creativecommons.org" to "نص الرخص",
        "apache.org" to "نص رخصة",
        "shamela.ws" to "مصدر نصوص تراثية",
        "ar.wikisource.org" to "مصدر نصوص",
        "www.googleapis.com" to "نسخ احتياطي اختياري",
        "oauth2.googleapis.com" to "دخول Google الاختياري",
        "accounts.google.com" to "دخول Google الاختياري",
        "feeds.simplecast.com" to "بودكاست — تحميل اختياري",
        "anchor.fm" to "بودكاست — تحميل اختياري"
    )

    fun inventory(c: android.content.Context): List<Pair<String, Int>> {
        val o = SB.jsonAsset(c, ASSET) ?: return emptyList()
        val a = o.optJSONArray("hosts") ?: return emptyList()
        val out = ArrayList<Pair<String, Int>>()
        for (i in 0 until a.length()) {
            val h = a.optJSONObject(i) ?: continue
            val host = h.optString("host", "")
            if (host.isBlank()) continue
            out.add(host to h.optInt("mentions", 0))
        }
        return out
    }

    fun hasInternet(c: android.content.Context): Boolean = try {
        c.packageManager.getPackageInfo(c.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions?.any { it == android.Manifest.permission.INTERNET } == true
    } catch (e: Throwable) { false }

    fun unknown(c: android.content.Context): List<Pair<String, Int>> =
        inventory(c).filter { !expected.containsKey(it.first) }
}

class Itm107 : Fragment() {

    private lateinit var col: LinearLayout
    private var onlyUnknown = false

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val inv = SysBPrivacy.inventory(c)
        val unk = SysBPrivacy.unknown(c)
        val line = if (inv.isEmpty()) "الجرد مش موجود في الأصول" else
            "المضيفين: " + SB.n(c, inv.size.toLong()) + " · غير متحقق: " + SB.n(c, unk.size.toLong())
        SB.banner(c, col, line, if (unk.isEmpty() && inv.isNotEmpty()) B4.ok(c) else B4.emeraldInk(c))

        val p = S.section(c, col, "الصلاحية", "من نظام أندرويد", "🔒")
        val net = SysBPrivacy.hasInternet(c)
        SB.kv(c, p, "صلاحية الإنترنت", if (net) "موجودة" else "مش موجودة", if (net) B4.emeraldInk(c) else B4.ok(c))
        S.note(c, p, "لو الصلاحية مش موجودة، التطبيق ما يقدرش يتصل بأي حاجة. لو موجودة، الجرد تحت هو اللي بيقول فين.")

        val s = S.section(c, col, "المضيفين", "الذكر مش تشغيل", "▤")
        s.addView(S.seg(c, listOf("الكل", "غير متحقق"), if (onlyUnknown) 1 else 0) { i -> onlyUnknown = i == 1; reload() })
        val rows = inv.filter { if (onlyUnknown) !SysBPrivacy.expected.containsKey(it.first) else true }
        B4.tableHead(c, s, listOf("المضيف", "مرات", "السبب"))
        for (r in rows.take(30)) {
            B4.tableRow(c, s, listOf(r.first, SB.n(c, r.second.toLong()), SysBPrivacy.expected[r.first] ?: "غير متحقق"))
        }

        val r = S.section(c, col, "القواعد", "اللي الشاشة بتدقّق عليه", "⌘")
        S.note(c, r, "1. البيانات محلية. مفيش حساب ولا سيرفر للتطبيق نفسه.")
        S.note(c, r, "2. أي تحميل (تلاوة/بودكاست) اختياري وصريح — بيبدأ بضغطة من المستخدم.")
        S.note(c, r, "3. مفيش تحليلات ولا تتبع ولا معرّف إعلاني.")
        S.note(c, r, "4. الملفات الحساسة (سجل الحقوق) مشفّرة بمفتاح الجهاز — ما بتخرجش منه.")
        S.note(c, r, "5. المضيف اللي مش في القايمة بيتعرض «غير متحقق» — مش بيتخفي ولا بيتبرّر.")

        val t = S.section(c, col, "الحد", "بصراحة", "⚑")
        S.note(c, t, "الجرد اتولد آليًا من نص الشجرة — بيلتقط الذكر مش الاتصال الفعلي. الاتصال الفعلي بيتشاف بشبكة على جهاز.")
        S.note(c, t, "المضيفين المتوقعين لهم سبب مكتوب. الباقي محتاج مراجعة، ومش هأشيله من الشجرة من عندي.")
        B4.footer(c, col, "جرد المضيفين · صلاحية · قواعد")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "الخصوصية والشبكة", "إيه اللي بيتصل، وإيه اللي مذكور بس")
        col = c0; reload(); return sv
    }
}
