package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.network.anilist.AniListAuthCancelledException
import com.quantavil.aniarc.core.network.anilist.AniListAuthException
import com.quantavil.aniarc.core.network.anilist.AniListAuthManager
import com.quantavil.aniarc.core.security.PkceSession
import com.quantavil.aniarc.core.security.TokenPair
import com.quantavil.aniarc.core.security.TokenReadResult
import com.quantavil.aniarc.core.security.TokenStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class ProviderScopedInMemoryTokenStore : TokenStore {
    private val tokensByProvider = MutableStateFlow<Map<String, TokenPair>>(emptyMap())
    private val pkceByProvider = mutableMapOf<String, PkceSession>()

    override suspend fun readTokens(providerId: String): TokenPair? = tokensByProvider.value[providerId]

    override suspend fun readTokenResult(providerId: String): TokenReadResult = readTokens(providerId)
        ?.let { TokenReadResult.Valid(it) }
        ?: TokenReadResult.Missing

    override suspend fun saveTokens(
        providerId: String,
        tokens: TokenPair,
        requireRefreshToken: Boolean,
    ) {
        if (requireRefreshToken) {
            require(!tokens.refreshToken.isNullOrBlank()) { "refreshToken required for $providerId" }
        }
        tokensByProvider.value = tokensByProvider.value + (providerId to tokens)
    }

    override suspend fun clearTokens(providerId: String) {
        tokensByProvider.value = tokensByProvider.value - providerId
        pkceByProvider.remove(providerId)
    }

    override suspend fun savePkceSession(
        providerId: String,
        codeVerifier: String,
        state: String,
    ) {
        pkceByProvider[providerId] = PkceSession(codeVerifier = codeVerifier, state = state)
    }

    override suspend fun readPkceSession(providerId: String): PkceSession? = pkceByProvider[providerId]

    override suspend fun clearPkceSession(providerId: String) {
        pkceByProvider.remove(providerId)
    }

    override suspend fun consumePkceSession(providerId: String): PkceSession? = pkceByProvider.remove(providerId)

    override fun observeHasTokens(providerId: String): Flow<Boolean> = tokensByProvider.map { it.containsKey(providerId) }
}

class AniListAuthManagerTest {
    private var nowMs: Long = 1_700_000_000_000L

    private fun createManager(
        tokenStore: TokenStore = ProviderScopedInMemoryTokenStore(),
        clientId: String = "12345",
    ): AniListAuthManager = AniListAuthManager(
        tokenStore = tokenStore,
        clientIdProvider = { clientId },
        clockMs = { nowMs },
    )

    @Test(expected = IllegalArgumentException::class)
    fun createAuthorizationUrl_throwsWhenClientIdBlank() = runTest {
        val manager = createManager(clientId = "   ")
        manager.createAuthorizationUrl()
    }

    @Test
    fun createAuthorizationUrl_buildsImplicitGrantUrlWithoutClientSecret() = runTest {
        val tokenStore = ProviderScopedInMemoryTokenStore()
        val manager = createManager(tokenStore = tokenStore, clientId = "98765")

        assertTrue(manager.isClientIdConfigured)
        val url = manager.createAuthorizationUrl()

        val savedSession = tokenStore.readPkceSession(TrackerProvider.ANILIST.id)
        assertNotNull(savedSession)
        assertEquals(
            "https://anilist.co/api/v2/oauth/authorize?client_id=98765&response_type=token&state=${savedSession?.state}",
            url,
        )
        assertFalse(url.contains("client_secret"))
        assertEquals("implicit", savedSession?.codeVerifier)
        assertTrue(!savedSession?.state.isNullOrBlank())
    }

