package com.daftari.app

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.daftari.app.ui.misc.ReviewedMoreScreen
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[33],application=DaftariApp::class,qualifiers="ar-w390dp-h844dp-xxhdpi")
class ReviewedMoreShotTest {
    private fun render(scale:Float,label:String) {
        val ctl=Robolectric.buildActivity(MainActivity::class.java); val a=ctl.get()
        // label "160" يمشي على مسار font_pct الحقيقي؛ أي مقياس تاني بيتفرض على الموارد للاختبار فقط.
        if (label != "160") {
            @Suppress("DEPRECATION")
            a.resources.updateConfiguration(Configuration(a.resources.configuration).apply{fontScale=scale},a.resources.displayMetrics)
        }
        ctl.setup()
        val nav=a.findViewById<ViewGroup>(R.id.mh_tabbar); nav.getChildAt(4).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(a.supportFragmentManager.findFragmentById(R.id.container) is ReviewedMoreScreen)
        assertTrue(nav.getChildAt(4).isSelected);assertFalse(nav.getChildAt(0).isSelected)
        val root=a.window.decorView;val w=1080;val h=2280
        root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));root.layout(0,0,w,h)
        for(i in 0 until nav.childCount) {
            val v=nav.getChildAt(i) as ViewGroup; val t=v.getChildAt(1) as TextView
            assertEquals(t.text.toString(),1,t.layout.lineCount)
            assertEquals(t.text.toString(),t.text.length,t.layout.getLineEnd(0))
            assertTrue(t.bottom <= v.height);assertTrue(t.layout.getLineWidth(0)<=t.width-t.paddingLeft-t.paddingRight+1)
        }
        val file=File("/downloads/more-reviewed-$label.png");val bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);root.draw(Canvas(bmp))
        file.outputStream().use { assertTrue(bmp.compress(Bitmap.CompressFormat.PNG,100,it)) };bmp.recycle()
        ctl.pause().stop().destroy()
    }

    private fun findRow(v: View, title: String): View? {
        if (v is ViewGroup) for (i in 0 until v.childCount) {
            val c = v.getChildAt(i)
            if (c is LinearLayout && c.isClickable && c.contentDescription == title) return c
            findRow(c, title)?.let { return it }
        }
        return null
    }

    @Test fun routes() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup(); val a = ctl.get()
        val nav = a.findViewById<ViewGroup>(R.id.mh_tabbar)
        nav.getChildAt(4).performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(a.supportFragmentManager.findFragmentById(R.id.container) is ReviewedMoreScreen)
        val expected = listOf(
            "المصحف" to com.daftari.app.quran.MushafFragment::class.java,
            "الحديث" to com.daftari.app.library.Hadith2Screen::class.java,
            "التفسير" to com.daftari.app.tools.Tafsir3Screen::class.java,
            "التلاوة" to com.daftari.app.quran.QuranFragment::class.java,
            "الحفظ والختمة" to com.daftari.app.hifz.PracticeScreen::class.java,
            "القبلة" to com.daftari.app.tools.QiblaScreen::class.java,
            "الإعدادات" to com.daftari.app.ui.misc.SettingsScreen::class.java,
            "عن دفتري" to com.daftari.app.ui.misc.LicensesScreen::class.java,
            "كل الأبواب والأدوات" to com.daftari.app.ui.doors.DoorsGridFragment::class.java,
            // «النسخ الاحتياطي» رجع بعد ما MoreFragment بقى اسمه «الإعدادات والنسخ الاحتياطي»،
            // فبقى واضح إن الصف بيفتح إيه.
            "النسخ الاحتياطي" to com.daftari.app.ui.misc.MoreFragment::class.java
        )
        for ((title, cls) in expected) {
            val row = findRow(a.window.decorView, title)
            assertNotNull("صف مفقود: $title", row)
            row!!.performClick(); shadowOf(android.os.Looper.getMainLooper()).idle()
            val cur = a.supportFragmentManager.findFragmentById(R.id.container)
            assertTrue("$title فتح ${cur?.javaClass?.name} بدل ${cls.name}", cls.isInstance(cur))
            a.supportFragmentManager.popBackStackImmediate(); shadowOf(android.os.Looper.getMainLooper()).idle()
            assertTrue("الرجوع من $title مارجّعش المزيد", a.supportFragmentManager.findFragmentById(R.id.container) is ReviewedMoreScreen)
        }
        ctl.pause().stop().destroy()
    }

    /** 160% هو سقف font_pct الفعلي: يُضبط قبل إنشاء الـActivity عشان attachBaseContext يقراه. */
    @Test fun pct160() {
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        ctx.getSharedPreferences("daftari_tools", android.content.Context.MODE_PRIVATE).edit().putInt("font_pct", 160).apply()
        render(1f, "160")
    }

    @Test fun normal()=render(1f,"100")
    @Test fun large()=render(2f,"200")
}
