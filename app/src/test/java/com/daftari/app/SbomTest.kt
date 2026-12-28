package com.daftari.app

import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * بند ٧٩ من ملحق ١٢: قائمة مواد البرمجيات (SBOM).
 * يفشل البناء إن دخلت اعتمادية معلنة في build.gradle بلا سطر في SBOM،
 * أو بترخيص يمنع التوزيع، أو بلا سبب استعمال، أو إن نقص ترخيص خط أو أصل.
 */
class SbomTest {

    private fun mainDir(): File {
        val c = listOf(File("src/main"), File("app/src/main"))
        return c.firstOrNull { it.isDirectory } ?: error("لم أجد src/main")
    }

    private fun buildGradle(): File {
        val c = listOf(File("build.gradle"), File("app/build.gradle"))
        return c.firstOrNull { it.isFile } ?: error("لم أجد build.gradle")
    }

    private fun sbom(): JSONObject = JSONObject(
        File(mainDir(), "assets/docs/sbom.json").readText(Charsets.UTF_8)
    )

    /**
     * ٢٨ ديسمبر ٢٠٢٦ — **الحارس كان بيقرا الملف كله بنص حر.**
     *
     * العيب: النمط `(?:implementation|api|kapt|…)\s*['"]([^:'"]+):([^:'"]+)` كان بيلتقط
     * كلمة `kapt` جوّه سطر الپلجن `id 'kotlin-kapt'`، وبعدين يمطّ لحد أول نقطتين في
     * الملف — فأي كومنت جديد فيه «:» كان بيطلّع «اعتمادية» وهمية ويسقّط الاختبار.
     * (وقع فعلًا على كوميت d6aae83).
     *
     * الإصلاح: **سطور الاعتماديات جوه `dependencies { }` بس**، بعد شيل الكومنتات،
     * وبأسماء إعلان معروفة في أول السطر. الكومنتات وسطور الپلجنز ما بتتقريش خالص.
     * الحارس ده أضيق من الأول، مش أوسع.
     */
    private fun declaredDependencyLines(text: String): Set<String> {
        val decl = Regex("""^\s*(implementation|api|compileOnly|runtimeOnly|kapt|ksp|testImplementation|androidTestImplementation|debugImplementation|releaseImplementation)\s*\(?\s*['"]([^:'"]+):([^:'"]+)""")
        val out = LinkedHashSet<String>()
        var depth = 0
        var inside = false
        for (raw in text.lineSequence()) {
            val line = raw.substringBefore("//")
            if (!inside) {
                if (Regex("""^\s*dependencies\s*\{""").containsMatchIn(line)) { inside = true; depth = 1 }
                continue
            }
            depth += line.count { it == '{' } - line.count { it == '}' }
            if (depth <= 0) { inside = false; continue }
            decl.find(line)?.let { m -> out.add(m.groupValues[2] + ":" + m.groupValues[3]) }
        }
        return out
    }

    @Test
    fun dependencyParserIgnoresCommentsAndPlugins() {
        val fake = """
            plugins {
                id 'com.android.application'
                id 'kotlin-kapt'
            }
            android {
                // كومنت فيه نقطتين: وبعده اقتباس 'وشيء'
                splits { abi { include 'arm64-v8a' } }
            }
            dependencies {
                // implementation 'comment:not-a-dep:1.0'
                implementation 'com.example:real:1.0'
                kapt "androidx.room:room-compiler:2.5.2"
            }
        """.trimIndent()
        val got = declaredDependencyLines(fake)
        assertTrue("لازم يقرا الاعتماديات الحقيقية بس، طلع: " + got, got == setOf("com.example:real", "androidx.room:room-compiler"))
    }

    @Test
    fun everyDeclaredDependencyIsInSbom() {
        val declared = declaredDependencyLines(buildGradle().readText(Charsets.UTF_8))
        val arr = sbom().getJSONArray("dependencies")
        val listed = (0 until arr.length()).map {
            val o = arr.getJSONObject(it); o.getString("group") + ":" + o.getString("artifact")
        }.toSet()
        val missing = declared.filter { it !in listed }
        assertTrue("اعتماديات معلنة وليست في SBOM: " + missing.joinToString("، "), missing.isEmpty())
    }

    @Test
    fun noForbiddenOrMissingLicences() {
        val js = sbom()
        val forbidden = js.getJSONArray("forbidden_licences").let { a -> (0 until a.length()).map { a.getString(it) } }
        val arr = js.getJSONArray("dependencies")
        val problems = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = o.optString("group") + ":" + o.optString("artifact")
            val lic = o.optString("licence")
            if (lic.isBlank()) problems.add("$id: بلا ترخيص")
            else if (lic in forbidden) problems.add("$id: ترخيص يمنع التوزيع ($lic)")
            if (o.optString("purpose").isBlank()) problems.add("$id: بلا سبب استعمال")
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun everyFontIsLicensed() {
        val arr = sbom().getJSONArray("fonts")
        assertTrue("لا خطوط في SBOM", arr.length() > 0)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            assertTrue("خط بلا ترخيص: " + o.optString("name"), o.optString("licence").isNotBlank())
            assertTrue("خط بلا مصدر: " + o.optString("name"), o.optString("source").isNotBlank())
        }
    }

    @Test
    fun noAnalyticsOrAiLibraries() {
        val banned = listOf("firebase", "crashlytics", "analytics", "facebook", "appsflyer", "adjust",
            "tensorflow", "mlkit", "ml-kit", "onnx", "pytorch", "tflite")
        val arr = sbom().getJSONArray("dependencies")
        val hits = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val id = (o.optString("group") + ":" + o.optString("artifact")).lowercase()
            if (banned.any { id.contains(it) }) hits.add(id)
        }
        assertTrue("مكتبات تتبع أو ذكاء اصطناعي ممنوعة: " + hits.joinToString("، "), hits.isEmpty())
    }
}
