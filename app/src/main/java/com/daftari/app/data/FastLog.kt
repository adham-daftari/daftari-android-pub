package com.daftari.app.data

import android.content.Context
import com.daftari.app.CrashGuard
import com.daftari.app.tools.T
import org.json.JSONObject

/**
 * **مصدر واحد لأيام الصيام.** ١٥ ديسمبر ٢٠٢٦.
 *
 * كان في مكانين: `Prefs.fastingDays()` بتكتبه شاشة رمضان، و`T.Store("fastlog")` بيكتبه سجل
 * الصيام في الأدوات. يعني **رقمين لنفس الحقيقة على شاشتين**، والمستخدم بيشوف رقمين متعارضين.
 *
 * القرار: **`fastlog` هو المصدر** — لأنه مسجّل في `T.STORE_KEYS`، يعني داخل النسخة الاحتياطية
 * والاستيراد والمسح. أيام `Prefs` **مش** داخل النسخة، فكانت بتضيع مع أي استرجاع.
 *
 * **والأيام القديمة بتتنقل مرة واحدة** عند أول قراءة. من غير النقلة دي، أول ما الشاشتين
 * يقراوا من `fastlog` بيانات المستخدم القديمة تختفي — **وده أسوأ من العيب اللي بنصلحه**.
 * وعلامة النقلة مخزّنة، عشان اليوم اللي المستخدم يشيله ما يرجعش تاني من `Prefs`.
 */
object FastLog {
    private const val STORE = "fastlog"
    private const val MIGRATED = "fastlog_migrated"

    fun days(ctx: Context): Set<String> {
        migrate(ctx)
        return try {
            T.Store(ctx, STORE).list().map { it.optString("d") }.filter { it.isNotBlank() }.toSet()
        } catch (e: Throwable) { CrashGuard.log(e); emptySet() }
    }

    fun has(ctx: Context, iso: String): Boolean = iso in days(ctx)

    /** يضيف اليوم أو يشيله. بيرجّع الحالة الجديدة: `true` = متسجّل صيامه. */
    fun toggle(ctx: Context, iso: String): Boolean {
        migrate(ctx)
        return try {
            val st = T.Store(ctx, STORE)
            val on = st.list().any { it.optString("d") == iso }
            if (on) st.save(st.list().filter { it.optString("d") != iso })
            else st.add(JSONObject().put("d", iso))
            !on
        } catch (e: Throwable) { CrashGuard.log(e); false }
    }

    private fun migrate(ctx: Context) {
        try {
            val p = Prefs(ctx)
            if (p.getB(MIGRATED, false)) return
            val old = p.fastingDays()
            if (old.isNotEmpty()) {
                val st = T.Store(ctx, STORE)
                val have = st.list().map { it.optString("d") }.toSet()
                for (d in old) if (d.isNotBlank() && d !in have) st.add(JSONObject().put("d", d))
            }
            p.putB(MIGRATED, true)
        } catch (e: Throwable) { CrashGuard.log(e) }
    }
}
