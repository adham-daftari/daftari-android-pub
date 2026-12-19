package com.daftari.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * بند ٧٦ من ملحق ١٢: سجل الأصول البصرية.
 * يفشل البناء إن دخلت الحزمة أي أيقونة أو زخرفة أو خط أو ملف تصميم بلا سجل،
 * أو إن كان السجل ناقص حقلًا، أو إن لم يكن فيه إقرار خلوّه من ذوات الأرواح.
 */
class AssetRegistryTest {

    private fun mainDir(): File {
        val candidates = listOf(File("src/main"), File("app/src/main"))
        return candidates.firstOrNull { it.isDirectory }
            ?: error("لم أجد مجلد src/main من ${File(".").absolutePath}")
    }

    private fun registryText(): String {
        val f = File(mainDir(), "assets/design/asset_registry.json")
        assertTrue("سجل الأصول غير موجود: ${f.absolutePath}", f.isFile)
        return f.readText(Charsets.UTF_8)
    }

    /** يستخرج كل كائن سجل كخريطة حقل ← قيمة. */
    private fun entries(text: String): List<Map<String, String>> {
        val out = ArrayList<Map<String, String>>()
        for (block in text.split('{')) {
            if (!block.contains("\"file\"")) continue
            val m = HashMap<String, String>()
            for (field in listOf("file", "kind", "source", "licence", "designer", "no_living_beings")) {
                val re = Regex("\"" + field + "\"\\s*:\\s*(\"([^\"]*)\"|true|false)")
                val hit = re.find(block) ?: continue
                m[field] = hit.groupValues[2].ifEmpty { hit.groupValues[1] }
            }
            if (m.containsKey("file")) out.add(m)
        }
        return out
    }

    private fun visualAssets(): List<String> {
        val main = mainDir()
        val files = ArrayList<String>()
        fun scan(dir: File, prefix: String, recursive: Boolean) {
            val kids = dir.listFiles() ?: return
            for (k in kids) {
                if (k.isDirectory) { if (recursive) scan(k, "$prefix${k.name}/", true) } else {
                    files.add(prefix + k.name)
                }
            }
        }
        scan(File(main, "res/font"), "res/font/", false)
        (File(main, "res").listFiles() ?: emptyArray()).filter { it.isDirectory && it.name.startsWith("drawable") }
            .forEach { scan(it, "res/${it.name}/", false) }
        (File(main, "res").listFiles() ?: emptyArray()).filter { it.isDirectory && it.name.startsWith("mipmap") }
            .forEach { scan(it, "res/${it.name}/", false) }
        scan(File(main, "assets/design"), "assets/design/", false)
        return files.filter { it != "assets/design/asset_registry.json" }.sorted()
    }

    @Test
    fun everyVisualAssetIsRegistered() {
        val entries = entries(registryText())
        val registered = entries.map { it["file"]!! }.toSet()
        val missing = visualAssets().filter { it !in registered }
        assertTrue(
            "أصول بصرية بلا سجل في asset_registry.json: " + missing.joinToString(" ، "),
            missing.isEmpty()
        )
    }

    @Test
    fun everyEntryIsCompleteAndClean() {
        val entries = entries(registryText())
        val problems = ArrayList<String>()
        for (e in entries) {
            for (f in listOf("file", "kind", "source", "licence", "designer")) {
                if (e[f].isNullOrBlank()) problems.add("${e["file"]}: حقل «$f» ناقص")
            }
            if (e["no_living_beings"] != "true") problems.add("${e["file"]}: بلا إقرار خلوّه من ذوات الأرواح")
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun noOrphanEntries() {
        val entries = entries(registryText())
        val onDisk = visualAssets().toSet()
        val orphans = entries.map { it["file"]!! }.filter { it !in onDisk }
        assertTrue("سجلات لأصول غير موجودة في الحزمة: " + orphans.joinToString(" ، "), orphans.isEmpty())
    }
}
