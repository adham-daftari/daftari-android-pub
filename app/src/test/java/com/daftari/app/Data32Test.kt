package com.daftari.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.prayer.AdhanStore
import com.daftari.app.quran.Reciters
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** اختبارات 3.2: أصوات الأذان المضمّنة موثّقة الترخيص وموجودة، والحصري بروايتيه الجديدتين */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar")
class Data32Test {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    @Test fun sourcesHaveLicence() {
        val js = JSONObject(File("src/main/assets/adhan/sources.json").readText())
        val a = js.getJSONArray("items"); assertTrue(a.length() >= 2)
        for (i in 0 until a.length()) { val o = a.getJSONObject(i)
            for (k in listOf("author", "license", "source", "name")) assertTrue(o.getString(k).isNotBlank())
            if (o.getString("id") != "mine") {
                assertTrue(o.getString("source").startsWith("https://commons.wikimedia.org/wiki/File:"))
                assertTrue(o.getString("license").startsWith("CC BY")) }
            assertTrue(File("src/main/assets/" + o.getString("file")).length() > 100000) }
    }
    @Test fun builtinsCopyAndList() {
        val b = AdhanStore.builtins(ctx); assertEquals(2, b.size)
        b.forEach { assertTrue(it.builtin); assertTrue(File(it.path).length() > 100000); assertTrue(it.id.startsWith("b_")) }
        assertEquals(b.size, AdhanStore.sheikhs(ctx).count { it.builtin })
        AdhanStore.remove(ctx, b[0].id); assertTrue(File(b[0].path).exists())
        assertTrue(AdhanStore.userSheikhs(ctx).isEmpty())
    }
    @Test fun husaryRiwayat() {
        val h = Reciters.all(ctx).filter { it.name.contains("الحصري") }
        assertTrue(h.map { it.id }.containsAll(listOf(118, 119, 120, 269, 270)))
        assertTrue(h.first { it.id == 269 }.url(1).endsWith("/r4/001.mp3"))
    }

    @Test fun unlockUsesOverlayWhenAllowedElseNotification() {
        val nm = ctx.getSystemService(android.app.NotificationManager::class.java)
        val p = com.daftari.app.data.Prefs(ctx); p.khatmaSura = 112; p.khatmaAyah = 1; p.khatmaCard = true
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(false)
        assertFalse(com.daftari.app.quran.AyahCard.canOverlay(ctx))
        com.daftari.app.quran.Khatma.onUnlock(ctx, advance = false)
        assertEquals(1, org.robolectric.Shadows.shadowOf(nm).allNotifications.size)
        nm.cancelAll()
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        assertTrue(com.daftari.app.quran.AyahCard.canOverlay(ctx))
        com.daftari.app.quran.Khatma.onUnlock(ctx, advance = false)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(0, org.robolectric.Shadows.shadowOf(nm).allNotifications.size)
        com.daftari.app.quran.AyahCard.dismiss(ctx)
    }
    @Test fun cardActivityOpensWithExtrasAndNeverCrashesOnBadExtras() {
        val i = android.content.Intent(ctx, com.daftari.app.quran.AyahCardActivity::class.java).putExtra("s", 2).putExtra("a", 255).putExtra("t", "نص").putExtra("c", 1)
        org.robolectric.Robolectric.buildActivity(com.daftari.app.quran.AyahCardActivity::class.java, i).setup().get()
        val bad = android.content.Intent(ctx, com.daftari.app.quran.AyahCardActivity::class.java).putExtra("s", 999)
        org.robolectric.Robolectric.buildActivity(com.daftari.app.quran.AyahCardActivity::class.java, bad).setup().get()
    }
}
