package com.zirakusa.tienda.data

import java.util.Locale

/** How sizes and download progress read on screen («32,3 MB», «45 % de 32,3 MB»). Pure, with tests. */
object Formats {
    /** Bytes as KB/MB/GB with one decimal under 100 (comma in Spanish); empty when unknown. */
    fun size(bytes: Long, locale: Locale = Locale.getDefault()): String {
        if (bytes <= 0) return ""
        val units = listOf("B", "KB", "MB", "GB")
        var value = bytes.toDouble(); var unit = 0
        while (value >= 1000 && unit < units.lastIndex) { value /= 1024; unit++ }
        val text = if (unit == 0 || value >= 100) "%.0f".format(locale, value) else "%.1f".format(locale, value)
        return "$text ${units[unit]}"
    }

    /** «YYYY-MM-DD» as the phone writes a date («6 dic 2026», «Dec 6, 2026»); empty when it is not such a date. */
    fun date(iso: String, locale: Locale = Locale.getDefault()): String {
        val parsed = runCatching { java.time.LocalDate.parse(iso) }.getOrNull() ?: return ""
        return java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(locale).format(parsed)
    }

    /** The Android version a minSdk needs («Android 8.0 o superior» is built on screen); empty when unknown. */
    fun android(minSdk: Int): String = ANDROID[minSdk] ?: if (minSdk > 36) "API $minSdk" else ""

    private val ANDROID = mapOf(21 to "5.0", 22 to "5.1", 23 to "6.0", 24 to "7.0", 25 to "7.1", 26 to "8.0", 27 to "8.1",
        28 to "9", 29 to "10", 30 to "11", 31 to "12", 32 to "12L", 33 to "13", 34 to "14", 35 to "15", 36 to "16")
        .mapValues { "Android ${it.value}" }
    /** The Android version name for an API level («8.0» for 26); empty when not in the table (then show the API level). */
    fun androidVersion(api: Int): String = VERSIONS[api].orEmpty()

    /** A permission without its prefix («android.permission.CAMERA» → «CAMERA»), as the store page lists it. */
    fun permissionName(permission: String): String = permission.substringAfterLast('.')

    private val VERSIONS = mapOf(21 to "5.0", 22 to "5.1", 23 to "6.0", 24 to "7.0", 25 to "7.1", 26 to "8.0", 27 to "8.1",
        28 to "9", 29 to "10", 30 to "11", 31 to "12", 32 to "12L", 33 to "13", 34 to "14", 35 to "15", 36 to "16")

    /** 0..100 from a 0..1 progress (unknown or out of range → 0..100). */
    fun percent(progress: Float): Int = (progress * 100).toInt().coerceIn(0, 100)
}
