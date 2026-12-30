package com.quantavil.aniarc.core.common

import kotlinx.coroutines.CancellationException

/**
 * Runs [block] and wraps its result in [Result], rethrowing [CancellationException] so
 * structured coroutine cancellation is preserved and leaving JVM [Error]s uncaught.
 */
suspend inline fun <T> runCatchingNonCancel(crossinline block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }
