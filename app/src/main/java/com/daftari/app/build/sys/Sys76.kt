package com.daftari.app.build.sys

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.build.blk4.B4

/**
 * SYS-76 — دعم العمل دون إنترنت.
 *
 * اللي كان: البيانات والمحتوى محليين، بس التلاوة بتُبث من mp3quran.net وخرائط
 * المساجد من overpass-api.de — يعني «بلا شبكة» مش مطلقة. اللي هنا: وضع «بلا شبكة»
 * ([SysBOffline]) بيقفل كل مسار شبكي، وقايمة صريحة بكل حاجة محتاجة شبكة عشان
 * المستخدم يعرف قبل ما يفتحها.
 */
object SysBOffline {

    const val KEY = "s76_offline"

    fun on(c: Context): Boolean = S.prefs(c).getBool(KEY, false)
    fun set(c: Context, v: Boolean) { S.prefs(c).putBool(KEY, v) }

    /** القرار الموحّد: أي شاشة بتروح للشبكة تسأل ده الأول. */
    fun allowed(c: Context): Boolean = !on(c)

    /** حاجات مؤكدة إنها بتروح للشبكة (من البند نفسه ومن الكود). */
    val confirmed: List<Pair<String, String>> = listOf(
        "بث التلاوة" to "mp3quran.net",
        "أقرب المساجد" to "overpass-api.de"
    )

    /** روابط تانية موجودة في نص الكود — محتاجة تتفحص موضع بموضع. */
    val other: List<Pair<String, String>> = listOf(
        "البودكاست" to "feeds.simplecast.com",
        "نصوص من ويكي مصدر" to "ar.wikisource.org",
        "أدعية" to "opendua.org",
        "كتب" to "shamela.ws",
        // ٢٦ ديسمبر ٢٠٢٦ — مضيف داخلي، مش مصدر محتوى للمستخدم.
        "ملفات" to "مخزن داخلي",
        "نماذج" to "huggingface.co",
        "خرائط" to "openstreetmap.org"
    )

    /** اللي بيشتغل من غير شبكة أصلًا. */
    val offlineOk: List<String> = listOf(
        "المواقيت والقبلة (حساب محلي)",
        "المصحف وصفحاته (ملفات على الجهاز)",
        "الأذكار (حزمة محلية: 303 ذكر)",
        "المهام ودفتر اليوم",
        "الزكاة والمواريث والحاسبات",
        "النسخ الاحتياطي وسلامة الملفات"
    )
}

class Sys76 : Fragment() {

    private lateinit var col: LinearLayout

    private fun reload() {
        val c = requireContext(); col.removeAllViews()
        val on = SysBOffline.on(c)

        SB.banner(
            c, col,
            if (on) "وضع «بلا شبكة» مفعّل — أي مسار شبكي مسموح له يرجع فاضي بدل ما يحاول"
            else "الشبكة مسموحة للحاجات الاختيارية بس (بث التلاوة · أقرب المساجد)",
            if (on) B4.blue(c) else B4.ok(c)
        )

        val s = S.section(c, col, "الوضع", "قرار واحد بيغطي كل المسارات", "◉")
        B4.row(c, s, "بلا شبكة", if (on) "مفعّل" else "مقفول", B4.toggle(c, on))
        s.getChildAt(s.childCount - 1).setOnClickListener { SysBOffline.set(c, !on); reload() }
        SB.kv(c, s, "قرار السياسة الآن", if (SysBOffline.allowed(c)) "الشبكة مسموحة" else "ممنوعة", if (on) B4.blue(c) else B4.ok(c))
        S.note(c, s, "أي شاشة بتفتح اتصال بتسأل الحارس قبل ما تحاول. الحراس موصولين في مواضع الشبكة السبعة.")

        val conf = S.section(c, col, "محتاج شبكة — مؤكد", "من البند ومن الكود", "☁")
        SysBOffline.confirmed.forEach { p ->
            SB.kv(c, conf, p.first, p.second, B4.bad(c))
        }

        val oth = S.section(c, col, "روابط تانية في الكود", "لازم تتفحص موضع بموضع قبل ما تتقفل", "?")
        SysBOffline.other.forEach { p ->
            SB.kv(c, oth, p.first, p.second, B4.muted(c))
        }
        S.note(c, oth, "الروابط دي موجودة في نص الكود؛ مش كلها بتتنادى وقت التشغيل. اللي بيتأكد يتنقل للقايمة اللي فوق.")

        val ok = S.section(c, col, "بيشتغل من غير شبكة", "من غير أي اتصال", "✓")
        SysBOffline.offlineOk.forEach { t ->
            ok.addView(B4.text(c, "• " + t, 12f, B4.ink(c)).apply { setPadding(0, B4.dp(c, 3), 0, B4.dp(c, 3)) })
        }
        S.note(c, ok, "الحاجات دي بتقرا من ملفات على الجهاز. البند بيطلب «دعم العمل دون إنترنت» — الوضع ده هو الضمانة إن مفيش محاولة اتصال مخفية.")
        B4.footer(c, col, "وضع بلا شبكة + قايمة صريحة")
    }

    override fun onCreateView(i: LayoutInflater, p: ViewGroup?, s: android.os.Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(c, "العمل دون إنترنت", "إيه اللي بيشتغل بلا شبكة وإيه اللي لأ")
        col = c0; reload(); return sv
    }
}
