package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.library.Adhkar2Screen
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[33], application=DaftariApp::class, qualifiers="ar-w360dp-h760dp-night-xxhdpi")
class AdhkarScopedMeemShotTest {
    private fun views(v: View): Sequence<View> = sequence {
        yield(v)
        if(v is ViewGroup) for(n in 0 until v.childCount) yieldAll(views(v.getChildAt(n)))
    }
    @Test fun sourcedMedialMeemWithMarksRetainsTextAndWraps() {
        val ctl=Robolectric.buildActivity(MainActivity::class.java).setup(); val a=ctl.get()
        val fr=Adhkar2Screen(); a.supportFragmentManager.beginTransaction().replace(R.id.container,fr).commitNow()
        val ids=setOf("dhikr-053","dhikr-015","dhikr-038")
        val entries=com.daftari.app.library.Adhkar2.groups(a).flatMap { it.entries }.filter { it.id in ids }
        assertEquals(3,entries.size)
        val root=a.window.decorView; val w=720; val h=1520; val v=View.MeasureSpec.EXACTLY
        fun layout() { root.measure(View.MeasureSpec.makeMeasureSpec(w,v),View.MeasureSpec.makeMeasureSpec(h,v)); root.layout(0,0,w,h) }
        val old=a.resources.getFont(R.font.amiri); val changed=a.resources.getFont(R.font.daftari_meem)
        val rendered=views(fr.requireView()).filterIsInstance<TextView>().toList()
        for (entry in entries) {
            val pieces=listOf(entry.duaText)+entry.otherParts.map { it.second }
            // AyahBreaks بيحط سطر جديد قبل الآية، فالبحث بيتطبع المسافات قبل المقارنة —
            // النص نفسه ما اتغيّرش، اللي اتغيّر أسطر (قرار المصمم 2026-12-13 01:00).
            fun flat(s: String) = s.replace(Regex("\\s+"), " ").trim()
            val tv=rendered.first { t -> pieces.any { part -> part.isNotBlank() && part.any { mark -> mark in '\u064b'..'\u065f' } && flat(t.text.toString()).contains(flat(part)) } }
            val exact=tv.text.toString()
            assertTrue(exact.contains('م')); assertTrue(exact.any { it in '\u064b'..'\u065f' })
            tv.typeface=old; layout(); val oldLayout=tv.layout
            val breaks=(0 until oldLayout.lineCount).map(oldLayout::getLineEnd)
            tv.typeface=changed; layout(); val newLayout=tv.layout
            assertEquals(exact,tv.text.toString())
            assertEquals(breaks,(0 until newLayout.lineCount).map(newLayout::getLineEnd))
            assertEquals(exact.length,newLayout.getLineEnd(newLayout.lineCount-1))
            assertTrue(tv.height >= newLayout.height)
        }
        ctl.pause().stop().destroy()
    }
    @Test fun sameAndroidViewBeforeAfter() {
        val ctl=Robolectric.buildActivity(MainActivity::class.java).setup()
        val a=ctl.get()
        val fr=Adhkar2Screen(); a.supportFragmentManager.beginTransaction().replace(R.id.container,fr).commitNow()
        val scroll=fr.requireView() as ScrollView
        val text=views(scroll).filterIsInstance<TextView>().first { it.text.toString().replace(Regex("\\s+"), " ").contains("فمات") }
        val original=text.text.toString()
        val replacement=text.typeface
        assertEquals(18f, text.textSize / a.resources.displayMetrics.scaledDensity, .05f)
        val root=a.window.decorView; val w=1080; val h=2280
        val v=View.MeasureSpec.EXACTLY
        fun layout() { root.measure(View.MeasureSpec.makeMeasureSpec(w,v),View.MeasureSpec.makeMeasureSpec(h,v)); root.layout(0,0,w,h) }
        var position: Int?=null
        var lines: List<Int>?=null
        for((name, font) in listOf("before" to a.resources.getFont(R.font.amiri), "after" to replacement)) {
            text.typeface=font; layout()
            assertEquals(original,text.text.toString()); val l=text.layout
            val ends=(0 until l.lineCount).map { l.getLineEnd(it) }
            if(lines==null) lines=ends else assertEquals(lines,ends)
            if(position==null) {
                var pos=text.top+l.getLineTop(l.getLineForOffset(text.text.indexOf("فمات")))
                var p=text.parent
                while(p is View && p!==scroll) { pos+=p.top; p=(p as View).parent }
                position=(pos-450).coerceAtLeast(0)
            }
            scroll.scrollTo(0,requireNotNull(position)); val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888); root.draw(Canvas(b))
            File("/downloads/adhkar-scoped-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG,100,it) }; b.recycle()
        }
        ctl.pause().stop().destroy()
    }
}