    @Test
    fun handleCallbackFragment_savesTokenWithNullRefreshTokenAndConsumesSession() = runTest {
        val tokenStore = ProviderScopedInMemoryTokenStore()
        val manager = createManager(tokenStore = tokenStore)
        manager.createAuthorizationUrl()
        val state = tokenStore.readPkceSession(TrackerProvider.ANILIST.id)?.state

        val result = manager.handleCallbackFragment(
            rawFragment = "access_token=anilist_jwt_token&token_type=Bearer&expires_in=3600&state=$state",
            rawQuery = null,
        )

        assertTrue(result.isSuccess)
        val pair = result.getOrThrow()
        assertEquals("anilist_jwt_token", pair.accessToken)
        assertNull(pair.refreshToken)
        assertEquals(nowMs + 3_600_000L, pair.expiresAtEpochMs)
        assertEquals(pair, tokenStore.readTokens(TrackerProvider.ANILIST.id))
        assertNull(tokenStore.readPkceSession(TrackerProvider.ANILIST.id))
    }

    @Test
    fun handleCallbackFragment_defaultsExpiryToOneYearWhenOmittedOrInvalid() = runTest {
        val tokenStore = ProviderScopedInMemoryTokenStore()
        val manager = createManager(tokenStore = tokenStore)

        manager.createAuthorizationUrl()
        val omittedState = tokenStore.readPkceSession(TrackerProvider.ANILIST.id)?.state
        val omittedResult = manager.handleCallbackFragment(
            rawFragment = "access_token=token_one&token_type=Bearer&state=$omittedState",
            rawQuery = null,
        )
        assertEquals(
            nowMs + AniListAuthManager.DEFAULT_EXPIRES_IN_SEC * 1000L,
            omittedResult.getOrThrow().expiresAtEpochMs,
        )

        manager.createAuthorizationUrl()
        val invalidState = tokenStore.readPkceSession(TrackerProvider.ANILIST.id)?.state
        val invalidResult = manager.handleCallbackFragment(
            rawFragment = "access_token=token_two&expires_in=not_a_number&state=$invalidState",
            rawQuery = null,
        )
        assertEquals(
            nowMs + AniListAuthManager.DEFAULT_EXPIRES_IN_SEC * 1000L,
            invalidResult.getOrThrow().expiresAtEpochMs,
        )
    }

    @Test
    fun handleCallbackFragment_clampsShortExpiresInToMinimum() = runTest {
        val tokenStore = ProviderScopedInMemoryTokenStore()
        val manager = createManager(tokenStore = tokenStore)
        manager.createAuthorizationUrl()
        val state = tokenStore.readPkceSession(TrackerProvider.ANILIST.id)?.state

        val result = manager.handleCallbackFragment(
            rawFragment = "access_token=short_token&expires_in=5&state=$state",
            rawQuery = null,
        )

        assertEquals(
            nowMs + AniListAuthManager.MIN_EXPIRES_IN_SEC * 1000L,
            result.getOrThrow().expiresAtEpochMs,
        )
    }

    @Test
    fun handleCallbackFragment_handlesAccessDeniedAndOtherErrors() = runTest {
        val tokenStore = ProviderScopedInMemoryTokenStore()
        val manager = createManager(tokenStore = tokenStore)

        manager.createAuthorizationUrl()
        val cancelledState = tokenStore.readPkceSession(TrackerProvider.ANILIST.id)?.state
        val cancelledResult = manager.handleCallbackFragment(
            rawFragment = "error=access_denied&state=$cancelledState",
            rawQuery = null,
        )
        assertTrue(cancelledResult.exceptionOrNull() is AniListAuthCancelledException)

        manager.createAuthorizationUrl()
        val serverErrorState = tokenStore.readPkceSession(TrackerProvider.ANILIST.id)?.state
        val serverErrorResult = manager.handleCallbackFragment(
            rawFragment = null,
            rawQuery = "error=server_error&error_description=Temporary+failure&state=$serverErrorState",
        )
        val exception = serverErrorResult.exceptionOrNull()
        assertTrue(exception is AniListAuthException)
        assertEquals("Temporary failure", exception?.message)
    }

    @Test
    fun handleCallbackFragment_rejectsUnsolicitedCallbackWithoutPendingSession() = runTest {
        val tokenStore = ProviderScopedInMemoryTokenStore()
        val manager = createManager(tokenStore = tokenStore)

        val result = manager.handleCallbackFragment(
            rawFragment = "access_token=unsolicited_token&expires_in=3600",
            rawQuery = null,
        )

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertNull(tokenStore.readTokens(TrackerProvider.ANILIST.id))
    }

