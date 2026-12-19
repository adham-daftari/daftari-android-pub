package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.tasmee.TilawaModelInstaller
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * التنزيل خامل لحد ما اللينك والحجم والبصمة يوصلوا — التست ده بيقفل الباب على أي تنزيل
 * بيبدأ من غير مصدر موثّق، وعلى أي ادعاء إن المحرك جاهز وهو مش.
 *
 * مش بيختبر الشبكة: مسار التنزيل نفسه محتاج لينك حقيقي، وده لسه موصلش.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class)
class TilawaModelInstallerTest {

    @Test
    fun constantsMatchTheVerifiedSource() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        // المصدر: مرآة طرف تالت، مقيسة بالحجم والبصمة. اللي بيحمي هو الرقمين دول مش اسم المرآة.
        assertEquals(72_705_392L, TilawaModelInstaller.MODEL_BYTES)
        assertEquals(64, TilawaModelInstaller.MODEL_SHA256.length)
        assertTrue("اللينك مش https", TilawaModelInstaller.MODEL_URL.startsWith("https://"))
        assertTrue("اللينك مش على ملف onnx", TilawaModelInstaller.MODEL_URL.endsWith(".onnx"))
        // المرآة التانية بنفس الحجم ببصمة مختلفة — ماتستخدمهاش.
        assertFalse(
            "البصمة دي بتاعة المرآة التانية اللي مش نفس الملف",
            TilawaModelInstaller.MODEL_SHA256.startsWith("97da4c2f")
        )
        assertTrue("configured() لازم تبقى true بعد وصول المصدر", TilawaModelInstaller.configured())
    }

    @Test
    fun notReadyUntilTheVerifiedFileIsOnDisk() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        TilawaModelInstaller.modelFile(ctx).delete()
        TilawaModelInstaller.refresh(ctx)
        assertFalse("isReady() بترجّع true ومفيش ملف", TilawaModelInstaller.isReady(ctx))
        val st = TilawaModelInstaller.state()
        assertTrue(
            "الحالة المفروض تكون NotStarted ومش " + st,
            st is TilawaModelInstaller.State.NotStarted
        )
        assertEquals(0L, (st as TilawaModelInstaller.State.NotStarted).bytes)
        assertEquals(72_705_392L, st.total)
    }
}
