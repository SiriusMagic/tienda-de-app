package com.zirakusa.tienda

import com.zirakusa.tienda.data.Compat
import com.zirakusa.tienda.data.Compatibility
import com.zirakusa.tienda.data.Device
import com.zirakusa.tienda.ui.screens.Permissions
import org.junit.Assert.assertEquals
import org.junit.Test

class CompatTest {
    private val phone = Device(29, listOf("arm64-v8a", "armeabi-v7a", "armeabi"))

    @Test fun androidVersionAndProcessorDecide() {
        assertEquals(Compat.WORKS, Compatibility.check(phone, 26, listOf("arm64-v8a")))
        assertEquals(Compat.WORKS, Compatibility.check(phone, 29, emptyList()))      // no ABIs: a pure-Kotlin app runs anywhere
        assertEquals(Compat.WORKS, Compatibility.check(phone, 0, listOf("armeabi-v7a", "x86_64")))
        assertEquals(Compat.OLD_ANDROID, Compatibility.check(phone, 33, listOf("arm64-v8a")))
        assertEquals(Compat.WRONG_CPU, Compatibility.check(phone, 26, listOf("x86_64")))
        assertEquals(Compat.UNKNOWN, Compatibility.check(phone, 0, emptyList()))
    }

    @Test fun thePhoneIsNamedLikeGooglePlay() {
        assertEquals("Infinix X6873", Device.name("INFINIX", "Infinix X6873"))
        assertEquals("Samsung SM-A155M", Device.name("samsung", "SM-A155M"))
        assertEquals("Google Pixel 7", Device.name("Google", "Pixel 7"))
        assertEquals("", Device.name("", ""))
    }

    @Test fun permissionsReadAsWordsOnce() {
        val lines = Permissions.lines(listOf("android.permission.INTERNET", "android.permission.FOREGROUND_SERVICE",
            "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK", "android.permission.BLUETOOTH_SCAN", "com.vendor.badge.BADGE_COUNT_READ", "com.zirakusa.family.permission.ACT",
            "com.zirakusa.gatewayhub.permission.LINK", "com.android.alarm.permission.SET_ALARM"))
        assertEquals(listOf(R.string.perm_INTERNET, R.string.perm_FOREGROUND_SERVICE, "BLUETOOTH_SCAN", "BADGE_COUNT_READ",
            R.string.perm_family, R.string.perm_SET_ALARM), lines)
    }
}
