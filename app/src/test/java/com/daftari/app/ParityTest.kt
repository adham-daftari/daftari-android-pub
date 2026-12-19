package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * عقد التكافؤ (v8): كل شاشة مسجّلة في assets/design/parity.json لازم يكون صنفها موجودًا فعليًا.
 * لو شاشة اتشالت أو اتغيّر اسمها، الاختبار يفشل والبناء يتوقف — مفيش ميزة تختفي بصمت.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class ParityTest {
    @Test fun everyScreenStillExists() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val js = JSONObject(ctx.assets.open("design/parity.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val arr = js.getJSONArray("screens")
        val missing = mutableListOf<String>()
        var checked = 0
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val cls = o.optString("class", "")
            if (cls.isEmpty() || cls == "null") { missing.add(o.getString("id") + " (بلا صنف)"); continue }
            try { Class.forName(cls); checked++ } catch (e: Throwable) { missing.add(o.getString("id") + " → " + cls) }
        }
        assertTrue("شاشات ناقصة من الكود: " + missing.joinToString("، "), missing.isEmpty())
        assertTrue("العقد لازم يغطي ٧٠ شاشة على الأقل، اتفحص $checked", checked >= 70)
    }
}
