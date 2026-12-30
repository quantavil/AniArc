package com.quantavil.aniarc.core.di

import android.content.Context
import androidx.room.Room
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.quantavil.aniarc.core.database.AppDatabase
import com.quantavil.aniarc.core.database.MediaRepositoryImpl
import com.quantavil.aniarc.core.database.PreferencesRepositoryImpl
import com.quantavil.aniarc.core.database.dao.EnrichmentDao
import com.quantavil.aniarc.core.database.dao.MediaDao
import com.quantavil.aniarc.core.database.dao.RelationDao
import com.quantavil.aniarc.core.database.dao.UserEntryDao
import com.quantavil.aniarc.core.domain.fake.FakeTrackerRepository
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.SyncScheduler
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import com.quantavil.aniarc.core.domain.repository.WidgetRefresher
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.MalTrackerRepository
import com.quantavil.aniarc.core.security.TokenReadResult
import com.quantavil.aniarc.core.security.TokenStore
import com.quantavil.aniarc.core.sync.WorkManagerSyncScheduler
import com.quantavil.aniarc.widget.GlanceWidgetRefresher
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BaseHttpClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ImageHttpClient

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "aniarc.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()

    @Provides
    fun provideMediaDao(db: AppDatabase): MediaDao = db.mediaDao()

    @Provides
    fun provideUserEntryDao(db: AppDatabase): UserEntryDao = db.userEntryDao()

    @Provides
    fun provideEnrichmentDao(db: AppDatabase): EnrichmentDao = db.enrichmentDao()

    @Provides
    fun provideRelationDao(db: AppDatabase): RelationDao = db.relationDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    @BaseHttpClient
    fun provideBaseHttpClient(json: Json): HttpClient = HttpClient(OkHttp) {
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000L
            socketTimeoutMillis = 15_000L
            requestTimeoutMillis = 20_000L
        }
        install(ContentNegotiation) {
            json(json)
        }
    }

    @Provides
    @Singleton
    @ImageHttpClient
    fun provideImageHttpClient(): HttpClient = HttpClient(OkHttp) {
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000L
            socketTimeoutMillis = 15_000L
            requestTimeoutMillis = 20_000L
        }
    }

    @Provides
    @Singleton
    fun provideImageLoader(
        @ApplicationContext context: Context,
        @ImageHttpClient httpClient: HttpClient,
    ): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(KtorNetworkFetcherFactory(httpClient = { httpClient }))
        }
        .memoryCache {
            MemoryCache.Builder()
                .maxSizePercent(context, 0.25)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("image_cache"))
                .maxSizeBytes(150L * 1024L * 1024L)
                .build()
        }
        .build()
}

/**
 * Delegates to [FakeTrackerRepository] strictly when explicit Demo Mode is active.
 * In non-demo mode, fails closed with [AuthRequiredException] if credentials or valid
 * decrypted tokens are missing — never writing production data into the fake tracker.
 */
@Singleton
class SwitchingTrackerRepository @Inject constructor(
    private val malTrackerRepository: MalTrackerRepository,
    private val fakeTrackerRepository: FakeTrackerRepository,
    private val preferencesRepository: PreferencesRepository,
    private val malAuthManager: MalAuthManager,
    private val tokenStore: TokenStore,
) : TrackerRepository {
    override val providerId: String
        get() = malTrackerRepository.providerId

    private suspend fun activeDelegate(): Result<TrackerRepository> {
        val prefs = preferencesRepository.preferences.first()
        if (prefs.useDemoMode) {
            return Result.success(fakeTrackerRepository)
        }
        if (!malAuthManager.isClientIdConfigured) {
            return Result.failure(AuthRequiredException("MyAnimeList client ID is not configured."))
        }
        return when (val tokenResult = tokenStore.readTokenResult()) {
            is TokenReadResult.Valid -> Result.success(malTrackerRepository)
            TokenReadResult.Missing -> Result.failure(
                AuthRequiredException("Please sign in to MyAnimeList to sync."),
            )
            is TokenReadResult.Corrupted -> Result.failure(
                AuthRequiredException(
                    "Stored MyAnimeList credentials could not be decrypted. Please sign in again.",
                    cause = tokenResult.cause,
                ),
            )
        }
    }

    private suspend inline fun <T> withDelegate(
        crossinline block: suspend TrackerRepository.() -> Result<T>,
    ): Result<T> = activeDelegate().fold(
        onSuccess = { delegate -> delegate.block() },
        onFailure = { error -> Result.failure(error) },
    )

    override suspend fun fetchCurrentUser(): Result<UserProfile> =
        withDelegate { fetchCurrentUser() }

    override suspend fun syncFullUserList(type: MediaType): Result<List<Pair<MediaItem, UserEntry>>> =
        withDelegate { syncFullUserList(type) }

    override suspend fun pushEntryUpdate(entry: UserEntry): Result<UserEntry> =
        withDelegate { pushEntryUpdate(entry) }

    override suspend fun deleteEntry(malId: Int, type: MediaType): Result<Unit> =
        withDelegate { deleteEntry(malId, type) }

    override suspend fun searchMedia(
        query: String,
        type: MediaType,
        limit: Int,
        offset: Int,
    ): Result<List<MediaItem>> = withDelegate { searchMedia(query, type, limit, offset) }

    override suspend fun fetchSeasonalAnime(
        year: Int,
        season: String,
        limit: Int,
    ): Result<List<MediaItem>> = withDelegate { fetchSeasonalAnime(year, season, limit) }

    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> =
        withDelegate { fetchSuggestions(limit = limit) }

    override suspend fun fetchRankings(
        type: MediaType,
        rankingType: String,
        limit: Int,
    ): Result<List<MediaItem>> = withDelegate { fetchRankings(type, rankingType, limit) }

    override suspend fun fetchMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> =
        withDelegate { fetchMediaDetail(malId, type) }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryBindingsModule {
    @Binds
    @Singleton
    abstract fun bindMediaRepository(impl: MediaRepositoryImpl): MediaRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(impl: PreferencesRepositoryImpl): PreferencesRepository

    @Binds
    @Singleton
    abstract fun bindTrackerRepository(impl: SwitchingTrackerRepository): TrackerRepository

    @Binds
    @Singleton
    abstract fun bindSyncScheduler(impl: WorkManagerSyncScheduler): SyncScheduler

    @Binds
    @Singleton
    abstract fun bindWidgetRefresher(impl: GlanceWidgetRefresher): WidgetRefresher
}
