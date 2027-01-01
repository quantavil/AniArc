package com.quantavil.aniarc

import androidx.datastore.preferences.core.preferencesOf
import com.quantavil.aniarc.core.security.PkceSession
import com.quantavil.aniarc.core.security.TokenPair
import com.quantavil.aniarc.core.security.TokenReadResult
import com.quantavil.aniarc.core.security.TokenStore
import com.quantavil.aniarc.core.security.TokenStoreKeyFactory
import com.quantavil.aniarc.core.security.decodePkceSessionFromPrefs
import com.quantavil.aniarc.core.security.decodeTokenResultFromPrefs
import com.quantavil.aniarc.core.security.resolveAeadWithRecovery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException

class TinkEncryptedTokenStoreTest {

    private fun fakeEncrypt(value: String, aad: ByteArray): String {
        val aadString = String(aad, StandardCharsets.UTF_8)
        return "$aadString|$value"
    }

    private fun fakeDecrypt(cipher: String, aad: ByteArray): Result<String> {
        val expectedPrefix = "${String(aad, StandardCharsets.UTF_8)}|"
        return if (cipher.startsWith(expectedPrefix)) {
            Result.success(cipher.removePrefix(expectedPrefix))
        } else {
            Result.failure(GeneralSecurityException("AAD mismatch"))
        }
    }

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

    @Test
    fun decodeTokenResultFromPrefs_readsLegacyMalTokensWhenPrefixedAbsent() {
        val legacyKeys = TokenStoreKeyFactory.legacyKeys
        val legacyAad = TokenStoreKeyFactory.legacyAad
        val prefs = preferencesOf(
            legacyKeys.accessToken to fakeEncrypt("mal-access", legacyAad.accessToken),
            legacyKeys.refreshToken to fakeEncrypt("mal-refresh", legacyAad.refreshToken),
            legacyKeys.expiresAtEpochMs to fakeEncrypt("123456789", legacyAad.expiresAt),
        )

        val result = decodeTokenResultFromPrefs(prefs, TokenStore.DEFAULT_PROVIDER_ID, ::fakeDecrypt)

        assertEquals(
            TokenReadResult.Valid(TokenPair(accessToken = "mal-access", refreshToken = "mal-refresh", expiresAtEpochMs = 123456789L)),
            result,
        )
    }

    @Test
    fun decodeTokenResultFromPrefs_prefersPrefixedMalTokensOverLegacy() {
        val malKeys = TokenStoreKeyFactory.keysFor("mal")
        val malAad = TokenStoreKeyFactory.aadFor("mal")
        val legacyKeys = TokenStoreKeyFactory.legacyKeys
        val legacyAad = TokenStoreKeyFactory.legacyAad
        val prefs = preferencesOf(
            malKeys.accessToken to fakeEncrypt("new-access", malAad.accessToken),
            malKeys.refreshToken to fakeEncrypt("new-refresh", malAad.refreshToken),
            malKeys.expiresAtEpochMs to fakeEncrypt("987654321", malAad.expiresAt),
            legacyKeys.accessToken to fakeEncrypt("old-access", legacyAad.accessToken),
            legacyKeys.refreshToken to fakeEncrypt("old-refresh", legacyAad.refreshToken),
            legacyKeys.expiresAtEpochMs to fakeEncrypt("111", legacyAad.expiresAt),
        )

        val result = decodeTokenResultFromPrefs(prefs, "mal", ::fakeDecrypt)

        assertEquals(
            TokenReadResult.Valid(TokenPair(accessToken = "new-access", refreshToken = "new-refresh", expiresAtEpochMs = 987654321L)),
            result,
        )
    }

    @Test
    fun decodeTokenResultFromPrefs_allowsNullRefreshTokenForNonMalProvider() {
        val keys = TokenStoreKeyFactory.keysFor("anilist")
        val aad = TokenStoreKeyFactory.aadFor("anilist")
        val prefs = preferencesOf(
            keys.accessToken to fakeEncrypt("al-access", aad.accessToken),
            keys.expiresAtEpochMs to fakeEncrypt("999999999", aad.expiresAt),
        )

        val result = decodeTokenResultFromPrefs(prefs, "anilist", ::fakeDecrypt)

        assertEquals(
            TokenReadResult.Valid(TokenPair(accessToken = "al-access", refreshToken = null, expiresAtEpochMs = 999999999L)),
            result,
        )
    }

    @Test
    fun decodeTokenResultFromPrefs_rejectsMissingRefreshTokenForMal() {
        val keys = TokenStoreKeyFactory.keysFor("mal")
        val aad = TokenStoreKeyFactory.aadFor("mal")
        val prefs = preferencesOf(
            keys.accessToken to fakeEncrypt("mal-access", aad.accessToken),
            keys.expiresAtEpochMs to fakeEncrypt("999999999", aad.expiresAt),
        )

        val result = decodeTokenResultFromPrefs(prefs, "mal", ::fakeDecrypt)

        assertEquals(TokenReadResult.Missing, result)
    }

    @Test
    fun decodeTokenResultFromPrefs_isolatesCiphertextAcrossProviders() {
        val malAad = TokenStoreKeyFactory.aadFor("mal")
        val anilistKeys = TokenStoreKeyFactory.keysFor("anilist")
        val prefs = preferencesOf(
            anilistKeys.accessToken to fakeEncrypt("stolen-mal-token", malAad.accessToken),
            anilistKeys.expiresAtEpochMs to fakeEncrypt("999999999", malAad.expiresAt),
        )

        val result = decodeTokenResultFromPrefs(prefs, "anilist", ::fakeDecrypt)

        assertTrue(result is TokenReadResult.Corrupted)
    }

    @Test
    fun decodeTokenResultFromPrefs_doesNotFallbackToLegacyForNonMalProvider() {
        val legacyKeys = TokenStoreKeyFactory.legacyKeys
        val legacyAad = TokenStoreKeyFactory.legacyAad
        val prefs = preferencesOf(
            legacyKeys.accessToken to fakeEncrypt("mal-access", legacyAad.accessToken),
            legacyKeys.refreshToken to fakeEncrypt("mal-refresh", legacyAad.refreshToken),
            legacyKeys.expiresAtEpochMs to fakeEncrypt("123456789", legacyAad.expiresAt),
        )

        val result = decodeTokenResultFromPrefs(prefs, "anilist", ::fakeDecrypt)

        assertEquals(TokenReadResult.Missing, result)
    }

    @Test
    fun decodePkceSessionFromPrefs_fallsBackToLegacyForMalOnly() {
        val legacyKeys = TokenStoreKeyFactory.legacyKeys
        val legacyAad = TokenStoreKeyFactory.legacyAad
        val prefs = preferencesOf(
            legacyKeys.pendingCodeVerifier to fakeEncrypt("verifier-1", legacyAad.pkceVerifier),
            legacyKeys.pendingState to fakeEncrypt("state-1", legacyAad.pkceState),
        )

        val malSession = decodePkceSessionFromPrefs(prefs, "mal") { cipher, aad ->
            fakeDecrypt(cipher, aad).getOrNull()
        }
        val anilistSession = decodePkceSessionFromPrefs(prefs, "anilist") { cipher, aad ->
            fakeDecrypt(cipher, aad).getOrNull()
        }

        assertEquals(PkceSession(codeVerifier = "verifier-1", state = "state-1"), malSession)
        assertNull(anilistSession)
    }
}
