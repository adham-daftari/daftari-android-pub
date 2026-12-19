package com.daftari.app

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.daftari.app.ui.design.ThemeStore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar-w360dp-h760dp-xxhdpi")
class DiagTest {
    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()
    private fun dump(v: View, d: Int = 0): String {
        val sb = StringBuilder()
        val pad = "  ".repeat(d)
        sb.append(pad).append(v.javaClass.simpleName)
        if (v is TextView) sb.append(" text=").append(v.text)
        sb.append(" clickable=").append(v.isClickable).append(" vis=").append(v.visibility)
        sb.append("\n")
        if (v is ViewGroup) for (i in 0 until v.childCount) sb.append(dump(v.getChildAt(i), d + 1))
        return sb.toString()
    }

    @Test fun diag() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        ThemeStore(ctx).tourSeen = false
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        val f = a.supportFragmentManager.findFragmentById(R.id.container)
        println("CONTAINER=" + f?.javaClass?.name)
        println("TREE:\n" + dump(a.window.decorView).take(4000))

        // 1) معاملة استبدال مباشرة
        try {
            val target = com.daftari.app.ui.doors.Routes.open("LibraryFragment")
            println("ROUTE LibraryFragment=" + target?.javaClass?.name)
            a.supportFragmentManager.beginTransaction().replace(R.id.container, target!!).addToBackStack(null).commitNowAllowingStateLoss()
            idle()
            println("AFTER PUSH=" + a.supportFragmentManager.findFragmentById(R.id.container)?.javaClass?.name)
        } catch (e: Throwable) {
            println("PUSH ERROR: " + e)
            e.printStackTrace(System.out)
        }
    }

    @Test fun diagMore() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        ThemeStore(ApplicationProvider.getApplicationContext<Context>()).tourSeen = true
        a.supportFragmentManager.beginTransaction().replace(R.id.container, com.daftari.app.ui.misc.MoreFragment()).commitNow()
        idle()
        val f = a.supportFragmentManager.findFragmentById(R.id.container)
        println("MORE=" + f?.javaClass?.name + " view=" + (f?.view != null))
        println("MORE TREE:\n" + dump(a.window.decorView).take(3000))
    }
}
