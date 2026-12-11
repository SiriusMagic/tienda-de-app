package com.zirakusa.tienda

import com.zirakusa.tienda.data.Formats
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatsTest {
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
        assertEquals("512 B", Formats.size(512, java.util.Locale("es", "ES")))
    }
}
