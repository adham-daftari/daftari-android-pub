# Packs: the data layer

Everything the app stores that is not the app itself. Code only, no UI, no theme, no changes to
existing screens.

- Package: `com.daftari.app.data.packs`
- Sources: `app/src/main/java/com/daftari/app/data/packs/` (11 files, ~2,300 lines)
- Self-test: `app/src/test/java/com/daftari/app/data/packs/PackSelfTest.kt` (93 checks, green)
- Catalog asset: `app/src/main/assets/packs/catalog.json`

Dependencies: Kotlin stdlib and `kotlinx-coroutines-core` only. No OkHttp, no Room, no JSON library
(manifests and the index use a small strict parser in `Json.kt`), so nothing in `build.gradle` has to
change to compile it.

## What the rest of the app calls

```kotlin
val packs = AndroidPacks.create(context.applicationContext)
packs.start()                                    // once, in Application.onCreate

when (val h = packs.resolve("mushaf.pages.hafs")) {
    is ContentHandle.Available -> openPage(h)     // PACK or BUNDLED, same call
    is ContentHandle.Unavailable -> showDownloadCard(h.packId, h.downloadBytes, h.reason)
}

val plan = packs.plan("recitation.husary.murattal")   // sizes, root, Wi-Fi need, dependencies
// the screen shows plan.downloadBytes / installBytes / freeAfterBytes and the user taps
packs.install(plan, DownloadConsent(allowMetered = false)) { packId, progress -> ... }
```

A feature never touches `File`, never checks whether an asset exists, and never branches on where
content came from.

## 1. Manifest format

A pack is described by one JSON object, shipped in the catalog inside the APK:

```json
{
  "schema": 1,
  "id": "mushaf.pages.hafs",
  "title": { "ar": "صور المصحف - حفص", "en": "Mushaf pages - Hafs" },
  "kind": "mushaf_pages",
  "version": 3,
  "sizeBytes": 402653184,
  "installedBytes": 402653184,
  "checksum": "<sha256 of the file list>",
  "artifactSha256": "<sha256 of the downloaded bytes>",
  "packaging": "zip",
  "baseUrl": "https://host/packs/mushaf.pages.hafs/",
  "files": [ { "path": "pages/001.webp", "size": 654321, "sha256": "..." } ],
  "dependencies": [ { "id": "quran.text.hafs", "minVersion": 1 } ],
  "minAppVersion": 364,
  "schemaVersion": 1,
  "meteredOk": false,
  "licence": { "name": "...", "url": "...", "attribution": "..." },
  "bundled": { "assetPath": "mushaf/pages", "version": 2 },
  "meta": { "riwayah": "hafs", "pages": "604" }
}
```

| Field | Meaning |
| --- | --- |
| `id` | Stable, dotted, lowercase, never reused. `kind.feature.variant`. |
| `kind` | `mushaf_pages`, `mushaf_words`, `recitation_audio`, `adhkar_audio`, `tafsir`, `hadith`, `library`, `fatwa`, `quran_text`, `other`. Decides where it is stored. |
| `version` | Monotonic per id. Higher than what is installed = `UPDATE_AVAILABLE`; the installed copy keeps working. |
| `sizeBytes` | Bytes over the wire. Shown to the user before they commit. |
| `installedBytes` | Bytes on disk after install (equals `sizeBytes` except for zips). |
| `checksum` | SHA-256 over the sorted lines `path\0size\0sha256\n`. Identity of the content. |
| `artifactSha256` | SHA-256 of the file that arrives. Checked the moment the transfer ends, so a bad byte is caught before unpacking. |
| `packaging` | `zip` (members listed in `files`), `file` (one file), `inline` (the JSON itself). |
| `baseUrl` | Directory URL ending in `/` for zips; full file URL for `file`. HTTPS is enforced. |
| `files` | Every member with its size and hash. Extra files in the archive are a hard failure, not a warning. |
| `dependencies` | Packs that must be installed first, with the minimum version. |
| `minAppVersion` | Refuses the pack on an older build instead of crashing on a format it does not know. |
| `schemaVersion` | Content format version; a newer one than the build understands is `INCOMPATIBLE`. |
| `meteredOk` | Defaults to true only for packs under 20 MB. Everything big is Wi-Fi by default. |
| `bundled` | The same content inside the APK, so a fresh install works and removal never breaks a screen. |
| `artifactPending` | `true` means the catalog knows the pack but its files are not published: no `sizeBytes`, `checksum`, `artifactSha256`, `files` or `baseUrl`. State is `NOT_PUBLISHED`, no download is offered, and the bundled copy (when there is one) serves the feature. Turn it off in the same commit that fills the real numbers in. |
| `supersedes` | Packs this one replaces, so the old ones become removable. |

