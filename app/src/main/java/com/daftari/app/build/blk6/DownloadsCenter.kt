package com.daftari.app.build.blk6

import com.daftari.app.ui.design.ScopedPalette

import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.daftari.app.CrashGuard
import com.daftari.app.R
import com.daftari.app.build.blk4.B4
import com.daftari.app.data.Packs
import com.daftari.app.data.packs.AndroidPacks
import com.daftari.app.data.packs.DownloadConsent
import com.daftari.app.data.packs.InstallOutcome
import com.daftari.app.data.packs.PackEntry
import com.daftari.app.data.packs.PackKind
import com.daftari.app.data.packs.PackManager
import com.daftari.app.data.packs.PackPlan
import com.daftari.app.data.packs.PackState
import com.daftari.app.data.packs.StorageRoot
import com.daftari.app.data.packs.TransferProgress
import com.daftari.app.data.packs.installOrCancel
import com.daftari.app.library.LibraryBoot
import com.daftari.app.tools.T
import com.daftari.app.ui.design.StateView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * SYS-41 · SYS-42 · SYS-45 · KNOW-88: مركز التنزيلات.
 *
 * الشاشة دي واجهة فوق طبقة جاهزة ومختبرة (`PackManager` · `PackStore` · `PackIndex` ·
 * `PackDownloader` · `PackCatalog`). مفيش هنا أي قرار تخزين ولا أي كتابة ملف: الشاشة بتسأل
 * الفهرس عن حالة كل حزمة، وبتوري للمستخدم اللي الفهرس قاله، وبتنفّذ اللي المستخدم طلبه.
 *
 * الحالات اللي بتتعرض، وكلها جاية من الفهرس مش من تخمين:
 * محمّل · مع التطبيق · فيه تحديث · مش محمّل · صيغة أحدث · ملف تالف · مساحة غير كافية ·
 * التحميل متوقف · مستني واي فاي · الذاكرة مش موجودة. وفوقهم حالة الفهرس نفسه (بيتبني/جاهز/فشل)
 * وحالة الكتالوج (مش موجود).
 */
class DownloadsCenter : Fragment() {

    private lateinit var col: LinearLayout
    private var manager: PackManager? = null
    private var loadError: String? = null
    private var loading = true
    private var entries: List<PackEntry> = emptyList()
    private var roots: List<StorageRoot> = emptyList()

    /** خطط المستخدم اللي لسه ما أكّدش: الحزمة بتوري حجم التنزيل والمساحة قبل ما يبدأ. */
    private val plans = HashMap<String, PackPlan>()
    private val progress = HashMap<String, TransferProgress>()
    private val jobs = HashMap<String, Job>()
    private val bars = HashMap<String, ProgressViews>()

    /** موافقة الجوال لكل حزمة على حدة: الحزمة الكبيرة بتطلب قرار، مش بتاخده لوحدها. */
    private val meteredOk = HashSet<String>()

    private class ProgressViews(val label: TextView, val bar: LinearLayout, val fill: View)

    companion object {
        /**
         * حقن للاختبار: بيبني `PackManager` على كتالوج مصطنع بدل ملف الأصول.
         * الإنتاج بيقرا الكتالوج من الأصول دايمًا (`managerProvider == null`).
         */
        @Volatile
        var managerProvider: ((Context) -> PackManager)? = null
    }

    override fun onCreateView(i: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        val c = requireContext()
        val (sv, c0) = B4.screen(ScopedPalette.b4(c), "مركز التنزيلات", "الحزم والمحتوى · المساحة والفهرس")
        col = c0
        load()
        return sv
    }

