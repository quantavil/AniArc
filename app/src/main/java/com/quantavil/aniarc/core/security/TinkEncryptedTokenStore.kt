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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.inject.Inject
import javax.inject.Singleton

data class TokenPair(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMs: Long,
)

data class PkceSession(
    val codeVerifier: String,
    val state: String,
)

sealed interface TokenReadResult {
    data class Valid(val tokens: TokenPair) : TokenReadResult
    data object Missing : TokenReadResult
    data class Corrupted(val cause: Throwable? = null) : TokenReadResult
}

interface TokenStore {
    suspend fun readTokens(): TokenPair?
    suspend fun readTokenResult(): TokenReadResult = readTokens()?.let { TokenReadResult.Valid(it) } ?: TokenReadResult.Missing
    suspend fun saveTokens(tokens: TokenPair)
    suspend fun clearTokens()
    suspend fun savePkceSession(codeVerifier: String, state: String)
    suspend fun readPkceSession(): PkceSession?
    suspend fun clearPkceSession()
    suspend fun consumePkceSession(): PkceSession?
    fun observeHasTokens(): Flow<Boolean>
}

private val Context.aniArcSecureTokenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aniarc_secure_tokens",
)

@Singleton
class TinkEncryptedTokenStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : TokenStore {
    private val aeadLock = Any()

    @Volatile
    private var cachedAead: Aead? = null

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

    override suspend fun readTokens(): TokenPair? = (readTokenResult() as? TokenReadResult.Valid)?.tokens

    override suspend fun readTokenResult(): TokenReadResult = withContext(Dispatchers.IO) {
        val prefs = context.aniArcSecureTokenDataStore.data.first()
        val accessEncrypted = prefs[Keys.ACCESS_TOKEN] ?: return@withContext TokenReadResult.Missing
        val refreshEncrypted = prefs[Keys.REFRESH_TOKEN] ?: return@withContext TokenReadResult.Missing
        val expiresEncrypted = prefs[Keys.EXPIRES_AT_EPOCH_MS] ?: return@withContext TokenReadResult.Missing

        val accessToken = decryptResult(accessEncrypted, AAD_ACCESS_TOKEN)
            .getOrElse { return@withContext TokenReadResult.Corrupted(it) }
        val refreshToken = decryptResult(refreshEncrypted, AAD_REFRESH_TOKEN)
            .getOrElse { return@withContext TokenReadResult.Corrupted(it) }
        val expiresRaw = decryptResult(expiresEncrypted, AAD_EXPIRES_AT)
            .getOrElse { return@withContext TokenReadResult.Corrupted(it) }
        val expiresAt = expiresRaw.toLongOrNull()
            ?: return@withContext TokenReadResult.Corrupted(IllegalStateException("Malformed token expiration"))
        if (accessToken.isBlank() || refreshToken.isBlank()) {
            return@withContext TokenReadResult.Corrupted(IllegalStateException("Stored token payload is blank"))
        }

        TokenReadResult.Valid(
            TokenPair(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtEpochMs = expiresAt,
            ),
        )
    }

