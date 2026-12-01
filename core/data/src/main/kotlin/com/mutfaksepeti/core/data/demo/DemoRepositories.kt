package com.mutfaksepeti.core.data.demo

import com.mutfaksepeti.core.data.seed.DemoPrices
import com.mutfaksepeti.core.data.seed.SeedCatalog
import com.mutfaksepeti.core.domain.repository.AktuelRepository
import com.mutfaksepeti.core.domain.repository.BasketRepository
import com.mutfaksepeti.core.domain.repository.CatalogRepository
import com.mutfaksepeti.core.domain.repository.PriceRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.model.AktuelDeal
import com.mutfaksepeti.core.model.BasketItem
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Category
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.FreshnessBadge
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ResolvedPrice
import com.mutfaksepeti.core.model.SyncState
import com.mutfaksepeti.core.model.UserLocation
import com.mutfaksepeti.core.model.UserProfile
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/*
 * Bundled seed & demo repositories (tools/gen_seed.py).
 * Used automatically whenever SUPABASE_URL / SUPABASE_ANON_KEY are blank or absent, so debug APKs
 * compile, run, and pass tests out-of-the-box without requiring live backend credentials.
 */

@Singleton
class SeedCatalogRepository @Inject constructor() : CatalogRepository {
    private val byId = SeedCatalog.products.associateBy { it.id }
    override fun categories(): List<Category> = SeedCatalog.categories
    override fun products(): List<CanonicalProduct> = SeedCatalog.products
    override fun product(id: String): CanonicalProduct? = byId[id]
}

@Singleton
class InMemoryBasketRepository @Inject constructor(catalog: CatalogRepository) : BasketRepository {

    private val state = MutableStateFlow(
        // Onboarding defaults + two long-tail items to demonstrate the Tier 2 "Fiyat bekleniyor" state.
        (catalog.products().filter { it.isOnboardingDefault } + listOfNotNull(catalog.product("honey"), catalog.product("shampoo")))
            .map { BasketItem(it.id, it.defaultQty) },
    )

    override fun observeBasket(): Flow<List<BasketItem>> = state

    override suspend fun add(canonicalId: String, qty: Long) = state.update { items ->
        if (items.any { it.canonicalId == canonicalId }) items else items + BasketItem(canonicalId, qty)
    }

    override suspend fun updateQty(canonicalId: String, qty: Long) = state.update { items ->
        items.map { if (it.canonicalId == canonicalId) it.copy(qty = qty) else it }
    }

    override suspend fun remove(canonicalId: String) = state.update { items -> items.filterNot { it.canonicalId == canonicalId } }

    override suspend fun replaceAll(items: List<BasketItem>) {
        state.value = items
    }
}

@Singleton
class DemoPriceRepository @Inject constructor() : PriceRepository {

    private val all: List<ResolvedPrice> = DemoPrices.rows.mapNotNull { row ->
        val chain = Chain.fromId(row.chainId) ?: return@mapNotNull null
        val badge = FreshnessBadge.valueOf(row.badge)
        ResolvedPrice(
            canonicalId = row.canonicalId,
            chain = chain,
            label = row.label,
            packQty = row.packQty,
            price = Kurus(row.priceKurus),
            regularPrice = row.regularPriceKurus?.let(::Kurus),
            badge = badge,
            confidence = if (badge == FreshnessBadge.BASELINE) 0.6 else 0.9,
            ageDays = row.ageDays,
        )
    }

    override fun observeResolvedPrices(districtId: String, canonicalIds: Set<String>): Flow<List<ResolvedPrice>> =
        flowOf(all.filter { it.canonicalId in canonicalIds })

    override suspend fun refresh(districtId: String, force: Boolean): Result<Int> = Result.success(all.size)

    override fun observeSyncState(): Flow<SyncState> = flowOf(SyncState.IDLE)
}

@Singleton
class DemoAktuelRepository @Inject constructor(private val prices: DemoPriceRepository) : AktuelRepository {
    override fun observeDeals(districtId: String): Flow<List<AktuelDeal>> {
        val validUntil = LocalDate.now(ZoneId.of("Europe/Istanbul"))
            .with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
            .toString()
        return prices.observeResolvedPrices(districtId, DemoPrices.rows.map { it.canonicalId }.toSet()).map { list ->
            list.filter { it.badge == FreshnessBadge.AKTUEL }.map {
                AktuelDeal(it.chain, it.canonicalId, it.label, it.price, it.regularPrice, validUntil)
            }
        }
    }

    override suspend fun refresh(districtId: String, force: Boolean): Result<Int> = prices.refresh(districtId, force)
}

@Singleton
class DemoUserSettingsRepository @Inject constructor() : UserSettingsRepository {
    private val profile = MutableStateFlow(UserProfile(onboardingCompleted = true))

    override fun observeProfile(): Flow<UserProfile> = profile
    override fun observeDistrictId(): Flow<String> = profile.map { it.location.districtId }
    override fun observeDistrictLabel(): Flow<String> = profile.map { it.location.label }
    override fun observeOnboardingCompleted(): Flow<Boolean> = profile.map { it.onboardingCompleted }

    override suspend fun completeOnboarding(
        location: UserLocation,
        householdSize: Int,
        hasBaby: Boolean,
        hasPet: Boolean,
    ) {
        profile.value = UserProfile(
            onboardingCompleted = true,
            location = location,
            householdSize = householdSize,
            hasBaby = hasBaby,
            hasPet = hasPet,
        )
    }

    override suspend fun updateLocation(location: UserLocation) {
        profile.update { it.copy(location = location) }
    }

    override suspend fun setSharePricesByDefault(enabled: Boolean) {
        profile.update { it.copy(sharePricesByDefault = enabled) }
    }

    override val isDemoData: Boolean = true
}
