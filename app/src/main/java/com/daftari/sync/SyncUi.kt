package com.daftari.sync

/**
 * The states surface for the «الحساب والمزامنة» screen.
 *
 * Pure and tested, so the screen file only has to bind these strings to views. Every state the
 * machine can reach has a sentence the user can read and, where it helps, one button that does
 * something. A state with no useful action gets no button: a dead button is a broken promise.
 */
enum class SyncTone { OK, WARN, IDLE }

data class SyncUiModel(
    val headline: String,
    val detail: String,
    val actionLabel: String?,
    val action: SyncAction,
    val tone: SyncTone,
    val showSyncNow: Boolean,
    val showSignOut: Boolean
)

enum class SyncAction { NONE, SIGN_IN, SYNC_NOW, OPEN_SETTINGS }

data class SyncStatus(
    val signedIn: Boolean,
    val email: String?,
    val lastSyncAt: Long,
    val pendingChanges: Int,
    val trashCount: Int,
    val busy: Boolean,
    val configured: Boolean,
    val reason: AuthReason? = null,
    val message: String? = null
)

object SyncUi {

    /**
     * [digits] is the app's single number formatter, `U.digits(it, prefs.arabicDigits)`. The core
     * cannot import it (it has no Android and no app dependency), so the screen passes it in. That
     * is what makes every number on this screen follow the setting instead of being a fixed string.
     */
    fun of(status: SyncStatus, digits: (String) -> String = { it }): SyncUiModel {
        if (!status.configured) return SyncUiModel(
            headline = "المزامنة لسه ما اتظبطتش",
            detail = "النسخة دي مش مربوطة بحساب جوجل، فالمزامنة مش هتشتغل. كل حاجة على الجهاز شغالة ومحفوظة.",
            actionLabel = "النسخ الاحتياطي",
            action = SyncAction.OPEN_SETTINGS,
            tone = SyncTone.IDLE,
            showSyncNow = false,
            showSignOut = false
        )
        if (status.busy) return SyncUiModel(
            headline = "بيزامن دلوقتي…",
            detail = if (status.pendingChanges > 0) "فيه " + digits(status.pendingChanges.toString()) + " تعديل بيروح." else "بيدوّر على تعديلات جديدة.",
            actionLabel = null,
            action = SyncAction.NONE,
            tone = SyncTone.IDLE,
            showSyncNow = false,
            showSignOut = true
        )
        if (!status.signedIn) {
            val denied = status.reason == AuthReason.USER_DENIED
            return SyncUiModel(
                headline = if (denied) "ما اتسجلش دخول" else "مش متصل بجوجل",
                detail = status.message
                    ?: "سجّل دخول بحساب جوجل عشان دفترك يترجع لوحده على أي جهاز. كل حاجة على الجهاز بتفضل زي ما هي.",
                actionLabel = if (denied) "تسجيل الدخول تاني" else "تسجيل الدخول بجوجل",
                action = SyncAction.SIGN_IN,
                tone = SyncTone.IDLE,
                showSyncNow = false,
                showSignOut = false
            )
        }
        if (status.reason == AuthReason.OFFLINE) return SyncUiModel(
            headline = "متصل، بس مفيش نت",
            detail = "الشغل اللي عملته متحفظ على الجهاز، وهيروح أول ما الشبكة ترجع.",
            actionLabel = "جرّب تاني",
            action = SyncAction.SYNC_NOW,
            tone = SyncTone.WARN,
            showSyncNow = true,
            showSignOut = true
        )
        if (status.reason == AuthReason.EXPIRED || status.reason == AuthReason.FAILED) return SyncUiModel(
            headline = "الصلاحية خلصت",
            detail = status.message ?: "سجّل الدخول تاني بضغطة واحدة، وكل حاجة على الجهاز محفوظة.",
            actionLabel = "تسجيل الدخول تاني",
            action = SyncAction.SIGN_IN,
            tone = SyncTone.WARN,
            showSyncNow = false,
            showSignOut = true
        )
        val last = lastSyncText(status.lastSyncAt, digits = digits)
        val pending = if (status.pendingChanges > 0) " · " + digits(status.pendingChanges.toString()) + " تعديل مستني" else ""
        return SyncUiModel(
            headline = "متصل بـ" + (status.email ?: "حساب جوجل"),
            detail = last + pending,
            actionLabel = "زامن الآن",
            action = SyncAction.SYNC_NOW,
            tone = SyncTone.OK,
            showSyncNow = true,
            showSignOut = true
        )
    }

    /** "آخر مزامنة: الآن" / "من 5 دقيقة" / "لسه ما اتزامنتش". Numbers go through [digits]. */
    fun lastSyncText(atMs: Long, nowMs: Long = System.currentTimeMillis(), digits: (String) -> String = { it }): String {
        if (atMs <= 0L) return "لسه ما اتزامنتش"
        val minutes = (nowMs - atMs) / 60_000L
        return when {
            minutes < 1 -> "آخر مزامنة: الآن"
            minutes < 60 -> "آخر مزامنة: من " + digits(com.daftari.app.ArCount.count(minutes, "دقيقة", "دقيقتين", "دقائق", "دقيقة"))
            minutes < 60 * 24 -> "آخر مزامنة: من " + digits(com.daftari.app.ArCount.count(minutes / 60, "ساعة", "ساعتين", "ساعات", "ساعة"))
            else -> "آخر مزامنة: من " + digits(com.daftari.app.ArCount.count(minutes / (60 * 24), "يوم", "يومين", "أيام", "يومًا"))
        }
    }

    /**
     * The import report, in one place, with every number through [digits]. The screen keeps its own
     * longer wording; this is the short line other surfaces can use.
     */
    fun importSummary(result: ImportResult, digits: (String) -> String = { it }): String = when (result) {
        is ImportResult.Refused -> result.message
        is ImportResult.Merged -> "جديد: " + digits(result.added.toString()) +
            " · اتحدّث: " + digits(result.updated.toString()) +
            " · زي ما هو: " + digits(result.unchanged.toString()) +
            " · اتمسح: " + digits(result.deleted.toString())
    }

    /** The trash header. The number comes from the same constant the purge uses. */
    fun trashLine(): String = Trash.line()

    /** One line the table collapses to, for the summary under the account card. */
    fun summaryLine(): String =
        "بيتزامن: الورد واليوميات والمهام والعلامات · محلي: الشكل والأذان والموقع"
}
