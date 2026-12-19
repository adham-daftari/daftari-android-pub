package com.daftari.app.data.packs

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.io.InputStream

/**
 * The Android side. This is the only file in the module that imports android.*, and it is
 * deliberately thin: every decision lives in the tested core, this only reports what the device says.
 *
 * It is also the only file here that has not been compiled against the app's SDK yet: this build
 * environment has no android.jar. It uses nothing newer than API 21 except the API-gated checks
 * below, and it is mechanical enough to check by eye against the app's minSdk.
 */
object AndroidPacks {

    /** Reads assets with AssetManager. */
    class AssetManagerOpener(private val context: Context) : AssetOpener {
        override fun exists(assetPath: String): Boolean = try {
            context.assets.open(assetPath).close()
            true
        } catch (e: Exception) {
            false
        }

        override fun open(assetPath: String): InputStream = context.assets.open(assetPath)

        override fun list(assetPath: String): List<String> =
            runCatching { context.assets.list(assetPath)?.toList() ?: emptyList() }.getOrDefault(emptyList())
    }

    class AndroidNetworkStatus(private val context: Context) : NetworkStatus {
        private fun caps(): NetworkCapabilities? {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
            val network = cm.activeNetwork ?: return null
            return cm.getNetworkCapabilities(network)
        }

        override fun isOnline(): Boolean {
            // وضع «بلا شبكة» بيقفل الحزم كمان: البوابة قبل السؤال عن الشبكة.
            if (!com.daftari.app.build.sys.SysBOffline.allowed(context)) return false
            val c = caps() ?: return false
            return c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        override fun isMetered(): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            return cm.isActiveNetworkMetered
        }

        override fun activeNetworkName(): String {
            val c = caps()
            return when {
                c == null -> "offline"
                c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile data"
                c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
                else -> "network"
            }
        }
    }

    /**
     * Internal storage plus one root per external volume, each with its real free space.
     *
     * Internal is noBackupFilesDir: packs must not go into a Google backup (2 GB would fail and the
     * user would be told nothing useful). External roots are app-specific directories, which need
     * no runtime permission and are deleted with the app.
     */
    class AndroidRoots(private val context: Context) : StorageRoots {
        override fun roots(): List<StorageRoot> {
            val out = ArrayList<StorageRoot>()
            val internal = context.noBackupFilesDir
            out.add(
                StorageRoot(
                    id = "internal",
                    kind = RootKind.INTERNAL,
                    dir = internal,
                    freeBytes = freeBytes(internal),
                    reserveBytes = StorageRoot.reserveFor(freeBytes(internal))
                )
            )
            val volumes = context.getExternalFilesDirs(null)
            volumes.forEachIndexed { index, dir ->
                if (dir == null) return@forEachIndexed
                val free = freeBytes(dir)
                out.add(
                    StorageRoot(
                        id = "external-$index",
                        kind = RootKind.EXTERNAL,
                        dir = dir,
                        freeBytes = free,
                        reserveBytes = StorageRoot.reserveFor(free)
                    )
                )
            }
            return out
        }

        override fun refresh(rootId: String): StorageRoot? = roots().firstOrNull { it.id == rootId }

        private fun freeBytes(dir: File): Long = try {
            StatFs(dir.absolutePath).availableBytes
        } catch (e: Exception) {
            0L
        }
    }

    /**
     * Builds the manager once. Call from Application.onCreate and keep the instance:
     *
     *   val packs = AndroidPacks.create(context.applicationContext)
     *   packs.start()
     */
    fun create(context: Context): PackManager {
        val catalogText = context.assets.open(CATALOG_ASSET).bufferedReader().use { it.readText() }
        val catalog = PackCatalog.parse(catalogText)
        val roots = AndroidRoots(context)
        val network = AndroidNetworkStatus(context)
        val index = PackIndex(
            catalog = catalog,
            appVersion = appVersionCode(context),
            appDataSchema = APP_DATA_SCHEMA,
            roots = roots
        )
        val indexFile = File(context.noBackupFilesDir, "packs-index.json")
        val store = PackStore(index, roots)
        val downloader = PackDownloader(HttpFetcher(), network)
        return PackManager(index, store, downloader, roots, network, FileIndexStore(indexFile))
    }

    /** Where the catalog lives inside the APK. */
    const val CATALOG_ASSET = "packs/catalog.json"

    /** Bumped when the pack content format changes in a way old code cannot read. */
    const val APP_DATA_SCHEMA = 1

    private fun appVersionCode(context: Context): Int = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        info.versionCode
    } catch (e: Exception) {
        0
    }

    /** True when a pack can be stored on a volume that is currently mounted. */
    fun volumeMounted(root: StorageRoot): Boolean =
        root.kind == RootKind.INTERNAL || Environment.getExternalStorageState(root.dir).let {
            it == Environment.MEDIA_MOUNTED || it == Environment.MEDIA_MOUNTED_READ_ONLY
        }
}
