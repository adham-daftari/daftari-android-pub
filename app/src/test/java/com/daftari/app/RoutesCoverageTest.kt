package com.daftari.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * كل شاشة مبنية لازم يكون لها مسار في Routes — الشاشة اللي مالهاش مسار
 * موجودة في الكود ومحدش يقدر يوصلها (ده اللي حصل مع ٤٩ شاشة في build/).
 * الاختبار بيقرا المصدر نص، مش بيعتمد على الـAPK.
 */
class RoutesCoverageTest {

    private fun src(): File {
        val override = System.getProperty("daftari.src")
        if (override != null && File(override).isDirectory) return File(override)
        return listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
            ?: error("مفيش مجلد مصدر")
    }

    private fun routesText(): String =
        File(src(), "java/com/daftari/app/ui/doors/Routes.kt").readText()

    /** أسماء كل الأصناف اللي بترث Fragment في مجلدات الدفعات. */
    private fun batchScreens(): List<String> {
        val dirs = listOf("build/sys", "build/money", "build/quran")
        val re = Regex("^class (\\w+) : Fragment\\(\\)", RegexOption.MULTILINE)
        return dirs.flatMap { d ->
            val dir = File(src(), "java/com/daftari/app/$d")
            if (!dir.isDirectory) emptyList()
            else dir.listFiles { f -> f.extension == "kt" }!!.sortedBy { it.name }
                .flatMap { re.findAll(it.readText()).map { m -> m.groupValues[1] } }
        }
    }

    @Test fun everyBatchScreenHasARoute() {
        val routes = routesText()
        val missing = batchScreens().filter { !routes.contains("\"$it\" -> ") }
        assertTrue("شاشات مالهاش مسار في Routes.open: " + missing.joinToString("، "), missing.isEmpty())
    }

    @Test fun everyRouteCaseHasALabel() {
        val routes = routesText()
        val labels = routes.substringAfter("val labels: Map<String, String> = mapOf(", "")
            .substringBefore("\n    )")
        val ids = Regex("\"(\\w+)\" -> ").findAll(routes.substringAfter("fun open(id: String)"))
            .map { it.groupValues[1] }.toSet()
        val missing = ids.filter { !labels.contains("\"$it\" to ") }
        assertTrue("مسارات بلا اسم معروض: " + missing.joinToString("، "), missing.isEmpty())
    }
}
