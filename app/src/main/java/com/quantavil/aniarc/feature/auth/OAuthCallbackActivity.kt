package com.quantavil.aniarc.feature.auth

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.quantavil.aniarc.MainActivity
import com.quantavil.aniarc.core.network.anilist.AniListAuthManager
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class OAuthCallbackActivity : ComponentActivity() {
    @Inject
    lateinit var malAuthManager: MalAuthManager

    @Inject
    lateinit var anilistAuthManager: AniListAuthManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleCallbackIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCallbackIntent(intent)
    }

    private fun handleCallbackIntent(intent: Intent?) {
        val data = intent?.data
        if (intent?.action == Intent.ACTION_VIEW && data != null && routeCallback(data)) {
            val resumeMainIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(resumeMainIntent)
        }
        finish()
    }

    private fun routeCallback(uri: Uri): Boolean = when {
        isMalCallback(uri) -> {
            malAuthManager.onRedirectUriReceived(uri)
            true
        }

        isAniListCallback(uri) -> {
            anilistAuthManager.onCallbackReceived(uri)
            true
        }

        else -> false
    }

    private fun isMalCallback(uri: Uri): Boolean = hasValidCallbackAuthority(uri) &&
        uri.scheme == MalAuthManager.REDIRECT_SCHEME &&
        uri.host == MalAuthManager.REDIRECT_HOST &&
        uri.path == MalAuthManager.REDIRECT_PATH

    private fun isAniListCallback(uri: Uri): Boolean = hasValidCallbackAuthority(uri) &&
        uri.scheme == AniListAuthManager.REDIRECT_SCHEME &&
        uri.host == AniListAuthManager.REDIRECT_HOST &&
        uri.path == AniListAuthManager.REDIRECT_PATH

    private fun hasValidCallbackAuthority(uri: Uri): Boolean = uri.port == -1 && uri.userInfo == null
}
