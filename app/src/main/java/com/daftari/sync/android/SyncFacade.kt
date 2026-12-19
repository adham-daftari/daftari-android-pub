package com.daftari.sync.android

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import com.daftari.app.data.DaftariDao
import com.daftari.app.data.DayEntry
import com.daftari.app.data.FixedTask
import com.daftari.app.data.FixedTaskState
import com.daftari.app.data.HourTask
import com.daftari.app.data.PrayerState
import com.daftari.sync.AuthEffect
import com.daftari.sync.AuthMachine
import com.daftari.sync.AuthReason
import com.daftari.sync.AuthState
import com.daftari.sync.BackupCodec
import com.daftari.sync.BackupDocument
import com.daftari.sync.BackupRecord
import com.daftari.sync.Envelope
import com.daftari.sync.EnvelopeCodec
import com.daftari.sync.GoogleAuth
import com.daftari.sync.Hlc
import com.daftari.sync.HlcClock
import com.daftari.sync.ImportMerger
import com.daftari.sync.LocalMapping
import com.daftari.sync.MergeEngine
import com.daftari.sync.Op
import com.daftari.sync.Payload
import com.daftari.sync.RecordView
import com.daftari.sync.SyncStatus
import com.daftari.sync.SyncUi
import com.daftari.sync.SyncUiModel
import com.daftari.sync.SyncWriter
import com.daftari.sync.TrashEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

/**
 * The one object the settings screen and the background job talk to.
 *
 * It contains no rule of its own: merging, the sync table, encryption and the sign-in state machine
 * all live in `com.daftari.sync` and are tested on the JVM. This class only carries data between
 * that core and Android (SharedPreferences, Room, Drive, the browser).
 *
 * Wiring it needs two calls in the app:
 *   SyncFacade.get(context).signIn(activity)        from the «الحساب والمزامنة» screen
 *   SyncFacade.get(context).syncNow()               from the same screen, and from the job service
 * and one intent-filter in the manifest for [OAuthRedirectActivity] (see manifest-snippet.xml).
 */
