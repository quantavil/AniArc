package com.quantavil.aniarc.core.security

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class TokenPair(val accessToken: String, val refreshToken: String? = null, val expiresAtEpochMs: Long)

data class PkceSession(val codeVerifier: String, val state: String, val createdAtEpochMs: Long = 0L)

sealed interface TokenReadResult {
    data class Valid(val tokens: TokenPair) : TokenReadResult
    data object Missing : TokenReadResult
    data class Corrupted(val cause: Throwable? = null) : TokenReadResult
}

interface TokenStore {
    suspend fun readTokens(): TokenPair? = readTokens(DEFAULT_PROVIDER_ID)
    suspend fun readTokenResult(): TokenReadResult = readTokenResult(DEFAULT_PROVIDER_ID)
    suspend fun saveTokens(tokens: TokenPair) = saveTokens(DEFAULT_PROVIDER_ID, tokens)
    suspend fun clearTokens() = clearTokens(DEFAULT_PROVIDER_ID)
    suspend fun savePkceSession(codeVerifier: String, state: String) = savePkceSession(DEFAULT_PROVIDER_ID, codeVerifier, state)
    suspend fun readPkceSession(): PkceSession? = readPkceSession(DEFAULT_PROVIDER_ID)
    suspend fun clearPkceSession() = clearPkceSession(DEFAULT_PROVIDER_ID)
    suspend fun consumePkceSession(): PkceSession? = consumePkceSession(DEFAULT_PROVIDER_ID)
    fun observeHasTokens(): Flow<Boolean?> = observeHasTokens(DEFAULT_PROVIDER_ID)

    suspend fun readTokens(providerId: String): TokenPair? = if (providerId == DEFAULT_PROVIDER_ID) readTokens() else null

    suspend fun readTokenResult(providerId: String): TokenReadResult = readTokens(providerId)
        ?.let { TokenReadResult.Valid(it) }
        ?: TokenReadResult.Missing

    suspend fun saveTokens(providerId: String, tokens: TokenPair, requireRefreshToken: Boolean = providerId == DEFAULT_PROVIDER_ID) {
        if (providerId == DEFAULT_PROVIDER_ID) {
            saveTokens(tokens)
        }
    }

    suspend fun clearTokens(providerId: String) {
        if (providerId == DEFAULT_PROVIDER_ID) {
            clearTokens()
        }
    }

    suspend fun savePkceSession(providerId: String, codeVerifier: String, state: String) {
        if (providerId == DEFAULT_PROVIDER_ID) {
            savePkceSession(codeVerifier, state)
        }
    }

    suspend fun readPkceSession(providerId: String): PkceSession? = if (providerId == DEFAULT_PROVIDER_ID) readPkceSession() else null

    suspend fun clearPkceSession(providerId: String) {
        if (providerId == DEFAULT_PROVIDER_ID) {
            clearPkceSession()
        }
    }

    suspend fun consumePkceSession(providerId: String): PkceSession? = if (providerId == DEFAULT_PROVIDER_ID) consumePkceSession() else null

    fun observeHasTokens(providerId: String): Flow<Boolean?> = if (providerId == DEFAULT_PROVIDER_ID) observeHasTokens() else flowOf(false)

    companion object {
        const val DEFAULT_PROVIDER_ID = "mal"
        const val PKCE_SESSION_TTL_MS: Long = 10L * 60L * 1000L
    }
}

private val Context.aniArcSecureTokenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aniarc_secure_tokens",
)

internal data class ProviderTokenKeys(
    val accessToken: Preferences.Key<String>,
    val refreshToken: Preferences.Key<String>,
    val expiresAtEpochMs: Preferences.Key<String>,
    val pendingCodeVerifier: Preferences.Key<String>,
    val pendingState: Preferences.Key<String>,
    val pendingCreatedAtEpochMs: Preferences.Key<String>,
)

internal data class ProviderAad(
    val accessToken: ByteArray,
    val refreshToken: ByteArray,
    val expiresAt: ByteArray,
    val pkceVerifier: ByteArray,
    val pkceState: ByteArray,
    val pkceCreatedAt: ByteArray,
)

