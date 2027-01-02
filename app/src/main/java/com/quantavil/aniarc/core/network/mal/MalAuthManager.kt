package com.quantavil.aniarc.core.network.mal

import android.net.Uri
import androidx.core.net.toUri
import com.quantavil.aniarc.BuildConfig
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.security.TokenPair
import com.quantavil.aniarc.core.security.TokenStore
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.submitForm
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

class AuthCancelledException(message: String = "Authorization cancelled") : Exception(message)

class MalStateMismatchException(message: String = "OAuth state mismatch") : SecurityException(message)

class MalSessionExpiredException(message: String = "Sign-in session expired. Please try again.") : Exception(message)

class MalApiException(val statusCode: Int, override val message: String) : Exception("MAL API error ($statusCode): $message")

@Singleton
class MalAuthManager internal constructor(
    private val tokenStore: TokenStore,
    private val httpClient: HttpClient,
    private val clientIdProvider: () -> String,
    private val redirectUri: String,
    private val clockMs: () -> Long,
) {
    @Inject
    constructor(
        tokenStore: TokenStore,
        @BaseHttpClient httpClient: HttpClient,
    ) : this(
        tokenStore = tokenStore,
        httpClient = httpClient,
        clientIdProvider = { BuildConfig.MAL_CLIENT_ID },
        redirectUri = BuildConfig.MAL_REDIRECT_URI,
        clockMs = System::currentTimeMillis,
    )

    private val refreshMutex = Mutex()
    private val callbackMutex = Mutex()

    private val _sessionExpiredPending = MutableStateFlow(false)
    val sessionExpired: Flow<Unit> = _sessionExpiredPending
        .filter { it }
        .map { }

    private val _pendingCallbackUri = MutableStateFlow<Uri?>(null)
    val pendingCallbackUri: StateFlow<Uri?> = _pendingCallbackUri.asStateFlow()

    val isClientIdConfigured: Boolean
        get() = clientIdProvider().isNotBlank()

    fun onRedirectUriReceived(uri: Uri) {
        _pendingCallbackUri.value = uri
    }

    fun consumePendingCallbackUri(): Uri? {
        val current = _pendingCallbackUri.value
        _pendingCallbackUri.value = null
        return current
    }

    fun observeHasTokens(): Flow<Boolean?> = tokenStore.observeHasTokens()

    fun acknowledgeSessionExpired() {
        _sessionExpiredPending.value = false
    }

    suspend fun clearSession() {
        _pendingCallbackUri.value = null
        tokenStore.clearTokens()
    }

    suspend fun cancelAuthorization() {
        _pendingCallbackUri.value = null
        tokenStore.clearPkceSession()
    }

    suspend fun createAuthorizationUrl(): String {
        val clientId = clientIdProvider()
        require(clientId.isNotBlank()) { "MAL_CLIENT_ID is not configured" }
        val codeVerifier = generateCodeVerifier()
        val state = generateState()
        tokenStore.savePkceSession(codeVerifier = codeVerifier, state = state)
        return buildAuthorizeUrl(
            clientId = clientId,
            redirectUri = redirectUri,
            codeVerifier = codeVerifier,
            state = state,
        )
    }

    suspend fun createAuthorizationUri(): Uri = createAuthorizationUrl().toUri()

    suspend fun handleCallbackUri(uri: Uri): Result<TokenPair> = handleCallbackQuery(
        code = uri.getQueryParameter("code"),
        returnedState = uri.getQueryParameter("state"),
        error = uri.getQueryParameter("error"),
    )

    suspend fun handleCallbackQuery(code: String?, returnedState: String?, error: String?): Result<TokenPair> = callbackMutex.withLock {
        val pkceSession = tokenStore.readPkceSession()
        if (pkceSession != null && isPkceSessionExpired(pkceSession)) {
            _pendingCallbackUri.value = null
            tokenStore.clearPkceSession()
            return@withLock Result.failure(MalSessionExpiredException())
        }

        if (!error.isNullOrBlank()) {
            // Only clear the pending PKCE session if the error callback matches our active state.
            if (pkceSession != null && !returnedState.isNullOrBlank() && constantTimeEquals(returnedState, pkceSession.state)) {
                tokenStore.clearPkceSession()
            }
            return@withLock if (error == "access_denied") {
                Result.failure(AuthCancelledException())
            } else {
                Result.failure(MalApiException(400, error))
            }
        }

        if (pkceSession == null) {
            return@withLock Result.failure(IllegalStateException("Missing PKCE session. Please try signing in again."))
        }

        // Ignore unsolicited/mismatched callbacks without erasing the active PKCE login state.
        if (returnedState.isNullOrBlank() || !constantTimeEquals(returnedState, pkceSession.state)) {
            return@withLock Result.failure(MalStateMismatchException())
        }

        if (code.isNullOrBlank()) {
            return@withLock Result.failure(IllegalArgumentException("Missing authorization code in callback."))
        }

        val clientId = clientIdProvider()
        if (clientId.isBlank()) {
            return@withLock Result.failure(IllegalStateException("MAL_CLIENT_ID is not configured."))
        }

        // Atomically consume PKCE session before token exchange so duplicate redirects cannot race.
        val consumedSession = tokenStore.consumePkceSession()
            ?: return@withLock Result.failure(IllegalStateException("Missing PKCE session. Please try signing in again."))
        if (!constantTimeEquals(returnedState, consumedSession.state)) {
            return@withLock Result.failure(MalStateMismatchException())
        }
        if (isPkceSessionExpired(consumedSession)) {
            _pendingCallbackUri.value = null
            return@withLock Result.failure(MalSessionExpiredException())
        }

        runCatchingNonCancel {
            val response = httpClient.submitForm(
                url = TOKEN_URL,
                formParameters = Parameters.build {
                    append("client_id", clientId)
                    append("grant_type", "authorization_code")
                    append("code", code)
                    append("code_verifier", consumedSession.codeVerifier)
                    append("redirect_uri", redirectUri)
                },
            )
            if (!response.status.isSuccess()) {
                val body = runCatchingNonCancel { response.bodyAsText() }.getOrDefault("").take(MAX_ERROR_BODY_CHARS)
                throw MalApiException(response.status.value, body.ifBlank { response.status.description })
            }
            val tokenDto: MalTokenResponse = response.body()
            val pair = TokenPair(
                accessToken = tokenDto.accessToken,
                refreshToken = tokenDto.refreshToken,
                expiresAtEpochMs = clockMs() + tokenDto.expiresIn * 1000L,
            )
            tokenStore.saveTokens(pair)
            pair
        }
    }

    suspend fun refreshToken(staleRefreshToken: String? = null): Result<TokenPair> = refreshMutex.withLock {
        val stored = tokenStore.readTokens()
            ?: return@withLock Result.failure(IllegalStateException("No stored refresh token"))

        // If another coroutine already refreshed the token while waiting on the mutex, reuse it.
        if (staleRefreshToken != null && stored.refreshToken != staleRefreshToken) {
            return@withLock Result.success(stored)
        }

        val clientId = clientIdProvider()
        if (clientId.isBlank()) {
            return@withLock Result.failure(IllegalStateException("MAL_CLIENT_ID is not configured."))
        }

        val tokenToUse = (staleRefreshToken ?: stored.refreshToken)?.takeIf { it.isNotBlank() }
            ?: return@withLock Result.failure(IllegalStateException("No stored refresh token"))
        return@withLock runCatchingNonCancel {
            val response = httpClient.submitForm(
                url = TOKEN_URL,
                formParameters = Parameters.build {
                    append("client_id", clientId)
                    append("grant_type", "refresh_token")
                    append("refresh_token", tokenToUse)
                },
            )
            if (!response.status.isSuccess()) {
                val body = runCatchingNonCancel { response.bodyAsText() }.getOrDefault("").take(MAX_ERROR_BODY_CHARS)
                val statusCode = response.status.value
                val errorMsg = body.ifBlank { response.status.description }
                val isTerminalAuthFailure = statusCode == 401 ||
                    (
                        statusCode == 400 && (
                            body.contains("invalid_grant", ignoreCase = true) ||
                                body.contains("invalid_token", ignoreCase = true)
                            )
                        )
                if (isTerminalAuthFailure) {
                    tokenStore.clearTokens()
                    _pendingCallbackUri.value = null
                    _sessionExpiredPending.value = true
                    throw AuthRequiredException(
                        message = "MyAnimeList session expired. Please sign in again.",
                        cause = MalApiException(statusCode, errorMsg),
                    )
                }
                throw MalApiException(statusCode, errorMsg)
            }
            val tokenDto: MalTokenResponse = response.body()
            val updated = TokenPair(
                accessToken = tokenDto.accessToken,
                refreshToken = tokenDto.refreshToken,
                expiresAtEpochMs = clockMs() + tokenDto.expiresIn * 1000L,
            )
            tokenStore.saveTokens(updated)
            updated
        }
    }

    private fun isPkceSessionExpired(session: com.quantavil.aniarc.core.security.PkceSession): Boolean = session.createdAtEpochMs > 0L &&
        clockMs() - session.createdAtEpochMs > TokenStore.PKCE_SESSION_TTL_MS

    companion object {
        const val AUTHORIZE_URL = "https://myanimelist.net/v1/oauth2/authorize"
        const val TOKEN_URL = "https://myanimelist.net/v1/oauth2/token"
        const val PKCE_VERIFIER_LENGTH = 64
        const val STATE_LENGTH = 32
        const val REDIRECT_SCHEME = "aniarc"
        const val REDIRECT_HOST = "auth"
        const val REDIRECT_PATH = "/callback"

        private const val URL_SAFE_CHARS =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"

        private val secureRandom = SecureRandom()

        fun generateCodeVerifier(length: Int = PKCE_VERIFIER_LENGTH): String {
            require(length in 43..128) { "PKCE code_verifier length must be between 43 and 128" }
            return buildRandomString(length)
        }

        fun generateState(length: Int = STATE_LENGTH): String = buildRandomString(length)

        private fun buildRandomString(length: Int): String {
            val chars = CharArray(length)
            for (i in 0 until length) {
                chars[i] = URL_SAFE_CHARS[secureRandom.nextInt(URL_SAFE_CHARS.length)]
            }
            return String(chars)
        }

        fun buildAuthorizeUrl(clientId: String, redirectUri: String, codeVerifier: String, state: String): String {
            val encodedClientId = encodeQuery(clientId)
            val encodedRedirect = encodeQuery(redirectUri)
            val encodedChallenge = encodeQuery(codeVerifier)
            val encodedState = encodeQuery(state)
            return "$AUTHORIZE_URL" +
                "?response_type=code" +
                "&client_id=$encodedClientId" +
                "&code_challenge=$encodedChallenge" +
                "&code_challenge_method=plain" +
                "&redirect_uri=$encodedRedirect" +
                "&state=$encodedState"
        }

        internal fun constantTimeEquals(a: String, b: String): Boolean = MessageDigest.isEqual(
            a.toByteArray(StandardCharsets.UTF_8),
            b.toByteArray(StandardCharsets.UTF_8),
        )

        private fun encodeQuery(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("%7E", "~")

        private const val MAX_ERROR_BODY_CHARS = 240
    }
}
