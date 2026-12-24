package com.daftari.app.tools

import com.daftari.app.ui.design.ScopedPalette
import com.daftari.app.ui.design.Depth

import android.content.Context
import android.media.MediaPlayer
import android.widget.LinearLayout
import com.daftari.app.CrashGuard
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.library.HadithStore
import com.daftari.app.quran.QuranDb
import com.daftari.app.ui.design.Ui
import org.json.JSONObject

/**
 * وحدة «الدعاء والرقية».
 * كل نص هنا من بيانات مضمّنة لها مصدر مكتوب تحته: آيات من نص Tanzil (CC BY 3.0)،
 * وأدعية وأحاديث بأرقامها من بيانات الصحيحين المضمّنة، وصوت من OpenDua (CC BY 4.0).
 * مفيش أي نص مكتوب من عند المساعد في الشاشة دي.
 */
class DuaScreen : ToolScreen() {
    override val screenTitle = "الدعاء والرقية"
    private var mp: MediaPlayer? = null
    private var playingId: String? = null

    override fun render(ctx: Context, col: LinearLayout) {
        this.col = col
        val prefs = Prefs(ctx)
        fun card() = ScopedPalette.creamCard(Ui.card(ctx))
        fun title(text: String) = ScopedPalette.creamText(Ui.heading(ctx, text))
        fun body(text: String, size: Float) = ScopedPalette.creamText(Ui.body(ctx, text, size))
        fun note(text: String) = ScopedPalette.creamText(Ui.muted(ctx, text), secondary = true)
        fun source(text: String) = ScopedPalette.creamText(Ui.source(ctx, text), secondary = true)
        col.addView(Ui.muted(ctx, "كل نص هنا تحته سطر مصدره. وما ليس له مصدر لا يُعرض."))

        // ١) أدعية مأثورة من البيانات المضمّنة
        val dua = card()
        dua.addView(title("أدعية وأذكار مأثورة"))
        try {
            val arr = org.json.JSONArray(ctx.assets.open("dhikr.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val items = arr.optJSONObject(0)?.optJSONArray("items") ?: org.json.JSONArray()
            for (i in 0 until items.length()) {
                val o = items.getJSONObject(i)
                // نص شرعي → الخط النسخي (أميري/daftari_meem)، مش خط الواجهة (١٧ ديسمبر ٢٠٢٦).
                dua.addView(ScopedPalette.creamText(Depth.naskhText(ctx, o.optString("t"), 16f)))
                dua.addView(source(o.optString("ref")))
                dua.addView(Ui.divider(ctx))
            }
            if (items.length() == 0) dua.addView(note("لم يُضف بعد — يحتاج مراجع"))
        } catch (e: Throwable) { CrashGuard.log(e); dua.addView(note("لم يُضف بعد — يحتاج مراجع")) }
        col.addView(dua)

        // ٢) الرقية من القرآن (نص Tanzil) — الآيات تُقرأ من قاعدة القرآن المضمّنة
        val rq = card()
        rq.addView(title("الرقية من القرآن"))
        try {
            val o = JSONObject(ctx.assets.open("ruqya.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val verses = o.optJSONArray("verses") ?: org.json.JSONArray()
            for (i in 0 until verses.length()) {
                val v = verses.getJSONObject(i)
                val sura = v.optInt("s"); val from = v.optInt("a"); val to = v.optInt("b")
                rq.addView(title(v.optString("t")))
                val ayahs = QuranDb.ayahs(ctx, sura).filter { it.first in from..to }
                for (a in ayahs) rq.addView(ScopedPalette.creamText(Ui.quran(ctx, "﴿" + a.second + "﴾", 17f)))
                rq.addView(source("سورة " + QuranDb.SURA_NAMES[sura - 1] + " — الآية " +
                    U.digits(if (from == to) "$from" else "$from-$to")))
                rq.addView(source("\u2066Tanzil (CC BY 3.0)\u2069"))
                rq.addView(Ui.divider(ctx))
            }
        } catch (e: Throwable) { CrashGuard.log(e); rq.addView(note("لم يُضف بعد — يحتاج مراجع")) }
        col.addView(rq)

        // ٢-ب) آيات موضوعية — مكتبة الآيات (٣٢ قسمًا، المراجع فقط والنص من quran.db).
        //      أقسامنا الستة فوق زي ما هي؛ ده إضافة، مش بديل.
        val tp = card()
        tp.addView(title("آيات موضوعية"))
        tp.addView(note("فهرس آيات مرتّبة بالموضوع — مش رقية. الرقية في القسم اللي فوق. المراجع بس هي المخزّنة، والنص بيتقرا من قاعدة القرآن. الاختيار والترتيب من مصدره."))
        try {
            val o = JSONObject(ctx.assets.open("ruqya.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val topics = o.optJSONArray("topics") ?: org.json.JSONArray()
            for (i in 0 until topics.length()) {
                val t = topics.getJSONObject(i)
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    setPadding(0, T.dp(ctx, 8), 0, T.dp(ctx, 8))
                }
                row.addView(body(t.optString("t"), 14f), LinearLayout.LayoutParams(0, -2, 1f))
                // ٢٠ ديسمبر ٢٠٢٦ — «٧ آية» عربي غلط: ٣–١٠ بياخدوا جمع (آيات)، والباقي مفرد.
                val n = t.optInt("n")
                row.addView(source(U.digits(n.toString()) + if (n in 3..10) " آيات" else " آية"))
                val idx = i
                row.isClickable = true
                row.setOnClickListener {
                    try { T.push(this@DuaScreen, AyahTopicScreen(idx)) } catch (e: Throwable) { CrashGuard.log(e) }
                }
                tp.addView(row)
                tp.addView(Ui.divider(ctx))
            }
            tp.addView(source(topics.optJSONObject(0)?.optString("source") ?: ""))
        } catch (e: Throwable) { CrashGuard.log(e); tp.addView(note("لم يُضف بعد — يحتاج مراجع")) }
        col.addView(tp)

        // ٣) الرقية من السنة: النص من بيانات البخاري المضمّنة، والإسناد بيظهر مع النص بس
        val sn = card()
        sn.addView(title("الرقية من السنة"))
        try {
            val o = JSONObject(ctx.assets.open("ruqya.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val had = o.optJSONArray("hadith") ?: org.json.JSONArray()
            for (i in 0 until had.length()) {
                val h = had.getJSONObject(i)
                val key = h.optString("book"); val n = h.optString("n")
                sn.addView(title(h.optString("t")))
                val found = try { HadithStore.find(ctx, key, n) } catch (e: Throwable) { CrashGuard.log(e); null }
                if (found != null) {
                    sn.addView(ScopedPalette.creamText(Depth.naskhText(ctx, found.second, 15f)))
                    // ٢٤ ديسمبر ٢٠٢٦ — الحبّة **جوه** الشرط، وبلا رقم.
                    // (أ) كانت برّه: لو `find` رجّع null كان المستخدم بيشوف «صحيح البخاري، رقم ٥٠١٧»
                    //     ومفيش تحتها ولا كلمة — إسناد لحاجة مش معروضة، وده أسوأ من رقم غلط.
                    // (ب) والرقم اتشال: `n` جاي من `ruqya.json` وبيتحل على بيانات `fawazahmed0`
                    //     المضمّنة، و`LibNote.HADITH` نفسه بيقول إن الترقيم ده ممكن يختلف عن
                    //     الطبعات المطبوعة. رقم مش متحقق ملزوق باسم كتاب صريح = إسناد كاذب.
                    sn.addView(Depth.goldPill(ctx, if (key == "bukhari") "صحيح البخاري" else key).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = T.dp(ctx, 6) }
                    })
                } else {
                    // الشاشة ما تسكتش: تقول إن النص مش موجود، ومتقولش اسم الكتاب كأنه إسناد.
                    sn.addView(note("الحديث مش موجود في النسخة المضمّنة — الإسناد بيظهر مع النص بس."))
                }
                sn.addView(Ui.divider(ctx))
            }
        } catch (e: Throwable) { CrashGuard.log(e); sn.addView(note("لم يُضف بعد — يحتاج مراجع")) }
        col.addView(sn)

        // ٤) سماع: ملفات OpenDua كما نُشرت، برخصتها
        val au = card()
        au.addView(title("سماع"))
        try {
            val o = JSONObject(ctx.assets.open("opendua/sources.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val clips = o.optJSONArray("clips") ?: org.json.JSONArray()
            for (i in 0 until clips.length()) {
                val c = clips.getJSONObject(i)
                val id = c.optString("id")
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(Ui.buttonSecondary(ctx, if (playingId == id) "إيقاف" else "تشغيل") {
                    if (playingId == id) stop() else play(ctx, "opendua/$id.mp3", id)
                }.apply {
                    setTextColor(ScopedPalette.NAVY)
                    (background as? android.graphics.drawable.GradientDrawable)?.setStroke(T.dp(ctx, 2), ScopedPalette.GOLD)
                })
                val label = c.optString("text_in_opendua")
                if (label.isNotBlank()) row.addView(body(label, 14f))
                au.addView(row)
            }
            // ١٩ ديسمبر ٢٠٢٦: المقاطع اتشالت من الحزمة بقرار صاحبه — مش بنعرض إسناد
            // لصوت مش موجود، ومش بنسيب زرار بيشغّل ملف اتشال.
            if (clips.length() == 0) au.addView(note("مفيش مقاطع مسجّلة مضمّنة — المقاطع القديمة اتشالت. الدعاء بيتقرأ على الشاشة."))
            else {
                au.addView(source(o.optString("credit")))
                au.addView(source("OpenDua audio — رخصة " + o.optString("licence") + " — الملفات كما نُشرت"))
            }
        } catch (e: Throwable) { CrashGuard.log(e); au.addView(note("لم يُضف بعد — يحتاج مراجع")) }
        col.addView(au)
    }

    private fun play(ctx: Context, asset: String, id: String) {
        val gate = com.daftari.app.build.sys.SysBAudio.claimLicensed(ctx, asset.substringAfterLast('/'))
        if (!gate.allowed) { T.toast(ctx, gate.reason); return }
        try {
            stop()
            val afd = ctx.assets.openFd(asset)
            mp = MediaPlayer().apply {
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length); afd.close()
                setOnCompletionListener { playingId = null }
                prepare(); start()
            }
            playingId = id
        } catch (e: Throwable) { CrashGuard.log(e); T.toast(ctx, "تعذّر تشغيل الملف.") }
    }

    private fun stop() {
        try { mp?.stop(); mp?.release() } catch (e: Throwable) { CrashGuard.log(e) }
        mp = null; playingId = null
        com.daftari.app.build.sys.SysBAudio.release()
    }

    override fun onDestroyView() { stop(); super.onDestroyView() }
}
