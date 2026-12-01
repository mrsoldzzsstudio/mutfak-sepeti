package com.mutfaksepeti.feature.basket

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mutfaksepeti.core.designsystem.R
import com.mutfaksepeti.core.designsystem.component.ChainChip
import com.mutfaksepeti.core.designsystem.component.EmptyState
import com.mutfaksepeti.core.designsystem.component.FreshnessBadgeChip
import com.mutfaksepeti.core.designsystem.component.PriceText
import com.mutfaksepeti.core.designsystem.component.SectionHeader
import com.mutfaksepeti.core.designsystem.format.formatQuantity
import com.mutfaksepeti.core.model.CanonicalProduct
import java.util.Locale

@Composable
fun BasketRoute(modifier: Modifier = Modifier, viewModel: BasketViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BasketScreen(state, onAdd = viewModel::add, onRemove = viewModel::remove, modifier = modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasketScreen(
    state: BasketUiState,
    onAdd: (CanonicalProduct) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAdd by rememberSaveable { mutableStateOf(false) }

    Box(modifier.fillMaxSize()) {
        when {
            state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            state.itemCount == 0 -> EmptyState(stringResource(R.string.basket_empty_title), stringResource(R.string.basket_empty_body))
            else -> LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp)) {
                item {
                    Text(stringResource(R.string.basket_title), style = MaterialTheme.typography.headlineSmall)
                    val cheapest = if (state.cheapestChain != null && state.cheapestTotal != null) {
                        "${state.cheapestChain.displayName} (${state.cheapestTotal.format(false)})"
                    } else "—"
                    Text(
                        stringResource(R.string.basket_summary, state.itemCount, cheapest),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.basket_limit_counter, state.itemCount, state.maxItems),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                state.sections.forEach { (category, rows) ->
                    item(key = "h_${category.id}") { SectionHeader(category.nameTr) }
                    items(rows, key = { it.product.id }) { row -> BasketRow(row, onRemove) }
                }
            }
        }
        if (!state.loading && state.itemCount < state.maxItems) {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.basket_add)) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }

    if (showAdd) {
        ModalBottomSheet(onDismissRequest = { showAdd = false }) {
            AddProductSheet(state.addable, onPick = { onAdd(it); showAdd = false })
        }
    }
}

@Composable
private fun BasketRow(row: BasketRowUi, onRemove: (String) -> Unit) {
    ListItem(
        headlineContent = { Text(row.product.nameTr) },
        supportingContent = {
            val offer = row.cheapest
            val price = offer?.price
            if (offer == null || price == null) {
                Text(stringResource(R.string.basket_waiting_price), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(formatQuantity(row.product.baseUnit, row.qty))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ChainChip(offer.chain)
                        FreshnessBadgeChip(price.badge, price.ageDays)
                    }
                }
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                row.cheapest?.let { PriceText(it.cost, regular = it.price?.regularPrice?.let { r -> r * it.packs }) }
                IconButton(onClick = { onRemove(row.product.id) }) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.basket_remove))
                }
            }
        },
    )
    HorizontalDivider()
}

@Composable
private fun AddProductSheet(products: List<CanonicalProduct>, onPick: (CanonicalProduct) -> Unit) {
    var query by remember { mutableStateOf("") }
    val tr = remember { Locale.forLanguageTag("tr-TR") }
    val filtered = remember(query, products) {
        val q = query.trim().lowercase(tr)
        if (q.isEmpty()) products else products.filter { q in it.nameTr.lowercase(tr) }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            placeholder = { Text(stringResource(R.string.basket_search_hint)) },
            singleLine = true,
        )
        LazyColumn(Modifier.fillMaxWidth().height(420.dp)) {
            items(filtered, key = { it.id }) { product ->
                ListItem(
                    headlineContent = { Text(product.nameTr) },
                    supportingContent = { Text(formatQuantity(product.baseUnit, product.defaultQty)) },
                    trailingContent = { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_add)) },
                    modifier = Modifier.clickable { onPick(product) },
                )
            }
        }
    }
}
