package com.daftari.app.ui.adhkar

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.U
import com.daftari.app.data.Prefs
import com.daftari.app.databinding.FragmentAdhkarSectionBinding
import com.daftari.app.databinding.ItemDhikrBinding

class AdhkarSectionFragment : Fragment() {
    companion object { fun new(id: Int) = AdhkarSectionFragment().apply { arguments = Bundle().apply { putInt("id", id) } } }
    private var _b: FragmentAdhkarSectionBinding? = null
    private val b get() = _b!!
    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentAdhkarSectionBinding.inflate(i, c, false); return b.root
    }
    override fun onViewCreated(v: View, s: Bundle?) {
        // ٢٥ ديسمبر ٢٠٢٦ — **الشاشة كانت بتفضل كريمية فاضية في الحالتين دول.**
        // `return` صامت في `onViewCreated` = صفحة بيضا بلا أي كلمة: المستخدم مش عارف
        // إذا كان بيحمّل ولا اتعلق ولا إيه. القاعدة: **شاشة فاضية بلا رسالة = عيب.**
        // الرسالة أسوأ من المحتوى، وأحسن مليون مرة من الفراغ.
        if (!LegacyAdhkarAccess.enabled) { say("الأذكار غير متاحة في هذه النسخة — ارجع لشاشة الأذكار."); return }
        val prefs = Prefs(requireContext())
        val id = arguments?.getInt("id") ?: 0
        val sec = AdhkarStore.get(requireContext()).find { it.id == id }
        if (sec == null) {
            say("القسم ده غير موجود في النسخة — ارجع لشاشة الأذكار واختار قسم تاني.")
            return
        }
        b.tvSecTitle.text = sec.title
        b.rvDhikr.layoutManager = LinearLayoutManager(requireContext())
        // العدّاد محفوظ لليوم الحالي: تقفل الشاشة وترجع تلاقي اللي عدّيته زي ما هو
        val sp = com.daftari.app.tools.T.sp(requireContext())
        val day = com.daftari.app.tools.T.today()
        fun key(i: Int) = "adh_${day}_${sec.id}_$i"
        b.rvDhikr.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            val counts = IntArray(sec.items.size) { sp.getInt(key(it), 0).coerceAtMost(sec.items[it].repeat) }
            fun save(pos: Int) {
                sp.edit().putInt(key(pos), counts[pos]).apply()
                val allDone = sec.items.indices.all { counts[it] >= sec.items[it].repeat }
                val flag = "adh_done_${day}_${sec.id}"
                if (allDone && !sp.getBoolean(flag, false)) {
                    sp.edit().putBoolean(flag, true).apply()
                    com.daftari.app.tools.T.logAction(requireContext(), "adhkar")
                }
            }
            override fun onCreateViewHolder(p: ViewGroup, vt: Int): RecyclerView.ViewHolder =
                object : RecyclerView.ViewHolder(ItemDhikrBinding.inflate(LayoutInflater.from(p.context), p, false).root) {}
            override fun getItemCount() = sec.items.size
            override fun onBindViewHolder(h: RecyclerView.ViewHolder, pos: Int) {
                val ib = ItemDhikrBinding.bind(h.itemView)
                val d = sec.items[pos]
                ib.tvDhikrText.text = if (com.daftari.app.data.Prefs(requireContext()).getB("adh_tashkeel", true)) d.text else stripTashkeel(d.text)
                ib.tvDhikrNote.text = d.note; ib.tvDhikrNote.visibility = if (d.note.isBlank()) View.GONE else View.VISIBLE
                fun label() = if (d.repeat <= 1) "تم" else U.digits("${counts[pos]}") + " / " + U.digits("${d.repeat}")
                ib.btnCount.text = label()
                if (counts[pos] >= d.repeat) ib.btnCount.isEnabled = false
                ib.btnCount.setOnClickListener {
                    if (counts[pos] < d.repeat) counts[pos]++
                    ib.btnCount.text = label()
                    save(pos)
                    if (counts[pos] >= d.repeat) {
                        ib.btnCount.isEnabled = false
                        if (com.daftari.app.data.Prefs(requireContext()).getB("adh_vib", true)) {
                            try {
                                val vb = requireContext().getSystemService(android.os.Vibrator::class.java)
                                if (android.os.Build.VERSION.SDK_INT >= 26) vb?.vibrate(android.os.VibrationEffect.createOneShot(40, android.os.VibrationEffect.DEFAULT_AMPLITUDE)) else @Suppress("DEPRECATION") vb?.vibrate(40)
                            } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                        }
                    }
                }
            }
        }
    }
    /** رسالة واحدة وسط الشاشة بدل صفحة فاضية. */
    private fun say(msg: String) {
        try {
            val c = requireContext()
            b.tvSecTitle.text = "الأذكار"
            b.rvDhikr.adapter = null
            b.rvDhikr.visibility = View.GONE
            val tv = android.widget.TextView(c).apply {
                text = msg
                textSize = 15f
                gravity = android.view.Gravity.CENTER
                setPadding(24, 48, 24, 24)
                setTextColor(c.resources.getColor(com.daftari.app.R.color.muted, null))
            }
            // ٢٦ ديسمبر ٢٠٢٦ — الرسالة كانت بتتضاف **بلا LayoutParams**، فالـLinearLayout
            // بيديها wrap_content وعرضها بقدر النص، ولو القايمة اتشالت بالوزن تفضل مساحة
            // فاضية تحتها. الشاشة كانت بتتصوّر «فاضية» والرسالة موجودة. القاعدة:
            // رسالة بلا مساحة = زي رسالة غير موجودة. بتاخد عرض الأب كامل ووزن المساحة الباقية.
            val lp = android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            (b.root as? android.view.ViewGroup)?.addView(tv, lp)
            tv.bringToFront()
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
    }

    /** نص الذكر بلا تشكيل: نحذف الحركات والعلامات فقط، ولا نغيّر أي حرف من النص */
    private fun stripTashkeel(t: String): String = t.replace(Regex("[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u0640]"), "")

    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
