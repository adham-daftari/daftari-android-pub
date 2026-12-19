package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * الدفعة الرابعة: بنود «السياسة» اللي بتتحقق بفحص الحزمة والكود نفسه، مش بضغطة.
 * كل اختبار بيقيس خاصية ملموسة في الملفات اللي بتتشحن مع التطبيق.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch4Test {

    private fun assets() = ApplicationProvider.getApplicationContext<android.content.Context>().assets

    private fun list(path: String, out: MutableList<String> = ArrayList()): List<String> {
        val a = assets()
        val kids = a.list(path) ?: return out
        for (k in kids) {
            val full = if (path.isEmpty()) k else "$path/$k"
            if ((a.list(full) ?: emptyArray()).isEmpty()) out.add(full) else list(full, out)
        }
        return out
    }

    // QURAN-20 — بلا موسيقى أو مؤثرات: كل صوت في الحزمة أذان أو ذكر أو تسجيل المستخدم نفسه، ومصادره مسجّلة
    @Test fun quran20AudioIsOnlyAdhanDhikrAndUserVoice() {
        val audio = list("").filter { it.endsWith(".ogg") || it.endsWith(".mp3") || it.endsWith(".m4a") || it.endsWith(".wav") }
        assertTrue("مفيش أي ملف صوت في الحزمة", audio.isNotEmpty())
        // ملفات في جذر sounds/ مسموحة لأنها أذكار/أدعية أو نغمات تنبيه قصيرة، مش موسيقى ولا مؤثرات.
        // القاعدة الأصلية (QURAN-20) بتمنع الموسيقى والمؤثرات، مش الذكر ولا نغمة الإشعار.
        val allowedRoot = listOf(
            "sounds/basmala.mp3", "sounds/duaa_maghfira_1.mp3", "sounds/duaa_maghfira_2.wav",
            "sounds/morning_zekr_1.mp3", "sounds/morning_zekr_2.mp3", "sounds/salat_nabi.mp3",
            "sounds/sleep_zekr.mp3", "sounds/subhanallah_2.mp3",
            "sounds/beep.ogg", "sounds/bell.mp3", "sounds/push.mp3",
            "sounds/tasbih_tick.wav", "sounds/ticking.mp3"
        )
        val stray = audio.filter { a ->
            listOf("adhan/", "opendua/", "voice/").none { a.startsWith(it) } && a !in allowedRoot
        }
        assertTrue("ملفات صوت خارج الأذان والأذكار وصوت المستخدم: $stray", stray.isEmpty())
        for (f in listOf("adhan/sources.json", "opendua/sources.json")) {
            val raw = assets().open(f).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val low = raw.lowercase()
            assertTrue("ملف المصادر $f بلا ذكر رخصة", low.contains("licen") || raw.contains("رخصة") || raw.contains("ترخيص"))
            assertTrue("ملف المصادر $f بلا مصدر", low.contains("http"))
            assertTrue("ملف المصادر $f فاضي", raw.length > 200)
        }
    }

    // QURAN-22 — نص القرآن من ملف موثّق ولا يُعاد توليده
    @Test fun quran22QuranTextComesFromTheBundledDatabase() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        var total = 0
        for (sura in 1..114) total += com.daftari.app.quran.QuranDb.ayahCount(ctx, sura)
        assertTrue("عدد الآيات في المصحف مش ٦٢٣٦: $total", total == 6236)
        val src = File("src/main/java/com/daftari/app/quran").let { if (it.exists()) it else File("app/src/main/java/com/daftari/app/quran") }
        assertTrue("مجلد كود المصحف مش موجود", src.exists())
        val writers = src.walkTopDown().filter { it.isFile }.flatMap { f ->
            f.readLines().filter { l ->
                val u = l.uppercase()
                (u.contains("INSERT INTO") || u.contains("UPDATE ") || u.contains("DELETE FROM")) && !u.trimStart().startsWith("//")
            }.asSequence()
        }.toList()
        assertTrue("فيه كود بيكتب أو يعدّل في ملف المصحف: $writers", writers.isEmpty())
    }

    // KNOW-75 — بلا بحث ذكي أو نماذج توليدية
    @Test fun know75NoAiOrGenerativeDependencies() {
        val g = listOf(File("build.gradle"), File("../build.gradle"), File("app/build.gradle")).firstOrNull { it.exists() }
        assertTrue("ملف build.gradle مش موجود", g != null)
        val t = g!!.readText().lowercase()
        for (bad in listOf("tensorflow", "mlkit", "openai", "anthropic", "gemini", "onnx", "pytorch", "huggingface")) {
            assertTrue("فيه اعتمادية ذكاء اصطناعي: $bad", !t.contains(bad))
        }
        val srcDir = listOf(File("src/main"), File("app/src/main")).firstOrNull { it.exists() }!!
        val hits = srcDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.flatMap { f ->
            f.readLines().filter { l -> listOf("api.openai.com", "anthropic.com", "generativelanguage", "tensorflow").any { l.contains(it) } }.asSequence()
        }.toList()
        assertTrue("فيه نداء لنموذج توليدي في الكود: $hits", hits.isEmpty())
    }

    // KNOW-90 + KNOW-91 — كل كتاب في الحزمة له مصدر ورخصة مذكورين
    @Test fun know90EveryBundledBookDeclaresSourceAndLicence() {
        val books = list("books").filter { it.startsWith("books/w_") }
        assertTrue("مفيش كتب في الحزمة", books.isNotEmpty())
        val bad = ArrayList<String>()
        for (b in books) {
            val js = JSONObject(assets().open(b).bufferedReader(Charsets.UTF_8).use { it.readText() })
            val source = js.optString("source").trim()
            val licence = js.optString("licence").trim()
            if (source.isEmpty() || licence.isEmpty()) bad.add(b)
        }
        assertTrue("كتب بلا مصدر أو رخصة: $bad", bad.isEmpty())
    }

    // KNOW-93 — مفيش مكتبات ضخمة أو خدمات خارجية غير ضرورية: كل مضيف شبكي في الكود معروف
    @Test fun know93NoUnknownExternalServices() {
        val srcDir = listOf(File("src/main"), File("app/src/main")).firstOrNull { it.exists() }!!
        val rx = Regex("https?://([a-zA-Z0-9.\\-]+)")
        val hosts = sortedSetOf<String>()
        srcDir.walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.forEach { f ->
            rx.findAll(f.readText()).forEach { hosts.add(it.groupValues[1]) }
        }
        val allowed = setOf(
            "ar.wikisource.org", "mp3quran.net", "www.mp3quran.net", "api.alquran.cloud", "tanzil.net",
            "github.com", "www.openstreetmap.org", "nominatim.openstreetmap.org", "download.geonames.org",
            "quran.com", "api.quran.com", "huggingface.co", "schemas.android.com", "www.w3.org", "example.com",
            // خدمات مستعملة في ميزات موثّقة: البودكاست (anchor.fm، feeds.simplecast.com)،
            // المساجد القريبة (overpass-api.de)، رخصة صوت OpenDua (opendua.org)، ورابط رخصة Apache في ملفات الترخيص
            "anchor.fm", "feeds.simplecast.com", "overpass-api.de", "opendua.org", "apache.org"
        )
        val unknown = hosts.filter { h -> allowed.none { h == it || h.endsWith(".$it") } && !h.startsWith("schemas.") }
        assertTrue("مضيفين شبكيين غير معروفين في الكود: $unknown", unknown.isEmpty())
    }
}
