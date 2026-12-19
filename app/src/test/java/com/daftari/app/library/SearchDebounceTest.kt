package com.daftari.app.library

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * سلوك الكتابة في مربع البحث. مفيش هنا رسم ولا صور، فالاختبار بيقيس المنطق بس:
 * حرف واحد ما بيبحثش، حرفين بيبحثوا بعد 250 مللي، والكتابة السريعة بتلغي اللي قبلها.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = com.daftari.app.DaftariApp::class)
class SearchDebounceTest {

    private val looper get() = shadowOf(android.os.Looper.getMainLooper())

    @Test fun typingBehaviour() {
        ApplicationProvider.getApplicationContext<android.content.Context>()
        val d = SearchDebounce()
        val sent = ArrayList<String>()

        // 1) حرف واحد: ما بيبحثش خالص
        d.submit("ا") { sent.add(it) }
        looper.idleFor(Duration.ofMillis(600))
        assertEquals("حرف واحد ما بيدوّرش", 0, d.fired)

        // 2) حرفين: بيبحث بعد 250 مللي، مش قبلها
        d.submit("الص") { sent.add(it) }
        looper.idleFor(Duration.ofMillis(200))
        assertEquals("لسه ما اطلقش قبل 250 مللي", 0, d.fired)
        looper.idleFor(Duration.ofMillis(100))
        assertEquals("اطلق بعد 250 مللي", 1, d.fired)

        // 3) كتابة سريعة: 5 حروف في أقل من 250 مللي = استعلام واحد بالكلمة الكاملة
        for (q in listOf("الصب", "الصبر", "الصبر ", "الصبر ف")) d.submit(q) { sent.add(it) }
        looper.idleFor(Duration.ofMillis(600))
        assertEquals("الكتابة السريعة بتعمل استعلام واحد", 2, d.fired)
        assertEquals("والاستعلام الأخير هو الكلمة الكاملة", "الصبر ف", sent.last())

        // 4) مسافة لوحدها ما بتبحثش
        d.submit("   ") { sent.add(it) }
        looper.idleFor(Duration.ofMillis(600))
        assertEquals("مسافة لوحدها ما بتبحثش", 2, d.fired)

        println("DEBOUNCE fired=${d.fired} sent=$sent")
    }
}