    override fun onDestroyView() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        bars.clear()
        super.onDestroyView()
    }

    // ── التحميل: الفهرس والكتالوج على IO، والشاشة بتوري «بيتم فحص الحزم» لحد ما يخلص ─────────
    private fun load() {
        loading = true
        loadError = null
        render()
        val ctx = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    // ١٨ ديسمبر ٢٠٢٦: المدير بقى واحد للتطبيق كله (`Packs.ensure`)، مش واحد
                    // لكل فتحة للشاشة. قبل كده الشاشة كانت بتنشئ مدير جديد وتنادي `start()`
                    // من جديد كل مرة — وده قراءة فهرس وتزويج بالقرش على كل دخول، ومفيش
                    // علاقة بين مدير الإقلاع والشاشة.
                    val injected = managerProvider?.invoke(ctx)
                    val m = if (injected != null) {
                        injected.start()
                        injected
                    } else {
                        Packs.ensure(ctx) ?: throw IllegalStateException(
                            Packs.bootError ?: "packs are not available in this build"
                        )
                    }
                    val roots = runCatching { AndroidPacks.AndroidRoots(ctx).roots() }.getOrDefault(emptyList())
                    m to roots
                }
            }
            loading = false
            result.onSuccess { (m, r) ->
                manager = m
                roots = r
                entries = m.catalog()
            }.onFailure { e ->
                CrashGuard.log(e)
                loadError = e.message ?: e.javaClass.simpleName
                manager = null
            }
            render()
        }
    }

    private fun refresh() {
        val m = manager ?: return
        entries = m.catalog()
        roots = runCatching { AndroidPacks.AndroidRoots(requireContext().applicationContext).roots() }
            .getOrDefault(emptyList())
    }

    // ── الرسم ────────────────────────────────────────────────────────────────────────────
    private fun render() {
        if (!isAdded) return
        val c = requireContext()
        col.removeAllViews()
        bars.clear()

        val catalogMissing = loadError
        if (catalogMissing != null) {
            StateView.show(
                c, col, StateView.Kind.ERROR,
                "كتالوج الحزم مش موجود",
                "الشاشة محتاجة ملف الكتالوج اللي جوه التطبيق (ملف الكتالوج المضمّن) عشان تعرف " +
                    "أسماء الحزم وأحجامها وبصماتها. التفاصيل: " + catalogMissing,
                "حاول تاني" to { load() }
            )
            return
        }
        if (loading) {
            StateView.show(c, col, StateView.Kind.LOADING, "بيتم فحص الحزم", rows = 4)
            return
        }
        val m = manager
        if (m == null) {
            StateView.show(
                c, col, StateView.Kind.ERROR, "تعذّر فتح مركز التنزيلات",
                "الفهرس غير متاح الآن. أعد المحاولة، ولو استمرت المشكلة فأرسل سجل الأعطال من الإعدادات.",
                "حاول تاني" to { load() }
            )
            return
        }
        if (entries.isEmpty()) {
            StateView.show(
                c, col, StateView.Kind.EMPTY, "لسه مفيش حزم",
                "الكتالوج اللي في التطبيق مفيهوش حزم. كل ما يتضاف محتوى جديد هيظهر هنا."
            )
            return
        }

        promptCard(c)
        spaceCard(c)
        updatesCard(c)
        indexCard(c)
        entries.forEach { packCard(c, it) }
        B4.footer(ScopedPalette.b4(c), col, "الحذف بيسيب نسخة التطبيق شغالة لو موجودة. مفيش حزمة بتتمسح لوحدها عشان تفرج مساحة.")
    }

    /**
     * بطاقة أول ما الشاشة تفتح: إيه اللي ينفع يتنزّل دلوقتي، وبكام، وزرار واحد يبدأ.
     *
     * الشاشة دي هي بوابة "المحتوى يتنزّل مش يتشحن": الحزم اللي متنزّلة بتشتغل من نسخة
     * التطبيق (BUNDLED)، وكل اللي بينفع يتنزّل بيتحسب هنا — الحجم من الكتالوج، مش من تخمين.
     * لو مفيش حزمة منشورة للتنزيل، البطاقة بتقولها صريحة بدل ما تسيب المستخدم يدور.
     */
    private fun promptCard(c: Context) {
        val downloadable = entries.filter {
            it.state == PackState.MISSING || it.state == PackState.UPDATE_AVAILABLE ||
                it.state == PackState.PAUSED || it.state == PackState.WAITING_FOR_WIFI ||
                it.state == PackState.CORRUPT
        }
        val bundled = entries.count { it.state == PackState.BUNDLED }
        if (downloadable.isEmpty() && bundled == 0) return
        val card = B4.card(ScopedPalette.b4(c), col, goldBorder = downloadable.isNotEmpty())
        B4.cardHead(
            ScopedPalette.b4(c), card, "محتوى التطبيق",
            if (downloadable.isEmpty()) "شغال من نسخة التطبيق" else "نزّله مرة واحدة، وبعد كده بلا إنترنت", "⇩"
        )
        if (downloadable.isNotEmpty()) {
            val bytes = downloadable.sumOf { it.downloadBytes }
            B4.row(
                ScopedPalette.b4(c), card, "حجم التنزيل",
                "الحزم اللي مش عندك · " + B6.num(c, downloadable.size),
                B4.text(ScopedPalette.b4(c), B6.bytes(c, bytes), 13f, B4.ink(ScopedPalette.b4(c)), bold = true)
            )
            card.addView(B4.button(ScopedPalette.b4(c), "ابدأ التنزيل") { updateAll(downloadable, "تنزيل") })
        } else {
            card.addView(
                B4.text(
                    ScopedPalette.b4(c),
                    "المحتوى اللي تحت شغال جوّه التطبيق. مفيش حزمة منشورة للتنزيل في النسخة دي، " +
                        "فلما تتنشر هتظهر هنا بحجمها وزرار تنزيلها.",
                    11.5f, B4.muted(ScopedPalette.b4(c))
                )
            )
        }
    }

    private fun spaceCard(c: Context) {
        val card = B4.card(ScopedPalette.b4(c), col)
        B4.cardHead(ScopedPalette.b4(c), card, "المساحة", "اللي متاح فعليًا على كل ذاكرة", "▤")
        val used = entries.filter { it.installedVersion != null }.sumOf { it.installedBytes }
        B4.row(ScopedPalette.b4(c), card, "الحزم المحمّلة", "", B4.text(ScopedPalette.b4(c), B6.bytes(c, used), 13f, B4.ink(ScopedPalette.b4(c)), bold = true))
        if (roots.isEmpty()) {
            B4.row(ScopedPalette.b4(c), card, "الذاكرة", "", B4.text(ScopedPalette.b4(c), "مقروءة من الجهاز مباشرة", 11.5f, B4.muted(ScopedPalette.b4(c))))
        }
        roots.forEach { r ->
            val name = when (r.kind) {
                com.daftari.app.data.packs.RootKind.INTERNAL -> "ذاكرة التطبيق الداخلية"
                com.daftari.app.data.packs.RootKind.EXTERNAL -> "ذاكرة خارجية " + r.id.removePrefix("external-")
                else -> r.id
            }
            B4.hr(ScopedPalette.b4(c), card, 4, 4)
            B4.row(
                ScopedPalette.b4(c), card, name, "محجوز للنظام " + B6.bytes(c, r.reserveBytes),
                B4.text(ScopedPalette.b4(c), B6.bytes(c, r.usableBytes) + " متاح", 13f,
                    if (r.usableBytes > 0) B4.ok(ScopedPalette.b4(c)) else B4.bad(ScopedPalette.b4(c)), bold = true)
            )
        }
        val removable = runCatching { manager?.removableBytes() ?: emptyList() }.getOrDefault(emptyList())
        if (removable.isNotEmpty()) {
            val total = removable.sumOf { it.second }
            B4.hr(ScopedPalette.b4(c), card, 6, 6)
            B4.row(ScopedPalette.b4(c), card, "تقدر تفرج", "من حزم مفيش حاجة بتعتمد عليها",
                B4.text(ScopedPalette.b4(c), B6.bytes(c, total), 13f, ScopedPalette.NAVY, bold = true))
        }
    }

    private fun updatesCard(c: Context) {
        val updates = entries.filter { it.state == PackState.UPDATE_AVAILABLE }
        if (updates.isEmpty()) return
        val card = B4.card(ScopedPalette.b4(c), col, goldBorder = true)
        B4.cardHead(ScopedPalette.b4(c), card, "تحديث المحتوى", "فيه " + B6.num(c, updates.size) + " حزمة أحدث من اللي عندك", "↑")
        val bytes = updates.sumOf { it.downloadBytes }
        B4.row(ScopedPalette.b4(c), card, "حجم التحديث", "النسخة القديمة بتفضل شغالة لحد ما يخلص", B4.text(ScopedPalette.b4(c), B6.bytes(c, bytes), 13f, B4.ink(ScopedPalette.b4(c)), bold = true))
        val all = B4.button(ScopedPalette.b4(c), "تحديث الكل (" + B6.bytes(c, bytes) + ")") { updateAll(updates) }
        card.addView(all)
    }

    private fun indexCard(c: Context) {
        val card = B4.card(ScopedPalette.b4(c), col)
        B4.cardHead(ScopedPalette.b4(c), card, "فهرس المكتبة", "البحث في الكتب بيشتغل بعد ما الفهرس يخلص", "▦")
        when (val st = LibraryBoot.state) {
            is LibraryBoot.State.Ready -> {
                B4.row(ScopedPalette.b4(c), card, "جاهز", B6.join(
                    B6.num(c, st.books) + " كتاب",
                    B6.num(c, st.records) + " سجل"
                ), B4.text(ScopedPalette.b4(c), "تمام", 13f, B4.ok(ScopedPalette.b4(c)), bold = true))
            }
            is LibraryBoot.State.Building -> {
                B4.row(ScopedPalette.b4(c), card, "بيتبني", "الفهرس بيقرا الكتب دلوقتي. القراءة شغالة، والبحث بيستنى.",
                    B4.text(ScopedPalette.b4(c), B6.num(c, st.records) + " سجل", 13f, ScopedPalette.NAVY, bold = true))
                card.addView(B4.bar(ScopedPalette.b4(c), 0.4f))
            }
            is LibraryBoot.State.Failed -> {
                B4.row(ScopedPalette.b4(c), card, "مش جاهز", st.message, B4.text(ScopedPalette.b4(c), "متوقف", 13f, B4.bad(ScopedPalette.b4(c)), bold = true))
                card.addView(B4.button(ScopedPalette.b4(c), "حاول تاني") { startIndex(c) })
            }
            LibraryBoot.State.NotStarted -> {
                B4.row(ScopedPalette.b4(c), card, "لسه ما اتبناش", "الفهرس بيتبني مرة واحدة من ملفات الكتب.",
                    B4.text(ScopedPalette.b4(c), "متوقف", 13f, B4.muted(ScopedPalette.b4(c)), bold = true))
                card.addView(B4.button(ScopedPalette.b4(c), "ابنِ الفهرس") { startIndex(c) })
            }
        }
    }

    private fun startIndex(c: Context) {
        LibraryBoot.start(c) { view?.post { if (isAdded) render() } }
        view?.postDelayed({ if (isAdded) render() }, 600)
    }

    private fun packCard(c: Context, e: PackEntry) {
        val card = B4.card(ScopedPalette.b4(c), col, goldBorder = e.state == PackState.UPDATE_AVAILABLE)
        val titleRow = B4.hrow(c)
        val texts = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(B4.text(ScopedPalette.b4(c), e.title, 16f, B4.ink(ScopedPalette.b4(c)), bold = true))
        texts.addView(B4.text(ScopedPalette.b4(c), B6.join(DownloadsModel.kindLabel(e.kind), "نسخة " + B6.num(c, e.catalogVersion)), 11.5f, B4.muted(ScopedPalette.b4(c))))
        titleRow.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        titleRow.addView(statePill(c, e.state))
        card.addView(titleRow)

        val note = DownloadsModel.stateNote(
            e.state,
            indexBuilding = LibraryBoot.state is LibraryBoot.State.Building || LibraryBoot.state is LibraryBoot.State.NotStarted,
            libraryPack = e.kind == PackKind.LIBRARY
        )
        if (note.isNotBlank()) {
            card.addView(B4.text(ScopedPalette.b4(c), note, 11.5f, B4.muted(ScopedPalette.b4(c))).apply { setPadding(0, B4.dp(c, 6), 0, 0) })
        }

        B4.hr(ScopedPalette.b4(c), card, 6, 4)
        // الحجم بيتعرض بس لما يكون فيه تنزيل حقيقي. الحزمة اللي شغالة من نسخة التطبيق أو اللي
        // ملفاتها لسه ما اتنشرتش مالهااش حجم تنزيل، ورقم صفر هنا كان هيبقى معلومة غلط.
        val downloadable = e.state != PackState.BUNDLED && e.state != PackState.NOT_PUBLISHED
        val size = if (e.installedVersion != null) e.installedBytes else e.downloadBytes
        val sizeLabel = if (e.installedVersion != null) "المساحة على الجهاز" else "حجم التنزيل"
        if (downloadable || e.installedVersion != null) {
            B4.row(ScopedPalette.b4(c), card, sizeLabel, "", B4.text(ScopedPalette.b4(c), B6.bytes(c, size), 13f, B4.ink(ScopedPalette.b4(c)), bold = true))
        }
        if (e.installedVersion != null && e.rootId != null) {
            B4.row(ScopedPalette.b4(c), card, "مكان التخزين", "", B4.text(ScopedPalette.b4(c), e.rootId, 12f, B4.muted(ScopedPalette.b4(c))))
        }
        e.licence?.name?.takeIf { it.isNotBlank() }?.let { licence ->
            B4.row(ScopedPalette.b4(c), card, "الترخيص", "", B4.text(ScopedPalette.b4(c), licence, 11.5f, B4.muted(ScopedPalette.b4(c))))
        }
        e.lastError?.takeIf { it.isNotBlank() && e.state != PackState.INSTALLED }?.let { err ->
            card.addView(B4.text(ScopedPalette.b4(c), "آخر رسالة: " + err, 11f, B4.bad(ScopedPalette.b4(c))).apply { setPadding(0, B4.dp(c, 4), 0, 0) })
        }

        // تقدّم التحميل الجاري
        progress[e.packId]?.let { p -> card.addView(progressBlock(c, e.packId, p)) }

        // خطة التنزيل: الحجم والمساحة بعد التنزيل، قبل أي بايت
        plans[e.packId]?.let { plan -> planBlock(c, card, e, plan) }

        val action = DownloadsModel.actionFor(e.state)
        val label = DownloadsModel.actionLabel(action)
        if (jobs.containsKey(e.packId)) {
            card.addView(B4.button(ScopedPalette.b4(c), "إيقاف مؤقت", filled = false) { jobs[e.packId]?.cancel() })
        } else if (label != null && !plans.containsKey(e.packId)) {
            card.addView(
                B4.button(ScopedPalette.b4(c), label, filled = action != PackAction.REMOVE) {
                    onAction(c, e, action)
                }
            )
        }
        if (e.state == PackState.INSTALLED && e.kind == PackKind.LIBRARY) {
            card.addView(B4.button(ScopedPalette.b4(c), "ابنِ الفهرس", filled = false) { startIndex(c) })
        }
    }

    private fun statePill(c: Context, s: PackState): TextView {
        val color = when (s) {
            PackState.INSTALLED, PackState.BUNDLED -> B4.ok(ScopedPalette.b4(c))
            PackState.UPDATE_AVAILABLE -> ScopedPalette.EMERALD
            PackState.MISSING, PackState.PAUSED, PackState.WAITING_FOR_WIFI -> B4.blue(ScopedPalette.b4(c))
            PackState.NOT_PUBLISHED -> B4.muted(ScopedPalette.b4(c))
            else -> B4.bad(ScopedPalette.b4(c))
        }
        return B4.text(ScopedPalette.b4(c), DownloadsModel.stateLabel(s), 11f, B4.fgOn(ScopedPalette.b4(c), B4.navy(ScopedPalette.b4(c)), B4.cream(ScopedPalette.b4(c))), bold = true).apply {
            gravity = Gravity.CENTER
            background = B4.rounded(c, color, 12)
            setPadding(B4.dp(c, 10), B4.dp(c, 5), B4.dp(c, 10), B4.dp(c, 5))
        }
    }

    private fun progressBlock(c: Context, packId: String, p: TransferProgress): View {
        val wrap = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, B4.dp(c, 8), 0, B4.dp(c, 4))
        }
        val label = B4.text(
            ScopedPalette.b4(c),
            B6.join(
                B6.bytes(c, p.bytesDone) + " من " + B6.bytes(c, p.totalBytes),
                B6.pct(c, p.percent),
                B6.speed(c, p.bytesPerSecond),
                "فاضل " + B6.eta(c, p.etaSeconds)
            ),
            12f, B4.ink(ScopedPalette.b4(c)), bold = true
        )
        wrap.addView(label)
        val bar = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-1, B4.dp(c, 8)).apply { topMargin = B4.dp(c, 6) }
            background = B4.rounded(c, B4.line(ScopedPalette.b4(c)), 8)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val fill = View(c).apply { background = B4.rounded(c, B4.goldFill(c), 8) }
        bar.addView(fill, LinearLayout.LayoutParams(0, B4.dp(c, 8), p.percent.coerceAtLeast(1) / 100f))
        wrap.addView(bar)
        bars[packId] = ProgressViews(label, bar, fill)
        return wrap
    }

    private fun updateProgress(packId: String, p: TransferProgress) {
        progress[packId] = p
        val views = bars[packId] ?: return
        views.label.text = B6.join(
            B6.bytes(requireContext(), p.bytesDone) + " من " + B6.bytes(requireContext(), p.totalBytes),
            B6.pct(requireContext(), p.percent),
            B6.speed(requireContext(), p.bytesPerSecond),
            "فاضل " + B6.eta(requireContext(), p.etaSeconds)
        )
        views.fill.layoutParams = LinearLayout.LayoutParams(0, views.fill.height.coerceAtLeast(1), p.percent.coerceAtLeast(1) / 100f)
        views.fill.requestLayout()
    }

    private fun planBlock(c: Context, card: LinearLayout, e: PackEntry, plan: PackPlan) {
        val box = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(B4.dp(c, 12), B4.dp(c, 10), B4.dp(c, 12), B4.dp(c, 10))
            background = B4.rounded(c, B4.soft(ScopedPalette.b4(c)), 14)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = B4.dp(c, 8) }
        }
        box.addView(B4.text(ScopedPalette.b4(c), "قبل ما تبدأ", 13f, B4.ink(ScopedPalette.b4(c)), bold = true))
        fun line(k: String, v: String, color: Int = B4.ink(ScopedPalette.b4(c))) {
            val r = B4.hrow(c).apply { setPadding(0, B4.dp(c, 4), 0, 0) }
            r.addView(B4.text(ScopedPalette.b4(c), k, 12f, B4.muted(ScopedPalette.b4(c))), LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(B4.text(ScopedPalette.b4(c), v, 12.5f, color, bold = true))
            box.addView(r)
        }
        line("التنزيل", B6.bytes(c, plan.downloadBytes))
        line("المساحة بعد التنزيل", B6.bytes(c, plan.installBytes))
        line("هيفضل متاح", B6.bytes(c, plan.freeAfterBytes))
        if (plan.steps.size > 1) {
            line("بيتنزّل معاها", B6.num(c, plan.steps.size - 1) + " حزمة تانية بالاعتماد")
        }
        if (plan.requiresUnmetered) {
            line("الشبكة", "واي فاي مطلوب", ScopedPalette.EMERALD)
        }
        plan.blockedReason?.let { reason ->
            line("مانع التنزيل", reason, B4.bad(ScopedPalette.b4(c)))
        }
        val row = B4.hrow(c).apply { setPadding(0, B4.dp(c, 8), 0, 0) }
        if (plan.canStart) {
            row.addView(B4.button(ScopedPalette.b4(c), "ابدأ التنزيل") { begin(e, plan, meteredOk.contains(e.packId)) }, LinearLayout.LayoutParams(0, -2, 1f))
        } else if (plan.requiresUnmetered && plan.blockedReason == null) {
            row.addView(B4.button(ScopedPalette.b4(c), "ابدأ على بيانات الجوال") {
                meteredOk.add(e.packId)
                begin(e, plan, true)
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        row.addView(B4.button(ScopedPalette.b4(c), "إلغاء", filled = false) { plans.remove(e.packId); render() }
            .apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = B4.dp(c, 8) } })
        box.addView(row)
        card.addView(box)
    }

    // ── الأفعال ──────────────────────────────────────────────────────────────────────────
    private fun onAction(c: Context, e: PackEntry, action: PackAction) {
        when (action) {
            PackAction.DOWNLOAD, PackAction.UPDATE, PackAction.RETRY, PackAction.RESUME -> {
                val m = manager ?: return
                val plan = runCatching { m.plan(e.packId, meteredOk.contains(e.packId)) }.getOrNull()
                if (plan == null) {
                    T.toast(c, "الحزمة مش في الكتالوج")
                    return
                }
                if (plan.needsNothing) {
                    T.toast(c, "الحزمة موجودة بالفعل")
                    refresh()
                    render()
                    return
                }
                plans[e.packId] = plan
                render()
            }
            PackAction.FREE_SPACE -> {
                val removable = runCatching { manager?.removableBytes() ?: emptyList() }.getOrDefault(emptyList())
                if (removable.isEmpty()) {
                    T.toast(c, "مفيش حزمة تقدر تتمسح من غير ما تعطّل حاجة. افرج مساحة من بره التطبيق.")
                } else {
                    val top = removable.first()
                    val name = entries.firstOrNull { it.packId == top.first }?.title ?: top.first
                    confirm("حذف «" + name + "» يفرج " + B6.bytes(c, top.second) + ". مفيش حاجة بتعتمد عليها. نكمّل؟") {
                        manager?.remove(top.first)
                        refresh()
                        render()
                    }
                }
            }
            PackAction.REMOVE -> {
                val name = e.title
                confirm("حذف «" + name + "»؟ النسخة اللي في التطبيق (لو موجودة) هتشتغل مكانها.") {
                    val ok = runCatching { manager?.remove(e.packId) == true }.getOrDefault(false)
                    T.toast(c, if (ok) "اتمسحت" else "مقدرتش تمسحها")
                    refresh()
                    render()
                }
            }
            PackAction.WAIT_WIFI -> {
                meteredOk.add(e.packId)
                onAction(c, e, PackAction.DOWNLOAD)
            }
            PackAction.NONE -> {
                if (e.state == PackState.VOLUME_MISSING) T.toast(c, "ركّب الذاكرة اللي كانت عليها وجرّب تاني")
            }
        }
    }

    private fun begin(e: PackEntry, plan: PackPlan, allowMetered: Boolean) {
        val m = manager ?: return
        val c = requireContext()
        plans.remove(e.packId)
        progress[e.packId] = TransferProgress(e.packId, 0L, plan.downloadBytes.coerceAtLeast(1L), 0L, 0L, 0L)
        render()
        val job = viewLifecycleOwner.lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                m.installOrCancel(plan, DownloadConsent(allowMetered)) { id, p ->
                    // التحديث بيتنقل للواجهة على المين ثريد، وما بيلمسش الشجرة لو الشاشة اتقفلت.
                    view?.post { if (isAdded) updateProgress(id, p) }
                }
            }
            jobs.remove(e.packId)
            progress.remove(e.packId)
            if (!isAdded) return@launch
            refresh()
            render()
            val msg = when (outcome) {
                is InstallOutcome.Done -> "خلص التنزيل والتحقق"
                is InstallOutcome.AlreadyPresent -> "الحزمة موجودة بالفعل"
                is InstallOutcome.OutOfSpace -> "مساحة غير كافية: محتاج " + B6.bytes(c, outcome.neededBytes)
                is InstallOutcome.Paused -> "التحميل وقف: " + outcome.message
                is InstallOutcome.Failed -> if (outcome.retryable) "فشل التحميل، جرّب تاني" else outcome.message
                null -> "التحميل اتوقف"
            }
            T.toast(c, msg)
        }
        jobs[e.packId] = job
        render()
    }

    private fun updateAll(updates: List<PackEntry>, verb: String = "تحديث") {
        val m = manager ?: return
        val c = requireContext()
        val plansToRun = updates.mapNotNull { e ->
            runCatching { m.plan(e.packId, meteredOk.contains(e.packId)) }.getOrNull()
                ?.takeIf { it.canStart }
                ?.let { e to it }
        }
        if (plansToRun.isEmpty()) {
            T.toast(c, "مفيش حزمة تبدأ دلوقتي")
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            for ((e, plan) in plansToRun) {
                progress[e.packId] = TransferProgress(e.packId, 0L, plan.downloadBytes.coerceAtLeast(1L), 0L, 0L, 0L)
                render()
                withContext(Dispatchers.IO) {
                    m.installOrCancel(plan, DownloadConsent(meteredOk.contains(e.packId))) { id, p ->
                        view?.post { if (isAdded) updateProgress(id, p) }
                    }
                }
                progress.remove(e.packId)
            }
            if (!isAdded) return@launch
            refresh()
            render()
            T.toast(c, "خلص $verb " + B6.num(c, plansToRun.size) + " حزمة")
        }
    }


    private fun confirm(msg: String, ok: () -> Unit) {
        try {
            com.daftari.app.ui.design.Dlg.build(requireContext()).setMessage(msg)
                .setPositiveButton("نعم") { _, _ -> ok() }
                .setNegativeButton("لا", null).show()
        } catch (e: Throwable) { CrashGuard.log(e) }
    }

    private fun stateOf(packId: String): PackState? = entries.firstOrNull { it.packId == packId }?.state
}
