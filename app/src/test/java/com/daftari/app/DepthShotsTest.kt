package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.fragment.app.Fragment
import com.daftari.app.prayer.PrayerFragment
import com.daftari.app.quran.KhatmaFragment
import com.daftari.app.tools.CommunityScreen
import com.daftari.app.tools.DuaScreen
import com.daftari.app.ui.day.DayFragment
import com.daftari.app.ui.design.Depth
import com.daftari.app.ui.history.HistoryFragment
import com.daftari.app.ui.misc.HijriFragment
import com.daftari.app.ui.misc.PlaceholderFragment
import com.daftari.app.ui.misc.RamadanFragment
import com.daftari.app.ui.misc.ZakatFragment
import com.daftari.app.ui.tasks.TasksFragment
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
 * صور «قبل/بعد» لطبقة العمق — من **نفس الكود** في نفس البناء.
 *
 * الفكرة: [Depth.enabled] بيرجّع كل مكوّن لشكله المسطح القديم بالحرف. فالصورة «قبل»
 * مش صورة قديمة محفوظة ولا بناء تاني — هي نفس الشاشة بنفس البيانات والمفتاح مقفول.
 * يعني الفرق اللي في الصور هو الفرق الحقيقي في الشكل، ومفيش متغيّر تاني بيتغيّر معاه.
 *
 * كل الشاشات من قايمة الـ٦٣ (`final63-render-scope-and-colors.tsv`):
 * - مبنية بالكود: الدعاء والرقية · ختمة عند فتح القفل · المجتمع
 * - مبنية بـXML: اليوم · الصلاة · المهام · السجل · الهجري · رمضان · الزكاة · الشاشة الفاضية
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class DepthShotsTest {

    private fun shot(f: Fragment, name: String) {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        // نافذة «توفير البطارية» في شاشة الصلاة بتظهر أول مرة — بنعلّمها مقروءة قبل الرسم
        // عشان الصورة تطلع للشاشة نفسها مش للحوار.
        try { com.daftari.app.data.Prefs(a).batteryDialogShown = true } catch (e: Throwable) {}
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(20) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(20) }
        val root = a.window.decorView
        val w = 1080
        val h = 2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        repeat(3) { shadowOf(Looper.getMainLooper()).idle() }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File("/downloads").mkdirs()
        File("/downloads/depth-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        ctl.pause().stop().destroy()
    }

    /** يرسم الشاشة مرتين: العمق مقفول («قبل») وشغّال («بعد»). */
    private fun pair(name: String, make: () -> Fragment) {
        try {
            Depth.enabled = false
            shot(make(), "$name-before")
            Depth.enabled = true
            shot(make(), "$name-after")
        } finally {
            Depth.enabled = true
        }
        for (p in listOf("$name-before", "$name-after")) {
            assertTrue(p, File("/downloads/depth-$p.png").length() > 5000)
        }
    }

    // ——— مبنية بالكود ———
    @Test fun dua() = pair("dua") { DuaScreen() }

    @Test fun khatma() = pair("khatma") { KhatmaFragment() }

    @Test fun community() = pair("community") { CommunityScreen() }

    // ——— مبنية بـXML ———
    @Test fun day() = pair("day") { DayFragment() }

    @Test fun prayer() = pair("prayer") { PrayerFragment() }

    @Test fun tasks() = pair("tasks") { TasksFragment() }

    @Test fun history() = pair("history") { HistoryFragment() }

    @Test fun hijri() = pair("hijri") { HijriFragment() }

    @Test fun ramadan() = pair("ramadan") { RamadanFragment() }

    @Test fun zakat() = pair("zakat") { ZakatFragment() }

    @Test fun placeholder() = pair("placeholder") { PlaceholderFragment() }
}
