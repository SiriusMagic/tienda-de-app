package com.zirakusa.tienda

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.core.content.edit
import com.zirakusa.tienda.data.AllowedHost
import com.zirakusa.tienda.data.ApkCheck
import com.zirakusa.tienda.data.Catalog
import com.zirakusa.tienda.data.CatalogApp
import com.zirakusa.tienda.data.CatalogException
import com.zirakusa.tienda.data.CatalogParser
import com.zirakusa.tienda.data.Installed
import com.zirakusa.tienda.data.Patches
import com.zirakusa.tienda.data.Problem
import com.zirakusa.tienda.data.Sources
import com.zirakusa.tienda.ui.Engine
import com.zirakusa.tienda.ui.Failure
import com.zirakusa.tienda.ui.Phase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * The real [Engine]: catalog and APKs through [Net], the checks of [ApkCheck] with [Platform], and [Installer].
 * Every downloaded APK is deleted afterwards, installed or not.
 */
class AndroidEngine(
    private val context: Context,
    private val start: (Intent) -> Unit,
    private val net: Net = Net(),
) : Engine {
    private val platform = Platform(context)
    private val prefs = context.getSharedPreferences("tienda", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private val apks get() = File(context.cacheDir, "apks").apply { mkdirs() }
    private val icons get() = File(context.cacheDir, "icons").apply { mkdirs() }
    private val shots get() = File(context.cacheDir, "shots").apply { mkdirs() }
    private val videos get() = File(context.cacheDir, "videos").apply { mkdirs() }

    /** Leftovers of an install that was cut short (Tienda updating itself restarts the app). */
    fun cleanUp() { apks.listFiles()?.forEach { it.delete() } }

    override fun cachedCatalog(): Catalog? =
        prefs.getString("catalog", null)?.let { runCatching { CatalogParser.parse(it) }.getOrNull() }

    override suspend fun catalog(): Catalog = withContext(Dispatchers.IO) {
        var last: Exception = IOException("no catalog")
        for (url in Sources.catalogUrls) {
            try {
                val text = net.text(url, CatalogParser.MAX_BYTES)
                val catalog = CatalogParser.parse(text)
                prefs.edit { putString("catalog", text) }
                return@withContext catalog
            } catch (e: CatalogException) { last = e } catch (e: IOException) { if (last !is CatalogException) last = e }
        }
        throw last
    }

    override fun installed(packageName: String): Installed? = platform.installed(packageName)
    override fun canInstall() = platform.canInstall()
    override fun allowInstalls() = start(platform.allowInstallsIntent())
    override fun open(packageName: String) { platform.launchIntent(packageName)?.let(start) }
    override fun onUnmeteredNetwork(): Boolean = platform.onUnmeteredNetwork()
    override fun ownFingerprint(): String? = platform.ownCertificates().singleOrNull()
    override fun uninstall(packageName: String) = start(platform.uninstallIntent(packageName))

    /**
     * The installed app's own icon; but while a newer version waits (or the app isn't installed), the catalog's icon of
     * that version, so an app whose new version has a new icon already shows it in its «Actualizar» row.
     */
    override suspend fun icon(app: CatalogApp): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        val waiting = installed(app.packageName)?.let { it.versionCode < app.versionCode } ?: true
        (if (waiting) null else platform.icon(app.packageName, ICON_PX)) ?: catalogIcon(app) ?: platform.icon(app.packageName, ICON_PX)
    }

    private fun catalogIcon(app: CatalogApp): android.graphics.Bitmap? =
        app.icon?.let { url ->
            val file = File(icons, "${app.id}-${app.versionCode}.png")
            if (!file.exists()) {
                icons.listFiles { f -> f.name.startsWith("${app.id}-") }?.forEach { it.delete() }   // older versions' icons
                runCatching { Sources.candidates(url).firstNotNullOf { u -> runCatching { net.download(u, file, ICON_BYTES) {} ; u }.getOrNull() } }
                    .onFailure { file.delete() }
            }
            if (file.exists()) android.graphics.BitmapFactory.decodeFile(file.path) else null
        }

    override fun device() = com.zirakusa.tienda.data.Device(android.os.Build.VERSION.SDK_INT, android.os.Build.SUPPORTED_ABIS.toList(),
        com.zirakusa.tienda.data.Device.name(android.os.Build.MANUFACTURER, android.os.Build.MODEL))

    /** Screenshots are kept by URL (a new picture has a new name in the app's repo) and decoded at about the screen's width. */
    override suspend fun screenshot(url: String): android.graphics.Bitmap? = withContext(Dispatchers.IO) {
        if (!AllowedHost.allowed(url)) return@withContext null
        val name = java.security.MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(32)
        val file = File(shots, name)
        if (!file.exists()) runCatching { Sources.candidates(url).firstNotNullOf { u -> runCatching { net.download(u, file, SHOT_BYTES) {}; u }.getOrNull() } }
            .onFailure { file.delete() }
        if (!file.exists()) return@withContext null
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= SHOT_PX) sample *= 2
        android.graphics.BitmapFactory.decodeFile(file.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
            ?: run { file.delete(); null }
    }

    override suspend fun video(url: String): File? = withContext(Dispatchers.IO) {
        if (!AllowedHost.allowed(url) || !url.lowercase().endsWith(".mp4")) return@withContext null
        val name = java.security.MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(32)
        // One video in the cache at a time: the last one watched.
        val file = File(videos, "$name.mp4")
        videos.listFiles()?.filter { it != file }?.forEach { it.delete() }
        if (!file.exists()) runCatching { Sources.candidates(url).firstNotNullOf { u -> runCatching { net.download(u, file, VIDEO_BYTES) {}; u }.getOrNull() } }
            .onFailure { file.delete() }
        file.takeIf { it.exists() && it.length() > 0 }
    }

    override suspend fun install(app: CatalogApp, onJob: (Phase, Float, Long) -> Unit): Failure? {
        if (!platform.canInstall()) return Failure(Problem.NOT_ALLOWED)
        val file = File(apks, "${app.id}.apk")
        try {
            if (!update(app, file, onJob)) download(app.apk, ApkCheck.MAX_BYTES, file) { p -> onJob(Phase.DOWNLOADING, p, app.size) }?.let { return it }
            post { onJob(Phase.VERIFYING, 1f, app.size) }
            val problem = withContext(Dispatchers.IO) {
                ApkCheck.verify(platform.archiveFacts(file), app, platform.ownCertificates())
            }
            if (problem != null) return Failure(problem)
            post { onJob(Phase.INSTALLING, 1f, app.size) }
            return Installer(context).install(file, app.packageName, platform.installedByTienda(app.packageName), start)
        } finally {
            file.delete()
        }
    }

    /** Only what changed: true when [file] is, byte for byte, the new APK. False for any reason = download it whole. */
    private suspend fun update(app: CatalogApp, file: File, onJob: (Phase, Float, Long) -> Unit): Boolean {
        val installed = platform.installedApk(app.packageName)
        val patch = withContext(Dispatchers.IO) { Patches.find(app, installed) } ?: return false
        val small = File(apks, "${app.id}.parche")
        return try {
            download(patch.url, patch.size, small) { p -> onJob(Phase.DOWNLOADING, p, patch.size) } == null && installed != null && run {
                post { onJob(Phase.VERIFYING, 1f, patch.size) }   // rebuilding a big app takes a few seconds
                withContext(Dispatchers.IO) { Patches.apply(patch, installed, small, file) }
            }
        } finally { small.delete() }
    }

    private suspend fun download(address: String, max: Long, file: File, progress: (Float) -> Unit): Failure? =
        withContext(Dispatchers.IO) {
            var shown = -1
            var failure = Failure(Problem.NETWORK)
            for (url in Sources.candidates(address)) {
                try {
                    net.download(url, file, max) { p ->
                        if (!isActive) throw kotlinx.coroutines.CancellationException("Cancelar")   // stops reading at once
                        val percent = (p * 100).toInt()
                        if (percent != shown) { shown = percent; post { progress(p.coerceAtLeast(0f)) } }
                    }
                    // raw gives only the pointer for a file kept with Git LFS: try the next address (media).
                    if (Sources.isLfsPointer(head(file))) { failure = Failure(Problem.NOT_FOUND); continue }
                    return@withContext null
                } catch (_: BlockedHost) { return@withContext Failure(Problem.BAD_HOST)
                } catch (_: TooBig) { return@withContext Failure(Problem.TOO_BIG)
                } catch (_: NotFound) { failure = Failure(Problem.NOT_FOUND)
                } catch (e: IOException) { failure = Failure(Problem.NETWORK, e.message) }
            }
            failure
        }

    /** The first bytes of [file] (fewer if it is shorter). */
    private fun head(file: File): ByteArray {
        val bytes = ByteArray(64)
        val read = file.inputStream().use { it.read(bytes) }
        return bytes.copyOf(read.coerceAtLeast(0))
    }

    private fun post(block: () -> Unit) { main.post(block) }

    private companion object {
        const val ICON_PX = 144; const val ICON_BYTES = 512L * 1024
        const val SHOT_PX = 1080; const val SHOT_BYTES = 3L * 1024 * 1024
        const val VIDEO_BYTES = 12L * 1024 * 1024
    }
}
