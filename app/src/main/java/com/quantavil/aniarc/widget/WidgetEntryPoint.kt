package com.quantavil.aniarc.widget

import coil3.ImageLoader
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun mediaRepository(): MediaRepository
    fun preferencesRepository(): PreferencesRepository
    fun imageLoader(): ImageLoader
}