Why the catalog is in the APK and not downloaded: the size and the hash a download is checked
against come from a file the user already trusts. If the catalog came over the network, whoever
controls that network could serve a different pack with a matching hash.

## 2. Where each kind of content lives

| Where | What | Why |
| --- | --- | --- |
| **APK assets** | `quran.db`, adhkar text, the core tafsir sample, adhan sound, fonts, the catalog | Anything a screen needs on a fresh install. This is why the app is usable with zero packs. |
| **App-private internal** (`noBackupFilesDir/packs`) | hadith, tafsir, library, fatwa, mushaf word coordinates | SQLite needs a real file path; these must not appear in a cloud backup (2 GB would fail silently). |
| **App-specific external** (`getExternalFilesDir`, one root per volume) | mushaf page images, recitation audio, adhkar audio | The only place with room for 1.5-2.5 GB. No runtime permission, user can delete it from a file manager, gone on uninstall. |
| **Shared storage / SAF** | nothing | No permission prompts, no tree URIs to lose, no half-deleted packs behind the index's back. |

Layout on a writable root:

```
packs/<packId>/<version>/            installed content
packs/<packId>/<version>/.pack-ok    marker: tree digest, size, install time
packs/.tmp/<packId>-<version>.part   bytes on the way in
packs/.tmp/<packId>-<version>.json   resume state (url, etag, bytes done, expected digest)
```

Install is: unpack to `<version>.staging` hashing every member → compare the tree digest → write the
marker → rename into place → tell the index. A rename is atomic, so a pack is either installed or
not; there is no half state. If the process dies before the index is written, the next start adopts
the directory instead of downloading it again.

Packs on an SD card are recorded per volume. Pull the card and those packs become `VOLUME_MISSING`
(and the bundled copy, if any, serves the feature) instead of turning into unreadable files.

## 3. The index

One object, `PackIndex`, answers every question:

- `resolve(id)` → `Available` (from a pack, or from the APK) or `Unavailable` with a reason and the
  download size.
- `snapshot()` / `snapshot(kind)` → one row per pack with state, versions, bytes, licence:
  `INSTALLED`, `BUNDLED`, `UPDATE_AVAILABLE`, `MISSING`, `INCOMPATIBLE`, `CORRUPT`, `NEEDS_SPACE`,
  `PAUSED`, `WAITING_FOR_WIFI`, `VOLUME_MISSING`.
- `dependents(id)` so removal cannot break a working pack.

It persists to `noBackupFilesDir/packs-index.json` (a few KB) as current + `.prev` + temp, with fsync
and rename. `start()` reconciles it with the disk by reading marker files only: it adopts complete
installs the index lost, deletes directories without a marker or without a catalog entry, and drops
records whose files are gone. Re-hashing a 700 MB pack is only done when asked.

## 4. Downloads

- **Resumable.** `Range` + `If-Range`; the partial file is the truth about how much arrived, the
  state file only records which version it is a prefix of. A changed pack (new version, new etag,
  different size) is never resumed, because a mixed file would fail its hash anyway.
- **Survives a killed process.** The state is flushed every 4 MB and on every pause. After a kill the
  next start reads the file length and asks for the rest. Tested by killing a transfer at 1 MB and
  asserting the second attempt requested exactly the remaining bytes.
- **Metered.** A pack over 20 MB never starts on mobile data without `DownloadConsent(allowMetered =
  true)`. The check runs before the first request and again every 4 MB, so switching to mobile data
  mid-download pauses it rather than spending the user's allowance.
- **Before the user commits**, `plan()` returns: total bytes to download, bytes on disk, free space
  left afterwards, which volume, whether Wi-Fi is required, which dependencies come with it, and a
  blocking reason if it cannot fit.
- **Verified.** `artifactSha256` on arrival, every member's own hash during unpacking, the tree digest
  before the pack becomes visible. A mismatch deletes the download and installs nothing.

## 5. What happens at 0 bytes free

Stated as rules, because this is the state a phone with 1.5 GB of Quran content actually reaches:

1. **The app still starts and reads.** Startup does no writes before the index is loaded, and the
   index load has a `.prev` fallback. If the index cannot be written, the old file is left alone
   (`FileIndexStore` writes to a temp file and only then renames; at 0 bytes the temp write fails and
   the previous index survives). Tested by making the index directory read-only.
2. **Bundled content keeps working.** Everything in the APK is read-only and unaffected.
3. **No download starts.** `SpaceGuard` requires download + extracted + 2% slack + a reserve of
   256 MB or 10% of the volume. A pack that cannot fit is refused before the first byte, with
   `OutOfSpace(neededBytes, availableBytes, rootId)` and state `NEEDS_SPACE`.
