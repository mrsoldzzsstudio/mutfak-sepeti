package com.mutfaksepeti.feature.receipt

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutfaksepeti.core.domain.receipt.PersonalInflationCalculator
import com.mutfaksepeti.core.domain.receipt.TurkishReceiptParser
import com.mutfaksepeti.core.domain.receipt.TurkishTextNormalizer
import com.mutfaksepeti.core.domain.repository.CatalogRepository
import com.mutfaksepeti.core.domain.repository.ReceiptRepository
import com.mutfaksepeti.core.domain.repository.SubscriptionRepository
import com.mutfaksepeti.core.domain.repository.UserSettingsRepository
import com.mutfaksepeti.core.domain.subscription.EntitlementGate
import com.mutfaksepeti.core.model.CanonicalProduct
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ParsedReceipt
import com.mutfaksepeti.core.model.ParsedReceiptLine
import com.mutfaksepeti.core.model.PersonalInflationSummary
import com.mutfaksepeti.core.model.ReceiptInputType
import com.mutfaksepeti.core.model.ReceiptSaveOutcome
import com.mutfaksepeti.core.model.SavedReceipt
import com.mutfaksepeti.core.model.SavedReceiptLine
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReceiptDraftUi(
    val chain: Chain?,
    val purchasedDate: String,
    val lines: List<ParsedReceiptLine>,
    val inputType: ReceiptInputType,
    val piiRedactionsCount: Int,
    val shareAnonymizedPrices: Boolean = true,
) {
    val selectedLines: List<ParsedReceiptLine>
        get() = lines.filter { it.selectedForSave }

    val selectedTotal: Kurus
        get() = Kurus(selectedLines.sumOf { it.lineTotal.value })

    val canConfirm: Boolean
        get() = selectedLines.isNotEmpty()
}

data class ReceiptUiState(
    val processing: Boolean = false,
    val saving: Boolean = false,
    val isDemoData: Boolean = true,
    val isPremium: Boolean = false,
    val hasOlderHiddenReceipts: Boolean = false,
    val draft: ReceiptDraftUi? = null,
    val errorMessageRes: ReceiptError? = null,
    val lastSaveOutcome: ReceiptSaveOutcome? = null,
    val inflation: PersonalInflationSummary = PersonalInflationSummary(),
    val recentReceipts: List<SavedReceipt> = emptyList(),
    val products: List<CanonicalProduct> = emptyList(),
    val productsById: Map<String, CanonicalProduct> = emptyMap(),
)

enum class ReceiptError { UNREADABLE, SCANNER_UNAVAILABLE }

