package com.quantavil.aniarc

import com.quantavil.aniarc.core.security.resolveAeadWithRecovery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.GeneralSecurityException

class TinkEncryptedTokenStoreTest {

    @Test
    fun resolveAeadWithRecovery_returnsPrimaryWhenKeysetIsHealthy() {
        var cleared = false
        var failed = false

        val result = resolveAeadWithRecovery(
            buildAead = { "healthy-aead" },
            clearCorruptKeyset = { cleared = true },
            onRecoveredFailure = { failed = true },
        )

        assertEquals("healthy-aead", result)
        assertTrue(!cleared)
        assertTrue(!failed)
    }

    @Test
    fun resolveAeadWithRecovery_clearsCorruptKeysetAndRebuildsAfterRestoreFailure() {
        var attempts = 0
        var cleared = 0
        var capturedError: Throwable? = null

        val result = resolveAeadWithRecovery(
            buildAead = {
                attempts += 1
                if (attempts == 1) {
                    throw GeneralSecurityException("Keyset master key missing after backup restore")
                }
                "rebuilt-aead"
            },
            clearCorruptKeyset = { cleared += 1 },
            onRecoveredFailure = { capturedError = it },
        )

        assertEquals("rebuilt-aead", result)
        assertEquals(2, attempts)
        assertEquals(1, cleared)
        assertTrue(capturedError is GeneralSecurityException)
    }

    @Test(expected = GeneralSecurityException::class)
    fun resolveAeadWithRecovery_propagatesIfRebuildStillFails() {
        resolveAeadWithRecovery(
            buildAead = { throw GeneralSecurityException("Unrecoverable keystore error") },
            clearCorruptKeyset = { },
        )
    }
}
