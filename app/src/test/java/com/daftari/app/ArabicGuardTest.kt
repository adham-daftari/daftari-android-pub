package com.daftari.app

import com.daftari.app.text.ArabicGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * بند ٧٥ من ملحق ١٢: حارس اللغة العربية.
 * يفحص نصوص الحزمة الحقيقية، ويثبت أن كل قاعدة تفشل عند المخالفة، ويكتب تقريرًا للمراجع.
 */
class ArabicGuardTest {

    private fun mainDir(): File {
        val c = listOf(File("src/main"), File("app/src/main"))
        return c.firstOrNull { it.isDirectory } ?: error("لم أجد src/main")
    }

    @Test
    fun rulesFireOnFixtures() {
        assertEquals(1, ArabicGuard.scanText("نص\uFFFDتالف", "f").count { it.rule.contains("U+FFFD") })
        assertEquals(1, ArabicGuard.scanText("نص\u200Bمخفي", "f").count { it.rule.contains("مسافة شاذة") })
        assertEquals(1, ArabicGuard.scanText("نص\uFDFAقديم", "f").count { it.rule.contains("شكل عرض") })
        assertEquals(1, ArabicGuard.scanText("مسافة  مزدوجة", "f").count { it.rule.contains("مزدوجة") })
        assertTrue(ArabicGuard.scanText("تطويـــل", "f").any { it.rule.contains("تطويل") })
        assertEquals(1, ArabicGuard.scanText("إنشاء الله", "f").count { it.rule.contains("إن شاء الله") })
        assertEquals(0, ArabicGuard.scanText("نص عربي سليم بلا مشاكل.", "f").size)
    }

    @Test
    fun shippedStringsHaveNoHardErrors() {
        val main = mainDir()
        val findings = ArrayList<ArabicGuard.Finding>()
        var files = 0
        val values = (File(main, "res").listFiles() ?: emptyArray()).filter { it.isDirectory && it.name.startsWith("values") }
        for (dir in values) {
            val xml = File(dir, "strings.xml")
            if (xml.isFile) { findings.addAll(ArabicGuard.scanXml(xml)); files++ }
        }
        for (rel in listOf("assets/review/reviewers.json", "assets/review/materials.json", "assets/design/asset_registry.json")) {
            val f = File(main, rel)
            if (f.isFile) { findings.addAll(ArabicGuard.scanFile(f)); files++ }
        }
        val report = ArabicGuard.report(findings, files)
        val out = File(System.getProperty("java.io.tmpdir"), "arabic-guard-report.txt")
        out.writeText(report, Charsets.UTF_8)
        val errors = findings.filter { it.severity == "ERROR" }
        assertTrue(
            "حارس اللغة وجد أخطاء توقف البناء (التقرير: ${out.absolutePath}):\n" +
                errors.take(20).joinToString("\n") { it.file + ":" + it.line + " — " + it.rule },
            errors.isEmpty()
        )
        assertTrue("لم يُفحص أي ملف", files > 0)
    }
}
