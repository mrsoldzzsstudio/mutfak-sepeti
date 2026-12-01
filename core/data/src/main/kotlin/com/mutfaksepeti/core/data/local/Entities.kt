package com.mutfaksepeti.core.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mutfaksepeti.core.model.AktuelDeal
import com.mutfaksepeti.core.model.BasketItem
import com.mutfaksepeti.core.model.Chain
import com.mutfaksepeti.core.model.FreshnessBadge
import com.mutfaksepeti.core.model.Kurus
import com.mutfaksepeti.core.model.ResolvedPrice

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
