package com.daftari.app.quran

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.databinding.FragmentSuraReaderBinding
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import com.daftari.app.databinding.ItemAyahBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SuraReaderFragment : Fragment() {
    companion object {
        fun new(sura: Int, ayah: Int) = SuraReaderFragment().apply {
            arguments = Bundle().apply { putInt("sura", sura); putInt("ayah", ayah) }
        }
    }
    private var _b: FragmentSuraReaderBinding? = null
    private val b get() = _b!!
    private lateinit var prefs: Prefs
    private var ayahs: List<Pair<Int, String>> = emptyList()
    private var fontSize = 24f
    private var tajList: List<TajweedStore.TajAyah>? = null
    private fun updateTajweedBtn() { b.btnTajweed.text = if (prefs.tajweedColors) "تجويد: ملوّن" else "تجويد: عادي" }
    private val bookmarks = mutableSetOf<String>()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentSuraReaderBinding.inflate(i, c, false); return b.root
    }
    override fun onViewCreated(v: View, s: Bundle?) {
        prefs = Prefs(requireContext())
        fontSize = FocusMode.clampSize(prefs.suraSize)
        val sura = arguments?.getInt("sura") ?: 1
        val startAyah = arguments?.getInt("ayah") ?: 1
        bookmarks.addAll(prefs.bookmarks())
        b.tvSuraTitle.text = "سورة " + QuranDb.SURA_NAMES[sura - 1]
        val lm = LinearLayoutManager(requireContext())
        b.rvAyahs.layoutManager = lm
        updateTajweedBtn()
        b.btnTajweed.setOnClickListener {
            prefs.tajweedColors = !prefs.tajweedColors
            updateTajweedBtn()
            b.rvAyahs.adapter?.notifyDataSetChanged()
        }
        b.btnTajweed.setOnLongClickListener {
            val sb = StringBuilder("مفتاح ألوان التجويد:\n\n")
            for ((_, p) in TajweedStore.RULES) sb.append("■ ").append(p.first).append("\n")
            com.daftari.app.ui.design.Dlg.build(requireContext())
                .setTitle("ألوان أحكام التجويد").setMessage(sb.toString().trim())
                .setPositiveButton("تم", null).show()
            true
        }
        b.btnZoomIn.setOnClickListener { fontSize += 2f; b.rvAyahs.adapter?.notifyDataSetChanged() }
        b.btnZoomOut.setOnClickListener { if (fontSize > 14) fontSize -= 2f; b.rvAyahs.adapter?.notifyDataSetChanged() }
        lifecycleScope.launch {
            ayahs = withContext(Dispatchers.IO) { QuranDb.ayahs(requireContext(), sura) }
            tajList = withContext(Dispatchers.IO) { TajweedStore.sura(requireContext(), sura) }
            if (!isAdded || _b == null) return@launch
            b.rvAyahs.adapter = AyahAdapter(sura)
            if (startAyah > 1) lm.scrollToPositionWithOffset(startAyah - 1, 0)
        }
        // وضع التركيز (ضياء، البند ٩) على قارئ السورة — نفس سلوك المصحف
        val bar = b.tvSuraTitle.parent as? View
        val chrome = com.daftari.app.ui.design.FocusTouch.Chrome(listOfNotNull(bar))
        com.daftari.app.ui.design.FocusTouch.attach(
            b.rvAyahs, chrome,
            onPinch = { scale ->
                fontSize = FocusMode.sizeAfterPinch(fontSize, scale)
                prefs.suraSize = fontSize
                b.rvAyahs.adapter?.notifyDataSetChanged()
            },
            onTurn = { dir -> openSura(sura + dir) }
        )
        b.rvAyahs.setOnScrollChangeListener { _, _, _, _, _ ->
            val first = lm.findFirstVisibleItemPosition()
            if (first >= 0 && ayahs.isNotEmpty()) {
                prefs.lastReadSura = sura; prefs.lastReadAyah = ayahs[first].first
            }
        }
    }
    /** تقليب السورة (سحب من الحافة في وضع التركيز، أو من زر): السابقة ‎-١‎ والتالية +١. */
    private fun openSura(n: Int) {
        if (n < 1 || n > com.daftari.app.quran.QuranDb.SURA_NAMES.size) { return }
        try {
            android.widget.Toast.makeText(requireContext(), "سورة " + QuranDb.SURA_NAMES[n - 1], android.widget.Toast.LENGTH_SHORT).show()
            parentFragmentManager.beginTransaction()
                .replace(com.daftari.app.R.id.container, SuraReaderFragment.new(n, 1))
                .addToBackStack(null).commit()
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    inner class AyahAdapter(val sura: Int) : RecyclerView.Adapter<AyahAdapter.VH>() {
        inner class VH(val ib: ItemAyahBinding) : RecyclerView.ViewHolder(ib.root)
        override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemAyahBinding.inflate(LayoutInflater.from(p.context), p, false))
        override fun getItemCount() = ayahs.size
        override fun onBindViewHolder(h: VH, pos: Int) {
            val (n, text) = ayahs[pos]
            h.ib.tvAyah.textSize = fontSize
            val num = U.digits("$n")
            val basmala = (pos == 0 && sura != 1 && sura != 9)
            val suffix = " ﴿" + num + "﴾"
            if (prefs.tajweedColors) {
                val taj = tajList?.getOrNull(pos)
                if (taj != null) {
                    val ss = SpannableString(taj.text + suffix)
                    for (sp in taj.spans) {
                        val color = TajweedStore.RULES[sp.rule]?.second ?: continue
                        if (sp.start in 0 until sp.end && sp.end <= taj.text.length)
                            ss.setSpan(ForegroundColorSpan(color), sp.start, sp.end, 0)
                    }
                    h.ib.tvAyah.text = ss
                } else h.ib.tvAyah.text = text + suffix
            } else h.ib.tvAyah.text = text + suffix
            val key = "$sura:$n"
            h.ib.tvBookmark.text = if (bookmarks.contains(key)) "★" else "☆"
            h.ib.tvBookmark.contentDescription = if (bookmarks.contains(key)) "إزالة علامة الآية" else "إضافة علامة للآية"
            h.ib.tvBookmark.setOnClickListener {
                if (bookmarks.contains(key)) bookmarks.remove(key) else bookmarks.add(key)
                prefs.saveBookmarks(bookmarks)
                h.ib.tvBookmark.text = if (bookmarks.contains(key)) "★" else "☆"
            }
        }
    }
    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
