package com.mutfaksepeti.feature.receipt

import com.mutfaksepeti.core.domain.receipt.TurkishReceiptParser
import com.mutfaksepeti.core.domain.repository.CatalogRepository
import com.mutfaksepeti.core.domain.repository.ReceiptRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.model.BaseUnit
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Category
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ReceiptInputType
import com.mutfaksepeti.core.model.ReceiptSaveOutcome
import com.mutfaksepeti.core.model.ReceiptSyncStatus
import com.mutfaksepeti.core.model.SavedReceipt
import com.mutfaksepeti.core.model.UserLocation
import com.mutfaksepeti.core.model.UserProfile
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
class ReceiptViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun groupVisualRowsMergesLeftItemColumnWithRightPriceColumn() {
        val boxes = listOf(
            // Left column (block 1)
            PositionedLine("SOLE AYCICEK YAGI 5L %01", left = 20, top = 100, bottom = 130),
            PositionedLine("DOST SUT 1L %01", left = 20, top = 150, bottom = 180),
            // Right column (block 2, slightly shifted vertically by 4px)
            PositionedLine("*489,90", left = 520, top = 104, bottom = 132),
            PositionedLine("*34,50", left = 520, top = 152, bottom = 181),
        )
        val merged = groupVisualRows(boxes)
        assertEquals(
            "SOLE AYCICEK YAGI 5L %01 *489,90\nDOST SUT 1L %01 *34,50",
            merged,
        )
    }

    @Test
    fun reviewDraftAllowsEditingLineAndPersistsConfirmedReceipt() = runTest(testDispatcher) {
        val products = listOf(
            CanonicalProduct("sunflower_oil", "Ayçiçek yağı", "dry_goods", BaseUnit.ML, 5000, 1000, 5000, true, true),
            CanonicalProduct("milk_uht", "Süt (uzun ömürlü)", "dairy", BaseUnit.ML, 1000, 1000, 1000, true, true),
        )
        val catalog = object : CatalogRepository {
            override fun categories() = listOf(Category("dry_goods", "Temel Gıda", 1))
            override fun products() = products
            override fun product(id: String) = products.firstOrNull { it.id == id }
        }
        val receiptsFlow = MutableStateFlow<List<SavedReceipt>>(emptyList())
        var lastContributeFlag: Boolean? = null
        val receiptRepo = object : ReceiptRepository {
            override fun observeReceipts(): Flow<List<SavedReceipt>> = receiptsFlow
            override suspend fun saveReceipt(receipt: SavedReceipt, contributeToCommunity: Boolean): Result<ReceiptSaveOutcome> {
                lastContributeFlag = contributeToCommunity
                receiptsFlow.value = receiptsFlow.value + receipt
                return Result.success(ReceiptSaveOutcome(receipt.lines.size, receipt.lines.size, ReceiptSyncStatus.SYNCED))
            }
            override suspend fun deleteReceipt(receiptId: String) {
                receiptsFlow.value = receiptsFlow.value.filterNot { it.id == receiptId }
            }
        }
        val settings = object : UserSettingsRepository {
            private val p = MutableStateFlow(UserProfile(onboardingCompleted = true))
            override fun observeProfile(): Flow<UserProfile> = p
            override fun observeDistrictId(): Flow<String> = p.map { it.location.districtId }
            override fun observeDistrictLabel(): Flow<String> = p.map { it.location.label }
            override fun observeOnboardingCompleted(): Flow<Boolean> = p.map { it.onboardingCompleted }
            override suspend fun completeOnboarding(location: UserLocation, householdSize: Int, hasBaby: Boolean, hasPet: Boolean) {}
            override suspend fun updateLocation(location: UserLocation) {}
            override suspend fun setSharePricesByDefault(enabled: Boolean) {}
            override val isDemoData: Boolean = true
        }
        val fakeSub = object : com.mutfaksepeti.core.domain.repository.SubscriptionRepository {
            override fun observeEntitlement() = MutableStateFlow(com.mutfaksepeti.core.model.EntitlementStatus())
            override suspend fun fetchOfferings() = com.mutfaksepeti.core.model.PaywallOfferings.Fallback
            override suspend fun purchase(activityHost: Any, plan: com.mutfaksepeti.core.model.SubscriptionPlan) =
                Result.success(com.mutfaksepeti.core.model.EntitlementStatus())
            override suspend fun restorePurchases() = Result.success(com.mutfaksepeti.core.model.EntitlementStatus())
            override suspend fun refreshEntitlement() = Unit
            override suspend fun setDebugPremiumOverride(enabled: Boolean?) = Unit
            override val isRevenueCatConfigured = false
        }

        val vm = ReceiptViewModel(
            catalog = catalog,
            parser = TurkishReceiptParser(products),
            receiptRepository = receiptRepo,
            userSettingsRepository = settings,
            subscriptionRepository = fakeSub,
            ocrEngine = MlKitReceiptOcrEngine(),
        )
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.parseRawTextForTest(
            """
            BİM BİRLEŞİK MAĞAZALAR A.Ş.
            TARİH: 01.12.2026
            SOLE AYCICEK YAGI 5L %01 *489,90
            DOST SUT 1L %01 *34,50
            TOPLAM *524,40
            """.trimIndent(),
            ReceiptInputType.SCAN,
        )
        advanceUntilIdle()

        val draft = vm.uiState.value.draft
        assertNotNull(draft)
        assertEquals(Chain.BIM, draft.chain)
        assertEquals(2, draft.lines.size)

        // Edit first line price and uncheck second line
        vm.updateLine(draft.lines[0].id, "475,00", "sunflower_oil")
        vm.toggleLine(draft.lines[1].id)
        vm.toggleShareAnonymized(false)
        advanceUntilIdle()

        val edited = vm.uiState.value.draft!!
        assertEquals(1, edited.selectedLines.size)
        assertEquals(Kurus(47_500L), edited.selectedTotal)

        vm.confirmAndSave()
        advanceUntilIdle()

        assertNull(vm.uiState.value.draft)
        assertEquals(false, lastContributeFlag)
        assertEquals(1, receiptsFlow.first().size)
        assertEquals(Kurus(47_500L), receiptsFlow.first().single().total)
        assertTrue(vm.uiState.value.lastSaveOutcome != null)

        collector.cancel()
    }
}
