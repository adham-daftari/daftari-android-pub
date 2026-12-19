import com.daftari.app.build.money.MoneyMath
var pass=0; var fail=0
fun check(n:String, ok:Boolean, d:String="") { if(ok){pass++;println("PASS  $n")} else {fail++;println("FAIL  $n  $d")} }
fun main() {
    check("مدخرات صفر: ١٢٠٠ على ١٢ شهر = ١٠٠", MoneyMath.monthlyNeeded(1200.0, 12, 0.0) == 100.0, "${MoneyMath.monthlyNeeded(1200.0,12,0.0)}")
    check("مدخرات ٦٠٠: (١٢٠٠−٦٠٠)/١٢ = ٥٠", MoneyMath.monthlyNeeded(1200.0, 12, 600.0) == 50.0)
    check("مدخرات أكبر من المبلغ = صفر", MoneyMath.monthlyNeeded(1200.0, 12, 2000.0) == 0.0)
    check("مدخرات = المبلغ = صفر", MoneyMath.monthlyNeeded(1200.0, 12, 1200.0) == 0.0)
    check("شهور صفر = المتبقي كله", MoneyMath.monthlyNeeded(1200.0, 0, 200.0) == 1000.0)
    check("شهور سالبة = المتبقي كله", MoneyMath.monthlyNeeded(1200.0, -3, 0.0) == 1200.0)
    check("قسمة على صفر متحصلش", !MoneyMath.monthlyNeeded(1200.0, 0, 0.0).isInfinite())
    check("مبلغ سالب = صفر", MoneyMath.monthlyNeeded(-50.0, 12, 0.0) == 0.0)
    check("مدخرات سالبة بتتعامل صفر", MoneyMath.monthlyNeeded(1200.0, 12, -100.0) == 100.0)
    check("NaN = صفر", MoneyMath.monthlyNeeded(Double.NaN, 12, 0.0) == 0.0)
    check("نصيب: مدخرات ٦٠٠ على بند ١٢٠٠ من ٢٤٠٠ = ٣٠٠", MoneyMath.savedShare(600.0, 1200.0, 2400.0) == 300.0)
    check("نصيب: إجمالي صفر = صفر", MoneyMath.savedShare(600.0, 1200.0, 0.0) == 0.0)
    check("نصيب: مبيتجاوزش المدخرات", MoneyMath.savedShare(600.0, 5000.0, 1000.0) <= 600.0)
    check("تركيب: نصيب ٣٠٠ على بند ١٢٠٠ في ١٢ شهر = ٧٥",
        MoneyMath.monthlyNeeded(1200.0, 12, MoneyMath.savedShare(600.0, 1200.0, 2400.0)) == 75.0)
    println("RESULT pass=$pass fail=$fail")
    if (fail>0) kotlin.system.exitProcess(1)
}
