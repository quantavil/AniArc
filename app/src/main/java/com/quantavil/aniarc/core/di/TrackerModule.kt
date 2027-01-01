package com.quantavil.aniarc.core.di

import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.TrackerService
import com.quantavil.aniarc.core.network.anilist.AniListTrackerService
import com.quantavil.aniarc.core.network.mal.MalTrackerService
import dagger.Binds
import dagger.MapKey
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap

@MapKey
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class TrackerProviderKey(
    val value: TrackerProvider,
)

@Module
@InstallIn(SingletonComponent::class)
abstract class TrackerModule {
    @Binds
    @IntoMap
    @TrackerProviderKey(TrackerProvider.MAL)
    abstract fun bindMalTrackerService(impl: MalTrackerService): TrackerService

    @Binds
    @IntoMap
    @TrackerProviderKey(TrackerProvider.ANILIST)
    abstract fun bindAniListTrackerService(impl: AniListTrackerService): TrackerService
}
