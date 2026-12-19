package com.daftari.app

import android.view.View
import android.view.ViewGroup
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * فهرس «المزيد»: كل صف في الفهرس لازم يفتح شاشة حقيقية فيها محتوى — مش صف بلا وجهة.
 *
 * السبب: الفهرس ده اتبني من `Modules.ALL` (١٩ وحدة) بعد ما كان ١٢ صف، والمستخدم قال إن ١٢ كان
 * قليل وحسّ بيه. أي صف هنا بيفتح نفس المصنع اللي شبكة الرئيسية بتستخدمه، فلو وحدة اتغيّر اسمها
 * أو مصنعها باظ، الاختبار ده بيمسكها قبل ما المستخدم يدوس عليها.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = DaftariApp::class, qualifiers = "ar")
class MoreIndexRegressionTest {

    private fun count(v: View): Int =
        if (v is ViewGroup) 1 + (0 until v.childCount).sumOf { count(v.getChildAt(it)) } else 1

    @Test
    fun everyIndexRowOpensARealScreen() {
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val mods = com.daftari.app.ui.design.Modules.ALL
        assertTrue("فهرس المزيد لازم يكون ١٩ وحدة على الأقل", mods.size >= 19)

        for (m in mods) {
            val f = m.make()
            assertNotNull("المصنع رجّع null للوحدة: ${m.label}", f)
            act.openFragment(f)
            ShadowLooper.idleMainLooper()
            val v = act.supportFragmentManager.findFragmentById(R.id.container)?.view
            assertNotNull("الشاشة ما اتركبتش للوحدة: ${m.label} (${f.javaClass.simpleName})", v)
            assertTrue("الشاشة فاضية من غير عناصر: ${m.label}", count(v!!) > 3)
        }
    }
}
