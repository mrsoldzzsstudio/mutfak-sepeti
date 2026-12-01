package com.mutfaksepeti.feature.receipt

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.mutfaksepeti.core.designsystem.R
import com.mutfaksepeti.core.designsystem.component.ChainChip
import com.mutfaksepeti.core.designsystem.component.SectionHeader
import com.mutfaksepeti.core.designsystem.format.formatDayMonth
import com.mutfaksepeti.core.designsystem.theme.MsColors
import com.mutfaksepeti.core.domain.receipt.TurkishTextNormalizer
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.ItemInflationChange
import com.mutfaksepeti.core.model.ParsedReceiptLine
import com.mutfaksepeti.core.model.PersonalInflationSummary
import com.mutfaksepeti.core.model.ReceiptInputType
import com.mutfaksepeti.core.model.ReceiptSaveOutcome
import com.mutfaksepeti.core.model.ReceiptSyncStatus
import com.mutfaksepeti.core.model.SavedReceipt
import java.util.Locale

/**
 * "Fiş Tara" & "Benim Enflasyonum" screen (ADR-0005).
 *
 * Strict zero-permission capture:
 *  • Google Play Services ML Kit Document Scanner (no CAMERA permission)
 *  • Android Photo Picker (no READ_MEDIA_IMAGES / READ_EXTERNAL_STORAGE permission)
 *  • SAF OpenDocument for e-Arşiv PDFs (no storage permission)
 *  • 100% on-device OCR + KVKK PII stripping + explicit confirm-before-save review.
 */