    override suspend fun saveTokens(tokens: TokenPair): Unit = withContext(Dispatchers.IO) {
        val accessCipher = encrypt(tokens.accessToken, AAD_ACCESS_TOKEN)
        val refreshCipher = encrypt(tokens.refreshToken, AAD_REFRESH_TOKEN)
        val expiresCipher = encrypt(tokens.expiresAtEpochMs.toString(), AAD_EXPIRES_AT)

        context.aniArcSecureTokenDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessCipher
            prefs[Keys.REFRESH_TOKEN] = refreshCipher
            prefs[Keys.EXPIRES_AT_EPOCH_MS] = expiresCipher
        }
    }

    override suspend fun clearTokens(): Unit = withContext(Dispatchers.IO) {
        context.aniArcSecureTokenDataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.EXPIRES_AT_EPOCH_MS)
            prefs.remove(Keys.PENDING_CODE_VERIFIER)
            prefs.remove(Keys.PENDING_STATE)
        }
    }

    override suspend fun savePkceSession(codeVerifier: String, state: String): Unit = withContext(Dispatchers.IO) {
        val verifierCipher = encrypt(codeVerifier, AAD_PKCE_VERIFIER)
        val stateCipher = encrypt(state, AAD_PKCE_STATE)

        context.aniArcSecureTokenDataStore.edit { prefs ->
            prefs[Keys.PENDING_CODE_VERIFIER] = verifierCipher
            prefs[Keys.PENDING_STATE] = stateCipher
        }
    }

    override suspend fun readPkceSession(): PkceSession? = withContext(Dispatchers.IO) {
        val prefs = context.aniArcSecureTokenDataStore.data.first()
        val vCipher = prefs[Keys.PENDING_CODE_VERIFIER] ?: return@withContext null
        val sCipher = prefs[Keys.PENDING_STATE] ?: return@withContext null
        val verifier = decrypt(vCipher, AAD_PKCE_VERIFIER) ?: return@withContext null
        val state = decrypt(sCipher, AAD_PKCE_STATE) ?: return@withContext null
        if (verifier.isBlank() || state.isBlank()) return@withContext null
        PkceSession(codeVerifier = verifier, state = state)
    }

    override suspend fun clearPkceSession(): Unit = withContext(Dispatchers.IO) {
        context.aniArcSecureTokenDataStore.edit { prefs ->
            prefs.remove(Keys.PENDING_CODE_VERIFIER)
            prefs.remove(Keys.PENDING_STATE)
        }
    }

    override suspend fun consumePkceSession(): PkceSession? = withContext(Dispatchers.IO) {
        var verifierCipher: String? = null
        var stateCipher: String? = null

        context.aniArcSecureTokenDataStore.edit { prefs ->
            verifierCipher = prefs[Keys.PENDING_CODE_VERIFIER]
            stateCipher = prefs[Keys.PENDING_STATE]
            prefs.remove(Keys.PENDING_CODE_VERIFIER)
            prefs.remove(Keys.PENDING_STATE)
        }

        val vCipher = verifierCipher ?: return@withContext null
        val sCipher = stateCipher ?: return@withContext null
        val verifier = decrypt(vCipher, AAD_PKCE_VERIFIER) ?: return@withContext null
        val state = decrypt(sCipher, AAD_PKCE_STATE) ?: return@withContext null
        if (verifier.isBlank() || state.isBlank()) return@withContext null

        PkceSession(codeVerifier = verifier, state = state)
    }

    override fun observeHasTokens(): Flow<Boolean> = context.aniArcSecureTokenDataStore.data.map { prefs ->
        val accessCipher = prefs[Keys.ACCESS_TOKEN] ?: return@map false
        val refreshCipher = prefs[Keys.REFRESH_TOKEN] ?: return@map false
        val expiresCipher = prefs[Keys.EXPIRES_AT_EPOCH_MS] ?: return@map false
        val access = decrypt(accessCipher, AAD_ACCESS_TOKEN) ?: return@map false
        val refresh = decrypt(refreshCipher, AAD_REFRESH_TOKEN) ?: return@map false
        val expires = decrypt(expiresCipher, AAD_EXPIRES_AT)?.toLongOrNull() ?: return@map false
        access.isNotBlank() && refresh.isNotBlank() && expires >= 0L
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

    private fun decrypt(encodedCiphertext: String, associatedData: ByteArray): String? = decryptResult(encodedCiphertext, associatedData).getOrNull()

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val EXPIRES_AT_EPOCH_MS = stringPreferencesKey("expires_at_epoch_ms")
        val PENDING_CODE_VERIFIER = stringPreferencesKey("pending_code_verifier")
        val PENDING_STATE = stringPreferencesKey("pending_state")
    }

    private companion object {
        const val KEYSET_NAME = "aniarc_token_keyset"
        const val KEYSET_PREF_FILE = "aniarc_token_keyset_prefs"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val MASTER_KEY_ALIAS = "aniarc_master_key"
        const val MASTER_KEY_URI = "android-keystore://$MASTER_KEY_ALIAS"
        const val AES_GCM_KEY_TEMPLATE = "AES256_GCM"

        val AAD_ACCESS_TOKEN = "aniarc:access_token".toByteArray(StandardCharsets.UTF_8)
        val AAD_REFRESH_TOKEN = "aniarc:refresh_token".toByteArray(StandardCharsets.UTF_8)
        val AAD_EXPIRES_AT = "aniarc:expires_at".toByteArray(StandardCharsets.UTF_8)
        val AAD_PKCE_VERIFIER = "aniarc:pkce_verifier".toByteArray(StandardCharsets.UTF_8)
        val AAD_PKCE_STATE = "aniarc:pkce_state".toByteArray(StandardCharsets.UTF_8)
    }
}

internal fun <T> resolveAeadWithRecovery(
    buildAead: () -> T,
    clearCorruptKeyset: () -> Unit,
    onRecoveredFailure: (Throwable) -> Unit = {},
): T = runCatching { buildAead() }.getOrElse { err ->
    onRecoveredFailure(err)
    clearCorruptKeyset()
    buildAead()
}