internal object TokenStoreKeyFactory {
    fun normalizeProviderId(providerId: String): String {
        val trimmed = providerId.trim().lowercase(Locale.ROOT)
        require(trimmed.isNotBlank()) { "providerId must not be blank" }
        return trimmed
    }

    fun keysFor(providerId: String): ProviderTokenKeys {
        val id = normalizeProviderId(providerId)
        return ProviderTokenKeys(
            accessToken = stringPreferencesKey("${id}_access_token"),
            refreshToken = stringPreferencesKey("${id}_refresh_token"),
            expiresAtEpochMs = stringPreferencesKey("${id}_expires_at_epoch_ms"),
            pendingCodeVerifier = stringPreferencesKey("${id}_pending_code_verifier"),
            pendingState = stringPreferencesKey("${id}_pending_state"),
            pendingCreatedAtEpochMs = stringPreferencesKey("${id}_pending_created_at_epoch_ms"),
        )
    }

    fun aadFor(providerId: String): ProviderAad {
        val id = normalizeProviderId(providerId)
        return ProviderAad(
            accessToken = "aniarc:$id:access_token".toByteArray(StandardCharsets.UTF_8),
            refreshToken = "aniarc:$id:refresh_token".toByteArray(StandardCharsets.UTF_8),
            expiresAt = "aniarc:$id:expires_at".toByteArray(StandardCharsets.UTF_8),
            pkceVerifier = "aniarc:$id:pkce_verifier".toByteArray(StandardCharsets.UTF_8),
            pkceState = "aniarc:$id:pkce_state".toByteArray(StandardCharsets.UTF_8),
            pkceCreatedAt = "aniarc:$id:pkce_created_at".toByteArray(StandardCharsets.UTF_8),
        )
    }

    val legacyKeys: ProviderTokenKeys = ProviderTokenKeys(
        accessToken = stringPreferencesKey("access_token"),
        refreshToken = stringPreferencesKey("refresh_token"),
        expiresAtEpochMs = stringPreferencesKey("expires_at_epoch_ms"),
        pendingCodeVerifier = stringPreferencesKey("pending_code_verifier"),
        pendingState = stringPreferencesKey("pending_state"),
        pendingCreatedAtEpochMs = stringPreferencesKey("pending_created_at_epoch_ms"),
    )

    val legacyAad: ProviderAad = ProviderAad(
        accessToken = "aniarc:access_token".toByteArray(StandardCharsets.UTF_8),
        refreshToken = "aniarc:refresh_token".toByteArray(StandardCharsets.UTF_8),
        expiresAt = "aniarc:expires_at".toByteArray(StandardCharsets.UTF_8),
        pkceVerifier = "aniarc:pkce_verifier".toByteArray(StandardCharsets.UTF_8),
        pkceState = "aniarc:pkce_state".toByteArray(StandardCharsets.UTF_8),
        pkceCreatedAt = "aniarc:pkce_created_at".toByteArray(StandardCharsets.UTF_8),
    )
}

@Singleton
class TinkEncryptedTokenStore @Inject constructor(@ApplicationContext private val context: Context) : TokenStore {
    private val aeadLock = Any()

    @Volatile
    private var cachedAead: Aead? = null

    @Volatile
    private var keysetResetPending: Boolean = false

    private fun buildAead(): Aead {
        val keysetHandle = AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NAME, KEYSET_PREF_FILE)
            .withKeyTemplate(KeyTemplates.get(AES_GCM_KEY_TEMPLATE))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
        return keysetHandle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private fun getAead(): Aead {
        cachedAead?.let { return it }
        return synchronized(aeadLock) {
            cachedAead?.let { return@synchronized it }
            AeadConfig.register()
            resolveAeadWithRecovery(
                buildAead = ::buildAead,
                clearCorruptKeyset = {
                    keysetResetPending = true
                    context.deleteSharedPreferences(KEYSET_PREF_FILE)
                    runCatching {
                        KeyStore.getInstance(ANDROID_KEYSTORE).apply {
                            load(null)
                            deleteEntry(MASTER_KEY_ALIAS)
                        }
                    }.onFailure { ksErr ->
                        Timber.w(ksErr, "Failed to delete stale AndroidKeyStore master key")
                    }
                },
                onRecoveredFailure = { err ->
                    Timber.e(err, "Tink keyset corrupted; resetting secure token store")
                },
            ).also { cachedAead = it }
        }
    }

