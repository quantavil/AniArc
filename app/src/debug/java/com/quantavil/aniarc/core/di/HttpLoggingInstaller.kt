package com.quantavil.aniarc.core.di

import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.HttpHeaders
import timber.log.Timber

/**
 * Debug-only HTTP logging plugin with Authorization header sanitization so OAuth tokens
 * are never written to Logcat.
 */
internal fun HttpClientConfig<*>.installDebugHttpLogging() {
    install(Logging) {
        level = LogLevel.INFO
        logger = object : Logger {
            override fun log(message: String) {
                Timber.tag("AniArcHttp").d(message)
            }
        }
        sanitizeHeader { header ->
            header.equals(HttpHeaders.Authorization, ignoreCase = true) ||
                header.equals("Cookie", ignoreCase = true) ||
                header.equals("Set-Cookie", ignoreCase = true) ||
                header.equals("X-MAL-CLIENT-ID", ignoreCase = true)
        }
    }
}
