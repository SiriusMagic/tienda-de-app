package com.zirakusa.tienda

import com.zirakusa.tienda.data.Formats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class FormatsTest {
    @Test fun datesReadLikeThePhone() {
        val es = Formats.date("2026-12-06", Locale.forLanguageTag("es"))
        assertTrue(es, es.startsWith("6") && es.contains("dic") && es.endsWith("2026"))
        assertEquals("Dec 6, 2026", Formats.date("2026-12-06", Locale.US))
        listOf("", "6/12/2026", "2026-13-01", "mañana").forEach { assertEquals(it, "", Formats.date(it, Locale.US)) }
    }

    @Test fun minSdkBecomesTheAndroidName() {
        assertEquals("Android 8.0", Formats.android(26))
        assertEquals("Android 10", Formats.android(29))
        assertEquals("Android 16", Formats.android(36))
        assertEquals("API 40", Formats.android(40))
        assertEquals("", Formats.android(0)); assertEquals("", Formats.android(19))
    }

    @Test fun androidVersionNamesTheKnownLevels() {
        assertEquals("8.0", Formats.androidVersion(26))
        assertEquals("14", Formats.androidVersion(34))
        assertEquals("", Formats.androidVersion(12345))   // unknown: the screen shows the API level instead
    }

    @Test fun permissionsShowWithoutTheirPrefix() {
        assertEquals("CAMERA", Formats.permissionName("android.permission.CAMERA"))
        assertEquals("INTERNET", Formats.permissionName("INTERNET"))
    }

    @Test fun unknownSizeIsEmptyAndSmallSizesStayInBytes() {
        assertEquals("", Formats.size(0))
        assertEquals("512 B", Formats.size(512, Locale("es", "ES")))
    }
}
