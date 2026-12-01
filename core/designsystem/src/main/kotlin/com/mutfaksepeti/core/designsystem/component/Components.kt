package com.mutfaksepeti.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.mutfaksepeti.core.designsystem.R
import com.mutfaksepeti.core.designsystem.theme.MsColors
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.FreshnessBadge
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.SyncState

/** Price in tr-TR format, optional struck-through regular price for Aktüel deals. */
@Composable
fun PriceText(price: Kurus, modifier: Modifier = Modifier, regular: Kurus? = null, emphasize: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (regular != null && regular > price) {
            Text(
                regular.format(),
                style = MaterialTheme.typography.bodySmall,
                textDecoration = TextDecoration.LineThrough,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            price.format(),
            style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

/** "Bugün doğrulandı" / "Aktüel" / "Topluluk" / "X gün önce" / "Tahmini". */
@Composable
fun FreshnessBadgeChip(badge: FreshnessBadge, ageDays: Int, modifier: Modifier = Modifier) {
    val (label, color) = when (badge) {
        FreshnessBadge.VERIFIED_TODAY -> stringResource(R.string.badge_verified_today) to MsColors.Verified
        FreshnessBadge.AKTUEL -> stringResource(R.string.badge_aktuel) to MsColors.Aktuel
        FreshnessBadge.COMMUNITY -> stringResource(R.string.badge_community) to MsColors.Community
        FreshnessBadge.BASELINE -> stringResource(R.string.badge_baseline_days, ageDays) to MsColors.Estimated
        FreshnessBadge.ESTIMATED -> stringResource(R.string.badge_estimated) to MsColors.Estimated
    }
    Text(
        text = label,
        modifier = modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        color = color,
        style = MaterialTheme.typography.labelSmall,
    )
}

/** Neutral text chip for a chain. Never use chain logos (ADR-0004). */
@Composable
fun ChainChip(chain: Chain, modifier: Modifier = Modifier, highlighted: Boolean = false) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            chain.displayName,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(top = 16.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
    )
}

/** Shown while the app runs on bundled fictional prices. */
@Composable
fun DemoDataBanner(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        Text(
            stringResource(R.string.demo_banner),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SavingsText(text: String, modifier: Modifier = Modifier, color: Color = MsColors.Savings) {
    Text(text, modifier = modifier, color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

/** Subtle status strip shown when live sync is running, offline, or failed. */
@Composable
fun SyncStatusBanner(
    syncState: SyncState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (syncState == SyncState.IDLE) return
    val bg = when (syncState) {
        SyncState.SYNCING -> MaterialTheme.colorScheme.surfaceVariant
        SyncState.OFFLINE -> MaterialTheme.colorScheme.tertiaryContainer
        SyncState.ERROR -> MaterialTheme.colorScheme.errorContainer
        SyncState.IDLE -> return
    }
    val fg = when (syncState) {
        SyncState.SYNCING -> MaterialTheme.colorScheme.onSurfaceVariant
        SyncState.OFFLINE -> MaterialTheme.colorScheme.onTertiaryContainer
        SyncState.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        SyncState.IDLE -> return
    }
    val message = when (syncState) {
        SyncState.SYNCING -> stringResource(R.string.sync_refreshing)
        SyncState.OFFLINE -> stringResource(R.string.error_offline)
        SyncState.ERROR -> stringResource(R.string.error_generic)
        SyncState.IDLE -> return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = fg,
            modifier = Modifier.weight(1f),
        )
        if (syncState == SyncState.OFFLINE || syncState == SyncState.ERROR) {
            androidx.compose.material3.TextButton(onClick = onRetry) {
                Text(stringResource(R.string.action_retry), color = fg)
            }
        }
    }
}
