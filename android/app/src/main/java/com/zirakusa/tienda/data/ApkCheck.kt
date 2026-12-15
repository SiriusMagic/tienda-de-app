package com.zirakusa.tienda.data

import java.security.MessageDigest

/** What Android read from a downloaded APK: package, versionCode and the SHA-256 of each signing certificate. */
data class ApkFacts(val packageName: String, val versionCode: Long, val certificates: Set<String>)

/** Why an APK may not be installed. Each one has its own clear message on screen. */
enum class Problem(val code: Int) {
    /** No connection or the server failed (HTTP error other than 404). */
    NETWORK(1301),
    /** A URL outside [AllowedHost] (also a redirect). */
    BAD_HOST(1302),
    /** Bigger than [ApkCheck.MAX_BYTES]. */
    TOO_BIG(1303),
    /** Android could not read the file as an APK, or its signature. */
    UNREADABLE(1304),
    WRONG_PACKAGE(1305),
    WRONG_VERSION(1306),
    /** Signed by someone else: never installed. */
    WRONG_SIGNATURE(1307),
    /** «Instalar apps desconocidas» is off for Tienda. */
    NOT_ALLOWED(1308),
    /** The catalog link has no APK there (404, or a Git LFS pointer instead of the file). */
    NOT_FOUND(1309),
    /** The user said no in Android's dialog. */
    CANCELLED(1310),
    /** Android refused (no space, incompatible…); its message is shown too. */
    INSTALL_FAILED(1311),
}

object ApkCheck {
    const val MAX_BYTES = 300L * 1024 * 1024

    /**
     * The APK must be exactly the catalog's [app] (same package and versionCode) and be signed with exactly Tienda's own
     * certificates [own]. Returns null when everything matches, or the first [Problem].
     */
    fun verify(facts: ApkFacts?, app: CatalogApp, own: Set<String>): Problem? = when {
        facts == null -> Problem.UNREADABLE
        facts.packageName != app.packageName -> Problem.WRONG_PACKAGE
        facts.versionCode != app.versionCode -> Problem.WRONG_VERSION
        own.isEmpty() || facts.certificates.isEmpty() -> Problem.UNREADABLE
        facts.certificates != own -> Problem.WRONG_SIGNATURE
        else -> null
    }

    /**
     * «Reintentar» on a failed install only where trying again can help: the connection, the person's «No» in Android's
     * dialog, or Android refusing for a reason that may pass (no space). A wrong file or signature stays wrong.
     */
    fun retryHelps(problem: Problem) = problem == Problem.NETWORK || problem == Problem.CANCELLED || problem == Problem.INSTALL_FAILED

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
