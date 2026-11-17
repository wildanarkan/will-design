package com.willone.willdesign.core.data

import com.willone.willdesign.core.data.catalog.DefaultCatalogRepository
import com.willone.willdesign.core.data.pin.DefaultPinRepository
import com.willone.willdesign.core.domain.CatalogRepository
import com.willone.willdesign.core.domain.PinRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds abstract fun catalog(impl: DefaultCatalogRepository): CatalogRepository

    @Binds abstract fun pins(impl: DefaultPinRepository): PinRepository
}
