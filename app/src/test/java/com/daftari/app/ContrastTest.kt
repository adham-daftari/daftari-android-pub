package com.daftari.app

import com.daftari.app.ui.design.ColorStudio
import java.io.File

/**
 * التباين في التطبيق — التست هو المرجع، مش التعليقات.
 *
 * **تنفيذي بلا JUnit وبلا Robolectric:** الألوان بتتقرا من `res/values/colors.xml` و
 * `res/values/design_tokens.xml` (و`values-night` لما يلزم)، والحساب على
 * [ColorStudio.contrastRatio] نفسه — نفس الدالة اللي الشاشات بتستخدمها.
 * بيتشغّل من `bash tools/verify/run.sh`.
 *
 * الحدود (WCAG 2.1 AA): نص عادي ٤.٥ · نص كبير ٣ · أيقونة أو عنصر واجهة ٣.
 *
 * **مفيش هيكس مكتوب بإيد هنا** — أي لون بيتقرا بالاسم من الـxml، فأي تغيير في الپاليت
 * بيتقاس أوتوماتيك بدل ما رقم في تعليق يقدم.
 */
object ContrastTest {

    private var pass = 0
    private var fail = 0
    private val failures = ArrayList<String>()

    private fun colors(): Map<String, Int> {
        val root = System.getProperty("daftari.root") ?: "."
        val out = HashMap<String, Int>()
        val re = Regex("<color name=\"([A-Za-z0-9_]+)\">#([0-9A-Fa-f]{6,8})</color>")
        for (f in listOf(
            "app/src/main/res/values/colors.xml",
            "app/src/main/res/values/design_tokens.xml",
            "app/src/main/res/values-night/colors.xml"
        )) {
            val file = File(root, f)
            if (!file.isFile) continue
            for (m in re.findAll(file.readText())) {
                val hex = m.groupValues[2]
                val v = if (hex.length == 8) hex.toLong(16).toInt() else (0xFF000000L or hex.toLong(16)).toInt()
                out.putIfAbsent(m.groupValues[1], v)
            }
        }
        return out
    }

    private lateinit var C: Map<String, Int>
    private fun c(name: String): Int = C[name] ?: error("لون مش موجود في الـxml: $name")
    private fun ratio(fg: String, bg: String): Double = ColorStudio.contrastRatio(c(fg), c(bg))

    private fun ok(label: String) { pass++; println("PASS  $label") }
    private fun bad(label: String) { fail++; failures.add(label); println("FAIL  $label") }
    private fun check(label: String, cond: Boolean) { if (cond) ok(label) else bad(label) }

