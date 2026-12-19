import com.daftari.app.library.DhikrCount
import com.daftari.app.library.DhikrCounts

var pass = 0; var fail = 0
fun check(name: String, ok: Boolean, detail: String = "") {
    if (ok) { pass++; println("PASS  $name") } else { fail++; println("FAIL  $name  $detail") }
}
fun main() {
    // ---- المفتاح ----
    check("المفتاح بالشكل اللي الشاشتين بيتعاملوا بيه",
        DhikrCount.key("2026-12-17", "7", 2) == "adh_2026-12-17_7_2", DhikrCount.key("2026-12-17","7",2))
    check("يوم جديد = مفتاح مختلف (تصفير يومي)",
        DhikrCount.key("2026-12-17","7",0) != DhikrCount.key("2026-12-18","7",0))

    // ---- الجدول: بيانات المدقق ----
    check("الجدول v3 فيه ٦٨ صف", DhikrCounts.ROWS.size == 68, "${DhikrCounts.ROWS.size}")
    check("hisn-069 = ١٠٠ (تصحيح المدقق)", DhikrCounts.of("hisn-069").let { it.cap == 100 })
    check("hisn-106 الأساسي بلا عدد (ما بيعرضش كارت)", DhikrCounts.of("hisn-106").cap == null)
    check("hisn-106 له تلات مشتقات", DhikrCounts.derived("hisn-106").size == 3)
    check("hisn-106#1/#2/#3 = ٣٣ · ٣٣ · ٣٤", DhikrCounts.derived("hisn-106").map { it.cap } == listOf(33, 33, 34))
    check("hisn-106 مشتقاته جلسة", DhikrCounts.derived("hisn-106").all { it.kind == "session" })
    check("hisn-106 hasDerived = صح", DhikrCounts.hasDerived("hisn-106"))
    check("hisn-069 مالوش مشتقات", !DhikrCounts.hasDerived("hisn-069") && DhikrCounts.derived("hisn-069").isEmpty())
    // تقسيم المقاطع: لكل عدد العبارة اللي قبله
    val t106 = "سبحان الله (ثلاثًا وثلاثين) والحمد لله (ثلاثًا وثلاثين) والله أكبر (أربعًا وثلاثين)"
    // المقاطع بمواضعها الحقيقية في النص (مش أرقام مكتوبة بإيد)
    val segs106 = ArrayList<Triple<Int, Int, String>>()
    var pos = 0
    while (pos < t106.length) {
        val open = t106.indexOf('(', pos)
        if (open < 0) { segs106.add(Triple(pos, t106.length, "dua")); break }
        if (open > pos) segs106.add(Triple(pos, open, "dua"))
        val close = t106.indexOf(')', open).let { if (it < 0) t106.length - 1 else it }
        segs106.add(Triple(open, close + 1, "instruction"))
        pos = close + 1
    }
    val ph = DhikrCount.phrasesForDerived(t106, segs106)
    check("تقسيم: ٣ عبارات", ph.size == 3, "$ph")
    check("تقسيم: العبارة الأولى = سبحان الله", ph.getOrNull(0)?.trim() == "سبحان الله", "${ph.getOrNull(0)}")
    check("تقسيم: العبارة التانية = والحمد لله", ph.getOrNull(1)?.trim() == "والحمد لله", "${ph.getOrNull(1)}")
    check("تقسيم: العبارة التالتة = والله أكبر", ph.getOrNull(2)?.trim() == "والله أكبر", "${ph.getOrNull(2)}")
    check("تقسيم: بلا مقاطع = فاضية", DhikrCount.phrasesForDerived("نص", emptyList()).isEmpty())
    // تلات عدادات مستقلة (مفاتيح مختلفة)
    val k0 = DhikrCount.key("2026-12-17", "9", 0 * 10 + 0)
    val k1 = DhikrCount.key("2026-12-17", "9", 0 * 10 + 1)
    val k2 = DhikrCount.key("2026-12-17", "9", 0 * 10 + 2)
    check("تلات كروت = تلات مفاتيح مستقلة", setOf(k0, k1, k2).size == 3, "$k0 $k1 $k2")
    check("hisn-083 = ٧ جلسة", DhikrCounts.of("hisn-083").let { it.cap == 7 && it.kind == "session" })
    check("hisn-077 = بلا عدد", DhikrCounts.of("hisn-077").let { it.cap == null && it.kind == "open" })
    check("hisn-249 ممنوع", DhikrCounts.of("hisn-249").kind == "banned")
    check("hisn-249 عنده سبب من الجدول", DhikrCounts.of("hisn-249").note.isNotBlank())
    check("ذكر مش في الجدول = بلا عدد مش صفر", DhikrCounts.of("xyz-999").let { it.cap == null && it.kind == "open" })
    check("hisn-067 = ٣ بلا إحالة (العدد بيتعرض)", DhikrCounts.of("hisn-067").cap == 3)

    // ---- جلسة: بيترجع لصفر بعد الإتمام ----
    var c = 0
    c = DhikrCount.afterTap(c, 3, DhikrCount.Kind.SESSION)
    check("جلسة: ١", c == 1)
    c = DhikrCount.afterTap(c, 3, DhikrCount.Kind.SESSION)
    c = DhikrCount.afterTap(c, 3, DhikrCount.Kind.SESSION)
    check("جلسة: ٣ = السقف", c == 3 && DhikrCount.isDone(c, 3, DhikrCount.Kind.SESSION))
    c = DhikrCount.afterTap(c, 3, DhikrCount.Kind.SESSION)
    check("جلسة: الضغطة بعد السقف تبدأ دورة جديدة من ١", c == 1, "$c")

    // ---- هدف يومي: بيتراكم ومبيتصفّرش بعد الإتمام ----
    var d = 0
    repeat(100) { d = DhikrCount.afterTap(d, 100, DhikrCount.Kind.DAILY) }
    check("هدف يومي: ١٠٠ = السقف", d == 100)
    d = DhikrCount.afterTap(d, 100, DhikrCount.Kind.DAILY)
    check("هدف يومي: مبيتصفّرش بعد الإتمام", d == 100, "$d")

    // ---- بلا سقف ----
    var o = 0
    repeat(50) { o = DhikrCount.afterTap(o, 0, DhikrCount.Kind.OPEN) }
    check("مفتوح: بيزيد بلا سقف", o == 50)
    check("مفتوح: مبيخلصش", !DhikrCount.isDone(o, 0, DhikrCount.Kind.OPEN))

    // ---- ممنوع ----
    check("ممنوع: مبيعدّش", !DhikrCount.Kind.BANNED.counts)
    check("ممنوع: الضغطة مبتزوّدش", DhikrCount.afterTap(5, 0, DhikrCount.Kind.BANNED) == 0)

    // ---- المقام ----
    check("بلا عدد مش في المقام", !DhikrCount.countsTowardWird(null, DhikrCount.Kind.OPEN))
    check("ممنوع مش في المقام", !DhikrCount.countsTowardWird(3, DhikrCount.Kind.BANNED))
    check("سقف ١ مش في المقام (افتراضي AdhkarStore)", !DhikrCount.countsTowardWird(1, DhikrCount.Kind.SESSION))
    check("سقف ٧ في المقام", DhikrCount.countsTowardWird(7, DhikrCount.Kind.SESSION))
    check("تقدم: ٢ من ٣", DhikrCount.progress(listOf(1, 3, 0), listOf(3, 3, null)) == (1 to 2))
    check("تقدم: كله بلا عدد = ٠/٠", DhikrCount.progress(listOf(5), listOf(null)) == (0 to 0))
    check("تقدم: قايمتين مختلفتين = ٠/٠", DhikrCount.progress(listOf(1), listOf(1, 2)) == (0 to 0))

    // ---- العرض ----
    check("عرض بسقف", DhikrCount.label(3, 7, DhikrCount.Kind.SESSION) { it } == "3 من 7")
    check("عرض مفتوح", DhikrCount.label(3, 0, DhikrCount.Kind.OPEN) { it } == "3")
    check("عرض عربي", DhikrCount.label(3, 7, DhikrCount.Kind.SESSION) { s ->
        s.map { if (it in '0'..'9') ('٠' + (it - '0')) else it }.joinToString("") } == "٣ من ٧")

    // ---- ضغطتين بسرعة ----
    check("ضغطتين بسرعة = ٢", DhikrCount.afterTap(DhikrCount.afterTap(0, 7, DhikrCount.Kind.DAILY), 7, DhikrCount.Kind.DAILY) == 2)
    check("قيمة سالبة في المخزن = ١", DhikrCount.afterTap(-5, 7, DhikrCount.Kind.DAILY) == 1)

    println("RESULT pass=$pass fail=$fail")
    if (fail > 0) kotlin.system.exitProcess(1)
}
