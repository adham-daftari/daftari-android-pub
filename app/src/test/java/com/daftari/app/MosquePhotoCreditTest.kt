package com.daftari.app

import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * حارس نسبة صور المساجد — رخصة CC BY-SA بتطلب اسم المؤلف والرخصة ورابط المصدر.
 *
 * يفشل البناء في أربع حالات:
 * 1. صورة مسجد مضمّنة في الحزمة (اسمها يبدأ بـ `mosque_`) ومفيش لها سطر في `assets/mosque/photos.json`.
 * 2. سطر مكتوب عليه `shipped: true` والملف مش موجود في الحزمة.
 * 3. سطر ناقص حقلًا من: العنوان، المؤلف، الرخصة، رابط الرخصة، صفحة المصدر.
 * 4. رخصة مش من عائلة المشاع الإبداعي أو الملك العام.
 */
class MosquePhotoCreditTest {

    private fun mainDir(): File =
        listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
            ?: error("لم أجد مجلد src/main من ${File(".").absolutePath}")

    private fun photos(): JSONObject {
        val f = File(mainDir(), "assets/mosque/photos.json")
        assertTrue("سجل صور المساجد غير موجود: ${f.absolutePath}", f.isFile)
        return JSONObject(f.readText(Charsets.UTF_8))
    }

    private fun items(): List<JSONObject> {
        val arr = photos().optJSONArray("items")
        assertTrue("سجل صور المساجد بلا عناصر", arr != null && arr.length() > 0)
        return (0 until arr!!.length()).map { arr.getJSONObject(it) }
    }

    /**
     * كل ملف صورة مسجد موجود فعلاً في الحزمة. مكانان فقط:
     * `assets/mosque/` (يقبل أي اسم) و`res/drawable-nodpi/mosque_*` (أسماء الموارد بحروف صغيرة وشرطة سفلية فقط).
     */
    private fun shippedFiles(): Set<String> {
        val main = mainDir()
        val out = HashSet<String>()
        File(main, "assets/mosque").listFiles()?.forEach { f ->
            if (f.isFile && f.name != "photos.json" && f.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp")) out.add(f.name)
        }
        for (dir in listOf(File(main, "res/drawable-nodpi"), File(main, "res/drawable"))) {
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.startsWith("mosque_") && f.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp")) out.add(f.name)
            }
        }
        return out
    }

    @Test
    fun everyEntryCarriesFullAttribution() {
        for (e in items()) {
            val id = e.optString("id")
            for (field in listOf("title", "author", "licence", "licenceUrl", "page", "file")) {
                assertTrue("السطر «$id» ناقص الحقل $field", e.optString(field).isNotBlank())
            }
            val page = e.optString("page")
            assertTrue("السطر «$id» رابط مصدره مش من ويكيميديا كومنز: $page", page.startsWith("https://commons.wikimedia.org/"))
        }
    }

    @Test
    fun everyLicenceIsCreativeCommonsOrPublicDomain() {
        for (e in items()) {
            val l = e.optString("licence")
            assertTrue("رخصة غير مقبولة في السطر «${e.optString("id")}»: $l",
                l.startsWith("CC BY") || l == "CC0" || l.startsWith("Public domain") || l.startsWith("CC0"))
        }
    }

    @Test
    fun everyShippedPhotoHasACreditLine() {
        val credited = items().filter { it.optBoolean("shipped") }.map { it.optString("file") }.toSet()
        for (f in shippedFiles()) {
            assertTrue("الصورة $f مضمّنة في الحزمة ومفيش لها سطر نسبة في assets/mosque/photos.json", f in credited)
        }
    }

    @Test
    fun everyCreditedAsShippedPhotoExists() {
        val onDisk = shippedFiles()
        for (e in items()) {
            if (!e.optBoolean("shipped")) continue
            val f = e.optString("file")
            assertTrue("السطر «${e.optString("id")}» بيقول مضمّنة والملف $f مش موجود في الحزمة", f in onDisk)
        }
    }
}
