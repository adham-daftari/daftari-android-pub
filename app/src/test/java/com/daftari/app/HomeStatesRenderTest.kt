package com.daftari.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.data.Prefs
import com.daftari.app.prayer.PrayerEngine
import com.daftari.app.ui.home.MoslayHomeFragment
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * رندر حالات الرئيسية التسعة من الكود (Robolectric NATIVE) — مش من جهاز ومش صورة تصميم.
 * الساعة محقونة عشان أوقف على «قبل الأذان» و«في الأذان» و«بعد الأذان» بدون انتظار.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class HomeStatesRenderTest {

    private var controller: org.robolectric.android.controller.ActivityController<MainActivity>? = null

    @After
    fun tearDown() {
        MoslayHomeFragment.nowOverride = null
        try { controller?.pause()?.stop()?.destroy() } catch (e: Throwable) { }
        controller = null
    }

    /**
     * ملاحظة على الترتيب: [prepare] آخر باراميتر عن قصد — أي لامبدا في آخر النداء
     * بتروح له. لو [debug] جه بعدها، كل `shot("x") { … }` بيروح لـ`debug` ويطلع
     * type mismatch (حصل فعلًا في أول نسخة، ٧ أخطاء من سطرين).
     */
    private fun shot(name: String, atPrayerOffsetSec: Long? = null, debug: String? = null, prepare: (Context, Prefs) -> Unit = { _, _ -> }) {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = Prefs(ctx)
        prefs.welcomed = true
        prefs.elderlyOff()
        prepare(ctx, prefs)

        val today = LocalDate.now()
        val times = PrayerEngine.timesFor(prefs, today)
        val dhuhr = times["الظهر"]?.time
        MoslayHomeFragment.nowOverride = if (atPrayerOffsetSec != null && dhuhr != null) {
            ({ dhuhr + atPrayerOffsetSec * 1000L })
        } else null

        val c = Robolectric.buildActivity(MainActivity::class.java).setup()
        controller = c
        val a = c.get()
        val f = MoslayHomeFragment()
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(24) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(40)
        }
        val root = a.window.decorView
        debug?.let {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            f.debugState(root, it)
            shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        val w = 1080
        val h = 2340
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        root.layout(0, 0, w, h)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(b))
        val path = "/downloads/home-state-$name.png"
        File(path).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
        assertTrue(path, File(path).length() > 5000)
    }

    private fun Prefs.elderlyOff() {
        try { com.daftari.app.tools.T.sp(ApplicationProvider.getApplicationContext()).edit().putBoolean("elderly", false).commit() } catch (e: Throwable) { }
    }

    @Test fun normal() = shot("1-normal")

    @Test fun firstRun() = shot("2-first-run") { _, p -> p.welcomed = false }

    @Test fun loading() = shot("3-loading", debug = "loading")

    @Test fun error() = shot("4-error", debug = "error")

    @Test fun offline() = shot("5-offline", debug = "offline")

    @Test fun beforeAdhan() = shot("6-before-adhan", atPrayerOffsetSec = -300)

    @Test fun inAdhan() = shot("7-adhan", atPrayerOffsetSec = 5)

    @Test fun afterAdhan() = shot("8-after-adhan", atPrayerOffsetSec = 600)

    @Test fun elderly() = shot("9-elderly") { ctx, _ ->
        com.daftari.app.tools.T.sp(ctx).edit().putBoolean("elderly", true).commit()
    }

    @Test fun lightPaletteMidday() = shot("10-duha-light", atPrayerOffsetSec = 4 * 3600L)
}
