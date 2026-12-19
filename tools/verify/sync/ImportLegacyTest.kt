package com.daftari.sync

import kotlin.random.Random

// Import a backup file (merge, never replace), upgrade a v1 file, map records to local storage,
// the encrypted payload, and the sign-in state machine.

internal fun authTests() {
    section("Google sign-in")

    val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
    val expected = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
    check("PKCE matches the RFC 7636 test vector", GoogleAuth.codeChallenge(verifier) == expected, GoogleAuth.codeChallenge(verifier))

    val v = GoogleAuth.newCodeVerifier()
    check("a fresh verifier is inside the allowed length", v.length in 43..128, "len=" + v.length)
    check("a fresh verifier uses only unreserved characters", v.all { it.isLetterOrDigit() || it in "-._~" })
    check("two verifiers differ", GoogleAuth.newCodeVerifier() != v)

    val url = GoogleAuth.authorizationUrl("CID.apps.googleusercontent.com", GoogleAuth.codeChallenge(v), "st4te")
    check("auth url asks for a code", url.contains("response_type=code"))
    check("auth url carries PKCE S256", url.contains("code_challenge_method=S256") && url.contains("code_challenge="))
    check("auth url asks for offline access", url.contains("access_type=offline"))
    check("auth url forces consent so a refresh token comes back", url.contains("prompt=consent"))
    check("auth url asks for the app-data scope", url.contains("drive.appdata"))
    check("auth url does not ask for the whole Drive", !url.contains("auth/drive%20") && !url.contains("auth%2Fdrive+"))
    check("auth url carries the state", url.contains("state=st4te"))
    check("auth url uses the app's redirect scheme", url.contains("redirect_uri=com.daftari.app%3A%2Foauth2redirect"))

    val body = GoogleAuth.codeExchangeBody("CODE", v, "CID")
    check("code exchange sends the verifier", body.contains("code_verifier=" + v))
    check("code exchange sends no client secret", !body.contains("client_secret"))

    val jwtPayload = java.util.Base64.getUrlEncoder().withoutPadding()
        .encodeToString("{\"email\":\"someone@gmail.com\",\"sub\":\"1\"}".toByteArray())
    val okJson = "{\"access_token\":\"ya29.abc\",\"refresh_token\":\"1//refresh\",\"expires_in\":3599," +
        "\"scope\":\"openid email https://www.googleapis.com/auth/drive.appdata\",\"token_type\":\"Bearer\"," +
        "\"id_token\":\"h." + jwtPayload + ".sig\"}"
    val ok = GoogleAuth.parseTokenResponse(okJson)
    check("token response parses", ok.ok && ok.refreshToken == "1//refresh" && ok.expiresInSeconds == 3599L)
    check("the account email is read from the id token", GoogleAuth.emailFromIdToken(ok.idToken) == "someone@gmail.com")

    val denied = GoogleAuth.parseTokenResponse("{\"error\":\"access_denied\",\"error_description\":\"The user denied\"}")
    check("a refusal parses as an error", denied.error == "access_denied" && !denied.ok)

    val start = AuthMachine.reduce(AuthState.SignedOut, AuthMachine.Event.StartSignIn)
    check("signing in opens the browser", start.effect == AuthEffect.OPEN_BROWSER && start.state is AuthState.SigningIn)

    val deniedState = AuthMachine.reduce(start.state, AuthMachine.Event.CodeReceived(null, "st4te", "access_denied"))
    check("a refusal is not an error screen",
        (deniedState.state as? AuthState.Attention)?.reason == AuthReason.USER_DENIED)
    check("a refusal keeps the tokens", deniedState.effect == AuthEffect.NONE)

    val exchange = AuthMachine.reduce(start.state, AuthMachine.Event.CodeReceived("CODE", "st4te", null))
    check("a code leads to the exchange", exchange.effect == AuthEffect.EXCHANGE_CODE)

    val signed = AuthMachine.reduce(start.state, AuthMachine.Event.TokensReceived(ok, 1_000_000L))
    check("tokens lead to signed in with the email",
        (signed.state as? AuthState.SignedIn)?.email == "someone@gmail.com")
    check("access token expiry is tracked",
        (signed.state as? AuthState.SignedIn)?.accessExpiresAtMs == 1_000_000L + 3_599_000L)

    val expired = AuthMachine.reduce(AuthState.SignedIn("someone@gmail.com", 0L), AuthMachine.Event.AccessTokenExpired(5L))
    check("an expired access token just refreshes", expired.effect == AuthEffect.REFRESH_TOKEN && expired.state is AuthState.SignedIn)

    val offlineWhileSignedIn = AuthMachine.reduce(AuthState.SignedIn("someone@gmail.com", 9L), AuthMachine.Event.NetworkFailed(9L))
    check("no network does not sign the user out", offlineWhileSignedIn.state is AuthState.SignedIn)
    check("no network does not throw a dialog at them", offlineWhileSignedIn.effect == AuthEffect.NONE)

    val offlineWhileSigningIn = AuthMachine.reduce(start.state, AuthMachine.Event.NetworkFailed(9L))
    check("no network while signing in says so plainly",
        (offlineWhileSigningIn.state as? AuthState.Attention)?.reason == AuthReason.OFFLINE)

    val invalidGrant = AuthMachine.reduce(AuthState.SignedIn("x", 0L),
        AuthMachine.Event.TokensReceived(GoogleAuth.parseTokenResponse("{\"error\":\"invalid_grant\"}"), 9L))
    check("a dead refresh token asks for one tap again",
        (invalidGrant.state as? AuthState.Attention)?.reason == AuthReason.EXPIRED)
    check("and the dead token is cleared", invalidGrant.effect == AuthEffect.CLEAR_TOKENS)

    val out = AuthMachine.reduce(AuthState.SignedIn("x", 0L), AuthMachine.Event.SignOut)
    check("sign out clears tokens and nothing else", out.state is AuthState.SignedOut && out.effect == AuthEffect.CLEAR_TOKENS)

    val notConfigured = AuthMachine.reduce(AuthState.SignedOut, AuthMachine.Event.NotConfigured(0L))
    check("no client id is stated, not attempted", (notConfigured.state as? AuthState.Attention)?.reason == AuthReason.NOT_CONFIGURED)
    check("and the app stays usable offline", notConfigured.effect == AuthEffect.NONE)

    val messages = listOf(deniedState, offlineWhileSigningIn, invalidGrant, notConfigured)
        .map { (it.state as AuthState.Attention).message }
    check("every failure has Arabic text for the user",
        messages.all { it.isNotBlank() && it.any { c -> c in '\u0600'..'\u06FF' } })
}


