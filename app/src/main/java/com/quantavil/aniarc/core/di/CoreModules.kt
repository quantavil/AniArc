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
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.SyncScheduler
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.MalTrackerRepository
import com.quantavil.aniarc.core.security.TokenStore
import com.quantavil.aniarc.core.sync.WorkManagerSyncScheduler
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BaseHttpClient

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "aniarc.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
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
        install(ContentNegotiation) {
            json(json)
        }
    }

    @Provides
    @Singleton
    fun provideImageLoader(
        @ApplicationContext context: Context,
        @BaseHttpClient httpClient: HttpClient,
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
 * Delegates transparently to MAL API v2 when configured and authenticated with tokens,
 * and falls back cleanly to the deterministic 50-item FakeTrackerRepository in Demo/Mock mode.
 */
@Singleton
class SwitchingTrackerRepository @Inject constructor(
    private val malTrackerRepository: MalTrackerRepository,
    private val fakeTrackerRepository: FakeTrackerRepository,
    private val malAuthManager: MalAuthManager,
    private val tokenStore: TokenStore,
) : TrackerRepository {
    override val providerId: String
        get() = if (malAuthManager.isClientIdConfigured) {
            malTrackerRepository.providerId
        } else {
            fakeTrackerRepository.providerId
        }

    private suspend fun activeDelegate(): TrackerRepository =
        if (malAuthManager.isClientIdConfigured && tokenStore.readTokens() != null) {
            malTrackerRepository
        } else {
            fakeTrackerRepository
        }

    override suspend fun fetchCurrentUser(): Result<UserProfile> =
        activeDelegate().fetchCurrentUser()

    override suspend fun syncFullUserList(type: MediaType): Result<List<Pair<MediaItem, UserEntry>>> =
        activeDelegate().syncFullUserList(type)

    override suspend fun pushEntryUpdate(entry: UserEntry): Result<UserEntry> =
        activeDelegate().pushEntryUpdate(entry)

    override suspend fun deleteEntry(malId: Int, type: MediaType): Result<Unit> =
        activeDelegate().deleteEntry(malId, type)

    override suspend fun searchMedia(
        query: String,
        type: MediaType,
        limit: Int,
        offset: Int,
    ): Result<List<MediaItem>> = activeDelegate().searchMedia(query, type, limit, offset)

    override suspend fun fetchSeasonalAnime(
        year: Int,
        season: String,
        limit: Int,
    ): Result<List<MediaItem>> = activeDelegate().fetchSeasonalAnime(year, season, limit)

    override suspend fun fetchRankings(
        type: MediaType,
        rankingType: String,
        limit: Int,
    ): Result<List<MediaItem>> = activeDelegate().fetchRankings(type, rankingType, limit)

    override suspend fun fetchMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> =
        activeDelegate().fetchMediaDetail(malId, type)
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
}
