package com.daftari.app.podcast

import com.daftari.app.ui.design.Kb
import com.daftari.app.ui.design.ScopedPalette

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.quran.PlayerService
import java.io.File
import java.net.URL

class PodcastsFragment : Fragment() {
    private val h = Handler(Looper.getMainLooper())
    private lateinit var root: LinearLayout
    private var feed: Feed? = null
    private var eps: List<Episode> = emptyList()
    private var query = ""
    private var favOnly = false
    private var alive = true
    private var status: TextView? = null
    private var nowKey: String? = null

    private fun toast(t: String) = Toast.makeText(requireContext(), t, Toast.LENGTH_SHORT).show()
    private fun txt(t: String, size: Float = 14f, color: Int = R.color.ink, bold: Boolean = false) = TextView(requireContext()).apply {
        text = t; textSize = size; setTextColor(resources.getColor(color, null)); if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }
    private fun btn(t: String, f: () -> Unit) = com.google.android.material.button.MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
        text = t; textSize = 12f; setOnClickListener { try { f() } catch (e: Throwable) { CrashGuard.log(e); toast("تعذّر تنفيذ الأمر") } }
    }
    private fun card() = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL; setPadding(28, 22, 28, 22); background = resources.getDrawable(R.drawable.bg_card, null); elevation = 2 * resources.displayMetrics.density
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14 }
    }

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val sv = ScrollView(requireContext())
        sv.clipToPadding = false
        sv.setPadding(0, 0, 0, (26 * resources.displayMetrics.density + 0.5f).toInt())
        root = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 24, 32, 24) }
        sv.addView(root)
        showFeeds()
        return sv
    }


    private fun feedButton(t: String, action: () -> Unit) = btn(t, action).apply {
        setTextColor(ScopedPalette.NAVY)
        strokeColor = android.content.res.ColorStateList.valueOf(ScopedPalette.GOLD)
    }
    private fun showFeeds() {
        feed = null; root.removeAllViews()
        (root.parent as? View)?.setBackgroundColor(ScopedPalette.NAVY)
        root.addView(txt("البودكاست", 22f, R.color.scoped_cream, true))
        root.addView(txt("كل حلقة تُشغَّل من رابط RSS الرسمي للناشر مباشرة؛ التطبيق لا يعيد استضافة أي صوت.", 11f, R.color.scoped_cream))
        for (f in PodcastStore.feeds(requireContext())) {
            val c = ScopedPalette.creamCard(card())
            c.addView(txt(f.title, 16f, R.color.scoped_navy, true)); c.addView(txt(f.publisher, 11f, R.color.scoped_emerald))
            c.addView(feedButton("فتح الحلقات") { openFeed(f) })
            if (!f.builtIn) c.addView(feedButton("حذف") { PodcastStore.removeCustom(requireContext(), f.id); showFeeds() })
            root.addView(c)
        }
        val add = ScopedPalette.creamCard(card())
        add.addView(txt("إضافة بودكاست برابط RSS", 14f, R.color.scoped_navy, true))
        add.addView(txt("ملاحظة: لم أجد رابط RSS رسميًا لأحمد العربي، فلو عندك رابطه الرسمي أضفه هنا.", 11f, R.color.scoped_emerald))
        val et = EditText(requireContext()).apply { hint = "https://…/rss"; inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI; textDirection = View.TEXT_DIRECTION_LTR; setTextColor(ScopedPalette.NAVY); setHintTextColor(ScopedPalette.EMERALD) }
        add.addView(et)
        add.addView(feedButton("إضافة") {
            val u = et.text.toString().trim()
            if (!u.startsWith("https://")) { toast("الرابط لازم يبدأ بـ https://"); return@feedButton }
            if (!com.daftari.app.build.sys.SysBOffline.allowed(requireContext())) { toast("وضع «بلا شبكة» مفعّل — التحقق من الرابط محتاج اتصال."); return@feedButton }
            toast("جاري التحقق من الرابط…")
            Thread {
                val ok = try { PodcastStore.parse(URL(u).readBytes()).isNotEmpty() } catch (e: Throwable) { false }
                h.post { if (alive && isAdded) { if (ok) { PodcastStore.addCustom(requireContext(), u.removePrefix("https://").take(30), u); showFeeds() } else toast("الرابط لا يحتوي على حلقات صالحة") } }
            }.start()
        })
        root.addView(add)
    }

    private fun openFeed(f: Feed) {
        feed = f; root.removeAllViews()
        (root.parent as? View)?.background = null
        root.addView(btn("رجوع للقائمة") { showFeeds() })
        root.addView(txt(f.title, 20f, R.color.heading, true))
        status = txt("جاري تحميل الحلقات…", 12f, R.color.muted); root.addView(status)
        val cache = File(requireContext().filesDir, "podcast_cache_" + f.id + ".xml")
        Thread {
            var note = ""
            var data: ByteArray? = null
            try {
                if (!com.daftari.app.build.sys.SysBOffline.allowed(requireContext())) throw java.io.IOException("offline")
                data = URL(f.url).readBytes(); cache.writeBytes(data)
            } catch (e: Throwable) {
                if (cache.exists()) { data = cache.readBytes(); note = "تعرض آخر نسخة محفوظة (لا يوجد اتصال)." } else note = "تعذّر تحميل الحلقات: تأكد من الإنترنت."
            }
            val list = try { if (data != null) PodcastStore.parse(data) else emptyList() } catch (e: Throwable) { CrashGuard.log(e); note = "تعذّر قراءة بيانات البودكاست."; emptyList() }
            h.post { if (alive && isAdded && feed == f) { eps = list; status?.text = note; renderEpisodes() } }
        }.start()
    }

    private var listBox: LinearLayout? = null
    private fun renderEpisodes() {
        val f = feed ?: return
        if (listBox == null || listBox!!.parent == null) {
            val et = EditText(requireContext()).apply { hint = "ابحث في الحلقات"; imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH; setOnEditorActionListener { v, _, _ -> Kb.hide(v); true } }
            et.addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(s: android.text.Editable?) { query = s.toString(); renderEpisodes() }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            })
            root.addView(et)
            root.addView(btn(if (favOnly) "عرض الكل" else "عرض المفضلة فقط") { favOnly = !favOnly; renderEpisodes() })
            listBox = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
            root.addView(listBox)
        }
        val box = listBox!!; box.removeAllViews()
        val favs = PodcastStore.favs(requireContext())
        val shown = eps.filter { (query.isBlank() || com.daftari.app.library.SearchText.matches(it.title, query)) && (!favOnly || favs.contains(PodcastStore.key(f.id, it))) }.take(200)
        if (shown.isEmpty() && eps.isNotEmpty()) box.addView(txt("لا نتائج", 13f, R.color.muted))
        for (e in shown) {
            val key = PodcastStore.key(f.id, e)
            val local = File(requireContext().filesDir, "podcasts/" + PodcastStore.fileName(key))
            val c = card()
            c.addView(txt(e.title, 14f, R.color.ink, true))
            c.addView(txt(e.date + (if (e.duration.isNotEmpty()) " • " + e.duration else "") + (if (local.exists()) " • محمّلة" else ""), 11f, R.color.muted))
            val pos = PodcastStore.pos(requireContext(), key)
            if (pos > 5000) c.addView(txt("تكمل من " + fmt(pos), 11f, R.color.muted))
            val row = LinearLayout(requireContext())
            row.addView(btn("تشغيل") { play(f, e, key, local) })
            row.addView(btn(if (favs.contains(key)) "★" else "☆") { PodcastStore.toggleFav(requireContext(), key); renderEpisodes() })
            row.addView(btn(if (local.exists()) "حذف التحميل" else "تحميل") { if (local.exists()) { local.delete(); renderEpisodes() } else download(e, local) })
            c.addView(HorizontalScrollView(requireContext()).apply { addView(row) })
            box.addView(c)
        }
        if (eps.isNotEmpty()) { box.addView(txt("المصدر: RSS الناشر ${f.publisher}", 10f, R.color.muted)) }
    }
    private fun fmt(ms: Int): String { val s = ms / 1000; return com.daftari.app.U.digits(java.lang.String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60)) }

    private fun play(f: Feed, e: Episode, key: String, local: File) {
        nowKey = key
        val url = if (local.exists()) local.absolutePath else e.audioUrl
        requireContext().startService(Intent(requireContext(), PlayerService::class.java).apply {
            action = "PLAY"; putExtra("url", url); putExtra("title", e.title); putExtra("startMs", PodcastStore.pos(requireContext(), key))
            putExtra("endMs", -1); putExtra("repeat", 1); putExtra("speed", 1f); putExtra("resumeKey", key)
        })
        showPlayerBar()
    }
    private fun download(e: Episode, out: File) {
        if (!com.daftari.app.build.sys.SysBOffline.allowed(requireContext())) { toast("وضع «بلا شبكة» مفعّل — التحميل مش هيبدأ."); return }
        toast("جاري التحميل في الخلفية…")
        Thread {
            out.parentFile?.mkdirs(); val tmp = File(out.path + ".part")
            val ok = try { URL(e.audioUrl).openStream().use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }; tmp.renameTo(out) } catch (x: Throwable) { tmp.delete(); false }
            h.post { if (alive && isAdded) { toast(if (ok) "تم التحميل" else "فشل التحميل"); renderEpisodes() } }
        }.start()
    }
    private fun cmd(a: String, delta: Int = 0, speed: Float = 0f) = requireContext().startService(Intent(requireContext(), PlayerService::class.java).apply {
        action = a; if (delta != 0) putExtra("delta", delta); if (speed > 0) putExtra("speed", speed) })
    private var barShown = false
    private fun showPlayerBar() {
        if (barShown) return; barShown = true
        val c = card()
        c.addView(txt("المشغّل", 13f, R.color.heading, true))
        val row = LinearLayout(requireContext())
        row.addView(btn("−15ث") { cmd("SEEK", -15000) }); row.addView(btn("⏸") { cmd("PAUSE") }); row.addView(btn("▶") { cmd("RESUME") })
        row.addView(btn("+30ث") { cmd("SEEK", 30000) }); row.addView(btn("×1") { cmd("SPEED", speed = 1f) }); row.addView(btn("×1.5") { cmd("SPEED", speed = 1.5f) }); row.addView(btn("×2") { cmd("SPEED", speed = 2f) })
        c.addView(HorizontalScrollView(requireContext()).apply { addView(row) })
        root.addView(c, 2)
    }
    override fun onDestroyView() { alive = false; h.removeCallbacksAndMessages(null); listBox = null; super.onDestroyView() }
}
