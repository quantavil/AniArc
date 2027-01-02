package com.quantavil.aniarc.core.network.anilist

import android.net.Uri
import androidx.core.net.toUri
import com.quantavil.aniarc.BuildConfig
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.security.TokenPair
import com.quantavil.aniarc.core.security.TokenStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

class AniListAuthCancelledException(message: String = "AniList authorization cancelled") : Exception(message)

open class AniListAuthException(message: String) : Exception(message)

class AniListStateMismatchException : AniListAuthException("AniList OAuth state mismatch")

class AniListSessionExpiredException : AniListAuthException("AniList sign-in session expired. Please try again.")

@Singleton
class AniListAuthManager internal constructor(
    private val tokenStore: TokenStore,
    private val clientIdProvider: () -> String,
    private val clockMs: () -> Long,
) {
    @Inject
    constructor(
        tokenStore: TokenStore,
    ) : this(
        tokenStore = tokenStore,
        clientIdProvider = { BuildConfig.ANILIST_CLIENT_ID },
        clockMs = System::currentTimeMillis,
    )

    private val callbackMutex = Mutex()

    private val _sessionExpiredPending = MutableStateFlow(false)
    val sessionExpired: Flow<Unit> = _sessionExpiredPending
        .filter { it }
        .map { }

    private val _pendingCallbackUri = MutableStateFlow<Uri?>(null)
    val pendingCallbackUri: StateFlow<Uri?> = _pendingCallbackUri.asStateFlow()

    val isClientIdConfigured: Boolean
        get() = clientIdProvider().isNotBlank()

    fun onCallbackReceived(uri: Uri) {
        _pendingCallbackUri.value = uri
    }

    fun consumePendingCallbackUri(): Uri? {
        val current = _pendingCallbackUri.value
        _pendingCallbackUri.value = null
        return current
    }

    fun observeHasTokens(): Flow<Boolean> = tokenStore.observeHasTokens(PROVIDER_ID)

    fun acknowledgeSessionExpired() {
        _sessionExpiredPending.value = false
    }

    suspend fun createAuthorizationUrl(): String {
        val clientId = clientIdProvider()
        require(clientId.isNotBlank()) { "ANILIST_CLIENT_ID is not configured" }
        val nonce = generateNonce()
        tokenStore.savePkceSession(
            providerId = PROVIDER_ID,
            codeVerifier = IMPLICIT_FLOW_MARKER,
            state = nonce,
        )
        return buildAuthorizeUrl(clientId = clientId, state = nonce)
    }

    suspend fun createAuthorizationUri(): Uri = createAuthorizationUrl().toUri()

    suspend fun handleCallbackUri(uri: Uri): Result<TokenPair> = handleCallbackFragment(
        rawFragment = uri.encodedFragment,
        rawQuery = uri.encodedQuery,
    )

    suspend fun handleCallbackFragment(rawFragment: String?, rawQuery: String?): Result<TokenPair> = callbackMutex.withLock {
        val pendingSession = tokenStore.readPkceSession(PROVIDER_ID)
            ?: return@withLock Result.failure(IllegalStateException("No pending AniList sign-in session"))
        if (isPkceSessionExpired(pendingSession)) {
            _pendingCallbackUri.value = null
            tokenStore.clearPkceSession(PROVIDER_ID)
            return@withLock Result.failure(AniListSessionExpiredException())
        }

        val params = runCatching {
            buildMap {
                putAll(parseParams(rawQuery))
                putAll(parseParams(rawFragment))
            }
        }.getOrElse {
            return@withLock Result.failure(AniListAuthException("Malformed AniList callback URI"))
        }

        val returnedState = params["state"]
        if (returnedState.isNullOrBlank() || !constantTimeEquals(returnedState, pendingSession.state)) {
            // Preserve the active sign-in session on unsolicited or mismatched callbacks.
            return@withLock Result.failure(AniListStateMismatchException())
        }
        tokenStore.clearPkceSession(PROVIDER_ID)

        val error = params["error"]
        if (!error.isNullOrBlank()) {
            return@withLock if (error == "access_denied") {
                Result.failure(AniListAuthCancelledException())
            } else {
                val description = params["error_description"]?.takeIf { it.isNotBlank() }
                Result.failure(AniListAuthException(description ?: error))
            }
        }

        val accessToken = params["access_token"]?.takeIf { it.isNotBlank() }
            ?: return@withLock Result.failure(AniListAuthException("Missing access token in AniList callback"))

        val expiresInSec = params["expires_in"]
            ?.toLongOrNull()
            ?.coerceIn(MIN_EXPIRES_IN_SEC, MAX_EXPIRES_IN_SEC)
            ?: DEFAULT_EXPIRES_IN_SEC

        val pair = TokenPair(
            accessToken = accessToken,
            refreshToken = null,
            expiresAtEpochMs = clockMs() + expiresInSec * 1000L,
        )
        tokenStore.saveTokens(
            providerId = PROVIDER_ID,
            tokens = pair,
            requireRefreshToken = false,
        )
        Result.success(pair)
    }

    suspend fun getAccessToken(): String? {
        val tokens = tokenStore.readTokens(PROVIDER_ID) ?: return null
        if (tokens.expiresAtEpochMs <= clockMs()) {
            expireSession()
            return null
        }
        return tokens.accessToken
    }

    suspend fun cancelAuthorization() {
        _pendingCallbackUri.value = null
        tokenStore.clearPkceSession(PROVIDER_ID)
    }

    suspend fun expireSession() {
        tokenStore.clearTokens(PROVIDER_ID)
        _pendingCallbackUri.value = null
        _sessionExpiredPending.value = true
    }

    suspend fun signOut() {
        tokenStore.clearTokens(PROVIDER_ID)
        _pendingCallbackUri.value = null
    }

    private fun isPkceSessionExpired(session: com.quantavil.aniarc.core.security.PkceSession): Boolean = session.createdAtEpochMs > 0L &&
        clockMs() - session.createdAtEpochMs > TokenStore.PKCE_SESSION_TTL_MS

    companion object {
        val PROVIDER_ID: String = TrackerProvider.ANILIST.id
        const val AUTHORIZE_URL = "https://anilist.co/api/v2/oauth/authorize"
        const val REDIRECT_SCHEME = "aniarc"
        const val REDIRECT_HOST = "auth"
        const val REDIRECT_PATH = "/anilist"
        const val REDIRECT_URI = "$REDIRECT_SCHEME://$REDIRECT_HOST$REDIRECT_PATH"
        const val DEFAULT_EXPIRES_IN_SEC = 31_536_000L
        const val MIN_EXPIRES_IN_SEC = 60L
        const val MAX_EXPIRES_IN_SEC = 31_536_000L * 10L

        private const val IMPLICIT_FLOW_MARKER = "implicit"
        private const val NONCE_LENGTH = 32
        private const val URL_SAFE_CHARS =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"

        private val secureRandom = SecureRandom()

        fun buildAuthorizeUrl(clientId: String, state: String): String {
            val encodedClientId = encodeQuery(clientId)
            val encodedState = encodeQuery(state)
            return "$AUTHORIZE_URL?client_id=$encodedClientId&response_type=token&state=$encodedState"
        }

        internal fun generateNonce(length: Int = NONCE_LENGTH): String {
            val chars = CharArray(length)
            for (i in 0 until length) {
                chars[i] = URL_SAFE_CHARS[secureRandom.nextInt(URL_SAFE_CHARS.length)]
            }
            return String(chars)
        }

        internal fun parseParams(raw: String?): Map<String, String> {
            val cleaned = raw?.trim()?.removePrefix("#")?.removePrefix("?").orEmpty()
            if (cleaned.isBlank()) return emptyMap()
            return buildMap {
                for (entry in cleaned.split('&')) {
                    if (entry.isBlank()) continue
                    val separatorIndex = entry.indexOf('=')
                    val rawKey = if (separatorIndex >= 0) entry.substring(0, separatorIndex) else entry
                    val rawValue = if (separatorIndex >= 0) entry.substring(separatorIndex + 1) else ""
                    val key = decodeQuery(rawKey)
                    if (key.isNotBlank()) {
                        put(key, decodeQuery(rawValue))
                    }
                }
            }
        }

        internal fun constantTimeEquals(a: String, b: String): Boolean = MessageDigest.isEqual(
            a.toByteArray(StandardCharsets.UTF_8),
            b.toByteArray(StandardCharsets.UTF_8),
        )

        private fun encodeQuery(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("%7E", "~")

        private fun decodeQuery(value: String): String = URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    }
}