internal fun importTests() {
    section("Importing a backup file (the current bug: import replaces and loses data)")

    fun doc(
        device: String,
        exportedAt: Long,
        records: List<BackupRecord>,
        deleted: List<BackupRecord> = emptyList()
    ) = BackupDocument(BackupCodec.FORMAT, BackupCodec.VERSION, BackupCodec.SCHEMA, device, exportedAt, 364, records, deleted)

    // 1. round trip
    val d1 = doc("phone", 5000, listOf(
        BackupRecord("days", "2026-12-13", 4000, mapOf("q1" to "صليت", "q2" to "قريت")),
        BackupRecord("todo", "u1", 4000, mapOf("title" to "مراجعة")),
        BackupRecord("prefs", "bookmarks", 4000, set = listOf("2:255")),
        BackupRecord("sabha", "2026-12-13:phone", 4000, counters = mapOf("count" to 33L))
    ))
    val text = BackupCodec.encode(d1)
    val parsed = BackupCodec.parse(text)
    check("backup document round trips", parsed is Either.Ok && (parsed as Either.Ok).value.records.size == 4)

    // 2. an older backup does not overwrite newer local data
    run {
        val local = Device("tablet", 9000)
        local.writer.set("days:2026-12-13", "q1", "كلام أحدث على التابلت")
        val engine = engine(local.ops())
        val older = doc("phone", 5000, listOf(BackupRecord("days", "2026-12-13", 4000, mapOf("q1" to "كلام قديم"))))
        val r = ImportMerger.merge(engine, (BackupCodec.parse(BackupCodec.encode(older)) as Either.Ok).value)
        check("an older backup does not overwrite a newer local value",
            engine.view("days:2026-12-13")?.fields?.get("q1") == "كلام أحدث على التابلت", r.toString())
        check("and it reports nothing changed", (r as ImportResult.Merged).updated == 0 && r.added == 0, r.toString())
    }

    // 3. absence is not deletion
    run {
        val local = Device("tablet", 9000)
        local.writer.set("todo:u9", "title", "مهمة محلية مش في الملف")
        val engine = engine(local.ops())
        val file = doc("phone", 5000, listOf(BackupRecord("todo", "u1", 4000, mapOf("title" to "من الملف"))))
        ImportMerger.merge(engine, (BackupCodec.parse(BackupCodec.encode(file)) as Either.Ok).value)
        check("a record missing from the file is never deleted",
            engine.view("todo:u9")?.fields?.get("title") == "مهمة محلية مش في الملف")
        check("the file's record is added", engine.view("todo:u1")?.fields?.get("title") == "من الملف")
    }

    // 4. explicit delete in the file is honoured, and the value is recoverable
    run {
        val local = Device("tablet", 9000)
        local.writer.set("todo:u1", "title", "اتعدلت على التابلت")
        val engine = engine(local.ops())
        val file = doc("phone", 5000, emptyList(), listOf(BackupRecord("todo", "u1", 8000)))
        val r = ImportMerger.merge(engine, (BackupCodec.parse(BackupCodec.encode(file)) as Either.Ok).value)
        check("a delete marked in the file is applied", engine.view("todo:u1") == null, r.toString())
        check("and its value is kept in trash", engine.trashEntries().any { it.record == "todo:u1" })
        check("the result reports one deletion", (r as ImportResult.Merged).deleted == 1)
    }

    // 5. two devices' files merge, counters keep both contributions
    run {
        val engine = MergeEngine()
        val a = doc("phone", 5000, listOf(BackupRecord("sabha", "2026-12-13:phone", 4000, counters = mapOf("count" to 33L))))
        val b = doc("tablet", 6000, listOf(BackupRecord("sabha", "2026-12-13:tablet", 4000, counters = mapOf("count" to 12L))))
        ImportMerger.merge(engine, (BackupCodec.parse(BackupCodec.encode(a)) as Either.Ok).value)
        ImportMerger.merge(engine, (BackupCodec.parse(BackupCodec.encode(b)) as Either.Ok).value)
        val total = engine.materialize().values.sumOf { it.counters["count"] ?: 0L }
        check("counters from two devices add up to 45", total == 45L, total.toString())
    }

    // 6. importing the same file twice changes nothing
    run {
        val engine = MergeEngine()
        val d = doc("phone", 5000, listOf(BackupRecord("days", "2026-12-13", 4000, mapOf("q1" to "أ"))))
        val parsedDoc = (BackupCodec.parse(BackupCodec.encode(d)) as Either.Ok).value
        ImportMerger.merge(engine, parsedDoc)
        val once = engine.digest()
        val second = ImportMerger.merge(engine, parsedDoc)
        check("importing the same file twice is a no-op", engine.digest() == once && (second as ImportResult.Merged).unchanged == 1)
    }

    // 7-9. refusals leave the device alone
    run {
        val engine = MergeEngine()
        val newer = """{"format":"daftari-backup","version":9,"schema":1,"device":"x","exportedAt":1,"records":[{"type":"days","id":"1","updatedAt":1,"fields":{"q1":"x"}}]}"""
        val r = BackupCodec.parse(newer)
        check("a newer file version is refused", r is Either.Fail && (r as Either.Fail).code == "newer_version")
        check("with a message the user can read", (r as Either.Fail).message.contains("مفيش أي حاجة اتغيرت"))
        check("the engine was never touched", engine.materialize().isEmpty())

        val wrong = BackupCodec.parse("""{"format":"something-else","version":2}""")
        check("another app's file is refused", wrong is Either.Fail && (wrong as Either.Fail).code == "wrong_format")
        check("garbage is refused", BackupCodec.parse("{{{{") is Either.Fail)
        check("an empty file is refused", BackupCodec.parse("""{"format":"daftari-backup","version":2,"schema":1,"device":"x","exportedAt":1,"records":[]}""") is Either.Fail)
    }

    // 10. a file cannot smuggle a never-sync value in
    run {
        val engine = MergeEngine()
        val hostile = doc("phone", 5000, listOf(
            BackupRecord("prefs", "lat", 4000, mapOf("value" to "30.04")),
            BackupRecord("prefs", "bookmarks", 4000, set = listOf("2:255"))
        ))
        val r = ImportMerger.merge(engine, (BackupCodec.parse(BackupCodec.encode(hostile)) as Either.Ok).value)
        check("a coordinate in an imported file is ignored", engine.view("prefs:lat") == null)
        check("and the skipped count says so", (r as ImportResult.Merged).skipped == 1, r.toString())
        check("the rest of the file still imports", engine.view("prefs:bookmarks")?.sets?.get("value") == listOf("2:255"))
    }

    // 11. a record with no timestamp falls back to the file's export time
    run {
        val engine = MergeEngine()
        val noStamp = doc("phone", 7000, listOf(BackupRecord("prayer_state", "2026-12-13:Fajr", 0, mapOf("done" to "true"))))
        ImportMerger.merge(engine, (BackupCodec.parse(BackupCodec.encode(noStamp)) as Either.Ok).value)
        check("a record without its own timestamp still imports",
            engine.view("prayer_state:2026-12-13:Fajr")?.fields?.get("done") == "true")
    }
}