@Composable
fun ReceiptRoute(
    onOpenPaywall: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ReceiptViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // 1. ML Kit Document Scanner launcher (zero CAMERA permission)
    val docScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val uris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            if (uris.isNotEmpty()) {
                viewModel.onScanImagesCaptured(context, uris, ReceiptInputType.SCAN)
            }
        }
    }

    // 2. System Photo Picker launcher (zero media/storage permission)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.onScanImagesCaptured(context, listOf(uri), ReceiptInputType.IMAGE)
        }
    }

    // 3. SAF OpenDocument launcher for e-Arşiv PDFs (zero storage permission)
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.onPdfSelected(context, uri)
        }
    }

    val launchDocumentScanner: () -> Unit = remember(context) {
        {
            val activity = context.findActivity()
            if (activity == null) {
                viewModel.onScannerUnavailable()
            } else {
                val options = GmsDocumentScannerOptions.Builder()
                    .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_BASE)
                    .setGalleryImportAllowed(true)
                    .setPageLimit(2)
                    .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                    .build()
                GmsDocumentScanning.getClient(options)
                    .getStartScanIntent(activity)
                    .addOnSuccessListener { intentSender ->
                        docScannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                    }
                    .addOnFailureListener {
                        viewModel.onScannerUnavailable()
                    }
            }
            Unit
        }
    }

    ReceiptScreen(
        state = state,
        onScanClick = launchDocumentScanner,
        onGalleryClick = {
            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onPdfClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
        onDemoSampleClick = viewModel::parseDemoSample,
        onSelectChain = viewModel::selectChain,
        onToggleLine = viewModel::toggleLine,
        onUpdateLine = viewModel::updateLine,
        onToggleShare = viewModel::toggleShareAnonymized,
        onConfirmSave = viewModel::confirmAndSave,
        onDiscardDraft = viewModel::discardDraft,
        onDismissBanner = viewModel::dismissBanner,
        onDeleteReceipt = viewModel::deleteReceipt,
        onOpenPaywall = onOpenPaywall,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScreen(
    state: ReceiptUiState,
    onScanClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onPdfClick: () -> Unit,
    onDemoSampleClick: () -> Unit,
    onSelectChain: (Chain) -> Unit,
    onToggleLine: (String) -> Unit,
    onUpdateLine: (String, String, String?) -> Unit,
    onToggleShare: (Boolean) -> Unit,
    onConfirmSave: () -> Unit,
    onDiscardDraft: () -> Unit,
    onDismissBanner: () -> Unit,
    onDeleteReceipt: (String) -> Unit,
    onOpenPaywall: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var editingLineId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingLine = remember(editingLineId, state.draft) {
        editingLineId?.let { id -> state.draft?.lines?.firstOrNull { it.id == id } }
    }

    when {
        state.processing -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.receipt_processing), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.receipt_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        state.draft != null -> {
            ReceiptReviewView(
                draft = state.draft,
                saving = state.saving,
                productsById = state.productsById,
                onSelectChain = onSelectChain,
                onToggleLine = onToggleLine,
                onEditLine = { editingLineId = it },
                onToggleShare = onToggleShare,
                onConfirmSave = onConfirmSave,
                onDiscard = onDiscardDraft,
                modifier = modifier,
            )
        }
        else -> {
            ReceiptHomeView(
                state = state,
                onScanClick = onScanClick,
                onGalleryClick = onGalleryClick,
                onPdfClick = onPdfClick,
                onDemoSampleClick = onDemoSampleClick,
                onDismissBanner = onDismissBanner,
                onDeleteReceipt = onDeleteReceipt,
                onOpenPaywall = onOpenPaywall,
                modifier = modifier,
            )
        }
    }

    if (editingLine != null) {
        ModalBottomSheet(onDismissRequest = { editingLineId = null }) {
            LineEditSheet(
                line = editingLine,
                products = state.products,
                onSave = { priceText, productId ->
                    onUpdateLine(editingLine.id, priceText, productId)
                    editingLineId = null
                },
            )
        }
    }
}

@Composable
private fun ReceiptHomeView(
    state: ReceiptUiState,
    onScanClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onPdfClick: () -> Unit,
    onDemoSampleClick: () -> Unit,
    onDismissBanner: () -> Unit,
    onDeleteReceipt: (String) -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(stringResource(R.string.receipt_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.receipt_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.lastSaveOutcome?.let { outcome ->
            item { SaveConfirmationCard(outcome, onDismiss = onDismissBanner) }
        }

        state.errorMessageRes?.let { err ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = when (err) {
                                ReceiptError.UNREADABLE -> stringResource(R.string.receipt_unreadable)
                                ReceiptError.SCANNER_UNAVAILABLE -> stringResource(R.string.receipt_scanner_unavailable)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(Icons.Outlined.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onScanClick, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.DocumentScanner, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.receipt_scan_cta))
                }
                CaptureOutlinedButton(Icons.Outlined.Image, stringResource(R.string.receipt_gallery_cta), onGalleryClick)
                CaptureOutlinedButton(Icons.Outlined.PictureAsPdf, stringResource(R.string.receipt_pdf_cta), onPdfClick)
                if (state.isDemoData) {
                    TextButton(onClick = onDemoSampleClick, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.receipt_demo_sample_cta))
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.receipt_privacy_note), style = MaterialTheme.typography.bodySmall)
            }
        }

        item { SectionHeader(stringResource(R.string.inflation_title)) }
        item {
            PersonalInflationCard(
                summary = state.inflation,
                isPremium = state.isPremium,
                onOpenPaywall = onOpenPaywall,
            )
        }

        if (state.inflation.trackedItemChanges.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.inflation_items_header),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            items(state.inflation.trackedItemChanges.take(8), key = { it.canonicalId }) { change ->
                ItemInflationRow(change)
            }
        }

        if (state.recentReceipts.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.receipt_history_header)) }
            items(state.recentReceipts, key = { it.id }) { receipt ->
                SavedReceiptCard(receipt = receipt, onDelete = { onDeleteReceipt(receipt.id) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReceiptReviewView(
    draft: ReceiptDraftUi,
    saving: Boolean,
    productsById: Map<String, CanonicalProduct>,
    onSelectChain: (Chain) -> Unit,
    onToggleLine: (String) -> Unit,
    onEditLine: (String) -> Unit,
    onToggleShare: (Boolean) -> Unit,
    onConfirmSave: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.receipt_review_title), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            stringResource(R.string.receipt_review_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDiscard) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_cancel))
                    }
                }
            }

            // KVKK transparency badge
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(
                            text = if (draft.piiRedactionsCount > 0) {
                                stringResource(R.string.receipt_pii_stripped, draft.piiRedactionsCount)
                            } else {
                                stringResource(R.string.receipt_pii_clean)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            // Chain selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (draft.chain != null) {
                            stringResource(R.string.receipt_store_detected, draft.chain.displayName, formatDayMonth(draft.purchasedDate))
                        } else {
                            stringResource(R.string.receipt_chain_select)
                        },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Chain.entries.forEach { chain ->
                            FilterChip(
                                selected = draft.chain == chain,
                                onClick = { onSelectChain(chain) },
                                label = { Text(chain.displayName) },
                            )
                        }
                    }
                }
            }

            items(draft.lines, key = { it.id }) { line ->
                val matchedProduct = line.matchedProductId?.let { productsById[it] }
                ReviewLineRow(
                    line = line,
                    matchedProduct = matchedProduct,
                    onToggle = { onToggleLine(line.id) },
                    onEdit = { onEditLine(line.id) },
                )
            }

            // Explicit KVKK opt-in for anonymized community price sharing
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleShare(!draft.shareAnonymizedPrices) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = draft.shareAnonymizedPrices, onCheckedChange = onToggleShare)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.kvkk_consent_receipt),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.receipt_history_item_count, draft.selectedLines.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    draft.selectedTotal.format(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Button(
                onClick = onConfirmSave,
                enabled = draft.canConfirm && !saving,
            ) {
                if (saving) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        if (draft.shareAnonymizedPrices) stringResource(R.string.receipt_confirm_cta)
                        else stringResource(R.string.receipt_save_local_cta),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewLineRow(
    line: ParsedReceiptLine,
    matchedProduct: CanonicalProduct?,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onEdit),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = line.selectedForSave, onCheckedChange = { onToggle() })
            Column(Modifier.weight(1f).padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    matchedProduct?.nameTr ?: line.label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (matchedProduct != null) {
                    Text(
                        line.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (line.needsReview) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = MsColors.Aktuel,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            if (matchedProduct == null) stringResource(R.string.receipt_line_unmatched)
                            else stringResource(R.string.receipt_line_check_needed),
                            style = MaterialTheme.typography.labelSmall,
                            color = MsColors.Aktuel,
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    line.lineTotal.format(),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = stringResource(R.string.receipt_line_edit_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun LineEditSheet(
    line: ParsedReceiptLine,
    products: List<CanonicalProduct>,
    onSave: (String, String?) -> Unit,
) {
    var priceText by remember(line.id) {
        val lira = line.effectiveUnitPrice.value / 100
        val kr = line.effectiveUnitPrice.value % 100
        mutableStateOf("$lira,${"%02d".format(Locale.ROOT, kr)}")
    }
    var selectedProductId by remember(line.id) { mutableStateOf(line.matchedProductId) }
    var query by remember { mutableStateOf("") }
    val tr = remember { Locale.forLanguageTag("tr-TR") }
    val filtered = remember(query, products) {
        val q = query.trim().lowercase(tr)
        if (q.isEmpty()) products else products.filter { q in it.nameTr.lowercase(tr) }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.receipt_line_edit_title), style = MaterialTheme.typography.titleLarge)
        Text(line.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = priceText,
            onValueChange = { priceText = it },
            label = { Text(stringResource(R.string.receipt_line_price_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            placeholder = { Text(stringResource(R.string.receipt_line_product_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(Modifier.fillMaxWidth().height(260.dp)) {
            item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.receipt_line_no_product)) },
                    trailingContent = {
                        if (selectedProductId == null) Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    modifier = Modifier.clickable { selectedProductId = null },
                )
                HorizontalDivider()
            }
            items(filtered, key = { it.id }) { prod ->
                ListItem(
                    headlineContent = { Text(prod.nameTr) },
                    trailingContent = {
                        if (selectedProductId == prod.id) Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    modifier = Modifier.clickable { selectedProductId = prod.id },
                )
                HorizontalDivider()
            }
        }
        Button(
            onClick = { onSave(priceText, selectedProductId) },
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        ) {
            Text(stringResource(R.string.action_save))
        }
    }
}

@Composable
private fun PersonalInflationCard(
    summary: PersonalInflationSummary,
    isPremium: Boolean,
    onOpenPaywall: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (summary.receiptCount == 0) {
                Text(stringResource(R.string.receipt_inflation_placeholder), style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(
                    stringResource(R.string.inflation_monthly_spend, summary.thisMonthSpend.format(false)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.inflation_receipt_count, summary.receiptCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val change = summary.overallChangePercent
                if (change == null) {
                    Text(
                        stringResource(R.string.inflation_need_more_data),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val pctText = TurkishTextNormalizer.formatPercentAbs(change)
                    val headline = when {
                        change > 0.05 -> stringResource(R.string.inflation_basket_change, pctText)
                        change < -0.05 -> stringResource(R.string.inflation_basket_down, pctText)
                        else -> stringResource(R.string.inflation_basket_flat)
                    }
                    Text(
                        headline,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (change > 0.05) MaterialTheme.colorScheme.error else MsColors.Savings,
                    )
                }
                if (!isPremium) {
                    Text(
                        stringResource(R.string.inflation_free_window_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = onOpenPaywall,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                    ) {
                        Text(stringResource(R.string.inflation_premium))
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemInflationRow(change: ItemInflationChange) {
    val pctText = TurkishTextNormalizer.formatPercentAbs(change.changePercent)
    val isUp = change.changePercent > 0.05
    val badgeColor = if (isUp) MaterialTheme.colorScheme.error else MsColors.Savings
    val signPrefix = if (isUp) "+" else if (change.changePercent < -0.05) "-" else ""

    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(change.productNameTr, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    stringResource(
                        R.string.inflation_price_transition,
                        change.firstPrice.format(false),
                        change.latestPrice.format(false),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "$signPrefix$pctText",
                modifier = Modifier
                    .background(badgeColor.copy(alpha = 0.12f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = badgeColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun SavedReceiptCard(receipt: SavedReceipt, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (receipt.chain != null) {
                        ChainChip(receipt.chain!!)
                    } else {
                        Text(stringResource(R.string.receipt_chain_unknown), style = MaterialTheme.typography.labelLarge)
                    }
                    Text(
                        formatDayMonth(receipt.purchasedDate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    stringResource(R.string.receipt_history_item_count, receipt.lines.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(receipt.total.format(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.receipt_delete))
            }
        }
    }
}

@Composable
private fun SaveConfirmationCard(outcome: ReceiptSaveOutcome, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.width(8.dp))
            Text(
                text = when {
                    outcome.contributedCount > 0 -> stringResource(R.string.receipt_thanks, outcome.contributedCount)
                    outcome.syncStatus == ReceiptSyncStatus.PENDING_SYNC -> stringResource(R.string.receipt_saved_offline_thanks)
                    else -> stringResource(R.string.receipt_saved_local_thanks, outcome.savedLinesCount)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

@Composable
private fun CaptureOutlinedButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(label, modifier = Modifier.weight(1f))
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
