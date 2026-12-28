package com.zirakusa.tienda.data

import java.io.File
import java.security.MessageDigest

/**
 * What turns the APK with SHA-256 [from] (the one on the phone) into the catalog's version: a small file at [url], of
 * [size] bytes. [sha256] is the whole new APK, so what comes out is either exactly that file or is thrown away.
 */
data class Patch(val from: String, val url: String, val size: Long, val sha256: String)

/**
 * Updates that download only what changed. A patch never decides anything: the rebuilt APK goes through the same
 * [ApkCheck.verify] as a downloaded one, and whatever goes wrong here ends in the whole download, as always.
 */
object Patches {
    /** Bigger than this isn't worth it: the whole APK is as good. */
    const val MAX_BYTES = 100L * 1024 * 1024

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256"); val buffer = ByteArray(64 * 1024)
        file.inputStream().use { while (true) { val n = it.read(buffer); if (n < 0) break; digest.update(buffer, 0, n) } }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** The patch of [app] for the APK that is [installed] now, or null (another version, another file, none in the catalog). */
    fun find(app: CatalogApp, installed: File?): Patch? {
        if (app.patches.isEmpty() || installed == null) return null
        val sha = runCatching { sha256(installed) }.getOrNull() ?: return null
        return app.patches.firstOrNull { it.from == sha }
    }

    /** Rebuilds the new APK in [target]; false (and no [target]) unless it is byte for byte the one [patch] promises. */
    fun apply(patch: Patch, installed: File, file: File, target: File): Boolean {
        val work = File(target.path + ".work")
        val ok = Motor.aplica(installed, file, work, target, ApkCheck.MAX_BYTES) == null && runCatching { sha256(target) }.getOrNull() == patch.sha256
        if (!ok) target.delete()
        return ok
    }
}