internal fun mappingTests() {
    section("Bridging the app's storage and the sync records")

    val today = "2026-12-13"
    val appState = linkedMapOf(
        // synced
        "lastReadSura" to "18", "lastReadAyah" to "10", "mushafPage" to "302",
        "bookmarks" to "2:255,18:10", "fastingDays" to "2026-12-10,2026-12-12",
        "madhhab" to "SHAFI", "method" to "EGYPTIAN", "sabhaCount" to "33", "sabhaTotal" to "1200",
        // local only
        "themeMode" to "2", "adhanVolume" to "80", "off_Fajr" to "5",
        // never
        "lat" to "30.0444", "pdfUri" to "content://doc/1"
    )

    val phone = Device("phone", 5000)
    val written = LocalMapping.toOps(appState, "phone", today, phone.writer)
    check("the bridge writes the synced keys", written >= 8, "written=$written")

    val phoneOps = phone.ops()
    val merged = engine(phoneOps)
    val rebuilt = HashMap<String, String>(appState)
    LocalMapping.apply(merged.materialize().values, rebuilt, today)

    check("reading position survives the round trip",
        rebuilt["lastReadSura"] == "18" && rebuilt["mushafPage"] == "302")
    check("bookmarks come back as a list",
        (rebuilt["bookmarks"] ?: "").split(",").toSet() == setOf("2:255", "18:10"), rebuilt["bookmarks"] ?: "null")
    check("fasting days come back", rebuilt["fastingDays"] == "2026-12-10,2026-12-12")
    check("a per-device counter comes back as the total", rebuilt["sabhaCount"] == "33")
    check("local-only keys are untouched", rebuilt["themeMode"] == "2" && rebuilt["adhanVolume"] == "80" && rebuilt["off_Fajr"] == "5")
    check("never-sync keys are untouched", rebuilt["lat"] == "30.0444" && rebuilt["pdfUri"] == "content://doc/1")
    check("nothing never-sync became a record", merged.records().none { it == "prefs:lat" || it == "prefs:pdfUri" })

    // two devices counting the same day
    run {
        val tablet = Device("tablet", 6000)
        LocalMapping.toOps(mapOf("sabhaCount" to "12"), "tablet", today, tablet.writer)
        val both = engine(phoneOps, tablet.ops())
        val into = HashMap<String, String>()
        LocalMapping.apply(both.materialize().values, into, today)
        check("today's count is the sum of both devices", into["sabhaCount"] == "45", into.toString())
    }

    // a counter from yesterday must not add to today
    run {
        val yesterday = Device("phone", 4000)
        LocalMapping.toOps(mapOf("sabhaCount" to "99"), "phone", "2026-12-12", yesterday.writer)
        val both = engine(phoneOps, yesterday.ops())
        val into = HashMap<String, String>()
        LocalMapping.apply(both.materialize().values, into, today)
        check("yesterday's count stays out of today", into["sabhaCount"] == "33", into.toString())
    }
}


