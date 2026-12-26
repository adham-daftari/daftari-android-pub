package com.daftari.app.ui.doors

import com.daftari.app.ui.design.ScopedPalette

import com.daftari.app.U
import com.daftari.app.data.Prefs

import com.daftari.app.ui.design.AppColors
import com.daftari.app.ui.design.StateView
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.tools.T
import com.daftari.app.ui.design.DoorIcons
import com.daftari.app.ui.design.Tokens
import com.daftari.app.ui.design.Ui
import org.json.JSONObject

/** يقرأ خريطة التموضع من الملف: الباب والترتيب ومستوى الظهور */
object Placement {
    data class Item(val id: String, val door: String, val order: Int, val level: String, val shortcut: Boolean)
    /**
     * ٢٦ ديسمبر ٢٠٢٦ — **`target` = باب مرآة.** الباب اللي مالوش وحدات خاصة بيه
     * (زي «المكتبة» و«الفتاوى» على الدايرة) بيفتح شاشة موجودة بدل ما يفتح شاشة باب
     * فاضية. الوحدات نفسها بتفضل تحت بابها الأصلي (`knowledge`)، فمفيش وحدة بتتحسب مرتين.
     */
    data class Door(val id: String, val label: String, val order: Int, val target: String = "")

    private var cacheItems: List<Item>? = null
    private var cacheDoors: List<Door>? = null

