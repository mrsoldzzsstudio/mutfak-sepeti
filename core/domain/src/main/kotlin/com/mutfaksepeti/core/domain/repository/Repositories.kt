package com.mutfaksepeti.core.domain.repository

import com.mutfaksepeti.core.model.AktuelDeal
import com.mutfaksepeti.core.model.BasketItem
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Category
import com.mutfaksepeti.core.model.City
import com.mutfaksepeti.core.model.District
import com.mutfaksepeti.core.model.EntitlementStatus
import com.mutfaksepeti.core.model.PaywallOfferings
import com.mutfaksepeti.core.model.ReceiptSaveOutcome
import com.mutfaksepeti.core.model.ResolvedPrice
import com.mutfaksepeti.core.model.SavedReceipt
import com.mutfaksepeti.core.model.SubscriptionPlan
import com.mutfaksepeti.core.model.SyncState
import com.mutfaksepeti.core.model.UserLocation
import com.mutfaksepeti.core.model.UserProfile
import kotlinx.coroutines.flow.Flow

/** Canonical staples and categories (seeded from `.agents/specs/staples-catalog.md`). */
interface CatalogRepository {
    fun categories(): List<Category>
    fun products(): List<CanonicalProduct>
    fun product(id: String): CanonicalProduct?
}

/** Pilot cities (İstanbul, Ankara, Antalya) and their 83 districts (decision D3). */
interface LocationRepository {
    fun cities(): List<City>
    fun districtsForCity(cityId: String): List<District>
    fun district(districtId: String): District?
    fun toUserLocation(districtId: String): UserLocation?
}

/** "Evimin Sabit Sepeti". Persisted offline-first in Room. */
interface BasketRepository {
    fun observeBasket(): Flow<List<BasketItem>>
    suspend fun add(canonicalId: String, qty: Long)
    suspend fun updateQty(canonicalId: String, qty: Long)
    suspend fun remove(canonicalId: String)
    /** Atomically replaces the basket (used when completing onboarding). */
    suspend fun replaceAll(items: List<BasketItem>)
}

/**
 * Source-agnostic price access (ADR-0003). The app NEVER talks to a price source directly;
 * implementations read the server-side resolver (`get_resolved_prices`) and cache locally in Room.
 */
interface PriceRepository {
    fun observeResolvedPrices(districtId: String, canonicalIds: Set<String>): Flow<List<ResolvedPrice>>
    suspend fun refresh(districtId: String, force: Boolean = true): Result<Int>
    fun observeSyncState(): Flow<SyncState>
}

/** Active weekly catalog deals ("Aktüel"). */
interface AktuelRepository {
    fun observeDeals(districtId: String): Flow<List<AktuelDeal>>
    suspend fun refresh(districtId: String, force: Boolean = true): Result<Int>
}

/** User onboarding state and location/privacy preferences (DataStore). */
interface UserSettingsRepository {
    fun observeProfile(): Flow<UserProfile>
    fun observeDistrictId(): Flow<String>
    fun observeDistrictLabel(): Flow<String>
    fun observeOnboardingCompleted(): Flow<Boolean>
    suspend fun completeOnboarding(
        location: UserLocation,
        householdSize: Int,
        hasBaby: Boolean,
        hasPet: Boolean,
    )
    suspend fun updateLocation(location: UserLocation)
    suspend fun setSharePricesByDefault(enabled: Boolean)
    /** True while Supabase keys are absent and the app runs on bundled demo data. */
    val isDemoData: Boolean
}

/** Local receipt history (Room) and optional anonymized community price contribution (ADR-0005). */
interface ReceiptRepository {
    fun observeReceipts(): Flow<List<SavedReceipt>>
    suspend fun saveReceipt(receipt: SavedReceipt, contributeToCommunity: Boolean): Result<ReceiptSaveOutcome>
    suspend fun deleteReceipt(receiptId: String)
}

/**
 * Subscription & entitlement manager backed by RevenueCat (ADR-0006), with graceful local mock fallback
 * when `REVENUECAT_ANDROID_API_KEY` is blank.
 */
interface SubscriptionRepository {
    fun observeEntitlement(): Flow<EntitlementStatus>
    suspend fun fetchOfferings(): PaywallOfferings
    /** [activityHost] must be an Android `Activity` when running live Google Play Billing. */
    suspend fun purchase(activityHost: Any, plan: SubscriptionPlan): Result<EntitlementStatus>
    suspend fun restorePurchases(): Result<EntitlementStatus>
    suspend fun refreshEntitlement()
    /** Debug-only override so Free/Premium gates can be verified locally without live keys. */
    suspend fun setDebugPremiumOverride(enabled: Boolean?)
    val isRevenueCatConfigured: Boolean
}

/** Mandatory KVKK & Google Play in-app data deletion ("Tüm verilerimi sil"). */
interface UserDataDeletionRepository {
    suspend fun deleteAllUserData(): Result<Unit>
}
