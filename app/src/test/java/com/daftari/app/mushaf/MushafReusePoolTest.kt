package com.daftari.app.mushaf

import android.graphics.Bitmap
import com.daftari.app.DaftariApp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.InputStream

/**
 * مسار «البركة اتملت» في [MushafBitmapDecoder]: البيتماپ اللي مش لاقي مكان في البركة
 * لازم يتعمله recycle فورًا. لو المسار ده اتصلح غلط، البيتماپ يفضل ماسك ذاكرته
 * لحد ما الـGC يقرر — وده مش بيبان في الاستخدام العادي، بيبان كـOOM بعد تقليب طويل.
 *
 * البركة سعتها 2 (مقاسة من الكود)، فالتالت هو اللي لازم يترمي.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class MushafReusePoolTest {

    private class NoSource : MushafPageSource {
        override val edition = "test"
        override val pageCount = 1
        override fun variants(): List<PageVariant> = emptyList()
        override fun openImage(page: Int, variant: PageVariant): InputStream = throw UnsupportedOperationException()
        override fun openWords(page: Int): InputStream? = null
        override fun describe() = "test"
    }

    private fun bitmap(): Bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)

    @Test fun thirdBitmapIsRecycledInsteadOfPooled() {
        val decoder = MushafBitmapDecoder(NoSource(), perPageBudgetBytes = 8L * 1024 * 1024, reuseBitmaps = true)
        val first = bitmap()
        val second = bitmap()
        val third = bitmap()

        decoder.recycleIntoPool(BitmapPage(first))
        decoder.recycleIntoPool(BitmapPage(second))
        decoder.recycleIntoPool(BitmapPage(third))

        assertFalse("الأول لازم يفضل في البركة", first.isRecycled)
        assertFalse("التاني لازم يفضل في البركة", second.isRecycled)
        assertTrue("التالت لازم يترمي فورًا لأن البركة اتملت", third.isRecycled)

        // وتفريغ البركة بيفضّي اللي فيها
        decoder.releasePool()
        assertTrue("releasePool لازم يفرّغ الأول", first.isRecycled)
        assertTrue("releasePool لازم يفرّغ التاني", second.isRecycled)
    }

    @Test fun recycledOrImmutableBitmapIsNotPooled() {
        val decoder = MushafBitmapDecoder(NoSource(), perPageBudgetBytes = 8L * 1024 * 1024, reuseBitmaps = true)
        val dead = bitmap().also { it.recycle() }
        // لا استثناء ولا إضافة: بيتماپ معمول له recycle قبل كده بيتجاهله
        decoder.recycleIntoPool(BitmapPage(dead))
        decoder.releasePool()
        assertTrue(dead.isRecycled)
    }
}
