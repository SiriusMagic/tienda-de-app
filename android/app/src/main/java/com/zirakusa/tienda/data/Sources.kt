package com.zirakusa.tienda.data

import java.net.URI

/**
 * The only places Tienda may talk to, over https: [RAW] (plain files) and [MEDIA] (the real content of files kept with
 * Git LFS, which raw serves only as a pointer). Both are GitHub's own. Every URL (catalog, APKs, redirects) passes
 * through [allowed] before a request goes out; anything else is refused.
 */
object AllowedHost {
    const val RAW = "raw.githubusercontent.com"
    const val MEDIA = "media.githubusercontent.com"
    val HOSTS = setOf(RAW, MEDIA)

    fun allowed(url: String): Boolean {
        if (url.length > 2048 || url.any { it.isWhitespace() || it.code < 0x20 }) return false
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.isAbsolute && !uri.isOpaque &&
            uri.scheme.equals("https", ignoreCase = true) &&
            uri.rawUserInfo == null &&
            uri.host?.lowercase() in HOSTS &&
            (uri.port == -1 || uri.port == 443) &&
            uri.rawPath.orEmpty().startsWith("/") && !uri.rawPath.contains("/../") && uri.rawPath.length > 1
    }
}

/**
 * Where the catalog lives. [BASE] is the one constant: the family's GitHub account on [AllowedHost.RAW]. The repo was
 * renamed from Contactos-mcp to tienda-de-app, so the new name is tried first and the old one second.
 */
object Sources {
    const val BASE = "https://raw.githubusercontent.com/SiriusMagic/"
    /** Tienda's own repo: its new name first, then the old one. */
    val REPOS = listOf("tienda-de-app", "Contactos-mcp")
    const val BRANCH = "main"
    const val CATALOG = "catalog.json"

    val catalogUrls: List<String> get() = REPOS.map { "$BASE$it/$BRANCH/$CATALOG" }

    /**
     * The URLs to try for [url], in order. A file of Tienda's own repo (under either name) is tried under the new name
     * first, then the old one; any other URL is tried as it is. A raw URL is then tried again through [MEDIA_BASE], in
     * case raw only gives the Git LFS pointer (that is how Store 0.5.0 failed with «no es un APK válido»).
     */
    fun candidates(url: String): List<String> {
        if (!url.startsWith(BASE)) return listOf(url)
        val repo = REPOS.firstOrNull { url.startsWith("$BASE$it/", ignoreCase = true) }
        val raws = if (repo == null) listOf(url) else url.substring(BASE.length + repo.length).let { rest -> REPOS.map { "$BASE$it$rest" } }
        return raws + raws.map { MEDIA_BASE + it.substring(BASE.length) }
    }

    /** The same file through [AllowedHost.MEDIA]: what raw serves as a 132-byte pointer when Git LFS keeps the file. */
    const val MEDIA_BASE = "https://media.githubusercontent.com/media/SiriusMagic/"

    /** True when [head] (the first bytes of a download) is a Git LFS pointer instead of the real file. */
    fun isLfsPointer(head: ByteArray): Boolean = head.decodeToString().startsWith(LFS_POINTER)

    private const val LFS_POINTER = "version https://git-lfs.github.com/spec/"
}
