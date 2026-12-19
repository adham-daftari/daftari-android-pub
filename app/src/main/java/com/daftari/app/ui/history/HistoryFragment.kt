package com.daftari.app.ui.history

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.MainActivity
import com.daftari.app.U
import com.daftari.app.data.*
import com.daftari.app.databinding.FragmentHistoryBinding
import com.daftari.app.databinding.ItemDayBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt
import com.daftari.app.ui.design.Depth

class HistoryFragment : Fragment() {
    private var _b: FragmentHistoryBinding? = null
    private val b get() = _b!!
    private lateinit var dao: DaftariDao
    private lateinit var prefs: Prefs

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentHistoryBinding.inflate(i, c, false)
        return b.root
    }
    override fun onViewCreated(v: View, s: Bundle?) {
        // طبقة العمق (١٧ ديسمبر ٢٠٢٦): إطار محفور حوالين الشاشة + كروت بتدرّج وحدّ ذهبي.
        Depth.attachFrame(v)
        Depth.deepenCards(v)
        dao = AppDb.get(requireContext()).dao()
        prefs = Prefs(requireContext())
        b.rvDays.layoutManager = LinearLayoutManager(requireContext())
        load()
    }
    private fun load() {
        lifecycleScope.launch {
            val days = withContext(Dispatchers.IO) { dao.allDays() }
            val habits = withContext(Dispatchers.IO) { dao.habitCounts() }
            val ar = prefs.arabicDigits
            val count = days.size
            // **تقريب مش تقطيع.** `toInt()` كان بيحوّل ٦٩٫٩ لـ٦٩ — رقم أقل من الحقيقي في كل مرة.
            val avg = if (count == 0) null else days.map { it.progress }.average().roundToInt()
            val byDate = days.associateBy { it.date }
            var streak = 0
            var cur = LocalDate.now()
            // **اليوم المحفوظ بلا تقدّم لسه شغّال — مش بيقطع السلسلة.** كان لو المستخدم حفظ
            // النهاردة وقبل ما يعمل حاجة، السلسلة بتصفّر حتى لو الـ٣٠ يوم اللي فاتوا كاملين.
            // و`?: 0` جوه اللوب كان ميت أصلًا (`containsKey` بيضمن الوجود) فاتشال.
            val todaySaved = byDate[cur.toString()]
            if (todaySaved == null || todaySaved.progress == 0) cur = cur.minusDays(1)
            while (byDate.containsKey(cur.toString())) {
                if ((byDate[cur.toString()]?.progress ?: 0) <= 0) break
                streak++; cur = cur.minusDays(1)
            }
            if (!isAdded || _b == null) return@launch
            // **«مفيش أيام» مش «متوسط ٠٪».** الرقم صفر على شاشة إنجاز بيتقري حكم على المستخدم،
            // والغياب مش حكم.
            b.tvStats.text = "عدد الأيام المحفوظة: " + U.digits("$count", ar) +
                (if (avg == null) "\nمتوسط الإنجاز: — (مفيش أيام محفوظة)"
                 else "\nمتوسط الإنجاز: " + U.digits("$avg", ar) + "٪") +
                (if (count == 0) "" else "\nسلسلة الأيام المتتالية: " + U.digits("$streak", ar))
            b.tvHabits.text = if (habits.isEmpty()) "لا توجد بيانات عادات بعد."
            else "أكثر عادة التزامًا: " + habits.first().title + "\nأقل عادة التزامًا: " + habits.last().title
            val today = LocalDate.now()
            b.chartWeek.setData((6 downTo 0).map { back ->
                val d = today.minusDays(back.toLong())
                U.weekdayShort(d) to byDate[d.toString()]?.progress
            })
            b.chartMonth.setData((29 downTo 0).map { back ->
                val d = today.minusDays(back.toLong())
                U.digits("${d.dayOfMonth}", ar) to byDate[d.toString()]?.progress
            })
            b.rvDays.adapter = DaysAdapter(days, ar) { date ->
                prefs.pendingOpenDate = date
                (activity as? MainActivity)?.openDayTab()
            }
        }
    }
    override fun onDestroyView() { super.onDestroyView(); _b = null }
}

class DaysAdapter(val days: List<DayEntry>, val ar: Boolean, val onClick: (String) -> Unit) :
    RecyclerView.Adapter<DaysAdapter.VH>() {
    class VH(val b: ItemDayBinding) : RecyclerView.ViewHolder(b.root)
    override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemDayBinding.inflate(LayoutInflater.from(p.context), p, false))
    override fun getItemCount() = days.size
    override fun onBindViewHolder(h: VH, pos: Int) {
        val d = days[pos]
        val ld = U.parse(d.date)
        h.b.tvDayName.text = U.weekday(ld)
        h.b.tvDayDate.text = U.gregorian(ld, ar) + "  -  " + U.hijri(ld, ar)
        h.b.tvDayIntention.text = if (d.intention.isBlank()) "بدون نيّة مسجلة" else d.intention
        h.b.tvStars.text = if (d.stars > 0) "★".repeat(d.stars) else ""
        h.b.pbDayRow.progress = d.progress
        h.b.root.setOnClickListener { onClick(d.date) }
    }
}