@HiltViewModel
class ReceiptViewModel @Inject constructor(
    private val catalog: CatalogRepository,
    private val parser: TurkishReceiptParser,
    private val receiptRepository: ReceiptRepository,
    private val userSettingsRepository: UserSettingsRepository,
    private val subscriptionRepository: SubscriptionRepository,
    private val ocrEngine: MlKitReceiptOcrEngine,
) : ViewModel() {

    private val products = catalog.products()
    private val productsById = products.associateBy { it.id }

    private data class MutableEditorState(
        val processing: Boolean = false,
        val saving: Boolean = false,
        val draft: ReceiptDraftUi? = null,
        val error: ReceiptError? = null,
        val lastSaveOutcome: ReceiptSaveOutcome? = null,
    )

    private val editorState = MutableStateFlow(MutableEditorState())
    private var currentDistrictId: String = "istanbul-kadikoy"
    private var shareByDefault: Boolean = true

    val uiState: StateFlow<ReceiptUiState> = combine(
        editorState,
        receiptRepository.observeReceipts(),
        userSettingsRepository.observeProfile(),
        subscriptionRepository.observeEntitlement(),
    ) { editor, receipts, profile, entitlement ->
        currentDistrictId = profile.location.districtId
        shareByDefault = profile.sharePricesByDefault
        val today = LocalDate.now(ZoneId.of("Europe/Istanbul"))
        val ym = YearMonth.from(today).toString()
        val visibleForInflation = EntitlementGate.filterReceiptsForInflation(receipts, entitlement, today)
        val inflation = PersonalInflationCalculator.calculate(
            receipts = visibleForInflation,
            productsById = productsById,
            currentYearMonth = ym,
        )
        ReceiptUiState(
            processing = editor.processing,
            saving = editor.saving,
            isDemoData = userSettingsRepository.isDemoData,
            isPremium = entitlement.isPremium,
            hasOlderHiddenReceipts = EntitlementGate.hasOlderHiddenReceipts(receipts, entitlement, today),
            draft = editor.draft,
            errorMessageRes = editor.error,
            lastSaveOutcome = editor.lastSaveOutcome,
            inflation = inflation,
            recentReceipts = receipts,
            products = products,
            productsById = productsById,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReceiptUiState(
            isDemoData = userSettingsRepository.isDemoData,
            products = products,
            productsById = productsById,
        ),
    )

    fun onScanImagesCaptured(context: Context, uris: List<Uri>, inputType: ReceiptInputType) {
        if (uris.isEmpty()) return
        editorState.update { it.copy(processing = true, error = null, lastSaveOutcome = null) }
        viewModelScope.launch {
            runCatching { ocrEngine.extractFromImageUris(context.applicationContext, uris) }
                .onSuccess { text -> handleExtractedText(text, inputType) }
                .onFailure {
                    editorState.update { it.copy(processing = false, error = ReceiptError.UNREADABLE) }
                }
        }
    }

    fun onPdfSelected(context: Context, uri: Uri) {
        editorState.update { it.copy(processing = true, error = null, lastSaveOutcome = null) }
        viewModelScope.launch {
            runCatching { ocrEngine.extractFromPdfUri(context.applicationContext, uri) }
                .onSuccess { text -> handleExtractedText(text, ReceiptInputType.EARSIV_PDF) }
                .onFailure {
                    editorState.update { it.copy(processing = false, error = ReceiptError.UNREADABLE) }
                }
        }
    }

    fun onScannerUnavailable() {
        editorState.update { it.copy(error = ReceiptError.SCANNER_UNAVAILABLE) }
    }

    /** Debug/demo helper so testers without a physical thermal receipt can exercise the full flow. */
    fun parseDemoSample() {
        val today = LocalDate.now(ZoneId.of("Europe/Istanbul")).toString()
        val sampleRaw = """
            BİM BİRLEŞİK MAĞAZALAR A.Ş.
            VKN: 1750051846
            TARİH: $today
            SOLE AYCICEK YAGI 5L %01 *489,90
            2 AD x 34,50
            DOST TAM YAGLI SUT 1L %01 *69,00
            EFSANE BALDO PIRINC 2 KG %01 *179,50
            YUMURTA 30 LU M BOY %01 *184,90
            BLUME TUVALET KAGIDI 32 LI %10 *269,00
            TOPLAM *1.192,30
            KREDİ KARTI: 454360******1234
            KASİYER: ÖRNEK
        """.trimIndent()
        handleExtractedText(sampleRaw, ReceiptInputType.SCAN)
    }

    fun parseRawTextForTest(rawText: String, inputType: ReceiptInputType) {
        handleExtractedText(rawText, inputType)
    }

    private fun handleExtractedText(rawText: String, inputType: ReceiptInputType) {
        val parsed: ParsedReceipt = parser.parse(rawText, inputType)
        if (parsed.lines.isEmpty()) {
            editorState.update { it.copy(processing = false, error = ReceiptError.UNREADABLE) }
            return
        }
        val today = LocalDate.now(ZoneId.of("Europe/Istanbul")).toString()
        editorState.update {
            it.copy(
                processing = false,
                error = null,
                draft = ReceiptDraftUi(
                    chain = parsed.chain,
                    purchasedDate = parsed.purchasedDate ?: today,
                    lines = parsed.lines,
                    inputType = inputType,
                    piiRedactionsCount = parsed.piiRedactionsCount,
                    shareAnonymizedPrices = shareByDefault,
                ),
            )
        }
    }

    fun selectChain(chain: Chain) {
        editorState.update { state ->
            state.copy(draft = state.draft?.copy(chain = chain))
        }
    }

    fun toggleLine(lineId: String) {
        editorState.update { state ->
            val draft = state.draft ?: return@update state
            val updated = draft.lines.map { line ->
                if (line.id == lineId) line.copy(selectedForSave = !line.selectedForSave) else line
            }
            state.copy(draft = draft.copy(lines = updated))
        }
    }

    fun updateLine(lineId: String, priceInput: String, matchedProductId: String?) {
        val parsedPrice = TurkishTextNormalizer.parseTryToKurus(priceInput)
        editorState.update { state ->
            val draft = state.draft ?: return@update state
            val product = matchedProductId?.let { productsById[it] }
            val updated = draft.lines.map { line ->
                if (line.id != lineId) line
                else {
                    val newPrice = parsedPrice ?: line.effectiveUnitPrice
                    val newTotal = if (line.quantity > 1.0 && line.unitKind in setOf("AD", null)) {
                        Kurus(Math.round(newPrice.value * line.quantity))
                    } else newPrice
                    line.copy(
                        matchedProductId = matchedProductId,
                        matchConfidence = if (matchedProductId != null) 1.0 else 0.0,
                        inferredPackQty = product?.defaultQty ?: line.inferredPackQty,
                        effectiveUnitPrice = newPrice,
                        lineTotal = newTotal,
                        selectedForSave = true,
                    )
                }
            }
            state.copy(draft = draft.copy(lines = updated))
        }
    }

    fun toggleShareAnonymized(share: Boolean) {
        editorState.update { state ->
            state.copy(draft = state.draft?.copy(shareAnonymizedPrices = share))
        }
    }

    fun discardDraft() {
        editorState.update { it.copy(draft = null, error = null) }
    }

    fun dismissBanner() {
        editorState.update { it.copy(lastSaveOutcome = null, error = null) }
    }

    fun confirmAndSave() {
        val draft = editorState.value.draft ?: return
        if (!draft.canConfirm || editorState.value.saving) return

        editorState.update { it.copy(saving = true) }
        viewModelScope.launch {
            val receiptId = UUID.randomUUID().toString()
            val savedLines = draft.selectedLines.map { line ->
                val prod = line.matchedProductId?.let { productsById[it] }
                SavedReceiptLine(
                    receiptId = receiptId,
                    label = prod?.nameTr ?: line.label,
                    canonicalId = line.matchedProductId,
                    packQty = line.inferredPackQty ?: prod?.defaultQty ?: 1L,
                    price = line.effectiveUnitPrice,
                    lineTotal = line.lineTotal,
                )
            }
            val receipt = SavedReceipt(
                id = receiptId,
                chain = draft.chain,
                districtId = currentDistrictId,
                purchasedDate = draft.purchasedDate,
                total = draft.selectedTotal,
                inputType = draft.inputType,
                syncStatus = com.mutfaksepeti.core.model.ReceiptSyncStatus.LOCAL_ONLY,
                contributedCount = 0,
                lines = savedLines,
            )
            val outcome = receiptRepository.saveReceipt(
                receipt = receipt,
                contributeToCommunity = draft.shareAnonymizedPrices,
            ).getOrNull()
            editorState.update {
                it.copy(
                    saving = false,
                    draft = null,
                    lastSaveOutcome = outcome,
                )
            }
        }
    }

    fun deleteReceipt(receiptId: String) {
        viewModelScope.launch {
            receiptRepository.deleteReceipt(receiptId)
        }
    }
}
