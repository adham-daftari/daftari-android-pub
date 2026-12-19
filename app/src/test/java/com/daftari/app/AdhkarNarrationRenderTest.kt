package com.daftari.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import com.daftari.app.library.Adhkar2
import com.daftari.app.library.AdhkarBabScreen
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
 * مداخل `narration` الثلاثة (hisn-238 · 242 · 266): المتن فاضي بقصد والحكاية في `context`.
 * الهدف: نثبت من الرندر نفسه إن الكارت مش بيطلع فاضي، وإن `context` و`display_note_ar` بيتعرضوا.
 * دي رندر من الكود (Robolectric) مش من جهاز.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w320dp-h760dp-xxhdpi")
class AdhkarNarrationRenderTest {

    private val ids = listOf("hisn-238", "hisn-242", "hisn-266")

    @Test
    fun threeNarrationCards() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        val d = a.resources.displayMetrics.density
        val w = (320 * d).toInt()
        val h = (640 * d).toInt()

        for (id in ids) {
            val group = Adhkar2.groups(a).first { g -> g.entries.any { it.id == id } }
            val entry = group.entries.first { it.id == id }
            println("NARR id=$id typeTextBlank=${entry.text.isBlank()} contextChars=${entry.context.length} noteChars=${entry.displayNote.length} displayChars=${entry.displayText.length}")
            assertTrue("$id: المتن فاضي والحكاية كمان", entry.displayText.isNotBlank())

            val f = AdhkarBabScreen.make(group.name)
            a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
            repeat(10) { shadowOf(Looper.getMainLooper()).idle() }

            val root = a.window.decorView
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)

            var sv: ScrollView? = null
            var target: TextView? = null
            var note: TextView? = null
            val head = entry.context.take(14)
            fun walk(v: View) {
                if (v is ScrollView && sv == null) sv = v
                if (v is TextView) {
                    val t = v.text?.toString() ?: ""
                    if (target == null && head.isNotBlank() && t.contains(head)) target = v
                    if (note == null && entry.displayNote.isNotBlank() && t.contains(entry.displayNote.take(14))) note = v
                }
                if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
            walk(root)
            assertTrue("$id: نص الحكاية مش ظاهر على الكارت", target != null)
            assertTrue("$id: display_note_ar مش ظاهر على الكارت", note != null)

            var y = 0
            var cur: View? = target
            while (cur != null && cur !== sv) { y += cur.top; cur = cur.parent as? View }
            val scroll = sv!!
            scroll.scrollTo(0, (y - (12 * d).toInt()).coerceAtLeast(0))
            repeat(4) { shadowOf(Looper.getMainLooper()).idle() }
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, w, h)

            val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(b))
            val out = File("/downloads/adhkar-$id.png")
            out.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            b.recycle()
            println("NARR_SHOT $id " + w + "x" + h + " bytes=" + out.length())
            assertTrue("$id: الصورة فاضية", out.length() > 5000)
        }
        ctl.pause().stop().destroy()
    }

    /**
     * كارت فيه رقم مصدر ظاهر (dhikr-011 ← البخاري 5964) — للتأكد إن الرقم الجديد هو اللي بيتعرض.
     *
     * 14 ديسمبر 2026: التست ده كان بيدوّر على `dhikr-041` و`6007` ويفشل بـ
     * `NoSuchElementException: Collection contains no element matching the predicate`.
     * السبب إن `dhikr-041` مش موجودة في الحزمة أصلًا: معرّفات الأذكار في v44 هي
     * dhikr-001..dhikr-062 بـ٤٣ فتحة فقط (041 ناقصة)، و`number` مش حقل على الذكر
     * نفسه لكن جوه `source.number`. فالتست كان بيقيس حاجة مش موجودة، مش إن الشاشة ناقصة.
     */
    @Test
    fun sourceNumberCard() {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        val d = a.resources.displayMetrics.density
        val w = (320 * d).toInt(); val h = (640 * d).toInt()
        val id = "dhikr-011"
        val group = Adhkar2.groups(a).first { g -> g.entries.any { it.id == id } }
        val entry = group.entries.first { it.id == id }
        println("SRC id=$id number=" + entry.number + " source=" + entry.source + " bab=" + entry.bab)
        assertTrue("رقم المصدر مش 5964", entry.number == 5964)
        val f = AdhkarBabScreen.make(group.name)
        a.supportFragmentManager.beginTransaction().replace(R.id.container, f).commitNow()
        repeat(10) { shadowOf(Looper.getMainLooper()).idle() }
        val root = a.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        var sv: ScrollView? = null
        var target: TextView? = null
        val shownNumber = U.digits(entry.number!!.toString())
        var numberShown = false
        fun walk(v: View) {
            if (v is ScrollView && sv == null) sv = v
            if (v is TextView) {
                val t = v.text?.toString() ?: ""
                if (t.contains(shownNumber)) numberShown = true
                if (target == null && entry.text.isNotBlank() && t.contains(entry.text.take(14))) target = v
            }
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        println("SRC numberShownOnScreen=" + numberShown + " cardFound=" + (target != null))
        assertTrue("الرقم " + shownNumber + " مش ظاهر على الشاشة", numberShown)
        var y = 0; var cur: View? = target
        while (cur != null && cur !== sv) { y += cur.top; cur = cur.parent as? View }
        val scroll = sv!!
        scroll.scrollTo(0, (y - (12 * d).toInt()).coerceAtLeast(0))
        repeat(4) { shadowOf(Looper.getMainLooper()).idle() }
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(b))
        val out = File("/downloads/adhkar-dhikr-011.png")
        out.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
        println("SRC_SHOT " + out.length())
        ctl.pause().stop().destroy()
    }
}
