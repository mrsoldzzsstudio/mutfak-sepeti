package com.mutfaksepeti.core.model

/** How the receipt was captured — all zero-permission Android system flows (ADR-0005). */
enum class ReceiptInputType { SCAN, IMAGE, EARSIV_PDF }

/** Local/remote sync state for a saved receipt. */
enum class ReceiptSyncStatus { LOCAL_ONLY, PENDING_SYNC, SYNCED }

/**
 * One parsed item line from a thermal receipt or e-Arşiv invoice, ready for user review.
 * Raw PII has already been stripped before this object is created.
 */
data class ParsedReceiptLine(
    val id: String,
    val label: String,
    val quantity: Double = 1.0,
    val unitKind: String? = null,
    val unitPrice: Kurus? = null,
    val lineTotal: Kurus,
    val vatRate: Int? = null,
    val matchedProductId: String? = null,
    val matchConfidence: Double = 0.0,
    /** Pack quantity in the matched canonical product's base unit (g / ml / adet). */
    val inferredPackQty: Long? = null,
    /** Price of one pack (equals [unitPrice] for multi-unit lines, or [lineTotal] for single items). */
    val effectiveUnitPrice: Kurus = unitPrice ?: lineTotal,
    val selectedForSave: Boolean = matchedProductId != null && matchConfidence >= 0.45,
) {
    val needsReview: Boolean
        get() = matchedProductId == null || matchConfidence < 0.65
}

/** Structured output of the on-device parser after PII stripping. */
data class ParsedReceipt(
    val chain: Chain?,
    /** ISO date (yyyy-MM-dd) detected on receipt, or null if not found. */
    val purchasedDate: String?,
    val total: Kurus?,
    val lines: List<ParsedReceiptLine>,
    val inputType: ReceiptInputType,
    val parserVersion: String,
    val piiRedactionsCount: Int,
)

/** Confirmed receipt persisted locally in Room for personal spend & inflation tracking. */
data class SavedReceipt(
    val id: String,
    val chain: Chain?,
    val districtId: String,
    /** ISO date (yyyy-MM-dd). */
    val purchasedDate: String,
    val total: Kurus,
    val inputType: ReceiptInputType,
    val syncStatus: ReceiptSyncStatus,
    val contributedCount: Int,
    val lines: List<SavedReceiptLine>,
)

data class SavedReceiptLine(
    val id: Long = 0,
    val receiptId: String,
    val label: String,
    val canonicalId: String?,
    val packQty: Long,
    /** Normalized price for [packQty] in kuruş. */
    val price: Kurus,
    val lineTotal: Kurus,
)

/** Outcome of saving a confirmed receipt locally + optional anonymized contribution. */
data class ReceiptSaveOutcome(
    val savedLinesCount: Int,
    val contributedCount: Int,
    val syncStatus: ReceiptSyncStatus,
)

/** Price evolution for one canonical staple across a user's own receipts. */
data class ItemInflationChange(
    val canonicalId: String,
    val productNameTr: String,
    val firstPrice: Kurus,
    val latestPrice: Kurus,
    val changePercent: Double,
    val firstDate: String,
    val latestDate: String,
    val observationCount: Int,
)

/** "Benim Enflasyonum" summary computed strictly from the user's own saved receipts. */
data class PersonalInflationSummary(
    val receiptCount: Int = 0,
    val thisMonthSpend: Kurus = Kurus.ZERO,
    /** Null until at least one canonical staple has prices on 2+ distinct dates. */
    val overallChangePercent: Double? = null,
    val trackedItemChanges: List<ItemInflationChange> = emptyList(),
)