    fun items(ctx: Context): List<Item> {
        cacheItems?.let { return it }
        val out = ArrayList<Item>()
        try {
            val js = JSONObject(ctx.assets.open("design/placement.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val arr = js.getJSONArray("screens")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.getString("id")
                if (id == "AdhkarSectionFragment") continue // قسم قديم محجوب في هذه النسخة
                // ٢٦ ديسمبر ٢٠٢٦ — **مركز الصحة شاشة فاضية تمامًا** (صفر نص في شجرة الواجهة
                // على fd02ab2) ومحتواه مش في الحزمة. قرار Main: **تتشال من المسار، مش
                // تاخد رسالة.** الحجب هنا مش في `placement.json` لأن الملف ملك ريبو المحتوى،
                // ونفس السطر المحجوب فوق بيستخدم الآلية دي بالظبط.
                if (id == "Lib:health_hub") continue // شاشة فاضية — محتواها مش في الحزمة
                // ٢٦ ديسمبر ٢٠٢٦ — **`hidden` = الشاشة موجودة ومش معروضة.** سبع شاشات
                // محتواها مواصفة بناء (معمار كود · خطوات بناء · معرض مكوّنات) اتشالت من
                // الشبكة بقرار صاحب التطبيق. شيلناها من الملف خالص كان بيكسر حارس
                // `verifyRoutesPlacement` (مسار في الكود ومش في الشبكة = دين جديد)،
                // فالعلم هنا بيقول «موجودة بقصد ومخفية بقصد» — والحارس بيفشل لو حد
                // شال العلم ده من غير ما يشيل الشاشة.
                if (o.optBoolean("hidden", false)) continue
                out.add(Item(id, o.getString("door"), o.optInt("order", 900),
                    o.optString("level", "advanced"), o.optBoolean("shortcut", false)))
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        cacheItems = out
        return out
    }

    fun doors(ctx: Context): List<Door> {
        cacheDoors?.let { return it }
        val out = ArrayList<Door>()
        try {
            val js = JSONObject(ctx.assets.open("design/placement.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val arr = js.getJSONArray("doors")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(Door(o.getString("id"), o.getString("label"), o.optInt("order", i * 10),
                    o.optString("target", "")))
            }
        } catch (e: Throwable) { CrashGuard.log(e) }
        cacheDoors = out.sortedBy { it.order }
        return cacheDoors!!
    }

    fun of(ctx: Context, door: String) = items(ctx).filter { it.door == door }.sortedBy { it.order }
}

/** شبكة الأبواب الثمانية — تُفتح من «المزيد» في الشريط السفلي */
class DoorsGridFragment : Fragment() {
    /**
     * شكل المصلي (قرار المستخدم، 11 ديسمبر 2026): سما فوق، كروت بيضا، دوائر لامعة، خط عربي عريض.
     * نفس أبواب ووحدات الشاشة القديمة بالحرف — الشكل بس اللي اتغير.
     */
    override fun onCreateView(inflater: android.view.LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        Tokens.load(ctx)
        return com.daftari.app.ui.design.MoslayUi.screen(ctx, "كل الأبواب والأدوات", "كل شيء في بابه") { col ->
            val colors = intArrayOf(
                ScopedPalette.NAVY, ScopedPalette.NAVY, ScopedPalette.EMERALD, ScopedPalette.NAVY,
                ScopedPalette.EMERALD, ScopedPalette.EMERALD, ScopedPalette.NAVY, ScopedPalette.NAVY
            )
            val quick = com.daftari.app.ui.design.MoslayUi.card(ctx)
            quick.addView(com.daftari.app.ui.design.MoslayUi.row(ctx, R.drawable.mh_glyph_more, ScopedPalette.NAVY, "بحث في كل شيء", "اكتب اسم أي شاشة أو أداة وتوصل لها من هنا") {
                T.push(this, SearchFragment())
            })
            quick.addView(com.daftari.app.ui.design.MoslayUi.row(ctx, R.drawable.mh_glyph_tasks, ScopedPalette.EMERALD, "شاشة اليوم", "الدفتر اليومي: التاريخ، الصلاة القادمة، المهام، وحلقة الإنجاز") {
                T.push(this, com.daftari.app.ui.day.DayFragment())
            })
            col.addView(quick)

            col.addView(com.daftari.app.ui.design.MoslayUi.section(ctx, "الأبواب"))
            val doors = Placement.doors(ctx).filter { it.id != "system" && it.id != "home" }
            // الفهرس كله فاضي (حزمة الأبواب مش مقروءة): حالة صريحة بدل شاشة فيها بحث بس.
            if (doors.isEmpty()) {
                StateView.show(
                    ctx, col, StateView.Kind.ERROR,
                    title = StateView.defaultTitle(StateView.Kind.ERROR, ""),
                    body = "تعذّر تحميل فهرس الأبواب. جرّب تاني، ولو كمل ابعتلنا سجل الأعطال.",
                    action = StateView.defaultAction(StateView.Kind.ERROR)?.let { label ->
                        label to { (activity as? com.daftari.app.MainActivity)?.recreate() }
                    }
                )
                return@screen
            }
            var card: LinearLayout? = null
            doors.forEachIndexed { i, d ->
                if (i % 4 == 0) { card = com.daftari.app.ui.design.MoslayUi.card(ctx); col.addView(card) }
                val doorGlyph = when (d.id) {
                    "worship" -> R.drawable.mh_glyph_qibla
                    "quran" -> R.drawable.mh_glyph_quran
                    "knowledge" -> R.drawable.mh_glyph_library
                    "dhikr" -> R.drawable.mh_glyph_azkar
                    "seasons" -> R.drawable.mh_glyph_tasks
                    "money" -> R.drawable.mh_glyph_zakat
                    "family" -> R.drawable.mh_glyph_hifz
                    "life" -> R.drawable.mh_glyph_khatma
                    else -> R.drawable.mh_glyph_more
                }
                val ic = android.widget.ImageView(ctx).apply {
                    setImageResource(doorGlyph)
                    setColorFilter(ScopedPalette.GOLD)
                    contentDescription = null
                }
                val box = com.daftari.app.ui.design.MoslayUi.glossyWrap(ctx, colors[i % colors.size], 34, ic)
                card!!.addView(com.daftari.app.ui.design.MoslayUi.rowWith(ctx, box, d.label, "") {
                    // باب مرآة: بيفتح الشاشة المستهدفة مباشرة بدل شاشة باب فاضية.
                    if (d.target.startsWith("lib:")) {
                        // ٢٦ ديسمبر ٢٠٢٦ — **باب تصنيف مكتبة**: `lib:<اسم التصنيف>` بيفتح
                        // قايمة كتب التصنيف ده من الكتالوج. الاسم هو نفسه اللي في
                        // `library2/catalog.json`، فمفيش رقم مكتوب بالإيد.
                        val cat = d.target.removePrefix("lib:")
                        T.push(this, com.daftari.app.library.BooksListScreen.make(cat))
                    } else if (d.target.isNotBlank()) {
                        val f = Routes.open(d.target)
                        if (f == null) T.toast(ctx, "هذه الشاشة غير متاحة الآن") else T.push(this, f)
                    } else T.push(this, DoorFragment.of(d.id))
                })
            }

            val sys = Placement.doors(ctx).firstOrNull { it.id == "system" }
            if (sys != null) {
                col.addView(com.daftari.app.ui.design.MoslayUi.section(ctx, sys.label))
                val sysCard = com.daftari.app.ui.design.MoslayUi.card(ctx)
                sysCard.addView(com.daftari.app.ui.design.MoslayUi.row(ctx, R.drawable.mh_glyph_library, ScopedPalette.NAVY, "الإعدادات والنسخ الاحتياطي", "الإعدادات، النسخ، التراخيص، الخصوصية، ما الجديد") {
                    T.push(this, com.daftari.app.ui.misc.MoreFragment())
                })
                sysCard.addView(com.daftari.app.ui.design.MoslayUi.row(ctx, R.drawable.mh_glyph_khatma, ScopedPalette.EMERALD, "معرض المكوّنات", "رموز التصميم وكل مكوّن بحالاته") {
                    T.push(this, com.daftari.app.ui.design.GalleryScreen())
                })
                sysCard.addView(com.daftari.app.ui.design.MoslayUi.row(ctx, R.drawable.mh_glyph_hifz, ScopedPalette.NAVY, "أدواتي", "عشرات الأدوات في مكان واحد") {
                    T.push(this, com.daftari.app.tools.ToolsHub())
                })
                col.addView(sysCard)
            }
        }
    }

    private fun doorTile(ctx: Context, d: Placement.Door): View {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(Tokens.dp(ctx, 6), Tokens.dp(ctx, 14), Tokens.dp(ctx, 6), Tokens.dp(ctx, 14))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Tokens.surface); cornerRadius = Tokens.dp(ctx, 18).toFloat()
                setStroke(Tokens.dp(ctx, 1), Tokens.greys[2])
            }
            elevation = Tokens.dp(ctx, 2).toFloat()
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(Tokens.dp(ctx, 5), Tokens.dp(ctx, 5), Tokens.dp(ctx, 5), Tokens.dp(ctx, 5)) }
            isClickable = true
            setOnClickListener { try { T.push(this@DoorsGridFragment, DoorFragment.of(d.id)) } catch (e: Throwable) { CrashGuard.log(e) } }
        }
        card.addView(DoorIcons.icon(ctx, DoorIcons.iconIdFor(d.id), Tokens.primary, 54))
        card.addView(TextView(ctx).apply {
            text = d.label; textSize = 13f; gravity = Gravity.CENTER; setTextColor(Tokens.greys[8])
            setPadding(0, Tokens.dp(ctx, 6), 0, 0)
        })
        val n = Placement.of(ctx, d.id).size
        card.addView(TextView(ctx).apply {
            text = com.daftari.app.ArCount.count(n.toLong(), "وحدة واحدة", "وحدتان", "وحدات", "وحدة", com.daftari.app.U.arabicMode); textSize = 11f; gravity = Gravity.CENTER; setTextColor(Tokens.greys[6])
        })
        return card
    }

    private fun lineRow(ctx: Context, title: String, sub: String, f: () -> Unit): View {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Tokens.dp(ctx, 14), Tokens.dp(ctx, 12), Tokens.dp(ctx, 14), Tokens.dp(ctx, 12))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Tokens.surface); cornerRadius = Tokens.dp(ctx, 14).toFloat(); setStroke(Tokens.dp(ctx, 1), Tokens.greys[2])
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = Tokens.dp(ctx, 6) }
            isClickable = true; setOnClickListener { try { f() } catch (e: Throwable) { CrashGuard.log(e) } }
        }
        row.addView(TextView(ctx).apply { text = title; textSize = 15f; setTextColor(Tokens.greys[8]) })
        if (sub.isNotEmpty()) row.addView(TextView(ctx).apply { text = sub; textSize = 12f; setTextColor(Tokens.greys[6]) })
        return row
    }
}

