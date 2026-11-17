package com.willone.willdesign.asset

import com.willone.willdesign.core.domain.ModelAssetRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AssetModule {
    @Binds abstract fun modelAssets(impl: DefaultModelAssetRepository): ModelAssetRepository
}
