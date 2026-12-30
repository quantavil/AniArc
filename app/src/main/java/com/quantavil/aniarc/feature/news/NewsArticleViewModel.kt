package com.quantavil.aniarc.feature.news

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.domain.fake.FakeDetailExtras
import com.quantavil.aniarc.core.domain.model.NewsBodyBlock
import com.quantavil.aniarc.core.domain.model.NewsRelatedMedia
import com.quantavil.aniarc.core.network.mal.MalNewsClient
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class NewsArticleUiState(
    val url: String = "",
    val title: String = "",
    val summary: String = "",
    val imageUrl: String? = null,
    val publishedAt: String? = null,
    val category: String = "",
    val source: String = "",
    val author: String? = null,
    val commentsCount: Int? = null,
    val blocks: List<NewsBodyBlock> = emptyList(),
    val relatedMedia: List<NewsRelatedMedia> = emptyList(),
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
)

@HiltViewModel
class NewsArticleViewModel @Inject constructor(
    private val malNewsClient: MalNewsClient,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NewsArticleUiState())
    val uiState: StateFlow<NewsArticleUiState> = _uiState.asStateFlow()

    private var activeUrl: String? = null
    private var loadJob: Job? = null

    fun load(
        url: String,
        fallbackTitle: String,
        fallbackSummary: String,
        fallbackImageUrl: String?,
        fallbackPublishedAt: String?,
        category: String,
        source: String,
        forceRetry: Boolean = false,
    ) {
        val normalizedUrl = MalNewsClient.normalizeArticleUrl(url)
        if (!forceRetry && activeUrl == normalizedUrl && (_uiState.value.blocks.isNotEmpty() || _uiState.value.isLoading)) {
            return
        }
        activeUrl = normalizedUrl
        loadJob?.cancel()

        val initialState = NewsArticleUiState(
            url = normalizedUrl.ifBlank { url },
            title = fallbackTitle,
            summary = fallbackSummary,
            imageUrl = fallbackImageUrl,
            publishedAt = fallbackPublishedAt,
            category = category,
            source = source,
            isLoading = true,
            loadFailed = false,
        )
        _uiState.value = initialState

        if (normalizedUrl.trimEnd('/') == DEMO_NEWS_URL) {
            val demo = FakeDetailExtras.demoArticleDetail(
                url = normalizedUrl,
                title = fallbackTitle,
                summary = fallbackSummary,
                imageUrl = fallbackImageUrl,
                publishedAt = fallbackPublishedAt,
            )
            _uiState.update { state ->
                state.copy(
                    title = demo.title ?: state.title,
                    author = demo.author,
                    publishedAt = demo.publishedLabel ?: state.publishedAt,
                    commentsCount = demo.commentsCount,
                    imageUrl = state.imageUrl ?: demo.heroImageUrl,
                    blocks = demo.blocks,
                    relatedMedia = demo.relatedMedia,
                    isLoading = false,
                    loadFailed = false,
                )
            }
            return
        }

        loadJob = viewModelScope.launch {
            try {
                malNewsClient.fetchArticleDetail(normalizedUrl)
                    .onSuccess { detail ->
                        _uiState.update { state ->
                            state.copy(
                                title = state.title.ifBlank { detail.title.orEmpty() },
                                author = detail.author,
                                publishedAt = detail.publishedLabel ?: state.publishedAt,
                                commentsCount = detail.commentsCount,
                                imageUrl = state.imageUrl ?: detail.heroImageUrl,
                                blocks = detail.blocks,
                                relatedMedia = detail.relatedMedia,
                                isLoading = false,
                                loadFailed = detail.blocks.isEmpty(),
                            )
                        }
                    }
                    .onFailure {
                        _uiState.update { state ->
                            state.copy(
                                isLoading = false,
                                loadFailed = true,
                            )
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            }
        }
    }

    fun retry() {
        val state = _uiState.value
        if (state.url.isBlank()) return
        load(
            url = state.url,
            fallbackTitle = state.title,
            fallbackSummary = state.summary,
            fallbackImageUrl = state.imageUrl,
            fallbackPublishedAt = state.publishedAt,
            category = state.category,
            source = state.source,
            forceRetry = true,
        )
    }

    private companion object {
        const val DEMO_NEWS_URL = "https://myanimelist.net/news"
    }
}
