package com.daftari.app

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.data.Prefs
import com.daftari.app.text.ArabicGuard
import com.daftari.app.tools.LicencesScreen
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** الدفعة الرابعة عشرة: سلامة الأصول، التراخيص، RTL، بلا تسجيل دخول، لا فقد بيانات. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class ItemsBatch14Test {

    private fun idle() = repeat(25) { shadowOf(android.os.Looper.getMainLooper()).idle() }
    private fun main(): File = listOf(File("src/main"), File("app/src/main")).first { it.exists() }
    private fun app(): File = main().parentFile

    private fun registry(): JSONObject {
        val raw = File(main(), "assets/design/asset_registry.json").readText(Charsets.UTF_8)
        return JSONObject(raw)
    }

    private fun act(): MainActivity {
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

    // SYS-44 — التحقق من سلامة الملفات: كل أصل في السجل موجود فعليًا وفيه كل الحقول المطلوبة
    @Test
    fun sys44AssetRegistryMatchesFiles() {
        val js = registry()
        val req = js.getJSONArray("required_fields").let { a -> (0 until a.length()).map { a.getString(it) } }
        val items = js.getJSONArray("items")
        assertTrue("السجل فاضي", items.length() > 3)
        val missingFile = ArrayList<String>()
        val missingField = ArrayList<String>()
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            for (f in req) if (!o.has(f) || o.optString(f).isBlank()) missingField.add("${o.optString("file")}: $f")
            val rel = o.optString("file")
            if (rel.isNotBlank() && !File(main(), rel).exists()) missingFile.add(rel)
        }
        assertTrue("أصول مسجّلة ومش موجودة: ${missingFile.take(4)}", missingFile.isEmpty())
        assertTrue("أصول ناقصة الحقول: ${missingField.take(4)}", missingField.isEmpty())
    }

    // SYS-46 — مفيش محتوى محمي بلا تصريح: كل أصل له ترخيص مكتوب، والشاشة بتفتح
    @Test
    fun sys46EveryAssetHasLicence() {
        val items = registry().getJSONArray("items")
        val noLic = ArrayList<String>()
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            if (o.optString("licence").isBlank() || o.optString("source").isBlank()) noLic.add(o.optString("file"))
        }
        assertTrue("أصول بلا ترخيص أو مصدر: ${noLic.take(4)}", noLic.isEmpty())
        val a = act()
        a.supportFragmentManager.beginTransaction().replace(android.R.id.content, LicencesScreen()).commitNow()
        idle()
        val t = texts(a.window.decorView.findViewById(android.R.id.content))
        assertTrue("شاشة التراخيص فاضية", t.any { it.contains("ترخيص") || it.contains("رخصة") || it.contains("لا نشغّل") })
    }

    // SYS-55 — RTL والنصوص المختلطة: فحص العربية على كل ملفات التصميم بلا أخطاء
    @Test
    fun sys55ArabicGuardCleanOnLayouts() {
        val layouts = File(main(), "res").listFiles()?.filter { it.isDirectory && it.name.startsWith("layout") } ?: emptyList()
        assertTrue("مفيش مجلدات تصميم", layouts.isNotEmpty())
        var checked = 0
        val errors = ArrayList<String>()
        for (d in layouts) for (f in d.listFiles()?.filter { it.extension == "xml" } ?: emptyList()) {
            checked++
            val findings = ArabicGuard.scanXml(f)
            findings.filter { it.severity == "ERROR" }.forEach { errors.add("${f.name}:${it.line} ${it.rule}") }
        }
        assertTrue("مفيش ملفات تصميم اتفحصت", checked > 5)
        assertTrue("أخطاء نصوص مختلطة/تحكم: ${errors.take(4)}", errors.isEmpty())
    }

    // SYS-39 — العمل بلا تسجيل دخول: التطبيق بيفتح على محتواه من غير أي حساب
    @Test
    fun sys39NoLoginRequired() {
        val a = act()
        val t = texts(a.window.decorView.findViewById(android.R.id.content))
        assertTrue("الشاشة الأولى فاضية", t.isNotEmpty())
        assertTrue("فيه شاشة تسجيل دخول بتقفل التطبيق", t.none { it.contains("تسجيل الدخول") && it.contains("مطلوب") })
        // مفيش مفتاح توكن/حساب مطلوب في التفضيلات
        val sp = a.getSharedPreferences("daftari", android.content.Context.MODE_PRIVATE)
        assertTrue("التفضيلات فيها توكن حساب", !sp.contains("token") && !sp.contains("auth"))
    }

    // SYS-40 — مفيش محو للبيانات المحلية بسبب فشل اتصال
    @Test
    fun sys40NoDataWipeOnFailure() {
        val files = File(main(), "java/com/daftari/app").walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.toList()
        val wipes = ArrayList<String>()
        for (f in files) f.readLines().forEachIndexed { i, l ->
            val t = l.trim()
            if (t.startsWith("//")) return@forEachIndexed
            if (t.contains("deleteDatabase(") || t.contains("edit().clear()") || t.contains("cacheDir.deleteRecursively()")) {
                // مسموح فقط داخل شاشة/دالة إعادة ضبط يطلبها المستخدم صراحةً
                val around = (i - 8..i + 2).filter { it in 0 until f.readLines().size }.joinToString(" ") { f.readLines()[it] }
                // مسموح: إعادة ضبط صريحة، أو محو مخزن تنقّل مؤقت (NavMemo.forget) مش بيانات المستخدم
                val memoStore = around.contains("fun forget") && around.contains("PREFS")
                if (!memoStore && !around.contains("reset") && !around.contains("إعادة ضبط") && !around.contains("حذف كل"))
                    wipes.add("${f.name}:${i + 1}")
            }
        }
        assertTrue("فيه محو بيانات مش مربوط بإعادة ضبط صريحة: ${wipes.take(4)}", wipes.isEmpty())
    }
}
