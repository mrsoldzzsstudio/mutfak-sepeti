package com.mutfaksepeti.feature.basket

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutfaksepeti.core.domain.basket.BasketEngine
import com.mutfaksepeti.core.domain.basket.BasketLine
import com.mutfaksepeti.core.domain.basket.LineCost
import com.mutfaksepeti.core.domain.basket.QuantityStepper
import com.mutfaksepeti.core.domain.repository.BasketRepository
import com.mutfaksepeti.core.domain.repository.CatalogRepository
import com.mutfaksepeti.core.domain.repository.PriceRepository
import com.mutfaksepeti.core.domain.repository.SubscriptionRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.domain.subscription.EntitlementGate
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Category
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.Kurus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BasketRowUi(
    val product: CanonicalProduct,
    val qty: Long,
    /** Cheapest real (non-imputed) offer across chains; null = Tier 2 item waiting for receipts. */
    val cheapest: LineCost?,
)

data class BasketUiState(
    val loading: Boolean = true,
    val sections: List<Pair<Category, List<BasketRowUi>>> = emptyList(),
    val categories: List<Category> = emptyList(),
    val itemCount: Int = 0,
    val maxItems: Int = EntitlementGate.FREE_BASKET_LIMIT,
    val isPremium: Boolean = false,
    val cheapestChain: Chain? = null,
    val cheapestTotal: Kurus? = null,
    val addable: List<CanonicalProduct> = emptyList(),
) {
    val reachedFreeLimit: Boolean
        get() = !isPremium && itemCount >= maxItems
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BasketViewModel @Inject constructor(
    private val basketRepository: BasketRepository,
    private val catalog: CatalogRepository,
    private val prices: PriceRepository,
    private val engine: BasketEngine,
    settings: UserSettingsRepository,
    subscriptionRepository: SubscriptionRepository,
) : ViewModel() {

    val uiState: StateFlow<BasketUiState> = combine(
        basketRepository.observeBasket(),
        settings.observeDistrictId(),
        subscriptionRepository.observeEntitlement(),
    ) { b, d, ent -> Triple(b, d, ent) }
        .flatMapLatest { (basket, district, entitlement) ->
            prices.observeResolvedPrices(district, basket.map { it.canonicalId }.toSet()).map { resolved ->
                val lines = basket.mapNotNull { item -> catalog.product(item.canonicalId)?.let { BasketLine(it, item.qty) } }
                val comparison = engine.compare(lines, resolved)
                val cheapestByProduct: Map<String, LineCost> = comparison.singleStore
                    .flatMap { it.lines }
                    .filterNot { it.isImputed }
                    .groupBy { it.product.id }
                    .mapValues { (_, offers) -> offers.minBy { it.cost.value } }
                val rows = lines.map { BasketRowUi(it.product, it.qty, cheapestByProduct[it.product.id]) }
                val allCategories = catalog.categories().sortedBy { it.sortOrder }
                val categories = allCategories.associateBy { it.id }
                val inBasket = lines.map { it.product.id }.toSet()
                BasketUiState(
                    loading = false,
                    sections = rows.groupBy { it.product.categoryId }
                        .mapNotNull { (catId, r) -> categories[catId]?.let { it to r } }
                        .sortedBy { it.first.sortOrder },
                    categories = allCategories,
                    itemCount = rows.size,
                    maxItems = EntitlementGate.maxBasketItems(entitlement),
                    isPremium = entitlement.isPremium,
                    cheapestChain = comparison.cheapest?.chain,
                    cheapestTotal = comparison.cheapest?.total,
                    addable = catalog.products().filterNot { it.id in inBasket },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BasketUiState())

    fun add(product: CanonicalProduct) = viewModelScope.launch {
        basketRepository.add(product.id, product.defaultQty)
    }

    fun incrementQty(product: CanonicalProduct, currentQty: Long) = viewModelScope.launch {
        basketRepository.updateQty(product.id, QuantityStepper.increment(product, currentQty))
    }

    fun decrementQty(product: CanonicalProduct, currentQty: Long) = viewModelScope.launch {
        basketRepository.updateQty(product.id, QuantityStepper.decrement(product, currentQty))
    }

    fun updateQty(productId: String, qty: Long) = viewModelScope.launch {
        basketRepository.updateQty(productId, qty)
    }

    fun remove(productId: String) = viewModelScope.launch {
        basketRepository.remove(productId)
    }
}