internal fun legacyTests() {
    section("Upgrading a version-1 backup (the format the app exports today)")

    // Exactly the shape MoreFragment.buildBackup writes today.
    val v1 = """
    {"version":1,
     "days":[{"date":"2026-12-12","intention":"صيام","phraseIndex":3,"q1":"أ","q2":"ب","q3":"","q4":"","q5":"","q6":"",
              "stars":4,"extraHours":"2","progress":70,"updatedAt":1765500000000}],
     "fixed_tasks":[{"id":1,"title":"ورد القرآن","position":0,"active":true}],
     "fixed_task_state":[{"date":"2026-12-12","taskId":1,"done":true}],
     "prayer_state":[{"date":"2026-12-12","prayer":"الفجر","done":true,"timeText":"5:12 ص"}],
     "hour_tasks":[{"date":"2026-12-12","hour":9,"task":"مراجعة","done":true}],
     "ayah_marks":"[[2,255]]",
     "khatma":{"sura":18,"ayah":10,"count":5},
     "prayer_plus":{"pre":15,"iqamaOn":true,"gap":15,"silenceOn":false,"silenceMin":20,"dhikrOn":true,
                    "dhikrMin":15,"quietFrom":1380,"quietTo":240,"jumuahOn":true,"jumuahAt":480,
                    "fastOn":true,"fastAt":1200,"barOn":true},
     "admin_entries":[{"id":"u1","cat":"book","title":"كتاب","body":"","url":"","file":"","author":"","source":""}],
     "tools_zakat":{"gold":85}}
    """.trimIndent()

    val upgraded = LegacyV1.upgrade(v1)
    check("a version-1 file is recognised", upgraded is Either.Ok)
    val res = (upgraded as Either.Ok).value
    val doc = res.document
    check("every table came across", doc.records.map { it.type }.toSet() ==
        setOf("days", "fixed_tasks", "fixed_task_state", "prayer_state", "hour_tasks", "prefs"), doc.records.map { it.type }.toString())
    check("the old file's own timestamp is kept", doc.records.first { it.type == "days" }.updatedAt == 1765500000000L)
    check("a table with no timestamp is marked unknown", doc.records.first { it.type == "fixed_tasks" }.updatedAt == 0L)
    check("prayer timeText is not carried (it belongs to the other device)",
        doc.records.first { it.type == "prayer_state" }.fields.keys == setOf("done"))
    check("adhan settings stay local, they never become records",
        doc.records.none { it.recordId.contains("prayer_plus") } && res.localOnly.containsKey("prayer_plus.gap"))
    check("an unknown block is reported, not dropped silently", res.unknownBlocks == listOf("tools_zakat"), res.unknownBlocks.toString())
    check("an old file carries no deletions", doc.deleted.isEmpty())
    check("ayah marks and khatma came across as prefs records",
        doc.records.filter { it.type == "prefs" }.map { it.id }.toSet() == setOf("ayahMarks", "khatmaSura", "khatmaAyah", "khatmaCount", "adminEntries"))

    // merge the upgrade into a device that already has newer data
    run {
        val local = Device("tablet", 1765600000000L)   // a real clock, after the file's own timestamp
        local.writer.set("days:2026-12-12", "q1", "كلام أحدث على التابلت")
        local.writer.set("fixed_tasks:1", "title", "اسم أحدث على التابلت")
        local.writer.set("todo:u9", "title", "سجل مش في الملف")
        val engine = engine(local.ops())
        val r = ImportMerger.merge(engine, doc)
        check("a dated record in the old file does not beat a newer local edit",
            engine.view("days:2026-12-12")?.fields?.get("q1") == "كلام أحدث على التابلت", r.toString())
        check("an undated record does not overwrite an existing local record",
            engine.view("fixed_tasks:1")?.fields?.get("title") == "اسم أحدث على التابلت", r.toString())
        check("records the file does not have are untouched",
            engine.view("todo:u9")?.fields?.get("title") == "سجل مش في الملف")
        check("the file's other fields and tables are added",
            engine.view("days:2026-12-12")?.fields?.get("q2") == "ب" &&
                engine.view("prayer_state:2026-12-12:الفجر")?.fields?.get("done") == "true")
        check("nothing was deleted by the upgrade", (r as ImportResult.Merged).deleted == 0, r.toString())
        check("the skipped count reports what was left alone", r.skipped >= 2, r.toString())
    }

    // refusals
    check("a version-1 file with no tables is refused",
        LegacyV1.upgrade("""{"version":1,"something":true}""") is Either.Fail)
    check("garbage is refused", LegacyV1.upgrade("not json") is Either.Fail)
    check("a document this module wrote is not treated as legacy",
        LegacyV1.upgrade("""{"format":"daftari-backup","version":2,"schema":1,"device":"x","exportedAt":1,"records":[]}""") is Either.Fail)
}


