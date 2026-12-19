package com.daftari.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * المسح العكسي اللي كان بيتعمل باليد، بقى اختبار: أي إعداد في `Prefs.kt` بيتقرأ في التطبيق
 * لازم يكون فيه مكان في `app/src/main` بيكتبه. إعداد بيتقرأ ومفيش حاجة بتغيّره = ميزة المستخدم
 * شايف أثرها ومش لاقي مفتاحها — وده بالظبط اللي حصل مع reduceMotion وpowerSaving وtouchFx
 * وmeshTilt وjamaahBeforeMin (docs/vanished-features.md).
 *
 * الاستثناءات المسموحة محدودة ومكتوب سببها: مفاتيح ترحيل من إصدار قديم (النسخة الجديدة مابتكتبهاش
 * لكنها بتقراها مرة واحدة عشان تنقل بيانات المستخدم القديمة).
 */
class PrefsReachabilityTest {

    private val appDir = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
    private val prefsFile = File(appDir, "java/com/daftari/app/data/Prefs.kt")
    private val sources: List<File> = File(appDir, "java").walkTopDown()
        .filter { it.isFile && it.extension == "kt" && it.name != "Prefs.kt" }
        .toList()

    /** أسباب مسموحة: مفتاح بيتقرأ للترحيل فقط. أي إضافة هنا لازم تكون بسبب مكتوب. */
    private val legacyOnly = mapOf(
        "khatmaStart" to "ترحيل ختمة الإصدار الأول في HifzStore.migrateLegacyKhatma",
        "khatmaDone" to "ترحيل ختمة الإصدار الأول في HifzStore.migrateLegacyKhatma"
    )

    @Test
    fun everyPrefThatIsReadHasSomewhereThatWritesIt() {
        val text = prefsFile.readText(Charsets.UTF_8)
        val props = Regex("^\\s*var (\\w+)", RegexOption.MULTILINE).findAll(text).map { it.groupValues[1] }.toList()
        assertTrue("مقدرتش أقرأ خصائص Prefs", props.size > 50)

        val bodies = sources.associateWith { it.readText(Charsets.UTF_8) }
        val orphanReads = ArrayList<String>()

        for (pr in props) {
            if (legacyOnly.containsKey(pr)) continue
            var reads = 0
            var writes = 0
            for ((_, body) in bodies) {
                reads += Regex("\\." + pr + "\\b(?!\\s*=[^=])").findAll(body).count()
                writes += Regex("\\." + pr + "\\s*(?:=[^=]|\\+=|-=)").findAll(body).count()
            }
            if (reads > 0 && writes == 0) orphanReads.add("$pr (قراءات: $reads)")
        }

        assertTrue(
            "إعدادات بتتقرأ ومفيش أي مكان في التطبيق بيغيّرها — ميزة بلا مفتاح:\n" +
                orphanReads.joinToString("\n"),
            orphanReads.isEmpty()
        )
    }

    @Test
    fun everyPrefThatIsWrittenIsReadSomewhere() {
        val text = prefsFile.readText(Charsets.UTF_8)
        val props = Regex("^\\s*var (\\w+)", RegexOption.MULTILINE).findAll(text).map { it.groupValues[1] }.toList()
        val bodies = sources.map { it.readText(Charsets.UTF_8) }
        val deadSwitches = ArrayList<String>()
        for (pr in props) {
            var reads = 0
            var writes = 0
            for (body in bodies) {
                reads += Regex("\\." + pr + "\\b(?!\\s*=[^=])").findAll(body).count()
                writes += Regex("\\." + pr + "\\s*(?:=[^=]|\\+=|-=)").findAll(body).count()
            }
            if (writes > 0 && reads == 0) deadSwitches.add("$pr (كتابات: $writes)")
        }
        assertTrue("مفاتيح بتتكتب ومحدش بيقراها — زر بلا أثر:\n" + deadSwitches.joinToString("\n"), deadSwitches.isEmpty())
    }

    /** الاستثناءات نفسها لازم تفضل حقيقية: لو المفتاح اتشال، السطر هنا يبقى كلام قديم. */
    @Test
    fun legacyExceptionsStillExistAndAreStillRead() {
        val text = prefsFile.readText(Charsets.UTF_8)
        for (k in legacyOnly.keys) {
            assertTrue("استثناء قديم لمفتاح مش موجود: $k", text.contains("var $k"))
        }
        val hifz = File(appDir, "java/com/daftari/app/hifz/HifzStore.kt").readText(Charsets.UTF_8)
        assertTrue("ترحيل الختمة القديمة مش موجود — الاستثناء بقى بلا سبب", hifz.contains("migrateLegacyKhatma"))
    }
}
