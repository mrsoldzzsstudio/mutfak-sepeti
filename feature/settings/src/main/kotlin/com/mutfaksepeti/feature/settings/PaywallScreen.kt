package com.mutfaksepeti.feature.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mutfaksepeti.core.designsystem.R
import com.mutfaksepeti.core.designsystem.theme.MsColors
import com.mutfaksepeti.core.model.LegalLinks
import com.mutfaksepeti.core.model.PlanPeriod
import com.mutfaksepeti.core.model.SubscriptionPlan

/**
 * Google Play-compliant Turkish Paywall (ADR-0006, decision D9).
 *
 * Shows immediate close action, transparent price/period/trial terms, auto-renewal & Google Play
 * cancellation notice, restore button, and Privacy Policy / Terms links.
 */
@Composable
fun PaywallRoute(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PaywallViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    PaywallScreen(
        state = state,
        onSelectPeriod = viewModel::selectPeriod,
        onPurchase = {
            val host: Any = context.findActivity() ?: context
            viewModel.purchase(host)
        },
        onRestore = viewModel::restorePurchases,
        onOpenUrl = { url -> openExternalUrl(context, url) },
        onClose = onClose,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(
    state: PaywallUiState,
    onSelectPeriod: (PlanPeriod) -> Unit,
    onPurchase: () -> Unit,
    onRestore: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.paywall_title)) },
                actions = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.paywall_close))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (state.entitlement.isPremium) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            stringResource(R.string.paywall_active_notice),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            BenefitRow(stringResource(R.string.paywall_benefit_split))
            BenefitRow(stringResource(R.string.paywall_benefit_alerts))
            BenefitRow(stringResource(R.string.paywall_benefit_30))
            BenefitRow(stringResource(R.string.paywall_benefit_inflation))

            Spacer(Modifier.height(4.dp))

            PlanCard(
                plan = state.offerings.yearly,
                selected = state.selectedPeriod == PlanPeriod.YEARLY,
                badgeText = stringResource(R.string.paywall_badge_best_value),
                onClick = { onSelectPeriod(PlanPeriod.YEARLY) },
            )
            PlanCard(
                plan = state.offerings.monthly,
                selected = state.selectedPeriod == PlanPeriod.MONTHLY,
                badgeText = null,
                onClick = { onSelectPeriod(PlanPeriod.MONTHLY) },
            )

            if (state.selectedPlan.hasFreeTrial) {
                Text(
                    stringResource(R.string.paywall_trial, state.selectedPlan.priceFormatted),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            state.message?.let { msg ->
                val text = when (msg) {
                    PaywallMessage.RESTORED -> stringResource(R.string.paywall_restore_success)
                    PaywallMessage.NOTHING_TO_RESTORE -> stringResource(R.string.paywall_restore_empty)
                    PaywallMessage.PURCHASE_FAILED -> stringResource(R.string.paywall_purchase_error)
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (msg == PaywallMessage.RESTORED) MsColors.Savings else MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = onPurchase,
                enabled = !state.processing && !state.entitlement.isPremium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.processing) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        if (state.selectedPlan.hasFreeTrial) stringResource(R.string.paywall_cta_trial)
                        else stringResource(R.string.paywall_cta),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onRestore, enabled = !state.processing) {
                    Text(stringResource(R.string.paywall_restore))
                }
                TextButton(onClick = onClose) {
                    Text(stringResource(R.string.paywall_close))
                }
            }

            Text(
                stringResource(R.string.paywall_renewal_terms),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = { onOpenUrl(LegalLinks.PRIVACY_POLICY_URL) }) {
                    Text(stringResource(R.string.settings_privacy_policy), style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = { onOpenUrl(LegalLinks.TERMS_URL) }) {
                    Text(stringResource(R.string.settings_terms), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun BenefitRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MsColors.Savings, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PlanCard(
    plan: SubscriptionPlan,
    selected: Boolean,
    badgeText: String?,
    onClick: () -> Unit,
) {
    val border = if (selected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    Card(
        border = border,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface,
        ),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val title = when (plan.period) {
                    PlanPeriod.YEARLY -> if (plan.monthlyEquivalentFormatted != null) {
                        stringResource(R.string.paywall_yearly, plan.priceFormatted, plan.monthlyEquivalentFormatted!!)
                    } else plan.priceFormatted
                    PlanPeriod.MONTHLY -> stringResource(R.string.paywall_monthly, plan.priceFormatted)
                }
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (badgeText != null) {
                    Text(
                        text = badgeText,
                        modifier = Modifier
                            .background(MsColors.Savings.copy(alpha = 0.14f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        color = MsColors.Savings,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (plan.hasFreeTrial) {
                Text(
                    stringResource(R.string.paywall_trial_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

internal fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
