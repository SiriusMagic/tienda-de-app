package com.zirakusa.tienda.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zirakusa.tienda.data.ApkCheck
import com.zirakusa.tienda.data.AppRow
import com.zirakusa.tienda.data.Catalog
import com.zirakusa.tienda.data.CatalogApp
import com.zirakusa.tienda.data.CatalogException
import com.zirakusa.tienda.data.Installed
import com.zirakusa.tienda.data.Problem
import com.zirakusa.tienda.data.RowState
import com.zirakusa.tienda.data.SettingsRules
import com.zirakusa.tienda.data.StoreSettings
import com.zirakusa.tienda.data.MapValues
import com.zirakusa.tienda.data.ThemeChoice
import com.zirakusa.tienda.data.UpdateAll
import com.zirakusa.tienda.data.Versions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What an install is doing right now. [progress] is 0..1 while downloading. */
enum class Phase { DOWNLOADING, VERIFYING, INSTALLING }

/** [size]: the bytes this download really brings (the whole APK, or only what changed); 0 = unknown. */
data class Job(val packageName: String, val phase: Phase, val progress: Float = 0f, val size: Long = 0)

/** An install that did not happen: which app, why, and Android's own words when it refused. */
data class Failure(val problem: Problem, val detail: String? = null)

data class FailedApp(val name: String, val failure: Failure, val packageName: String = "")

enum class CatalogError { NETWORK, INVALID }

enum class Page { APPS, SETTINGS }

/** Everything Tienda does outside the screen: the network, PackageManager and PackageInstaller (fakes in the tests). */
interface Engine {
    /** The last catalog that loaded, so the list shows at once (also without internet). */
    fun cachedCatalog(): Catalog?
    /** Downloads catalog.json; throws [CatalogException] when it is not valid, any other exception when offline. */
    suspend fun catalog(): Catalog
    fun installed(packageName: String): Installed?
    /** «Instalar apps desconocidas» is allowed for Tienda. */
    fun canInstall(): Boolean
    /** Opens Android's «Instalar apps desconocidas» page for Tienda. */
    fun allowInstalls()
    /** Downloads, verifies and installs [app]; null when it was installed. When the catalog has a patch for what is
     * installed, only what changed is downloaded. [onJob] gets phase, progress and bytes to download, on the main thread. */
    suspend fun install(app: CatalogApp, onJob: (Phase, Float, Long) -> Unit): Failure?
    /** Opens an installed app (only ever after a tap of the user). */
    fun open(packageName: String)
    /** The phone is on Wi‑Fi or another network that does not spend mobile data. */
    fun onUnmeteredNetwork(): Boolean
    /** SHA-256 of Tienda's own signing certificate, in hex (for Ajustes › Acerca de). */
    fun ownFingerprint(): String?
    /** The app's icon: the installed one, else the catalog's PNG (kept in the cache); null = show the initial. */
    suspend fun icon(app: CatalogApp): android.graphics.Bitmap?
    /** One of an app's screenshots (a [CatalogApp.screenshots] URL), kept in the cache and scaled down; null = not loaded. */
    suspend fun screenshot(url: String): android.graphics.Bitmap?
    /** An app's preview video (its [CatalogApp.video] URL) downloaded to the cache through [com.zirakusa.tienda.Net]; null = failed. */
    suspend fun video(url: String): java.io.File? = null
    /** This phone's Android version and CPU, for «Compatibilidad para este dispositivo». */
    fun device(): com.zirakusa.tienda.data.Device
    /** Android's «¿Desinstalar?» for [packageName] (only ever after a tap; the person confirms in Android's dialog). */
    fun uninstall(packageName: String)
}