    override suspend fun readTokens(providerId: String): TokenPair? = (readTokenResult(providerId) as? TokenReadResult.Valid)?.tokens

    override suspend fun readTokenResult(providerId: String): TokenReadResult = withContext(Dispatchers.IO) {
        prepareStore()
        decodeTokenResultFromPrefs(
            prefs = context.aniArcSecureTokenDataStore.data.first(),
            providerId = providerId,
            decrypt = ::decryptResult,
        )
    }

    private suspend fun prepareStore() {
        getAead()
        if (keysetResetPending) {
            context.aniArcSecureTokenDataStore.edit { prefs ->
                if (keysetResetPending) {
                    prefs.clear()
                    keysetResetPending = false
                }
            }
        }
    }

    override suspend fun saveTokens(providerId: String, tokens: TokenPair, requireRefreshToken: Boolean): Unit =
        withContext(Dispatchers.IO) {
            prepareStore()
            val normalizedProviderId = TokenStoreKeyFactory.normalizeProviderId(providerId)
            val keys = TokenStoreKeyFactory.keysFor(normalizedProviderId)
            val aad = TokenStoreKeyFactory.aadFor(normalizedProviderId)

            require(tokens.accessToken.isNotBlank()) { "accessToken must not be blank" }
            require(tokens.expiresAtEpochMs >= 0L) { "expiresAtEpochMs must be non-negative" }
            val refreshToken = tokens.refreshToken?.takeIf { it.isNotBlank() }
            if (requireRefreshToken) {
                require(refreshToken != null) { "refreshToken must not be blank for provider $normalizedProviderId" }
            }

            val accessCipher = encrypt(tokens.accessToken, aad.accessToken)
            val refreshCipher = refreshToken?.let { encrypt(it, aad.refreshToken) }
            val expiresCipher = encrypt(tokens.expiresAtEpochMs.toString(), aad.expiresAt)

            context.aniArcSecureTokenDataStore.edit { prefs ->
                prefs[keys.accessToken] = accessCipher
                if (refreshCipher != null) {
                    prefs[keys.refreshToken] = refreshCipher
                } else {
                    prefs.remove(keys.refreshToken)
                }
                prefs[keys.expiresAtEpochMs] = expiresCipher
                if (normalizedProviderId == TokenStore.DEFAULT_PROVIDER_ID) {
                    prefs.remove(TokenStoreKeyFactory.legacyKeys.accessToken)
                    prefs.remove(TokenStoreKeyFactory.legacyKeys.refreshToken)
                    prefs.remove(TokenStoreKeyFactory.legacyKeys.expiresAtEpochMs)
                }
            }
        }

