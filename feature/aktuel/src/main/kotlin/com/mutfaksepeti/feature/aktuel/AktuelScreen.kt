package com.mutfaksepeti.feature.aktuel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mutfaksepeti.core.designsystem.R
import com.mutfaksepeti.core.designsystem.component.ChainChip
import com.mutfaksepeti.core.designsystem.component.EmptyState
import com.mutfaksepeti.core.designsystem.component.FreshnessBadgeChip
import com.mutfaksepeti.core.designsystem.component.PriceText
import com.mutfaksepeti.core.designsystem.format.formatDayMonth
import com.mutfaksepeti.core.designsystem.theme.MsColors
import com.mutfaksepeti.core.domain.repository.AktuelRepository
import com.mutfaksepeti.core.domain.repository.BasketRepository
import com.mutfaksepeti.core.domain.repository.CatalogRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.model.AktuelDeal
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.FreshnessBadge
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AktuelDealUi(
    val deal: AktuelDeal,
    val inBasket: Boolean,
    val discountPercent: Int?,
)

data class AktuelUiState(
    val loading: Boolean = true,
    val basketOnly: Boolean = true,
    val selectedChain: Chain? = null,
    val basketDealCount: Int = 0,
    val deals: List<AktuelDealUi> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AktuelViewModel @Inject constructor(
    private val aktuel: AktuelRepository,
    private val basket: BasketRepository,
    private val catalog: CatalogRepository,
    settings: UserSettingsRepository,
) : ViewModel() {

    private val basketOnly = MutableStateFlow(true)
    private val selectedChain = MutableStateFlow<Chain?>(null)

    val uiState: StateFlow<AktuelUiState> = settings.observeDistrictId()
        .flatMapLatest { district ->
            combine(
                aktuel.observeDeals(district),
                basket.observeBasket(),
                basketOnly,
                selectedChain,
            ) { deals, items, onlyBasket, chainFilter ->
                val basketIds = items.map { it.canonicalId }.toSet()
                val basketDealCount = deals.count { it.canonicalId in basketIds }
                val filtered = deals
                    .asSequence()
                    .filter { !onlyBasket || it.canonicalId in basketIds }
                    .filter { chainFilter == null || it.chain == chainFilter }
                    .map { deal ->
                        val pct = deal.regularPrice?.takeIf { it.value > deal.promoPrice.value }?.let { reg ->
                            (((reg.value - deal.promoPrice.value) * 100) / reg.value).toInt().coerceAtLeast(1)
                        }
                        AktuelDealUi(deal = deal, inBasket = deal.canonicalId in basketIds, discountPercent = pct)
                    }
                    .sortedByDescending { ui ->
                        ui.deal.regularPrice?.let { it.value - ui.deal.promoPrice.value } ?: 0L
                    }
                    .toList()
                AktuelUiState(
                    loading = false,
                    basketOnly = onlyBasket,
                    selectedChain = chainFilter,
                    basketDealCount = basketDealCount,
                    deals = filtered,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AktuelUiState())

    fun setBasketOnly(only: Boolean) {
        basketOnly.value = only
    }

    fun selectChain(chain: Chain?) {
        selectedChain.value = if (selectedChain.value == chain) null else chain
    }

    fun addToBasket(canonicalId: String) = viewModelScope.launch {
        val product = catalog.product(canonicalId) ?: return@launch
        basket.add(product.id, product.defaultQty)
    }
}

@Composable
fun AktuelRoute(
    onOpenPaywall: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: AktuelViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AktuelScreen(
        state = state,
        onSetBasketOnly = viewModel::setBasketOnly,
        onSelectChain = viewModel::selectChain,
        onAddToBasket = viewModel::addToBasket,
        onOpenPaywall = onOpenPaywall,
        modifier = modifier,
    )
}

@Composable
fun AktuelScreen(
    state: AktuelUiState,
    onSetBasketOnly: (Boolean) -> Unit,
    onSelectChain: (Chain?) -> Unit,
    onAddToBasket: (String) -> Unit,
    onOpenPaywall: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (state.loading) {
        Box(modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
        return
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(stringResource(R.string.aktuel_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.aktuel_count, state.basketDealCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.basketOnly,
                    onClick = { onSetBasketOnly(true) },
                    label = { Text(stringResource(R.string.aktuel_filter_basket)) },
                )
                FilterChip(
                    selected = !state.basketOnly,
                    onClick = { onSetBasketOnly(false) },
                    label = { Text(stringResource(R.string.aktuel_filter_all)) },
                )
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.selectedChain == null,
                        onClick = { onSelectChain(null) },
                        label = { Text(stringResource(R.string.aktuel_all_chains)) },
                    )
                }
                items(Chain.entries, key = { it.id }) { chain ->
                    FilterChip(
                        selected = state.selectedChain == chain,
                        onClick = { onSelectChain(chain) },
                        label = { Text(chain.displayName) },
                    )
                }
            }
        }
        if (state.deals.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.aktuel_title),
                    body = if (state.basketOnly) stringResource(R.string.aktuel_empty)
                    else stringResource(R.string.aktuel_empty_all),
                )
            }
        }
        items(state.deals, key = { "${it.deal.chain.id}_${it.deal.canonicalId}" }) { item ->
            DealCard(item, onAddToBasket = onAddToBasket)
        }
        item {
            androidx.compose.material3.TextButton(
                onClick = onOpenPaywall,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Text(stringResource(R.string.aktuel_alerts_premium), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun DealCard(item: AktuelDealUi, onAddToBasket: (String) -> Unit) {
    val deal = item.deal
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ChainChip(deal.chain)
                FreshnessBadgeChip(FreshnessBadge.AKTUEL, 0)
                item.discountPercent?.let { pct ->
                    Text(
                        text = stringResource(R.string.aktuel_discount_badge, pct),
                        modifier = Modifier
                            .background(MsColors.Savings.copy(alpha = 0.14f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        color = MsColors.Savings,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(deal.label, style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                PriceText(deal.promoPrice, regular = deal.regularPrice, emphasize = true, modifier = Modifier.weight(1f))
                Text(
                    stringResource(R.string.aktuel_valid_until, formatDayMonth(deal.validUntil)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!item.inBasket) {
                OutlinedButton(
                    onClick = { onAddToBasket(deal.canonicalId) },
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text(stringResource(R.string.aktuel_add_to_basket))
                }
            }
        }
    }
}
