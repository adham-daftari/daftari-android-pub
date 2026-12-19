package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Paths
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * شارة الحكم في المسارات **من البيانات**، مش قايمة مكتوبة في الكود
 * (قرار المحتوى ٢٠٢٦-١٢-١٢ ٢٣:٥٥).
 *
 * القاعدة اللي التست بيحرسها: الحكم بيتعرض **كاملاً** زي ما في الحزمة.
 * «صحيح لغيره» و«حسن الإسناد» و«صحيح موقوف» أحكام تامة، وقصّها لكلمة واحدة
 * بيعرض حكم مبتور على شاشة المستخدم. اللي بيتقص بس: سطر التخريج بعد «—».
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class PathsBadgeFromDataTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    /** المفتاح «المسار:الرقم» — لأن رقم ١ موجود في الدعاء والرقية، فالمفتاح بالرقم لوحده بيتلخبط. */
    private fun raw(): Map<String, JSONObject> {
        val js = JSONObject(ctx.assets.open("library2/paths.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val p = js.getJSONObject("paths")
        val out = HashMap<String, JSONObject>()
        for (k in listOf("doaa", "ruqya")) {
            val es = p.getJSONObject(k).getJSONArray("entries")
            for (i in 0 until es.length()) {
                val e = es.getJSONObject(i)
                out["$k:${e.getInt("id")}"] = e
            }
        }
        return out
    }

    /** لفظ الشارة = الحكم في البيانات بالحرف، مش كلمة منه. */
    @Test fun badgeLabelIsTheRulingVerbatim() {
        val data = raw()
        var checked = 0
        for (p in Paths.load(ctx)) for (e in p.entries) {
            val grading = data["${p.name}:${e.id}"]?.optString("grading")?.trim() ?: ""
            val h = e.hakam
            if (grading.isBlank()) {
                assertNull("مدخل ${e.id} بلا حكم في البيانات لكن ظهرت له شارة", h)
                continue
            }
            checked++
            val head = if (grading.contains(" — ")) grading.substringBefore(" — ").trim() else grading
            assertEquals("لفظ شارة ${e.id}", head, h!!.label)
            assertTrue("شارة ${e.id} مش من الثمانية: ${h.label}", h.label in Paths.BADGES || h.label == "غير محكوم")
            // ومفيش كلمة واحدة مبتورة: لو الحكم في البيانات أكتر من كلمة، الشارة لازم تبقى زيها.
            if (head.contains(" ")) assertTrue("حكم ${e.id} اتقص: ${h.label}", h.label == head)
        }
        assertTrue("اتفحص $checked مدخل", checked > 50)
    }

    /** الأربعة الضعيفة في المسارات لازم يظهر عليها «ضعيف» صريح، والصيغة المشتركة «صحيح/حسن» كاملة. */
    @Test fun knownRulingsShowWhole() {
        // الضعيف الأربعة كلهم في الدعاء (الترمذي)، فالمفتاح هنا للمسار «doaa».
        val byId = Paths.load(ctx).first { it.name == "doaa" }.entries.associateBy { it.id }
        for (id in listOf(66, 87, 106, 121)) {
            assertEquals("حالة $id", "weak", byId.getValue(id).hakam!!.state)
            assertEquals("لفظ $id", "ضعيف", byId.getValue(id).hakam!!.label)
        }
        val all = Paths.load(ctx).flatMap { it.entries }
        val mixed = all.filter { it.hakam?.state == "mixed" }
        assertTrue("فيه «مختلف فيه»", mixed.isNotEmpty())
        assertTrue("لفظ مختلف فيه", mixed.all { it.hakam!!.label == "مختلف فيه" })
        // «صحيح/حسن» بتفضل بصيغتها في البيانات، مش «صحيح أو حسن».
        val both = all.filter { it.hakam?.label == "صحيح/حسن" }
        assertTrue("فيه صحيح/حسن", both.isNotEmpty())
    }
}
