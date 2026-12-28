package com.zirakusa.tienda

import com.zirakusa.tienda.data.AgeRating
import com.zirakusa.tienda.data.AllowedHost
import com.zirakusa.tienda.data.CatalogException
import com.zirakusa.tienda.data.CatalogParser
import com.zirakusa.tienda.data.DataSafety
import com.zirakusa.tienda.data.Patch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CatalogTest {
    private val good = """{"id":"reloj","name":"Reloj","package":"com.zirakusa.reloj","versionCode":4,"versionName":"0.3.1",
        "apk":"https://raw.githubusercontent.com/SiriusMagic/Reloj-mcp/main/android/Reloj-0.3.1.apk",
        "notes":"Conectar todas","color":"#FF9A1F"}"""

    @Test fun readsAGoodEntry() {
        val c = CatalogParser.parse("""{"format":1,"apps":[$good]}""")
        assertEquals(1, c.apps.size); assertEquals(emptyList<String>(), c.skipped)
        val a = c.apps[0]
        assertEquals("reloj", a.id); assertEquals("Reloj", a.name); assertEquals("com.zirakusa.reloj", a.packageName)
        assertEquals(4L, a.versionCode); assertEquals("0.3.1", a.versionName); assertEquals("Conectar todas", a.notes)
        assertEquals(0xFF9A1F, a.color)
    }

    @Test fun sizeCategoryAndIconAreOptionalAndChecked() {
        val plain = CatalogParser.parse("""{"apps":[$good]}""").apps.single()
        assertEquals(0L, plain.size); assertEquals("", plain.category); assertEquals(null, plain.icon)
        val icon = "https://raw.githubusercontent.com/SiriusMagic/tienda-de-app/main/icons/reloj.png"
        val rich = CatalogParser.parse("""{"apps":[${good.dropLast(1)},"size":13000000,"category":"Herramientas","icon":"$icon"}]}""").apps.single()
        assertEquals(13_000_000L, rich.size); assertEquals("Herramientas", rich.category); assertEquals(icon, rich.icon)
        // Wrong optional values are ignored, the app still shows.
        val odd = CatalogParser.parse("""{"apps":[${good.dropLast(1)},"size":-5,"category":7,"icon":"https://example.com/x.png"}]}""")
        assertEquals(emptyList<String>(), odd.skipped)
        assertEquals(0L, odd.apps.single().size); assertEquals("", odd.apps.single().category); assertEquals(null, odd.apps.single().icon)
        assertEquals(null, CatalogParser.parse("""{"apps":[${good.dropLast(1)},"icon":"$icon.svg"}]}""").apps.single().icon)
    }

    /** Catalogs written by update_catalog.py --remote call them «developer» and «about». */
    @Test fun storePageFieldsAreOptionalAndChecked() {
        val plain = CatalogParser.parse("""{"apps":[$good]}""").apps.single()
        assertEquals("", plain.offeredBy); assertEquals(0, plain.minSdk); assertEquals(emptyList<String>(), plain.permissions)
        assertEquals("", plain.description); assertEquals(emptyList<String>(), plain.screenshots)
        val shot = "https://raw.githubusercontent.com/SiriusMagic/Reloj-mcp/main/store/screenshots/1.png"
        val rich = CatalogParser.parse("""{"apps":[${good.dropLast(1)},"developer":"Zirakusa","minSdk":26,
            "permissions":["android.permission.INTERNET","bad permission!","android.permission.INTERNET"],
            "about":"Un reloj.","screenshots":["$shot","https://example.com/x.png","$shot.gif"]}]}""").apps.single()
        assertEquals("Zirakusa", rich.offeredBy); assertEquals(26, rich.minSdk)
        assertEquals(listOf("android.permission.INTERNET"), rich.permissions)
        assertEquals("Un reloj.", rich.description); assertEquals(listOf(shot), rich.screenshots)
        // Wrong values are ignored; the app still shows.
        val odd = CatalogParser.parse("""{"apps":[${good.dropLast(1)},"minSdk":"26","screenshots":"x","permissions":5}]}""")
        assertEquals(emptyList<String>(), odd.skipped)
        assertEquals(0, odd.apps.single().minSdk); assertEquals(emptyList<String>(), odd.apps.single().screenshots)
    }

    /** The preview video: an MP4 on an allowed host, or nothing (a wrong one never stops the app from showing). */
    @Test fun aWrongPatchIsLeftOutAndTheAppStays() {
        val a = "a".repeat(64); val b = "b".repeat(64); val url = "https://raw.githubusercontent.com/SiriusMagic/tienda-de-app/main/patches/reloj-1-2.parche"
        fun patches(size: Any, vararg p: String) = CatalogParser.parse("""{"apps":[${good.dropLast(1)},"size":$size,"patches":[${p.joinToString()}]}]}""").apps.single().patches
        fun one(from: String = a, u: String = url, size: Any = 900, sha: String = b) = """{"from":"$from","url":"$u","size":$size,"sha256":"$sha"}"""
        assertEquals(listOf(Patch(a, url, 900, b)), patches(5000, one()))
        assertEquals(emptyList<Patch>(), patches(5000, one(from = "A".repeat(64)), one(sha = "b"), one(u = "https://example.com/x.parche"), one(u = url.dropLast(7) + ".apk"),
            one(size = 5000), one(size = 0), one(size = -1), one(size = "\"9\""), "7", "null"))
        assertEquals(4, patches(5000, *Array(9) { one() }).size)
        assertEquals(emptyList<Patch>(), CatalogParser.parse("""{"apps":[${good.dropLast(1)},"patches":{"x":1}}]}""").apps.single().patches)
    }

    @Test fun previewVideoIsAnAllowedMp4() {
        assertEquals(null, CatalogParser.parse("""{"apps":[$good]}""").apps.single().video)
        val mp4 = "https://raw.githubusercontent.com/SiriusMagic/Nivel-burbuja-mcp/main/store/preview.mp4"
        assertEquals(mp4, CatalogParser.parse("""{"apps":[${good.dropLast(1)},"video":"$mp4"}]}""").apps.single().video)
        listOf("https://example.com/preview.mp4", "http://raw.githubusercontent.com/SiriusMagic/x/main/store/preview.mp4",
            "https://raw.githubusercontent.com/SiriusMagic/x/main/store/preview.webm", "7").forEach { bad ->
            val parsed = CatalogParser.parse("""{"apps":[${good.dropLast(1)},"video":"$bad"}]}""")
            assertEquals(bad, null, parsed.apps.single().video)
        }
        assertEquals(null, CatalogParser.parse("""{"apps":[${good.dropLast(1)},"video":5}]}""").apps.single().video)
    }

    @Test fun notesAreOptional() {
        val c = CatalogParser.parse("""{"apps":[${good.replace(Regex("\"notes\":\"[^\"]*\","), "")}]}""")
        assertEquals("", c.apps.single().notes)
    }

    @Test fun badOrMissingFieldsLeaveOnlyThatAppOut() {
        val bad = listOf(
            good.replace("\"id\":\"reloj\",", ""),
            good.replace("\"id\":\"reloj\"", "\"id\":\"Reloj Mcp!\""),
            good.replace("\"name\":\"Reloj\"", "\"name\":\"  \""),
            good.replace("\"package\":\"com.zirakusa.reloj\"", "\"package\":\"reloj\""),
            good.replace("\"versionCode\":4", "\"versionCode\":\"4\""),
            good.replace("\"versionCode\":4", "\"versionCode\":0"),
            good.replace("\"versionCode\":4", "\"versionCode\":4.5"),
            good.replace("\"versionName\":\"0.3.1\"", "\"versionName\":\"\""),
            good.replace("https://raw.githubusercontent.com", "https://evil.com"),
            good.replace("https://raw.githubusercontent.com", "http://raw.githubusercontent.com"),
            good.replace("Reloj-0.3.1.apk\"", "Reloj-0.3.1.zip\""),
            good.replace("\"color\":\"#FF9A1F\"", "\"color\":\"orange\""),
            good.replace(",\"color\":\"#FF9A1F\"", ""),
            "42",
        )
        val other = good.replace("reloj", "notas").replace("Reloj", "Notas")
        val c = CatalogParser.parse("""{"apps":[${(bad + other).joinToString(",")}]}""")
        assertEquals(listOf("notas"), c.apps.map { it.id })
        assertEquals(bad.size, c.skipped.size)
    }

    /** The app page: screenshots (only pictures on the allowed hosts, at most 8), about, minSdk, date and licence. */
    @Test fun thePageFieldsAreOptionalAndChecked() {
        val plain = CatalogParser.parse("""{"apps":[$good]}""").apps.single()
        assertEquals(emptyList<String>(), plain.screenshots); assertEquals("", plain.description)
        assertEquals(0, plain.minSdk); assertEquals("", plain.updated); assertEquals("", plain.license)
        val shot = "https://raw.githubusercontent.com/SiriusMagic/Reloj-mcp/main/fastlane/metadata/android/en-US/images/phoneScreenshots/1-inicio.png"
        val shots = (listOf(shot, shot, "https://example.com/a.png", "http://raw.githubusercontent.com/SiriusMagic/x/main/b.png",
            shot.replace(".png", ".txt")) + (2..10).map { shot.replace("1-inicio", "$it-otra") }).joinToString(",") { "\"$it\"" }
        val rich = CatalogParser.parse("""{"apps":[${good.dropLast(1)},"screenshots":[$shots,7],"summary":"Un reloj","description":"Largo",
            "minSdk":26,"updated":"2026-12-06","license":"Apache-2.0"}]}""").apps.single()
        assertEquals(CatalogParser.MAX_SCREENSHOTS, rich.screenshots.size)
        assertEquals(shot, rich.screenshots.first()); assertTrue(rich.screenshots.all { AllowedHost.allowed(it) && it.endsWith(".png") })
        assertEquals("Un reloj", rich.summary); assertEquals("Largo", rich.description)
        assertEquals(26, rich.minSdk); assertEquals("2026-12-06", rich.updated); assertEquals("Apache-2.0", rich.license)
        val odd = CatalogParser.parse("""{"apps":[${good.dropLast(1)},"screenshots":"x","minSdk":"26","updated":"6/12/2026",
            "license":"<b>MIT</b>","summary":"${"a".repeat(200)}"}]}""")
        assertEquals(emptyList<String>(), odd.skipped)
        val o = odd.apps.single()
        assertEquals(emptyList<String>(), o.screenshots); assertEquals(0, o.minSdk); assertEquals("", o.updated)
        assertEquals("", o.license); assertEquals(80, o.summary.length)
    }

    /** «Acerca de esta app»: tags, who offers it, release date, permissions, ABIs and data safety; odd values are dropped. */
    @Test fun theAboutFieldsAreOptionalAndChecked() {
        val plain = CatalogParser.parse("""{"apps":[$good]}""").apps.single()
        assertEquals(emptyList<String>(), plain.tags); assertEquals("", plain.offeredBy); assertEquals("", plain.released)
        assertEquals(emptyList<String>(), plain.permissions); assertEquals(emptyList<String>(), plain.abis); assertNull(plain.safety)
        val rich = CatalogParser.parse("""{"apps":[${good.dropLast(1)},"tags":["Reloj","Alarmas","Reloj","","${"t".repeat(31)}",3,"a","b","c","d"],
            "offeredBy":"SiriusMagic","released":"2026-11-01",
            "permissions":["android.permission.INTERNET","android.permission.FOREGROUND_SERVICE_DATA_SYNC","<script>","com.x.y.Z"],
            "abis":["arm64-v8a","mips","x86_64"],
            "safety":{"shared":["Título de la canción, con iTunes"],"collected":[],"encrypted":true},
            "rating":{"age":13,"reason":"Chat con IA"}}]}""").apps.single()
        assertEquals(listOf("Reloj", "Alarmas", "a", "b", "c"), rich.tags)
        assertEquals("SiriusMagic", rich.offeredBy); assertEquals("2026-11-01", rich.released)
        assertEquals(listOf("android.permission.INTERNET", "android.permission.FOREGROUND_SERVICE_DATA_SYNC", "com.x.y.Z"), rich.permissions)
        assertEquals(listOf("arm64-v8a", "x86_64"), rich.abis)
        assertEquals(DataSafety(listOf("Título de la canción, con iTunes"), emptyList(), true), rich.safety)
        assertEquals(AgeRating(13, "Chat con IA"), rich.rating); assertNull(plain.rating)
        val local = CatalogParser.parse("""{"apps":[${good.dropLast(1)},"released":"1/11/2026","safety":{"encrypted":"yes"},"rating":{"age":12}}]}""").apps.single()
        assertNull(local.rating); assertEquals("", local.released); assertEquals(DataSafety(emptyList(), emptyList(), null), local.safety)
    }

    @Test fun repeatedIdOrPackageKeepsTheFirst() {
        val samePackage = good.replace("\"id\":\"reloj\"", "\"id\":\"reloj2\"")
        val c = CatalogParser.parse("""{"apps":[$good,$good,$samePackage]}""")
        assertEquals(1, c.apps.size); assertEquals(2, c.skipped.size)
    }

    @Test fun aBrokenFileIsAnError() {
        listOf("", "not json", "[]", "{}", """{"apps":{}}""", """{"format":2,"apps":[]}""").forEach {
            assertThrows(it, CatalogException::class.java) { CatalogParser.parse(it) }
        }
        assertThrows(CatalogException::class.java) { CatalogParser.parse(" ".repeat(CatalogParser.MAX_BYTES + 1)) }
        assertEquals(0, CatalogParser.parse("""{"apps":[]}""").apps.size)
    }

    /** The catalog.json of this repo (the one the phones download) is valid and holds the whole family. */
    @Test fun theRepoCatalogIsValid() {
        val file = listOf(File("../../catalog.json"), File("../catalog.json"), File("catalog.json")).first { it.exists() }
        val c = CatalogParser.parse(file.readText())
        assertEquals(emptyList<String>(), c.skipped)
        assertEquals(38, c.apps.size) // the 38 of tools/update_catalog.py (Stone Lite after Stone)
        assertTrue(c.apps.all {
            AllowedHost.allowed(it.apk) && (it.apk.startsWith("https://raw.githubusercontent.com/SiriusMagic/") ||
                it.apk.startsWith("https://media.githubusercontent.com/media/SiriusMagic/"))
        })
        assertTrue(c.apps.all { it.apk.endsWith("-${it.versionName}.apk") || it.apk.endsWith("-${it.versionName}-optimized.apk") })
        assertEquals("com.zirakusa.tienda", c.apps.last().packageName)
        assertTrue(c.apps.all { it.size > 0 && it.category.isNotBlank() })
        assertTrue(c.apps.all { it.icon == "https://raw.githubusercontent.com/SiriusMagic/tienda-de-app/main/icons/${it.id}.png" })
        c.apps.forEach { a -> assertTrue(a.id, listOf(File("../../icons/${a.id}.png"), File("../icons/${a.id}.png")).any { it.exists() }) }
        listOf("com.zirakusa.stone.kotlin.preview", "com.zirakusa.gatewayhub", "app.luma.gallery", "com.zirakusa.grabadora")
            .forEach { pkg -> assertTrue(pkg, c.apps.any { it.packageName == pkg }) }
    }
}
