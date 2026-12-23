package com.app.lumio.owner.feature.signin.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import androidx.core.util.writeBytes
import com.app.lumio.network.AppTokens
import com.app.lumio.network.TokenStorage
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Keeps the tokens in a file, encrypted with a key that never leaves the Android Keystore.
 *
 * The app keeps one instance, because it runs one operation at a time on the file and the key.
 */
class TokenStore(context: Context) : TokenStorage {
    // Android never copies this folder to a cloud backup or to a new device.
    private val file by lazy { AtomicFile(File(context.noBackupFilesDir, "tokens")) }
    private val keyStore by lazy { KeyStore.getInstance(KEYSTORE).apply { load(null) } }

    // Keystore calls and file access block, so they stay off the main thread.
    private val oneAtATime = Dispatchers.IO.limitedParallelism(1)

    override suspend fun save(tokens: AppTokens) = withContext(NonCancellable + oneAtATime) {
        val json = Json.encodeToString(AppTokens.serializer(), tokens).encodeToByteArray()
        try {
            file.writeBytes(encrypt(json))
            // AtomicFile only logs a failed rename, so what counts is what can be read back.
            check(decrypt(file.readFully()).contentEquals(json))
        } catch (_: Exception) {
            erase()
        }
    }

    override suspend fun read(): AppTokens? = withContext(oneAtATime) {
        try {
            Json.decodeFromString(AppTokens.serializer(), decrypt(file.readFully()).decodeToString())
        } catch (_: Exception) {
            // The Keystore throws unchecked exceptions too, so no narrower type covers a lost key.
            null
        }
    }

    override suspend fun clear() = withContext(NonCancellable + oneAtATime) { erase() }

    private fun erase() {
        file.delete()
        try {
            // Without the key, a file that could not be deleted is unreadable too.
            keyStore.deleteEntry(KEY_ALIAS)
        } catch (_: Exception) {
            // The file is deleted already, and the key protects nothing else.
        }
    }

    private fun encrypt(data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        // A new key each time, so a key that stopped working cannot block the next sign-in.
        cipher.init(Cipher.ENCRYPT_MODE, createKey())
        return cipher.iv + cipher.doFinal(data)
    }

    private fun decrypt(data: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            keyStore.getKey(KEY_ALIAS, null),
            GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES),
        )
        return cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES)
    }

    /** Replaces the last key. */
    private fun createKey(): SecretKey {
        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, purposes)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            generateKey()
        }
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "tokens"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
