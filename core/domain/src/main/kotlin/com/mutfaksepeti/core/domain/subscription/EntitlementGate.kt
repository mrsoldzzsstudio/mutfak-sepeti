package com.mutfaksepeti.core.domain.subscription

import com.mutfaksepeti.core.model.EntitlementStatus
import com.mutfaksepeti.core.model.SavedReceipt
import java.time.LocalDate

/**
 * Centralized Free vs. Premium rules (ADR-0006):
 *  • Free: 10 basket items, single-store totals, WhatsApp share, unlimited receipts,
 *    Aktüel in-app matches, 2-store split teaser, last 4 weeks of Benim Enflasyonum.
 *  • Premium: 30 basket items, full 2-store smart split, catalog-day push alerts,
 *    brand lock, full Benim Enflasyonum history.
 */
object EntitlementGate {

    const val FREE_BASKET_LIMIT = 10
    const val PREMIUM_BASKET_LIMIT = 30
    const val FREE_INFLATION_WINDOW_DAYS = 28L

    fun maxBasketItems(status: EntitlementStatus): Int =
        if (status.isPremium) PREMIUM_BASKET_LIMIT else FREE_BASKET_LIMIT

    fun canAddBasketItem(currentCount: Int, status: EntitlementStatus): Boolean =
        currentCount < maxBasketItems(status)

    fun canViewFullSplit(status: EntitlementStatus): Boolean = status.isPremium

    fun canUseCatalogPushAlerts(status: EntitlementStatus): Boolean = status.isPremium

    fun canLockBrand(status: EntitlementStatus): Boolean = status.isPremium

    /**
     * Applies the ADR-0006 4-week window for Free users in "Benim Enflasyonum".
     * Premium users see their full receipt history.
     */
    fun filterReceiptsForInflation(
        receipts: List<SavedReceipt>,
        status: EntitlementStatus,
        today: LocalDate,
    ): List<SavedReceipt> {
        if (status.isPremium) return receipts
        val cutoffIso = today.minusDays(FREE_INFLATION_WINDOW_DAYS).toString()
        return receipts.filter { it.purchasedDate >= cutoffIso }
    }

    fun hasOlderHiddenReceipts(
        receipts: List<SavedReceipt>,
        status: EntitlementStatus,
        today: LocalDate,
    ): Boolean {
        if (status.isPremium) return false
        val cutoffIso = today.minusDays(FREE_INFLATION_WINDOW_DAYS).toString()
        return receipts.any { it.purchasedDate < cutoffIso }
    }
}
