package com.zirakusa.tienda.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * One app of catalog.json. [color] is 0xRRGGBB (behind the initial while there is no icon). Optional: [size] of the APK in
 * bytes (0 = unknown), [category] («Herramientas»…) and [icon], a PNG on [AllowedHost] (null = the initial).
 * The app page (like Google Play's): [screenshots] (pictures on [AllowedHost], the same ones F-Droid shows, from the app's
 * fastlane folder), [summary] and [description] («Acerca de esta app»), [minSdk] (0 = unknown), [updated] («YYYY-MM-DD»,
 * empty = unknown) and [license] (an SPDX id such as «Apache-2.0», empty = unknown). «Acerca de esta app» adds [tags]
 * (chips), [offeredBy], [released] (first release, «YYYY-MM-DD»), [permissions] (the manifest's uses-permission names),
 * [abis] (native code; empty = runs on any) and [safety] (what leaves the phone; null = the catalog doesn't say).
 */
data class CatalogApp(
    val id: String,
    val name: String,
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val apk: String,
    val notes: String,
    val color: Int,
    val size: Long = 0,
    val category: String = "",
    val icon: String? = null,
    val screenshots: List<String> = emptyList(),
    val summary: String = "",
    val description: String = "",
    val minSdk: Int = 0,
    val updated: String = "",
    val license: String = "",
    val tags: List<String> = emptyList(),
    val offeredBy: String = "",
    val released: String = "",
    val permissions: List<String> = emptyList(),
    val abis: List<String> = emptyList(),
    val safety: DataSafety? = null,
    val rating: AgeRating? = null,
    /** A short preview video (MP4 on [AllowedHost], from the app's store/preview.mp4); null = none. */
    val video: String? = null,
    /** Small files that turn an older APK into this one (only what changed); empty = always the whole APK. */
    val patches: List<Patch> = emptyList(),
)

/** The developer's own age rating (no rating body reviews it): [age] is 3, 10, 13 or 17, [reason] a short line. */
data class AgeRating(val age: Int, val reason: String) {
    companion object { val AGES = setOf(3, 10, 13, 17) }
}

/**
 * «Seguridad de los datos», written by the developer in each app's repo: what the app [shared] (sends to others, in plain
 * words), what it [collected] (keeps on a server), and whether what it sends travels [encrypted] (null = sends nothing).
 */
data class DataSafety(val shared: List<String>, val collected: List<String>, val encrypted: Boolean?)

/** The apps that passed every check, and what was wrong with the ones left out (for the log of an agent, not the user). */
data class Catalog(val apps: List<CatalogApp>, val skipped: List<String> = emptyList())

class CatalogException(message: String) : Exception(message)

/**
 * Reads catalog.json. A file that is not a JSON object with an `apps` list is an error; a single bad entry (missing or
 * wrong field, an APK outside [AllowedHost], a repeated id or package) is left out and the rest still shows.
 */
object CatalogParser {
    const val FORMAT = 1
    private val ID = Regex("^[a-z0-9][a-z0-9-]{0,39}$")
    private val PACKAGE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")
    private val COLOR = Regex("^#[0-9A-Fa-f]{6}$")
    private val VERSION = Regex("^[0-9A-Za-z][0-9A-Za-z.+\\-]{0,31}$")
    const val MAX_BYTES = 512 * 1024
    private const val MAX_APPS = 200
    const val MAX_SCREENSHOTS = 8
    private val PICTURE = Regex("\\.(png|jpe?g|webp)$")
    private val DATE = Regex("^20[0-9]{2}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])$")
    private val PERMISSION = Regex("^[A-Za-z][A-Za-z0-9_.]{0,119}$")
    private val ABI = Regex("^(arm64-v8a|armeabi-v7a|armeabi|x86|x86_64|riscv64)$")
    private val SHA256 = Regex("^[0-9a-f]{64}$")
    private const val MAX_PATCHES = 4
    private val LICENSE = Regex("^[A-Za-z0-9.+\\-]{1,40}$")

    fun parse(text: String): Catalog {
        if (text.length > MAX_BYTES) throw CatalogException("catalog too big")
        val root = try { JSONObject(text) } catch (_: JSONException) { throw CatalogException("not a JSON object") }
        val format = root.optInt("format", FORMAT)
        if (format > FORMAT) throw CatalogException("format $format is newer than $FORMAT")
        val list: JSONArray = root.optJSONArray("apps") ?: throw CatalogException("no apps list")
        val apps = mutableListOf<CatalogApp>()
        val skipped = mutableListOf<String>()
        for (i in 0 until minOf(list.length(), MAX_APPS)) {
            val item = list.optJSONObject(i)
            if (item == null) { skipped += "#$i: not an object"; continue }
            val app = runCatching { entry(item) }.getOrElse { skipped += "#$i: ${it.message}"; continue }
            when {
                apps.any { it.id == app.id } -> skipped += "#$i: repeated id ${app.id}"
                apps.any { it.packageName == app.packageName } -> skipped += "#$i: repeated package ${app.packageName}"
                else -> apps += app
            }
        }
        return Catalog(apps, skipped)
    }

    private fun entry(o: JSONObject): CatalogApp {
        fun text(key: String): String {
            val v = o.opt(key)
            require(v is String && v.isNotBlank()) { "missing $key" }
            return v.trim()
        }
        val id = text("id").also { require(ID.matches(it)) { "bad id" } }
        val name = text("name").also { require(it.length <= 40) { "name too long" } }
        val pkg = text("package").also { require(PACKAGE.matches(it) && it.length <= 120) { "bad package" } }
        val codeValue = o.opt("versionCode")
        require(codeValue is Number && codeValue.toDouble() == codeValue.toLong().toDouble()) { "bad versionCode" }
        val code = codeValue.toLong().also { require(it > 0) { "bad versionCode" } }
        val versionName = text("versionName").also { require(VERSION.matches(it)) { "bad versionName" } }
        val apk = text("apk").also {
            require(AllowedHost.allowed(it)) { "apk not on an allowed GitHub host" }
            require(it.lowercase().endsWith(".apk")) { "apk is not an .apk" }
        }
        val notes = (o.opt("notes") as? String).orEmpty().trim().take(500)
        val color = text("color").also { require(COLOR.matches(it)) { "bad color" } }.substring(1).toInt(16)
        // Optional: a wrong one is ignored (the app still shows), never trusted.
        val size = (o.opt("size") as? Number)?.toLong()?.takeIf { it in 1..ApkCheck.MAX_BYTES } ?: 0L
        val category = (o.opt("category") as? String).orEmpty().trim().take(30)
        val icon = (o.opt("icon") as? String)?.trim()?.takeIf { AllowedHost.allowed(it) && it.lowercase().endsWith(".png") }
        val shots = o.optJSONArray("screenshots")?.let { list ->
            (0 until list.length()).mapNotNull { (list.opt(it) as? String)?.trim() }
                .filter { AllowedHost.allowed(it) && PICTURE.containsMatchIn(it.lowercase()) }.distinct().take(MAX_SCREENSHOTS)
        }.orEmpty()
        val summary = (o.opt("summary") as? String).orEmpty().trim().take(80)
        // Older catalogs call it «about» (the README's first paragraph).
        val description = ((o.opt("description") as? String) ?: (o.opt("about") as? String)).orEmpty().trim().take(4000)
        val minSdk = (o.opt("minSdk") as? Number)?.toInt()?.takeIf { it in 1..99 } ?: 0
        val updated = (o.opt("updated") as? String)?.trim()?.takeIf { DATE.matches(it) }.orEmpty()
        val license = (o.opt("license") as? String)?.trim()?.takeIf { LICENSE.matches(it) }.orEmpty()
        fun words(key: String, max: Int, length: Int, from: JSONObject = o): List<String> =
            from.optJSONArray(key)?.let { list -> (0 until list.length()).mapNotNull { (list.opt(it) as? String)?.trim() } }.orEmpty()
                .filter { it.isNotEmpty() && it.length <= length }.distinct().take(max)
        val tags = words("tags", 5, 30)
        val offeredBy = ((o.opt("offeredBy") as? String) ?: (o.opt("developer") as? String)).orEmpty().trim().take(60)
        val released = (o.opt("released") as? String)?.trim()?.takeIf { DATE.matches(it) }.orEmpty()
        val permissions = words("permissions", 60, 120).filter { PERMISSION.matches(it) }
        val abis = words("abis", 6, 12).filter { ABI.matches(it) }
        val safety = o.optJSONObject("safety")?.let {
            DataSafety(words("shared", 8, 120, it), words("collected", 8, 120, it), it.opt("encrypted") as? Boolean)
        }
        val rating = o.optJSONObject("rating")?.let {
            val age = (it.opt("age") as? Number)?.toInt()?.takeIf { a -> a in AgeRating.AGES } ?: return@let null
            AgeRating(age, (it.opt("reason") as? String).orEmpty().trim().take(120))
        }
        val video = (o.opt("video") as? String)?.trim()?.takeIf { AllowedHost.allowed(it) && it.lowercase().endsWith(".mp4") }
        // A wrong patch is left out: the whole APK is always there.
        val patches = o.optJSONArray("patches")?.let { list ->
            (0 until list.length()).mapNotNull { list.optJSONObject(it) }.mapNotNull { p ->
                val url = (p.opt("url") as? String)?.trim()?.takeIf { AllowedHost.allowed(it) && it.lowercase().endsWith(".parche") } ?: return@mapNotNull null
                val bytes = (p.opt("size") as? Number)?.toLong()?.takeIf { it in 1..Patches.MAX_BYTES && (size == 0L || it < size) } ?: return@mapNotNull null
                val (from, to) = listOf("from", "sha256").map { (p.opt(it) as? String).orEmpty() }
                if (SHA256.matches(from) && SHA256.matches(to)) Patch(from, url, bytes, to) else null
            }.take(MAX_PATCHES)
        }.orEmpty()
        return CatalogApp(id, name, pkg, code, versionName, apk, notes, color, size, category, icon,
            shots, summary, description, minSdk, updated, license, tags, offeredBy, released, permissions, abis, safety, rating, video, patches)
    }
}
