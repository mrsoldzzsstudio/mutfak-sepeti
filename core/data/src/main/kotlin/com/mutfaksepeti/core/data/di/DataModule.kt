package com.mutfaksepeti.core.data.di

import com.mutfaksepeti.core.data.demo.DemoAktuelRepository
import com.mutfaksepeti.core.data.demo.DemoPriceRepository
import com.mutfaksepeti.core.data.demo.DemoUserSettingsRepository
import com.mutfaksepeti.core.data.demo.InMemoryBasketRepository
import com.mutfaksepeti.core.data.demo.SeedCatalogRepository
import com.mutfaksepeti.core.domain.basket.BasketEngine
import com.mutfaksepeti.core.domain.repository.AktuelRepository
import com.mutfaksepeti.core.domain.repository.BasketRepository
import com.mutfaksepeti.core.domain.repository.CatalogRepository
import com.mutfaksepeti.core.domain.repository.PriceRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds abstract fun catalog(impl: SeedCatalogRepository): CatalogRepository
    @Binds abstract fun basket(impl: InMemoryBasketRepository): BasketRepository
    @Binds abstract fun prices(impl: DemoPriceRepository): PriceRepository
    @Binds abstract fun aktuel(impl: DemoAktuelRepository): AktuelRepository
    @Binds abstract fun settings(impl: DemoUserSettingsRepository): UserSettingsRepository

    companion object {
        @Provides @Singleton
        fun basketEngine(): BasketEngine = BasketEngine()
    }
}
