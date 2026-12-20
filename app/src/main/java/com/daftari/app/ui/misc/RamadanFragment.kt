package com.daftari.app.ui.misc

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.daftari.app.U
import com.daftari.app.data.FastLog
import com.daftari.app.data.Prefs
import com.daftari.app.databinding.FragmentRamadanBinding
import com.daftari.app.prayer.PrayerEngine
import java.time.LocalDate
import com.daftari.app.ui.design.Depth

class RamadanFragment : Fragment() {
    private var _b: FragmentRamadanBinding? = null
    private val b get() = _b!!
    private lateinit var prefs: Prefs
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentRamadanBinding.inflate(i, c, false); return b.root
    }
    override fun onViewCreated(v: View, s: Bundle?) {
        // طبقة العمق (١٧ ديسمبر ٢٠٢٦): إطار محفور حوالين الشاشة + كروت بتدرّج وحدّ ذهبي.
        Depth.attachFrame(v)
        Depth.deepenCards(v)
        prefs = Prefs(requireContext())
        refresh()
        b.btnFastedToday.setOnClickListener {
            // **مصدر واحد: `fastlog`** (FastLog) — نفس اللي سجل الصيام والتقارير بيقراوا منه.
            FastLog.toggle(requireContext(), U.today()); refresh()
        }
        b.btnQadaPlus.setOnClickListener { if (prefs.qadaFasts > 0) prefs.qadaFasts -= 1; refresh() }
        // `+= 1` كان بلا سقف وبلا تأكيد: ضغطة زيادة بالغلط بتحط يوم قضاء مش عليك،
        // والمستخدم بيشوفه كحقيقة دينية في `refresh()`. و`btnQadaPlus` فوق محمي بـ`> 0`،
        // وده ماكانش محمي بحاجة — نفس الزوج، حماية على ناحية واحدة.
        b.btnQadaAdd.setOnClickListener {
            if (prefs.qadaFasts >= 30) {
                com.daftari.app.ui.design.Dlg.build(requireContext())
                    .setTitle("الحد الأقصى 30 يومًا").setMessage("لو عندك أيام أكتر، سجّلها على دفعات.")
                    .setPositiveButton("تمام", null).show()
            } else {
                com.daftari.app.ui.design.Dlg.build(requireContext())
                    .setTitle("تضيف يوم قضاء؟")
                    .setPositiveButton("نعم، أضف") { _, _ -> prefs.qadaFasts = (prefs.qadaFasts + 1).coerceAtMost(30); refresh() }
                    .setNegativeButton("إلغاء", null)
                    .show()
            }
        }
    }
    private fun refresh() {
        val ar = prefs.arabicDigits
        val today = LocalDate.now()
        val times = PrayerEngine.timesFor(prefs, today)
        val fajr = times["الفجر"]; val maghrib = times["المغرب"]
        // ١٥ ديسمبر ٢٠٢٦: الإمساك بيتحسب ويتطبع بمنطقة المدينة (`zoneOf`)، مش بمنطقة الجهاز.
        // قبل كده الفجر كان معروض بمنطقة المدينة والإمساك بمنطقة الجهاز — يعني الإمساك والإفطار
        // على ساعتين مختلفتين، وده صيام غلط مش عيب عرض.
        val imsak = if (fajr != null) { val c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone(PrayerEngine.zoneOf(prefs))); c.time = fajr; c.add(java.util.Calendar.MINUTE, -10); U.digits(String.format(java.util.Locale.ROOT, "%02d:%02d", c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE))) } else "--"
        b.tvImsakiya.text = "إمساكية اليوم · " + PrayerEngine.cityLabel(prefs) + "\nالإمساك: " + U.digits(imsak, ar) +
            "   |   الفجر: " + U.digits(if (fajr != null) PrayerEngine.fmt(prefs, "الفجر", fajr) else "--", ar) +
            "\nالإفطار (المغرب): " + U.digits(if (maghrib != null) PrayerEngine.fmt(prefs, "المغرب", maghrib) else "--", ar)
        val days = FastLog.days(requireContext())
        b.tvFasting.text = "أيام صمتها مسجلة: " + U.digits("${days.size}", ar) + (if (days.contains(U.today())) "\nاليوم: صائم ✓" else "\nاليوم: لم يُسجل بعد")
        b.tvQada.text = "أيام القضاء المتبقية عليك: " + U.digits("${prefs.qadaFasts}", ar)
        val dow = today.dayOfWeek.value
        val sb = StringBuilder()
        if (dow == 1 || dow == 4) sb.append("• اليوم مستحب للصيام (الاثنين والخميس)\n")
        // **تاريخ الهجري من مصدر واحد.** كان `IslamicCalendar()` الافتراضي (تقويم جدولي حسابي)
        // وبيطلع يوم قبل أم القرى — «الأيام البيض ١٣–١٥» كانت ممكن تيجي في اليوم الغلط.
        // و`U.hijriFields` كمان بتحترم تصحيح الهلال اللي المستخدم بيختاره.
        val (_, hm0, hd) = com.daftari.app.U.hijriFields(today)
        val hm = hm0 - 1   // ٠..١١ زي اللي كان، لأن الكود اللي تحت بيقارن بالشكل ده
        // كان `hd in 12..14` والنص بيقول «13-15» — يعني بيظهر يوم ١٢ ومش بيظهر يوم ١٥.
        // ٢٠ ديسمبر ٢٠٢٦ — ١٣ ذي الحجة تشريق (صيامها محرّم)، فمش بيتعرض كصيام مستحب.
        if (com.daftari.app.prayer.FastDays.isWhiteDay(hm, hd)) sb.append("• الأيام البيض تقترب (" + com.daftari.app.U.digits("13–15") + " من الشهر الهجري)\n")
        if (hm == 11 && hd == 9) sb.append("• اليوم يوم عرفة\n")
        if (hm == 0 && hd in 9..10) sb.append("• تاسوعاء وعاشوراء\n")
        b.tvSunnahFasts.text = com.daftari.app.U.digits(
            if (sb.isEmpty()) "الصيام المستحب: الاثنين والخميس، والأيام البيض (13–15 هجري، إلا 13 ذي الحجة فهو من التشريق)." else sb.toString().trim()
        )
    }
    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
