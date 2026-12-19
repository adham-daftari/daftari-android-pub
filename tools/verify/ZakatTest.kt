import com.daftari.app.zakat.Zakat

private var fail = 0
private fun check(name: String, got: Any, want: Any) {
    if (got != want) { println("FAIL $name: got=$got want=$want"); fail++ } else println("ok   $name = $got")
}

fun main() {
    val N = 3000.0
    // ١) تحت النصاب
    check("below-nisab status", Zakat.compute(1000.0, 0.0, N, true).status, Zakat.Status.BELOW_NISAB)
    check("below-nisab due", Zakat.compute(1000.0, 0.0, N, true).due, 0.0)
    // ٢) عند النصاب بالظبط
    check("at-nisab status", Zakat.compute(3000.0, 0.0, N, true).status, Zakat.Status.DUE)
    check("at-nisab due", Zakat.compute(3000.0, 0.0, N, true).due, 75.0)
    // ٣) فوق النصاب
    check("above status", Zakat.compute(10000.0, 0.0, N, true).status, Zakat.Status.DUE)
    check("above due", Zakat.compute(10000.0, 0.0, N, true).due, 250.0)
    // ٤) حول مكتمل / غير مكتمل
    check("hawl-passed", Zakat.compute(10000.0, 0.0, N, true).status, Zakat.Status.DUE)
    check("hawl-pending status", Zakat.compute(10000.0, 0.0, N, false).status, Zakat.Status.NO_HAWL)
    check("hawl-pending due", Zakat.compute(10000.0, 0.0, N, false).due, 0.0)
    // ٥) ديون أكبر من المال
    check("debts-gt-wealth", Zakat.compute(1000.0, 5000.0, N, true).status, Zakat.Status.NO_WEALTH)
    check("debts-eq-wealth", Zakat.compute(3000.0, 3000.0, N, true).status, Zakat.Status.NO_WEALTH)
    // ٦) الديون بتخصم قبل مقارنة النصاب
    check("debts-below-nisab", Zakat.compute(4000.0, 1500.0, N, true).status, Zakat.Status.BELOW_NISAB)
    check("debts-above-nisab due", Zakat.compute(4000.0, 500.0, N, true).due, 87.5)
    // ٧) التقريب لأسفل
    check("floor", Zakat.compute(1001.0, 0.0, 100.0, true).due, 25.02)
    // ٨) نصاب الفضة/الذهب
    check("nisab silver 595g", Zakat.nisabFromGramPrice(3.0, Zakat.Metal.SILVER), 1785.0)
    check("nisab gold 85g", Zakat.nisabFromGramPrice(200.0, Zakat.Metal.GOLD), 17000.0)
    // ٩) مدخلات غير صالحة
    check("negative wealth", Zakat.compute(-5.0, 0.0, N, true).status, Zakat.Status.NO_WEALTH)
    check("nan wealth", Zakat.compute(Double.NaN, 0.0, N, true).status, Zakat.Status.NO_WEALTH)
    check("zero nisab", Zakat.compute(5000.0, 0.0, 0.0, true).status, Zakat.Status.BELOW_NISAB)
    println(if (fail == 0) "RESULT ZakatTest PASS all" else "RESULT ZakatTest FAIL $fail")
}