internal fun payloadTests() {
    section("The encrypted blob that goes into Drive")

    val okm = Hkdf.rfc5869Case1()
    val expected = "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865"
    check("HKDF matches RFC 5869 test case 1", okm.joinToString("") { "%02x".format(it) } == expected,
        okm.joinToString("") { "%02x".format(it) })

    val account = "117000000000000000001"
    val other = "117000000000000000002"
    val plain = """{"v":1,"device":"phone","ops":[["SET","days:2026-12-13","q1","كلام خاص جدًا","a","b"]]}"""

    val blob = Payload.seal(plain, account)
    check("the blob is marked encrypted", Payload.isEncrypted(blob) && blob.startsWith(Payload.PREFIX))
    check("the plaintext does not appear in the blob", !blob.contains("days:2026-12-13") && !blob.contains("كلام"))
    check("the same account opens it", Payload.open(blob, account) == plain)
    check("two seals of the same text differ (fresh IV)", Payload.seal(plain, account) != blob)

    var wrongAccount = ""
    try { Payload.open(blob, other) } catch (e: Payload.PayloadException) { wrongAccount = e.code }
    check("another account cannot open it", wrongAccount == "wrong_account", wrongAccount)

    val tampered = Payload.PREFIX + blob.removePrefix(Payload.PREFIX).let {
        val raw = java.util.Base64.getUrlDecoder().decode(it)
        raw[raw.size - 1] = (raw[raw.size - 1].toInt() xor 1).toByte()
        java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(raw)
    }
    var tamperCode = ""
    try { Payload.open(tampered, account) } catch (e: Payload.PayloadException) { tamperCode = e.code }
    check("a changed byte is refused", tamperCode == "wrong_account", tamperCode)

    check("an old plain file is recognised as not encrypted", !Payload.isEncrypted("""{"v":1,"ops":[]}"""))
    var plainCode = ""
    try { Payload.open("""{"v":1}""", account) } catch (e: Payload.PayloadException) { plainCode = e.code }
    check("and is refused by open, not half-read", plainCode == "not_encrypted")

    check("an envelope survives seal then open",
        EnvelopeCodec.decode(Payload.open(Payload.seal(EnvelopeCodec.encode(
            Envelope(1, "phone", Hlc(5, 0, "phone"), emptyList())), account), account)).device == "phone")

    // the account id comes from the id token, not the email (the email can change)
    val jwt = java.util.Base64.getUrlEncoder().withoutPadding()
        .encodeToString("{\"sub\":\"$account\",\"email\":\"someone@gmail.com\"}".toByteArray())
    check("the account id is read from the id token", GoogleAuth.accountIdFromIdToken("h.$jwt.sig") == account)
    check("an id token without a subject yields nothing", GoogleAuth.accountIdFromIdToken("h.e30.sig") == null)
}

fun main() {
    importTests()
    mappingTests()
    legacyTests()
    payloadTests()
    authTests()
    finish()
}
