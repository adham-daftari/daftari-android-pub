package com.daftari.app.ui.day

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.RecyclerView
import com.daftari.app.data.FixedTask
import com.daftari.app.data.HourTask
import com.daftari.app.data.PrayerState
import com.daftari.app.databinding.ItemFixedTaskBinding
import com.daftari.app.databinding.ItemHourBinding
import com.daftari.app.databinding.ItemManageTaskBinding
import com.daftari.app.databinding.ItemPrayerBinding

class FixedTasksAdapter(val onToggle: (Long, Boolean) -> Unit) : RecyclerView.Adapter<FixedTasksAdapter.VH>() {
    private var tasks: List<FixedTask> = emptyList()
    private var states: Map<Long, Boolean> = emptyMap()
    private var binding = false
    fun submit(t: List<FixedTask>, s: Map<Long, Boolean>) { tasks = t; states = s; notifyDataSetChanged() }
    class VH(val b: ItemFixedTaskBinding) : RecyclerView.ViewHolder(b.root)
    override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemFixedTaskBinding.inflate(LayoutInflater.from(p.context), p, false))
    override fun getItemCount() = tasks.size
    override fun onBindViewHolder(h: VH, pos: Int) {
        val t = tasks[pos]
        h.b.cbTask.setOnCheckedChangeListener(null)
        h.b.cbTask.text = t.title
        h.b.cbTask.isChecked = states[t.id] == true
        h.b.cbTask.setOnCheckedChangeListener { _, ch -> onToggle(t.id, ch) }
    }
}

class PrayersAdapter(
    val onToggle: (String, Boolean) -> Unit,
    val onTime: (String, String) -> Unit,
    val fmt: (String) -> String
) : RecyclerView.Adapter<PrayersAdapter.VH>() {
    private var items: MutableList<PrayerState> = mutableListOf()
    fun submit(l: List<PrayerState>) { items = l.toMutableList(); notifyDataSetChanged() }
    class VH(val b: ItemPrayerBinding) : RecyclerView.ViewHolder(b.root) {
        var watcherSet = false
    }
    override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemPrayerBinding.inflate(LayoutInflater.from(p.context), p, false))
    override fun getItemCount() = items.size
    override fun onBindViewHolder(h: VH, pos: Int) {
        val it = items[pos]
        h.b.cbPrayer.setOnCheckedChangeListener(null)
        h.b.tvPrayerName.text = it.prayer
        h.b.cbPrayer.isChecked = it.done
        h.b.cbPrayer.setOnCheckedChangeListener { _, ch ->
            val p2 = h.bindingAdapterPosition
            if (p2 in items.indices) {
                val r = items[p2]
                items[p2] = r.copy(done = ch)
                onToggle(r.prayer, ch)
            }
        }
        h.b.etPrayerTime.setText(fmt(it.timeText))
        if (!h.watcherSet) {
            h.watcherSet = true
            h.b.etPrayerTime.doAfterTextChanged { s ->
                val p2 = h.bindingAdapterPosition
                if (p2 in items.indices) {
                    val r = items[p2]
                    val raw = com.daftari.app.U.latin(s?.toString() ?: "")
                    items[p2] = r.copy(timeText = raw)
                    onTime(r.prayer, raw)
                }
            }
        }
    }
}

class HoursAdapter(
    val onChange: (Int, String, Boolean) -> Unit,
    val hourLabel: (Int) -> String
) : RecyclerView.Adapter<HoursAdapter.VH>() {
    private var items: MutableList<HourTask> = mutableListOf()
    fun submit(l: List<HourTask>) { items = l.toMutableList(); notifyDataSetChanged() }
    class VH(val b: ItemHourBinding) : RecyclerView.ViewHolder(b.root) { var watcherSet = false }
    override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemHourBinding.inflate(LayoutInflater.from(p.context), p, false))
    override fun getItemCount() = items.size
    override fun onBindViewHolder(h: VH, pos: Int) {
        val it = items[pos]
        h.b.tvHour.text = hourLabel(it.hour)
        h.b.cbHour.setOnCheckedChangeListener(null)
        h.b.etHourTask.setText(it.task)
        h.b.cbHour.isChecked = it.done
        h.b.cbHour.setOnCheckedChangeListener { _, ch ->
            val p2 = h.bindingAdapterPosition
            if (p2 in items.indices) {
                val r = items[p2]
                items[p2] = r.copy(done = ch)
                onChange(r.hour, r.task, ch)
            }
        }
        if (!h.watcherSet) {
            h.watcherSet = true
            h.b.etHourTask.doAfterTextChanged { s ->
                val p2 = h.bindingAdapterPosition
                if (p2 in items.indices) {
                    val row = items[p2]
                    items[p2] = row.copy(task = s?.toString() ?: "")
                    onChange(row.hour, s?.toString() ?: "", row.done)
                }
            }
        }
    }
}

class ManageTasksAdapter(
    val items: MutableList<FixedTask>,
    val onDelete: (FixedTask) -> Unit,
    val onMoved: () -> Unit
) : RecyclerView.Adapter<ManageTasksAdapter.VH>() {
    class VH(val b: ItemManageTaskBinding) : RecyclerView.ViewHolder(b.root)
    override fun onCreateViewHolder(p: ViewGroup, v: Int) = VH(ItemManageTaskBinding.inflate(LayoutInflater.from(p.context), p, false))
    override fun getItemCount() = items.size
    override fun onBindViewHolder(h: VH, pos: Int) {
        val t = items[pos]
        h.b.tvTaskTitle.text = t.title
        h.b.tvDelete.setOnClickListener { onDelete(t) }
    }
    fun notifyOrderChanged() { onMoved() }
}
