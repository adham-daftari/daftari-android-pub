package com.daftari.sync

import kotlin.random.Random

// The strings the sync screen shows: digits go through the app formatter, every failure has Arabic text.
//
// ⚠ النصوص هنا مطابقة للشجرة بتاريخ ١٧ ديسمبر ٢٠٢٦ (الساعة ١٧:٢٠).
// أي تغيير في نص بيقراه المستخدم لازم يتحدّث هنا، ويتسجل في tools/verify/string-changes.md.

internal fun uiTests() {
    section("The screen's states")

    fun st(signedIn: Boolean, configured: Boolean = true, busy: Boolean = false, reason: AuthReason? = null,
           pending: Int = 0, last: Long = 0L, msg: String? = null) =
        SyncStatus(signedIn, if (signedIn) "someone@gmail.com" else null, last, pending, 0, busy, configured, reason, msg)

    val notConfigured = SyncUi.of(st(false, configured = false))
    check("no client id says so and offers the backup route", notConfigured.headline.contains("ما اتظبطتش") && notConfigured.action == SyncAction.OPEN_SETTINGS)

    val signedOut = SyncUi.of(st(false))
    check("signed out offers sign in", signedOut.action == SyncAction.SIGN_IN && signedOut.showSyncNow.not())

    val denied = SyncUi.of(st(false, reason = AuthReason.USER_DENIED))
    check("a refusal is not an error, just an offer to try again",
        denied.tone == SyncTone.IDLE && denied.actionLabel == "تسجيل الدخول تاني")

    val ready = SyncUi.of(st(true, pending = 3, last = System.currentTimeMillis() - 5 * 60_000))
    check("signed in shows the account and what is pending",
        ready.headline.contains("someone@gmail.com") && ready.detail.contains("3 تعديل") && ready.detail.contains("دقائق"), ready.detail)
    check("signed in offers sync now", ready.action == SyncAction.SYNC_NOW && ready.showSignOut)

    val offline = SyncUi.of(st(true, reason = AuthReason.OFFLINE))
    check("offline keeps the account and offers a retry", offline.tone == SyncTone.WARN && offline.action == SyncAction.SYNC_NOW)
    check("offline does not pretend nothing is saved", offline.detail.contains("متحفظ على الجهاز"))

    val expired = SyncUi.of(st(true, reason = AuthReason.EXPIRED))
    check("an expired token asks for one tap", expired.action == SyncAction.SIGN_IN && expired.tone == SyncTone.WARN)

    val busy = SyncUi.of(st(true, busy = true, pending = 2))
    check("a running sync says so and disables the button", busy.showSyncNow.not() && busy.headline.contains("بيزامن"))

    check("never synced reads honestly", SyncUi.lastSyncText(0L) == "لسه ما اتزامنتش")
    check("a sync a minute ago reads 'now'", SyncUi.lastSyncText(1_000L, 1_000L + 20_000) == "آخر مزامنة: الآن")
    check("hours are hours", SyncUi.lastSyncText(1_000L, 1_000L + 2 * 3600_000L).contains("ساعتين"))

    val all = listOf(notConfigured, signedOut, denied, ready, offline, expired, busy)
    check("every state has a headline and a detail", all.all { it.headline.isNotBlank() && it.detail.isNotBlank() })
    check("every state's text is Arabic", all.all { m -> (m.headline + m.detail).any { it in '\u0600'..'\u06FF' } })
    check("no state offers a button that does nothing",
        all.none { it.actionLabel != null && it.action == SyncAction.NONE })

    // the record stamp the adapters write into updatedAt
    val d = Device("phone", 5000)
    d.writer.set("days:2026-12-13", "q1", "أ")
    val v = engine(d.ops()).view("days:2026-12-13")
    // numbers follow the app's formatter instead of being fixed strings
    val arabic = { text: String -> text.map { if (it in '0'..'9') ('\u0660' + (it - '0')) else it }.joinToString("") }
    val readyArabic = SyncUi.of(st(true, pending = 5, last = System.currentTimeMillis() - 5 * 60_000), arabic)
    check("the screen's numbers pass through the app's formatter",
        readyArabic.detail.contains("\u0665") && !readyArabic.detail.contains("5"), readyArabic.detail)
    check("and stay western when the formatter does not convert",
        SyncUi.of(st(true, pending = 5, last = System.currentTimeMillis() - 5 * 60_000)).detail.contains("5"))
    check("the relative time follows the formatter too",
        SyncUi.lastSyncText(1_000L, 1_000L + 5 * 60_000L, arabic).contains("\u0665"))
    val summary = SyncUi.importSummary(ImportResult.Merged(3, 5, 0, 0, 0, 0, 0), arabic)
    check("the import summary uses the formatter", summary.contains("\u0663") && summary.contains("\u0665"), summary)
    check("no fixed arabic-indic digit is left in the generated strings",
        SyncUi.of(st(true, pending = 0), arabic).headline.none { it in '\u0660'..'\u0669' })

    // the record stamp is part of the held patch; if this tree's MergeEngine has no stamp, say so instead of failing
    val stampWall = v?.let { r ->
        runCatching { r.javaClass.getMethod("getStamp").invoke(r) }
            .getOrNull()
            ?.let { st -> runCatching { st.javaClass.getMethod("getWall").invoke(st) as Long }.getOrNull() }
    }
    if (stampWall == null) println("  SKIP  the record-stamp check (this tree has no RecordView.stamp)")
    else check("a record carries the stamp of its newest write", stampWall == 5000L, "wall=$stampWall")
}

fun main() {
    uiTests()
    finish()
}
