package com.app.lumio.owner.feature.signin.data

import androidx.test.platform.app.InstrumentationRegistry
import com.app.lumio.network.AppTokens
import java.io.File
import java.security.KeyStore
import kotlin.time.Instant
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TokenStoreTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.noBackupFilesDir, "tokens")
    private val store = TokenStore(context)

    @Before
    @After
    fun reset() = runBlocking {
        context.noBackupFilesDir.setWritable(true)
        store.clear()
    }

    @Test
    fun aNewInstanceReadsTheStoredTokens() = runBlocking {
        store.save(TOKENS)

        val read = TokenStore(context).read()!!

        assertEquals("the-access-token", read.accessToken)
        assertEquals(TOKENS.accessExpiresAt, read.accessExpiresAt)
        assertEquals("the-refresh-token", read.refreshToken)
        assertEquals(TOKENS.refreshExpiresAt, read.refreshExpiresAt)
    }

    @Test
    fun theFileDoesNotShowTheTokens() = runBlocking {
        store.save(TOKENS)

        val content = file.readBytes().toString(Charsets.ISO_8859_1)

        assertFalse(content.contains("the-access-token"))
        assertFalse(content.contains("the-refresh-token"))
    }

    @Test
    fun clearLeavesNothing() = runBlocking {
        store.save(TOKENS)

        store.clear()

        assertNull(store.read())
        assertEquals(emptyList<String>(), context.noBackupFilesDir.list()!!.filter { it.startsWith("tokens") })
    }

    @Test
    fun damagedDataIsSignedOut() = runBlocking {
        store.save(TOKENS)
        val good = file.readBytes()

        for (bad in listOf(byteArrayOf(), good.copyOf(good.size - 1))) {
            file.writeBytes(bad)
            assertNull(store.read())
        }
    }

    @Test
    fun aLostKeyIsSignedOutUntilTheNextSignIn() = runBlocking {
        store.save(TOKENS)
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry("tokens")

        assertNull(store.read())

        store.save(TOKENS)
        assertEquals("the-access-token", store.read()?.accessToken)
    }

    @Test
    fun aCancelledCallerStillSavesAndClears() = runBlocking {
        launch { cancel(); store.save(TOKENS) }.join()
        assertEquals("the-access-token", store.read()?.accessToken)

        launch { cancel(); store.clear() }.join()
        assertNull(store.read())
    }

    @Test
    fun aFileThatCannotBeDeletedIsUnreadableAfterClear() = runBlocking {
        store.save(TOKENS)
        context.noBackupFilesDir.setWritable(false)

        store.clear()

        assertTrue(file.exists())
        assertNull(store.read())
    }

    @Test
    fun aFailedSaveLeavesNothing() = runBlocking {
        store.save(TOKENS)
        context.noBackupFilesDir.setWritable(false)

        store.save(TOKENS)

        assertNull(store.read())
    }

    private companion object {
        val TOKENS = AppTokens(
            accessToken = "the-access-token",
            accessExpiresAt = Instant.parse("2026-12-19T09:15:00Z"),
            refreshToken = "the-refresh-token",
            refreshExpiresAt = Instant.parse("2027-01-18T09:00:00Z"),
        )
    }
}