    /** WCAG 2.1 relative luminance — حساب مرجعي مستقل عن الكود اللي بنختبره. */
    private fun lin(v: Int): Double {
        val s = v / 255.0
        return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
    }
    private fun reference(a: Int, b: Int): Double {
        val la = 0.2126 * lin((a shr 16) and 0xFF) + 0.7152 * lin((a shr 8) and 0xFF) + 0.0722 * lin(a and 0xFF)
        val lb = 0.2126 * lin((b shr 16) and 0xFF) + 0.7152 * lin((b shr 8) and 0xFF) + 0.0722 * lin(b and 0xFF)
        val hi = maxOf(la, lb); val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    // ---------------------------------------------------------------- الحساب
    private fun contrastMathMatchesTheWcagReference() {
        val pairs = listOf("ink" to "card", "muted" to "cream", "gold" to "card",
            "accent" to "paper", "on_gold" to "gold", "masjid_on" to "masjid_deep")
        for ((f, b) in pairs) {
            val d = Math.abs(reference(c(f), c(b)) - ratio(f, b))
            check("الحساب المرجعي لـ$f على $b (فرق ${"%.4f".format(d)})", d <= 0.005)
        }
        check("أبيض على أسود = ٢١", Math.abs(21.0 - ColorStudio.contrastRatio(0xFFFFFFFF.toInt(), 0xFF000000.toInt())) <= 0.01)
        check("اللون على نفسه = ١", Math.abs(1.0 - ratio("ink", "ink")) <= 0.01)
    }

    // ------------------------------------------------- نص عادي: ٤.٥ على الأقل
    private fun normalTextMeetsAaOnEverySurface() {
        val textColors = listOf("ink", "muted", "gold_text", "heading", "error")
        val surfaces = listOf("card", "cream", "paper", "card2")
        for (t in textColors) for (s in surfaces) {
            val r = ratio(t, s)
            check("نص عادي $t على $s = ${"%.2f".format(r)} (>= 4.5)", r >= ColorStudio.AA_NORMAL)
        }
    }

    /**
     * ٢٠ ديسمبر ٢٠٢٦ — **نص على صفحة كحلي.**
     * الشاشات اللي بتحط خلفيتها `DesignTokens.BG` بنفسها كانت بتستخدم مكوّنات مضبوطة على
     * ورق كريمي: `gold_text` طلع **١٫٥٤:١** و`ink` **١٫٢٠:١** و`muted` **٢٫٥١:١** على الكحلي —
     * عنوان الشاشة وزرار «رجوع» كانوا مش مقروءين، وده اللي شافه صاحب التطبيق في اللقطات.
     * التست ده بيقفل الصنف: الغامق **ممنوع** على الكحلي، والفاتح **لازم** يعدّي AA.
     */
    private fun textOnNavyPageMeetsAa() {
        for (t in listOf("cream", "c_gold", "c_muted")) {
            val r = ratio(t, "c_bg")
            check("نص على كحلي: $t على c_bg = ${"%.2f".format(r)} (>= 4.5)", r >= ColorStudio.AA_NORMAL)
        }
        // ٢١ ديسمبر ٢٠٢٦ — `heading` اتضاف بعد ما اسم الكتاب طلع أخضر غامق على الكحلي في لقطة.
        for (t in listOf("gold_text", "ink", "muted", "heading")) {
            val r = ratio(t, "c_bg")
            check("ممنوع كنص على كحلي: $t على c_bg = ${"%.2f".format(r)} (< 4.5)", r < ColorStudio.AA_NORMAL)
        }
    }

    // --------------------------------------- نص كبير وأيقونات: ٣ على الأقل
    private fun largeTextAndIconsMeet3() {
        val rows = listOf(
            Triple("on_navy", "navy", ColorStudio.AA_LARGE),
            Triple("on_navy", "masjid_deep", ColorStudio.AA_LARGE),
            Triple("masjid_on", "masjid_deep", ColorStudio.AA_LARGE),
            Triple("masjid_on", "masjid_mid", ColorStudio.AA_LARGE),
            Triple("masjid_time", "masjid_deep", ColorStudio.AA_LARGE),
            Triple("masjid_time", "masjid_track", ColorStudio.AA_LARGE),
            Triple("on_gold", "gold", ColorStudio.AA_LARGE)
        )
        for ((f, b, min) in rows) {
            val r = ratio(f, b)
            check("كبير/أيقونة $f على $b = ${"%.2f".format(r)} (>= $min)", r >= min)
        }
    }

    // ------------------------------------------ تعبئة مش نص — مقفول بالقياس
    private fun goldAndAccentAreFillsNotText() {
        check("gold على card تحت 4.5 (تعبئة)", ratio("gold", "card") < ColorStudio.AA_NORMAL)
        check("gold على cream تحت 4.5 (تعبئة)", ratio("gold", "cream") < ColorStudio.AA_NORMAL)
        check("accent على card تحت 4.5 (تعبئة)", ratio("accent", "card") < ColorStudio.AA_NORMAL)
        check("accent على cream تحت 4.5 (تعبئة)", ratio("accent", "cream") < ColorStudio.AA_NORMAL)
    }

    private fun navBarInactiveIconMeets3() {
        val r = ratio("bar_inactive", "bar")
        check("bar_inactive على bar = ${"%.2f".format(r)} (>= 3)", r >= ColorStudio.AA_LARGE)
    }

    /** الأزواج المعتمدة — بالاسم من الـxml، مش هيكس مكتوب. */
    private fun approvedTokensMeetAa() {
        val pairs = listOf(
            "heading" to "card", "heading" to "cream", "heading" to "paper",
            "gold_text" to "cream", "gold_text" to "card2",
            "masjid_time" to "masjid_deep", "masjid_mid_text" to "masjid_mid",
            "bar_inactive" to "bar", "muted" to "card2"
        )
        for ((f, b) in pairs) {
            val r = ratio(f, b)
            check("معتمد $f على $b = ${"%.2f".format(r)} (>= 4.5)", r >= ColorStudio.AA_NORMAL)
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        if (args.isNotEmpty()) System.setProperty("daftari.root", args[0])
        C = colors()
        contrastMathMatchesTheWcagReference()
        normalTextMeetsAaOnEverySurface()
        textOnNavyPageMeetsAa()
        largeTextAndIconsMeet3()
        goldAndAccentAreFillsNotText()
        navBarInactiveIconMeets3()
        approvedTokensMeetAa()
        println("RESULT ContrastTest pass=$pass fail=$fail")
        if (fail > 0) {
            println("FAILURES: " + failures.joinToString(" · "))
            System.exit(1)
        }
    }
}
