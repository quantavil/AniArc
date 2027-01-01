package com.quantavil.aniarc.core.network.dub

import android.content.Context
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.di.BaseHttpClient
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubIndex
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import dagger.hilt.android.qualifiers.ApplicationContext
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

@Serializable
internal data class DubListPayloadDto(
    val dubbed: List<Int> = emptyList(),
    val partial: List<Int> = emptyList(),
)

/**
 * Fetches and caches MyDubList confidence JSON files (matching DailyAL's `dubinfomanager.dart`
 * URL schema) and exposes O(1) dub status lookups via [DubIndex].
 */
@Singleton
class DubInfoClient internal constructor(
    private val httpClient: HttpClient,
    private val json: Json,
    private val baseRoot: String,
    private val cacheDir: File?,
    private val clockMs: () -> Long,
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        @BaseHttpClient httpClient: HttpClient,
        json: Json,
    ) : this(
        httpClient = httpClient,
        json = json,
        baseRoot = DEFAULT_BASE_ROOT,
        cacheDir = context.cacheDir.resolve(CACHE_DIR_NAME),
        clockMs = { System.currentTimeMillis() },
    )

    constructor(
        httpClient: HttpClient,
        json: Json,
        baseRoot: String = DEFAULT_BASE_ROOT,
        cacheDir: File? = null,
    ) : this(
        httpClient = httpClient,
        json = json,
        baseRoot = baseRoot,
        cacheDir = cacheDir,
        clockMs = { System.currentTimeMillis() },
    )

    private val mutex = Mutex()
    private val _dubIndex = MutableStateFlow(DubIndex())
    val dubIndex: StateFlow<DubIndex> = _dubIndex.asStateFlow()

    private var lastFailedRequest: Pair<DubLanguage, DubConfidence>? = null
    private var failureBackoffUntilMs: Long = 0L

    fun statusFor(malId: Int, mediaType: MediaType): DubStatus = _dubIndex.value.statusFor(malId, mediaType)

    suspend fun ensureLoaded(
        language: DubLanguage = DubLanguage.ENGLISH,
        confidence: DubConfidence = DubConfidence.NORMAL,
        force: Boolean = false,
    ) {
        mutex.withLock {
            if (!force && serveCachedOrSkip(language, confidence)) return
            refreshLocked(language, confidence)
        }
    }

    private suspend fun serveCachedOrSkip(language: DubLanguage, confidence: DubConfidence): Boolean {
        if (isCurrentSelection(_dubIndex.value, language, confidence)) return true
        if (isInFailureBackoff(language, confidence)) return true
        val cached = readFromDiskCache(language, confidence, allowStale = false) ?: return false
        _dubIndex.value = cached
        clearFailureBackoff()
        return true
    }

    private fun isCurrentSelection(current: DubIndex, language: DubLanguage, confidence: DubConfidence): Boolean {
        if (!current.loaded) return false
        return current.language == language && current.confidence == confidence
    }

    private fun isInFailureBackoff(language: DubLanguage, confidence: DubConfidence): Boolean {
        val failed = lastFailedRequest ?: return false
        if (failed.first != language || failed.second != confidence) return false
        return clockMs() < failureBackoffUntilMs
    }

    private suspend fun refreshLocked(language: DubLanguage, confidence: DubConfidence) {
        try {
            val raw = fetchPayload(language, confidence)
            if (raw == null) {
                fallbackToStale(language, confidence)
                return
            }
            val parsed = parsePayload(raw, language, confidence)
            _dubIndex.value = parsed
            clearFailureBackoff()
            writeToDiskCache(language, confidence, raw)
        } catch (timeout: TimeoutCancellationException) {
            if (!coroutineContext.isActive) throw timeout
            Timber.w(timeout, "Timed out refreshing dub info list for %s (%s)", language, confidence)
            fallbackToStale(language, confidence)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Timber.w(e, "Failed to refresh dub info list for %s (%s)", language, confidence)
            fallbackToStale(language, confidence)
        }
    }

    private suspend fun fetchPayload(language: DubLanguage, confidence: DubConfidence): String? = withContext(Dispatchers.IO) {
        withTimeout(FETCH_TIMEOUT_MS) {
            val url = "${baseRoot.trimEnd('/')}/${confidence.slug}/dubbed_${language.code}.json"
            val response = httpClient.get(url)
            if (!response.status.isSuccess()) {
                return@withTimeout null
            }
            response.bodyAsText()
        }
    }

    private suspend fun fallbackToStale(language: DubLanguage, confidence: DubConfidence) {
        recordFailureBackoff(language, confidence)
        applyStaleFallback(language, confidence)
    }

    private fun recordFailureBackoff(language: DubLanguage, confidence: DubConfidence) {
        lastFailedRequest = language to confidence
        failureBackoffUntilMs = clockMs() + FAILURE_BACKOFF_MS
    }

    private fun clearFailureBackoff() {
        lastFailedRequest = null
        failureBackoffUntilMs = 0L
    }

    private suspend fun applyStaleFallback(
        language: DubLanguage,
        confidence: DubConfidence,
    ) {
        val stale = readFromDiskCache(language, confidence, allowStale = true)
        if (stale != null) {
            _dubIndex.value = stale
            return
        }
        val current = _dubIndex.value
        if (current.language != language || current.confidence != confidence) {
            _dubIndex.value = DubIndex(language = language, confidence = confidence)
        }
    }

    internal fun parsePayload(
        rawJson: String,
        language: DubLanguage,
        confidence: DubConfidence,
    ): DubIndex {
        val dto = json.decodeFromString<DubListPayloadDto>(rawJson)
        return DubIndex(
            language = language,
            confidence = confidence,
            dubbedIds = dto.dubbed.toSet(),
            partialIds = dto.partial.toSet(),
            loaded = true,
        )
    }

    private suspend fun readFromDiskCache(
        language: DubLanguage,
        confidence: DubConfidence,
        allowStale: Boolean,
    ): DubIndex? {
        val dir = cacheDir ?: return null
        return withContext(Dispatchers.IO) {
            runCatchingNonCancel {
                val file = cacheFile(dir, language, confidence)
                if (!file.exists()) return@runCatchingNonCancel null
                val ageMs = clockMs() - file.lastModified()
                if (!allowStale && (ageMs < 0L || ageMs > CACHE_TTL_MS)) return@runCatchingNonCancel null
                val raw = file.readText()
                parsePayload(raw, language, confidence)
            }.onFailure { e ->
                Timber.w(e, "Failed to read dub info disk cache for %s (%s)", language, confidence)
            }.getOrNull()
        }
    }

    private suspend fun writeToDiskCache(
        language: DubLanguage,
        confidence: DubConfidence,
        raw: String,
    ) {
        val dir = cacheDir ?: return
        withContext(Dispatchers.IO) {
            val target = cacheFile(dir, language, confidence)
            val temp = File(dir, "${target.name}.tmp")
            try {
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                temp.writeText(raw)
                if (!temp.renameTo(target)) {
                    if (target.exists() && !target.delete()) {
                        temp.delete()
                        Timber.w("Failed to replace dub info disk cache for %s (%s)", language, confidence)
                        return@withContext
                    }
                    if (!temp.renameTo(target)) {
                        temp.delete()
                        Timber.w("Failed to rename dub info temp cache file for %s (%s)", language, confidence)
                    }
                }
            } catch (ce: CancellationException) {
                temp.delete()
                throw ce
            } catch (e: Exception) {
                temp.delete()
                Timber.w(e, "Failed to write dub info disk cache for %s (%s)", language, confidence)
                // Disk cache write is best-effort.
            }
        }
    }

    private fun cacheFile(
        dir: File,
        language: DubLanguage,
        confidence: DubConfidence,
    ): File = File(dir, "${confidence.slug}_dubbed_${language.code}.json")

    companion object {
        const val DEFAULT_BASE_ROOT =
            "https://raw.githubusercontent.com/Joelis57/MyDubList/main/dubs/confidence"
        const val CACHE_DIR_NAME = "dub_info"
        const val CACHE_TTL_MS = 6L * 60L * 60L * 1_000L
        const val FETCH_TIMEOUT_MS = 15_000L
        const val FAILURE_BACKOFF_MS = 60_000L
    }
}
