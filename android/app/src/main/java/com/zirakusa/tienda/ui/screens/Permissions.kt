package com.zirakusa.tienda.ui.screens

import com.zirakusa.tienda.R

/**
 * «Permisos de la app» in words: Android's own permissions get a label; any other (a vendor's, a new one) shows its
 * short name. FOREGROUND_SERVICE_* all read as «Funcionar en primer plano», once; the family's own (com.zirakusa.*) as one line.
 */
object Permissions {
    private val LABELS = mapOf(
        "INTERNET" to R.string.perm_INTERNET,
        "ACCESS_NETWORK_STATE" to R.string.perm_ACCESS_NETWORK_STATE,
        "POST_NOTIFICATIONS" to R.string.perm_POST_NOTIFICATIONS,
        "READ_MEDIA_AUDIO" to R.string.perm_READ_MEDIA_AUDIO,
        "READ_MEDIA_VIDEO" to R.string.perm_READ_MEDIA_VIDEO,
        "READ_EXTERNAL_STORAGE" to R.string.perm_READ_EXTERNAL_STORAGE,
        "MANAGE_EXTERNAL_STORAGE" to R.string.perm_MANAGE_EXTERNAL_STORAGE,
        "FOREGROUND_SERVICE" to R.string.perm_FOREGROUND_SERVICE,
        "WAKE_LOCK" to R.string.perm_WAKE_LOCK,
        "RECEIVE_BOOT_COMPLETED" to R.string.perm_RECEIVE_BOOT_COMPLETED,
        "MODIFY_AUDIO_SETTINGS" to R.string.perm_MODIFY_AUDIO_SETTINGS,
        "WRITE_SETTINGS" to R.string.perm_WRITE_SETTINGS,
        "RECORD_AUDIO" to R.string.perm_RECORD_AUDIO,
        "CALL_PHONE" to R.string.perm_CALL_PHONE,
        "ANSWER_PHONE_CALLS" to R.string.perm_ANSWER_PHONE_CALLS,
        "READ_CONTACTS" to R.string.perm_READ_CONTACTS,
        "WRITE_CONTACTS" to R.string.perm_WRITE_CONTACTS,
        "READ_CALL_LOG" to R.string.perm_READ_CALL_LOG,
        "READ_PHONE_STATE" to R.string.perm_READ_PHONE_STATE,
        "READ_SMS" to R.string.perm_READ_SMS,
        "RECEIVE_SMS" to R.string.perm_RECEIVE_SMS,
        "SEND_SMS" to R.string.perm_SEND_SMS,
        "REQUEST_INSTALL_PACKAGES" to R.string.perm_REQUEST_INSTALL_PACKAGES,
    )

    /** One entry per line on screen: a label (string resource) or the bare name, in the manifest's order. */
    fun lines(names: List<String>): List<Any> = names.map { name ->
        val short = name.removePrefix("android.permission.").let { if (it.startsWith("FOREGROUND_SERVICE")) "FOREGROUND_SERVICE" else it }
        when {
            name.startsWith("android.permission.") -> LABELS[short] ?: short
            name == "com.android.alarm.permission.SET_ALARM" -> R.string.perm_SET_ALARM
            name.startsWith("com.zirakusa.") -> R.string.perm_family   // the family's own links between apps
            else -> name.substringAfterLast('.')
        }
    }.distinct()
}