4. **A download that is running when the disk fills stops cleanly.** Free space is probed every 4 MB
   and `ENOSPC`/`No space left on device` is classified separately from network errors. The partial
   file and its resume state are deleted (they are the thing eating the last bytes, and the user's
   next move is to free space, not to keep a 400 MB fragment they cannot see), nothing is installed,
   and the index records `NEEDS_SPACE` with the size needed.
5. **The screen offers what can be freed.** `removableBytes()` lists installed packs that nothing
   depends on, largest first, so "free 700 MB by removing this reciter" is a real option instead of
   a dead end.
6. **Nothing is ever deleted automatically.** The module will not remove a pack to make room. A pack
   that is removed never breaks a feature: the bundled copy takes over, or the feature degrades to
   "download this to use it".

## 6. Bundled content that is also a pack

A pack with a `bundled` block resolves to the APK copy until a pack is installed, then to the pack,
then back to the APK copy if the pack is removed. When the catalog has a newer version than the
bundle, the state is `UPDATE_AVAILABLE` and the old copy stays readable: nothing a user is in the
middle of reading ever disappears because an update exists. SQLite packs are copied out of the APK
once into `bundled-cache/` (SQLite cannot open an asset), keyed by pack id and version so a new APK
never uses a stale copy.

## 7. Wiring it into the app (3 places)

1. `Application.onCreate`: `packs = AndroidPacks.create(this).also { it.start() }`.
2. Any feature that reads heavy content: replace its file/asset lookup with `packs.resolve(id)`.
   The existing bundled readers keep working through `ContentHandle.Available.source == BUNDLED`,
   including `PackContent.open(...)` and `PackContent.seekableFile(...)`.
3. One download screen: `packs.catalog()` for the list, `packs.plan(id)` for the card,
   `packs.install(plan, consent) { packId, progress -> }` for the button, `packs.remove(id)` for
   delete. A download that must survive the app being closed is a foreground service the app owns;
   the transfer itself resumes correctly either way.

**Done (18 Dec 2026).** The three places are wired:

1. `DaftariApp.onCreate` starts `Packs.boot(app)` on the existing background thread, wrapped in
   try/catch + `CrashGuard.log`, before the `quran.db` preload.
2. Features ask `com.daftari.app.data.Packs.source(ctx, packId, bundledAssetPath, relative)` and get
   `Installed(file)` · `Bundled(assetPath)` · `Missing(state, reason)`. The reader passes its own
   asset path, so a missing or broken catalog degrades to the old asset read instead of breaking the
   app. Converted: `quran/QuranDb.kt`, `library/SearchAll.kt`, `library/LibraryBoot.kt`,
   `mushaf/core/IntegrityCheck.kt` (plus the home screen's "verse of the day" message).
3. `DownloadsCenter` uses the single booted manager, shows a download prompt card, and hides the
   download size for packs that cannot be downloaded.

The catalog asset (`assets/packs/catalog.json`) must be present. It is real now: twelve packs, each one derived from an `assets.open(...)` the code actually performs, with the asset path it covers in `meta.assets` and the reader in `meta.readers`. All twelve are `artifactPending` because the content is still produced at build time and no artifact has been published; the APK copies are declared as `bundled`, so every screen keeps working and `DownloadsCenter` says "not published" instead of offering a download that would 404.

To publish a pack: upload its zip, then in its catalog entry set `sizeBytes`, `installedBytes`, `files[]` (path · size · sha256), `checksum` (tree digest), `artifactSha256` (the zip's own hash), `baseUrl`, bump `version`, and remove `artifactPending`. The entry then becomes downloadable with no code change.

## 8. What is verified, and what is not

Verified here, on the JVM with the real compiler: 93 checks covering manifest and catalog
validation, tree digests, install and verify, kill-and-resume (including a server that ignores
`Range`), metered pause and consent, out of space before and during a download, checksum rejection,
index persistence and recovery from a corrupt index and from a read-only index directory, bundled
fallback and update states, dependency-blocked removal, reconcile (adopt, drop, orphan), and
incompatible packs. `ALL GREEN`, exit code 0.

Not verified: `AndroidPacks.kt` has not been compiled, because this environment has no `android.jar`
and no Gradle. It uses `getExternalFilesDirs`, `noBackupFilesDir`, `isActiveNetworkMetered` and
`StatFs` and needs one compile against the app's SDK. Nothing has run on a device: the 1.5-2.5 GB
figures are arithmetic, not measured transfer times.