class SyncFacade private constructor(
    private val context: Context,
    private val deviceId: String,
    private val store: RoomOpStore,
    private val dao: DaftariDao
) : SyncSurface {

    private val tokens = TokenStore(context)
    private val prefsBridge = AndroidPrefsBridge(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val listeners = ArrayList<(SyncStatus) -> Unit>()

    @Volatile private var state: AuthState =
        if (tokens.load() != null) AuthState.SignedIn(tokens.email(), 0L) else AuthState.SignedOut
    @Volatile private var busy = false
    @Volatile private var accountId: String? = null
    @Volatile private var pendingVerifier: String? = null
    @Volatile private var lastError: String? = null

    // أرقام قاعدة البيانات بتتقرا على خيط خلفي وتتحفظ هنا. `status()` بيتنادى من الخيط
    // الرئيسي (الشاشة في onCreateView، وobserve، وsignOut)، وRoom بترمي
    // IllegalStateException لو اتقرت من الرئيسي (مفيش allowMainThreadQueries في الشجرة).
    // وده اللي كان بيخلي شاشة «الحساب والمزامنة» تطلع فاضية على جهاز حقيقي.
    @Volatile private var cachedLastSyncAt = 0L
    @Volatile private var cachedPending = 0
    @Volatile private var cachedTrash = 0

    init {
        scope.launch { refreshNumbers(); publish() }
    }

    /** يقرا أرقام قاعدة البيانات على الخيط الخلفي. مينفعش يتنادى من الخيط الرئيسي. */
    private fun refreshNumbers() {
        cachedLastSyncAt = runCatching { store.lastSyncAt() }.getOrDefault(cachedLastSyncAt)
        cachedPending = runCatching { store.pendingCount() }.getOrDefault(cachedPending)
        cachedTrash = runCatching { store.trash().size }.getOrDefault(cachedTrash)
    }

    // ───────────────────────────── what the screen reads ─────────────────────────────

    override fun status(): SyncStatus {
        val signedIn = state is AuthState.SignedIn
        val attention = state as? AuthState.Attention
        return SyncStatus(
            signedIn = signedIn,
            email = tokens.email(),
            lastSyncAt = cachedLastSyncAt,
            pendingChanges = cachedPending,
            trashCount = cachedTrash,
            busy = busy,
            configured = !clientId().isNullOrBlank(),
            reason = attention?.reason,
            message = lastError ?: attention?.message
        )
    }

    /**
     * The screen's text, with every number through `U.digits(..., prefs.arabicDigits)`: the app's
     * default is western digits and the Arabic-Indic ones are an option, so no number on this
     * screen may be a fixed string.
     */
    fun ui(): SyncUiModel {
        val prefs = com.daftari.app.data.Prefs(context)
        return SyncUi.of(status()) { s -> com.daftari.app.U.digits(s, prefs.arabicDigits) }
    }

    override fun observe(listener: (SyncStatus) -> Unit): () -> Unit {
        listeners.add(listener)
        listener(status())
        return { listeners.remove(listener) }
    }

    private fun publish() {
        val s = status()
        for (l in listeners.toList()) l(s)
    }

    // ───────────────────────────── sign in / sign out ─────────────────────────────

    override fun signIn(activity: Activity) {
        val id = clientId()
        if (id.isNullOrBlank()) {
            state = AuthState.Attention(
                AuthReason.NOT_CONFIGURED,
                "المزامنة مش متظبطة على النسخة دي. كل حاجة شغالة على الجهاز."
            )
            publish(); return
        }
        val verifier = GoogleAuth.newCodeVerifier()
        pendingVerifier = verifier
        val step = AuthMachine.reduce(state, AuthMachine.Event.StartSignIn)
        state = step.state
        if (step.effect == AuthEffect.OPEN_BROWSER) {
            val s = state as AuthState.SigningIn
            OAuthBrowser.open(activity, id, s.state, verifier)
        }
        publish()
    }

    /** Called by [OAuthRedirectActivity]. */
    fun onRedirect(code: String?, returnedState: String?, error: String?) {
        val expected = (state as? AuthState.SigningIn)?.state
        if (expected != null && returnedState != null && expected != returnedState) return
        val step = AuthMachine.reduce(state, AuthMachine.Event.CodeReceived(code, returnedState, error))
        state = step.state
        if (step.effect != AuthEffect.EXCHANGE_CODE || code == null) { publish(); return }
        val verifier = pendingVerifier
        pendingVerifier = null
        scope.launch {
            if (!com.daftari.app.build.sys.SysBOffline.allowed(context)) {
                state = AuthMachine.reduce(state, AuthMachine.Event.NetworkFailed(System.currentTimeMillis())).state
                publish(); return@launch
            }
            val json = Http.postForm(GoogleAuth.TOKEN_ENDPOINT, GoogleAuth.codeExchangeBody(code, verifier ?: "", clientId() ?: ""))
            if (json == null) {
                state = AuthMachine.reduce(state, AuthMachine.Event.NetworkFailed(System.currentTimeMillis())).state
                publish(); return@launch
            }
            val response = GoogleAuth.parseTokenResponse(json)
            val now = System.currentTimeMillis()
            val next = AuthMachine.reduce(state, AuthMachine.Event.TokensReceived(response, now)).state
            state = next
            if (next is AuthState.SignedIn) {
                val sub = GoogleAuth.accountIdFromIdToken(response.idToken)
                tokens.save(TokenStore.Tokens(
                    response.accessToken ?: "", response.refreshToken,
                    now + response.expiresInSeconds * 1000L, next.email, sub
                ))
                accountId = sub
                runPass()
            }
            publish()
        }
    }

    override fun signOut() {
        tokens.clear()
        accountId = null
        state = AuthMachine.reduce(state, AuthMachine.Event.SignOut).state
        publish()
    }

    /** Sign out here and delete this device's copy in the user's Drive. Local data stays. */
    fun signOutAndDeleteRemote() {
        val client = driveClient()
        scope.launch { if (client != null) runCatching { client.delete(deviceId) } }
        signOut()
    }

    // ───────────────────────────── the sync pass ─────────────────────────────

    override fun syncNow(onDone: (Boolean, String) -> Unit) {
        if (busy) { onDone(false, "المزامنة شغالة بالفعل"); return }
        if (tokens.load() == null) { onDone(false, "مفيش حساب مسجّل دخول"); return }
        scope.launch {
            busy = true; lastError = null; publish()
            var ok = false
            var message = ""
            try {
                ok = runPass()
                if (!ok) message = "المزامنة ما تمتش. البيانات على جهازك زي ما هي."
            } catch (e: Payload.PayloadException) {
                message = e.message ?: ""
            } catch (e: Exception) {
                message = "المزامنة ما تمتش. البيانات على جهازك زي ما هي."
            } finally {
                busy = false; lastError = message.ifBlank { null }
                refreshNumbers(); publish(); onDone(ok, message)
            }
        }
    }

    private suspend fun runPass(): Boolean {
        val now = System.currentTimeMillis()
        val engine = MergeEngine()
        val known = store.loadAll()
        engine.applyAll(known)
        val clock = HlcClock(deviceId)
        clock.observe(engine.watermark())

        // Trim the log before it goes up, so the file that leaves is already the small one.
        // The policy is in the tested core; this only applies its decision.
        val plan = com.daftari.sync.Compactor.plan(known, now)
        if (plan.dropped > 0) store.compact(plan)

        // 1) local -> ops. Only keys the policy allows to leave the device.
        val writer = SyncWriter(clock)
        LocalMapping.toOps(prefsBridge.read(), deviceId, LocalDate.now().toString(), writer)
        val roomRecords = snapshotRoom()
        if (roomRecords.isNotEmpty()) {
            val (ops, _) = ImportMerger.toOps(
                BackupDocument(BackupCodec.FORMAT, BackupCodec.VERSION, BackupCodec.SCHEMA, deviceId, now, 0, roomRecords, emptyList())
            )
            engine.applyAll(ops)
        }
        val fresh = writer.drain()
        engine.applyAll(fresh)
        if (fresh.isNotEmpty()) store.append(fresh)

        // 2) push only this device's ops: a device never writes another device's file.
        val client = driveClient() ?: return false
        val mine = store.loadAll().filter { it.device == deviceId }
        val envelope = Envelope(EnvelopeCodec.VERSION, deviceId, engine.watermark(), mine)
        if (!client.write(deviceId, EnvelopeCodec.encode(envelope))) return false

        // 3) pull the other devices' files.
        for (file in client.listAll()) {
            if (file.name == EnvelopeCodec.fileName(deviceId)) continue
            val text = client.read(file.id) ?: continue
            val remote = try { EnvelopeCodec.decode(text) } catch (e: Exception) { continue }
            engine.applyAll(remote.ops)
            val unknown = remote.ops.filter { !store.has(it.id) }
            if (unknown.isNotEmpty()) store.append(unknown)
        }

        // 4) write the merged state back into the app's own storage.
        val views = engine.materialize().values
        val merged = prefsBridge.read().toMutableMap()
        LocalMapping.apply(views, merged, LocalDate.now().toString())
        prefsBridge.write(merged)
        applyRoom(views)

        // 5) bookkeeping.
        store.putTrash(engine.trashEntries(), now)
        store.purgeTrash(now - com.daftari.sync.Trash.retentionMs())
        store.setLastSync(now, "ok")
        return true
    }

    private fun driveClient(): DriveClient? {
        if (!com.daftari.app.build.sys.SysBOffline.allowed(context)) return null
        val access = tokens.load() ?: return null
        return DriveClient(
            accessToken = { tokens.load()?.accessToken ?: access.accessToken },
            accountId = { accountId ?: tokens.accountId() },
            onUnauthorized = { null }
        )
    }

    fun trash(): List<TrashEntry> = runCatching { store.trash() }.getOrDefault(emptyList())

    fun restoreFromTrash(record: String) {
        val entry = trash().firstOrNull { it.record == record } ?: return
        val clock = HlcClock(deviceId)
        clock.observe(store.loadAll().maxOfOrNull { it.hlc })
        val writer = SyncWriter(clock)
        com.daftari.sync.Restore.opsFor(entry, writer)
        store.append(writer.drain())
        store.forgetTrash(record)
        publish()
    }

    // ───────────────────────────── the app's own storage ─────────────────────────────

    private suspend fun snapshotRoom(): List<BackupRecord> {
        val out = ArrayList<BackupRecord>()
        for (d in dao.allDays()) {
            out.add(BackupRecord("days", d.date, d.updatedAt, mapOf(
                "intention" to d.intention, "phraseIndex" to d.phraseIndex.toString(),
                "q1" to d.q1, "q2" to d.q2, "q3" to d.q3, "q4" to d.q4, "q5" to d.q5, "q6" to d.q6,
                "stars" to d.stars.toString(), "extraHours" to d.extraHours, "progress" to d.progress.toString()
            )))
        }
        for (t in dao.allTasks()) {
            out.add(BackupRecord("fixed_tasks", t.id.toString(), t.updatedAt,
                mapOf("title" to t.title, "position" to t.position.toString(), "active" to t.active.toString())))
        }
        for (s in dao.allTaskStates()) {
            out.add(BackupRecord("fixed_task_state", s.date + ":" + s.taskId, s.updatedAt, mapOf("done" to s.done.toString())))
        }
        for (p in dao.allPrayerStates()) {
            // timeText is not a record: it is this device's computed time.
            out.add(BackupRecord("prayer_state", p.date + ":" + p.prayer, p.updatedAt, mapOf("done" to p.done.toString())))
        }
        for (h in dao.allHourTasks()) {
            out.add(BackupRecord("hour_tasks", h.date + ":" + h.hour, h.updatedAt,
                mapOf("task" to h.task, "done" to h.done.toString())))
        }
        return out
    }

    private suspend fun applyRoom(views: Collection<RecordView>) {
        for (v in views) {
            val type = v.id.substringBefore(':')
            val id = v.id.substringAfter(':', "")
            if (id.isEmpty()) continue
            val stamp = v.stamp.wall
            when (type) {
                "days" -> dao.saveDay(DayEntry(
                    date = id,
                    intention = v.fields["intention"] ?: "",
                    phraseIndex = v.fields["phraseIndex"]?.toIntOrNull() ?: -1,
                    q1 = v.fields["q1"] ?: "", q2 = v.fields["q2"] ?: "", q3 = v.fields["q3"] ?: "",
                    q4 = v.fields["q4"] ?: "", q5 = v.fields["q5"] ?: "", q6 = v.fields["q6"] ?: "",
                    stars = v.fields["stars"]?.toIntOrNull() ?: 0,
                    extraHours = v.fields["extraHours"] ?: "",
                    progress = v.fields["progress"]?.toIntOrNull() ?: 0,
                    updatedAt = stamp
                ))
                "fixed_tasks" -> {
                    val taskId = id.toLongOrNull() ?: continue
                    dao.saveTask(FixedTask(
                        id = taskId,
                        title = v.fields["title"] ?: "",
                        position = v.fields["position"]?.toIntOrNull() ?: 0,
                        active = v.fields["active"]?.toBoolean() ?: true,
                        updatedAt = stamp,
                        durationMin = v.fields["durationMin"]?.toIntOrNull() ?: 0,
                        anchorKind = v.fields["anchorKind"] ?: "",
                        anchorRef = v.fields["anchorRef"] ?: ""
                    ))
                }
                "fixed_task_state" -> {
                    val date = id.substringBefore(':')
                    val taskId = id.substringAfter(':').toLongOrNull() ?: continue
                    dao.saveTaskState(FixedTaskState(date, taskId, v.fields["done"]?.toBoolean() ?: false, stamp))
                }
                "prayer_state" -> {
                    val date = id.substringBefore(':')
                    val prayer = id.substringAfter(':')
                    val existing = dao.prayerStates(date).firstOrNull { it.prayer == prayer }
                    dao.savePrayerState(PrayerState(date, prayer, v.fields["done"]?.toBoolean() ?: false,
                        existing?.timeText ?: "", stamp))
                }
                "hour_tasks" -> {
                    val date = id.substringBefore(':')
                    val hour = id.substringAfter(':').toIntOrNull() ?: continue
                    dao.saveHourTask(HourTask(date, hour, v.fields["task"] ?: "", v.fields["done"]?.toBoolean() ?: false, stamp))
                }
            }
        }
    }

    private fun clientId(): String? = SyncConfig.clientId(context)

    companion object {
        @Volatile private var instance: SyncFacade? = null

        fun get(context: Context): SyncFacade = instance ?: synchronized(this) {
            instance ?: SyncFacade(
                context.applicationContext,
                SyncConfig.deviceId(context.applicationContext),
                RoomOpStore(context.applicationContext, SyncConfig.deviceId(context.applicationContext)),
                com.daftari.app.data.AppDb.get(context.applicationContext).dao()
            ).also { instance = it }
        }
    }
}

/** The `daftari` SharedPreferences file, as a typed map. */
private class AndroidPrefsBridge(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("daftari", Context.MODE_PRIVATE)

    fun read(): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for ((k, v) in sp.all) out[k] = when (v) {
            is String -> v
            is Boolean -> if (v) "true" else "false"
            is Int, is Long, is Float -> v.toString()
            is Set<*> -> v.joinToString(",") { it.toString() }
            else -> v.toString()
        }
        return out
    }

    /** Writes back with the type the key already had, so a boolean stays a boolean. */
    fun write(values: Map<String, String>) {
        val editor = sp.edit()
        for ((k, v) in values) {
            when (val current = sp.all[k]) {
                is Boolean -> editor.putBoolean(k, v.toBoolean())
                is Int -> v.toIntOrNull()?.let { editor.putInt(k, it) }
                is Long -> v.toLongOrNull()?.let { editor.putLong(k, it) }
                is Float -> v.toFloatOrNull()?.let { editor.putFloat(k, it) }
                is Set<*> -> editor.putStringSet(k, v.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet())
                is String -> editor.putString(k, v)
                null -> when {
                    k in LocalMapping.SET_KEYS -> editor.putStringSet(k, v.split(',').filter { it.isNotBlank() }.toSet())
                    v == "true" || v == "false" -> editor.putBoolean(k, v.toBoolean())
                    v.toIntOrNull() != null -> editor.putInt(k, v.toInt())
                    else -> editor.putString(k, v)
                }
            }
        }
        editor.apply()
    }
}
