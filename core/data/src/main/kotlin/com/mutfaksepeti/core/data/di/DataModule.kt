package com.mutfaksepeti.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.mutfaksepeti.core.data.BuildConfig
import com.mutfaksepeti.core.data.demo.DemoAktuelRepository
import com.mutfaksepeti.core.data.demo.DemoPriceRepository
import com.mutfaksepeti.core.data.demo.SeedCatalogRepository
import com.mutfaksepeti.core.data.local.BasketDao
import com.mutfaksepeti.core.data.local.DataStoreUserSettingsRepository
import com.mutfaksepeti.core.data.local.MutfakSepetiDatabase
import com.mutfaksepeti.core.data.local.ReceiptDao
import com.mutfaksepeti.core.data.local.ResolvedPriceDao
import com.mutfaksepeti.core.data.remote.SupabaseConfig
import com.mutfaksepeti.core.data.remote.SupabasePriceRemoteDataSource
import com.mutfaksepeti.core.data.remote.SupabaseReceiptContributionRemoteDataSource
import com.mutfaksepeti.core.data.repository.DefaultUserDataDeletionRepository
import com.mutfaksepeti.core.data.repository.OfflineFirstAktuelRepository
import com.mutfaksepeti.core.data.repository.OfflineFirstPriceRepository
import com.mutfaksepeti.core.data.repository.OfflineFirstReceiptRepository
import com.mutfaksepeti.core.data.repository.RoomBasketRepository
import com.mutfaksepeti.core.data.repository.SeedLocationRepository
import com.mutfaksepeti.core.data.subscription.MockSubscriptionRepository
import com.mutfaksepeti.core.data.subscription.RevenueCatConfig
import com.mutfaksepeti.core.data.subscription.RevenueCatSubscriptionRepository
import com.mutfaksepeti.core.domain.basket.BasketEngine
import com.mutfaksepeti.core.domain.receipt.TurkishReceiptParser
import com.mutfaksepeti.core.domain.repository.AktuelRepository
import com.mutfaksepeti.core.domain.repository.BasketRepository
import com.mutfaksepeti.core.domain.repository.CatalogRepository
import com.mutfaksepeti.core.domain.repository.LocationRepository
import com.mutfaksepeti.core.domain.repository.PriceRepository
import com.mutfaksepeti.core.domain.repository.ReceiptRepository
import com.mutfaksepeti.core.domain.repository.SubscriptionRepository
import com.mutfaksepeti.core.domain.repository.UserDataDeletionRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.serializer.KotlinXSerializer
import javax.inject.Singleton
import kotlinx.serialization.json.Json

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds abstract fun catalog(impl: SeedCatalogRepository): CatalogRepository
    @Binds abstract fun locations(impl: SeedLocationRepository): LocationRepository
    @Binds abstract fun basket(impl: RoomBasketRepository): BasketRepository
    @Binds abstract fun settings(impl: DataStoreUserSettingsRepository): UserSettingsRepository

    companion object {
        @Provides @Singleton
        fun basketEngine(): BasketEngine = BasketEngine()

        @Provides @Singleton
        fun supabaseConfig(): SupabaseConfig = SupabaseConfig(
            url = BuildConfig.SUPABASE_URL,
            anonKey = BuildConfig.SUPABASE_ANON_KEY,
        )

        @Provides @Singleton
        fun supabaseClient(config: SupabaseConfig): SupabaseClient? {
            if (!config.isConfigured) return null
            return createSupabaseClient(
                supabaseUrl = config.url,
                supabaseKey = config.anonKey,
            ) {
                defaultSerializer = KotlinXSerializer(
                    Json {
                        ignoreUnknownKeys = true
                        encodeDefaults = true
                    },
                )
                install(Postgrest)
            }
        }

        @Provides @Singleton
        fun database(@ApplicationContext context: Context): MutfakSepetiDatabase =
            Room.databaseBuilder(context, MutfakSepetiDatabase::class.java, MutfakSepetiDatabase.DB_NAME)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()

        @Provides @Singleton
        fun basketDao(db: MutfakSepetiDatabase): BasketDao = db.basketDao()

        @Provides @Singleton
        fun resolvedPriceDao(db: MutfakSepetiDatabase): ResolvedPriceDao = db.resolvedPriceDao()

        @Provides @Singleton
        fun receiptDao(db: MutfakSepetiDatabase): ReceiptDao = db.receiptDao()

        @Provides @Singleton
        fun receiptParser(catalog: CatalogRepository): TurkishReceiptParser =
            TurkishReceiptParser(catalog.products())

        @Provides @Singleton
        fun preferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
            PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("mutfak_sepeti_prefs") }

        /**
         * Live Supabase + Room offline-first repository when credentials exist in local.properties/env;
         * gracefully falls back to bundled demo prices when credentials are absent.
         */
        @Provides @Singleton
        fun priceRepository(
            config: SupabaseConfig,
            client: SupabaseClient?,
            dao: ResolvedPriceDao,
            demo: DemoPriceRepository,
        ): PriceRepository = if (config.isConfigured && client != null) {
            OfflineFirstPriceRepository(dao = dao, remote = SupabasePriceRemoteDataSource(client))
        } else {
            demo
        }

        @Provides @Singleton
        fun aktuelRepository(
            dao: ResolvedPriceDao,
            priceRepository: PriceRepository,
            demo: DemoAktuelRepository,
        ): AktuelRepository = if (priceRepository is OfflineFirstPriceRepository) {
            OfflineFirstAktuelRepository(dao = dao, priceRepository = priceRepository)
        } else {
            demo
        }

        @Provides @Singleton
        fun receiptRepository(
            config: SupabaseConfig,
            client: SupabaseClient?,
            receiptDao: ReceiptDao,
            priceRepository: PriceRepository,
        ): ReceiptRepository = OfflineFirstReceiptRepository(
            receiptDao = receiptDao,
            remote = if (config.isConfigured && client != null) {
                SupabaseReceiptContributionRemoteDataSource(client)
            } else null,
            priceRepository = priceRepository,
        )

        @Provides @Singleton
        fun revenueCatConfig(): RevenueCatConfig = RevenueCatConfig(
            apiKey = BuildConfig.REVENUECAT_ANDROID_API_KEY,
        )

        @Provides @Singleton
        fun subscriptionRepository(
            @ApplicationContext context: Context,
            config: RevenueCatConfig,
            dataStore: DataStore<Preferences>,
        ): SubscriptionRepository = if (config.isConfigured) {
            RevenueCatSubscriptionRepository(context = context, config = config, dataStore = dataStore)
        } else {
            MockSubscriptionRepository(dataStore = dataStore)
        }

        @Provides @Singleton
        fun userDataDeletionRepository(
            database: MutfakSepetiDatabase,
            dataStore: DataStore<Preferences>,
            supabaseClient: SupabaseClient?,
        ): UserDataDeletionRepository = DefaultUserDataDeletionRepository(
            database = database,
            dataStore = dataStore,
            supabaseClient = supabaseClient,
        )
    }
}
