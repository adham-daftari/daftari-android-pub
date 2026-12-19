package com.daftari.app.ui.design

import android.view.MotionEvent
import android.view.View
import com.daftari.app.CrashGuard
import com.daftari.app.quran.FocusMode

/**
 * وضع التركيز في القراءة (البند ٩ من ضياء) على أي شاشة قراءة — قارئ السورة والمكتبة،
 * زي المصحف: ضغطة تُخفي عناصر الواجهة وتعيدها، القرص بالإصبعين يغيّر حجم النص،
 * والسحب من الحافة يقلّب. المنطق الخالص في [FocusMode]، وده التوصيل بالأندرويد.
 */
object FocusTouch {

    /** مجموعة عناصر واجهة تظهر وتختفي مع بعض. الإخفاء فوري والإظهار بتلاشٍ خفيف. */
    class Chrome(private val views: List<View>) {
        var visible = true
            private set

        fun set(show: Boolean) {
            visible = show
            for (v in views) {
                try {
                    v.animate().cancel()
                    if (show) {
                        v.visibility = View.VISIBLE
                        v.alpha = 0f
                        v.animate().alpha(1f).setDuration(160).start()
                    } else {
                        v.alpha = 1f
                        v.visibility = View.GONE
                    }
                } catch (e: Throwable) { CrashGuard.log(e) }
            }
        }

        fun toggle() = set(FocusMode.chromeVisibleAfterTap(visible))
    }

    /**
     * يربط الإيماءات بـ[host]. كل شيء داخل try/catch فمافيش إيماءة تُسقط الشاشة.
     * [onTurn] بياخد ‎-١‎ (السابق) أو +١ (التالي) وبيتنادى بس لو الحركة أفقية وكفاية من الحافة.
     */
    fun attach(host: View, chrome: Chrome, onPinch: ((Float) -> Unit)? = null, onTurn: ((Int) -> Unit)? = null) {
        try {
            val ctx = host.context
            val pinch = android.view.ScaleGestureDetector(ctx, object : android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(d: android.view.ScaleGestureDetector): Boolean {
                    try { onPinch?.invoke(d.scaleFactor) } catch (x: Throwable) { CrashGuard.log(x) }
                    return true
                }
            })
            // الضغطة بتتحسب من حركة الإصبع نفسها (مش من GestureDetector): أول ضغطة على بعض
            // الشاشات كانت بتتاكل قبل ما الـGestureDetector يسخن، فالضغطة كانت بتضيع مرة.
            val slop = android.view.ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()
            var downX = 0f; var downY = 0f; var downEdge = 0; var downAt = 0L
            host.setOnTouchListener { v, e ->
                try {
                    pinch.onTouchEvent(e)
                    when (e.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = e.x; downY = e.y; downEdge = FocusMode.edgeOf(e.x, v.width)
                            downAt = android.os.SystemClock.uptimeMillis()
                        }
                        MotionEvent.ACTION_UP -> {
                            val dx = e.x - downX; val dy = e.y - downY
                            val moved = kotlin.math.abs(dx) > slop || kotlin.math.abs(dy) > slop
                            val quick = android.os.SystemClock.uptimeMillis() - downAt < 400
                            if (!moved && quick) {
                                chrome.toggle()
                            } else if (onTurn != null && kotlin.math.abs(dy) < kotlin.math.abs(dx)) {
                                val dir = FocusMode.turnFor(downEdge, dx, v.width)
                                if (dir != 0) onTurn.invoke(dir)
                            }
                        }
                    }
                } catch (x: Throwable) { CrashGuard.log(x) }
                false
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
}
