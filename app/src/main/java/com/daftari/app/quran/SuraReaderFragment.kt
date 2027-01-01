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
    /**
     * ٢١ ديسمبر ٢٠٢٦ — البسملة بتتقرا من **صف ١:١ في القاعدة نفسه**، مفيش نص مكتوب بالإيد.
     * السبب: `quran.db` بيخزّن ٢:١ = «الٓمٓ» بلا بسملة، فقارئ السورة كان بيفتح البقرة على
     * «الٓمٓ» وبلا بسملة خالص. الفصل في البيانات صح، والعرض هو اللي كان ناقص.
     * بتتعرض **سطر غير مرقّم فوق الآيات**، ومش بتتحسب آية: العدّ بيفضل `ayahs.size`.
     */
    private var basmalaText: String? = null
    private fun updateTajweedBtn() {
        // ١ يناير ٢٠٢٧ — **الزر يقول الحقيقة.** كان بيقول «ملوّن» والحزمة مش متثبتة،
        // فالمستخدم بيشوف زر شكله شغال والنص كله لون واحد. لو مفيش حزمة، الزر يقول كده.
        val hasPack = !tajList.isNullOrEmpty()
        b.btnTajweed.text = when {
            !hasPack && prefs.tajweedColors -> "تجويد: الحزمة مش متثبتة"
            !hasPack -> "تجويد: عادي (بلا حزمة)"
            prefs.tajweedColors -> "تجويد: ملوّن"
            else -> "تجويد: عادي"
        }
    }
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
            // البسملة من صف ١:١ — مش نص ثابت في الكود.
            if (sura != 1 && sura != 9) basmalaText = withContext(Dispatchers.IO) {
                QuranDb.ayahs(requireContext(), 1).firstOrNull()?.second
            }
            // ٢٣ ديسمبر ٢٠٢٦ — **البسملة بقت جوّه الآية في التخزين** (زي مصدر تنزيل بالحرف،
            // بعد ما ردّينا `quran.db` لمرجعه). فالعرض بيشيلها من أول آية ويعرضها في السطر
            // غير المرقّم اللي فوق — وإلا كانت هتظهر مرتين: سطر وسطر.
            if (sura != 1 && sura != 9) {
                // ١ يناير ٢٠٢٧ — **مقارنة بالكلمة مش بالحرف** (نفس `SurahPosition.stripBasmala`
                // اللي بيستخدمها القارئ في `B4Live5`). `removePrefix` بالنص الحرفي كانت بتفشل
                // لو حرف واحد مختلف (التين والقدر كان فيهم شدّة على الباء)، والبسملة كانت
                // تفضل جوّه الآية ١ في مسار والقارئ يشيلها في مسار تاني — مسارين لحقيقة واحدة.
                if (ayahs.isNotEmpty()) {
                    val first = ayahs.first()
                    val stripped = com.daftari.app.tasmee.SurahPosition.stripBasmala(sura, first.second)
                    if (stripped != first.second) {
                        ayahs = listOf(first.first to stripped) + ayahs.drop(1)
                    }
                }
            }
            if (!isAdded || _b == null) return@launch
            b.rvAyahs.adapter = AyahAdapter(sura)
            if (startAyah > 1) lm.scrollToPositionWithOffset(startAyah - 1 + headOffset(sura), 0)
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
            // `first` بيتحوّل لرقم آية بعد شيل سطر البسملة، وإلا آخر موضع محفوظ يزحف آية.
            val i = first - headOffset(sura)
            if (i in ayahs.indices) {
                prefs.lastReadSura = sura; prefs.lastReadAyah = ayahs[i].first
            }
        }
    }
    /** ١ = فيه سطر بسملة فوق الآيات. الفاتحة بسملتها آية مرقّمة، والتوبة بلا بسملة. */
    private fun headOffset(sura: Int): Int = if (sura != 1 && sura != 9) 1 else 0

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
        // سطر البسملة بيزوّد عنصر واحد في **العرض**، والعدّ (`ayahs.size`) ما بيتغيّرش.
        private val offset = headOffset(sura)
        override fun onCreateViewHolder(p: ViewGroup, v: Int): VH {
            val vh = VH(ItemAyahBinding.inflate(LayoutInflater.from(p.context), p, false))
            // بنسجّل محاذاة الأصل عشان العنصر المعاد تدويره يرجعلها بعد سطر البسملة.
            vh.ib.tvAyah.tag = vh.ib.tvAyah.gravity
            return vh
        }
        override fun getItemCount() = ayahs.size + offset
        override fun onBindViewHolder(h: VH, pos: Int) {
            if (offset == 1 && pos == 0) {
                h.ib.tvAyah.textSize = fontSize
                h.ib.tvAyah.gravity = android.view.Gravity.CENTER
                h.ib.tvAyah.text = basmalaText ?: ""
                h.ib.tvBookmark.visibility = View.GONE
                h.ib.tvBookmark.setOnClickListener(null)
                return
            }
            val i = pos - offset
            val (n, text) = ayahs[i]
            h.ib.tvAyah.gravity = (h.ib.tvAyah.tag as? Int) ?: h.ib.tvAyah.gravity
            h.ib.tvBookmark.visibility = View.VISIBLE
            h.ib.tvAyah.textSize = fontSize
            val num = U.ayahNum(n)   // رقم الآية جوّه ﴿﴾ عربي-هندي دايمًا (قرار ٦:٤٧م)
            val suffix = " ﴿" + num + "﴾"
            if (prefs.tajweedColors) {
                val taj = tajList?.getOrNull(i)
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
