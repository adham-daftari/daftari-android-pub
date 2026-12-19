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

    @Test
    fun everyDeclaredDependencyIsInSbom() {
        val declared = Regex("""(?:implementation|api|kapt|testImplementation|androidTestImplementation)\s*['"]([^:'"]+):([^:'"]+)""")
            .findAll(buildGradle().readText(Charsets.UTF_8))
            .map { it.groupValues[1] + ":" + it.groupValues[2] }
            .toSet()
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
