package com.daftari.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/**
 * سلامة بيانات التراجم: كل ترجمة لازم يكون معاها اسمها ورقمها في مصدرها ونصها كامل،
 * وكل مصدر لازم يكون مذكور معاه مؤلفه ونسخته ورخصته ورابطه.
 * القاعدة: الأطول بعد استبعاد ما دون 1000 حرف، وبسقف 3 أضعاف ترجمة سير أعلام النبلاء.
 */
class PeopleDataTest {
    private val f = File("src/main/assets/people.json")
    private fun js() = JSONObject(f.readText(Charsets.UTF_8))

    @Test fun shippedFileExists() {
        assertTrue("people.json موجود في الأصول", f.exists())
        assertTrue("الحجم معقول: ${f.length()}", f.length() > 500_000)
    }

    @Test fun fourSectionsWithContent() {
        val secs = js().getJSONArray("sections")
        assertEquals(4, secs.length())
        val titles = (0 until secs.length()).map { secs.getJSONObject(it).getString("title") }
        assertEquals(listOf("الصحابة", "الصحابيات", "أوائل التابعين", "التابعون"), titles)
        for (k in 0 until secs.length()) {
            val n = secs.getJSONObject(k).getJSONArray("items").length()
            assertTrue("القسم ${titles[k]} فيه تراجم كفاية: $n", n >= 10)
        }
    }

    @Test fun everyEntryHasNameNumberParasAndDeclaredBook() {
        val j = js()
        val srcs = j.getJSONObject("sources")
        val secs = j.getJSONArray("sections")
        var count = 0
        var longOnes = 0
        for (k in 0 until secs.length()) {
            val items = secs.getJSONObject(k).getJSONArray("items")
            for (i in 0 until items.length()) {
                val it = items.getJSONObject(i)
                val name = it.optString("n")
                assertTrue("اسم الترجمة مش فاضي", name.trim().length >= 4)
                assertFalse("الاسم مش فيه نجوم المصدر: $name", name.contains("*"))
                assertTrue("رقم الترجمة صفر أو موجب", it.optInt("num") >= 0)
                assertTrue("مصدر الترجمة معرّف: $name", srcs.has(it.optString("b")))
                val ps = it.optJSONArray("paras")
                assertNotNull("فقرات الترجمة موجودة: $name", ps)
                assertTrue("فقرات الترجمة فيها نص: $name", ps!!.length() >= 1)
                var len = 0
                for (j2 in 0 until ps.length()) {
                    val p = ps.getString(j2)
                    assertTrue("فقرة مش فاضية: $name", p.trim().isNotEmpty())
                    assertFalse("مفيش علامات صفحات المصدر: $name", p.contains("PageV"))
                    assertFalse("مفيش علامات ms: $name", Regex("\\bms\\d+").containsMatchIn(p))
                    len += p.length
                }
                assertTrue("الترجمة فوق الحد الأدنى 1000 حرف: $name ($len)", len >= 1000)
                if (len >= 5000) longOnes++
                count++
            }
        }
        assertTrue("عدد التراجم الكلي: $count", count >= 60)
        assertTrue("فيه تراجم طويلة فعلًا: $longOnes", longOnes >= 40)
    }

    @Test fun everySourceHasLicenceAndUri() {
        val srcs = js().getJSONObject("sources")
        assertEquals("ستة مصادر", 6, srcs.length())
        for (key in srcs.keys()) {
            val s = srcs.getJSONObject(key)
            assertTrue("عنوان المصدر $key", s.getString("title").isNotBlank())
            assertTrue("مؤلف المصدر $key", s.getString("author").isNotBlank())
            assertTrue("نسخة المصدر $key", s.getString("edition").isNotBlank())
            assertTrue("رخصة المصدر $key", s.getString("licence").contains("CC BY-NC-SA 4.0"))
            assertTrue("رابط الرخصة $key", s.getString("licence_url").startsWith("https://creativecommons.org/"))
            assertTrue("رابط المصدر $key", s.getString("uri").startsWith("https://github.com/OpenITI/RELEASE/"))
        }
    }
}
