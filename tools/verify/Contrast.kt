import com.daftari.app.ui.design.ColorStudio
import java.io.File

/**
 * تباين أزواج (نص، خلفية) المستخدمة فعلاً في الشجرة — بيتنفّذ على ColorStudio.contrastRatio.
 * الألوان بتتقرا من res/values/colors.xml و values-night/colors.xml، مش مكتوبة هنا.
 * أي زوج خلفيته مش محسومة بيتطبع UNDECIDED وما بيتعدّش PASS.
 */

var pass = 0; var fail = 0; var undecided = 0

fun readColors(path: String): Map<String, Int> {
    val out = HashMap<String, Int>()
    val re = Regex("<color name=\"([A-Za-z0-9_]+)\">#([0-9A-Fa-f]{6,8})</color>")
    val f = File(path)
    if (!f.isFile) return out
    for (m in re.findAll(f.readText())) {
        val hex = m.groupValues[2]
        val v = if (hex.length == 8) hex.toLong(16).toInt() else (0xFF000000L or hex.toLong(16)).toInt()
        out[m.groupValues[1]] = v
    }
    return out
}

// ٢٣ ديسمبر ٢٠٢٦ — **قاعدة التباين في أي قياس على بكسل، مش على لون معلن.**
// الأرضية = أكتر لون مساحةً في حدود العنصر.
// النص = اللون اللي مساحته >= 30px وأبعد مسافةً عن الأرضية — مش أغمقها.
// (أغمق لون بيقلب النص الفاتح، وبيقرا الحدود الذهبية أرضية.)
// السبب: الماسح القديم طلع ٤٠ إشارة كاذبة وصفر حقيقي في جولة واحدة. القاعدة دي
// اتجرّبت وطلعت ٥ إشارات وصفر حقيقي. مكتوبة هنا عشان الجولة الجاية تبقى بنفس القاعدة
// مش باجتهاد جديد كل مرة.
fun ratio(a: Int, b: Int) = ColorStudio.contrastRatio(a, b)

fun check(label: String, fg: Int, bg: Int, min: Double, src: String) {
    val r = ratio(fg, bg)
    if (r >= min) { pass++; println("PASS  %-46s %5.2f  %s".format(label, r, src)) }
    else { fail++; println("FAIL  %-46s %5.2f  < %.1f  %s".format(label, r, min, src)) }
}

fun main() {
    val day = readColors("app/src/main/res/values/colors.xml") + readColors("app/src/main/res/values/design_tokens.xml")
    val night = readColors("app/src/main/res/values-night/colors.xml") + readColors("app/src/main/res/values-night/design_tokens.xml")
    fun d(n: String) = day[n] ?: error("لون مش موجود في values: $n")
    fun n2(n: String) = night[n] ?: d(n)
    val AA = ColorStudio.AA_NORMAL
    val AA_LARGE = 3.0

    println("— الوضع النهاري —")
    check("heading على card (نص العنوان)", d("heading"), d("card"), AA, "الـ٩ مواضع اللي اتغيّرت")
    check("heading على cream", d("heading"), d("cream"), AA, "AdminFragment · PdfMushafFragment")
    check("heading على paper", d("heading"), d("paper"), AA, "SignsScreen · bg_chip")
    check("ink على card", d("ink"), d("card"), AA, "النص الأساسي")
    check("accent على bg (كحلي)", d("accent"), d("c_bg"), AA, "الـ١٣ موضع اللي سيبناها")
    check("muted على card", d("muted"), d("card"), AA_LARGE, "نص ثانوي كبير")

    // ٢٣ ديسمبر ٢٠٢٦ — **النص على الذهبي.** المراجع البصري قاس زر «نزّل المحرك» في
    // `TasmeeVoiceScreen`: كريمي على ذهبي = ٢٫١٥:١ (المطلوب ٤٫٥)، وحبر على ذهبي = ٧٫٧٢:١.
    // الزوج ده ما كانش في القايمة أصلًا، فالهَربَس عدّى الزر وهو مخالف.
    check("نص الزر الذهبي (ink على gold)", d("ink"), d("gold"), AA, "زر «نزّل المحرك» · «ابدأ التسميع» · التاب النشط")
    check("نص التاب النشط (ink على gold)", d("ink"), d("gold"), AA, "مربّع التاب النشط في MainActivity")

    println("— الوضع الليلي —")
    check("heading على card (ليل)", n2("heading"), n2("card"), AA, "نفس المواضع في الليل")
    check("ink على card (ليل)", n2("ink"), n2("card"), AA, "النص الأساسي ليل")
    check("accent على bg (ليل)", n2("accent"), n2("c_bg"), AA, "الـ١٣ موضع ليل")

    // الحالتين دول كانوا UNDECIDED مكتوبين بالإيد. اتأكدوا من الكود:
    //  • MushafFragment:109-111 — الـcol خلفيته R.color.cream والنص R.color.heading. مفيش `dark` هنا أصلًا.
    //  • Ui.page (Ui.kt:18) — setBackgroundColor(R.color.cream) وبعدها MeshDrawable بيرسم خطوط فوقها.
    //    الخلفية الفعلية cream مش c_bg، فالمقارنة الصح على cream.
    check("MushafFragment:111 — heading على col بخلفية cream", d("heading"), d("cream"), AA, "خلفية الـcol في المصحف")
    check("Ui.page — الخلفية cream (المشربية خطوط فوقها)", d("ink"), d("cream"), AA, "نص الصفحة على cream")

    println("RESULT pass=$pass fail=$fail undecided=$undecided")
    if (fail > 0) System.exit(1)
}
