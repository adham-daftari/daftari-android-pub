package com.daftari.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * SYS-49 — عناصر بلا نص ظاهر لازم يكون لها وصف وظيفي.
 *
 * قاعدة ١: كل ImageView/ImageButton لازم يحدد contentDescription —
 *   إما وصف وظيفي، أو null لو الصورة زخرفية (فتخرج من قارئ الشاشة).
 * قاعدة ٢: أي زرار نصه رمز (✕ · ↑ · ☑ · !) لازم يكون له contentDescription،
 *   لأن قارئ الشاشة بيقرا الرمز أو مفيش.
 */
class A11yIconTest {

    private fun src(): File {
        System.getProperty("daftari.src")?.let { if (File(it).isDirectory) return File(it) }
        return listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
            ?: error("مفيش مجلد مصدر")
    }

    private fun ktFiles(): List<File> =
        File(src(), "java/com/daftari/app").walkTopDown().filter { it.extension == "kt" }.toList()

    @Test fun everyIconViewHasADescription() {
        val bad = mutableListOf<String>()
        val create = Regex("""\b(ImageView|ImageButton)\s*\(""")
        for (f in ktFiles()) {
            val lines = f.readLines()
            lines.forEachIndexed { i, l ->
                if (create.containsMatchIn(l) && !l.contains("contentDescription")) {
                    val window = lines.subList(maxOf(0, i - 4), minOf(i + 9, lines.size)).joinToString("\n")
                    val described = window.contains("contentDescription") || window.contains("importantForAccessibility")
                    if (!described) bad.add("${f.name}:${i + 1}")
                }
            }
        }
        assertTrue("صور بلا contentDescription: " + bad.joinToString("، "), bad.isEmpty())
    }

    @Test fun knownGlyphButtonsHaveADescription() {
        val cases = listOf(
            "ui/tasks/TasksFragment.kt" to "tvTodoCheck.contentDescription",
            "ui/tasks/TasksFragment.kt" to "tvTodoDel.contentDescription",
            "quran/SuraReaderFragment.kt" to "tvBookmark.contentDescription",
            "fatawa/Fatawa.kt" to "contentDescription = \"مصدر الفتوى والتوثيق\"",
            "build/sys/SysBatch2.kt" to "contentDescription = \"تحريك لأعلى\"",
            "build/sys/SysBatch2.kt" to "contentDescription = \"تحريك لأسفل\"",
            "blk2/family/Ledger.kt" to "contentDescription = \"حذف البند\"",
            "blk2/family/Library.kt" to "contentDescription = \"حذف التصنيف\"",
            "blk2/pray/P22Qada.kt" to "إنقاص فائتة",
            "blk2/pray/P22Qada.kt" to "إضافة فائتة",
            "build/blk4/B4Live5.kt" to "B4.circle(c, \"›\", 34).apply { contentDescription = null }"
        )
        // ١٩ ديسمبر ٢٠٢٦: حالة B4Wired3 «◉» اتشالت — الملف مافيهوش «◉» ولا أي نداء circle
        // بعد إعادة كتابة الشاشة، فالمتوقع كان بقايا كود اتمسح. اختبار على حاجة مش موجودة
        // بيفضل أحمر من غير ما يحمي حاجة.
        val root = File(src(), "java/com/daftari/app")
        val missing = cases.filter { (f, needle) -> !File(root, f).readText().contains(needle) }
            .map { it.first + " → " + it.second }
        assertTrue("أزرار برمز رجع عنها الوصف: " + missing.joinToString("، "), missing.isEmpty())
    }
}
