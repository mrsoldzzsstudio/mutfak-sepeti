package com.mutfaksepeti.core.domain.repository

import com.mutfaksepeti.core.model.AktuelDeal
import com.mutfaksepeti.core.model.BasketItem
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Category
import com.mutfaksepeti.core.model.ResolvedPrice
import kotlinx.coroutines.flow.Flow

/** Canonical staples and categories (seeded from `.agents/specs/staples-catalog.md`). */
interface CatalogRepository {
    fun categories(): List<Category>
    fun products(): List<CanonicalProduct>
    fun product(id: String): CanonicalProduct?
}

/** "Evimin Sabit Sepeti". G2: in-memory; G3: Room + Supabase sync. */
interface BasketRepository {
    fun observeBasket(): Flow<List<BasketItem>>
    suspend fun add(canonicalId: String, qty: Long)
    suspend fun updateQty(canonicalId: String, qty: Long)
    suspend fun remove(canonicalId: String)
}

/**
 * Source-agnostic price access (ADR-0003). The app NEVER talks to a price source directly;
 * implementations read the server-side resolver (`get_resolved_prices`) and cache locally.
 */
interface PriceRepository {
    fun observeResolvedPrices(districtId: String, canonicalIds: Set<String>): Flow<List<ResolvedPrice>>
}

/** Active weekly catalog deals. */
interface AktuelRepository {
    fun observeDeals(districtId: String): Flow<List<AktuelDeal>>
}

/** User profile settings needed by the shell. G3 replaces the fixed demo district with onboarding. */
interface UserSettingsRepository {
    fun observeDistrictId(): Flow<String>
    fun observeDistrictLabel(): Flow<String>
    /** True while the app runs on bundled demo data (debug / pre-backend). */
    val isDemoData: Boolean
}