    override suspend fun clearTokens(providerId: String): Unit = withContext(Dispatchers.IO) {
        prepareStore()
        val normalizedProviderId = TokenStoreKeyFactory.normalizeProviderId(providerId)
        val keys = TokenStoreKeyFactory.keysFor(normalizedProviderId)

        context.aniArcSecureTokenDataStore.edit { prefs ->
            prefs.remove(keys.accessToken)
            prefs.remove(keys.refreshToken)
            prefs.remove(keys.expiresAtEpochMs)
            prefs.remove(keys.pendingCodeVerifier)
            prefs.remove(keys.pendingState)
            prefs.remove(keys.pendingCreatedAtEpochMs)
            if (normalizedProviderId == TokenStore.DEFAULT_PROVIDER_ID) {
                prefs.remove(TokenStoreKeyFactory.legacyKeys.accessToken)
                prefs.remove(TokenStoreKeyFactory.legacyKeys.refreshToken)
                prefs.remove(TokenStoreKeyFactory.legacyKeys.expiresAtEpochMs)
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingCodeVerifier)
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingState)
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingCreatedAtEpochMs)
            }
        }
    }

    override suspend fun savePkceSession(providerId: String, codeVerifier: String, state: String): Unit = withContext(Dispatchers.IO) {
        prepareStore()
        val normalizedProviderId = TokenStoreKeyFactory.normalizeProviderId(providerId)
        val keys = TokenStoreKeyFactory.keysFor(normalizedProviderId)
        val aad = TokenStoreKeyFactory.aadFor(normalizedProviderId)

        val verifierCipher = encrypt(codeVerifier, aad.pkceVerifier)
        val stateCipher = encrypt(state, aad.pkceState)
        val createdAtCipher = encrypt(System.currentTimeMillis().toString(), aad.pkceCreatedAt)

        context.aniArcSecureTokenDataStore.edit { prefs ->
            prefs[keys.pendingCodeVerifier] = verifierCipher
            prefs[keys.pendingState] = stateCipher
            prefs[keys.pendingCreatedAtEpochMs] = createdAtCipher
            if (normalizedProviderId == TokenStore.DEFAULT_PROVIDER_ID) {
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingCodeVerifier)
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingState)
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingCreatedAtEpochMs)
            }
        }
    }

    override suspend fun readPkceSession(providerId: String): PkceSession? = withContext(Dispatchers.IO) {
        prepareStore()
        decodePkceSessionFromPrefs(
            prefs = context.aniArcSecureTokenDataStore.data.first(),
            providerId = providerId,
            decrypt = ::decrypt,
        )
    }

    override suspend fun clearPkceSession(providerId: String): Unit = withContext(Dispatchers.IO) {
        prepareStore()
        val normalizedProviderId = TokenStoreKeyFactory.normalizeProviderId(providerId)
        val keys = TokenStoreKeyFactory.keysFor(normalizedProviderId)

        context.aniArcSecureTokenDataStore.edit { prefs ->
            prefs.remove(keys.pendingCodeVerifier)
            prefs.remove(keys.pendingState)
            prefs.remove(keys.pendingCreatedAtEpochMs)
            if (normalizedProviderId == TokenStore.DEFAULT_PROVIDER_ID) {
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingCodeVerifier)
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingState)
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingCreatedAtEpochMs)
            }
        }
    }

    override suspend fun consumePkceSession(providerId: String): PkceSession? = withContext(Dispatchers.IO) {
        prepareStore()
        val normalizedProviderId = TokenStoreKeyFactory.normalizeProviderId(providerId)
        val keys = TokenStoreKeyFactory.keysFor(normalizedProviderId)
        val aad = TokenStoreKeyFactory.aadFor(normalizedProviderId)

        var verifierCipher: String? = null
        var stateCipher: String? = null
        var createdAtCipher: String? = null
        var legacyVerifierCipher: String? = null
        var legacyStateCipher: String? = null
        var legacyCreatedAtCipher: String? = null

        context.aniArcSecureTokenDataStore.edit { prefs ->
            verifierCipher = prefs[keys.pendingCodeVerifier]
            stateCipher = prefs[keys.pendingState]
            createdAtCipher = prefs[keys.pendingCreatedAtEpochMs]
            prefs.remove(keys.pendingCodeVerifier)
            prefs.remove(keys.pendingState)
            prefs.remove(keys.pendingCreatedAtEpochMs)
            if (normalizedProviderId == TokenStore.DEFAULT_PROVIDER_ID) {
                legacyVerifierCipher = prefs[TokenStoreKeyFactory.legacyKeys.pendingCodeVerifier]
                legacyStateCipher = prefs[TokenStoreKeyFactory.legacyKeys.pendingState]
                legacyCreatedAtCipher = prefs[TokenStoreKeyFactory.legacyKeys.pendingCreatedAtEpochMs]
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingCodeVerifier)
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingState)
                prefs.remove(TokenStoreKeyFactory.legacyKeys.pendingCreatedAtEpochMs)
            }
        }

        decodePkceSessionEntry(
            verifierCipher = verifierCipher,
            stateCipher = stateCipher,
            createdAtCipher = createdAtCipher,
            aad = aad,
            decrypt = ::decrypt,
        ) ?: if (normalizedProviderId == TokenStore.DEFAULT_PROVIDER_ID) {
            decodePkceSessionEntry(
                verifierCipher = legacyVerifierCipher,
                stateCipher = legacyStateCipher,
                createdAtCipher = legacyCreatedAtCipher,
                aad = TokenStoreKeyFactory.legacyAad,
                decrypt = ::decrypt,
            )
        } else {
            null
        }
    }

    override fun observeHasTokens(providerId: String): Flow<Boolean?> =
        context.aniArcSecureTokenDataStore.data.map<Preferences, Boolean?> { prefs ->
            prepareStore()
            decodeTokenResultFromPrefs(
                prefs = prefs,
                providerId = providerId,
                decrypt = ::decryptResult,
            ) is TokenReadResult.Valid
        }.catch { error ->
            if (error is kotlinx.coroutines.CancellationException) throw error
            Timber.w(error, "Failed to read encrypted token store for %s; preserving session state", providerId)
            emit(null)
        }.flowOn(Dispatchers.IO)

    private fun encrypt(plaintext: String, associatedData: ByteArray): String {
        val ciphertext = getAead().encrypt(
            plaintext.toByteArray(StandardCharsets.UTF_8),
            associatedData,
        )
        return Base64.encodeToString(ciphertext, Base64.NO_WRAP)
    }

    private fun decryptResult(encodedCiphertext: String, associatedData: ByteArray): Result<String> = runCatching {
        val ciphertext = Base64.decode(encodedCiphertext, Base64.NO_WRAP)
        val plaintext = getAead().decrypt(ciphertext, associatedData)
        String(plaintext, StandardCharsets.UTF_8)
    }

    private fun decrypt(encodedCiphertext: String, associatedData: ByteArray): String? =
        decryptResult(encodedCiphertext, associatedData).getOrNull()

    private companion object {
        const val KEYSET_NAME = "aniarc_token_keyset"
        const val KEYSET_PREF_FILE = "aniarc_token_keyset_prefs"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val MASTER_KEY_ALIAS = "aniarc_master_key"
        const val MASTER_KEY_URI = "android-keystore://$MASTER_KEY_ALIAS"
        const val AES_GCM_KEY_TEMPLATE = "AES256_GCM"
    }
}

