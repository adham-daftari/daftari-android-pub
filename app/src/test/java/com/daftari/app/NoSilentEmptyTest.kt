package com.daftari.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * حارس ضد رجوع النمط: `catch { emptyList() }` في شاشة بتفسّر الفاضي كـ«مفيش».
 *
 * الفشل والفاضي حالتين مختلفتين. الشاشات دي كانت بتعرض «لا توجد نتائج» أو أصفار
 * لما القراءة نفسها تفشل — والمستخدم يصدّق إن المحتوى ناقص.
 */
class NoSilentEmptyTest {

    private fun src(): File {
        System.getProperty("daftari.src")?.let { if (File(it).isDirectory) return File(it) }
        return listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
            ?: error("مفيش مجلد مصدر")
    }

    private fun f(rel: String) = File(src(), "java/com/daftari/app/$rel")

    private val guarded = listOf(
        "library/SearchAllScreen.kt",
        "tools/CoverageScreen.kt",
        "tools/ReviewersScreen.kt"
    )

    @Test fun noScreenSwallowsFailureIntoAnEmptyList() {
        val bad = guarded.filter {
            f(it).readText().contains("CrashGuard.log(e); emptyList()")
        }
        assertTrue("شاشات بتبلّع الفشل كليستة فاضية: " + bad.joinToString("، "), bad.isEmpty())
    }

    @Test fun eachGuardedScreenOffersAWayForward() {
        val missing = guarded.filter { !f(it).readText().contains("حاول تاني") }
        assertTrue("شاشات من غير طريق بعد الفشل: " + missing.joinToString("، "), missing.isEmpty())
    }
}
