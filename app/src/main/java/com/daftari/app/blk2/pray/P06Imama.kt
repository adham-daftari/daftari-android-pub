package com.daftari.app.blk2.pray

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.daftari.app.blk2.B2
import com.daftari.app.blk2.GlyphKind
import org.json.JSONArray
import org.json.JSONObject

/**
 * PRAY-06 — مدرّب الإمامة والاقتداء بأشجار قرار.
 *
 * **المحرك حقيقي، والمحتوى مش موجود:** الشجرة بتتقرا من بيانات (`PStore`)، والمحرك بيمشي عليها
 * سؤال → اختيار → نتيجة، وبيسجّل المسار اللي مشيت فيه.
 *
 * الشجرة الافتراضية **فاضية** وبتقول «محتاج مصدر»: ترتيب من يؤم الناس ومسائل الاقتداء أحكام
 * شرعية، وكل عقدة لازم تيجي بمصدرها. مفيش عقدة مكتوبة من عندي.
 */
class P06Imama : Fragment() {

    override fun onCreateView(i: LayoutInflater, c: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        val store = PStore(ctx)
        val sc = B2.screen(ctx, "مدرّب الإمامة والاقتداء", "شجرة قرار، بمصادرها")
        val col = sc.col

        val tree = TreeLoader.load(store.s("imama_tree", ""))
        val path = store.list("imama_path")

        val card = B2.card(ctx, 12, 14, 14)
        card.addView(B2.t(ctx, if (tree == null) "مفيش شجرة محمّلة" else "الشجرة: " + com.daftari.app.ArCount.count(tree.nodes.size.toLong(), "عقدة واحدة", "عقدتان", "عقد", "عقدة", com.daftari.app.U.arabicMode), 14f, B2.INK, bold = true))
        card.addView(B2.t(ctx,
            if (tree == null) "المحرك جاهز، والمحتوى محتاج مصدر معتمد قبل ما يتحمّل."
            else "العقدة الحالية: " + (tree.currentLabel(path) ?: "البداية"),
            11f, B2.MUTED).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 4)
            }
        })
        col.addView(card)

        if (tree == null) {
            col.addView(B2.section(ctx, "المحتوى", onDark = true))
            col.addView(B2.t(ctx, "محتاج مصدر", 12f, B2.INK, bold = true).apply {
                background = B2.round(ctx, B2.CARD_IN, 8)
                setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            col.addView(B2.note(ctx, "الأسئلة اللي الشجرة المفروض تسألها (ومحتاجة مصدر لكل واحدة): من الأحق بالإمامة عند تعدد المؤهلين · حكم اقتداء من يقرأ أقل بمن يقرأ أكثر · موقف المأموم إذا سبق الإمام أو تأخر · حكم الاقتداء بمن يقصر في شرط من شروط الصلاة. المحرك بيستقبل الشجرة كـJSON جاهز، وما بيفتيش."))
        } else {
            col.addView(B2.section(ctx, "الخطوة الحالية"))
            val node = tree.current(path)
            if (node == null) {
                col.addView(B2.note(ctx, "الشجرة خلصت — اضغط «ابدأ من الأول»."))
            } else {
                col.addView(B2.t(ctx, node.question, 12.5f, B2.INK, bold = true).apply {
                    background = B2.round(ctx, B2.CARD_IN, 8)
                    setPadding(B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10), B2.dp(ctx, 10))
                })
                for (opt in node.options) {
                    col.addView(B2.row(ctx, GlyphKind.CHECK, opt.label, opt.source, chevron = true, onClick = {
                        store.addToList("imama_path", opt.id)
                        recreate()
                    }))
                }
            }
        }

        col.addView(B2.section(ctx, "المسار", onDark = true))
        if (path.isEmpty()) col.addView(B2.note(ctx, "مفيش مسار مسجّل."))
        for (p in path) col.addView(B2.row(ctx, GlyphKind.TARGET, p, null))
        col.addView(B2.button(ctx, "ابدأ من الأول", primary = false).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = B2.dp(ctx, 10)
            }
            setOnClickListener {
                store.saveList("imama_path", emptyList())
                recreate()
            }
        })
        return sc.root
    }

    private fun recreate() {
        try { parentFragmentManager.beginTransaction().detach(this).attach(this).commit() } catch (e: Throwable) {}
    }
}

/** عقدة في شجرة القرار: سؤال، اختيارات، وكل اختيار بيودي لعقدة تانية أو نتيجة. */
class TreeNode(val id: String, val question: String, val options: List<TreeOption>)
class TreeOption(val id: String, val label: String, val next: String, val source: String)
class DecisionTree(val nodes: Map<String, TreeNode>) {
    fun current(path: List<String>): TreeNode? {
        var id = "start"
        for (step in path) {
            val node = nodes[id] ?: return null
            id = node.options.firstOrNull { it.id == step }?.next ?: return null
        }
        return nodes[id]
    }
    fun currentLabel(path: List<String>): String? = current(path)?.question
}

/** يحمّل الشجرة من JSON: {"nodes":[{"id":"start","question":"…","options":[{"id":"a","label":"…","next":"n2","source":"…"}]}]} */
object TreeLoader {
    fun load(raw: String): DecisionTree? {
        if (raw.isBlank()) return null
        return try {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("nodes") ?: return null
            val map = LinkedHashMap<String, TreeNode>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val opts = ArrayList<TreeOption>()
                val oa: JSONArray = o.optJSONArray("options") ?: JSONArray()
                for (j in 0 until oa.length()) {
                    val oo = oa.getJSONObject(j)
                    opts.add(TreeOption(oo.optString("id"), oo.optString("label"), oo.optString("next"), oo.optString("source")))
                }
                map[o.optString("id")] = TreeNode(o.optString("id"), o.optString("question"), opts)
            }
            DecisionTree(map)
        } catch (e: Throwable) { com.daftari.app.CrashGuard.log(e); null }
    }
}
