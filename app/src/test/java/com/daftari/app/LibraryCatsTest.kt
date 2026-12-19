package com.daftari.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.library.LibraryCatalog
import com.daftari.app.library.LibraryCatalogLoader
import com.daftari.app.library.LibraryCatsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * فهرس المكتبة v4: ١٩ تصنيفًا و٩ كتب، وكل رقم محسوب من الكتالوج.
 * الرندر للتخطيط والمسافات والألوان بس — مش دليل على شكل النص العربي.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class LibraryCatsTest {

    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun nineteenCategoriesNineBooks() {
        val cat = LibraryCatalogLoader.load(ctx)
        assertNotNull("الكتالوج", cat)
        assertEquals("التصنيفات", 19, cat!!.categories.size)
        assertEquals("الكتب", 9, cat.books.size)
        // «كتب» من ٣ لـ١٠ بالكلام زي باقي التطبيق، وفوق ١٠ بالأرقام
        assertEquals("سطر الرأس", "19 تصنيفًا · تسعة كتب", cat.headerLine())
        // «طب تراثي» مش موجود خالص
        assertTrue("مفيش طب تراثي", cat.categories.none { it.name.contains("طب تراثي") })
        // كل تصنيف له رخصة معروفة ووسم
        for (c in cat.categories) {
            val l = cat.licences[c.licenceKey]
            assertNotNull("رخصة ${c.name}", l)
            assertTrue("وسم الرخصة ${c.name}", l!!.tag.isNotBlank())
        }
        // الطب النبوي تصنيف مستقل وعليه التنبيه.
        // **سجل التغيير (٢٠٢٦-١٢-١٣ ٠٠:١٢، library v5.5):** التست كان بيثبّت صيغة قديمة
        // («مش دليل علاج»). التصميم فصل الحقلين: `flag` قصير للقايمة («ليس دليل علاج»)
        // و`notice` سطر كامل في شاشة التصنيف. التست بقى يفحص الاتنين.
        val tibb = cat.categories.first { it.name == "الطب النبوي" }
        assertEquals("علامة الطب", "ليس دليل علاج", tibb.flag)
        assertTrue("سطر الطب", tibb.notice.contains("ليست دليل علاج"))
        assertTrue("الطب النبوي له كتاب", tibb.bookIds.isNotEmpty())
    }

    @Test fun countsInWords() {
        assertEquals("لا تصنيفات", LibraryCatalog.catsCount(0))
        assertEquals("تصنيف واحد", LibraryCatalog.catsCount(1))
        assertEquals("تصنيفان", LibraryCatalog.catsCount(2))
        assertEquals("تسعة تصنيفات", LibraryCatalog.catsCount(9))
        assertEquals("19 تصنيفًا", LibraryCatalog.catsCount(19))
        assertEquals("تسعة كتب", LibraryCatalog.booksCount(9))
        assertEquals("مدخلان", LibraryCatalog.entriesCount(2))
        assertEquals("سبعة مداخل", LibraryCatalog.entriesCount(7))
        assertEquals("112 مدخلًا", LibraryCatalog.entriesCount(112))
    }

    @Test fun render() {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = c.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, LibraryCatsScreen()).commitNow()
        repeat(8) { shadowOf(android.os.Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        val w = 1080; val h = 2280
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, w, h)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(b))
        File("/downloads/library-cats-100.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
        c.pause().stop().destroy()
        assertTrue(File("/downloads/library-cats-100.png").length() > 5000)
    }
}
