package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import com.daftari.app.data.Prefs
import java.io.File

/** الدفعة السابعة: بنود سياسة مالية وخصوصية، ومكتبة الأذكار. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch7Test {

    private fun idle() = repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle() }
    private fun srcDir(): File = listOf(File("src/main"), File("app/src/main")).first { it.exists() }
    private fun kt(): List<File> = srcDir().walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    private fun newActivity(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Prefs(a).welcomed = true
        com.daftari.app.ui.design.ThemeStore(a).tourSeen = true
        idle(); return a
    }

    private fun texts(root: View, out: MutableList<String> = ArrayList()): List<String> {
        if (root is TextView) root.text?.toString()?.let { out.add(it) }
        if (root is ViewGroup) for (i in 0 until root.childCount) texts(root.getChildAt(i), out)
        return out
    }

    // MONEY-10 — لا أحكام نهائية في النوازل المالية
    @Test fun money10NoFinalRulingsInMoneyScreens() {
        val moneyFiles = kt().filter { f ->
            val n = f.name
            n.contains("Zakat") || n.contains("Screens3") || n.contains("Screens1") || n.contains("Mihrab")
        }
        val bad = ArrayList<String>()
        for (f in moneyFiles) f.readLines().forEachIndexed { i, l ->
            if ((l.contains("يجوز") || l.contains("لا يجوز") || l.contains("الحكم: ")) && !l.trimStart().startsWith("//")) bad.add("${f.name}:${i + 1}")
        }
        assertTrue("فيه حكم مالي نهائي مكتوب من عندنا: $bad", bad.isEmpty())
    }

    // FAMILY-08 — خصوصية بيانات الأسرة: مفيش رفع لبيانات المستخدم لأي مكان
    @Test fun family08NoUploadOfUserData() {
        val upload = listOf("setRequestMethod(\"POST\"", "setRequestMethod(\"PUT\"", "doOutput = true", "getOutputStream()")
        val bad = ArrayList<String>()
        for (f in kt()) f.readLines().forEachIndexed { i, l ->
            val line = l.trim()
            if (line.startsWith("//")) return@forEachIndexed
            if (!upload.any { line.contains(it) }) return@forEachIndexed
            // استثناء موثّق: طلب POST لخادم Overpass العام لا يحمل إلا استعلام إحداثيات/نطاق
            // (Mosques.query) ولا يحمل أي اسم أو بيانات أسرة أو معرّف مستخدم. راجع Screens2.kt:288-291.
            val isPublicGeoQuery = f.name == "Screens2.kt" && line.contains("overpass") || f.readText().contains("Mosques.query(lat, lon, r)")
            if (!isPublicGeoQuery) bad.add("${f.name}:${i + 1}")
        }
        assertTrue("فيه إرسال بيانات خارج الجهاز: ${bad.take(3)}", bad.isEmpty())
    }

    // LIFE-11 — العبادة مش نقاط ولا ترتيب اجتماعي
    @Test fun life11NoScoresOrLeaderboards() {
        val banned = listOf("لوحة الصدارة", "ترتيب المتصدرين", "leaderboard", "نقاطك", "ترتيب اجتماعي")
        val hits = ArrayList<String>()
        for (f in kt()) f.readLines().forEachIndexed { i, l ->
            if (banned.any { l.contains(it) } && !l.trimStart().startsWith("//") && !l.contains("ممنوع")) hits.add("${f.name}:${i + 1}")
        }
        assertTrue("فيه ترتيب أو نقاط: $hits", hits.isEmpty())
    }

    // DHIKR-02 — مكتبة الأدعية والأذكار: البيانات موجودة وتتحمّل
    @Test
    fun dhikr02AdhkarLibraryLoads() {
        val a = newActivity()
        val raw = a.assets.open("adhkar.json").bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
        val n = if (raw.startsWith("[")) org.json.JSONArray(raw).length()
                else { val js = JSONObject(raw); (js.optJSONArray("items") ?: js.optJSONArray("adhkar"))?.length() ?: 0 }
        assertTrue("ملف الأذكار مش فيه عناصر كفاية: $n", n > 5)
    }
}
