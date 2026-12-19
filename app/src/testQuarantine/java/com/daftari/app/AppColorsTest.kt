package com.daftari.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * حارس ألوان الواجهات المبنية بالكود.
 *
 * الواجهات اللي في XML بتقرأ من `res/values/colors.xml`، والواجهات اللي بتتبني بالكوتلن
 * بتقرأ من `AppColors`. الاختبار بيفشل لو لون في الكود ماله مقابل بنفس القيمة في colors.xml،
 * أو لو نفس الاسم بقى له قيمتان — فالملفان ما يقدروش يتفرّقوا مع الوقت.
 */
class AppColorsTest {

    private fun mainDir(): File =
        listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
            ?: error("لم أجد مجلد src/main من ${File(".").absolutePath}")

    private fun codeColors(): Map<String, String> {
        val f = File(mainDir(), "java/com/daftari/app/ui/design/AppColors.kt")
        assertTrue("ملف AppColors غير موجود", f.isFile)
        return Regex("const val (c_[0-9a-f]{6}) = 0xFF([0-9A-F]{6})")
            .findAll(f.readText(Charsets.UTF_8))
            .associate { it.groupValues[1] to it.groupValues[2] }
    }

    private fun xmlColors(): Map<String, String> {
        val f = File(mainDir(), "res/values/colors.xml")
        assertTrue("colors.xml غير موجود", f.isFile)
        return Regex("<color name=\"([^\"]+)\">#(?:FF)?([0-9A-Fa-f]{6})</color>")
            .findAll(f.readText(Charsets.UTF_8))
            .associate { it.groupValues[1] to it.groupValues[2].uppercase() }
    }

    @Test
    fun everyCodeColourHasAnXmlTwin() {
        val code = codeColors()
        val xml = xmlColors()
        assertTrue("AppColors فاضي", code.isNotEmpty())
        val missing = code.keys.filter { it !in xml }
        assertTrue("ألوان في الكود بلا مقابل في colors.xml: " + missing.take(5).joinToString(" ، "), missing.isEmpty())
    }

    @Test
    fun noCodeColourHasTwoValues() {
        val code = codeColors()
        val xml = xmlColors()
        val wrong = code.filter { (k, v) -> xml[k] != null && xml[k] != v }
        assertTrue("لون بنفس الاسم وقيمتين: " + wrong.keys.take(5).joinToString(" ، "), wrong.isEmpty())
    }

    @Test
    fun noHexLeftInKotlin() {
        val root = File(mainDir(), "java")
        val offenders = ArrayList<String>()
        root.walkTopDown().filter { it.isFile && it.extension == "kt" && it.name != "AppColors.kt" }.forEach { f ->
            if (Regex("0xFF[0-9A-Fa-f]{6}").containsMatchIn(f.readText(Charsets.UTF_8))) offenders.add(f.name)
        }
        assertTrue("ملفات فيها لون hex مكتوب مباشرة: " + offenders.take(5).joinToString(" ، "), offenders.isEmpty())
    }
}
