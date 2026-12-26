package com.daftari.app.build.dhikr

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.ui.doors.Routes

/**
 * DHIKR-03 — مكتبتي: مذكرات وقوائم قراءة وكتب لاحقًا ونسخ احتياطي.
 *
 * **اللي بيشتغل فعلًا:** ثلاث دفاتر محلية (مذكرات · قوائم قراءة · كتب لاحقًا) بمخزن مستقل،
 * إضافة/حذف، وربط المدخل بكتاب من فهرس المكتبة الموجود (`Routes`)، وتصدير النسخة الاحتياطية
 * كـJSON يتشارك، واستيراد بيدمج ولا بيمسح (أي معرّف موجود بيتخطّى).
 */
class DhikrLibrary : Fragment() {
    private lateinit var col: LinearLayout
    private lateinit var ctx0: android.content.Context
    private var tab = 0

    private val keys = arrayOf("notes", "lists", "later")
    private val titles = arrayOf("مذكراتي", "قوائم القراءة", "كتب لاحقًا")

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        ctx0 = requireContext()
        val sc = B2.screen(ctx0, "مكتبتي", "مذكرات · قوائم قراءة · كتب لاحقًا · نسخة احتياطية")
        col = sc.col
        build()
        return sc.root
    }

    private fun build() {
        val ctx = ctx0
        col.removeAllViews()
        B2.load(ctx)
        col.addView(B2.t(ctx, "مكتبتي", 22f, B2.TITLE, bold = true, center = true))
        col.addView(B2.t(ctx, "مذكرات · قوائم قراءة · كتب لاحقًا · نسخة احتياطية", 11f, B2.SUB, center = true))

        val tabs = DK.hrow(ctx)
        titles.forEachIndexed { idx, t ->
            val on = idx == tab
            tabs.addView(B2.chipView(ctx, t, on).apply {
                isClickable = true
                setOnClickListener { tab = idx; build() }
            }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = B2.dp(ctx, 4) })
        }
        col.addView(tabs)

        val key = keys[tab]
        val rows = DK.rows(ctx, key)
        col.addView(B2.section(ctx, titles[tab], DK.n(ctx, rows.size)))
        if (rows.isEmpty()) {
            val e = B2.card(ctx, 12, 14, 14)
            col.addView(e)
            e.addView(B2.t(ctx, "فاضي", 13f, B2.INK, bold = true, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            e.addView(B2.t(ctx, "ضيف أول مدخل بالزرار تحت.", 11f, B2.MUTED, center = true).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        }
        for (r in rows) {
            val card = B2.card(ctx, 12, 10, 13)
            col.addView(card)
            card.addView(B2.t(ctx, r.optString("t", ""), 14f, B2.INK, bold = true))
            val note = r.optString("n")
            if (note.isNotBlank()) card.addView(B2.t(ctx, note, 11.5f, B2.MUTED).apply { setPadding(0, B2.dp(ctx, 3), 0, 0) })
            val book = r.optString("book")
            if (book.isNotBlank()) {
                card.addView(B2.t(ctx, "الكتاب: " + Routes.label(book), 11f, B2.INK).apply { setPadding(0, B2.dp(ctx, 3), 0, 0) })
                card.setOnClickListener {
                    val f = Routes.open(book)
                    if (f == null) Toast.makeText(ctx, "الكتاب مش متاح في النسخة الحالية", Toast.LENGTH_SHORT).show()
                    else try { com.daftari.app.tools.T.push(this, f) } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e) }
                }
            }
            card.setOnLongClickListener {
                AlertDialog.Builder(ctx).setMessage("تحذف «" + r.optString("t") + "»؟")
                    .setPositiveButton("احذف") { _, _ -> DK.dropRow(ctx, key, r.optString("id")); build() }
                    .setNegativeButton("رجوع", null).show()
                true
            }
        }

        col.addView(B2.button(ctx, "ضيف مدخل") { ask(key) }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
        })

        col.addView(B2.section(ctx, "النسخة الاحتياطية", onDark = true))
        val bRow = DK.hrow(ctx)
        DK.addW(bRow, B2.button(ctx, "صدّر", primary = false) { exportAll() }, 1f, 0)
        DK.addW(bRow, B2.button(ctx, "استورد", primary = false) { importAll() }, 1f, 8)
        col.addView(bRow)
        col.addView(B2.note(ctx, "التصدير بيطلع JSON لدفاتر الباب ده ويتشارك بأي تطبيق. الاستيراد بيدمج: أي مدخل بمعرّف موجود بيتخطّى، فما بيمسحش حاجة."))
    }

    private fun ask(key: String) {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val title = EditText(ctx).apply { hint = "العنوان"; textSize = 15f }
        val note = EditText(ctx).apply { hint = "ملاحظة (اختياري)"; textSize = 15f }
        box.addView(title); box.addView(note)
        AlertDialog.Builder(ctx).setTitle("مدخل جديد").setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val t = title.text.toString().trim()
                if (t.isBlank()) { Toast.makeText(ctx, "اكتب عنوانًا", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                DK.addRow(ctx, key, org.json.JSONObject().put("t", t).put("n", note.text.toString().trim()))
                build()
            }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun exportAll() {
        val ctx = ctx0
        try {
            val root = org.json.JSONObject()
            for (k in keys) {
                val arr = org.json.JSONArray()
                DK.rows(ctx, k).forEach { arr.put(it) }
                root.put(k, arr)
            }
            val dir = java.io.File(ctx.cacheDir, "shares").apply { mkdirs() }
            val f = java.io.File(dir, "dhikr-backup.json")
            f.writeText(root.toString(2), Charsets.UTF_8)
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(i, "شارك النسخة"))
        } catch (e: Throwable) {
            com.daftari.app.CrashGuard.log(e)
            Toast.makeText(ctx, "تعذّر التصدير", Toast.LENGTH_SHORT).show()
        }
    }

    private fun importAll() {
        val ctx = ctx0
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(B2.dp(ctx, 18), B2.dp(ctx, 8), B2.dp(ctx, 18), 0)
        }
        val f = EditText(ctx).apply { hint = "الصق محتوى النسخة (JSON)"; textSize = 13f; minLines = 4 }
        box.addView(f)
        AlertDialog.Builder(ctx).setTitle("استيراد").setView(box)
            .setPositiveButton("استورد") { _, _ ->
                try {
                    val root = org.json.JSONObject(f.text.toString())
                    var added = 0
                    for (k in keys) {
                        val arr = root.optJSONArray(k) ?: continue
                        val existing = DK.rows(ctx, k).map { it.optString("id") }.toSet()
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            if (o.optString("id") in existing) continue
                            DK.addRow(ctx, k, o)
                            added++
                        }
                    }
                    Toast.makeText(ctx, "اتضاف " + DK.n(ctx, added) + " مدخل", Toast.LENGTH_SHORT).show()
                    build()
                } catch (e: Throwable) {
                    Toast.makeText(ctx, "الصيغة مش مفهومة", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
