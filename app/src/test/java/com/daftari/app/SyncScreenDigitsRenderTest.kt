package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.data.Prefs
import com.daftari.sync.SyncStatus
import com.daftari.sync.android.SyncScreen
import com.daftari.sync.android.SyncSurface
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
 * شاشة «الحساب والمزامنة» في وضعي الأرقام — رندر آلي (Robolectric)، مش من جهاز.
 * الهدف: نثبت إن إعداد الأرقام بيفرق على الشاشة نفسها، مش إن الكود بيمرّر راية.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xxhdpi")
class SyncScreenDigitsRenderTest {

    private fun shot(arabic: Boolean): Pair<String, File> {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        Prefs(a).arabicDigits = arabic
        U.arabicMode = arabic
        val f = SyncScreen()
        f.injectFacadeForTest(FakeSync())
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(10) { shadowOf(Looper.getMainLooper()).idle() }

        val d = a.resources.displayMetrics.density
        val w = (320 * d).toInt(); val h = (640 * d).toInt()
        val root = a.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        repeat(4) { shadowOf(Looper.getMainLooper()).idle() }

        val text = StringBuilder()
        fun walk(v: View) {
            if (v is TextView) text.append(v.text?.toString() ?: "").append('\n')
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)

        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(b))
        val out = File("/downloads/sync-digits-" + (if (arabic) "arabic" else "western") + ".png")
        out.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
        println("SYNC_SHOT arabic=" + arabic + " bytes=" + out.length())
        ctl.pause().stop().destroy()
        return text.toString() to out
    }

    /**
     * حالة معروفة بدل `SyncFacade` الحقيقي: بناؤه بيحتاج `AndroidKeyStore` (TokenStore)، وده
     * مش موجود في بيئة الرندر، فكانت الشاشة بترسم سطر خطأ واحد والاختبار بيقارن صورتين فاضيتين.
     * الأرقام هنا ثابتة بالقصد: ٧ تعديلات ووقت مزامنة معروف، فأي وضع أرقام لازم يبان فيهم.
     */
    private class FakeSync : SyncSurface {
        private val st = SyncStatus(
            signedIn = true, email = "adham@example.com", lastSyncAt = 1_766_000_000_000L,
            pendingChanges = 7, trashCount = 3, busy = false, configured = true
        )
        override fun status(): SyncStatus = st
        override fun observe(listener: (SyncStatus) -> Unit): () -> Unit { listener(st); return {} }
        override fun signIn(activity: android.app.Activity) {}
        override fun signOut() {}
        override fun syncNow(onDone: (Boolean, String) -> Unit) {}
    }

    @Test
    fun bothDigitModes() {
        val western = shot(false)
        val arabic = shot(true)
        println("SYNC_TEXT_WESTERN=" + western.first.replace("\n", " | ").take(400))
        println("SYNC_TEXT_ARABIC=" + arabic.first.replace("\n", " | ").take(400))
        assertTrue("صورة الوضع الغربي فاضية", western.second.length() > 5000)
        assertTrue("صورة الوضع الهندي فاضية", arabic.second.length() > 5000)
        assertTrue("الشاشتين نصوصهم متطابقة — الإعداد مش بيفرق", western.first != arabic.first)
    }
}
