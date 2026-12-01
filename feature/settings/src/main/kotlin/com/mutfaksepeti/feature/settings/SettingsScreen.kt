package com.mutfaksepeti.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.mutfaksepeti.core.designsystem.component.SectionHeader
import com.mutfaksepeti.core.model.LegalLinks

/**
 * "Ayarlar" screen: district switcher, subscription status & Play management link,
 * KVKK privacy opt-in & readable Aydınlatma Metni, Debug-only Free/Premium switch,
 * and mandatory "Tüm verilerimi sil" flow.
 */
@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onChangeDistrict: () -> Unit,
    onOpenPaywall: () -> Unit,
    onDataDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.deleted) {
        if (state.deleted) onDataDeleted()
    }

    SettingsScreen(
        state = state,
        onBack = onBack,
        onChangeDistrict = onChangeDistrict,
        onOpenPaywall = onOpenPaywall,
        onToggleSharePrices = viewModel::setSharePricesByDefault,
        onToggleDebugPremium = viewModel::setDebugPremiumOverride,
        onDeleteAllData = viewModel::deleteAllData,
        onOpenUrl = { url -> openExternalUrl(context, url) },
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onChangeDistrict: () -> Unit,
    onOpenPaywall: () -> Unit,
    onToggleSharePrices: (Boolean) -> Unit,
    onToggleDebugPremium: (Boolean) -> Unit,
    onDeleteAllData: () -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showKvkkDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.onb_back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 1. Location
            item { SectionHeader(stringResource(R.string.settings_section_location)) }
            item {
                Card(Modifier.fillMaxWidth().clickable(onClick = onChangeDistrict)) {
                    ListItem(
                        leadingContent = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
                        headlineContent = { Text(state.profile.location.label) },
                        supportingContent = { Text(stringResource(R.string.settings_location_subtitle)) },
                    )
                }
            }

            // 2. Subscription
            item { SectionHeader(stringResource(R.string.settings_section_subscription)) }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (state.entitlement.isPremium) stringResource(R.string.settings_plan_premium)
                                else stringResource(R.string.settings_plan_free),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (!state.entitlement.isPremium) {
                            Button(onClick = onOpenPaywall, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.settings_upgrade_cta))
                            }
                        }
                        OutlinedButton(
                            onClick = { onOpenUrl(LegalLinks.PLAY_SUBSCRIPTIONS_URL) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.settings_manage_play))
                        }
                    }
                }
            }

            // 3. Privacy & KVKK
            item { SectionHeader(stringResource(R.string.settings_section_privacy)) }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.settings_community_share_title)) },
                            supportingContent = { Text(stringResource(R.string.settings_community_share_subtitle)) },
                            trailingContent = {
                                Switch(
                                    checked = state.profile.sharePricesByDefault,
                                    onCheckedChange = onToggleSharePrices,
                                )
                            },
                        )
                        HorizontalDivider()
                        ListItem(
                            leadingContent = { Icon(Icons.Outlined.Description, contentDescription = null) },
                            headlineContent = { Text(stringResource(R.string.settings_kvkk_notice_title)) },
                            modifier = Modifier.clickable { showKvkkDialog = true },
                        )
                        HorizontalDivider()
                        ListItem(
                            leadingContent = { Icon(Icons.Outlined.OpenInNew, contentDescription = null) },
                            headlineContent = { Text(stringResource(R.string.settings_privacy_policy)) },
                            modifier = Modifier.clickable { onOpenUrl(LegalLinks.PRIVACY_POLICY_URL) },
                        )
                        HorizontalDivider()
                        ListItem(
                            leadingContent = { Icon(Icons.Outlined.OpenInNew, contentDescription = null) },
                            headlineContent = { Text(stringResource(R.string.settings_terms)) },
                            modifier = Modifier.clickable { onOpenUrl(LegalLinks.TERMS_URL) },
                        )
                    }
                }
            }

            // 4. Debug-only Free/Premium toggle (stripped in release builds)
            if (state.isDebugBuild) {
                item { SectionHeader(stringResource(R.string.settings_section_debug)) }
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.settings_debug_premium_title)) },
                            supportingContent = { Text(stringResource(R.string.settings_debug_premium_subtitle)) },
                            trailingContent = {
                                Switch(
                                    checked = state.entitlement.isPremium,
                                    onCheckedChange = onToggleDebugPremium,
                                )
                            },
                        )
                    }
                }
            }

            // 5. Mandatory KVKK / Play Data Deletion
            item { SectionHeader(stringResource(R.string.settings_section_danger)) }
            item {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    enabled = !state.deleting,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                    Text(
                        stringResource(R.string.settings_delete_all_cta),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }

    if (showKvkkDialog) {
        AlertDialog(
            onDismissRequest = { showKvkkDialog = false },
            title = { Text(stringResource(R.string.settings_kvkk_notice_title)) },
            text = { Text(stringResource(R.string.settings_kvkk_notice_body)) },
            confirmButton = {
                TextButton(onClick = { showKvkkDialog = false }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showKvkkDialog = false
                    onOpenUrl(LegalLinks.PRIVACY_POLICY_URL)
                }) {
                    Text(stringResource(R.string.settings_privacy_policy))
                }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.settings_delete_all_cta)) },
            text = { Text(stringResource(R.string.settings_delete_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.settings_delete_all_cta))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
