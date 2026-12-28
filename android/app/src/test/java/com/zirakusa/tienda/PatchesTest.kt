package com.zirakusa.tienda

import com.zirakusa.tienda.data.Motor
import com.zirakusa.tienda.data.Patch
import com.zirakusa.tienda.data.Patches
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The real Rust engine with a small pair of files (src/test/resources/parche, made with tools/parches.py's engine). */
class PatchesTest {
    @get:Rule val folder = TemporaryFolder()
    private fun file(name: String): File = folder.newFile(name).apply { writeBytes(PatchesTest::class.java.getResourceAsStream("/parche/$name")!!.readBytes()) }

    @Test fun onlyWhatChangedGivesTheSameFile() {
        val old = file("viejo.zip"); val new = file("nuevo.zip"); val small = file("uno.parche"); val out = File(folder.root, "out.apk")
        val patch = Patch(Patches.sha256(old), "", small.length(), Patches.sha256(new))
        val app = app("a", "A", "a.b", 2, "2").copy(patches = listOf(patch.copy(from = "0"), patch))
        assertEquals(patch, Patches.find(app, old))
        assertTrue(Patches.apply(patch, old, small, out)); assertArrayEquals(new.readBytes(), out.readBytes())
        assertEquals(setOf("viejo.zip", "nuevo.zip", "uno.parche", "out.apk"), folder.root.list()!!.toSet())   // no scratch file left
        // Another file on the phone, none, or no patches: the whole download.
        assertNull(Patches.find(app, new)); assertNull(Patches.find(app, null)); assertNull(Patches.find(app, File(folder.root, "no"))); assertNull(Patches.find(app.copy(patches = emptyList()), old))
    }

    @Test fun anythingElseLeavesNothingToInstall() {
        val old = file("viejo.zip"); val new = file("nuevo.zip"); val small = file("uno.parche"); val out = File(folder.root, "out.apk")
        val patch = Patch(Patches.sha256(old), "", small.length(), Patches.sha256(new))
        assertFalse(Patches.apply(patch.copy(sha256 = patch.from), old, small, out)); assertFalse(out.exists())   // a good patch for another promise
        assertFalse(Patches.apply(patch, new, small, out)); assertFalse(out.exists())
        val bytes = small.readBytes()
        for (i in bytes.indices) {
            small.writeBytes(bytes.copyOf().also { it[i] = (it[i] + 1).toByte() })
            if (Patches.apply(patch, old, small, out)) assertArrayEquals(new.readBytes(), out.readBytes()) else assertFalse(out.exists())
        }
        small.writeBytes(ByteArray(0)); assertFalse(Patches.apply(patch, old, small, out))
        assertNotNull(Motor.aplica(File(folder.root, "no"), small, File(folder.root, "w"), out, 10)); assertFalse(File(folder.root, "w").exists())
    }
}
