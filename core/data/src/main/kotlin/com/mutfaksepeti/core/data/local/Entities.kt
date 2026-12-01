package com.mutfaksepeti.core.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.mutfaksepeti.core.model.AktuelDeal
import com.mutfaksepeti.core.model.BasketItem
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.FreshnessBadge
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ReceiptInputType
import com.mutfaksepeti.core.model.ReceiptSyncStatus
import com.mutfaksepeti.core.model.ResolvedPrice
import com.mutfaksepeti.core.model.SavedReceipt
import com.mutfaksepeti.core.model.SavedReceiptLine

@Entity(tableName = "basket_item")
data class BasketItemEntity(
    @PrimaryKey val canonicalId: String,
    val qty: Long,
    val sortOrder: Int,
    val updatedAtMillis: Long,
) {
    fun toModel(): BasketItem = BasketItem(canonicalId = canonicalId, qty = qty)
}

@Entity(
    tableName = "resolved_price",
    primaryKeys = ["districtId", "canonicalId", "chainId"],
    indices = [
        Index(value = ["districtId", "isPromo"]),
        Index(value = ["districtId", "canonicalId"]),
    ],
)
data class ResolvedPriceEntity(
    val districtId: String,
    val canonicalId: String,
    val chainId: String,
    val label: String,
    val packQty: Long,
    val priceKurus: Long,
    val regularPriceKurus: Long?,
    val badge: String,
    val confidence: Double,
    val ageDays: Int,
    val isPromo: Boolean,
    val promoValidTo: String?,
    val fetchedAtMillis: Long,
) {
    fun toResolvedPrice(): ResolvedPrice? {
        val chain = Chain.fromId(chainId) ?: return null
        val parsedBadge = runCatching { FreshnessBadge.valueOf(badge) }.getOrDefault(FreshnessBadge.BASELINE)
        return ResolvedPrice(
            canonicalId = canonicalId,
            chain = chain,
            label = label,
            packQty = packQty,
            price = Kurus(priceKurus),
            regularPrice = regularPriceKurus?.let(::Kurus),
            badge = parsedBadge,
            confidence = confidence,
            ageDays = ageDays,
        )
    }

    fun toAktuelDeal(): AktuelDeal? {
        if (!isPromo || promoValidTo.isNullOrBlank()) return null
        val chain = Chain.fromId(chainId) ?: return null
        return AktuelDeal(
            chain = chain,
            canonicalId = canonicalId,
            label = label,
            promoPrice = Kurus(priceKurus),
            regularPrice = regularPriceKurus?.let(::Kurus),
            validUntil = promoValidTo,
        )
    }
}

@Entity(
    tableName = "receipt",
    indices = [Index(value = ["purchasedDate"])],
)
data class ReceiptEntity(
    @PrimaryKey val id: String,
    val chainId: String?,
    val districtId: String,
    val purchasedDate: String,
    val totalKurus: Long,
    val inputType: String,
    val syncStatus: String,
    val contributedCount: Int,
    val createdAtMillis: Long,
)

@Entity(
    tableName = "receipt_line",
    foreignKeys = [
        ForeignKey(
            entity = ReceiptEntity::class,
            parentColumns = ["id"],
            childColumns = ["receiptId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["receiptId"]),
        Index(value = ["canonicalId"]),
    ],
)
data class ReceiptLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val receiptId: String,
    val label: String,
    val canonicalId: String?,
    val packQty: Long,
    val priceKurus: Long,
    val lineTotalKurus: Long,
) {
    fun toModel(): SavedReceiptLine = SavedReceiptLine(
        id = id,
        receiptId = receiptId,
        label = label,
        canonicalId = canonicalId,
        packQty = packQty,
        price = Kurus(priceKurus),
        lineTotal = Kurus(lineTotalKurus),
    )
}

data class ReceiptWithLines(
    @Embedded val receipt: ReceiptEntity,
    @Relation(parentColumn = "id", entityColumn = "receiptId")
    val lines: List<ReceiptLineEntity>,
) {
    fun toModel(): SavedReceipt = SavedReceipt(
        id = receipt.id,
        chain = receipt.chainId?.let(Chain::fromId),
        districtId = receipt.districtId,
        purchasedDate = receipt.purchasedDate,
        total = Kurus(receipt.totalKurus),
        inputType = runCatching { ReceiptInputType.valueOf(receipt.inputType) }.getOrDefault(ReceiptInputType.SCAN),
        syncStatus = runCatching { ReceiptSyncStatus.valueOf(receipt.syncStatus) }.getOrDefault(ReceiptSyncStatus.LOCAL_ONLY),
        contributedCount = receipt.contributedCount,
        lines = lines.map(ReceiptLineEntity::toModel),
    )
}
