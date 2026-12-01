package com.mutfaksepeti.feature.onboarding

import com.mutfaksepeti.core.domain.repository.BasketRepository
import com.mutfaksepeti.core.domain.repository.CatalogRepository
import com.mutfaksepeti.core.domain.repository.LocationRepository
import com.mutfaksepeti.core.domain.repository.PriceRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.model.BaseUnit
import com.mutfaksepeti.core.model.BasketItem
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Category
import com.mutfaksepeti.core.model.City
import com.mutfaksepeti.core.model.District
import com.mutfaksepeti.core.model.ResolvedPrice
import com.mutfaksepeti.core.model.SyncState
import com.mutfaksepeti.core.model.UserLocation
import com.mutfaksepeti.core.model.UserProfile
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun fakeCatalog(): CatalogRepository {
        val defaults = (1..25).map { i ->
            CanonicalProduct(
                id = "staple_$i",
                nameTr = "Ürün $i",
                categoryId = "dry_goods",
                baseUnit = BaseUnit.G,
                defaultQty = 1000L,
                packMin = 500L,
                packMax = 2000L,
                isOnboardingDefault = true,
                isCore35 = true,
            )
        }
        val extras = listOf(
            CanonicalProduct("diapers_size4", "Bebek bezi", "baby", BaseUnit.PIECE, 60L, 40L, 100L, false, true),
            CanonicalProduct("baby_wipes", "Islak mendil", "baby", BaseUnit.PIECE, 3L, 1L, 6L, false, false),
            CanonicalProduct("cat_food_dry", "Kedi maması", "pet", BaseUnit.G, 1500L, 1000L, 5000L, false, false),
            CanonicalProduct("cat_litter", "Kedi kumu", "pet", BaseUnit.G, 10000L, 5000L, 20000L, false, false),
        )
        val all = defaults + extras
        return object : CatalogRepository {
            override fun categories() = listOf(
                Category("dry_goods", "Temel Gıda", 1),
                Category("baby", "Bebek", 2),
                Category("pet", "Evcil Hayvan", 3),
            )
            override fun products() = all
            override fun product(id: String) = all.firstOrNull { it.id == id }
        }
    }

    private fun fakeLocations() = object : LocationRepository {
        private val cities = listOf(
            City("istanbul", "İstanbul", true),
            City("ankara", "Ankara", true),
            City("antalya", "Antalya", true),
        )
        private val districts = listOf(
            District("istanbul-kadikoy", "istanbul", "Kadıköy"),
            District("ankara-cankaya", "ankara", "Çankaya"),
            District("antalya-muratpasa", "antalya", "Muratpaşa"),
        )
        override fun cities() = cities
        override fun districtsForCity(cityId: String) = districts.filter { it.cityId == cityId }
        override fun district(districtId: String) = districts.firstOrNull { it.id == districtId }
        override fun toUserLocation(districtId: String): UserLocation? {
            val d = district(districtId) ?: return null
            val c = cities.first { it.id == d.cityId }
            return UserLocation(d.id, c.id, "${d.name}, ${c.name}", c.isPilot)
        }
    }

    private class FakeBasketRepo : BasketRepository {
        val items = MutableStateFlow<List<BasketItem>>(emptyList())
        override fun observeBasket(): Flow<List<BasketItem>> = items
        override suspend fun add(canonicalId: String, qty: Long) { items.value += BasketItem(canonicalId, qty) }
        override suspend fun updateQty(canonicalId: String, qty: Long) {}
        override suspend fun remove(canonicalId: String) {}
        override suspend fun replaceAll(items: List<BasketItem>) { this.items.value = items }
    }

    private class FakeSettingsRepo : UserSettingsRepository {
        val profile = MutableStateFlow(UserProfile(onboardingCompleted = false))
        override fun observeProfile(): Flow<UserProfile> = profile
        override fun observeDistrictId(): Flow<String> = profile.map { it.location.districtId }
        override fun observeDistrictLabel(): Flow<String> = profile.map { it.location.label }
        override fun observeOnboardingCompleted(): Flow<Boolean> = profile.map { it.onboardingCompleted }
        override suspend fun completeOnboarding(location: UserLocation, householdSize: Int, hasBaby: Boolean, hasPet: Boolean) {
            profile.value = UserProfile(true, location, householdSize, hasBaby, hasPet)
        }
        override suspend fun updateLocation(location: UserLocation) {
            profile.value = profile.value.copy(location = location)
        }
        override suspend fun setSharePricesByDefault(enabled: Boolean) {
            profile.value = profile.value.copy(sharePricesByDefault = enabled)
        }
        override val isDemoData: Boolean = true
    }

    private class FakePriceRepo : PriceRepository {
        val refreshedDistricts = mutableListOf<String>()
        override fun observeResolvedPrices(districtId: String, canonicalIds: Set<String>): Flow<List<ResolvedPrice>> =
            flowOf(emptyList())
        override suspend fun refresh(districtId: String, force: Boolean): Result<Int> {
            refreshedDistricts += districtId
            return Result.success(0)
        }
        override fun observeSyncState(): Flow<SyncState> = flowOf(SyncState.IDLE)
    }

    @Test
    fun preselects25DefaultsAndCompletesPilotFlow() = runTest(testDispatcher) {
        val basket = FakeBasketRepo()
        val settings = FakeSettingsRepo()
        val prices = FakePriceRepo()
        val vm = OnboardingViewModel(fakeCatalog(), fakeLocations(), basket, settings, prices)

        assertEquals(OnboardingStep.WELCOME, vm.uiState.value.step)
        assertEquals(25, vm.uiState.value.selectedProductIds.size)

        vm.start()
        assertEquals(OnboardingStep.LOCATION, vm.uiState.value.step)
        assertFalse(vm.uiState.value.canContinueFromLocation)

        vm.selectCity("ankara")
        vm.selectDistrict("ankara-cankaya")
        assertTrue(vm.uiState.value.canContinueFromLocation)

        vm.continueToStaples()
        assertEquals(OnboardingStep.STAPLES, vm.uiState.value.step)

        vm.setHouseholdSize(4)
        vm.toggleBaby()
        assertTrue("diapers_size4" in vm.uiState.value.selectedProductIds)
        assertEquals(27, vm.uiState.value.selectedProductIds.size)

        vm.toggleProduct("staple_1")
        assertEquals(26, vm.uiState.value.selectedProductIds.size)

        vm.complete("Türkiye geneli (Aktüel)")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.completed)
        assertEquals(26, basket.items.value.size)
        assertEquals("ankara-cankaya", settings.profile.value.location.districtId)
        assertTrue(settings.profile.value.onboardingCompleted)
        assertTrue(settings.profile.value.hasBaby)
        assertEquals(listOf("ankara-cankaya"), prices.refreshedDistricts)
    }

    @Test
    fun nonPilotFallbackSavesNonPilotModeAndCompletes() = runTest(testDispatcher) {
        val basket = FakeBasketRepo()
        val settings = FakeSettingsRepo()
        val prices = FakePriceRepo()
        val vm = OnboardingViewModel(fakeCatalog(), fakeLocations(), basket, settings, prices)

        vm.start()
        vm.selectNonPilot()
        assertTrue(vm.uiState.value.canContinueFromLocation)
        vm.continueToStaples()

        vm.togglePet()
        assertTrue("cat_food_dry" in vm.uiState.value.selectedProductIds)
        assertTrue("cat_litter" in vm.uiState.value.selectedProductIds)

        vm.complete("Türkiye geneli (Aktüel)")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.completed)
        assertFalse(settings.profile.value.location.isPilot)
        assertEquals(UserLocation.NON_PILOT_DISTRICT_ID, settings.profile.value.location.districtId)
        assertEquals(listOf(UserLocation.NON_PILOT_DISTRICT_ID), prices.refreshedDistricts)
    }
}
