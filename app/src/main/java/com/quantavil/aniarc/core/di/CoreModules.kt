package com.quantavil.aniarc.core.di

import android.content.Context
import androidx.room.Room
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import com.quantavil.aniarc.core.data.DefaultDetailExtrasRepository
import com.quantavil.aniarc.core.data.DefaultDubRepository
import com.quantavil.aniarc.core.data.DefaultNewsRepository
import com.quantavil.aniarc.core.data.SwitchingTrackerRepository
import com.quantavil.aniarc.core.database.AppDatabase
import com.quantavil.aniarc.core.database.MediaRepositoryImpl
import com.quantavil.aniarc.core.database.PreferencesRepositoryImpl
import com.quantavil.aniarc.core.database.dao.EnrichmentDao
import com.quantavil.aniarc.core.database.dao.MediaDao
import com.quantavil.aniarc.core.database.dao.RelationDao
import com.quantavil.aniarc.core.database.dao.UserEntryDao
import com.quantavil.aniarc.core.domain.repository.DetailExtrasRepository
import com.quantavil.aniarc.core.domain.repository.DubRepository
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.NewsRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.SyncScheduler
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import com.quantavil.aniarc.core.domain.repository.WidgetRefresher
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
import kotlinx.serialization.json.Json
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
        installDebugHttpLogging()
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
    abstract fun bindDetailExtrasRepository(impl: DefaultDetailExtrasRepository): DetailExtrasRepository

    @Binds
    @Singleton
    abstract fun bindNewsRepository(impl: DefaultNewsRepository): NewsRepository

    @Binds
    @Singleton
    abstract fun bindDubRepository(impl: DefaultDubRepository): DubRepository

    @Binds
    @Singleton
    abstract fun bindSyncScheduler(impl: WorkManagerSyncScheduler): SyncScheduler

    @Binds
    @Singleton
    abstract fun bindWidgetRefresher(impl: GlanceWidgetRefresher): WidgetRefresher
}
