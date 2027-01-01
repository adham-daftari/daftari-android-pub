package com.daftari.app

import androidx.test.core.app.ApplicationProvider
import com.daftari.app.tools.CardImage
import com.daftari.app.tools.KnowledgeCards
import com.daftari.app.tools.KnowledgeCards.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** صورة مشاركة البطاقة (ضياء، بند ٦ + استوديو الخط). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class)
class CardImageTest {

    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun unverifiedCardRendersNothing() {
        val c = KnowledgeCards.Card("a", Kind.AYAH, "نص", "", false)
        assertNull("البطاقة غير الموثّقة ما تتحولش لصورة", CardImage.render(ctx, c))
    }

    @Test fun verifiedCardRendersAPortraitImageWithContent() {
        val c = KnowledgeCards.Card("b", Kind.FACT, "عدد الرسوم الهندسية في الحزمة", "سجل الرسوم", true, "40", "محتسب")
        val bmp = CardImage.render(ctx, c)
        assertNotNull(bmp)
        assertEquals(CardImage.W, bmp!!.width)
        assertEquals(CardImage.H, bmp.height)
        assertTrue("الصورة فيها محتوى مش خلفية سادة", CardImage.hasContent(bmp))
    }

    @Test fun shareImageIsWrittenForVisualCheck() {
        val c = KnowledgeCards.Card("d", Kind.FACT, "عدد الرسوم الهندسية في الحزمة", "سجل الرسوم — من عند المساعد، ليست من المستخدم", true, "40", "محتسب")
        val bmp = CardImage.render(ctx, c)!!
        val f = java.io.File("/tmp/card-share.png")
        f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(f.length() > 5000)
    }

    @Test fun writePngSavesAFileForVerifiedCard() {
        val c = KnowledgeCards.Card("e", Kind.FACT, "نص موثّق بمصدره", "مرجع مكتوب", true, "12")
        val f = CardImage.writePng(ctx, c)
        assertNotNull("البطاقة الموثّقة لازم تتكتب على القرص", f)
        assertTrue(f!!.length() > 1000L)
    }

    @Test fun writePngSkipsUnverifiedCard() {
        assertNull(CardImage.writePng(ctx, KnowledgeCards.Card("f", Kind.FACT, "نص", "", false)))
    }

    @Test fun providerServesTheShareImage() {
        val c = KnowledgeCards.Card("g", Kind.FACT, "نص موثّق بمصدره", "مرجع مكتوب", true, "7")
        val f = CardImage.writePng(ctx, c)!!
        // ١ يناير ٢٠٢٧ — **السلطة من `applicationId` مش من نص مكتوب بالإيد.** المانيفست
        // بيقول `android:authorities="${applicationId}.fileprovider"`، والباكدج بقى
        // `com.daftari.app27` — فالنص الثابت كان بيقع بعد ما الهوية اتوحّدت.
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, com.daftari.app.BuildConfig.APPLICATION_ID + ".fileprovider", f)
        assertEquals("content", uri.scheme)
        assertTrue(uri.toString().contains("daftari-card-g.png"))
    }

    @Test fun imageWithoutNumberStillRenders() {
        val c = KnowledgeCards.Card("c", Kind.FACT, "معلومة موثّقة بمصدرها", "مرجع مكتوب", true)
        val bmp = CardImage.render(ctx, c)
        assertNotNull(bmp)
        assertTrue(CardImage.hasContent(bmp!!))
    }
}
