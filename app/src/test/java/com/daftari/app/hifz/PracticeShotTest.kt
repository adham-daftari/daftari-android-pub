package com.daftari.app.hifz

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import com.daftari.app.DaftariApp
import com.daftari.app.MainActivity
import com.daftari.app.R
import com.daftari.app.quran.QuranDb
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[33],application=DaftariApp::class,qualifiers="ar-w390dp-h844dp-xxhdpi")
class PracticeShotTest {
    private fun render(tab: Int,name: String) {
        val ctl=Robolectric.buildActivity(MainActivity::class.java).setup()
        val a=ctl.get(); val z=ZoneId.systemDefault()
        val yesterday=Clock.fixed(Instant.now().minusSeconds(86400),ZoneOffset.UTC)
        PracticeStore(a,yesterday).use { db ->
            val refs=QuranDb.ayahs(a,67).map { PracticeStore.Ref(67,it.first) }
            db.startPlan("plan",67,3,z,refs)
            val d=requireNotNull(db.planDay()); db.memorize("memo","plan",d.date,d.pending.take(2))
            val ed=PracticeEdition.load(a); db.setDeadline("read",ed,z,30); db.confirmReading("confirm",ed,0,13)
        }
        val fragment=PracticeScreen.open(tab)
        a.supportFragmentManager.beginTransaction().replace(R.id.container,fragment).commitNow()
        val root=a.window.decorView
        val w=1170;val h=2532
        root.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY)); root.layout(0,0,w,h)
        val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888); root.draw(Canvas(b))
        File("/downloads/practice-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG,100,it) }; b.recycle()
        ctl.pause().stop().destroy()
    }
    @Test fun plan() = render(0,"plan")
    @Test fun review() = render(1,"review")
    @Test fun khatma() = render(2,"khatma")
}
