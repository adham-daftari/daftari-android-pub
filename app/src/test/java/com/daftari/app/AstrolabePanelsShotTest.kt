package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.fragment.app.Fragment
import com.daftari.app.quran.MushafFragment
import com.daftari.app.ui.design.AstrolabePrayerPanel
import com.daftari.app.ui.misc.SabhaFragment
import org.junit.Test
import org.junit.Assert.assertNotNull
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[33], application=DaftariApp::class, qualifiers="ar-w390dp-h844dp-xxhdpi")
class AstrolabePanelsShotTest {
    private fun shot(name:String,f:Fragment){
        val ctl=Robolectric.buildActivity(MainActivity::class.java).setup(); val a=ctl.get()
        a.supportFragmentManager.beginTransaction().replace(R.id.container,f).commitNow()
        val w=1170;val h=2532;val r=a.window.decorView
        repeat(if(name=="mushaf") 30 else 2){
            shadowOf(android.os.Looper.getMainLooper()).idle()
            r.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));r.layout(0,0,w,h)
            if(name=="mushaf") Thread.sleep(30)
        }
        assertNotNull(f.view)
        val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);r.draw(Canvas(b))
        File("/downloads/native-panel-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG,100,it) };b.recycle()
        ctl.pause().stop().destroy()
    }
    @Test fun home()=shot("home",AstrolabePrayerPanel.open(false))
    @Test fun prayer()=shot("prayer",AstrolabePrayerPanel.open(true))
    @Test fun sabha()=shot("sabha",SabhaFragment())
    @Test fun mushaf()=shot("mushaf",MushafFragment.new(1))
}
