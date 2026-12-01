package com.mutfaksepeti.feature.settings

import com.mutfaksepeti.core.domain.repository.SubscriptionRepository
import com.mutfaksepeti.core.domain.repository.UserDataDeletionRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.model.EntitlementStatus
import com.mutfaksepeti.core.model.PaywallOfferings
import com.mutfaksepeti.core.model.PlanPeriod
import com.mutfaksepeti.core.model.SubscriptionPlan
import com.mutfaksepeti.core.model.SubscriptionTier
import com.mutfaksepeti.core.model.UserLocation
import com.mutfaksepeti.core.model.UserProfile
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PaywallAndSettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeSubscriptionRepo : SubscriptionRepository {
        val entitlement = MutableStateFlow(EntitlementStatus(SubscriptionTier.FREE))
        var offerings = PaywallOfferings.Fallback
        var failPurchase = false

        override fun observeEntitlement(): Flow<EntitlementStatus> = entitlement
        override suspend fun fetchOfferings(): PaywallOfferings = offerings
        override suspend fun purchase(activityHost: Any, plan: SubscriptionPlan): Result<EntitlementStatus> {
            if (failPurchase) return Result.failure(RuntimeException("cancelled"))
            val updated = EntitlementStatus(SubscriptionTier.PREMIUM, activeProductId = plan.id)
            entitlement.value = updated
            return Result.success(updated)
        }
        override suspend fun restorePurchases(): Result<EntitlementStatus> = Result.success(entitlement.value)
        override suspend fun refreshEntitlement() = Unit
        override suspend fun setDebugPremiumOverride(enabled: Boolean?) {
            entitlement.value = EntitlementStatus(
                tier = if (enabled == true) SubscriptionTier.PREMIUM else SubscriptionTier.FREE,
                isDebugOverride = enabled != null,
            )
        }
        override val isRevenueCatConfigured: Boolean = false
    }

    private class FakeSettingsRepo : UserSettingsRepository {
        val profile = MutableStateFlow(UserProfile(onboardingCompleted = true))
        override fun observeProfile(): Flow<UserProfile> = profile
        override fun observeDistrictId(): Flow<String> = profile.map { it.location.districtId }
        override fun observeDistrictLabel(): Flow<String> = profile.map { it.location.label }
        override fun observeOnboardingCompleted(): Flow<Boolean> = profile.map { it.onboardingCompleted }
        override suspend fun completeOnboarding(location: UserLocation, householdSize: Int, hasBaby: Boolean, hasPet: Boolean) {}
        override suspend fun updateLocation(location: UserLocation) {
            profile.value = profile.value.copy(location = location)
        }
        override suspend fun setSharePricesByDefault(enabled: Boolean) {
            profile.value = profile.value.copy(sharePricesByDefault = enabled)
        }
        override val isDemoData: Boolean = true
    }

    @Test
    fun paywallLoadsOfferingsSwitchesPlanAndHandlesPurchaseAndRestore() = runTest(testDispatcher) {
        val sub = FakeSubscriptionRepo()
        val vm = PaywallViewModel(sub)
        val job = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertFalse(vm.uiState.value.loadingOfferings)
        assertEquals(PlanPeriod.YEARLY, vm.uiState.value.selectedPeriod)
        assertEquals("599 ₺", vm.uiState.value.selectedPlan.priceFormatted)
        assertTrue(vm.uiState.value.selectedPlan.hasFreeTrial)

        vm.selectPeriod(PlanPeriod.MONTHLY)
        advanceUntilIdle()
        assertEquals("79 ₺", vm.uiState.value.selectedPlan.priceFormatted)
        assertFalse(vm.uiState.value.selectedPlan.hasFreeTrial)

        // Restore when free reports NOTHING_TO_RESTORE
        vm.restorePurchases()
        advanceUntilIdle()
        assertEquals(PaywallMessage.NOTHING_TO_RESTORE, vm.uiState.value.message)

        // Purchase activates premium
        vm.purchase("mockActivity")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.entitlement.isPremium)
        assertNull(vm.uiState.value.message)

        // Restore when premium reports RESTORED
        vm.restorePurchases()
        advanceUntilIdle()
        assertEquals(PaywallMessage.RESTORED, vm.uiState.value.message)

        job.cancel()
    }

    @Test
    fun settingsTogglesPrivacyDebugPremiumAndDeletesAllUserData() = runTest(testDispatcher) {
        val settingsRepo = FakeSettingsRepo()
        val subRepo = FakeSubscriptionRepo()
        var deletedCalled = false
        val deleteRepo = object : UserDataDeletionRepository {
            override suspend fun deleteAllUserData(): Result<Unit> {
                deletedCalled = true
                return Result.success(Unit)
            }
        }
        val vm = SettingsViewModel(settingsRepo, subRepo, deleteRepo)
        val job = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.setSharePricesByDefault(false)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.profile.sharePricesByDefault)

        vm.setDebugPremiumOverride(true)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.entitlement.isPremium)

        vm.deleteAllData()
        advanceUntilIdle()
        assertTrue(deletedCalled)
        assertTrue(vm.uiState.value.deleted)

        job.cancel()
    }
}
