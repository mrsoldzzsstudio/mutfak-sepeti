package com.mutfaksepeti.core.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mutfaksepeti.core.data.local.DataStoreUserSettingsRepository
import com.mutfaksepeti.core.data.local.MutfakSepetiDatabase
import com.mutfaksepeti.core.data.remote.PriceRemoteDataSource
import com.mutfaksepeti.core.data.remote.RemoteResolvedPriceDto
import com.mutfaksepeti.core.data.remote.SupabaseConfig
import com.mutfaksepeti.core.data.repository.OfflineFirstAktuelRepository
import com.mutfaksepeti.core.data.repository.OfflineFirstPriceRepository
import com.mutfaksepeti.core.data.repository.RoomBasketRepository
import com.mutfaksepeti.core.data.repository.SeedLocationRepository
import com.mutfaksepeti.core.model.BasketItem
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.FreshnessBadge
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.SyncState
import com.mutfaksepeti.core.model.UserLocation
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomAndSyncTest {

    private lateinit var db: MutfakSepetiDatabase
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MutfakSepetiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun roomBasketPersistsAddUpdateRemoveAndAtomicReplace() = runTest {
        val repo = RoomBasketRepository(db.basketDao())

        repo.add("sunflower_oil", 5000L)
        repo.add("eggs_30", 30L)
        assertEquals(
            listOf(BasketItem("sunflower_oil", 5000L), BasketItem("eggs_30", 30L)),
            repo.observeBasket().first(),
        )

        repo.updateQty("eggs_30", 60L)
        assertEquals(60L, repo.observeBasket().first().first { it.canonicalId == "eggs_30" }.qty)

        repo.remove("sunflower_oil")
        assertEquals(listOf(BasketItem("eggs_30", 60L)), repo.observeBasket().first())

        repo.replaceAll(listOf(BasketItem("milk_uht", 2000L), BasketItem("black_tea", 1000L)))
        assertEquals(
            listOf(BasketItem("milk_uht", 2000L), BasketItem("black_tea", 1000L)),
            repo.observeBasket().first(),
        )
    }

    @Test
    fun offlineFirstPriceAndAktuelCacheSyncAndSurviveOfflineErrors() = runTest {
        var now = 1_000_000L
        var remoteCalls = 0
        var shouldFail = false
        val remoteRows = mutableListOf(
            RemoteResolvedPriceDto(
                canonicalId = "sunflower_oil",
                chainId = "BIM",
                labelTr = "Ayçiçek yağı 5 L",
                packQty = 5000L,
                priceKurus = 41050L,
                regularPriceKurus = 48250L,
                isPromo = true,
                promoValidTo = "2026-12-07",
                confidence = 0.9,
                ageDays = 0,
                badge = "AKTUEL",
                scope = "NATIONAL",
            ),
            RemoteResolvedPriceDto(
                canonicalId = "sunflower_oil",
                chainId = "A101",
                labelTr = "Ayçiçek yağı 5 L",
                packQty = 5000L,
                priceKurus = 49990L,
                isPromo = false,
                confidence = 0.85,
                ageDays = 0,
                badge = "VERIFIED_TODAY",
                scope = "DISTRICT",
            ),
            // Expired promo should be filtered out by Aktüel observer
            RemoteResolvedPriceDto(
                canonicalId = "eggs_30",
                chainId = "SOK",
                labelTr = "Yumurta 30'lu",
                packQty = 30L,
                priceKurus = 15990L,
                regularPriceKurus = 18990L,
                isPromo = true,
                promoValidTo = "2026-11-30",
                confidence = 0.9,
                ageDays = 2,
                badge = "AKTUEL",
                scope = "NATIONAL",
            ),
        )
        val fakeRemote = object : PriceRemoteDataSource {
            override suspend fun fetchResolvedPrices(
                districtId: String,
                canonicalIds: Set<String>?,
            ): List<RemoteResolvedPriceDto> {
                remoteCalls++
                if (shouldFail) throw IOException("No internet")
                return remoteRows.toList()
            }
        }
        val bgScope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val priceRepo = OfflineFirstPriceRepository(
            dao = db.resolvedPriceDao(),
            remote = fakeRemote,
            scope = bgScope,
            clock = { now },
            staleAfterMillis = 60_000L,
        )
        val aktuelRepo = OfflineFirstAktuelRepository(
            dao = db.resolvedPriceDao(),
            priceRepository = priceRepo,
            scope = bgScope,
            todayProvider = { LocalDate.of(2026, 12, 1) },
        )

        // Initial refresh writes to Room and leaves SyncState.IDLE
        val synced = priceRepo.refresh("istanbul-kadikoy", force = true)
        assertTrue(synced.isSuccess)
        assertEquals(3, synced.getOrThrow())
        assertEquals(SyncState.IDLE, priceRepo.observeSyncState().first())

        val cached = priceRepo.observeResolvedPrices("istanbul-kadikoy", setOf("sunflower_oil")).first()
        assertEquals(2, cached.size)
        val bim = cached.first { it.chain == Chain.BIM }
        assertEquals(Kurus(41050L), bim.price)
        assertEquals(FreshnessBadge.AKTUEL, bim.badge)

        // Non-forced refresh within stale window skips remote call
        val callsBefore = remoteCalls
        priceRepo.refresh("istanbul-kadikoy", force = false)
        assertEquals(callsBefore, remoteCalls)

        // Aktüel observer returns only active promos (>= 2026-12-01)
        val deals = aktuelRepo.observeDeals("istanbul-kadikoy").first()
        assertEquals(1, deals.size)
        assertEquals("sunflower_oil", deals.single().canonicalId)

        // Advance past stale window + fail network: SyncState becomes OFFLINE, cached Room rows remain readable
        now += 120_000L
        shouldFail = true
        val offlineResult = priceRepo.refresh("istanbul-kadikoy", force = true)
        assertTrue(offlineResult.isFailure)
        assertEquals(SyncState.OFFLINE, priceRepo.observeSyncState().first())
        assertEquals(2, priceRepo.observeResolvedPrices("istanbul-kadikoy", setOf("sunflower_oil")).first().size)

        // Network returns: SyncState recovers to IDLE
        shouldFail = false
        assertTrue(priceRepo.refresh("istanbul-kadikoy", force = true).isSuccess)
        assertEquals(SyncState.IDLE, priceRepo.observeSyncState().first())
    }

    @Test
    fun dataStoreSettingsPersistsOnboardingAndLocationAndRespectsDemoFlag() = runTest {
        val file = File(context.cacheDir, "test_prefs_${System.nanoTime()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }

        val demoSettings = DataStoreUserSettingsRepository(dataStore, SupabaseConfig("", ""))
        assertTrue(demoSettings.isDemoData)
        assertFalse(demoSettings.observeOnboardingCompleted().first())

        val liveSettings = DataStoreUserSettingsRepository(dataStore, SupabaseConfig("https://x.supabase.co", "anon-key"))
        assertFalse(liveSettings.isDemoData)

        val cankaya = UserLocation("ankara-cankaya", "ankara", "Çankaya, Ankara", isPilot = true)
        demoSettings.completeOnboarding(location = cankaya, householdSize = 4, hasBaby = true, hasPet = false)

        val profile = demoSettings.observeProfile().first()
        assertTrue(profile.onboardingCompleted)
        assertEquals(cankaya, profile.location)
        assertEquals(4, profile.householdSize)
        assertTrue(profile.hasBaby)
        assertFalse(profile.hasPet)

        val nonPilot = UserLocation.nonPilot("Türkiye geneli (Aktüel)")
        demoSettings.updateLocation(nonPilot)
        assertEquals(UserLocation.NON_PILOT_DISTRICT_ID, demoSettings.observeDistrictId().first())
        assertFalse(demoSettings.observeProfile().first().location.isPilot)
        assertTrue(demoSettings.observeOnboardingCompleted().first())

        file.delete()
    }

    @Test
    fun seedLocationsCoverAllThreePilotCitiesAnd83Districts() {
        val repo = SeedLocationRepository()
        assertEquals(listOf("istanbul", "ankara", "antalya"), repo.cities().map { it.id })
        assertEquals(39, repo.districtsForCity("istanbul").size)
        assertEquals(25, repo.districtsForCity("ankara").size)
        assertEquals(19, repo.districtsForCity("antalya").size)
        assertEquals("Kadıköy, İstanbul", repo.toUserLocation("istanbul-kadikoy")?.label)
        assertEquals("Muratpaşa, Antalya", repo.toUserLocation("antalya-muratpasa")?.label)
    }
}
