package com.daftari.app.build

import com.daftari.app.build.dhikr.DhikrMath
import com.daftari.app.build.pray.PrayMath
import java.time.LocalDate

/**
 * مشغّل الحساب الصافي — **مستقل تمامًا عن أندرويد**.
 *
 * التشغيل:
 * ```
 * kotlinc app/src/main/java/com/daftari/app/build/pray/PrayMath.kt \
 *         app/src/main/java/com/daftari/app/build/dhikr/DhikrMath.kt \
 *         tools/verify/VerifyPure.kt -include-runtime -d /tmp/v.jar
 * java -jar /tmp/v.jar
 * ```
 * كل سطر بيطبع: الحالة · المتوقع · الفعلي · PASS/FAIL، وفي الآخر الإجمالي.
 * **المتوقع محسوب بالإيد**، وطريقة الحساب مكتوبة جنب كل حالة — عشان لو فشلت نعرف
 * غلط في الكود ولا في التوقع.
 */
private var pass = 0
private var fail = 0

private fun check(label: String, expected: Any?, actual: Any?, why: String) {
    val ok = expected == actual
    if (ok) pass++ else fail++
    println((if (ok) "PASS" else "FAIL") + " | " + label + " | متوقع=" + expected + " فعلي=" + actual + " | " + why)
}

fun main() {
    // ---------- PrayMath.gaps ----------
    // ١) نافذة 09:00–12:00 (540–720)، مشغول 10:00–11:00 (600–660) → فاضي 60 دقيقة قبل و60 بعده.
    check(
        "gaps: مشغول ساعة في نص النافذة",
        listOf(540 to 600, 660 to 720),
        PrayMath.gaps(listOf(600 to 660), 540, 720),
        "540–600 = 60د · 660–720 = 60د · الاتنين ≥10"
    )
    // ٢) مشغول من أول النافذة (540–560) وبعدين (700–760) → الفاضي الوحيد 560–700 = 140د.
    check(
        "gaps: مشغول من أول النافذة",
        listOf(560 to 700),
        PrayMath.gaps(listOf(540 to 560, 700 to 760), 540, 720),
        "560→700 = 140د، والباقي بره النافذة"
    )
    // ٣) مشغول (500–700) بيغطي أول النافذة → الفاضي 700–720 = 20د.
    check(
        "gaps: مشغول بيغطي البداية",
        listOf(700 to 720),
        PrayMath.gaps(listOf(500 to 700), 540, 720),
        "720−700 = 20د ≥10"
    )
    // ٤) مشغول (560–712) → (540–560)=20د تفضل، و(712–720)=8د تتشال (أقل من 10).
    check(
        "gaps: المقاطع الأقل من 10 دقايق تتشال",
        listOf(540 to 560),
        PrayMath.gaps(listOf(560 to 712), 540, 720),
        "8د < 10 → مستبعدة"
    )

    // ---------- PrayMath.streakDays ----------
    val today = LocalDate.of(2026, 6, 21)
    check(
        "streakDays: 3 أيام ورا بعض بدون سماح",
        3,
        PrayMath.streakDays(setOf("2026-06-21", "2026-06-20", "2026-06-19"), today, 0),
        "21✓ 20✓ 19✓ 18✗ → 3"
    )
    check(
        "streakDays: يوم غايب في النص مع سماح يوم",
        3,
        PrayMath.streakDays(setOf("2026-06-21", "2026-06-20", "2026-06-18"), today, 1),
        "21✓1 · 20✓2 · 19✗(سماح1) · 18✓3 · 17✗(السماح خلص) → 3"
    )
    check(
        "streakDays: غيابين ورا بعض بسماح يوم",
        1,
        PrayMath.streakDays(setOf("2026-06-21", "2026-06-18"), today, 1),
        "21✓1 · 20✗(سماح1) · 19✗(مفيش سماح) → 1"
    )

    // ---------- PrayMath.streakOrPaused ----------
    check(
        "streakOrPaused: يوم عذر بيحفظ السلسلة",
        3,
        PrayMath.streakOrPaused(setOf("2026-06-21", "2026-06-19"), { it == LocalDate.of(2026, 6, 20) }, today),
        "21✓ 20(عذر)✓ 19✓ 18✗ → 3"
    )

    // ---------- PrayMath.episodeIndex ----------
    check("episodeIndex: أول يوم في السنة", 0, PrayMath.episodeIndex(1, 365), "1−1 = 0")
    check("episodeIndex: آخر يوم", 364, PrayMath.episodeIndex(365, 365), "365−1 = 364")
    check("episodeIndex: محتوى ناقص", null, PrayMath.episodeIndex(200, 100), "100 < 365 → null")
    check("episodeIndex: سنة كبيسة (366)", 364, PrayMath.episodeIndex(366, 365), "365 مقصوصة لـ364")

    // ---------- DhikrMath.ashrNight ----------
    check("ashrNight: 20 رمضان (لسه برّه العشر)", 0, DhikrMath.ashrNight(9, 20), "20 < 21 → 0")
    check("ashrNight: أول ليلة", 21, DhikrMath.ashrNight(9, 21), "21 داخل 21..30")
    check("ashrNight: آخر ليلة", 30, DhikrMath.ashrNight(9, 30), "30 داخل 21..30")
    check("ashrNight: شوال", 0, DhikrMath.ashrNight(10, 1), "الشهر 10 مش 9")

    // ---------- DhikrMath.ashrProgress ----------
    check("ashrProgress: صفر", 0.0f, DhikrMath.ashrProgress(0), "0/40")
    check("ashrProgress: نص", 0.5f, DhikrMath.ashrProgress(20), "20/40")
    check("ashrProgress: كامل", 1.0f, DhikrMath.ashrProgress(40), "40/40")
    check("ashrProgress: فوق السقف", 1.0f, DhikrMath.ashrProgress(50), "50/40 مقصوصة لـ1")

    println()
    println("TOTAL " + (pass + fail) + " | PASS " + pass + " | FAIL " + fail)
    if (fail > 0) kotlin.system.exitProcess(1)
}
