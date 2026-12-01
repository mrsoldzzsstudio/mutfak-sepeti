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

    @Test
    fun receiptRepositorySavesToRoomAndContributesAnonymizedPricesOnly() = runTest {
        val submitted = mutableListOf<com.mutfaksepeti.core.data.remote.AnonymizedPriceItem>()
        var failNetwork = false
        val fakeRemote = object : com.mutfaksepeti.core.data.remote.ReceiptContributionRemoteDataSource {
            override suspend fun submitPrices(
                chainId: String,
                districtId: String,
                observedOn: String,
                items: List<com.mutfaksepeti.core.data.remote.AnonymizedPriceItem>,
            ): com.mutfaksepeti.core.data.remote.ReceiptContributionResultDto {
                if (failNetwork) throw IOException("Offline")
                submitted += items
                return com.mutfaksepeti.core.data.remote.ReceiptContributionResultDto(acceptedCount = items.size)
            }
        }
        val demoPrices = com.mutfaksepeti.core.data.demo.DemoPriceRepository()
        val repo = com.mutfaksepeti.core.data.repository.OfflineFirstReceiptRepository(
            receiptDao = db.receiptDao(),
            remote = fakeRemote,
            priceRepository = demoPrices,
        )

        val receipt = com.mutfaksepeti.core.model.SavedReceipt(
            id = "rec-1",
            chain = Chain.BIM,
            districtId = "istanbul-kadikoy",
            purchasedDate = "2026-12-01",
            total = Kurus(52_440L),
            inputType = com.mutfaksepeti.core.model.ReceiptInputType.SCAN,
            syncStatus = com.mutfaksepeti.core.model.ReceiptSyncStatus.LOCAL_ONLY,
            contributedCount = 0,
            lines = listOf(
                com.mutfaksepeti.core.model.SavedReceiptLine(0, "rec-1", "Ayçiçek yağı 5 L", "sunflower_oil", 5000L, Kurus(48_990L), Kurus(48_990L)),
                com.mutfaksepeti.core.model.SavedReceiptLine(0, "rec-1", "İthal sos", null, 1L, Kurus(3_450L), Kurus(3_450L)),
            ),
        )

        val outcome = repo.saveReceipt(receipt, contributeToCommunity = true).getOrThrow()
        assertEquals(2, outcome.savedLinesCount)
        assertEquals(1, outcome.contributedCount) // only matched canonical item sent
        assertEquals(com.mutfaksepeti.core.model.ReceiptSyncStatus.SYNCED, outcome.syncStatus)
        assertEquals(1, submitted.size)
        assertEquals("sunflower_oil", submitted.single().canonicalId)

        val stored = repo.observeReceipts().first()
        assertEquals(1, stored.size)
        assertEquals(2, stored.single().lines.size)

        // Offline contribution falls back to PENDING_SYNC without losing local Room receipt
        failNetwork = true
        val offlineReceipt = receipt.copy(id = "rec-2", purchasedDate = "2026-12-02")
        val offlineOutcome = repo.saveReceipt(offlineReceipt, contributeToCommunity = true).getOrThrow()
        assertEquals(com.mutfaksepeti.core.model.ReceiptSyncStatus.PENDING_SYNC, offlineOutcome.syncStatus)
        assertEquals(2, repo.observeReceipts().first().size)

        repo.deleteReceipt("rec-2")
        assertEquals(1, repo.observeReceipts().first().size)
    }

    @Test
    fun mockSubscriptionAndFullUserDataDeletionWipeRoomAndDataStore() = runTest {
        val file = File(context.cacheDir, "test_delete_${System.nanoTime()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { file }

        val settings = DataStoreUserSettingsRepository(dataStore, SupabaseConfig("", ""))
        val basket = RoomBasketRepository(db.basketDao())
        val receipts = com.mutfaksepeti.core.data.repository.OfflineFirstReceiptRepository(
            receiptDao = db.receiptDao(),
            remote = null,
            priceRepository = com.mutfaksepeti.core.data.demo.DemoPriceRepository(),
        )
        val subscription = com.mutfaksepeti.core.data.subscription.MockSubscriptionRepository(dataStore)
        val deletion = com.mutfaksepeti.core.data.repository.DefaultUserDataDeletionRepository(db, dataStore, null)

        // Seed state across Room + DataStore + Mock entitlement
        settings.completeOnboarding(UserLocation.DefaultPilot, householdSize = 3, hasBaby = true, hasPet = false)
        settings.setSharePricesByDefault(false)
        basket.add("sunflower_oil", 5000L)
        receipts.saveReceipt(
            com.mutfaksepeti.core.model.SavedReceipt(
                id = "rec-del",
                chain = Chain.BIM,
                districtId = "istanbul-kadikoy",
                purchasedDate = "2026-12-01",
                total = Kurus(48_990L),
                inputType = com.mutfaksepeti.core.model.ReceiptInputType.SCAN,
                syncStatus = com.mutfaksepeti.core.model.ReceiptSyncStatus.LOCAL_ONLY,
                contributedCount = 0,
                lines = listOf(
                    com.mutfaksepeti.core.model.SavedReceiptLine(0, "rec-del", "Ayçiçek yağı 5 L", "sunflower_oil", 5000L, Kurus(48_990L), Kurus(48_990L)),
                ),
            ),
            contributeToCommunity = false,
        )

        assertFalse(subscription.observeEntitlement().first().isPremium)
        subscription.setDebugPremiumOverride(true)
        assertTrue(subscription.observeEntitlement().first().isPremium)

        // Full deletion wipes every Room table and DataStore key
        assertTrue(deletion.deleteAllUserData().isSuccess)
        assertTrue(basket.observeBasket().first().isEmpty())
        assertTrue(receipts.observeReceipts().first().isEmpty())
        assertFalse(settings.observeOnboardingCompleted().first())
        assertTrue(settings.observeProfile().first().sharePricesByDefault)
        assertFalse(subscription.observeEntitlement().first().isPremium)

        file.delete()
    }
}