    @Test
    fun handleCallbackFragment_rejectsMismatchedStateAndAcceptsMatchingState() = runTest {
        val tokenStore = ProviderScopedInMemoryTokenStore()
        val manager = createManager(tokenStore = tokenStore)

        manager.createAuthorizationUrl()
        val mismatchResult = manager.handleCallbackFragment(
            rawFragment = "access_token=token&state=wrong_state",
            rawQuery = null,
        )
        assertTrue(mismatchResult.exceptionOrNull() is AniListAuthException)
        assertNull(tokenStore.readTokens(TrackerProvider.ANILIST.id))
        assertNotNull(tokenStore.readPkceSession(TrackerProvider.ANILIST.id))

        val missingStateResult = manager.handleCallbackFragment(
            rawFragment = "access_token=token",
            rawQuery = null,
        )
        assertTrue(missingStateResult.exceptionOrNull() is AniListAuthException)
        assertNull(tokenStore.readTokens(TrackerProvider.ANILIST.id))

        val expectedState = tokenStore.readPkceSession(TrackerProvider.ANILIST.id)?.state.orEmpty()
        val matchingResult = manager.handleCallbackFragment(
            rawFragment = "access_token=valid_token&state=$expectedState",
            rawQuery = null,
        )
        assertTrue(matchingResult.isSuccess)
        assertEquals("valid_token", matchingResult.getOrThrow().accessToken)
        assertNull(tokenStore.readPkceSession(TrackerProvider.ANILIST.id))
    }

    @Test
    fun handleCallbackFragment_rejectsMissingAccessToken() = runTest {
        val tokenStore = ProviderScopedInMemoryTokenStore()
        val manager = createManager(tokenStore = tokenStore)
        manager.createAuthorizationUrl()
        val state = tokenStore.readPkceSession(TrackerProvider.ANILIST.id)?.state

        val result = manager.handleCallbackFragment(
            rawFragment = "token_type=Bearer&state=$state",
            rawQuery = null,
        )

        assertTrue(result.exceptionOrNull() is AniListAuthException)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun getAccessToken_expiresSessionWhenPastExpiry() = runTest {
        val tokenStore = ProviderScopedInMemoryTokenStore()
        val manager = createManager(tokenStore = tokenStore)
        var expiredCount = 0
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            manager.sessionExpired.collect { expiredCount += 1 }
        }

        manager.createAuthorizationUrl()
        val expiringState = tokenStore.readPkceSession(TrackerProvider.ANILIST.id)?.state
        manager.handleCallbackFragment(
            rawFragment = "access_token=expiring_token&expires_in=120&state=$expiringState",
            rawQuery = null,
        )

        assertEquals("expiring_token", manager.getAccessToken())
        assertEquals(0, expiredCount)

        nowMs += 120_000L
        assertNull(manager.getAccessToken())
        assertEquals(1, expiredCount)
        assertNull(tokenStore.readTokens(TrackerProvider.ANILIST.id))

        job.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun signOut_clearsOnlyAniListWithoutTouchingMalOrEmittingExpired() = runTest {
        val tokenStore = ProviderScopedInMemoryTokenStore()
        val malTokens = TokenPair(
            accessToken = "mal_access",
            refreshToken = "mal_refresh",
            expiresAtEpochMs = nowMs + 3_600_000L,
        )
        tokenStore.saveTokens(TrackerProvider.MAL.id, malTokens, requireRefreshToken = true)

        val manager = createManager(tokenStore = tokenStore)
        var expiredCount = 0
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            manager.sessionExpired.collect { expiredCount += 1 }
        }

        manager.createAuthorizationUrl()
        val anilistState = tokenStore.readPkceSession(TrackerProvider.ANILIST.id)?.state
        manager.handleCallbackFragment(
            rawFragment = "access_token=anilist_token&expires_in=3600&state=$anilistState",
            rawQuery = null,
        )

        manager.signOut()

        assertNull(tokenStore.readTokens(TrackerProvider.ANILIST.id))
        assertEquals(malTokens, tokenStore.readTokens(TrackerProvider.MAL.id))
        assertEquals(0, expiredCount)

        job.cancel()
    }
}