/** The only owner of the screen's state. The screens paint it and call these functions; nothing else changes it. */
class StoreState(private val engine: Engine, private val scope: CoroutineScope, val selfPackage: String,
    private val settings: StoreSettings = StoreSettings(MapValues()), private val now: () -> Long = System::currentTimeMillis) {
    /** When the catalog was last read from GitHub (0: never in this run). */
    private var fetchedAt = 0L
    var page by mutableStateOf(Page.APPS)
    var theme by mutableStateOf(settings.theme); private set
    var wifiOnly by mutableStateOf(settings.wifiOnly); private set
    var showNotInstalled by mutableStateOf(settings.showNotInstalled); private set
    var checkOnOpen by mutableStateOf(settings.checkOnOpen); private set
    /** An install was asked for with «Solo con Wi‑Fi» on and no Wi‑Fi: the notice says so. */
    var wifiNeeded by mutableStateOf(false)
    var rows by mutableStateOf<List<AppRow>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var catalogError by mutableStateOf<CatalogError?>(null); private set
    var job by mutableStateOf<Job?>(null); private set
    /** Packages still waiting in «Actualizar todo». */
    var queue by mutableStateOf<List<String>>(emptyList()); private set
    var failure by mutableStateOf<FailedApp?>(null)
    /** The package whose notes are open (tap on a row). */
    var expanded by mutableStateOf<String?>(null)
    /** The screenshot open full screen (an app's page, like Google Play's); null = none. */
    var gallery by mutableStateOf<Gallery?>(null); private set
    /** The app whose «Acerca de esta app» page is open (its package); null = the list. */
    var about by mutableStateOf<String?>(null); private set
    val aboutRow: AppRow? get() = about?.let { pkg -> rows.firstOrNull { it.app.packageName == pkg } }
    val device by lazy { engine.device() }
    var canInstall by mutableStateOf(true); private set
    private var catalog: Catalog? = null
    /** The phone was offline last time [connection] was told: coming back reads the catalog again if it failed. */
    private var wasOffline = false
    /** The «Instalar / Actualizar todo» running now (Cancelar stops it while it downloads). */
    private var running: kotlinx.coroutines.Job? = null

    /** The rows the list shows (Ajustes › «Mostrar no instaladas»). */
    val visibleRows get() = SettingsRules.visible(rows, showNotInstalled)
    val busy get() = job != null || queue.isNotEmpty()
    val updates get() = rows.count { it.state == RowState.UPDATE }

    fun start() {
        engine.cachedCatalog()?.let { catalog = it }
        recheck()
        if (checkOnOpen || catalog == null) refresh()
    }

    /**
     * Coming back to Store (it may have stayed open in the background for hours): what is installed again, and the
     * catalog too when «Buscar al abrir» is on and it is older than [STALE_MS], so new versions show without a pull.
     */
    fun resumed() {
        recheck()
        if (checkOnOpen && now() - fetchedAt > STALE_MS) refresh()
    }

    /** After coming back to the app (an install, Settings): reads again what is installed and the permission. */
    fun recheck() {
        canInstall = engine.canInstall()
        catalog?.let { c -> rows = Versions.rows(c, engine::installed) }
    }

    fun refresh() {
        if (loading) return
        loading = true
        scope.launch {
            try {
                catalog = engine.catalog()
                fetchedAt = now()
                catalogError = null
                recheck()
            } catch (_: CatalogException) {
                catalogError = CatalogError.INVALID
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                catalogError = CatalogError.NETWORK
            } finally {
                loading = false
            }
        }
    }

    /**
     * The phone's connection changed (the screen tells, from Android). Back online after being offline, a catalog that
     * failed for lack of network is read again, as «Sin conexión» promises. Installs never start alone.
     */
    fun connection(online: Boolean) {
        if (online && wasOffline && catalogError == CatalogError.NETWORK) refresh()
        wasOffline = !online
    }

    /** «Reintentar» on a failed install, only where it can help ([ApkCheck.retryHelps]); the person tapped it. */
    val canRetry get() = failure?.let { it.packageName.isNotEmpty() && ApkCheck.retryHelps(it.failure.problem) } == true

    fun retry() {
        val failed = failure?.takeIf { canRetry } ?: return
        val row = rows.firstOrNull { it.app.packageName == failed.packageName && it.state != RowState.UP_TO_DATE } ?: return
        install(listOf(row.app))
    }

    fun toggleNotes(row: AppRow) { expanded = if (expanded == row.app.packageName) null else row.app.packageName }

    /** The row's button: «Instalar» / «Actualizar» install, «Abrir» opens. */
    fun act(row: AppRow) = when (row.state) {
        RowState.UP_TO_DATE -> engine.open(row.app.packageName)
        else -> install(listOf(row.app))
    }

    fun updateAll() = install(UpdateAll.order(rows, selfPackage))

    fun changeTheme(next: ThemeChoice) { theme = next; settings.theme = next }
    fun changeWifiOnly(on: Boolean) { wifiOnly = on; settings.wifiOnly = on; if (!on) wifiNeeded = false }
    fun changeShowNotInstalled(on: Boolean) { showNotInstalled = on; settings.showNotInstalled = on }
    fun changeCheckOnOpen(on: Boolean) { checkOnOpen = on; settings.checkOnOpen = on }

    /** Ajustes › Acerca de: Tienda's version and its signature, as «34:B8:…». */
    val version: String? get() = engine.installed(selfPackage)?.versionName
    val fingerprint: String? get() = SettingsRules.fingerprint(engine.ownFingerprint())

    fun allowInstalls() = engine.allowInstalls()

    suspend fun icon(app: CatalogApp) = engine.icon(app)
    suspend fun screenshot(url: String) = engine.screenshot(url)

    /** A tap on a screenshot opens it full screen; the viewer swipes between them and closes with Atrás or ✕. */
    fun openScreenshot(row: AppRow, index: Int) {
        if (index in row.app.screenshots.indices) gallery = Gallery(row.app.packageName, row.app.screenshots, index)
    }
    fun closeScreenshot() { gallery = null }

    /** The preview video open full screen: its file once downloaded ([Clip.file] null while it loads or when it failed). */
    var clip by mutableStateOf<Clip?>(null); private set

    fun openVideo(row: AppRow) {
        val url = row.app.video ?: return
        val opened = Clip(url, null, loading = true)
        clip = opened
        scope.launch {
            val file = runCatching { engine.video(url) }.getOrNull()
            if (clip === opened) clip = Clip(url, file, loading = false)
        }
    }

    fun closeVideo() { clip = null }

    /** «Acerca de esta app →» opens the app's whole page; Atrás goes back to the list. */
    fun openAbout(row: AppRow) { about = row.app.packageName }
    fun closeAbout() { about = null; gallery = null; clip = null }

    /** «Desinstalar» in a row's details (never Store itself, never while installing). */
    fun uninstall(row: AppRow) { if (!busy && row.installed != null && row.app.packageName != selfPackage) engine.uninstall(row.app.packageName) }

    /** «Cancelar»: stops the download and the apps still waiting; an install already handed to Android is not stopped. */
    fun cancel() { if (job?.phase == Phase.DOWNLOADING || queue.isNotEmpty()) running?.cancel() }

    private fun install(apps: List<CatalogApp>) {
        if (busy || apps.isEmpty()) return
        if (!engine.canInstall()) { canInstall = false; return }
        if (wifiOnly && !engine.onUnmeteredNetwork()) { wifiNeeded = true; return }
        wifiNeeded = false
        failure = null
        queue = apps.map { it.packageName }
        running = scope.launch {
            try {
                for (app in apps) {
                    queue = queue - app.packageName
                    job = Job(app.packageName, Phase.DOWNLOADING)
                    val failed = engine.install(app) { phase, p, size -> job = Job(app.packageName, phase, p, size) }
                    if (failed != null) {
                        if (failed.problem == Problem.NOT_ALLOWED) { canInstall = false; queue = emptyList(); break }
                        failure = FailedApp(app.name, failed, app.packageName)
                    }
                    recheck()
                }
            } finally {
                job = null
                queue = emptyList()
                running = null
            }
        }
    }

    companion object {
        /** A catalog older than this is read again when Store comes back to the front. */
        const val STALE_MS = 5 * 60_000L
    }
}

/** The preview video full screen: [file] when it is downloaded; [loading] while it comes. */
data class Clip(val url: String, val file: java.io.File?, val loading: Boolean)

/** The full-screen screenshots of one app, opened at [index]. */
data class Gallery(val packageName: String, val screenshots: List<String>, val index: Int)
