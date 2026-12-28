package com.zirakusa.tienda.data

import java.io.File

/** The Rust engine (android/motor): rebuilds an APK from the installed one and a patch. No network, no decisions. */
object Motor {
    private val ready = runCatching { System.loadLibrary("tienda_motor") }.isSuccess

    @JvmStatic private external fun aplica(viejo: ByteArray, parche: ByteArray, suelto: ByteArray, nuevo: ByteArray, tope: Long): ByteArray?

    /** Null when [new] was written; otherwise why not. [work] is a scratch file, deleted at the end; [max] limits [new]. */
    fun aplica(old: File, patch: File, work: File, new: File, max: Long): String? {
        if (!ready) return "no engine"
        fun path(f: File) = f.absolutePath.toByteArray()
        return try { aplica(path(old), path(patch), path(work), path(new), max)?.decodeToString() } catch (e: UnsatisfiedLinkError) { e.message ?: "no engine" }
    }
}
