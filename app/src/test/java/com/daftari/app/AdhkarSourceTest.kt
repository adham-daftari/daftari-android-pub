package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.Adhkar2
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * حارس توثيق الأذكار — على المصدر الوحيد (`library2/adhkar.json`).
 *
 * الاختبار القديم كان بيقرا `assets/adhkar.json` ويتحقق إن كل ذكر له «حصن المسلم · رقم …».
 * المصدر اتوحّد، فالحارس اتنقل معاه: كل إدخال في الحزمة لازم يكون له مصدر مكتوب،
 * والإدخالات المنسوبة لحصن المسلم لازم يكون لها رقم.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class AdhkarSourceTest {

    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Test fun everyDhikrCarriesItsSource() {
        val groups = Adhkar2.groups(ctx)
        assertTrue("الحزمة فاضية أو الفك فشل: ${Adhkar2.lastError}", groups.isNotEmpty())
        val bad = mutableListOf<String>()
        for (g in groups) for (e in g.entries) {
            if (e.source.isBlank()) bad.add("«${e.displayText.take(30)}» بلا مصدر")
            if (e.source.contains("حصن المسلم") && e.number == null) bad.add("«${e.displayText.take(30)}» منسوب لحصن المسلم بلا رقم")
        }
        assertTrue(bad.take(5).joinToString("\n"), bad.isEmpty())
    }

    @Test fun noGroupIsEmptyAndTitlesAreDistinct() {
        val groups = Adhkar2.groups(ctx)
        assertTrue("أبواب بلا عنوان: " + groups.count { it.titleClean.ifBlank { it.name }.isBlank() }, groups.all { it.titleClean.ifBlank { it.name }.isNotBlank() })
        assertTrue("أبواب بلا أذكار", groups.all { it.entries.isNotEmpty() })
        val dup = Adhkar2.titleCollisions(groups)
        assertTrue("أبواب بعنوان واحد: " + dup.joinToString("، ") { (a, b) -> a.titleClean + " ⟷ " + b.titleClean }, dup.isEmpty())
    }
}