/** شاشة باب واحد: وحداته مرتبة، والمتقدم خلف زر */
class DoorFragment : Fragment() {
    companion object {
        /** سقف العناصر الظاهرة في المستوى الواحد قبل التجميع (ITM-0579). */
        private const val MAX_PER_LEVEL = 7
        fun of(door: String) = DoorFragment().apply { arguments = Bundle().apply { putString("door", door) } }
    }

    override fun onCreateView(inflater: android.view.LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        val ctx = requireContext()
        Tokens.load(ctx)
        val door = arguments?.getString("door") ?: "worship"
        // لون الباب في ترويسة أي شاشة: الباب المفتوح بيتسجل هنا مرة واحدة.
        com.daftari.app.build.blk4.B4.setCurrentDoor(ctx, door)
        val doorLabel = Placement.doors(ctx).firstOrNull { it.id == door }?.label ?: door
        val all = Placement.of(ctx, door)
        // مستويات مفتوحة دلوقتي — بتفضل مفتوحة عبر إعادة البناء (build بيعيد الرسم).
        // `advanced` القديم اتشال لأنه كان بيخلط المستوى بالحالة.
        val expanded = HashSet<String>()

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(com.daftari.app.ui.design.Adaptive.paddingPx(ctx), Tokens.dp(ctx, 16),
                com.daftari.app.ui.design.Adaptive.paddingPx(ctx), Tokens.dp(ctx, 28))
        }
        val sv = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            // على الشاشة الكبيرة المحتوى بيتقفل عند حد مقروء ويتوسّط؛ على الموبايل زي ما هو
            addView(com.daftari.app.ui.design.Adaptive.centered(ctx, col))
            setBackgroundColor(Tokens.greys[0]); isFillViewport = true
        }

        fun build() {
            col.removeAllViews()
            val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(DoorIcons.icon(ctx, DoorIcons.iconIdFor(door), Tokens.primary, 46))
            head.addView(TextView(ctx).apply {
                text = doorLabel; textSize = 21f; setTextColor(Tokens.primary)
                setPaddingRelative(Tokens.dp(ctx, 16), Tokens.dp(ctx, 4), 0, Tokens.dp(ctx, 4))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                try { typeface = ctx.resources.getFont(com.daftari.app.R.font.amiri_bold) } catch (e: Throwable) {}
            })
            col.addView(head)
            col.addView(Ui.muted(ctx, com.daftari.app.U.digits(all.size.toString()) + " وحدة في هذا الباب. الضغط على أي وحدة يفتحها."))

            // ── مستويات الظهور (ITM-0579) ──────────────────────────────────
            // أساسي (core/basic) بيظهر دايماً · شائع (common/tool) جوه الباب ·
            // متقدم (advanced) خلف زر «المزيد من الأدوات» زي ما كان.
            // **قاعدة السقف:** أي مستوى ما بيعرضش أكتر من ٧ عناصر قبل التجميع،
            // والباقي بيتجمّع في زر واحد عدده محسوب من البيانات نفسها.
            if (all.isEmpty()) {
                StateView.show(
                    ctx, col, StateView.Kind.EMPTY,
                    title = StateView.defaultTitle(StateView.Kind.EMPTY, doorLabel),
                    body = "الوحدات بتظهر هنا أول ما تتضاف."
                )
                return
            }
            val core = all.filter { it.level == "core" || it.level == "basic" }
            val common = all.filter { it.level == "common" || it.level == "tool" }
            val adv = all.filter { it.level == "advanced" }

            fun rowOf(item: Placement.Item): View {
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(Tokens.dp(ctx, 14), Tokens.dp(ctx, 13), Tokens.dp(ctx, 14), Tokens.dp(ctx, 13))
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(Tokens.surface); cornerRadius = Tokens.dp(ctx, 14).toFloat(); setStroke(Tokens.dp(ctx, 1), Tokens.greys[2])
                    }
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = Tokens.dp(ctx, 6) }
                    isClickable = true
                    setOnClickListener {
                        val f = Routes.open(item.id)
                        if (f == null) T.toast(ctx, "هذه الشاشة غير متاحة الآن") else try { T.push(this@DoorFragment, f) } catch (e: Throwable) { CrashGuard.log(e) }
                    }
                }
                // كل وحدة لها أيقونة حقيقية في دايرة: علامة بابها نفسها، بلا أي خانة فاضية
                val line = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                line.addView(DoorIcons.badge(ctx, DoorIcons.iconIdFor(door), Tokens.primary, 34))
                val texts = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPaddingRelative(Tokens.dp(ctx, 10), 0, 0, 0) }
                texts.addView(TextView(ctx).apply { text = Routes.label(item.id); textSize = 15f; setTextColor(Tokens.ink) })
                if (item.level == "advanced") texts.addView(TextView(ctx).apply { text = "متقدم"; textSize = 11f; setTextColor(Tokens.muted) })
                line.addView(texts)
                row.addView(line)
                return row
            }

            val multi = listOf(core, common, adv).count { it.isNotEmpty() } > 1
            fun group(key: String, title: String, items: List<Placement.Item>,
                      more: (Int) -> String, less: String) {
                if (items.isEmpty()) return
                // العنوان بيظهر بس لما الباب فيه أكتر من مستوى، عشان الباب البسيط ما يتزحمش
                if (multi) col.addView(Ui.muted(ctx, title + " · " + U.digits(items.size.toString()) + " وحدة"))
                val open = expanded.contains(key)
                val visible = if (open) items else items.take(MAX_PER_LEVEL)
                visible.forEach { col.addView(rowOf(it)) }
                val rest = items.size - visible.size
                when {
                    rest > 0 -> col.addView(Ui.button(ctx, more(rest)) { expanded.add(key); build() })
                    open && items.size > MAX_PER_LEVEL ->
                        col.addView(Ui.button(ctx, less) { expanded.remove(key); build() })
                }
            }

            group("core", "الأساسي", core, { "بقية الأساسي (" + it + ")" }, "طيّ الأساسي")
            group("common", "الشائع", common, { "بقية الشائع (" + it + ")" }, "طيّ الشائع")
            group("advanced", "المتقدم", adv, { "المزيد من الأدوات (" + it + ")" }, "إخفاء الأدوات المتقدمة")
        }
        build()
        return sv
    }
}
