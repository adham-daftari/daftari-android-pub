package com.daftari.app.library

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.EditText
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.DaftariApp
import com.daftari.app.MainActivity
import com.daftari.app.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * صورة لشاشة المكتبة وهي بتعرض نتائج بحث حقيقية من الفهرس الحقيقي (66,354 سجل).
 * الرسم من نفس كود الشاشة ومن نفس البيانات — مش صورة مركّبة ولا mock.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class LibraryShotTest {

    @Test fun searchResultsOnTheRealIndex() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        // الفهرس الكامل مبني مسبقًا (23 كتاب / 66,354 سجل) ومنسوخ هنا، فالاختبار ده بيرسم بس
        // وما بيبنيش — البناء بيتقاس لوحده في LibraryRealIndexTest.
        val src = File("/tmp/idx/library-app.db")
        val dst = File(ctx.filesDir, "library-fts.db")
        if (!dst.exists() && src.exists()) src.copyTo(dst, overwrite = true)
        println("SHOT_DB=${dst.length()}")
        LibraryBoot.start(ctx) {}
        var waited = 0
        while (LibraryBoot.state !is LibraryBoot.State.Ready && waited < 30_000) {
            shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(100); waited += 100
        }
        println("SHOT_BOOT_STATE=${LibraryBoot.state}")

        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, LibraryFragment()).commitNow()
        repeat(20) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(50) }
        val root = a.window.decorView
        val et = findEditText(root)
        println("SHOT_EDITTEXT_FOUND=${et != null}")
        et?.setText("المصراعين")
        val t0 = System.currentTimeMillis()
        // البحث بقى debounce 250 مللي: لازم نقدّم ساعة الـLooper عشان المؤقت يطلق،
        // وإلا الصورة بتطلع على حالة ما قبل البحث (حصل فعلًا في أول تشغيل بعد الـdebounce).
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400))
        repeat(15) { shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(60) }
        println("SHOT_UI_MS=${System.currentTimeMillis() - t0}")
        val w = 1080; val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/downloads").mkdirs()
        File("/downloads/library-search.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT_WRITTEN=/downloads/library-search.png")
    }

    private fun findEditText(v: View): EditText? {
        if (v is EditText) return v
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findEditText(v.getChildAt(i))?.let { return it }
        return null
    }
}
