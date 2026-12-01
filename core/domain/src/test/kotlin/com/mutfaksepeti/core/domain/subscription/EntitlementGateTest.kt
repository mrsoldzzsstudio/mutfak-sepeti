package com.mutfaksepeti.core.domain.subscription

import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.EntitlementStatus
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ReceiptInputType
import com.mutfaksepeti.core.model.ReceiptSyncStatus
import com.mutfaksepeti.core.model.SavedReceipt
import com.mutfaksepeti.core.model.SubscriptionTier
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EntitlementGateTest {

    private val free = EntitlementStatus(SubscriptionTier.FREE)
    private val premium = EntitlementStatus(SubscriptionTier.PREMIUM)

    @Test
    fun basketAndSplitLimitsMatchAdr0006() {
        assertEquals(10, EntitlementGate.maxBasketItems(free))
        assertEquals(30, EntitlementGate.maxBasketItems(premium))
        assertTrue(EntitlementGate.canAddBasketItem(9, free))
        assertFalse(EntitlementGate.canAddBasketItem(10, free))
        assertTrue(EntitlementGate.canAddBasketItem(25, premium))
        assertFalse(EntitlementGate.canAddBasketItem(30, premium))

        assertFalse(EntitlementGate.canViewFullSplit(free))
        assertTrue(EntitlementGate.canViewFullSplit(premium))
        assertFalse(EntitlementGate.canUseCatalogPushAlerts(free))
        assertTrue(EntitlementGate.canUseCatalogPushAlerts(premium))
    }

    @Test
    fun inflationHistoryWindowIs4WeeksForFreeAndUnlimitedForPremium() {
        val today = LocalDate.of(2026, 12, 1)
        val recent = SavedReceipt("r1", Chain.BIM, "istanbul-kadikoy", "2026-11-20", Kurus(10_000), ReceiptInputType.SCAN, ReceiptSyncStatus.LOCAL_ONLY, 0, emptyList())
        val older = SavedReceipt("r2", Chain.A101, "istanbul-kadikoy", "2026-10-15", Kurus(12_000), ReceiptInputType.SCAN, ReceiptSyncStatus.LOCAL_ONLY, 0, emptyList())
        val all = listOf(recent, older)

        assertEquals(listOf(recent), EntitlementGate.filterReceiptsForInflation(all, free, today))
        assertTrue(EntitlementGate.hasOlderHiddenReceipts(all, free, today))

        assertEquals(all, EntitlementGate.filterReceiptsForInflation(all, premium, today))
        assertFalse(EntitlementGate.hasOlderHiddenReceipts(all, premium, today))
    }
}
