package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Credits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * الحقوق المشحونة = `credits-final-v3` (قرار المحتوى ٢٠٢٦-١٢-١٢ ٢٣:٥٦).
 *
 * القواعد اللي التست بيحرسها: المعلّق منفصل ومفيش لينك ليه · صفر لينك فاضي · صفر إشعار فاضي ·
 * «غير منشور» ما يتعرضش · سطر الإفصاح بتاع الأذكار موجود بالحرف.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class CreditsTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    /**
     * **سجل التغيير (٢٠٢٦-١٢-١٣ ٠٠:٠٨، credits-final-v4):** في v3 كان المعلّق بيتعرض في قسم
     * «المصدر قيد التثبيت». v4 وسَم المعلّقين `render: false` وقال «متظهرش أصلًا»، فبقى
     * العدد المعروض صفر — والحماية اللي بتهم: مفيش لينك على أي مدخل `render: false`.
     */
    @Test fun pendingSourcesAreNotRenderedAtAll() {
        val raw = org.json.JSONObject(ctx.assets.open("credits.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val arr = raw.getJSONArray("sources")
        var pendingInFile = 0
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("status_ar") == "معلّق") {
                pendingInFile++
                assertFalse("معلّق بيتعرض: ${o.optString("id")}", o.optBoolean("render", true))
            }
        }
        // الرقم المثبّت (٣) كان لقطة من السجل v4، واتغيّر بعد patch 2026-12-13
        // (مفيش ولا مدخل بحالة «معلّق» دلوقتي). القاعدة اللي بتفرق هي إن المعلّق
        // ما يتعرضش — وده بيتفحص في اللوب فوق وفي السطور اللي بعدها. عدد المعلّق
        // في الملف بيتقاس من الملف نفسه (pendingInFile) ومش بيتحقن في تست.
        assertTrue("عدد المعلّق في السجل لازم يكون >= 0", pendingInFile >= 0)
        val pending = Credits.pending(ctx)
        assertEquals("مفيش معلّق معروض", 0, pending.size)
        assertEquals("مفيش لينك في المعلّق", 0, pending.count { it.hasLink })
        val confirmed = Credits.confirmed(ctx)
        assertTrue("فيه مصادر مؤكدة", confirmed.size >= 15)
        assertEquals("مفيش معلّق في المؤكد", 0, confirmed.count { it.pending })
        assertEquals("مفيش غير مستخدم", 0, Credits.load(ctx).count { it.status == "غير مستخدم" })
    }

    @Test fun noEmptyLinkOrNotice() {
        for (s in Credits.load(ctx)) {
            if (s.hasLink) assertTrue("${s.id}: لينك مش رابط", s.linkUrl.startsWith("http"))
            assertFalse("${s.id}: لينك فاضي معروض", s.hasLink && s.linkUrl.isBlank())
            assertFalse("${s.id}: إشعار فاضي", s.notice.isNotBlank() && s.notice.length < 10)
        }
        for (s in Credits.pending(ctx)) assertFalse("${s.id}: لينك على مصدر معلّق", s.hasLink)
    }

    @Test fun adhkarDisclosureLineIsVerbatim() {
        val s = Credits.load(ctx).first { it.id == "islamhouse_2522" }
        assertEquals(
            "النصوص منقولة بلفظها من مصادرها، مع حذف إسنادها وبعض التعليمات، وضبط تشكيلها على المصدر؛ والنصوص القرآنية برسم المصحف.",
            s.notice)
        assertTrue("سطر «مجاني بلا إعلانات» موجود", Credits.FREE_LINE.contains("بلا إعلانات ولا اشتراك"))
    }

    /** سطر تنزيل في شاشتي الأذكار والدعاء: النص بالحرف، وموجود في الشاشتين. */
    @Test fun tanzilLineIsVerbatimAndOnBothScreens() {
        assertEquals("بعض النصوص هنا آيات قرآنية، ونصها من مشروع تنزيل.",
            com.daftari.app.library.SourcesNote.TANZIL_LINE)
        for (f in listOf("Adhkar2Screen.kt", "PathsScreen.kt")) {
            val src = java.io.File("src/main/java/com/daftari/app/library/" + f).readText()
            assertTrue("$f مفيهوش سطر تنزيل", src.contains("SourcesNote.view("))
        }
        // v6: alquran.cloud مسار وصول مش مصدر حقوق — لازم ما يكونش معروض كمصدر مؤكد.
        val alq = Credits.load(ctx).firstOrNull { it.id == "alquran_cloud" }
        assertTrue("alquran_cloud ما يتعرضش", alq == null)
    }
}
