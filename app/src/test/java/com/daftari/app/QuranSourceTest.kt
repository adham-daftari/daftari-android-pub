package com.daftari.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.test.core.app.ApplicationProvider
import android.database.sqlite.SQLiteDatabase
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

/**
 * حارس نص القرآن.
 *
 * السبب: `quran.db` كان مصدره غير موثّق (مستخرج من APK)، وأي تغيير في حرف من النص
 * أو في الترقيم ماكانش فيه حاجة تمسكه. النص اتبنى من Tanzil.net (CC BY 3.0) في ١٢ ديسمبر ٢٠٢٦،
 * والاختبار ده بيثبّت: العدد، والتقسيم، وبصمة النص كله، وحدود السور، وملف التوثيق ورخصته.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class QuranSourceTest {

    private fun mainDir(): File =
        listOf(File("src/main"), File("app/src/main")).firstOrNull { it.isDirectory }
            ?: error("لم أجد مجلد src/main من ${File(".").absolutePath}")

    private fun db() = SQLiteDatabase.openDatabase(File(mainDir(), "assets/quran.db").absolutePath, null, SQLiteDatabase.OPEN_READONLY)

    @Test
    fun countsAreExact() {
        val c = db()
        try {
            c.rawQuery("select count(*), count(distinct sura) from ayahs", null).use { r ->
                r.moveToFirst()
                assertEquals("عدد الآيات", 6236, r.getInt(0))
                assertEquals("عدد السور", 114, r.getInt(1))
            }
            c.rawQuery("select count(*) from ayahs where text is null or trim(text) = ''", null).use { r ->
                r.moveToFirst(); assertEquals("آيات فارغة", 0, r.getInt(0))
            }
            c.rawQuery("select count(*) from ayahs where search is null or trim(search) = ''", null).use { r ->
                r.moveToFirst(); assertEquals("مفاتيح بحث فارغة", 0, r.getInt(0))
            }
        } finally { c.close() }
    }

    @Test
    fun surahBoundariesAreIntact() {
        val c = db()
        try {
            fun one(q: String): String = c.rawQuery(q, null).use { r -> if (r.moveToFirst()) r.getString(0) else "" }
            assertTrue("1:1 لازم تكون البسملة", one("select text from ayahs where sura=1 and ayah=1").contains("بِسْمِ"))
            // ٢٣ ديسمبر ٢٠٢٦ — **التست كان بيقفل العيب مش بيحرسه.** كان بيفرض إن ٢:١
            // «بلا بسملة»، وده كان تعديل على النص المنشور (١١٢ آية). النص ردّ زي مصدر
            // تنزيل بالحرف، فالتست بقى بيفرض **وجود** البسملة — والفصل في العرض بس.
            // المقارنة بالبسملة اللي في القاعدة نفسها (١:١) مش بنص مكتوب هنا — النص
            // القرآني ما بيتكتبش بالإيد، وحرف واحد مختلف في المصدر بيكسر التست بلا سبب.
            val basmala = one("select text from ayahs where sura=1 and ayah=1")
            assertTrue("2:1 لازم تبدأ بالبسملة زي المصدر (١:١)", one("select text from ayahs where sura=2 and ayah=1").startsWith(basmala))
            assertTrue("2:1 لازم تحتوي الحروف المقطعة بعد البسملة", one("select text from ayahs where sura=2 and ayah=1").contains("الٓمٓ"))
            assertTrue("9:1 لازم تبدأ ببراءة", one("select text from ayahs where sura=9 and ayah=1").startsWith("بَرَ"))
            assertEquals("آيات البقرة", "286", one("select count(*) from ayahs where sura=2"))
            assertEquals("آيات الكهف", "110", one("select count(*) from ayahs where sura=18"))
            assertEquals("آيات الناس", "6", one("select count(*) from ayahs where sura=114"))
            assertTrue("27:30 لازم تحتوي البسملة داخل الآية", one("select text from ayahs where sura=27 and ayah=30").contains("بِسْمِ"))
        } finally { c.close() }
    }

    /** بصمة النص كله: أي حرف يتغيّر يكسر الاختبار. */
    @Test
    fun textFingerprintIsStable() {
        val sb = StringBuilder()
        val c = db()
        try {
            c.rawQuery("select text from ayahs order by sura, ayah", null).use { r ->
                while (r.moveToNext()) { sb.append(r.getString(0)); sb.append('\n') }
            }
        } finally { c.close() }
        val sha = MessageDigest.getInstance("SHA-256").digest(sb.toString().trimEnd('\n').toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val doc = JSONObject(File(mainDir(), "assets/docs/quran_source.json").readText(Charsets.UTF_8))
        assertEquals("بصمة نص القرآن اتغيّرت — راجع quran_source.json", doc.getString("text_sha256"), sha)
    }

    @Test
    fun sourceIsDocumentedWithItsLicence() {
        val f = File(mainDir(), "assets/docs/quran_source.json")
        assertTrue("ملف توثيق مصدر القرآن غير موجود", f.isFile)
        val doc = JSONObject(f.readText(Charsets.UTF_8))
        assertTrue("المصدر لازم يكون Tanzil", doc.getString("source_url").contains("tanzil.net"))
        assertTrue("الرخصة لازم تكون مكتوبة", doc.getString("licence").contains("CC BY 3.0"))
        assertTrue("نص النسبة لازم يكون موجود", doc.getString("attribution").contains("Tanzil"))
        assertEquals("العدد في التوثيق", 6236, doc.getJSONObject("counts").getInt("ayahs"))
        assertEquals("عدد السور في التوثيق", 114, doc.getJSONObject("counts").getInt("suras"))
    }
}
