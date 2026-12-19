package com.daftari.app.library

import android.os.Handler
import android.os.Looper

/**
 * تأخير البحث في مكتبة فيها 24 كتاب: البحث على كل حرف بيعمل طابور استعلامات،
 * وحرف واحد بيرجّع نص المكتبة. القواعد: 250 مللي تأخير، أقل من حرفين ما بيبحثش،
 * والاستعلام السابق بيتلغي لما حرف جديد يدخل.
 */
class SearchDebounce(
    private val delayMs: Long = 250,
    private val minChars: Int = 2,
    private val handler: Handler = Handler(Looper.getMainLooper())
) {
    private var pending: Runnable? = null

    /** عدد الاستعلامات اللي اطلقت فعلًا — للاختبار. */
    var fired = 0
        private set

    fun submit(raw: String, fire: (String) -> Unit) {
        pending?.let { handler.removeCallbacks(it) }
        pending = null
        val q = raw.trim()
        if (q.length < minChars) return
        val r = Runnable { fired++; fire(raw) }
        pending = r
        handler.postDelayed(r, delayMs)
    }

    fun cancel() {
        pending?.let { handler.removeCallbacks(it) }
        pending = null
    }
}
