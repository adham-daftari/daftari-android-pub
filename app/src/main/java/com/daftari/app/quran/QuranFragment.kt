package com.daftari.app.quran

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.AppDb
import com.daftari.app.data.FixedTaskState
import com.daftari.app.data.Prefs
import com.daftari.app.databinding.FragmentQuranBinding
import com.daftari.app.databinding.ItemSuraBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

class QuranFragment : Fragment() {
    private var _b: FragmentQuranBinding? = null
    private val b get() = _b!!
    private lateinit var prefs: Prefs

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentQuranBinding.inflate(i, c, false); return b.root
    }
    override fun onViewCreated(v: View, s: Bundle?) {
        prefs = Prefs(requireContext())
        b.rvSuras.layoutManager = LinearLayoutManager(requireContext())
        b.rvSearch.layoutManager = LinearLayoutManager(requireContext())
        b.rvSuras.adapter = SuraAdapter { sura -> openSura(sura, 1) }
        b.btnContinue.setOnClickListener { openSura(prefs.lastReadSura, prefs.lastReadAyah) }
        b.btnHifz.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(com.daftari.app.R.id.container, com.daftari.app.hifz.PracticeScreen.open(0))
                .addToBackStack(null).commit()
        }
        b.btnMushaf.setOnClickListener {
            try { parentFragmentManager.beginTransaction().replace(com.daftari.app.R.id.container, MushafFragment()).addToBackStack(null).commit() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }
        b.btnPdf.setOnClickListener {
            try { parentFragmentManager.beginTransaction().replace(com.daftari.app.R.id.container, PdfMushafFragment()).addToBackStack(null).commit() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }
        b.btnKhatma.setOnClickListener {
            try { parentFragmentManager.beginTransaction().replace(com.daftari.app.R.id.container, com.daftari.app.hifz.PracticeScreen.open(2)).addToBackStack(null).commit() } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
        }
        b.btnSearch.setOnClickListener { doSearch() }
        refreshHeader()
    }
    private fun refreshHeader() {
        val ar = prefs.arabicDigits
        b.tvLastRead.text = "آخر موضع: سورة " + QuranDb.SURA_NAMES[prefs.lastReadSura - 1] + " - آية " + U.digits("${prefs.lastReadAyah}", ar)
    }
    private fun doSearch() {
        val q = QuranDb.normalize(b.etSearch.text.toString().trim())
        if (q.length < 2) return
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) { QuranDb.search(requireContext(), q) }
            if (!isAdded || _b == null) return@launch
            b.rvSearch.adapter = SearchAdapter(res) { s, a -> openSura(s, a) }
            if (res.isEmpty()) Toast.makeText(requireContext(), "لا نتائج", Toast.LENGTH_SHORT).show()
        }
    }
    private fun openSura(sura: Int, ayah: Int) {
        prefs.lastReadSura = sura
        parentFragmentManager.beginTransaction()
            .replace(R.id.container, SuraReaderFragment.new(sura, ayah))
            .addToBackStack("sura").commit()
    }
    // `playDialog` و`downloadOffer` اتشالوا: `playDialog` مكانش بيتنادى من أي مكان في الشجرة،
    // و`downloadOffer` كان بيتنادى منه هو بس. مسار الاستماع الحقيقي هو `btnPlay` في
    // `SuraAdapter` اللي بيفتح `PlayerFragment.new(n)` — وده اللي شغال فعلًا.
    inner class SuraAdapter(val onClick: (Int) -> Unit) : RecyclerView.Adapter<SuraAdapter.VH>() {
        inner class VH(val ib: ItemSuraBinding) : RecyclerView.ViewHolder(ib.root)
        override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemSuraBinding.inflate(LayoutInflater.from(p.context), p, false))
        override fun getItemCount() = 114
        override fun onBindViewHolder(h: VH, pos: Int) {
            val n = pos + 1
            h.ib.tvSuraName.text = U.digits("$n") + ". " + QuranDb.SURA_NAMES[pos]
            // ٢١ ديسمبر ٢٠٢٦ — كان `false` مثبّت: عدد الآيات بيفضل لاتيني حتى لو الإعداد
            // عربي، ورقم السورة فوقه بيمشي على الإعداد — الصف الواحد كان بنظامين.
            // (الاتنين اللي في MushafFragment مثبّتين **بقرار** موثّق: الدايلوج لاتيني،
            // وجوّه المصحف هندي — دول مش عيب.)
            h.ib.tvSuraInfo.text = com.daftari.app.ArCount.count(QuranDb.SURA_AYAH_COUNTS[pos].toLong(), "آية واحدة", "آيتان", "آيات", "آية", prefs.arabicDigits)
            h.ib.root.setOnClickListener { onClick(n) }
            h.ib.btnPlay.setOnClickListener {
                parentFragmentManager.beginTransaction().replace(R.id.container, PlayerFragment.new(n)).addToBackStack("player").commit()
            }
        }
    }
    inner class SearchAdapter(val items: List<Triple<Int, Int, String>>, val onClick: (Int, Int) -> Unit) :
        RecyclerView.Adapter<SearchAdapter.VH>() {
        inner class VH(val ib: ItemSuraBinding) : RecyclerView.ViewHolder(ib.root)
        override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemSuraBinding.inflate(LayoutInflater.from(p.context), p, false))
        override fun getItemCount() = items.size
        override fun onBindViewHolder(h: VH, pos: Int) {
            val (s, a, text) = items[pos]
            h.ib.tvSuraName.text = "سورة " + QuranDb.SURA_NAMES[s - 1] + " - آية " + U.digits("$a")
            h.ib.tvSuraInfo.text = ""
            h.ib.btnPlay.visibility = View.GONE
            h.ib.root.setOnClickListener { onClick(s, a) }
        }
    }
    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
