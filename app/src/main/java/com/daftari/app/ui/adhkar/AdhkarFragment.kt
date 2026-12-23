package com.daftari.app.ui.adhkar

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.R
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.databinding.FragmentAdhkarBinding
import com.daftari.app.databinding.ItemAdhkarSectionBinding
import com.daftari.app.prayer.AdhanScheduler
import com.daftari.app.ui.misc.HijriFragment
import com.daftari.app.ui.misc.RamadanFragment
import com.daftari.app.ui.misc.SabhaFragment
import com.daftari.app.ui.misc.ZakatFragment

class AdhkarFragment : Fragment() {
    private var _b: FragmentAdhkarBinding? = null
    private val b get() = _b!!
    private lateinit var prefs: Prefs

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentAdhkarBinding.inflate(i, c, false); return b.root
    }
    override fun onViewCreated(v: View, s: Bundle?) {
        prefs = Prefs(requireContext())
        // شكل المصلي: هيدر سما فوق المحتوى، والقائمة والأزرار زي ما هي
        v.setBackgroundColor(requireContext().getColor(R.color.screen_adhkar))
        b.rvAdhkar.layoutManager = LinearLayoutManager(requireContext())
        val secs = if (LegacyAdhkarAccess.enabled) AdhkarStore.get(requireContext()) else emptyList()
        b.rvAdhkar.adapter = SecAdapter(secs) { sec ->
            parentFragmentManager.beginTransaction()
                .replace(R.id.container, AdhkarSectionFragment.new(sec.id)).addToBackStack("adhkar").commit()
        }
        b.btnSabha.setOnClickListener { open(SabhaFragment()) }
        b.btnQibla.setOnClickListener { open(com.daftari.app.tools.QiblaScreen()) }
        b.btnHijri.setOnClickListener { open(HijriFragment()) }
        b.btnRamadan.setOnClickListener { open(RamadanFragment()) }
        b.btnZakat.setOnClickListener { open(ZakatFragment()) }
        b.btnMorningRem.setOnClickListener { pickRem(true) }
        b.btnEveningRem.setOnClickListener { pickRem(false) }
        refreshRemButtons()
    }
    private fun open(f: Fragment) {
        parentFragmentManager.beginTransaction().replace(R.id.container, f).addToBackStack("tool").commit()
    }
    private fun refreshRemButtons() {
        val ar = false
        b.btnMorningRem.text = "تذكير أذكار الصباح: " + if (prefs.morningRem < 0) "مغلق" else U.digits(String.format(java.util.Locale.ROOT, "%d:%02d", prefs.morningRem / 60, prefs.morningRem % 60), ar)
        b.btnEveningRem.text = "تذكير أذكار المساء: " + if (prefs.eveningRem < 0) "مغلق" else U.digits(String.format(java.util.Locale.ROOT, "%d:%02d", prefs.eveningRem / 60, prefs.eveningRem % 60), ar)
    }
    private fun pickRem(morning: Boolean) {
        val cur = if (morning) prefs.morningRem else prefs.eveningRem
        TimePickerDialog(requireContext(), { _, h, m ->
            if (morning) prefs.morningRem = h * 60 + m else prefs.eveningRem = h * 60 + m
            AdhanScheduler.reschedule(requireContext()); refreshRemButtons()
        }, if (cur >= 0) cur / 60 else (if (morning) 6 else 17), if (cur >= 0) cur % 60 else 0, true).show()
    }
    inner class SecAdapter(val secs: List<AdhkarSection>, val onClick: (AdhkarSection) -> Unit) : RecyclerView.Adapter<SecAdapter.VH>() {
        inner class VH(val ib: ItemAdhkarSectionBinding) : RecyclerView.ViewHolder(ib.root)
        override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemAdhkarSectionBinding.inflate(LayoutInflater.from(p.context), p, false))
        override fun getItemCount() = secs.size
        override fun onBindViewHolder(h: VH, pos: Int) {
            val s = secs[pos]
            h.ib.tvSectionTitle.text = s.title
            val sp = com.daftari.app.tools.T.sp(requireContext())
            val day = com.daftari.app.tools.T.today()
            val done = s.items.indices.count { i ->
                sp.getInt("adh_${day}_${s.id}_$i", 0) >= s.items[i].repeat
            }
            // ٢٣ ديسمبر ٢٠٢٦ — **«0 من 1 مكتمل» في آخر كل باب بلا معنى.** نفس القاعدة اللي
            // اتحطت في `AdhkarBabScreen` (`cap > 1`): العدّاد بيقيس تقدّم باب فيه أكتر من
            // ذكر. باب فيه ذكر واحد أو مفيش، مفيش تقدّم يتقاس — الرقم كان بيفضل «0» ثابت.
            if (prefs.getB("adh_counter", true) && s.items.size > 1) {
                h.ib.tvSectionCount.visibility = View.VISIBLE
                h.ib.tvSectionCount.text = U.digits("$done") + " من " + U.digits("${s.items.size}") + " مكتمل"
            } else h.ib.tvSectionCount.visibility = View.GONE
            h.ib.root.setOnClickListener { onClick(s) }
        }
    }
    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
