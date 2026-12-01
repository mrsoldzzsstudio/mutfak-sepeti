package com.mutfaksepeti.feature.aktuel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
import com.mutfaksepeti.core.domain.repository.AktuelRepository
import com.mutfaksepeti.core.domain.repository.BasketRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.model.AktuelDeal
import com.mutfaksepeti.core.model.FreshnessBadge
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class AktuelUiState(val loading: Boolean = true, val deals: List<AktuelDeal> = emptyList())

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AktuelViewModel @Inject constructor(
    aktuel: AktuelRepository,
    basket: BasketRepository,
    settings: UserSettingsRepository,
) : ViewModel() {
    val uiState: StateFlow<AktuelUiState> = settings.observeDistrictId()
        .flatMapLatest { district ->
            combine(aktuel.observeDeals(district), basket.observeBasket()) { deals, items ->
                val ids = items.map { it.canonicalId }.toSet()
                AktuelUiState(
                    loading = false,
                    deals = deals.filter { it.canonicalId in ids }
                        .sortedByDescending { d -> d.regularPrice?.let { it.value - d.promoPrice.value } ?: 0 },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AktuelUiState())
}

@Composable
fun AktuelRoute(modifier: Modifier = Modifier, viewModel: AktuelViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AktuelScreen(state, modifier)
}

@Composable
fun AktuelScreen(state: AktuelUiState, modifier: Modifier = Modifier) {
    if (state.loading) {
        Box(modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
        return
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(stringResource(R.string.aktuel_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.aktuel_count, state.deals.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.deals.isEmpty()) {
            item { EmptyState(stringResource(R.string.aktuel_title), stringResource(R.string.aktuel_empty)) }
        }
        items(state.deals, key = { "${it.chain.id}_${it.canonicalId}" }) { DealCard(it) }
        item {
            Text(
                stringResource(R.string.aktuel_alerts_premium),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun DealCard(deal: AktuelDeal) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ChainChip(deal.chain)
                FreshnessBadgeChip(FreshnessBadge.AKTUEL, 0)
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
        }
    }
}
