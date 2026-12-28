package com.zirakusa.tienda

import com.zirakusa.tienda.data.Catalog
import com.zirakusa.tienda.data.Problem
import com.zirakusa.tienda.data.RowState
import com.zirakusa.tienda.ui.CatalogError
import com.zirakusa.tienda.ui.Failure
import com.zirakusa.tienda.ui.StoreState
import com.zirakusa.tienda.data.MapValues
import com.zirakusa.tienda.data.SettingsRules
import com.zirakusa.tienda.data.StoreSettings
import com.zirakusa.tienda.data.ThemeChoice
import org.junit.Assert.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class StoreStateTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    @Test fun updateAllGoesOneByOneWithTiendaLast() {
        val engine = FakeEngine()
        val state = StoreState(engine, scope, "com.zirakusa.tienda").apply { start() }
        assertEquals(3, state.updates)
        state.updateAll()
        assertEquals(listOf("install reloj", "install notas", "install tienda"), engine.log)
        assertEquals(0, state.updates)
        assertFalse(state.busy)
        assertNull(state.failure)
    }

    @Test fun thePreviewVideoOpensDownloadedOrSaysItFailed() {
        val mp4 = "https://raw.githubusercontent.com/SiriusMagic/Reloj/main/store/preview.mp4"
        var file: java.io.File? = java.io.File("preview.mp4")
        val engine = object : com.zirakusa.tienda.ui.Engine by FakeEngine(Catalog(listOf(sampleCatalog.apps[1].copy(video = mp4)))) {
            override suspend fun video(url: String) = file
        }
        val state = StoreState(engine, scope, "com.zirakusa.tienda").apply { start() }
        state.openVideo(state.rows.single())
        assertEquals(mp4, state.clip?.url); assertEquals("preview.mp4", state.clip?.file?.name); assertFalse(state.clip!!.loading)
        state.closeVideo(); assertNull(state.clip)
        file = null
        state.openVideo(state.rows.single())
        assertNull(state.clip?.file); assertFalse(state.clip!!.loading)
        // An app without a video opens nothing.
        state.closeVideo()
        val plain = StoreState(FakeEngine(), scope, "com.zirakusa.tienda").apply { start() }
        plain.openVideo(plain.rows.first()); assertNull(plain.clip)
    }

    @Test fun aFailureIsShownAndTheRestStillUpdates() {
        val engine = FakeEngine(failWith = mapOf("com.zirakusa.reloj" to Failure(Problem.WRONG_SIGNATURE)))
        val state = StoreState(engine, scope, "com.zirakusa.tienda").apply { start() }
        state.updateAll()
        assertEquals(listOf("install reloj", "install notas", "install tienda"), engine.log)
        assertEquals("Reloj", state.failure?.name)
        assertEquals(Problem.WRONG_SIGNATURE, state.failure?.failure?.problem)
        assertEquals(RowState.UPDATE, state.rows.first { it.app.id == "reloj" }.state)
    }

    @Test fun buttonsInstallUpdateOrOpen() {
        val engine = FakeEngine()
        val state = StoreState(engine, scope, "com.zirakusa.tienda").apply { start() }
        state.act(state.rows.first { it.app.id == "clima" })
        state.act(state.rows.first { it.app.id == "qr" })
        assertEquals(listOf("open com.zirakusa.clima", "install qr"), engine.log)
        assertEquals(RowState.UP_TO_DATE, state.rows.first { it.app.id == "qr" }.state)
        state.toggleNotes(state.rows[1]); assertEquals("com.zirakusa.reloj", state.expanded)
        state.toggleNotes(state.rows[1]); assertNull(state.expanded)
    }

    @Test fun withoutThePermissionNothingInstalls() {
        val engine = FakeEngine(allowed = false)
        val state = StoreState(engine, scope, "com.zirakusa.tienda").apply { start() }
        assertFalse(state.canInstall)
        state.updateAll()
        assertEquals(emptyList<String>(), engine.log)
        state.allowInstalls()
        assertEquals(listOf("allow"), engine.log)
    }

    @Test fun offlineShowsTheCatalogError() {
        val state = StoreState(FakeEngine(offline = true), scope, "com.zirakusa.tienda").apply { start() }
        assertEquals(CatalogError.NETWORK, state.catalogError)
        assertEquals(0, state.rows.size)
        assertFalse(state.loading)
    }

    /** Back online after «Sin conexión»: a catalog that failed for lack of network loads by itself; not before. */
    @Test fun backOnlineReadsTheCatalogAgain() {
        val engine = FakeEngine(offline = true)
        val state = StoreState(engine, scope, "com.zirakusa.tienda").apply { start() }
        state.connection(true)                                                        // first word from Android: nothing to do
        assertEquals(CatalogError.NETWORK, state.catalogError)
        engine.offline = false
        state.connection(true); assertEquals(CatalogError.NETWORK, state.catalogError)  // it never went offline
        state.connection(false); state.connection(true)
        assertNull(state.catalogError); assertEquals(5, state.rows.size)
        assertEquals(emptyList<String>(), engine.log)                                  // nothing installs alone
    }

    /** «Reintentar» on a failed install: only for a problem that can pass, and it installs that app again. */
    @Test fun retryAFailedInstall() {
        val engine = FakeEngine(failWith = mapOf("com.zirakusa.reloj" to Failure(Problem.NETWORK)))
        val state = StoreState(engine, scope, "com.zirakusa.tienda").apply { start() }
        state.act(state.rows.first { it.app.id == "reloj" })
        assertEquals("com.zirakusa.reloj", state.failure?.packageName); assertTrue(state.canRetry)
        engine.failWith = emptyMap()
        state.retry()
        assertNull(state.failure); assertEquals(RowState.UP_TO_DATE, state.rows.first { it.app.id == "reloj" }.state)
        assertEquals(listOf("install reloj", "install reloj"), engine.log)
        engine.failWith = mapOf("com.zirakusa.notas" to Failure(Problem.WRONG_SIGNATURE))
        state.act(state.rows.first { it.app.id == "notas" })
        assertFalse(state.canRetry); state.retry()
        assertEquals(listOf("install reloj", "install reloj", "install notas"), engine.log)  // a wrong signature is never retried
    }

    @Test fun settingsAreSavedAndFallBackToDefaults() {
        val values = MapValues()
        val fresh = StoreSettings(values)
        assertEquals(ThemeChoice.SYSTEM, fresh.theme); assertFalse(fresh.wifiOnly); assertTrue(fresh.showNotInstalled); assertTrue(fresh.checkOnOpen)
        val state = StoreState(FakeEngine(), scope, "com.zirakusa.tienda", fresh)
        state.changeTheme(ThemeChoice.BLACK); state.changeWifiOnly(true); state.changeShowNotInstalled(false); state.changeCheckOnOpen(false)
        val again = StoreSettings(values)
        assertEquals(ThemeChoice.BLACK, again.theme); assertTrue(again.wifiOnly); assertFalse(again.showNotInstalled); assertFalse(again.checkOnOpen)
        values.put("theme", "PURPLE"); values.put("wifi_only", "maybe")
        assertEquals(ThemeChoice.SYSTEM, StoreSettings(values).theme); assertFalse(StoreSettings(values).wifiOnly)
    }

    @Test fun wifiOnlyStopsDownloadsOnMobileData() {
        val engine = FakeEngine(wifi = false)
        val state = StoreState(engine, scope, "com.zirakusa.tienda").apply { start() }
        state.changeWifiOnly(true)
        state.updateAll()
        assertTrue(state.wifiNeeded); assertEquals(emptyList<String>(), engine.log); assertEquals(3, state.updates)
        engine.wifi = true
        state.updateAll()
        assertFalse(state.wifiNeeded); assertEquals(0, state.updates)
    }

    @Test fun hidingNotInstalledAndCheckingOnOpen() {
        val engine = FakeEngine()
        val state = StoreState(engine, scope, "com.zirakusa.tienda").apply { start() }
        val all = state.visibleRows.size
        state.changeShowNotInstalled(false)
        assertTrue(state.visibleRows.size < all)
        assertTrue(state.visibleRows.none { it.state == RowState.NOT_INSTALLED })
        assertEquals(state.rows.filter { it.state != RowState.NOT_INSTALLED }, SettingsRules.visible(state.rows, false))
        // «Buscar novedades al abrir» off: with nothing saved it still loads once, so the list is never empty for no reason.
        val off = StoreSettings(MapValues()).apply { checkOnOpen = false }
        assertEquals(state.rows.size, StoreState(FakeEngine(), scope, "com.zirakusa.tienda", off).apply { start() }.rows.size)
    }

    @Test fun aboutShowsVersionAndFingerprint() {
        val state = StoreState(FakeEngine(), scope, "com.zirakusa.tienda")
        assertEquals("0.1.0", state.version)
        assertEquals("34:B8:87:16:BA:31:A8:CA:17:06:24:C1:C0:09:C1:1D:D2:3E:18:21:48:73:1F:08:89:C9:84:04:B3:41:82:D4", state.fingerprint)
        assertNull(SettingsRules.fingerprint("not hex")); assertNull(SettingsRules.fingerprint(null)); assertNull(SettingsRules.fingerprint("ab"))
    }

    @Test fun cancelStopsTheDownloadAndTheQueue() {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val started = mutableListOf<String>()
        val slow = object : com.zirakusa.tienda.ui.Engine by FakeEngine() {
            override suspend fun install(app: com.zirakusa.tienda.data.CatalogApp, onJob: (com.zirakusa.tienda.ui.Phase, Float, Long) -> Unit): Failure? {
                started += app.id; onJob(com.zirakusa.tienda.ui.Phase.DOWNLOADING, 0.3f, app.size); gate.await(); return null
            }
        }
        val state = StoreState(slow, scope, "com.zirakusa.tienda").apply { start() }
        state.updateAll()
        assertTrue(state.busy); assertEquals(2, state.queue.size)
        state.cancel()
        assertFalse(state.busy); assertNull(state.job); assertNull(state.failure)
        assertEquals(listOf("reloj"), started)                                        // nothing else started
        assertEquals(3, state.updates)                                                // nothing changed
    }

    @Test fun uninstallOnlyInstalledAppsAndNeverStoreItself() {
        val engine = FakeEngine()
        val state = StoreState(engine, scope, "com.zirakusa.tienda").apply { start() }
        state.rows.forEach { state.uninstall(it) }
        assertEquals(listOf("uninstall com.zirakusa.reloj", "uninstall com.zirakusa.notas", "uninstall com.zirakusa.clima"), engine.log)
    }

    @Test fun sizesAndPercent() {
        val es = java.util.Locale.forLanguageTag("es")
        assertEquals("", com.zirakusa.tienda.data.Formats.size(0, es))
        assertEquals("512 B", com.zirakusa.tienda.data.Formats.size(512, es))
        assertEquals("12,4 MB", com.zirakusa.tienda.data.Formats.size(13_000_000, es))
        assertEquals("64,1 MB", com.zirakusa.tienda.data.Formats.size(67_260_453, es))
        assertEquals("150 MB", com.zirakusa.tienda.data.Formats.size(157_286_400, es))
        assertEquals("1.3 GB", com.zirakusa.tienda.data.Formats.size(1_400_000_000, java.util.Locale.US))
        assertEquals(0, com.zirakusa.tienda.data.Formats.percent(-1f)); assertEquals(42, com.zirakusa.tienda.data.Formats.percent(0.42f))
        assertEquals(100, com.zirakusa.tienda.data.Formats.percent(3f))
    }

    /** Store left in the background: coming back reads the catalog again once it is older than five minutes. */
    @Test fun comingBackReadsAStaleCatalogAgain() {
        val engine = FakeEngine()
        var clock = 1_000_000L
        val state = StoreState(engine, scope, "com.zirakusa.tienda", now = { clock }).apply { start() }
        assertEquals(3, state.updates)
        // Clima gets a new version on GitHub meanwhile.
        engine.catalog = Catalog(engine.catalog.apps.map { if (it.id == "clima") it.copy(versionCode = 3, versionName = "0.2.0") else it })
        clock += 60_000; state.resumed()
        assertEquals(3, state.updates)                                    // a minute later: the same catalog
        clock += StoreState.STALE_MS; state.resumed()
        assertEquals(4, state.updates)                                    // later: read again, Clima can be updated
    }

    /** A tap on a screenshot opens the full-screen viewer at that picture; an index outside the list opens nothing. */
    @Test fun screenshotsOpenFullScreen() {
        val shots = (1..3).map { "https://raw.githubusercontent.com/SiriusMagic/QR/main/fastlane/metadata/android/en-US/images/phoneScreenshots/$it.png" }
        val qr = sampleCatalog.apps.last().copy(screenshots = shots)
        val state = StoreState(FakeEngine(Catalog(sampleCatalog.apps.dropLast(1) + qr)), scope, "com.zirakusa.tienda").apply { start() }
        val row = state.rows.single { it.app.id == "qr" }
        state.openScreenshot(row, 5); assertNull(state.gallery)
        state.openScreenshot(row, 1)
        assertEquals("com.zirakusa.qr", state.gallery?.packageName); assertEquals(1, state.gallery?.index); assertEquals(shots, state.gallery?.screenshots)
        state.closeScreenshot(); assertNull(state.gallery)
        state.openScreenshot(state.rows.single { it.app.id == "clima" }, 0); assertNull(state.gallery)
    }

    /** «Acerca de esta app» opens one app's page by package, survives a reload, and closing it closes the viewer too. */
    @Test fun aboutOpensAndCloses() {
        val engine = FakeEngine()
        val state = StoreState(engine, scope, "com.zirakusa.tienda").apply { start() }
        assertNull(state.aboutRow)
        state.openAbout(state.rows.single { it.app.id == "reloj" })
        assertEquals("com.zirakusa.reloj", state.aboutRow?.app?.packageName)
        state.refresh()
        assertEquals("com.zirakusa.reloj", state.aboutRow?.app?.packageName)
        state.closeAbout(); assertNull(state.about); assertNull(state.aboutRow); assertNull(state.gallery)
        assertEquals(34, state.device.sdk)
    }
}
