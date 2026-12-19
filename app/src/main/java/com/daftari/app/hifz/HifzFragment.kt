package com.daftari.app.hifz

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.ArCount
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.databinding.FragmentHifzBinding
import com.daftari.app.databinding.ItemHifzPlanBinding
import com.daftari.app.databinding.ItemKhatmaBinding
import com.daftari.app.databinding.ItemReviewBinding
import com.daftari.app.quran.JuzTable
import com.daftari.app.quran.QuranDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class HifzFragment : Fragment() {
    private var _b: FragmentHifzBinding? = null
    private val b get() = _b!!
    private lateinit var prefs: Prefs
    private val today: LocalDate get() = LocalDate.now()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentHifzBinding.inflate(i, c, false); return b.root
    }
    override fun onViewCreated(v: View, s: Bundle?) {
        prefs = Prefs(requireContext())
        HifzStore.migrateLegacyKhatma(requireContext(), prefs)
        b.rvPlans.layoutManager = LinearLayoutManager(requireContext())
        b.rvReviews.layoutManager = LinearLayoutManager(requireContext())
        b.rvKhatmas.layoutManager = LinearLayoutManager(requireContext())
        b.btnNewPlan.setOnClickListener { newPlanDialog() }
        b.btnNewKhatma.setOnClickListener { newKhatmaDialog() }
        b.btnQuiz.setOnClickListener { quiz() }
        refresh()
    }
    override fun onResume() { super.onResume(); if (_b != null) refresh() }

    private fun refresh() {
        val ar = prefs.arabicDigits
        val plans = HifzStore.plans(requireContext())
        val due = HifzStore.dueReviews(requireContext(), today)
        val mistakes = HifzStore.mistakes(requireContext())
        val memorized = plans.sumOf { it.doneAyahs }
        b.tvHifzStats.text = "حفظت حتى الآن: " + ArCount.count(memorized.toLong(), "آية واحدة", "آيتان", "آيات", "آية", ar) +
            "\nمراجعات مستحقة اليوم: " + U.digits("${due.size}", ar) +
            "\nخطط نشطة: " + U.digits("${plans.count { it.active }}", ar) +
            "\nأخطاء مسجلة: " + U.digits("${mistakes.sumOf { it.count }}", ar)

        b.rvPlans.adapter = PlanAdapter(plans.toMutableList())
        b.tvNoReviews.visibility = if (due.isEmpty()) View.VISIBLE else View.GONE
        b.rvReviews.adapter = ReviewAdapter(due)
        b.rvKhatmas.adapter = KhatmaAdapter(HifzStore.khatmas(requireContext()).toMutableList())
        b.tvMistakes.text = if (mistakes.isEmpty()) "لا أخطاء مسجلة. الأخطاء تظهر هنا عند تسجيلها في المراجعة أو الاختبار."
        else mistakes.sortedByDescending { it.count }.take(10).joinToString("\n") { m ->
            "• سورة " + QuranDb.SURA_NAMES[m.sura - 1] + " آية " + U.digits("${m.ayah}", ar) + " — " + ArCount.count(m.count.toLong(), "مرة واحدة", "مرتين", "مرات", "مرة", ar)
        }
    }

    // ---------- خطط الحفظ ----------
    inner class PlanAdapter(val plans: MutableList<HifzPlan>) : RecyclerView.Adapter<PlanAdapter.VH>() {
        inner class VH(val ib: ItemHifzPlanBinding) : RecyclerView.ViewHolder(ib.root)
        override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemHifzPlanBinding.inflate(LayoutInflater.from(p.context), p, false))
        override fun getItemCount() = plans.size
        override fun onBindViewHolder(h: VH, pos: Int) {
            val p = plans[pos]
            val ar = prefs.arabicDigits
            val total = HifzStore.planTotal(requireContext(), p)
            h.ib.tvPlanTitle.text = p.title
            h.ib.pbPlan.max = total.coerceAtLeast(1); h.ib.pbPlan.progress = p.doneAyahs.coerceAtMost(total)
            val remaining = (total - p.doneAyahs).coerceAtLeast(0)
            h.ib.tvPlanStatus.text = "أنجزت " + U.digits("${p.doneAyahs}", ar) + " من " + U.digits("$total", ar) +
                " آية (" + U.digits("${if (total > 0) p.doneAyahs * 100 / total else 0}", ar) + "٪)" +
                (if (remaining > 0) " — المتبقي نحو " + com.daftari.app.ArCount.count(((remaining + p.dailyAyahs - 1) / p.dailyAyahs).toLong(), "يوم", "يومين", "أيام", "يومًا", ar) else " — اكتملت الخطة ✓")
            val sp0 = com.daftari.app.tools.T.sp(requireContext())
            val doneKey = "hifz_done_" + p.id
            val loggedToday = sp0.getString(doneKey, "") == com.daftari.app.tools.T.today()
            h.ib.btnPlanDone.isEnabled = remaining > 0 && !loggedToday
            h.ib.btnPlanFinish.isEnabled = remaining > 0
            h.ib.btnPlanDone.setOnClickListener {
                if (sp0.getString(doneKey, "") == com.daftari.app.tools.T.today()) {
                    Toast.makeText(requireContext(), "ورد اليوم متسجل خلاص النهاردة", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                p.doneAyahs = (p.doneAyahs + p.dailyAyahs).coerceAtMost(total)
                sp0.edit().putString(doneKey, com.daftari.app.tools.T.today()).apply()
                HifzStore.savePlans(requireContext(), plans)
                if (p.doneAyahs >= total) finishPlan(p)
                Toast.makeText(requireContext(), "تقبل الله، سُجل ورد اليوم", Toast.LENGTH_SHORT).show()
                refresh()
            }
            h.ib.btnPlanFinish.setOnClickListener {
                p.doneAyahs = total
                HifzStore.savePlans(requireContext(), plans)
                finishPlan(p); refresh()
            }
        }
        private fun finishPlan(p: HifzPlan) {
            p.active = false
            HifzStore.addReview(requireContext(), p.suraStart, p.ayahStart, p.ayahEnd, today)
            Toast.makeText(requireContext(), "ما شاء الله! أُضيف المقطع لجدول المراجعة", Toast.LENGTH_LONG).show()
        }
    }

    private fun newPlanDialog() {
        val modes = arrayOf("سورة كاملة", "مقطع من سورة (آيات)", "جزء كامل")
        AlertDialog.Builder(requireContext()).setTitle("خطة حفظ جديدة").setItems(modes) { _, m ->
            when (m) {
                0 -> pickSura { sura -> pickDaily { d -> addPlan("سورة " + QuranDb.SURA_NAMES[sura - 1], sura, 1, sura, QuranDb.SURA_AYAH_COUNTS[sura - 1], d) } }
                1 -> pickSura { sura -> pickRange(sura) { from, to -> pickDaily { d -> addPlan("سورة " + QuranDb.SURA_NAMES[sura - 1] + " ($from-$to)", sura, from, sura, to, d) } } }
                2 -> pickJuz { juz ->
                    val (ss, sa) = JuzTable.start(juz)
                    val (es, ea) = if (juz == com.daftari.app.library.Khatma.TOTAL_JUZ) com.daftari.app.quran.QuranDb.SURA_NAMES.size to 6 else JuzTable.start(juz + 1).let { (ns, na) -> if (na == 1) (ns - 1) to QuranDb.SURA_AYAH_COUNTS[ns - 2] else ns to (na - 1) }
                    pickDaily { d -> addPlan("الجزء " + U.digits("$juz", prefs.arabicDigits), ss, sa, es, ea, d) }
                }
            }
        }.show()
    }
    private fun pickSura(cb: (Int) -> Unit) {
        AlertDialog.Builder(requireContext()).setTitle("اختر السورة")
            .setItems(QuranDb.SURA_NAMES) { _, w -> cb(w + 1) }.show()
    }
    private fun pickJuz(cb: (Int) -> Unit) {
        val names = (1..30).map { "الجزء " + U.digits("$it", prefs.arabicDigits) }.toTypedArray()
        AlertDialog.Builder(requireContext()).setTitle("اختر الجزء").setItems(names) { _, w -> cb(w + 1) }.show()
    }
    private fun pickRange(sura: Int, cb: (Int, Int) -> Unit) {
        val max = QuranDb.SURA_AYAH_COUNTS[sura - 1]
        val lay = LinearLayout(requireContext()).apply { orientation = LinearLayout.HORIZONTAL; setPadding(40, 20, 40, 0) }
        val from = NumberPicker(requireContext()).apply { minValue = 1; maxValue = max; value = 1 }
        val to = NumberPicker(requireContext()).apply { minValue = 1; maxValue = max; value = max }
        lay.addView(from, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        lay.addView(to, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        AlertDialog.Builder(requireContext()).setTitle("من آية (يمين) إلى آية (يسار)").setView(lay)
            .setPositiveButton("تم") { _, _ -> cb(minOf(from.value, to.value), maxOf(from.value, to.value)) }
            .setNegativeButton("إلغاء", null).show()
    }
    private fun pickDaily(cb: (Int) -> Unit) {
        val opts = arrayOf("3 آيات يوميًا", "5 آيات يوميًا", "7 آيات يوميًا", "10 آيات يوميًا", "صفحة (20 آية تقريبًا)")
        val vals = intArrayOf(3, 5, 7, 10, 20)
        AlertDialog.Builder(requireContext()).setTitle("الهدف اليومي").setItems(opts) { _, w -> cb(vals[w]) }.show()
    }
    private fun addPlan(title: String, ss: Int, sa: Int, es: Int, ea: Int, daily: Int) {
        val plans = HifzStore.plans(requireContext())
        plans.add(HifzPlan("p" + System.currentTimeMillis(), title, ss, sa, es, ea, daily, U.today(), 0))
        HifzStore.savePlans(requireContext(), plans)
        Toast.makeText(requireContext(), "أُنشئت الخطة، بالتوفيق", Toast.LENGTH_SHORT).show()
        refresh()
    }

    // ---------- المراجعة ----------
    inner class ReviewAdapter(val items: List<ReviewItem>) : RecyclerView.Adapter<ReviewAdapter.VH>() {
        inner class VH(val ib: ItemReviewBinding) : RecyclerView.ViewHolder(ib.root)
        override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemReviewBinding.inflate(LayoutInflater.from(p.context), p, false))
        override fun getItemCount() = items.size
        override fun onBindViewHolder(h: VH, pos: Int) {
            val r = items[pos]
            val ar = prefs.arabicDigits
            val stage = U.digits("${r.stage + 1}", ar) + "/" + U.digits("${HifzStore.REVIEW_STAGES.size}", ar)
            h.ib.tvReviewTitle.text = "سورة " + QuranDb.SURA_NAMES[r.sura - 1] + " (" + U.digits("${r.ayahFrom}", ar) + "-" + U.digits("${r.ayahTo}", ar) + ") — مرحلة " + stage
            h.ib.tvReviewTitle.setOnClickListener { openRange(r.sura, r.ayahFrom) }
            h.ib.btnReviewOk.setOnClickListener { HifzStore.markReviewed(requireContext(), r, true, today); refresh() }
            h.ib.btnReviewBad.setOnClickListener {
                HifzStore.markReviewed(requireContext(), r, false, today)
                HifzStore.addMistake(requireContext(), r.sura, r.ayahFrom, today)
                refresh()
            }
        }
    }
    private fun openRange(sura: Int, ayah: Int) {
        parentFragmentManager.beginTransaction()
            .replace(com.daftari.app.R.id.container, com.daftari.app.quran.SuraReaderFragment.new(sura, ayah))
            .addToBackStack(null).commit()
    }

    // ---------- الاختبار ----------
    private fun quiz() {
        val plans = HifzStore.plans(requireContext()).filter { it.doneAyahs > 0 }
        if (plans.isEmpty()) { Toast.makeText(requireContext(), "احفظ شيئًا أولًا ثم اختبر نفسك", Toast.LENGTH_SHORT).show(); return }
        val p = plans.random()
        val ayahOffset = (1..p.doneAyahs).random()
        lifecycleScope.launch {
            // نحوّل الإزاحة لآية فعلية داخل نطاق الخطة
            var remaining = ayahOffset; var qs = p.suraStart; var qa = p.ayahStart
            outer@ for (s in p.suraStart..p.suraEnd) {
                val cnt = QuranDb.SURA_AYAH_COUNTS[s - 1]
                val from = if (s == p.suraStart) p.ayahStart else 1
                val to = if (s == p.suraEnd) p.ayahEnd else cnt
                if (remaining <= to - from + 1) { qs = s; qa = from + remaining - 1; break@outer }
                remaining -= (to - from + 1)
            }
            val text = withContext(Dispatchers.IO) { QuranDb.ayahs(requireContext(), qs).find { it.first == qa }?.second ?: "" }
            if (!isAdded || _b == null) return@launch
            if (text.isEmpty()) return@launch
            val words = text.split(" ")
            val hint = words.take(3).joinToString(" ")
            val ar = prefs.arabicDigits
            AlertDialog.Builder(requireContext())
                .setTitle("أكمل من عند: سورة " + QuranDb.SURA_NAMES[qs - 1] + " آية " + U.digits("$qa", ar))
                .setMessage("«" + hint + "...»\n\nاسمع نفسك التكملة ثم اضغط \"أظهر الآية\".")
                .setPositiveButton("أظهر الآية") { _, _ ->
                    AlertDialog.Builder(requireContext()).setTitle("الآية كاملة").setMessage(text)
                        .setPositiveButton("أجبت صح") { _, _ -> Toast.makeText(requireContext(), "أحسنت", Toast.LENGTH_SHORT).show() }
                        .setNegativeButton("أخطأت") { _, _ ->
                            HifzStore.addMistake(requireContext(), qs, qa, today)
                            Toast.makeText(requireContext(), "سُجلت في مواضع الخطأ، ستظهر في مراجعاتك", Toast.LENGTH_SHORT).show()
                            refresh()
                        }.show()
                }
                .setNegativeButton("إلغاء", null).show()
        }
    }

    // ---------- الختمات ----------
    inner class KhatmaAdapter(val ks: MutableList<Khatma>) : RecyclerView.Adapter<KhatmaAdapter.VH>() {
        inner class VH(val ib: ItemKhatmaBinding) : RecyclerView.ViewHolder(ib.root)
        override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemKhatmaBinding.inflate(LayoutInflater.from(p.context), p, false))
        override fun getItemCount() = ks.size
        override fun onBindViewHolder(h: VH, pos: Int) {
            val k = ks[pos]
            val ar = prefs.arabicDigits
            val perDay = com.daftari.app.quran.KhatmaPlan.pagesPerDay(k.days)
            val donePct = (k.donePages * 100 / 604).coerceAtMost(100)
            val endDate = LocalDate.parse(k.startDate).plusDays(k.days.toLong())
            h.ib.tvKhatmaTitle.text = k.name + " — بدأت " + k.startDate + " وتنتهي " + endDate
            h.ib.tvKhatmaStatus.text = "الورد اليومي: " + U.digits("$perDay", ar) + " صفحة — أنجزت " +
                U.digits("${k.donePages}", ar) + " صفحة (" + U.digits("$donePct", ar) + "٪)" +
                if (k.donePages >= com.daftari.app.library.Khatma.TOTAL_PAGES) " — اكتملت الختمة، تقبل الله ✓" else ""
            h.ib.btnKhatmaDone.isEnabled = k.donePages < com.daftari.app.library.Khatma.TOTAL_PAGES
            h.ib.btnKhatmaDone.setOnClickListener {
                k.donePages = (k.donePages + perDay).coerceAtMost(com.daftari.app.library.Khatma.TOTAL_PAGES)
                HifzStore.saveKhatmas(requireContext(), ks)
                markWirdTask(); refresh()
            }
        }
    }
    private fun markWirdTask() {
        lifecycleScope.launch(Dispatchers.IO) {
            val dao = com.daftari.app.data.AppDb.get(requireContext()).dao()
            val task = dao.activeTasks().find { it.title == "ورد القرآن" }
            if (task != null) dao.saveTaskState(com.daftari.app.data.FixedTaskState(U.today(), task.id, true))
        }
    }
    private fun newKhatmaDialog() {
        val opts = arrayOf("7 أيام", "15 يومًا", "30 يومًا", "60 يومًا", "90 يومًا")
        val vals = intArrayOf(7, 15, 30, 60, 90)
        AlertDialog.Builder(requireContext()).setTitle("مدة الختمة").setItems(opts) { _, w ->
            val input = EditText(requireContext()).apply {
                setText("ختمة " + U.digits("${vals[w]}", prefs.arabicDigits) + " يوم")
                inputType = InputType.TYPE_CLASS_TEXT
            }
            AlertDialog.Builder(requireContext()).setTitle("اسم الختمة").setView(input)
                .setPositiveButton("ابدأ") { _, _ ->
                    val ks = HifzStore.khatmas(requireContext())
                    ks.add(Khatma("k" + System.currentTimeMillis(), input.text.toString().ifBlank { "ختمة" }, vals[w], U.today(), 0))
                    HifzStore.saveKhatmas(requireContext(), ks); refresh()
                }.setNegativeButton("إلغاء", null).show()
        }.show()
    }

    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