internal fun decodeTokenResultFromPrefs(
    prefs: Preferences,
    providerId: String,
    decrypt: (encodedCiphertext: String, associatedData: ByteArray) -> Result<String>,
): TokenReadResult {
    val normalizedProviderId = TokenStoreKeyFactory.normalizeProviderId(providerId)
    val keys = TokenStoreKeyFactory.keysFor(normalizedProviderId)
    val aad = TokenStoreKeyFactory.aadFor(normalizedProviderId)
    val requireRefreshToken = normalizedProviderId == TokenStore.DEFAULT_PROVIDER_ID

    val primaryResult = decodeTokenEntry(
        prefs = prefs,
        keys = keys,
        aad = aad,
        requireRefreshToken = requireRefreshToken,
        decrypt = decrypt,
    )

    if (normalizedProviderId != TokenStore.DEFAULT_PROVIDER_ID || primaryResult !is TokenReadResult.Missing) {
        return primaryResult
    }

    // Fall back to legacy unprefixed MAL keys so currently signed-in users are never logged out.
    return decodeTokenEntry(
        prefs = prefs,
        keys = TokenStoreKeyFactory.legacyKeys,
        aad = TokenStoreKeyFactory.legacyAad,
        requireRefreshToken = true,
        decrypt = decrypt,
    )
}

