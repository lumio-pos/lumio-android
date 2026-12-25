package com.app.lumio.owner.feature.account.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LicensesTest {
    @Test
    fun `the parts of one text stand together, in the order of the list`() {
        val files = mapOf(
            "licenses.txt" to "Icons = b.txt\norg.a:one = a.txt\n\norg.b:two = b.txt\n",
            "a.txt" to "Text A",
            "b.txt" to "Text B",
        )

        val expected = listOf(
            License(listOf("Icons", "org.b:two"), listOf("Text B")),
            License(listOf("org.a:one"), listOf("Text A")),
        )
        assertEquals(expected, readLicenses(files::getValue))
    }

    @Test
    fun `a text is split at its blank lines and keeps everything else`() {
        val text = "\n    Title\n  Version 2\n\n \n1. First\n   line\n\n"
        val paragraphs = listOf("    Title\n  Version 2", "1. First\n   line")

        assertEquals(paragraphs, paragraphsOf(text))
        assertEquals(paragraphs, paragraphsOf(text.replace("\n", "\r\n")))
    }

    @Test
    fun `a line that names no text fails`() {
        for (line in listOf("org.a:one", "org.a:one=a.txt", "org.a:one = a.txt = b.txt")) {
            assertThrows(line, IllegalArgumentException::class.java) { readLicenses { line } }
        }
    }

    @Test
    fun `every part of the app has a text that is in the app`() {
        for (license in packed()) assertTrue("${license.parts}", license.paragraphs.isNotEmpty())
    }

    /** The task checkLicenses sees only libraries. */
    @Test
    fun `what comes without a library of its own is listed with its licence`() {
        val titles = mapOf(
            "Plus Jakarta Sans" to "SIL OPEN FONT LICENSE",
            "Phosphor Icons" to "MIT License",
            "Public Suffix List (publicsuffix.org)" to "Mozilla Public License Version 2.0",
        )
        for ((part, title) in titles) {
            val license = packed().single { part in it.parts }
            assertTrue(part, license.paragraphs.any { title in it })
        }
    }

    @Test
    fun `no text is kept that no part names`() {
        val read = mutableSetOf<String>()
        readLicenses { name -> asset(name).also { read += name } }

        assertEquals(TEXTS.list().orEmpty().toSet() + "licenses.txt", read)
    }

    private fun paragraphsOf(text: String) =
        readLicenses { if (it == "licenses.txt") "Icons = a.txt" else text }.single().paragraphs

    private fun packed() = readLicenses(::asset)

    private fun asset(name: String) = (if (name == "licenses.txt") File("src/main/assets") else TEXTS).resolve(name).readText()

    private companion object {
        /** Unit tests run in the folder of the module. */
        val TEXTS = File("../licenses")
    }
}
