package com.daftari.app.ui.tasks

import com.daftari.app.ui.design.ScopedPalette

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.CrashGuard
import com.daftari.app.data.Todo
import com.daftari.app.data.TodoStore
import com.daftari.app.databinding.FragmentTasksBinding
import com.daftari.app.databinding.ItemTodoBinding
import com.daftari.app.prayer.AdhanScheduler
import java.time.LocalDate
import java.util.UUID
import com.daftari.app.ui.design.Depth

class TasksFragment : Fragment() {
    private var _b: FragmentTasksBinding? = null
    private val b get() = _b!!
    private var mode = "day"
    private var list: List<Todo> = emptyList()
    private val adapter = Ad()

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        _b = FragmentTasksBinding.inflate(i, c, false); return b.root
    }

    override fun onViewCreated(v: View, s: Bundle?) {
        // طبقة العمق (١٧ ديسمبر ٢٠٢٦): إطار محفور حوالين الشاشة + كروت بتدرّج وحدّ ذهبي.
        Depth.attachFrame(v)
        Depth.deepenCards(v)
        b.rvTasks.layoutManager = LinearLayoutManager(requireContext())
        b.rvTasks.adapter = adapter
        b.btnAddTask.setOnClickListener {
            val t = b.etTask.text.toString().trim()
            if (t.isEmpty()) { toast("اكتب المهمة أولًا"); return@setOnClickListener }
            TodoStore.add(requireContext(), Todo(UUID.randomUUID().toString(), t, LocalDate.now().toString(), -1, 1, false, LocalDate.now().toString()))
            b.etTask.setText(""); refresh()
        }
        b.btnViewDay.setOnClickListener { mode = "day"; refresh() }
        b.btnViewWeek.setOnClickListener { mode = "week"; refresh() }
        b.btnViewMonth.setOnClickListener { mode = "month"; refresh() }
        b.btnViewAll.setOnClickListener { mode = "all"; refresh() }
        refresh()
    }

    /**
     * مهام بيكتبها `blk2` في `s48_tasks` — كانت بتضيع من الشاشة دي تمامًا.
     * **قراءة بس**: بنعرضها جنب مهام TodoStore، ومفيش تعديل ولا حذف ولا ترحيل،
     * فبيانات المستخدم ما بتتحركش من مكانها.
     */
    private fun s48Tasks(): List<Todo> = try {
        com.daftari.app.blk2.L.store(requireContext(), "s48_tasks").list().mapIndexedNotNull { i, o ->
            val title = o.optString("title").trim()
            if (title.isEmpty()) null
            else Todo("s48:$i:${title.hashCode()}", title, "", -1, 0, false, "")
        }
    } catch (e: Throwable) { CrashGuard.log(e); emptyList() }

    private fun refresh() {
        list = TodoStore.filter(TodoStore.all(requireContext()), mode, LocalDate.now()) + s48Tasks()
        adapter.notifyDataSetChanged()
        b.boxEmpty.visibility = if (list.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
        b.rvTasks.visibility = if (list.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
        val n = mapOf("day" to b.btnViewDay, "week" to b.btnViewWeek, "month" to b.btnViewMonth, "all" to b.btnViewAll)
        // ٢١ ديسمبر ٢٠٢٦ — الشفافية ٠٫٥ على خلفية كحلية نزّلت النص لـ٣٫٣٨–٤٫٠٣:١.
        // التمييز بقى باللون الصلب مش بالشفافية، واللون الأصلي محفوظ في tag.
        n.forEach { (k, btn) ->
            val orig = (btn.tag as? Int) ?: btn.currentTextColor.also { btn.tag = it }
            btn.alpha = 1f
            btn.setTextColor(if (k == mode) orig else 0xFFA8B0C4.toInt())
        }
        AdhanScheduler.scheduleTodos(requireContext())
    }

    private fun toast(t: String) = Toast.makeText(requireContext(), t, Toast.LENGTH_SHORT).show()

    private fun update(t: Todo) {
        val all = TodoStore.all(requireContext())
        val idx = all.indexOfFirst { it.id == t.id }
        if (idx >= 0) { all[idx] = t; TodoStore.save(requireContext(), all) }
        refresh()
    }

    private fun edit(t: Todo) {
        val et = EditText(requireContext()).apply { setText(t.title) }
        val box = android.widget.LinearLayout(requireContext()).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(40, 20, 40, 0); addView(et) }
        val items = arrayOf("تغيير التاريخ", "تغيير الوقت (للتذكير)", "إزالة الوقت", "الأولوية: عادية", "الأولوية: مهمة", "الأولوية: عاجلة")
        AlertDialog.Builder(requireContext()).setTitle("تعديل المهمة").setView(box)
            .setPositiveButton("حفظ") { _, _ -> t.title = et.text.toString().trim().ifEmpty { t.title }; update(t) }
            .setNeutralButton("خيارات") { _, _ ->
                AlertDialog.Builder(requireContext()).setItems(items) { _, w ->
                    t.title = et.text.toString().trim().ifEmpty { t.title }
                    when (w) {
                        0 -> { val d = try { LocalDate.parse(t.dueDate) } catch (e: Exception) { LocalDate.now() }
                            DatePickerDialog(requireContext(), { _, y, m, day -> t.dueDate = LocalDate.of(y, m + 1, day).toString(); update(t) }, d.year, d.monthValue - 1, d.dayOfMonth).show() }
                        1 -> { val m0 = if (t.dueMin < 0) 9 * 60 else t.dueMin
                            TimePickerDialog(requireContext(), { _, h, mi -> t.dueMin = h * 60 + mi; if (t.dueDate.isEmpty()) t.dueDate = LocalDate.now().toString(); update(t) }, m0 / 60, m0 % 60, false).show() }
                        2 -> { t.dueMin = -1; AdhanScheduler.cancelTodo(requireContext(), t.id); update(t) }
                        3 -> { t.priority = 1; update(t) }
                        4 -> { t.priority = 2; update(t) }
                        5 -> { t.priority = 3; update(t) }
                    }
                }.show()
            }
            .setNegativeButton("إلغاء", null).show()
    }

    inner class Ad : RecyclerView.Adapter<Ad.VH>() {
        inner class VH(val v: ItemTodoBinding) : RecyclerView.ViewHolder(v.root)
        override fun onCreateViewHolder(p: ViewGroup, t: Int) = VH(ItemTodoBinding.inflate(LayoutInflater.from(p.context), p, false))
        override fun getItemCount() = list.size
        override fun onBindViewHolder(h: VH, pos: Int) {
            val t = list[pos]
            h.v.tvTodoTitle.text = t.title
            h.v.tvTodoTitle.paintFlags = if (t.done) h.v.tvTodoTitle.paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                else h.v.tvTodoTitle.paintFlags and android.graphics.Paint.STRIKE_THRU_TEXT_FLAG.inv()
            val readonly = t.id.startsWith("s48:")
            h.v.tvTodoCheck.text = if (readonly) "•" else if (t.done) "☑" else "☐"
            // ١٩ ديسمبر ٢٠٢٦: وصف وصول للمربع وزر الحذف (كانوا رموز بلا وصف).
            h.v.tvTodoCheck.contentDescription = if (t.done) "المهمة مكتملة، اضغط لإرجاعها" else "المهمة غير مكتملة، اضغط لتعليمها كمكتملة"
            h.v.tvTodoDel.contentDescription = "حذف المهمة"
            val time = if (t.dueMin >= 0) com.daftari.app.U.digits(java.lang.String.format(java.util.Locale.ROOT, " • %02d:%02d", t.dueMin / 60, t.dueMin % 60)) else ""
            h.v.tvTodoMeta.text = (if (t.dueDate.isEmpty()) "بدون تاريخ" else t.dueDate) + time
            h.v.tvTodoPri.text = when (t.priority) { 3 -> "عاجلة"; 2 -> "مهمة"; else -> "" }
            h.v.tvTodoPri.setTextColor(if (t.priority == 3) ScopedPalette.NAVY else ScopedPalette.EMERALD)
            // صف من s48_tasks مالوش علامة تفاعل: الشاشة دي مش بتكتب فيه.
            h.v.tvTodoCheck.setOnClickListener { if (readonly) return@setOnClickListener; t.done = !t.done; if (t.done) AdhanScheduler.cancelTodo(requireContext(), t.id); update(t) }
            h.v.root.setOnClickListener { edit(t) }
            h.v.tvTodoDel.visibility = if (readonly) android.view.View.GONE else android.view.View.VISIBLE
            h.v.tvTodoDel.setOnClickListener {
                AlertDialog.Builder(requireContext()).setMessage("حذف المهمة؟")
                    .setPositiveButton("حذف") { _, _ ->
                        AdhanScheduler.cancelTodo(requireContext(), t.id)
                        TodoStore.save(requireContext(), TodoStore.all(requireContext()).filter { it.id != t.id }); refresh()
                    }.setNegativeButton("إلغاء", null).show()
            }
        }
    }
    override fun onDestroyView() { super.onDestroyView(); _b = null }
}
