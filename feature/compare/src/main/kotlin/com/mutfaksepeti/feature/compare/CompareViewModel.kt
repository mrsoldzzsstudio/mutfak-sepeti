package com.mutfaksepeti.feature.compare

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutfaksepeti.core.domain.basket.BasketComparison
import com.mutfaksepeti.core.domain.basket.BasketEngine
import com.mutfaksepeti.core.domain.basket.BasketLine
import com.mutfaksepeti.core.domain.repository.BasketRepository
import com.mutfaksepeti.core.domain.repository.CatalogRepository
import com.mutfaksepeti.core.domain.repository.PriceRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.domain.share.WhatsAppListFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class CompareUiState(
    val loading: Boolean = true,
    val isEmptyBasket: Boolean = false,
    val isPilotLocation: Boolean = true,
    val comparison: BasketComparison? = null,
    val shareText: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CompareViewModel @Inject constructor(
    basketRepository: BasketRepository,
    catalog: CatalogRepository,
    prices: PriceRepository,
    engine: BasketEngine,
    settings: UserSettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<CompareUiState> = combine(
        basketRepository.observeBasket(),
        settings.observeProfile(),
    ) { basket, profile -> basket to profile }
        .flatMapLatest { (basket, profile) ->
            prices.observeResolvedPrices(profile.location.districtId, basket.map { it.canonicalId }.toSet()).map { resolved ->
                val lines = basket.mapNotNull { item -> catalog.product(item.canonicalId)?.let { BasketLine(it, item.qty) } }
                if (lines.isEmpty()) {
                    CompareUiState(
                        loading = false,
                        isEmptyBasket = true,
                        isPilotLocation = profile.location.isPilot,
                        comparison = null,
                        shareText = null,
                    )
                } else {
                    val comparison = engine.compare(lines, resolved)
                    CompareUiState(
                        loading = false,
                        isEmptyBasket = false,
                        isPilotLocation = profile.location.isPilot,
                        comparison = comparison,
                        shareText = WhatsAppListFormatter.format(comparison),
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CompareUiState())
}