private fun decodeTokenEntry(
    prefs: Preferences,
    keys: ProviderTokenKeys,
    aad: ProviderAad,
    requireRefreshToken: Boolean,
    decrypt: (encodedCiphertext: String, associatedData: ByteArray) -> Result<String>,
): TokenReadResult {
    val accessEncrypted = prefs[keys.accessToken] ?: return TokenReadResult.Missing
    val expiresEncrypted = prefs[keys.expiresAtEpochMs] ?: return TokenReadResult.Missing
    val refreshEncrypted = prefs[keys.refreshToken]
    if (requireRefreshToken && refreshEncrypted == null) {
        return TokenReadResult.Missing
    }

    val accessToken = decrypt(accessEncrypted, aad.accessToken)
        .getOrElse { return TokenReadResult.Corrupted(it) }
    val refreshToken = if (refreshEncrypted != null) {
        decrypt(refreshEncrypted, aad.refreshToken)
            .getOrElse { return TokenReadResult.Corrupted(it) }
    } else {
        null
    }
    val expiresRaw = decrypt(expiresEncrypted, aad.expiresAt)
        .getOrElse { return TokenReadResult.Corrupted(it) }
    val expiresAt = expiresRaw.toLongOrNull()
        ?: return TokenReadResult.Corrupted(IllegalStateException("Malformed token expiration"))

    if (accessToken.isBlank() || expiresAt < 0L) {
        return TokenReadResult.Corrupted(IllegalStateException("Stored token payload is invalid"))
    }
    if (requireRefreshToken && refreshToken.isNullOrBlank()) {
        return TokenReadResult.Corrupted(IllegalStateException("Stored token payload is invalid"))
    }

    return TokenReadResult.Valid(
        TokenPair(
            accessToken = accessToken,
            refreshToken = refreshToken?.takeIf { it.isNotBlank() },
            expiresAtEpochMs = expiresAt,
        ),
    )
}

internal fun decodePkceSessionFromPrefs(
    prefs: Preferences,
    providerId: String,
    decrypt: (encodedCiphertext: String, associatedData: ByteArray) -> String?,
): PkceSession? {
    val normalizedProviderId = TokenStoreKeyFactory.normalizeProviderId(providerId)
    val keys = TokenStoreKeyFactory.keysFor(normalizedProviderId)
    val aad = TokenStoreKeyFactory.aadFor(normalizedProviderId)

    val primary = decodePkceSessionEntry(
        verifierCipher = prefs[keys.pendingCodeVerifier],
        stateCipher = prefs[keys.pendingState],
        createdAtCipher = prefs[keys.pendingCreatedAtEpochMs],
        aad = aad,
        decrypt = decrypt,
    )
    if (primary != null || normalizedProviderId != TokenStore.DEFAULT_PROVIDER_ID) {
        return primary
    }

    return decodePkceSessionEntry(
        verifierCipher = prefs[TokenStoreKeyFactory.legacyKeys.pendingCodeVerifier],
        stateCipher = prefs[TokenStoreKeyFactory.legacyKeys.pendingState],
        createdAtCipher = prefs[TokenStoreKeyFactory.legacyKeys.pendingCreatedAtEpochMs],
        aad = TokenStoreKeyFactory.legacyAad,
        decrypt = decrypt,
    )
}

private fun decodePkceSessionEntry(
    verifierCipher: String?,
    stateCipher: String?,
    createdAtCipher: String?,
    aad: ProviderAad,
    decrypt: (encodedCiphertext: String, associatedData: ByteArray) -> String?,
): PkceSession? {
    val vCipher = verifierCipher ?: return null
    val sCipher = stateCipher ?: return null
    val verifier = decrypt(vCipher, aad.pkceVerifier) ?: return null
    val state = decrypt(sCipher, aad.pkceState) ?: return null
    if (verifier.isBlank() || state.isBlank()) return null
    val createdAtEpochMs = createdAtCipher
        ?.let { decrypt(it, aad.pkceCreatedAt) }
        ?.toLongOrNull()
        ?.takeIf { it > 0L }
        ?: 0L
    return PkceSession(
        codeVerifier = verifier,
        state = state,
        createdAtEpochMs = createdAtEpochMs,
    )
}

internal fun <T> resolveAeadWithRecovery(
    buildAead: () -> T,
    clearCorruptKeyset: () -> Unit,
    onRecoveredFailure: (Throwable) -> Unit = {},
): T {
    val firstFailure = try {
        return buildAead()
    } catch (err: GeneralSecurityException) {
        err
    } catch (err: IOException) {
        err
    }
    onRecoveredFailure(firstFailure)
    val secondFailure = try {
        return buildAead()
    } catch (err: GeneralSecurityException) {
        err
    } catch (err: IOException) {
        err
    }
    // Persistent keyset/provider failure: reset the keystore-backed keyset and rebuild once.
    Timber.w(secondFailure, "Retrying Tink AEAD after clearing corrupt keyset")
    clearCorruptKeyset()
    return buildAead()
}
