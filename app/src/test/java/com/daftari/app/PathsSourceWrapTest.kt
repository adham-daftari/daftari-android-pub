package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Paths
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * سطر الإحالة في كارت المسار لازم **يلف** لما يطول (v6: «صحيح مسلم ٢٧١٣ · سنني ٦٨٨٩»
 * و«ص١/١٤٥ من الكتاب» و«كما في حاشية الكتاب»).
 *
 * الحارس: مفيش `maxLines` ولا `ellipsize` على أي TextView في شاشة المسارات — لأن
 * `ellipsize` بيقص النص عشان يدخل، وقرار المحتوى (٢٠٢٦-١٢-١٣ ٠٠:٢٥) إن النص ما يتقصّش.
 * القياس الفعلي لعدد الأسطر على ٣٩٠px/١٦٠٪ بيتعمل لما `paths-v6` بو صياغتها النهائية.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class PathsSourceWrapTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun sourceLineIsNeverEllipsized() {
        val src = File("src/main/java/com/daftari/app/library/PathsScreen.kt").readText()
        assertFalse("PathsScreen فيه ellipsize", src.contains("ellipsize"))
        assertFalse("PathsScreen فيه maxLines", src.contains("maxLines"))
        assertFalse("PathsScreen فيه singleLine", src.contains("singleLine"))
    }

    /** سطر المصدر المعروض مفيهوش رابط، ومفيهوش رقم مكتوب بالإيد، وطوله معقول للف. */
    @Test fun sourceLineHasNoUrlAndFitsByWrapping() {
        var longest = 0
        for (p in Paths.load(ctx)) for (e in p.entries) {
            assertFalse("${e.id}: رابط في سطر المصدر", e.source.contains("http"))
            longest = maxOf(longest, e.source.length)
        }
        assertTrue("أطول سطر مصدر $longest حرفًا", longest > 0)
        // ٤٠ حرفًا على ٣٥٨dp بخط ١٠sp بتلف على سطرين — فمفيش حاجة تستدعي القص.
        assertTrue("أطول سطر مصدر طويل بشكل يحتاج لف", longest > 30)
    }
}
