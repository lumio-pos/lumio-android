package com.app.lumio.owner.feature.account.ui.about

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.ScreenRule
import com.app.lumio.owner.feature.account.data.License
import com.app.lumio.owner.texts
import com.app.lumio.owner.waitUntil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AboutScreenTest {
    @get:Rule
    val screen = ScreenRule()

    private val opened = mutableListOf<String>()
    private var hasBrowser = true
    private var licensePages = 0
    private var backs = 0
    private lateinit var saved: SaveableStateRegistry

    @Test
    fun thePageNamesTheVersion() = runBlocking(Dispatchers.Main) {
        showAbout()

        waitForTexts("Tentang aplikasi", "Lumio Owner", "Versi 1.2.3 (45)")
    }

    @Test
    fun eachRowIsOneButtonThatReadsItsTitleAndItsDetail() = runBlocking(Dispatchers.Main) {
        showAbout()

        val rows = listOf(
            listOf(TERMS, "Dibuka di browser"),
            listOf(PRIVACY, "Dibuka di browser"),
            listOf(LICENSES, "Komponen sumber terbuka di aplikasi ini"),
        )
        waitUntil(rows) {
            screen.nodes().filter { it.isButton() && it.texts().isNotEmpty() }.map { it.texts() }
        }
    }

    @Test
    fun theLinksOpenTheirAddresses() = runBlocking(Dispatchers.Main) {
        showAbout()
        waitForTexts(TERMS, PRIVACY)

        screen.tap(TERMS)
        screen.tap(PRIVACY)

        assertEquals(
            listOf("https://lumiopos.com/syarat-layanan", "https://lumiopos.com/kebijakan-privasi"),
            opened,
        )
    }

    @Test
    fun aPhoneWithoutABrowserNamesTheAddressUntilALinkOpens() = runBlocking(Dispatchers.Main) {
        showAbout()
        waitForTexts(TERMS)

        hasBrowser = false
        screen.tap(TERMS)
        waitUntil(listOf(NO_BROWSER_FOR_TERMS)) { messages() }
        screen.tap(PRIVACY)
        waitUntil(listOf(NO_BROWSER_FOR_PRIVACY)) { messages() }

        hasBrowser = true
        screen.tap(TERMS)
        waitUntil(emptyList()) { messages() }
    }

    @Test
    fun aRestoredPageStillNamesTheAddress() = runBlocking(Dispatchers.Main) {
        showAbout()
        waitForTexts(PRIVACY)
        hasBrowser = false
        screen.tap(PRIVACY)
        waitUntil(listOf(NO_BROWSER_FOR_PRIVACY)) { messages() }

        showAbout(restored = saved.performSave())

        waitUntil(listOf(NO_BROWSER_FOR_PRIVACY)) { messages() }
    }

    @Test
    fun theLastRowOpensTheLicencesAndTheArrowLeadsBack() = runBlocking(Dispatchers.Main) {
        showAbout()
        waitForTexts(LICENSES)

        screen.tap(LICENSES)
        assertEquals(1, licensePages)
        assertEquals(emptyList<String>(), opened)

        tapBack()
        assertEquals(1, backs)
    }

    @Test
    fun aLicenceShowsAllItsPartsAndItsWholeText() = runBlocking(Dispatchers.Main) {
        val licenses = listOf(
            License(listOf("Phosphor Icons", "org.example:first"), listOf("MIT License", "Permission is granted.")),
            License(listOf("org.example:second"), listOf("Apache License")),
        )
        showLicenses(licenses)

        waitUntil(true) {
            val texts = screen.texts().joinToString("\n")
            licenses.flatMap { it.parts + it.paragraphs }.all { it in texts }
        }
    }

    /** Else the card of a short line is only as wide as that line. */
    @Test
    fun everyLineOfALicenceIsAsWideAsTheCard() = runBlocking(Dispatchers.Main) {
        val lines = listOf("Phosphor Icons", "MIT", "Permission is granted. ".repeat(20).trim())
        showLicenses(listOf(License(parts = lines.take(1), paragraphs = lines.drop(1))))
        waitForTexts(*lines.toTypedArray())

        val widths = screen.nodes().filter { node -> node.texts().any { it in lines + HEADS } }.map { it.size.width }

        assertEquals(lines.size + HEADS.size, widths.size)
        assertEquals(1, widths.distinct().size)
    }

    @Test
    fun theLicencesCanBeLeftWhileTheyLoad() = runBlocking(Dispatchers.Main) {
        showLicenses(null)
        waitForTexts(LICENSES)
        assertEquals(listOf(LICENSES), screen.texts())

        tapBack()

        assertEquals(1, backs)
    }

    private fun showAbout(restored: Map<String, List<Any?>>? = null) {
        saved = SaveableStateRegistry(restored) { true }
        screen.show {
            CompositionLocalProvider(LocalSaveableStateRegistry provides saved) {
                LumioTheme {
                    AboutScreen(
                        version = "1.2.3",
                        versionCode = "45",
                        onOpen = { address ->
                            if (hasBrowser) opened += address
                            hasBrowser
                        },
                        onLicenses = { licensePages++ },
                        onBack = { backs++ },
                        contentPadding = PaddingValues(),
                    )
                }
            }
        }
    }

    private fun showLicenses(licenses: List<License>?) = screen.show {
        LumioTheme { LicensesScreen(licenses, onBack = { backs++ }, contentPadding = PaddingValues()) }
    }

    private suspend fun waitForTexts(vararg expected: String) =
        waitUntil(emptyList()) { expected.filter { it !in screen.texts() } }

    private fun messages() = screen.texts().filter { it.startsWith("Browser tidak ditemukan.") }

    private fun SemanticsNode.isButton() =
        config.getOrNull(SemanticsProperties.Role) == Role.Button && SemanticsActions.OnClick in config

    private fun tapBack() = screen.nodes()
        .single { "Kembali" in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
        .config[SemanticsActions.OnClick].action!!.invoke()

    private companion object {
        const val TERMS = "Syarat layanan"
        const val PRIVACY = "Kebijakan privasi"
        const val LICENSES = "Lisensi pihak ketiga"
        val HEADS = listOf("Komponen", "Teks lisensi")
        const val NO_BROWSER_FOR_TERMS =
            "Browser tidak ditemukan. Buka lumiopos.com/syarat-layanan lewat perangkat lain."
        const val NO_BROWSER_FOR_PRIVACY =
            "Browser tidak ditemukan. Buka lumiopos.com/kebijakan-privasi lewat perangkat lain."
    }
}
