package com.daftari.app.ui.design

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.ScrollView
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard

/**
 * قاعدة عامة (v8): كل شاشة تحتفظ بمكانها.
 * - الخروج من شاشة والرجوع لها (زر الرجوع، فتح تفصيل والرجوع، تبديل تبويب) يرجعك لنفس النقطة.
 * - تدوير الشاشة أو رجوع التطبيق من الخلفية كذلك.
 * الطريقة: أول قائمة/تمرير في الشاشة بياخد معرّفًا ثابتًا مشتقًا من الشاشة ووسائطها،
 * وموضعه يُحفظ في تفضيلات محلية ويُرجع عند إعادة البناء. لا يمس أي منطق أو بيانات.
 */
object ScrollKeeper {
    private const val PREFS = "daftari_scroll"

    fun keyOf(f: Fragment): String {
        val a = f.arguments
        val extra = if (a == null) "" else a.keySet().sorted().joinToString("|") { k -> k + "=" + a.get(k).toString() }
        return f.javaClass.name + "#" + extra
    }

    /** يربط الشاشة بموضعها: يسترجع فورًا، ويحفظ عند الخروج */
    fun bind(f: Fragment) {
        try {
            val root = f.view ?: return
            val ctx = f.requireContext()
            val key = keyOf(f)
            val target = findScrollable(root) ?: return
            // معرّف ثابت يخلّي نظام أندرويد نفسه يحفظ الموضع عند تدوير الشاشة
            val stableId = (key.hashCode() and 0x00FFFFFF) or 0x01000000
            if (target.id == View.NO_ID) target.id = stableId
            val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val saved = sp.getInt(key, -1)
            if (saved > 0) target.post { try { scrollTo(target, saved) } catch (e: Throwable) { CrashGuard.log(e) } }
            target.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {}
                override fun onViewDetachedFromWindow(v: View) {
                    try { sp.edit().putInt(key, positionOf(target)).apply() } catch (e: Throwable) { CrashGuard.log(e) }
                }
            })
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    /** يحفظ موضع شاشة معيّنة الآن (قبل استبدالها أو عند onPause) */
    fun save(f: Fragment) {
        try {
            val root = f.view ?: return
            val target = findScrollable(root) ?: return
            f.context?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()
                ?.putInt(keyOf(f), positionOf(target))?.apply()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    fun saveAll(list: List<Fragment>) { list.forEach { save(it) } }

    private fun positionOf(v: View): Int = when (v) {
        is ScrollView -> v.scrollY
        is NestedScrollView -> v.scrollY
        is AbsListView -> v.firstVisiblePosition
        is androidx.recyclerview.widget.RecyclerView -> (v.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager)?.findFirstVisibleItemPosition() ?: 0
        else -> 0
    }

    private fun scrollTo(v: View, y: Int) {
        when (v) {
            is ScrollView -> v.scrollTo(0, y)
            is NestedScrollView -> v.scrollTo(0, y)
            is AbsListView -> v.setSelection(y)
            is androidx.recyclerview.widget.RecyclerView -> (v.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager)?.scrollToPositionWithOffset(y, 0)
            else -> v.scrollTo(0, y)
        }
    }

    private fun findScrollable(root: View): View? {
        if (root is ScrollView || root is NestedScrollView || root is AbsListView) return root
        if (root is androidx.recyclerview.widget.RecyclerView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val c = root.getChildAt(i)
                findScrollable(c)?.let { return it }
            }
        }
        return null
    }

    fun bundleOf(f: Fragment): Bundle = Bundle().apply { putString("k", keyOf(f)) }
}
