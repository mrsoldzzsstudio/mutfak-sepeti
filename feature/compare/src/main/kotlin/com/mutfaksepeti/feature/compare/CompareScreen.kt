package com.mutfaksepeti.feature.compare

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mutfaksepeti.core.designsystem.R
import com.mutfaksepeti.core.designsystem.component.ChainChip
import com.mutfaksepeti.core.designsystem.component.EmptyState
import com.mutfaksepeti.core.designsystem.component.SavingsText
import com.mutfaksepeti.core.designsystem.component.SectionHeader
import com.mutfaksepeti.core.designsystem.format.formatQuantity
import com.mutfaksepeti.core.designsystem.theme.MsColors
import com.mutfaksepeti.core.domain.basket.LineCost
import com.mutfaksepeti.core.domain.basket.SingleStoreResult
import com.mutfaksepeti.core.domain.basket.SplitResult
import com.mutfaksepeti.core.domain.basket.StoreAssignment

@Composable
fun CompareRoute(
    onOpenPaywall: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: CompareViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    CompareScreen(
        state = state,
        onShare = { text -> shareToWhatsApp(context, text) },
        onOpenPaywall = onOpenPaywall,
        modifier = modifier,
    )
}

@Composable
fun CompareScreen(
    state: CompareUiState,
    onShare: (String) -> Unit,
    onOpenPaywall: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (state.loading) {
        Box(modifier.fillMaxSize()) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
        return
    }
    if (state.isEmptyBasket || state.comparison == null) {
        EmptyState(
            title = stringResource(R.string.compare_empty_title),
            body = stringResource(R.string.compare_empty_body),
            modifier = modifier,
        )
        return
    }
    val comparison = state.comparison
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(stringResource(R.string.compare_title), style = MaterialTheme.typography.headlineSmall)
            comparison.cheapest?.let {
                Text(
                    stringResource(R.string.compare_cheapest_summary, it.chain.displayName, it.total.format(false)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!state.isPilotLocation) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            stringResource(R.string.compare_non_pilot_note),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        item { SectionHeader(stringResource(R.string.compare_split_header)) }
        item {
            SplitCard(
                split = comparison.split,
                canViewFullSplit = state.canViewFullSplit,
                onOpenPaywall = onOpenPaywall,
            )
        }

        item { SectionHeader(stringResource(R.string.compare_single_header)) }
        items(comparison.singleStore, key = { it.chain.id }) { result ->
            SingleStoreCard(result, isCheapest = result.chain == comparison.cheapest?.chain)
        }

        if (comparison.unpriced.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.compare_unpriced_note, comparison.unpriced.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        state.shareText?.let { text ->
            item {
                Button(onClick = { onShare(text) }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.compare_share_cta))
                }
            }
        }

        item {
            Text(
                stringResource(R.string.compare_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Composable
private fun SplitCard(
    split: SplitResult?,
    canViewFullSplit: Boolean,
    onOpenPaywall: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                split == null -> {
                    Text(stringResource(R.string.compare_split_not_worth), style = MaterialTheme.typography.bodyLarge)
                }
                !canViewFullSplit -> {
                    Text(
                        stringResource(R.string.compare_split_teaser_badge),
                        style = MaterialTheme.typography.labelLarge,
                        color = MsColors.Savings,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(R.string.compare_split_locked),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Button(onClick = onOpenPaywall, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.compare_split_teaser_cta))
                    }
                }
                else -> {
                    SavingsText(
                        stringResource(
                            R.string.compare_split_body,
                            split.first.chain.displayName,
                            split.second.chain.displayName,
                            split.savings.format(false),
                        ),
                    )
                    StoreSummaryLine(split.first)
                    StoreSummaryLine(split.second)

                    TextButton(
                        onClick = { expanded = !expanded },
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                    ) {
                        Text(
                            if (expanded) stringResource(R.string.compare_split_hide_items)
                            else stringResource(R.string.compare_split_show_items),
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null,
                        )
                    }

                    AnimatedVisibility(visible = expanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HorizontalDivider()
                            StoreBreakdown(split.first)
                            HorizontalDivider()
                            StoreBreakdown(split.second)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreSummaryLine(store: StoreAssignment) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChainChip(store.chain, highlighted = true)
        Text(stringResource(R.string.compare_split_store_items, store.lines.size, store.total.format(false)))
    }
}

@Composable
private fun StoreBreakdown(store: StoreAssignment) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "${store.chain.displayName} (${store.total.format(false)})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        store.lines.forEach { line ->
            SplitItemRow(line)
        }
    }
}

@Composable
private fun SplitItemRow(line: LineCost) {
    val packText = if (line.isImputed || line.price == null) {
        stringResource(R.string.compare_estimated)
    } else {
        val pack = formatQuantity(line.product.baseUnit, line.price!!.packQty)
        if (line.packs > 1) "${line.packs} × $pack" else pack
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "• ${line.product.nameTr} ($packText)",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        Text(
            line.cost.format(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SingleStoreCard(result: SingleStoreResult, isCheapest: Boolean) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ChainChip(result.chain, highlighted = isCheapest)
                    if (isCheapest) {
                        Text(
                            stringResource(R.string.compare_cheapest_badge),
                            color = MsColors.Savings,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Text(
                    if (result.isEligible) stringResource(R.string.compare_coverage, result.pricedCount, result.consideredCount)
                    else stringResource(R.string.compare_insufficient),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                result.total.format(false),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = if (isCheapest) FontWeight.Bold else FontWeight.Normal,
                color = if (result.isEligible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Opens WhatsApp directly; falls back to the system share sheet if WhatsApp isn't installed. */
private fun shareToWhatsApp(context: Context, text: String) {
    val base = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent(base).setPackage("com.whatsapp"))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent.createChooser(base, context.getString(R.string.compare_share_chooser)))
    }
}
