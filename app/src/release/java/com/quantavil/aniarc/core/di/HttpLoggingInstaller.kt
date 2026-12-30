package com.quantavil.aniarc.core.di

import io.ktor.client.HttpClientConfig

/**
 * No-op in release builds so HTTP logging and Ktor's logging dependency are excluded.
 */
internal fun HttpClientConfig<*>.installDebugHttpLogging() = Unit
